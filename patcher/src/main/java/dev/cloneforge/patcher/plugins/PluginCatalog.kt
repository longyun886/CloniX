package dev.cloneforge.patcher.plugins

import android.content.Context
import dev.cloneforge.patcher.CfConstants
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Optional plugin payloads selectable at clone time (source: longyun886/FiiNote/plugins).
 *
 * Device-side cloning cannot run apktool/javac on arbitrary smali/Java, so selected
 * plugin payloads are staged into `assets/cloneforge/plugins/<id>/` of the produced
 * clone APK and recorded in `assets/cloneforge/plugins/selected_plugins.json` plus
 * `config.json`. External tooling (Zip2Git / MT / WorkBuddy / FiiNote patch scripts)
 * can then apply the exact, hash-verified plugin sources to the clone without
 * re-downloading them.
 */
data class ClonePlugin(
    val id: String,
    val label: String,
    val description: String,
    val sourceUrl: String,
    val assetFiles: List<String>,
    val sha256: Map<String, String>,
    val recommendedForPackages: List<String>,
    val legacy: Boolean = false
)

object PluginCatalog {

    private const val ASSET_ROOT = "cloneforge/plugins"

    val ALL: List<ClonePlugin> = listOf(
        ClonePlugin(
            id = "documents_provider_v2",
            label = "AppDataDocumentsProvider v2（文件注入器）",
            description = "Zip2Git v2.18.0 / v2.19.0 同源模板，SAF 读写 AppData/Documents",
            sourceUrl = "https://github.com/longyun886/zip2git-apks/releases/tag/v2.18.0",
            assetFiles = listOf(
                "$ASSET_ROOT/documents_provider_v2/AppDataDocumentsProvider_template_v2.kt"
            ),
            sha256 = mapOf(
                "$ASSET_ROOT/documents_provider_v2/AppDataDocumentsProvider_template_v2.kt"
                    to "3778783b80b13ca834a38deac989393bca8473e170cebf35c3e3603ecc68a072"
            ),
            recommendedForPackages = listOf("zip2git", "gitpush")
        ),
        ClonePlugin(
            id = "mod_gallery",
            label = "随手写图库插件 ModGallery",
            description = "图库附件入口插件，含 v1.9.44 独立备份与当前增强版",
            sourceUrl = "https://github.com/longyun886/FiiNote/releases/tag/v1.9.44",
            assetFiles = listOf(
                "$ASSET_ROOT/mod_gallery/ModGallery_v1.9.44.java",
                "$ASSET_ROOT/mod_gallery/ModGallery_current.java"
            ),
            sha256 = mapOf(
                "$ASSET_ROOT/mod_gallery/ModGallery_v1.9.44.java"
                    to "52caa5e2623396806b22e931d065a30e972cafa65d80b62e4f0f1dd3ca112bfd",
                "$ASSET_ROOT/mod_gallery/ModGallery_current.java"
                    to "1133a3ad0f88f612873bd1a8b5fc308525525cfaccf718ab00280abb9c1d166f"
            ),
            recommendedForPackages = listOf("com.fiistudio.fiinote", "com.fiinote.lab")
        ),
        ClonePlugin(
            id = "clip_native_write_v2025",
            label = "剪贴板原生写入 Kit v2.0.25（推荐）",
            description = "FooView / Texpand 等剪贴板辅助工具写入支持，5 模块 + 钩子 + 单测",
            sourceUrl = "https://github.com/longyun886/FiiNote/releases/tag/v2.0.25-k3",
            assetFiles = listOf(
                "$ASSET_ROOT/clip_native_write_v2025/ModClip_Native_Write_Kit_v2.0.25.zip"
            ),
            sha256 = mapOf(
                "$ASSET_ROOT/clip_native_write_v2025/ModClip_Native_Write_Kit_v2.0.25.zip"
                    to "fd8043adb376bd51c163135e9bd57c1cc316d1ba36e34ccaf9fdabe771b50fd0"
            ),
            recommendedForPackages = listOf("com.fiistudio.fiinote", "com.fiinote.lab")
        ),
        ClonePlugin(
            id = "clip_native_write_v2024",
            label = "剪贴板原生写入 Kit v2.0.24（历史基线）",
            description = "已被 v2.0.25 取代，仅保留用于旧版溯源与回退",
            sourceUrl = "https://github.com/longyun886/FiiNote/releases/tag/v2.0.24-k3",
            assetFiles = listOf(
                "$ASSET_ROOT/clip_native_write_v2024/ModClip_Native_Write_Kit_v2.0.24.zip"
            ),
            sha256 = mapOf(
                "$ASSET_ROOT/clip_native_write_v2024/ModClip_Native_Write_Kit_v2.0.24.zip"
                    to "00afd2ac883e2d5584e32974d31f592059500fe2ec5f8ad368e4c9fb52b4a808"
            ),
            recommendedForPackages = emptyList(),
            legacy = true
        ),
        ClonePlugin(
            id = "fiinote_v1994_patch",
            label = "随手写 v1.9.94 补丁包（历史基线）",
            description = "空格换行按钮 + 增量还原增强，仅作溯源参考，不建议覆盖现版",
            sourceUrl = "https://github.com/longyun886/fiinote-mod/releases/tag/v1.9.94-patch-pack",
            assetFiles = listOf(
                "$ASSET_ROOT/fiinote_v1994_patch/v1.9.94_IndexMerge.smali",
                "$ASSET_ROOT/fiinote_v1994_patch/v1.9.94_空格换行按钮与增量还原增强.md"
            ),
            sha256 = mapOf(
                "$ASSET_ROOT/fiinote_v1994_patch/v1.9.94_IndexMerge.smali"
                    to "f6ed53ff222bc6c95d34ae8f774733766ad96d045f87c8f99e7ac123ef4546b6",
                "$ASSET_ROOT/fiinote_v1994_patch/v1.9.94_空格换行按钮与增量还原增强.md"
                    to "4776675de63339f241e10e50879cc3789d70b0c526271740d57dec102608587e"
            ),
            recommendedForPackages = emptyList(),
            legacy = true
        )
    )

