package com.akik.pdfviewer.ui.filelist

import com.akik.pdfviewer.domain.model.PdfFile

data class FileListUiState(
    val files: List<PdfFile> = emptyList(),
    val isLoading: Boolean = false,
    val renameTarget: PdfFile? = null,
    val renameError: RenameError? = null,
    val userMessage: String? = null
)

enum class RenameError {
    EMPTY_NAME,
    DUPLICATE_NAME
}
