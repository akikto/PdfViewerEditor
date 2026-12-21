package com.akik.pdfviewer.domain.repository

import android.net.Uri
import com.akik.pdfviewer.domain.model.PdfCategory
import com.akik.pdfviewer.domain.model.PdfFile
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Single source of truth for PDFs kept in this app's local storage folder.
 *
 * This is the seam the planned features (Edit, Split, Merge, Crop, Scan to PDF,
 * Add text) will build on: they will read/write files through this contract
 * instead of touching the filesystem directly, so storage, listing, rename and
 * share behavior stays consistent across every feature.
 */
interface PdfRepository {

    /** Current list of local PDFs, kept up to date after every write operation. */
    val pdfFiles: StateFlow<List<PdfFile>>

    /** Re-reads the local PDFs folder and refreshes [pdfFiles]. */
    suspend fun refresh()

    /**
     * Copies the document at [sourceUri] (e.g. from a system file picker) into
     * local storage. Returns the newly imported [PdfFile] on success.
     */
    suspend fun importPdf(
        sourceUri: Uri,
        suggestedName: String?,
        category: PdfCategory = PdfCategory.DOCUMENT
    ): Result<PdfFile>

    /** Moves [pdfFile] to another shelf (PDFs / Scans / Books), keeping its name if possible. */
    suspend fun moveToCategory(pdfFile: PdfFile, category: PdfCategory): Result<PdfFile>

    /** Renames [pdfFile] to [newDisplayName] (the `.pdf` extension is managed automatically). */
    suspend fun renamePdf(pdfFile: PdfFile, newDisplayName: String): Result<PdfFile>

    /** Permanently deletes [pdfFile] from local storage. */
    suspend fun deletePdf(pdfFile: PdfFile): Result<Unit>

    /** Returns the raw [File] on disk for a given [pdfFile], for rendering or editing. */
    fun getFile(pdfFile: PdfFile): File

    /** Returns a shareable/openable content [Uri] for [pdfFile], backed by a FileProvider. */
    fun getShareableUri(pdfFile: PdfFile): Uri
}
