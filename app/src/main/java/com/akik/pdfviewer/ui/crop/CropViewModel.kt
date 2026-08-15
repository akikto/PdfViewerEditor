package com.akik.pdfviewer.ui.crop

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Crop rect in on-screen bitmap pixels (top-left origin), the space the UI drags handles in. */
data class CropRectPx(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

data class CropUiState(
    val isLoading: Boolean = true,
    val pageBitmap: Bitmap? = null,
    val cropRect: CropRectPx? = null,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

/** Only the first page is cropped, which keeps the interaction to one screen and one gesture surface. */
private const val CROP_PAGE_INDEX = 0
private const val RENDER_WIDTH_PX = 1080

class CropViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CropUiState())
    val uiState: StateFlow<CropUiState> = _uiState.asStateFlow()

    private var sourceFile: PdfFile? = null
    private var renderer: PdfPageRenderer? = null
    private var pageWidthPt: Float = 0f
    private var pageHeightPt: Float = 0f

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

            val sizeResult = pageRenderer.getPageSizePt(CROP_PAGE_INDEX)
            val bitmapResult = pageRenderer.renderPage(CROP_PAGE_INDEX, RENDER_WIDTH_PX)

            if (sizeResult.isFailure || bitmapResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = sizeResult.exceptionOrNull()?.message
                        ?: bitmapResult.exceptionOrNull()?.message
                )
                return@launch
            }

            val (widthPt, heightPt) = sizeResult.getOrThrow()
            pageWidthPt = widthPt
            pageHeightPt = heightPt
            val bitmap = bitmapResult.getOrThrow()

            // Default crop rect: a centered area covering 70% of the page.
            val marginX = bitmap.width * 0.15f
            val marginY = bitmap.height * 0.15f
            val defaultRect = CropRectPx(
                left = marginX,
                top = marginY,
                right = bitmap.width - marginX,
                bottom = bitmap.height - marginY
            )

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                pageBitmap = bitmap,
                cropRect = defaultRect
            )
        }
    }

    fun updateCropRect(rect: CropRectPx) {
        _uiState.value = _uiState.value.copy(cropRect = rect)
    }

    fun applyCrop() {
        val state = _uiState.value
        val source = sourceFile ?: return
        val rect = state.cropRect ?: return
        val bitmap = state.pageBitmap ?: return

        // Convert from on-screen bitmap pixels to PDF points (uniform scale, since the
        // bitmap was rendered preserving the page's aspect ratio).
        val scale = pageWidthPt / bitmap.width
        val cropRectPt = CropRectTopLeft(
            x = rect.left * scale,
            y = rect.top * scale,
            width = rect.width * scale,
            height = rect.height * scale
        )

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.cropPdfPage(source, CROP_PAGE_INDEX, cropRectPt)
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
