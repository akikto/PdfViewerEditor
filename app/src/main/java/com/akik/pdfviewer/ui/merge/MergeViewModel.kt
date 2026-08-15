package com.akik.pdfviewer.ui.merge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MergeUiState(
    val availableFiles: List<PdfFile> = emptyList(),
    val selectedFiles: List<PdfFile> = emptyList(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

class MergeViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MergeUiState())
    val uiState: StateFlow<MergeUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(availableFiles = pdfRepository.pdfFiles.value)
    }

    fun toggleSelected(pdfFile: PdfFile) {
        val current = _uiState.value.selectedFiles
        val updated = if (current.any { it.id == pdfFile.id }) {
            current.filterNot { it.id == pdfFile.id }
        } else {
            current + pdfFile
        }
        _uiState.value = _uiState.value.copy(selectedFiles = updated, errorMessage = null)
    }

    fun moveUp(pdfFile: PdfFile) {
        val current = _uiState.value.selectedFiles.toMutableList()
        val index = current.indexOfFirst { it.id == pdfFile.id }
        if (index > 0) {
            val temp = current[index - 1]
            current[index - 1] = current[index]
            current[index] = temp
            _uiState.value = _uiState.value.copy(selectedFiles = current)
        }
    }

    fun moveDown(pdfFile: PdfFile) {
        val current = _uiState.value.selectedFiles.toMutableList()
        val index = current.indexOfFirst { it.id == pdfFile.id }
        if (index in 0 until current.lastIndex) {
            val temp = current[index + 1]
            current[index + 1] = current[index]
            current[index] = temp
            _uiState.value = _uiState.value.copy(selectedFiles = current)
        }
    }

    fun performMerge() {
        val selected = _uiState.value.selectedFiles
        if (selected.size < 2) {
            _uiState.value = _uiState.value.copy(errorMessage = "Select at least two PDFs to merge")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.mergePdfs(selected, desiredName = null)
            _uiState.value = result.fold(
                onSuccess = { _uiState.value.copy(isProcessing = false, didComplete = true) },
                onFailure = { _uiState.value.copy(isProcessing = false, errorMessage = it.message) }
            )
        }
    }
}
