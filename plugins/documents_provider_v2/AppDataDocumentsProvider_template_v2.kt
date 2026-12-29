package com.example.yourapp.data.provider

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException

/**
 * ============================================================================
 *  AppDataDocumentsProvider — 可复用模板 v2
 *  Supersedes the v1 template shipped with Zip2Git v2.10.0.
 *
 *  v2 changes vs v1 (extracted from Zip2Git v2.13.0):
 *   - Root titles aligned to "$appLabel · <suffix>" — every root uses the
 *     same template so file-manager bookmark derivation never falls back to
 *     the package name (v1 had one bare-appLabel root that collided).
 *   - Document IDs are opaque Chinese aliases ("zip2git·缓存" etc.) instead
 *     of raw absolute paths. MT 管理器 derives the bookmark name from the
 *     last URI segment = doc id; aliases give readable Chinese bookmark names
 *     WITHOUT renaming any real directory (renaming would break the app's
 *     path assumptions). Map them back in [rootAliasFor].
 *   - deleteDocument / renameDocument refuse to operate on root aliases —
 *     a file manager can't accidentally rename cacheDir/your_data and break
 *     the app.
 *   - COLUMN_SUMMARY expanded to a full "path · what's inside · cleanup
 *     behaviour · what you can do" sentence so the picker list reads like a
 *     tiny manual.
 *   - Comprehensive KDoc on every member.
 *
 *  v1 (still on the v2.10.0 release as `AppDataDocumentsProvider_template.kt`)
 *  remains valid for the basics; v2 is the recommended starting point.
 * ============================================================================
 *
 *  ── 集成三步 ──────────────────────────────────────────────────────────────
 *  1) AndroidManifest.xml — inside <application>, AFTER your activities:
 *
 *     <provider
 *         android:name=".data.provider.AppDataDocumentsProvider"
 *         android:authorities="${applicationId}.appdata.documents"
 *         android:exported="true"
 *         android:grantUriPermissions="true"
 *         android:permission="android.permission.MANAGE_DOCUMENTS">
 *         <intent-filter>
 *             <action android:name="android.content.action.DOCUMENTS_PROVIDER" />
 *         </intent-filter>
 *     </provider>
 *
 *     ⚠ action 名是 android.content.action.DOCUMENTS_PROVIDER（content，不是
 *     intent——写错一个词，第三方文件管理器永远枚举不到你，且不报错）。
 *     ⚠ android:permission="MANAGE_DOCUMENTS" 不能删：DocumentsProvider
 *       .attachInfo() 在 framework 层强制校验，删掉 = 启动即崩
 *       （SecurityException: Provider must be protected by MANAGE_DOCUMENTS）。
 *
 *  2) 把本文件的 package / authorities 改成你的；ROOTS 里按需增删目录；
 *     DOC_ID_* 别名按需改成你想要的书签名（中文/英文均可，doc id 是不透明字符串）。
 *  3) 无需任何运行时权限 —— provider 跑在你自己的进程里，读写的是自家私有目录。
 *
 *  ── 五条硬教训（Zip2Git v1→v2.13 踩坑记录）────────────────────────────────
 *  ① MANAGE_DOCUMENTS 是硬墙：第三方 app 不能直接 query 你的 provider，只有
 *     系统 DocumentsUI（持权限）可以。这不是 bug，是安全设计。app 内浏览
 *     自己的目录请直接用 java.io.File，别绕 provider。
 *  ② intent-filter action 名必须逐字正确（见上）。MT 管理器枚举"文档提供器"
 *     列表 = PackageManager 按 Intent("android.content.action.DOCUMENTS_PROVIDER")
 *     查询，拼错 = 隐身。
 *  ③ 多个 root 的 COLUMN_TITLE 必须同一模板（"应用名 · 目录标识"）。某个
 *     root 落掉后缀，文件管理器派生书签名时会 fallback 到包名，不同 root
 *     的 fallback 互相撞名 → "唯独这个目录添加不上"。
 *  ④ 想让书签显示中文名：把 root 的 COLUMN_DOCUMENT_ID 设成中文别名（doc id
 *     是不透明字符串，fileFor() 负责映射回真实目录）。MT 管理器的书签名取自
 *     tree URI 最后一段 = doc id。真实目录名不用改，零风险。
 *  ⑤ 单文件分享（ACTION_SEND）用 androidx FileProvider 补充；DocumentsProvider
 *     管目录浏览，FileProvider 管单文件 content:// 授权。两者互补。
 * ============================================================================
 */
class AppDataDocumentsProvider : DocumentsProvider() {

