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
    val pageCount: Int = 0,
    val errorMessage: String? = null
)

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
            displayName = filePath.substringAfterLast('/'),
            sizeBytes = 0L,
            lastModified = 0L
        )
        val file = repository.getFile(pdfFile)
        val pageRenderer = PdfPageRenderer(file)
        renderer = pageRenderer

        viewModelScope.launch {
            _uiState.value = PdfViewerUiState(isLoading = true)
            val result = pageRenderer.open()
            _uiState.value = result.fold(
                onSuccess = { pageCount -> PdfViewerUiState(isLoading = false, pageCount = pageCount) },
                onFailure = { PdfViewerUiState(isLoading = false, errorMessage = it.message) }
            )
        }
    }

    fun requestPage(pageIndex: Int, targetWidthPx: Int) {
        if (_pageBitmaps.value.containsKey(pageIndex)) return
        val pageRenderer = renderer ?: return

        viewModelScope.launch {
            pageRenderer.renderPage(pageIndex, targetWidthPx)
                .onSuccess { bitmap ->
                    _pageBitmaps.value = _pageBitmaps.value + (pageIndex to bitmap)
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        renderer?.close()
    }
}
