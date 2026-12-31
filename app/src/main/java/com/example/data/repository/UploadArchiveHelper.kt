package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

enum class UploadSourceType {
    FILES, FOLDER, ZIP
}

enum class SkipReason {
    IGNORED_METADATA,
    TOO_LARGE,
    BATCH_LIMIT,
    UNSAFE_PATH,
    UNREADABLE
}

data class SkippedUploadFile(
    val path: String,
    val reason: SkipReason,
    val sizeBytes: Long = -1L
)

data class PickedUploadFile(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val rawRelativePath: String,
    val sizeBytes: Long,
    val sourceType: UploadSourceType = UploadSourceType.FILES,
    val localTempPath: String? = null
)

data class ScanResult(
    val files: List<PickedUploadFile>,
    val skippedFiles: List<SkippedUploadFile> = emptyList(),
    val skippedCount: Int = skippedFiles.size
)

object UploadArchiveHelper {

    const val MAX_BATCH_FILES = 250
    const val MAX_SINGLE_FILE_BYTES = 25L * 1024L * 1024L // 25 MB safe GitHub blob limit
    const val MAX_SKIPPED_DETAILS = 300

    private val IGNORED_NAMES = setOf(".DS_Store", "Thumbs.db", "desktop.ini")
    private val IGNORED_DIRS = setOf(".git", "__MACOSX")

    /**
     * Normalizes a zip or tree relative path and protects against Zip Slip / traversal.
     * Returns null if the path is unsafe, empty, or belongs to ignored metadata directories.
     */
    fun sanitizeRelativePath(raw: String): String? {
        return classifyRelativePath(raw).first
    }

    /**
     * Normalizes a relative path and returns either (sanitizedPath, null)
     * or (null, skipReason) when the entry is ignored or unsafe.
     */
    fun classifyRelativePath(raw: String): Pair<String?, SkipReason?> {
        val normalized = raw
            .replace('\\', '/')
            .trim()
            .trimStart('/')
        if (normalized.isEmpty() || normalized.endsWith('/')) return null to SkipReason.UNSAFE_PATH

        val segments = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty()) return null to SkipReason.UNSAFE_PATH

        if (segments.any { it == ".." }) return null to SkipReason.UNSAFE_PATH
        if (segments.any { it in IGNORED_DIRS }) return null to SkipReason.IGNORED_METADATA
        if (segments.last() in IGNORED_NAMES) return null to SkipReason.IGNORED_METADATA