    companion object {
        // Root ids — stable identifiers for the system picker (never shown to
        // the user directly; the user sees COLUMN_TITLE / COLUMN_SUMMARY).
        private const val ROOT_ID_PRIMARY = "primary_data"
        private const val ROOT_ID_SECONDARY = "secondary_data"

        // v2 trick: opaque aliases used as DOCUMENT_ID for the roots. MT 管理
        // 器 derives its bookmark name from the last URI segment = doc id, so
        // aliases give readable bookmark names without renaming real dirs.
        // Change these to whatever you want the bookmark to read.
        private const val DOC_ID_PRIMARY = "yourapp·主目录"
        private const val DOC_ID_SECONDARY = "yourapp·次目录"

        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_AVAILABLE_BYTES
        )

        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE
        )
    }

    // ------------------------------------------------------------------
    // Directories to expose — EDIT THESE (context is available after attachInfo).
    // Each getter creates the directory on first access so the picker never
    // shows an empty root before the app has written anything.
    // ------------------------------------------------------------------
    private val primaryRoot: File get() = File(context!!.filesDir, "your_data").apply { if (!exists()) mkdirs() }
    private val secondaryRoot: File get() = File(context!!.cacheDir, "your_cache").apply { if (!exists()) mkdirs() }

    // ------------------------------------------------------------------
    // Roots
    // ------------------------------------------------------------------

    /** Called once when the provider is attached. Returning true is enough —
     *  there's no global state to set up; every directory is created lazily by
     *  its getter. */
    override fun onCreate(): Boolean = true

    /** Reports the four (or N) roots to the system. Each root must set at least
     *  COLUMN_ROOT_ID, COLUMN_DOCUMENT_ID, COLUMN_TITLE and COLUMN_ICON; the
     *  others improve the picker UX. COLUMN_TITLE MUST follow the same
     *  "$appLabel · <suffix>" template for every root (see lesson ③). */
    override fun queryRoots(projection: Array<String>?): Cursor {
        val proj = projection ?: DEFAULT_ROOT_PROJECTION
        val cursor = MatrixCursor(proj)
        val appLabel = context!!.getString(context!!.applicationInfo.labelRes)

        // Root 1 — title template MUST be "$appLabel · <标识>" for every root.
        cursor.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID_PRIMARY)
            add(Root.COLUMN_DOCUMENT_ID, DOC_ID_PRIMARY)          // ← alias, not a path
            add(Root.COLUMN_TITLE, "$appLabel · 主目录")
            add(Root.COLUMN_SUMMARY, "files/your_data · 应用持久数据，系统永不清理；放配置/数据库/导出文件等")
            add(Root.COLUMN_FLAGS,
                Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY)
            add(Root.COLUMN_ICON, context!!.applicationInfo.icon)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, primaryRoot.freeSpace)
        }

        // Root 2 — same template, same structure.
        cursor.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID_SECONDARY)
            add(Root.COLUMN_DOCUMENT_ID, DOC_ID_SECONDARY)
            add(Root.COLUMN_TITLE, "$appLabel · 次目录")
            add(Root.COLUMN_SUMMARY, "cache/your_cache · 临时缓存，系统低存储时可能被清理；放可重建的中间产物")
            add(Root.COLUMN_FLAGS,
                Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY)
            add(Root.COLUMN_ICON, context!!.applicationInfo.icon)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, secondaryRoot.freeSpace)
        }
        return cursor
    }

    // ------------------------------------------------------------------
    // Documents
    // ------------------------------------------------------------------

    /** Returns metadata for ONE document. The system calls this when a file
     *  manager opens a folder and needs to resolve its id, or when validating
     *  a tree URI. */
    override fun queryDocument(documentId: String, projection: Array<String>?): Cursor {
        val proj = projection ?: DEFAULT_DOCUMENT_PROJECTION
        val cursor = MatrixCursor(proj)
        val file = fileFor(documentId) ?: throw FileNotFoundException("No file for $documentId")
        includeDocument(cursor, file, documentId)
        return cursor
    }

    /** Lists the children of a directory. The system picker calls this every
     *  time the user navigates into a folder. Sort: directories first, then
     *  files, newest first within each group — matches what users expect from
     *  a file manager. */
    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<String>?,
        sortOrder: String?
    ): Cursor {
        val proj = projection ?: DEFAULT_DOCUMENT_PROJECTION
        val cursor = MatrixCursor(proj)
        val parent = fileFor(parentDocumentId) ?: throw FileNotFoundException("No dir for $parentDocumentId")
        val children = parent.listFiles()
        if (children != null) {
            children.sortedWith(
                compareByDescending<File> { it.isDirectory }
                    .thenByDescending { it.lastModified() }
            ).forEach { includeDocument(cursor, it, docIdFor(it)) }
        }
        return cursor
    }

    /** Opens a file for read/write. The mode string follows POSIX conventions
     *  ("r", "rw", "rwt"…); ParcelFileDescriptor.parseMode converts it. */
    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = fileFor(documentId) ?: throw FileNotFoundException("No file for $documentId")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    /** Creates a new file or directory under [parentDocumentId]. The system
     *  picker's "new folder" / "save as" actions route here. Returns the new
     *  document id (the absolute path of the created file). */
    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = fileFor(parentDocumentId) ?: throw FileNotFoundException("No dir for $parentDocumentId")
        val file = File(parent, displayName)
        if (mimeType == Document.MIME_TYPE_DIR) file.mkdirs() else file.createNewFile()
        return docIdFor(file)
    }

    /** Deletes a file. v2: root aliases are NOT deletable — deleting one would
     *  remove the directory the app depends on (e.g. cacheDir/your_cache),
     *  breaking the app. The guard throws so the file manager shows the error
     *  instead of silently succeeding. */
    override fun deleteDocument(documentId: String) {
        if (isRootAlias(documentId)) {
            throw FileNotFoundException("Cannot delete a root / 不能删除根目录")
        }
        val file = fileFor(documentId) ?: throw FileNotFoundException("No file for $documentId")
        if (!file.delete() && file.exists()) {
            throw FileNotFoundException("Failed to delete $documentId")
        }
    }

    /** Renames a file. v2: root aliases are NOT renameable — renaming
     *  cacheDir/your_cache would break the app. Without this override MT shows
     *  rename greyed out / silently fails. */
    override fun renameDocument(documentId: String, displayName: String): String {
        if (isRootAlias(documentId)) {
            throw FileNotFoundException("Cannot rename a root / 不能重命名根目录")
        }
        val file = fileFor(documentId) ?: throw FileNotFoundException("No file for $documentId")
        val target = File(file.parentFile, displayName)
        if (!file.renameTo(target)) {
            throw FileNotFoundException("Failed to rename $documentId to $displayName")
        }
        return docIdFor(target)
    }

    /** Returns the MIME type for a document. Directories are always
     *  `vnd.android.document/directory`; files get their type from the file
     *  extension via MimeTypeMap, falling back to `application/octet-stream`. */
    override fun getDocumentType(documentId: String): String {
        val file = fileFor(documentId) ?: throw FileNotFoundException("No file for $documentId")
        return mimeFor(file)
    }

    /** Reports whether [documentId] is a descendant of [parentDocumentId]. The
     *  system uses this when validating tree URIs granted to other apps — a
     *  tree grant only covers descendants of the granted root. */
    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val parent = fileFor(parentDocumentId) ?: return false
        val child = fileFor(documentId) ?: return false
        return child.canonicalPath.startsWith(parent.canonicalPath + File.separator)
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** Regular files use their absolute path as doc id (stable across restarts,
     *  survives process death). Root aliases are the special Chinese strings. */
    private fun docIdFor(file: File): String = file.absolutePath

    /** Resolves a document id to a File. Root aliases are mapped first; absolute
     *  paths then go through the path-traversal guard. Returns null for anything
     *  that escapes `context.dataDir` — the caller treats null as
     *  FileNotFoundException, which is exactly what a file manager expects. */
    private fun fileFor(documentId: String): File? {
        // Root aliases first — opaque ids mapped back by rootAliasFor().
        rootAliasFor(documentId)?.let { return it }
        val f = File(documentId)
        // Path-traversal guard: only allow access under the app's own data dir.
        val dataPath = context!!.dataDir.canonicalPath
        return try {
            val canonical = f.canonicalFile
            if (canonical.canonicalPath == dataPath ||
                canonical.canonicalPath.startsWith(dataPath + File.separator)
            ) canonical else null
        } catch (e: Exception) {
            null
        }
    }

    /** Maps the opaque root aliases back to their directories. Add a line per
     *  root you expose. */
    private fun rootAliasFor(documentId: String): File? = when (documentId) {
        DOC_ID_PRIMARY -> primaryRoot
        DOC_ID_SECONDARY -> secondaryRoot
        else -> null
    }

    /** True iff [documentId] is one of the root aliases. Used by delete/rename
     *  to refuse operating on roots. */
    private fun isRootAlias(documentId: String): Boolean =
        documentId == DOC_ID_PRIMARY || documentId == DOC_ID_SECONDARY

    /** Adds one row to the cursor describing [file]. Flags advertise what the
     *  caller can do: directories support create, writable files support write
     *  AND delete. The display name for root aliases is the alias itself so
     *  the breadcrumb / MT bookmark shows the Chinese name. */
    private fun includeDocument(cursor: MatrixCursor, file: File, documentId: String) {
        var flags = 0
        if (file.isDirectory) {
            flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        } else if (file.canWrite()) {
            flags = flags or Document.FLAG_SUPPORTS_WRITE
        }
        if (file.canWrite()) flags = flags or Document.FLAG_SUPPORTS_DELETE

        cursor.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, documentId)
            add(Document.COLUMN_MIME_TYPE, mimeFor(file))
            add(Document.COLUMN_DISPLAY_NAME, displayNameFor(file, documentId))
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
            add(Document.COLUMN_SIZE, if (file.isFile) file.length() else null)
        }
    }

    /** MIME type for a file. Directories → DIR; files → extension lookup. */
    private fun mimeFor(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val ext = file.name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    /** Root aliases render with their alias name everywhere (picker breadcrumb,
     *  MT bookmarks); regular files keep their real name. */
    private fun displayNameFor(file: File, documentId: String): String = when (documentId) {
        DOC_ID_PRIMARY -> DOC_ID_PRIMARY
        DOC_ID_SECONDARY -> DOC_ID_SECONDARY
        else -> file.name
    }
}
