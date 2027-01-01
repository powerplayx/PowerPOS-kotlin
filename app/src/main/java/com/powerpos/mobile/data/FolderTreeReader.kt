package com.powerpos.mobile.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.powerpos.mobile.domain.FolderImportFolderSource
import com.powerpos.mobile.domain.FolderImportScan
import com.powerpos.mobile.domain.FolderImportScanner
import com.powerpos.mobile.domain.FolderImportSourceFile

/**
 * Reads a folder tree granted by Android's Storage Access Framework. Only the
 * immediate subfolders of the chosen folder are treated as categories; each
 * subfolder's JPG files are returned to the pure scanner for parsing.
 */
class FolderTreeReader(private val context: Context) {
    private data class Entry(val id: String, val name: String, val mime: String)

    fun scan(treeUri: Uri): FolderImportScan {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = runCatching { documentName(resolver, treeUri, rootId) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment.orEmpty().substringAfterLast(':', "")

        val sources = mutableListOf<FolderImportFolderSource>()
        for (child in children(resolver, treeUri, rootId)) {
            if (child.name.startsWith(".")) continue
            if (child.mime != DocumentsContract.Document.MIME_TYPE_DIR) continue
            val files = runCatching { children(resolver, treeUri, child.id) }.getOrElse { emptyList() }
                .asSequence()
                .filter { it.mime != DocumentsContract.Document.MIME_TYPE_DIR }
                .filter { !it.name.startsWith(".") && FolderImportScanner.isJpeg(it.name) }
                .map { FolderImportSourceFile(documentId = it.id, name = it.name) }
                .toList()
            if (files.isNotEmpty()) sources += FolderImportFolderSource(name = child.name, files = files)
        }
        return FolderImportScanner.scan(treeUri.toString(), rootName, sources)
    }

    private fun children(
        resolver: android.content.ContentResolver,
        treeUri: Uri,
        parentDocumentId: String,
    ): List<Entry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val result = mutableListOf<Entry>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2).orEmpty()
                result += Entry(id = id, name = name, mime = mime)
            }
        }
        return result
    }

    private fun documentName(
        resolver: android.content.ContentResolver,
        treeUri: Uri,
        documentId: String,
    ): String? {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return null
    }
}
