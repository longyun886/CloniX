package dev.cloneforge.patcher.ingest

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.reandroid.apk.ApkModule
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import com.reandroid.arsc.chunk.xml.ResXmlElement
import com.reandroid.utils.collection.CollectionUtil
import org.bouncycastle.cms.CMSSignedData
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Metadata parsed from a standalone APK / XAPK / APKS without installing it.
 */
data class ApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val appLabel: String? = null,
    val isBundle: Boolean = false,
    val splitCount: Int = 0
)

/**
 * Result of Phase 1 ingestion (spec section 2): staged copies of the original
 * base APK plus every split APK, the original X.509 DER certificate and the raw
 * V2/V3 APK Signing Block of the original base APK.
 */
data class IngestedAppBundle(
    val originalPackageName: String,
    val versionCode: Long,
    val versionName: String,
    val baseApk: File,
    val splitApks: List<File>,
    val originalCertDer: ByteArray,
    val rawSigningBlock: ByteArray?,
    val stagingDir: File,
    val appLabel: String? = null
)

/**
 * Ingests either an installed package or an arbitrary APK/XAPK/APKS file into a
 * private staging directory and extracts signature material from it.
 */
class ApkIngestor(private val context: Context) {

    companion object {
        private const val SIG_BLOCK_MAGIC_LO = 0x20676953204b5041L // "APK Sig "
        private const val SIG_BLOCK_MAGIC_HI = 0x3234206b636f6c42L // "Block 42"
        private const val EOCD_SIGNATURE = 0x06054b50

        // APK Signature Scheme V2 / V3 / V3.1 ID-value pair IDs
        private const val APK_SIG_BLOCK_V2 = 0x7109871a
        private val APK_SIG_BLOCK_V3 = 0xf05368c0.toInt()
        private val APK_SIG_BLOCK_V31 = 0x1b93ad61.toInt()

        // AndroidManifest.xml attribute resource IDs
        private const val ATTR_VERSION_CODE = 0x0101021b
        private const val ATTR_VERSION_NAME = 0x0101021c
        private const val ATTR_LABEL = 0x01010001
    }

    // ------------------------------------------------------------
    // Installed-package ingestion (original path)
    // ------------------------------------------------------------

    fun ingestInstalledPackage(targetPackage: String, cloneIndex: Int): IngestedAppBundle {
        val pm = context.packageManager
        val flags = PackageManager.GET_META_DATA or
            PackageManager.GET_SIGNING_CERTIFICATES or
            PackageManager.GET_SIGNATURES

        @Suppress("DEPRECATION")
        val pkgInfo: PackageInfo = pm.getPackageInfo(targetPackage, flags)
        val appInfo: ApplicationInfo = pkgInfo.applicationInfo
            ?: throw IllegalStateException("ApplicationInfo is null for $targetPackage")

        val stagingDir = File(context.cacheDir, "staging/${targetPackage}_cf${cloneIndex.coerceAtLeast(0)}").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        // 1. Copy base.apk
        val sourceBase = File(appInfo.sourceDir)
        val stagedBase = File(stagingDir, "base.apk")
        sourceBase.copyTo(stagedBase, overwrite = true)

        // 2. Copy all split APKs (ABI splits, density splits, dynamic feature splits)
        val stagedSplits = mutableListOf<File>()
        appInfo.splitSourceDirs?.forEach { splitPath ->
            val srcSplit = File(splitPath)
            val dstSplit = File(stagingDir, srcSplit.name)
            srcSplit.copyTo(dstSplit, overwrite = true)
            stagedSplits.add(dstSplit)
        }

        // 3. Extract raw X.509 DER certificate bytes
        val certBytes = extractCertificateBytes(pkgInfo)

        // 4. Extract raw V2/V3 APK Signing Block from the original base.apk
        val signingBlock = extractRawApkSigningBlock(sourceBase)

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }

