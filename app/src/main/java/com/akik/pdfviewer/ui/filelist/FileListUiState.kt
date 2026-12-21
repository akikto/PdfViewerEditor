package com.akik.pdfviewer.ui.filelist

import com.akik.pdfviewer.domain.model.PdfFile

data class FileListUiState(
    /** Files after applying [searchQuery]. */
    val files: List<PdfFile> = emptyList(),
    /** True when there are no PDFs at all (as opposed to no search matches). */
    val hasNoFilesAtAll: Boolean = true,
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
