package com.akik.pdfviewer.ui.edittext

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class EditTextUiState(
    val isLoading: Boolean = true,
    val pageBitmap: Bitmap? = null,
    val text: String = "",
    /** Position of the text's top-left corner, in on-screen bitmap pixels. */
    val positionPx: Pair<Float, Float>? = null,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

/** Only the first page is edited, keeping the interaction to one screen. */
private const val EDIT_PAGE_INDEX = 0
private const val RENDER_WIDTH_PX = 1080
private const val FONT_SIZE_PT = 18f

class EditTextViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditTextUiState())
    val uiState: StateFlow<EditTextUiState> = _uiState.asStateFlow()

    private var sourceFile: PdfFile? = null
    private var renderer: PdfPageRenderer? = null
    private var pageWidthPt: Float = 0f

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
            val openResult = pageRenderer.open()
            if (openResult.isFailure) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = openResult.exceptionOrNull()?.message)
                return@launch
            }

            val sizeResult = pageRenderer.getPageSizePt(EDIT_PAGE_INDEX)
            val bitmapResult = pageRenderer.renderPage(EDIT_PAGE_INDEX, RENDER_WIDTH_PX)

            if (sizeResult.isFailure || bitmapResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = sizeResult.exceptionOrNull()?.message
                        ?: bitmapResult.exceptionOrNull()?.message
                )
                return@launch
            }

            pageWidthPt = sizeResult.getOrThrow().first
            val bitmap = bitmapResult.getOrThrow()

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                pageBitmap = bitmap,
                positionPx = (bitmap.width * 0.1f) to (bitmap.height * 0.1f)
            )
        }
    }

    fun updateText(text: String) {
        _uiState.value = _uiState.value.copy(text = text)
    }

    fun updatePosition(xPx: Float, yPx: Float) {
        _uiState.value = _uiState.value.copy(positionPx = xPx to yPx)
    }

    fun save() {
        val state = _uiState.value
        val source = sourceFile ?: return
        val bitmap = state.pageBitmap ?: return
        val (xPx, yPx) = state.positionPx ?: return

        if (state.text.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Enter some text to add")
            return
        }

        val scale = pageWidthPt / bitmap.width
        val xPt = xPx * scale
        val yPt = yPx * scale

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.addTextToPage(
                sourceFile = source,
                pageIndex = EDIT_PAGE_INDEX,
                text = state.text,
                xPt = xPt,
                yPt = yPt,
                fontSizePt = FONT_SIZE_PT
            )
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
