package com.akik.pdfviewer.ui.filelist

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.domain.model.PdfCategory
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

    private data class SearchState(
        val query: String = "",
        val isActive: Boolean = false,
        val category: PdfCategory? = null
    )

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
        val filtered = files
            .filter { search.category == null || it.category == search.category }
            .filter { query.isEmpty() || it.displayName.contains(query, ignoreCase = true) }
        FileListUiState(
            files = filtered,
            hasNoFilesAtAll = files.isEmpty(),
            countsByCategory = files.groupingBy { it.category }.eachCount(),
            totalCount = files.size,
            selectedCategory = search.category,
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

    fun importPdf(uri: Uri, suggestedName: String?, category: PdfCategory = PdfCategory.DOCUMENT) {
        viewModelScope.launch {
            isLoading.value = true
            val result = repository.importPdf(uri, suggestedName, category)
            isLoading.value = false
            result
                .onSuccess { if (category == PdfCategory.BOOK) userMessage.value = "Added to Books" }
                .onFailure { userMessage.value = it.message ?: "Import failed" }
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
        searchState.value = searchState.value.copy(query = "", isActive = false)
    }

    // ---- Category filter ----

    /** Shows only [category] (null = everything). Tapping the selected one again clears it. */
    fun selectCategory(category: PdfCategory?) {
        val current = searchState.value.category
        searchState.value = searchState.value.copy(category = if (current == category) null else category)
    }

    fun moveToCategory(pdfFile: PdfFile, category: PdfCategory) {
        viewModelScope.launch {
            repository.moveToCategory(pdfFile, category)
                .onSuccess { userMessage.value = "Moved to ${category.shelfName()}" }
                .onFailure { userMessage.value = it.message ?: "Could not move the file" }
        }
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

/** English shelf name shown in the UI for a category. */
fun PdfCategory.shelfName(): String = when (this) {
    PdfCategory.DOCUMENT -> "PDFs"
    PdfCategory.SCAN -> "Scans"
    PdfCategory.BOOK -> "Books"
}
