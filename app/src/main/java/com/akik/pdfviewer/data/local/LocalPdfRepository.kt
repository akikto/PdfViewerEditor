package com.akik.pdfviewer.data.local

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.akik.pdfviewer.domain.model.PdfCategory
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [PdfRepository] backed by files in app-private storage ([PdfStorage]).
 *
 * No database is used at this stage: the filesystem itself is the source of
 * truth, which keeps the foundation simple. A metadata store (e.g. Room) can
 * be layered in later without changing this class's public contract.
 */
class LocalPdfRepository(
    context: Context,
    private val storage: PdfStorage = PdfStorage(context.applicationContext.filesDir)
) : PdfRepository {

    private val appContext = context.applicationContext
    private val authority = "${appContext.packageName}.fileprovider"

    private val _pdfFiles = MutableStateFlow<List<PdfFile>>(emptyList())
    override val pdfFiles: StateFlow<List<PdfFile>> = _pdfFiles.asStateFlow()

    override suspend fun refresh() {
        withContext(Dispatchers.IO) {
            val files = storage.listPdfFiles().map { it.toPdfFile() }
            _pdfFiles.value = files
        }
    }

    override suspend fun importPdf(
        sourceUri: Uri,
        suggestedName: String?,
        category: PdfCategory
    ): Result<PdfFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseName = suggestedName
                    ?.trim()
                    ?.let { name ->
                        if (name.endsWith(".pdf", ignoreCase = true)) name.dropLast(4) else name
                    }
                    ?.trim()
                    ?.ifBlank { null }
                    ?: "Imported PDF"
                val targetFile = storage.uniqueFileFor(baseName, category)

                try {
                    appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                        targetFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Unable to open the selected file")

                    require(PdfStorage.looksLikePdf(targetFile)) { "The selected file is not a valid PDF" }
                } catch (e: Throwable) {
                    // Never leave a half-copied or non-PDF file in the list.
                    targetFile.delete()
                    throw e
                }

                targetFile.toPdfFile().also { refresh() }
            }
        }

    override suspend fun renamePdf(pdfFile: PdfFile, newDisplayName: String): Result<PdfFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val currentFile = File(pdfFile.id)
                require(currentFile.exists()) { "File no longer exists" }

                val targetFile = storage.resolveFile(newDisplayName, storage.categoryOf(currentFile))
                require(!targetFile.exists() || targetFile == currentFile) {
                    "A file with this name already exists"
                }

                if (targetFile != currentFile) {
                    val renamed = currentFile.renameTo(targetFile)
                    require(renamed) { "Rename failed" }
                }

                targetFile.toPdfFile().also { refresh() }
            }
        }

    override suspend fun deletePdf(pdfFile: PdfFile): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(pdfFile.id)
                // Only ever delete files inside the app's own PDF folders.
                require(storage.isManaged(file)) {
                    "This file is not managed by the app"
                }
                if (file.exists()) {
                    require(file.delete()) { "Could not delete the file" }
                }
                refresh()
            }
        }

    override suspend fun moveToCategory(pdfFile: PdfFile, category: PdfCategory): Result<PdfFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val currentFile = File(pdfFile.id)
                require(currentFile.exists()) { "File no longer exists" }
                require(storage.isManaged(currentFile)) { "This file is not managed by the app" }
                if (storage.categoryOf(currentFile) == category) return@runCatching currentFile.toPdfFile()

                val targetFile = storage.uniqueFileFor(currentFile.nameWithoutExtension, category)
                if (!currentFile.renameTo(targetFile)) {
                    // renameTo can fail across mount points; fall back to copy + delete.
                    currentFile.copyTo(targetFile)
                    currentFile.delete()
                }
                targetFile.toPdfFile().also { refresh() }
            }
        }

    override fun getFile(pdfFile: PdfFile): File = File(pdfFile.id)

    override fun getShareableUri(pdfFile: PdfFile): Uri =
        FileProvider.getUriForFile(appContext, authority, getFile(pdfFile))

    private fun File.toPdfFile(): PdfFile = PdfFile(
        id = absolutePath,
        displayName = nameWithoutExtension,
        sizeBytes = length(),
        lastModified = lastModified(),
        category = storage.categoryOf(this)
    )
}
