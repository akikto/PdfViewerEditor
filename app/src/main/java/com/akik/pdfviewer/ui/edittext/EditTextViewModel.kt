package com.akik.pdfviewer.ui.edittext

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Text colours offered in the Add text screen, as 0xRRGGBB. */
enum class TextColorOption(val rgb: Int) {
    BLACK(0x000000),
    BLUE(0x1565C0),
    RED(0xC62828),
    GREEN(0x2E7D32)
}

/** Font sizes offered in the Add text screen, in PDF points. */
val FONT_SIZE_OPTIONS_PT = listOf(12f, 18f, 24f, 36f)

data class EditTextUiState(
    val isLoading: Boolean = true,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val pageBitmap: Bitmap? = null,
    /** Width of the current page in PDF points (display space), used to scale the preview. */
    val pageWidthPt: Float = 0f,
    val text: String = "",
    /** Position of the text's top-left corner, in on-screen bitmap pixels. */
    val positionPx: Pair<Float, Float>? = null,
    val fontSizePt: Float = 18f,
    val color: TextColorOption = TextColorOption.BLACK,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

private const val RENDER_WIDTH_PX = 1080

class EditTextViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditTextUiState())
    val uiState: StateFlow<EditTextUiState> = _uiState.asStateFlow()

    private var sourceFile: PdfFile? = null
    private var renderer: PdfPageRenderer? = null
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
            val pageCount = pageRenderer.open().getOrElse {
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
            _uiState.value = _uiState.value.copy(isLoading = true, pageIndex = pageIndex, errorMessage = null)

            val sizeResult = pageRenderer.getPageSizePt(pageIndex)
            val bitmapResult = pageRenderer.renderPage(pageIndex, RENDER_WIDTH_PX)
            if (sizeResult.isFailure || bitmapResult.isFailure) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    pageBitmap = null,
                    errorMessage = sizeResult.exceptionOrNull()?.message
                        ?: bitmapResult.exceptionOrNull()?.message
                )
                return@launch
            }

            val bitmap = bitmapResult.getOrThrow()
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                pageBitmap = bitmap,
                pageWidthPt = sizeResult.getOrThrow().first,
                positionPx = (bitmap.width * 0.1f) to (bitmap.height * 0.1f)
            )
        }
    }

    fun updateText(text: String) {
        _uiState.value = _uiState.value.copy(text = text, errorMessage = null)
    }

    fun updatePosition(xPx: Float, yPx: Float) {
        _uiState.value = _uiState.value.copy(positionPx = xPx to yPx)
    }

    fun updateFontSize(fontSizePt: Float) {
        _uiState.value = _uiState.value.copy(fontSizePt = fontSizePt)
    }

    fun updateColor(color: TextColorOption) {
        _uiState.value = _uiState.value.copy(color = color)
    }

    fun save() {
        val state = _uiState.value
        if (state.isProcessing) return
        val source = sourceFile ?: return
        val bitmap = state.pageBitmap ?: return
        val (xPx, yPx) = state.positionPx ?: return

        if (state.text.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Enter some text to add")
            return
        }

        val scale = state.pageWidthPt / bitmap.width
        val xPt = xPx * scale
        val yPt = yPx * scale

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.addTextToPage(
                sourceFile = source,
                pageIndex = state.pageIndex,
                text = state.text,
                xPt = xPt,
                yPt = yPt,
                fontSizePt = state.fontSizePt,
                colorRgb = state.color.rgb
            )
            _uiState.value = result.fold(
                onSuccess = { _uiState.value.copy(isProcessing = false, didComplete = true) },
                onFailure = { _uiState.value.copy(isProcessing = false, errorMessage = friendlyError(it)) }
            )
        }
    }

    private fun friendlyError(error: Throwable): String {
        val message = error.message.orEmpty()
        // PDFBox reports characters missing from the embedded font as "No glyph for U+XXXX ...".
        return if (message.contains("No glyph", ignoreCase = true)) {
            "Some characters (e.g. emoji) are not supported by the PDF font. Remove them and try again."
        } else {
            message.ifBlank { "Could not add text" }
        }
    }

    override fun onCleared() {
        super.onCleared()
        renderer?.close()
    }
}