    fun byId(id: String): ClonePlugin? = ALL.firstOrNull { it.id == id }

    /** Auto-suggest plugins for a target package (never suggests historical baselines). */
    fun recommendedFor(packageName: String): List<String> =
        ALL.filter { plugin ->
            !plugin.legacy &&
                plugin.recommendedForPackages.any { packageName.contains(it, ignoreCase = true) }
        }.map { it.id }

    /**
     * Stages the selected plugins into [payloadDir] and returns the map of
     * ZIP entry name -> staged file, to be merged into PayloadInjector.extraAssets.
     * Every staged file is verified against its SHA-256 before injection.
     */
    fun stage(
        context: Context,
        selectedPluginIds: List<String>,
        targetPackage: String,
        payloadDir: File
    ): PluginStageResult {
        val chosen = selectedPluginIds.mapNotNull { byId(it) }.distinctBy { it.id }
        val stagedAssets = LinkedHashMap<String, File>()
        val pluginsJsonArray = JSONArray()

        for (plugin in chosen) {
            val filesJson = JSONArray()
            for (assetPath in plugin.assetFiles) {
                val bytes = try {
                    context.assets.open(assetPath).use { it.readBytes() }
                } catch (e: IOException) {
                    throw IOException("Missing plugin asset $assetPath (run ci/prepare_payload.sh): ${e.message}", e)
                }
                val digest = sha256Hex(bytes)
                val expected = plugin.sha256[assetPath]
                    ?: throw IllegalStateException("No SHA-256 declared for plugin asset $assetPath")
                if (!digest.equals(expected, ignoreCase = true)) {
                    throw IllegalStateException(
                        "Plugin asset checksum mismatch: $assetPath expected=$expected actual=$digest"
                    )
                }
                // assetPath is "cloneforge/plugins/<id>/<name>".
                val suffix = assetPath.substringAfter("$ASSET_ROOT/${plugin.id}/")
                val outFile = File(payloadDir, "plugins/${plugin.id}/$suffix").apply {
                    parentFile?.mkdirs()
                }
                outFile.writeBytes(bytes)
                val zipEntryName = "${CfConstants.APK_ASSETS_DIR}/plugins/${plugin.id}/$suffix"
                stagedAssets[zipEntryName] = outFile
                filesJson.put(
                    JSONObject()
                        .put("path", zipEntryName)
                        .put("sha256", digest)
                        .put("size", bytes.size.toLong())
                )
            }
            pluginsJsonArray.put(
                JSONObject()
                    .put("id", plugin.id)
                    .put("label", plugin.label)
                    .put("description", plugin.description)
                    .put("source_url", plugin.sourceUrl)
                    .put("legacy", plugin.legacy)
                    .put("files", filesJson)
            )
        }

        // Always write the selection manifest + provenance README so external tools
        // can inspect what was bundled even when the selection is empty.
        val manifest = JSONObject()
            .put("target_package", targetPackage)
            .put("catalog_version", 1)
            .put("selected_plugins", pluginsJsonArray)
        val manifestFile = File(payloadDir, "plugins/selected_plugins.json").apply { parentFile?.mkdirs() }
        manifestFile.writeText(manifest.toString(2), Charsets.UTF_8)
        stagedAssets["${CfConstants.APK_ASSETS_DIR}/plugins/selected_plugins.json"] = manifestFile

        try {
            val provenance = context.assets.open("$ASSET_ROOT/README.md").use { it.readBytes() }
            val readmeFile = File(payloadDir, "plugins/README.md")
            readmeFile.writeBytes(provenance)
            stagedAssets["${CfConstants.APK_ASSETS_DIR}/plugins/README.md"] = readmeFile
        } catch (ignored: IOException) {
            // Provenance note is optional.
        }

        return PluginStageResult(
            extraAssets = stagedAssets,
            manifest = manifest
        )
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }
}

data class PluginStageResult(
    val extraAssets: Map<String, File>,
    val manifest: JSONObject
)
