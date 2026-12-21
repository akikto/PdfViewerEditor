package com.akik.pdfviewer.ui.filelist

import com.akik.pdfviewer.domain.model.PdfCategory
import com.akik.pdfviewer.domain.model.PdfFile

data class FileListUiState(
    /** Files after applying [selectedCategory] and [searchQuery]. */
    val files: List<PdfFile> = emptyList(),
    /** True when there are no PDFs at all (as opposed to none in the current filter). */
    val hasNoFilesAtAll: Boolean = true,
    /** Number of files on each shelf, for the home screen category cards. */
    val countsByCategory: Map<PdfCategory, Int> = emptyMap(),
    val totalCount: Int = 0,
    /** null = show every category. */
    val selectedCategory: PdfCategory? = null,
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val renameTarget: PdfFile? = null,
    val renameError: RenameError? = null,
    val deleteTarget: PdfFile? = null,
    val userMessage: String? = null
)

enum class RenameError {
    EMPTY_NAME,
    DUPLICATE_NAME,
    FAILED
}
