package com.akik.pdfviewer.ui.split

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.data.pdf.ops.PdfPageRangeParser
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class SplitUiState(
    val isLoadingDocument: Boolean = true,
    val pageCount: Int = 0,
    val startPageText: String = "",
    val endPageText: String = "",
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

class SplitViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplitUiState())
    val uiState: StateFlow<SplitUiState> = _uiState.asStateFlow()

    private var sourceFile: PdfFile? = null
    private var renderer: PdfPageRenderer? = null

    fun open(filePath: String) {
        if (renderer != null) return // already open (e.g. after a configuration change)

        val pdfFile = PdfFile(
            id = filePath,
            displayName = File(filePath).nameWithoutExtension,
            sizeBytes = 0L,
            lastModified = 0L
        )
        sourceFile = pdfFile
        val pageRenderer = PdfPageRenderer(pdfRepository.getFile(pdfFile))
        renderer = pageRenderer

        viewModelScope.launch {
            val result = pageRenderer.open()
            _uiState.value = result.fold(
                onSuccess = { pageCount -> _uiState.value.copy(isLoadingDocument = false, pageCount = pageCount) },
                onFailure = { _uiState.value.copy(isLoadingDocument = false, errorMessage = it.message) }
            )
        }
    }

    fun updateStartPage(text: String) {
        _uiState.value = _uiState.value.copy(startPageText = text, errorMessage = null)
    }

    fun updateEndPage(text: String) {
        _uiState.value = _uiState.value.copy(endPageText = text, errorMessage = null)
    }

    fun performSplit() {
        val state = _uiState.value
        val source = sourceFile ?: return

        val rangeResult = PdfPageRangeParser.parse(state.startPageText, state.endPageText, state.pageCount)
        val range = rangeResult.getOrElse {
            _uiState.value = state.copy(errorMessage = it.message)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.splitPdf(source, range)
            _uiState.value = result.fold(
                onSuccess = { _uiState.value.copy(isProcessing = false, didComplete = true) },
                onFailure = { _uiState.value.copy(isProcessing = false, errorMessage = it.message) }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        renderer?.close()
    }
}