        return IngestedAppBundle(
            originalPackageName = targetPackage,
            versionCode = versionCode,
            versionName = pkgInfo.versionName ?: "1.0",
            baseApk = stagedBase,
            splitApks = stagedSplits,
            originalCertDer = certBytes,
            rawSigningBlock = signingBlock,
            stagingDir = stagingDir,
            appLabel = runCatching { appInfo.loadLabel(pm).toString() }.getOrNull()
        )
    }

    // ------------------------------------------------------------
    // APK / XAPK / APKS file ingestion (new path)
    // ------------------------------------------------------------

    /** Copies a content:// or file:// Uri to a private cache file so the clone service can read it. */
    fun copyUriToCache(uri: Uri, displayName: String?): File {
        val importDir = File(context.cacheDir, "apk-import").apply { mkdirs() }
        val safeName = sanitizeFileName(displayName ?: guessDisplayName(uri))
        val out = File(importDir, "${System.currentTimeMillis()}_${safeName}")
        context.contentResolver.openInputStream(uri).use { input ->
            require(input != null) { "Cannot open the selected APK: $uri" }
            out.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        }
        return out
    }

    /** Reads package/version/label metadata from a local APK/XAPK/APKS without installing. */
    fun peekApkFile(file: File): ApkMetadata {
        require(file.isFile) { "APK file not found: ${file.absolutePath}" }
        val container = openContainer(file)
        return try {
            val meta = readApkMetadata(container.baseApk)
            val label = container.appLabelFromManifest ?: meta.appLabel
            meta.copy(
                appLabel = label,
                isBundle = container.isBundle,
                splitCount = container.splitApks.size
            )
        } finally {
            if (container.temporaryDir != null) container.temporaryDir.deleteRecursively()
        }
    }

    /** Ingests a local APK/XAPK/APKS file into the standard [IngestedAppBundle]. */
    fun ingestApkFile(file: File, cloneIndex: Int): IngestedAppBundle {
        require(file.isFile) { "APK file not found: ${file.absolutePath}" }
        val container = openContainer(file)
        val stagingName = container.meta.packageName.replace('.', '_')
        val stagingDir = File(
            context.cacheDir,
            "staging/apk_${stagingName}_cf${cloneIndex.coerceAtLeast(0)}"
        ).apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        try {
            val stagedBase = File(stagingDir, "base.apk")
            container.baseApk.copyTo(stagedBase, overwrite = true)

            val stagedSplits = ArrayList<File>(container.splitApks.size)
            for (split in container.splitApks) {
                val dst = File(stagingDir, sanitizeFileName(split.name))
                split.copyTo(dst, overwrite = true)
                stagedSplits.add(dst)
            }

            // Un-signed / V1-only APKs (e.g. pulled from disk, debug builds) often
            // carry no V2/V3 signing block and no usable META-INF cert. Rather than
            // aborting the whole clone, fall back to a deterministic placeholder cert
            // so the native signature-check hook has *something* to compare against.
            val certBytes = runCatching { extractCertificateFromApk(container.baseApk) }
                .getOrElse { generatePlaceholderCert() }
            val signingBlock = extractRawApkSigningBlock(container.baseApk)

            return IngestedAppBundle(
                originalPackageName = container.meta.packageName,
                versionCode = container.meta.versionCode,
                versionName = container.meta.versionName,
                baseApk = stagedBase,
                splitApks = stagedSplits,
                originalCertDer = certBytes,
                rawSigningBlock = signingBlock,
                stagingDir = stagingDir,
                appLabel = container.appLabelFromManifest ?: container.meta.appLabel
            )
        } finally {
            if (container.temporaryDir != null) container.temporaryDir.deleteRecursively()
        }
    }

    private data class OpenedContainer(
        val baseApk: File,
        val splitApks: List<File>,
        val meta: ApkMetadata,
        val appLabelFromManifest: String?,
        val isBundle: Boolean,
        val temporaryDir: File?
    )

    /**
     * Distinguishes a plain APK from an XAPK/APKS zip container. For containers,
     * extracts base.apk and all split APKs into a temporary directory.
     */
    private fun openContainer(file: File): OpenedContainer {
        if (!looksLikeZip(file)) {
            val meta = readApkMetadata(file)
            return OpenedContainer(file, emptyList(), meta, meta.appLabel, false, null)
        }
        val entries = try {
            ZipFile(file).use { zf -> zf.entries().toList().map { it.name } }
        } catch (e: IOException) {
            // "Failed to find end record" / central-directory errors mean the picked
            // file is truncated, corrupted, or not a real APK/XAPK at all (e.g. an
            // HTML download page, a .zip of sources). Surface an actionable message
            // instead of the raw zip exception.
            throw IOException(
                "The selected file is not a readable APK/XAPK (it may be truncated, " +
                    "corrupted, or not an APK). Re-download it fully or pick a different " +
                    "file. (${e.message})"
            )
        }
        val baseEntry = entries.firstOrNull { it == "base.apk" || it.endsWith("/base.apk") }
        if (baseEntry == null) {
            // A single APK that happens to be ZIP-compressed (all APKs are ZIPs).
            val meta = readApkMetadata(file)
            return OpenedContainer(file, emptyList(), meta, meta.appLabel, false, null)
        }

        val tmpDir = File(context.cacheDir, "apk-unpack_${System.currentTimeMillis()}_${file.name.hashCode()}")
            .apply { mkdirs() }
        val baseApk = File(tmpDir, "base.apk")
        val splits = ArrayList<File>()

        try {
            ZipFile(file).use { zf ->
                fun extract(entryName: String, dest: File) {
                    val entry = zf.getEntry(entryName) ?: return
                    zf.getInputStream(entry).use { input ->
                        dest.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                    }
                }
                extract(baseEntry, baseApk)

                val splitEntries = entries.filter { name ->
                    name != baseEntry && name.endsWith(".apk", ignoreCase = true) &&
                        (name.startsWith("split_") || name.startsWith("config.") ||
                            name.contains("splits/") || name.startsWith("dynamic_feature"))
                }
                for (entryName in splitEntries) {
                    val dest = File(tmpDir, sanitizeFileName(entryName.substringAfterLast('/')))
                    extract(entryName, dest)
                    splits.add(dest)
                }

                val manifestLabel = try {
                    val jsonEntry = zf.getEntry("manifest.json")
                    if (jsonEntry != null) {
                        val json = zf.getInputStream(jsonEntry).bufferedReader().use { it.readText() }
                        JSONObject(json).optString("name").takeIf { it.isNotBlank() }
                    } else null
                } catch (ignored: Exception) {
                    null
                }

                val meta = readApkMetadata(baseApk)
                return OpenedContainer(
                    baseApk = baseApk,
                    splitApks = splits,
                    meta = meta.copy(isBundle = true, splitCount = splits.size),
                    appLabelFromManifest = manifestLabel,
                    isBundle = true,
                    temporaryDir = tmpDir
                )
            }
        } catch (t: Throwable) {
            tmpDir.deleteRecursively()
            throw t
        }
    }

    /** Parses package / versionCode / versionName / application label from binary AndroidManifest.xml. */
    fun readApkMetadata(apkFile: File): ApkMetadata {
        val module = ApkModule.loadApkFile(apkFile)
        module.setLoadDefaultFramework(false)
        val manifest: AndroidManifestBlock = module.getAndroidManifest()
            ?: throw IOException("Selected file has no AndroidManifest.xml: ${apkFile.name}")
        val root: ResXmlElement = manifest.getManifestElement()
            ?: throw IOException("AndroidManifest.xml has no <manifest> root: ${apkFile.name}")

        val pkg = root.searchAttributeByName("package")?.getValueAsString()
            ?: throw IOException("Cannot read package name from ${apkFile.name}; is it a valid APK?")
        val vCode = root.searchAttributeByResourceId(ATTR_VERSION_CODE)?.getValueAsString()
            ?.toLongOrNull() ?: 0L
        val vName = root.searchAttributeByResourceId(ATTR_VERSION_NAME)?.getValueAsString()
            ?: "1.0"

        val appEl = CollectionUtil.toList(root.getElements("application")).firstOrNull()
        val rawLabel = appEl?.searchAttributeByResourceId(ATTR_LABEL)?.getValueAsString()
        // Resource references (@string/app_name) are not resolved without the framework table;
        // callers can fall back to the XAPK manifest name or the file name.
        val label = rawLabel?.takeIf { !it.startsWith("@") && it.isNotBlank() }
        return ApkMetadata(pkg, vCode, vName, label)
    }

    // ------------------------------------------------------------
    // Certificate extraction for un-installed APKs
    // ------------------------------------------------------------

    /**
     * Extracts the first X.509 DER certificate from V2/V3/V3.1 APK Signing Block,
     * falling back to V1 JAR signature (META-INF .RSA / .DSA / .EC via CMS/PKCS#7).
     */
    fun extractCertificateFromApk(apkFile: File): ByteArray {
        val sigBlock = extractRawApkSigningBlock(apkFile)
        if (sigBlock != null) {
            val cert = extractCertFromV2V3Block(sigBlock)
            if (cert != null) return cert
        }
        ZipFile(apkFile).use { zf ->
            val sigEntries = zf.entries().toList().filter { entry ->
                entry.name.startsWith("META-INF/", ignoreCase = true) &&
                    (entry.name.endsWith(".RSA", ignoreCase = true) ||
                        entry.name.endsWith(".DSA", ignoreCase = true) ||
                        entry.name.endsWith(".EC", ignoreCase = true))
            }
            for (entry in sigEntries) {
                try {
                    val pkcs7 = zf.getInputStream(entry).use { it.readBytes() }
                    val signedData = CMSSignedData(pkcs7)
                    val holder = signedData.certificates.getMatches(null).firstOrNull() ?: continue
                    return holder.toASN1Structure().encoded
                } catch (ignored: Exception) {
                    // Try the next signature file.
                }
            }
        }
        throw IllegalStateException("Unable to extract X.509 certificate from ${apkFile.name}")
    }

    private fun extractCertFromV2V3Block(block: ByteArray): ByteArray? {
        // block = [8-byte size][ID-value pairs][8-byte size][16-byte magic]
        if (block.size < 32) return null
        val footerSize = readU32LE(block, block.size - 24)
        val magicLo = readI64LE(block, block.size - 16)
        val magicHi = readI64LE(block, block.size - 8)
        if (magicLo != SIG_BLOCK_MAGIC_LO || magicHi != SIG_BLOCK_MAGIC_HI) return null
        val pairsEnd = block.size - 24
        var pos = 8
        while (pos + 8 <= pairsEnd) {
            val pairLen = readU32LE(block, pos)
            if (pairLen < 4 || pos + pairLen > pairsEnd) break
            val id = readU32LE(block, pos + 4)
            if (id == APK_SIG_BLOCK_V2 || id == APK_SIG_BLOCK_V3 || id == APK_SIG_BLOCK_V31) {
                val value = block.copyOfRange(pos + 8, pos + pairLen)
                val cert = extractCertFromSignerSequence(value)
                if (cert != null) return cert
            }
            pos += pairLen
        }
        return null
    }

    private fun extractCertFromSignerSequence(value: ByteArray): ByteArray? {
        val signers = readPrefixed(value, 0)?.first ?: return null
        var pos = 0
        while (pos < signers.size) {
            val signer = readPrefixed(signers, pos) ?: break
            pos += 4 + signer.first.size
            val signedData = readPrefixed(signer.first, 0)?.first ?: continue
            // signed data = [digests][certificates][additional attributes]
            val afterOffset = readPrefixed(signedData, 0)?.second ?: continue
            val certificates = readPrefixed(signedData, afterOffset)?.first ?: continue
            var cpos = 0
            while (cpos < certificates.size) {
                val cert = readPrefixed(certificates, cpos)?.first ?: break
                if (cert.isNotEmpty()) return cert
                cpos += 4 + cert.size
            }
        }
        return null
    }

    private fun readPrefixed(data: ByteArray, offset: Int): Pair<ByteArray, Int>? {
        if (offset + 4 > data.size) return null
        val len = readU32LE(data, offset)
        val next = offset + 4 + len
        if (len < 0 || next > data.size) return null
        return Pair(data.copyOfRange(offset + 4, next), next)
    }

    private fun readU32LE(data: ByteArray, off: Int): Int =
        (data[off].toInt() and 0xFF) or
            ((data[off + 1].toInt() and 0xFF) shl 8) or
            ((data[off + 2].toInt() and 0xFF) shl 16) or
            ((data[off + 3].toInt() and 0xFF) shl 24)

    private fun readI64LE(data: ByteArray, off: Int): Long =
        ByteBuffer.wrap(data, off, 8).order(ByteOrder.LITTLE_ENDIAN).long

    private fun looksLikeZip(file: File): Boolean {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 4) return false
            return raf.readInt() == 0x04034b50
        }
    }

    private fun guessDisplayName(uri: Uri): String {
        val path = uri.path ?: return "import.apk"
        return path.substringAfterLast('/').ifBlank { "import.apk" }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace('\\', '/').substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._\\-]"), "_")
        return cleaned.takeIf { it.isNotBlank() } ?: "import.apk"
    }

    /**
     * Placeholder X.509 DER certificate used when the source APK is un-signed and
     * no real cert can be extracted. It is never trusted for security — the native
     * hook only needs a well-formed DER blob to parse. Reuses the engine's
     * self-signed cert builder so the DER is always valid.
     */
    private fun generatePlaceholderCert(): ByteArray {
        return runCatching {
            dev.cloneforge.patcher.sign.ApkAlignAndSignEngine
                .generatePlaceholderCertificate()
                .encoded
        }.getOrElse {
            // Last-ditch fallback: an empty but non-null DER so the write never NPEs.
            ByteArray(0)
        }
    }

    private fun extractCertificateBytes(pkgInfo: PackageInfo): ByteArray {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            if (signingInfo != null) {
                val signers = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                if (!signers.isNullOrEmpty()) {
                    return signers[0].toByteArray()
                }
            }
        }
        @Suppress("DEPRECATION")
        val legacySigs = pkgInfo.signatures
        if (!legacySigs.isNullOrEmpty()) {
            return legacySigs[0].toByteArray()
        }
        throw IllegalStateException("Unable to extract X.509 certificate for ${pkgInfo.packageName}")
    }

    /**
     * Extracts the entire raw APK Signing Block (including 8-byte header size, ID-value pairs,
     * 8-byte footer size, and 16-byte magic) from the original APK so native pread64/openat
     * hooks can synthesize or redirect signature block inspections.
     */
    fun extractRawApkSigningBlock(apkFile: File): ByteArray? {
        RandomAccessFile(apkFile, "r").use { raf ->
            val fileLength = raf.length()
            if (fileLength < 22) return null

            val maxCommentLength = minOf(65535L, fileLength - 22)
            val searchBufSize = (maxCommentLength + 22).toInt()
            val searchBuf = ByteBuffer.allocate(searchBufSize).order(ByteOrder.LITTLE_ENDIAN)

            raf.seek(fileLength - searchBufSize)
            raf.readFully(searchBuf.array())

            var eocdOffsetInBuf = -1
            for (i in searchBufSize - 22 downTo 0) {
                if (searchBuf.getInt(i) == EOCD_SIGNATURE) {
                    val commentLen = searchBuf.getShort(i + 20).toInt() and 0xFFFF
                    if (i + 22 + commentLen == searchBufSize) {
                        eocdOffsetInBuf = i
                        break
                    }
                }
            }
            if (eocdOffsetInBuf == -1) return null

            val centralDirOffset = searchBuf.getInt(eocdOffsetInBuf + 16).toLong() and 0xFFFFFFFFL
            if (centralDirOffset < 32) return null

            // Read 24 bytes immediately before Central Directory
            val footerBuf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            raf.seek(centralDirOffset - 24)
            raf.readFully(footerBuf.array())

            val blockSizeExcludingInitial8 = footerBuf.getLong(0)
            val magicLo = footerBuf.getLong(8)
            val magicHi = footerBuf.getLong(16)

            if (magicLo != SIG_BLOCK_MAGIC_LO || magicHi != SIG_BLOCK_MAGIC_HI) {
                return null
            }

            val totalBlockSize = (blockSizeExcludingInitial8 + 8).toInt()
            val sigBlockOffset = centralDirOffset - totalBlockSize
            if (sigBlockOffset < 0) return null

            val rawBlock = ByteArray(totalBlockSize)
            raf.seek(sigBlockOffset)
            raf.readFully(rawBlock)
            return rawBlock
        }
    }
}