        return segments.joinToString("/") to null
    }

    /**
     * Checks whether all nested paths share the exact same single top-level directory segment.
     */
    fun hasSharedRootFolder(files: List<PickedUploadFile>): Boolean {
        val candidates = files.filter { it.sourceType != UploadSourceType.FILES }
        if (candidates.isEmpty()) return false
        val firstSegments = candidates.mapNotNull { file ->
            val slashIdx = file.rawRelativePath.indexOf('/')
            if (slashIdx <= 0) return false
            file.rawRelativePath.substring(0, slashIdx)
        }
        return firstSegments.size == candidates.size && firstSegments.toSet().size == 1
    }

    /**
     * Computes the final relative path inside the repository target directory.
     */
    fun resolveRelativePath(
        file: PickedUploadFile,
        includeRootFolder: Boolean,
        canStripRoot: Boolean
    ): String {
        if (file.sourceType == UploadSourceType.FILES || includeRootFolder || !canStripRoot) {
            return file.rawRelativePath
        }
        val slashIdx = file.rawRelativePath.indexOf('/')
        return if (slashIdx > 0 && slashIdx < file.rawRelativePath.lastIndex) {
            file.rawRelativePath.substring(slashIdx + 1)
        } else {
            file.rawRelativePath
        }
    }

    suspend fun scanDocumentTree(
        context: Context,
        treeUri: Uri
    ): ScanResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)

        val rootName = queryDisplayName(context, rootDocUri)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "/" && it != "." }
            ?: rootDocId.substringAfterLast(':').substringAfterLast('/').ifEmpty { "folder" }

        val collected = mutableListOf<PickedUploadFile>()
        val skippedFiles = mutableListOf<SkippedUploadFile>()
        var skippedTotal = 0

        fun recordSkip(path: String, reason: SkipReason, sizeBytes: Long = -1L) {
            skippedTotal++
            if (skippedFiles.size < MAX_SKIPPED_DETAILS) {
                skippedFiles.add(SkippedUploadFile(path = path, reason = reason, sizeBytes = sizeBytes))
            }
        }

        fun walk(parentDocId: String, prefixPath: String) {
            if (collected.size >= MAX_BATCH_FILES) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    if (idCol < 0 || nameCol < 0 || mimeCol < 0) continue

                    val docId = cursor.getString(idCol) ?: continue
                    val displayName = cursor.getString(nameCol) ?: continue
                    val mimeType = cursor.getString(mimeCol) ?: ""
                    val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                        cursor.getLong(sizeCol)
                    } else {
                        -1L
                    }
                    val nextRelPath = if (prefixPath.isEmpty()) displayName else "$prefixPath/$displayName"

                    if (collected.size >= MAX_BATCH_FILES) {
                        val label = if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) "$nextRelPath/" else nextRelPath
                        recordSkip(label, SkipReason.BATCH_LIMIT, sizeBytes)
                        continue
                    }

                    if (displayName in IGNORED_NAMES || displayName in IGNORED_DIRS) {
                        val label = if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) "$nextRelPath/" else nextRelPath
                        recordSkip(label, SkipReason.IGNORED_METADATA, sizeBytes)
                        continue
                    }

                    if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(docId, nextRelPath)
                    } else {
                        if (sizeBytes > MAX_SINGLE_FILE_BYTES) {
                            recordSkip(nextRelPath, SkipReason.TOO_LARGE, sizeBytes)
                            continue
                        }
                        val (sanitized, reason) = classifyRelativePath(nextRelPath)
                        if (sanitized == null) {
                            recordSkip(nextRelPath, reason ?: SkipReason.UNSAFE_PATH, sizeBytes)
                            continue
                        }
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        collected.add(
                            PickedUploadFile(
                                id = docUri.toString(),
                                uri = docUri,
                                fileName = displayName,
                                rawRelativePath = sanitized,
                                sizeBytes = sizeBytes,
                                sourceType = UploadSourceType.FOLDER
                            )
                        )
                    }
                }
            }
        }

        walk(rootDocId, rootName)
        ScanResult(
            files = collected,
            skippedFiles = skippedFiles,
            skippedCount = skippedTotal
        )
    }

    suspend fun extractZipToQueue(
        context: Context,
        zipUri: Uri
    ): ScanResult = withContext(Dispatchers.IO) {
        val batchDir = File(context.cacheDir, "gitforge_zip_${UUID.randomUUID()}")
        if (!batchDir.mkdirs() && !batchDir.exists()) {
            throw IllegalStateException("Не вдалося створити тимчасову папку для ZIP")
        }

        val canonicalBatchPath = batchDir.canonicalPath
        val extracted = mutableListOf<PickedUploadFile>()
        val skippedFiles = mutableListOf<SkippedUploadFile>()
        var skippedTotal = 0
        var anyValidZipEntry = false

        fun recordSkip(path: String, reason: SkipReason, sizeBytes: Long = -1L) {
            skippedTotal++
            if (skippedFiles.size < MAX_SKIPPED_DETAILS) {
                skippedFiles.add(SkippedUploadFile(path = path, reason = reason, sizeBytes = sizeBytes))
            }
        }

        try {
            val input = context.contentResolver.openInputStream(zipUri)
                ?: throw IllegalStateException("Не вдалося відкрити вибраний ZIP-архів")

            input.use { rawStream ->
                ZipInputStream(rawStream).use { zis ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        anyValidZipEntry = true

                        if (entry.isDirectory) {
                            zis.closeEntry()
                            continue
                        }

                        val rawName = entry.name.replace('\\', '/')
                        val entrySize = entry.size

                        if (extracted.size >= MAX_BATCH_FILES) {
                            recordSkip(rawName, SkipReason.BATCH_LIMIT, entrySize)
                            zis.closeEntry()
                            continue
                        }

                        val (sanitizedPath, skipReason) = classifyRelativePath(entry.name)
                        if (sanitizedPath == null) {
                            recordSkip(rawName, skipReason ?: SkipReason.UNSAFE_PATH, entrySize)
                            zis.closeEntry()
                            continue
                        }

                        val outFile = File(batchDir, sanitizedPath)
                        if (!outFile.canonicalPath.startsWith(canonicalBatchPath + File.separator)) {
                            // Zip Slip attempt — skip safely
                            recordSkip(rawName, SkipReason.UNSAFE_PATH, entrySize)
                            zis.closeEntry()
                            continue
                        }

                        outFile.parentFile?.mkdirs()

                        var bytesWritten = 0L
                        var exceededLimit = false
                        FileOutputStream(outFile).use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read == -1) break
                                bytesWritten += read
                                if (bytesWritten > MAX_SINGLE_FILE_BYTES) {
                                    exceededLimit = true
                                    break
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                        zis.closeEntry()

                        if (exceededLimit) {
                            outFile.delete()
                            recordSkip(sanitizedPath, SkipReason.TOO_LARGE, if (entrySize > bytesWritten) entrySize else bytesWritten)
                            continue
                        }

                        val fileName = sanitizedPath.substringAfterLast('/')
                        extracted.add(
                            PickedUploadFile(
                                id = "zip:${outFile.absolutePath}",
                                uri = Uri.fromFile(outFile),
                                fileName = fileName,
                                rawRelativePath = sanitizedPath,
                                sizeBytes = bytesWritten,
                                sourceType = UploadSourceType.ZIP,
                                localTempPath = outFile.absolutePath
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            cleanupTempFiles(extracted)
            batchDir.deleteRecursively()
            throw IllegalStateException(
                e.localizedMessage ?: "Помилка розпакування ZIP-архіву",
                e
            )
        }

        if (!anyValidZipEntry) {
            batchDir.deleteRecursively()
            throw IllegalStateException("Вибраний файл не є коректним ZIP-архівом або він порожній")
        }

        ScanResult(
            files = extracted,
            skippedFiles = skippedFiles,
            skippedCount = skippedTotal
        )
    }

    fun cleanupTempFiles(files: List<PickedUploadFile>) {
        val batchDirs = mutableSetOf<File>()
        files.forEach { file ->
            val tempPath = file.localTempPath ?: return@forEach
            runCatching {
                val f = File(tempPath)
                if (f.exists()) f.delete()
                // Track ancestor directory directly inside cacheDir (gitforge_zip_*)
                var parent = f.parentFile
                while (parent != null && !parent.name.startsWith("gitforge_zip_")) {
                    parent = parent.parentFile
                }
                if (parent != null && parent.name.startsWith("gitforge_zip_")) {
                    batchDirs.add(parent)
                }
            }
        }
        batchDirs.forEach { dir ->
            runCatching {
                if (dir.exists() && dir.walkTopDown().none { it.isFile }) {
                    dir.deleteRecursively()
                }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
