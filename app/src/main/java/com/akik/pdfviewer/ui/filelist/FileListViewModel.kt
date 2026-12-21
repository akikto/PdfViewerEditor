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

    /** Small holder so the main combine() stays within the 5-flow overload. */
    private data class DialogState(
        val renameTarget: PdfFile? = null,
        val renameError: RenameError? = null,
        val deleteTarget: PdfFile? = null
    )

    private data class SearchState(val query: String = "", val isActive: Boolean = false)

    private val isLoading = MutableStateFlow(false)
    private val dialogState = MutableStateFlow(DialogState())
    private val searchState = MutableStateFlow(SearchState())
    private val userMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FileListUiState> = combine(
        repository.pdfFiles,
        isLoading,
        dialogState,
        searchState,
        userMessage
    ) { files, loading, dialogs, search, message ->
        val query = search.query.trim()
        val filtered = if (query.isEmpty()) {
            files
        } else {
            files.filter { it.displayName.contains(query, ignoreCase = true) }
        }
        FileListUiState(
            files = filtered,
            hasNoFilesAtAll = files.isEmpty(),
            isLoading = loading,
            searchQuery = search.query,
            isSearchActive = search.isActive,
            renameTarget = dialogs.renameTarget,
            renameError = dialogs.renameError,
            deleteTarget = dialogs.deleteTarget,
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
            // Success is visible immediately as a new list item; only failures need a message.
            result.exceptionOrNull()?.let { userMessage.value = it.message ?: "Import failed" }
        }
    }

    // ---- Search ----

    fun openSearch() {
        searchState.value = searchState.value.copy(isActive = true)
    }

    fun updateSearchQuery(query: String) {
        searchState.value = searchState.value.copy(query = query)
    }

    fun closeSearch() {
        searchState.value = SearchState()
    }

    // ---- Rename ----

    fun startRename(pdfFile: PdfFile) {
        dialogState.value = dialogState.value.copy(renameTarget = pdfFile, renameError = null)
    }

    fun cancelRename() {
        dialogState.value = dialogState.value.copy(renameTarget = null, renameError = null)
    }

    fun confirmRename(newName: String) {
        val target = dialogState.value.renameTarget ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            dialogState.value = dialogState.value.copy(renameError = RenameError.EMPTY_NAME)
            return
        }

        viewModelScope.launch {
            val result = repository.renamePdf(target, trimmed)
            dialogState.value = if (result.isSuccess) {
                dialogState.value.copy(renameTarget = null, renameError = null)
            } else {
                val isDuplicate = result.exceptionOrNull()?.message?.contains("already exists") == true
                dialogState.value.copy(
                    renameError = if (isDuplicate) RenameError.DUPLICATE_NAME else RenameError.FAILED
                )
            }
        }
    }

    // ---- Delete ----

    fun startDelete(pdfFile: PdfFile) {
        dialogState.value = dialogState.value.copy(deleteTarget = pdfFile)
    }

    fun cancelDelete() {
        dialogState.value = dialogState.value.copy(deleteTarget = null)
    }

    fun confirmDelete() {
        val target = dialogState.value.deleteTarget ?: return
        dialogState.value = dialogState.value.copy(deleteTarget = null)
        viewModelScope.launch {
            repository.deletePdf(target)
                .onSuccess { userMessage.value = "\"${target.displayName}\" deleted" }
                .onFailure { userMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun getShareUri(pdfFile: PdfFile) = repository.getShareableUri(pdfFile)

    fun consumeUserMessage() {
        userMessage.value = null
    }
}
