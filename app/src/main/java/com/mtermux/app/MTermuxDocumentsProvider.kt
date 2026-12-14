package com.mtermux.app

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import com.mtermux.R
import java.io.File
import java.io.FileNotFoundException

/**
 * Exposes MTermux's `$HOME` directory to Android's Storage Access Framework (SAF)
 * so external file managers and editors can read/write files without root.
 */
class MTermuxDocumentsProvider : DocumentsProvider() {

    private fun homeDir(): File {
        val ctx = context ?: return File("/data/data/com.mtermux/file/home")
        val f = File(ctx.filesDir.parentFile, "file/home")
        if (!f.exists()) f.mkdirs()
        return f
    }

    private fun resolveSafeFile(documentId: String): File {
        val base = homeDir().canonicalFile
        val target = if (documentId == ROOT_DOC_ID || documentId.isBlank()) {
            base
        } else {
            File(documentId).canonicalFile
        }
        val basePath = base.path
        val targetPath = target.path
        if (targetPath != basePath && !targetPath.startsWith("$basePath/")) {
            throw FileNotFoundException("Path outside MTermux home: $documentId")
        }
        return target
    }

    private fun mimeTypeFor(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val name = file.name
        val dot = name.lastIndexOf('.')
        if (dot >= 0 && dot + 1 < name.length) {
            val ext = name.substring(dot + 1).lowercase()
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return "application/octet-stream"
    }

    private fun includeFile(result: MatrixCursor, file: File) {
        var flags = 0
        if (file.isDirectory) {
            if (file.canWrite()) flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        } else if (file.canWrite()) {
            flags = flags or Document.FLAG_SUPPORTS_WRITE
        }
        if (file.parentFile?.canWrite() == true && file.canonicalPath != homeDir().canonicalPath) {
            flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        }
        val row = result.newRow()
        row.add(Document.COLUMN_DOCUMENT_ID, file.canonicalPath)
        row.add(Document.COLUMN_DISPLAY_NAME, if (file.canonicalPath == homeDir().canonicalPath) "MTermux" else file.name)
        row.add(Document.COLUMN_SIZE, if (file.isDirectory) 0L else file.length())
        row.add(Document.COLUMN_MIME_TYPE, mimeTypeFor(file))
        row.add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
        row.add(Document.COLUMN_FLAGS, flags)
        row.add(Document.COLUMN_ICON, R.mipmap.ic_launcher)
    }

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val base = homeDir()
        val row = result.newRow()
        row.add(Root.COLUMN_ROOT_ID, ROOT_ID)
        row.add(Root.COLUMN_DOCUMENT_ID, base.canonicalPath)
        row.add(Root.COLUMN_TITLE, "MTermux")
        row.add(Root.COLUMN_SUMMARY, base.canonicalPath)
        row.add(
            Root.COLUMN_FLAGS,
            Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY
        )
        row.add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
        row.add(Root.COLUMN_MIME_TYPES, "*/*")
        row.add(Root.COLUMN_AVAILABLE_BYTES, base.usableSpace)
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        includeFile(result, resolveSafeFile(documentId))
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val parent = resolveSafeFile(parentDocumentId)
        parent.listFiles()
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            ?.forEach { child -> includeFile(result, child) }
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = resolveSafeFile(documentId)
        val accessMode = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, accessMode)
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = resolveSafeFile(parentDocumentId)
        val cleanName = displayName.replace('/', '_').ifBlank { "untitled" }
        var file = File(parent, cleanName)
        var idx = 1
        while (file.exists()) {
            file = File(parent, "${cleanName}_$idx")
            idx++
        }
        val ok = if (mimeType == Document.MIME_TYPE_DIR) file.mkdir() else file.createNewFile()
        if (!ok) throw FileNotFoundException("Failed to create $cleanName")
        return file.canonicalPath
    }

    override fun deleteDocument(documentId: String) {
        val file = resolveSafeFile(documentId)
        if (file.canonicalPath == homeDir().canonicalPath) {
            throw FileNotFoundException("Cannot delete MTermux home root")
        }
        if (!file.deleteRecursively()) {
            throw FileNotFoundException("Failed to delete $documentId")
        }
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val src = resolveSafeFile(documentId)
        val cleanName = displayName.replace('/', '_').ifBlank { src.name }
        val dst = File(src.parentFile ?: homeDir(), cleanName)
        if (!src.renameTo(dst)) {
            throw FileNotFoundException("Failed to rename $documentId to $cleanName")
        }
        return dst.canonicalPath
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        return try {
            val parent = resolveSafeFile(parentDocumentId).canonicalPath
            val child = resolveSafeFile(documentId).canonicalPath
            child == parent || child.startsWith("$parent/")
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val ROOT_ID = "mtermux_home"
        private const val ROOT_DOC_ID = "mtermux_home_root"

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
            Document.COLUMN_SIZE,
            Document.COLUMN_ICON
        )
    }
}
