package com.akik.pdfviewer.ui.crop

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.Job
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
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val pageBitmap: Bitmap? = null,
    val cropRect: CropRectPx? = null,
    /** When true the same crop area is applied to every page, not just the shown one. */
    val applyToAllPages: Boolean = false,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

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
    private var pageLoadJob: Job? = null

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
            val pageCount = openResult.getOrElse {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = it.message)
                return@launch
            }
            _uiState.value = _uiState.value.copy(pageCount = pageCount)
            loadPage(0)
        }
    }

    fun selectPage(pageIndex: Int) {
        val state = _uiState.value
        if (pageIndex !in 0 until state.pageCount || pageIndex == state.pageIndex || state.isProcessing) return
        loadPage(pageIndex)
    }

    private fun loadPage(pageIndex: Int) {
        val pageRenderer = renderer ?: return
        pageLoadJob?.cancel()
        pageLoadJob = viewModelScope.launch {
            val previous = _uiState.value
            _uiState.value = previous.copy(isLoading = true, pageIndex = pageIndex, errorMessage = null)

            val sizeResult = pageRenderer.getPageSizePt(pageIndex)
            val bitmapResult = pageRenderer.renderPage(pageIndex, RENDER_WIDTH_PX)
            if (sizeResult.isFailure || bitmapResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    pageBitmap = null,
                    cropRect = null,
                    errorMessage = sizeResult.exceptionOrNull()?.message
                        ?: bitmapResult.exceptionOrNull()?.message
                )
                return@launch
            }

            pageWidthPt = sizeResult.getOrThrow().first
            val bitmap = bitmapResult.getOrThrow()

            // Keep the same relative crop area when switching pages; otherwise
            // start with a centered area covering 70% of the page.
            val oldBitmap = previous.pageBitmap
            val oldRect = previous.cropRect
            val rect = if (oldBitmap != null && oldRect != null) {
                val sx = bitmap.width.toFloat() / oldBitmap.width
                val sy = bitmap.height.toFloat() / oldBitmap.height
                CropRectPx(
                    left = (oldRect.left * sx).coerceIn(0f, bitmap.width.toFloat()),
                    top = (oldRect.top * sy).coerceIn(0f, bitmap.height.toFloat()),
                    right = (oldRect.right * sx).coerceIn(0f, bitmap.width.toFloat()),
                    bottom = (oldRect.bottom * sy).coerceIn(0f, bitmap.height.toFloat())
                )
            } else {
                val marginX = bitmap.width * 0.15f
                val marginY = bitmap.height * 0.15f
                CropRectPx(marginX, marginY, bitmap.width - marginX, bitmap.height - marginY)
            }

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                pageBitmap = bitmap,
                cropRect = rect
            )
        }
    }

    fun updateCropRect(rect: CropRectPx) {
        _uiState.value = _uiState.value.copy(cropRect = rect)
    }

    fun setApplyToAllPages(applyToAll: Boolean) {
        _uiState.value = _uiState.value.copy(applyToAllPages = applyToAll)
    }

    fun applyCrop() {
        val state = _uiState.value
        if (state.isProcessing) return
        val source = sourceFile ?: return
        val rect = state.cropRect ?: return
        val bitmap = state.pageBitmap ?: return

        // Convert from on-screen bitmap pixels to display-space PDF points (uniform
        // scale, since the bitmap was rendered preserving the page's aspect ratio).
        val scale = pageWidthPt / bitmap.width
        val cropRectPt = CropRectTopLeft(
            x = rect.left * scale,
            y = rect.top * scale,
            width = rect.width * scale,
            height = rect.height * scale
        )
        val pages = if (state.applyToAllPages) {
            (0 until state.pageCount).toList()
        } else {
            listOf(state.pageIndex)
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.cropPdfPages(source, pages, cropRectPt)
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
