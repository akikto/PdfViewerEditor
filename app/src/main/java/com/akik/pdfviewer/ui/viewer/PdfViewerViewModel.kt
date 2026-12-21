package com.akik.pdfviewer.ui.viewer

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.pdf.PdfPageRenderer
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PdfViewerUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val pageCount: Int = 0,
    val errorMessage: String? = null
)

/**
 * How many rendered pages the viewer keeps in memory at once. Pages that
 * scroll far away are dropped and simply re-rendered if the user scrolls
 * back, so even a 1000-page PDF never holds more than this many bitmaps.
 */
private const val MAX_PAGES_IN_MEMORY = 8

class PdfViewerViewModel(
    private val repository: PdfRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    // Cheap in-memory cache of rendered page bitmaps for the currently open
    // document, exposed to the screen so a LazyColumn can render pages as
    // they scroll into view rather than all at once.
    private val _pageBitmaps = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val pageBitmaps: StateFlow<Map<Int, Bitmap>> = _pageBitmaps.asStateFlow()

    private var renderer: PdfPageRenderer? = null

    fun open(filePath: String) {
        if (renderer != null) return // already open (e.g. after a configuration change)

        val pdfFile = PdfFile(
            id = filePath,
            displayName = filePath.substringAfterLast('/').removeSuffix(".pdf"),
            sizeBytes = 0L,
            lastModified = 0L
        )
        val file = repository.getFile(pdfFile)
        val pageRenderer = PdfPageRenderer(file)
        renderer = pageRenderer

        viewModelScope.launch {
            val title = pdfFile.displayName
            _uiState.value = PdfViewerUiState(isLoading = true, title = title)
            val result = pageRenderer.open()
            _uiState.value = result.fold(
                onSuccess = { pageCount -> PdfViewerUiState(isLoading = false, title = title, pageCount = pageCount) },
                onFailure = { PdfViewerUiState(isLoading = false, title = title, errorMessage = it.message) }
            )
        }
    }

    fun requestPage(pageIndex: Int, targetWidthPx: Int) {
        if (_pageBitmaps.value.containsKey(pageIndex)) return
        val pageRenderer = renderer ?: return

        viewModelScope.launch {
            pageRenderer.renderPage(pageIndex, targetWidthPx)
                .onSuccess { bitmap ->
                    val updated = _pageBitmaps.value + (pageIndex to bitmap)
                    _pageBitmaps.value = if (updated.size > MAX_PAGES_IN_MEMORY) {
                        // Keep the pages closest to the one just rendered (i.e. around the viewport).
                        updated.entries
                            .sortedBy { kotlin.math.abs(it.key - pageIndex) }
                            .take(MAX_PAGES_IN_MEMORY)
                            .associate { it.key to it.value }
                    } else {
                        updated
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        renderer?.close()
    }
}
