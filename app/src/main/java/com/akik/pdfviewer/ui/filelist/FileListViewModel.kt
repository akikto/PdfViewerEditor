package com.akik.pdfviewer.ui.filelist

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FileListViewModel(
    private val repository: PdfRepository
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val renameTarget = MutableStateFlow<PdfFile?>(null)
    private val renameError = MutableStateFlow<RenameError?>(null)
    private val userMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FileListUiState> = combine(
        repository.pdfFiles,
        isLoading,
        renameTarget,
        renameError,
        userMessage
    ) { files, loading, target, error, message ->
        FileListUiState(
            files = files,
            isLoading = loading,
            renameTarget = target,
            renameError = error,
            userMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FileListUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            isLoading.value = true
            repository.refresh()
            isLoading.value = false
        }
    }

    fun importPdf(uri: Uri, suggestedName: String?) {
        viewModelScope.launch {
            isLoading.value = true
            val result = repository.importPdf(uri, suggestedName)
            isLoading.value = false
            userMessage.value = if (result.isSuccess) {
                null // Success is visible immediately as a new list item; no extra toast needed.
            } else {
                result.exceptionOrNull()?.message ?: "Import failed"
            }
        }
    }

    fun startRename(pdfFile: PdfFile) {
        renameError.value = null
        renameTarget.value = pdfFile
    }

    fun cancelRename() {
        renameTarget.value = null
        renameError.value = null
    }

    fun confirmRename(newName: String) {
        val target = renameTarget.value ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            renameError.value = RenameError.EMPTY_NAME
            return
        }

        viewModelScope.launch {
            val result = repository.renamePdf(target, trimmed)
            if (result.isSuccess) {
                renameTarget.value = null
                renameError.value = null
            } else {
                renameError.value = RenameError.DUPLICATE_NAME
            }
        }
    }

    fun getShareUri(pdfFile: PdfFile) = repository.getShareableUri(pdfFile)

    fun consumeUserMessage() {
        userMessage.value = null
    }
}
