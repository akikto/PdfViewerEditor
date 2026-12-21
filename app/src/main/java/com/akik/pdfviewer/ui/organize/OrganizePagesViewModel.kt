package com.akik.pdfviewer.ui.organize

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

data class OrganizePagesUiState(
    val isLoading: Boolean = true,
    val pageCount: Int = 0,
    val selectedPages: Set<Int> = emptySet(),
    /** Pending extra clockwise rotation per page (0, 90, 180, 270). */
    val rotations: Map<Int, Int> = emptyMap(),
    /** Pages marked for removal. */
    val deletedPages: Set<Int> = emptySet(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
) {
    val hasChanges: Boolean get() = deletedPages.isNotEmpty() || rotations.values.any { it % 360 != 0 }
}

private const val THUMBNAIL_WIDTH_PX = 240
private const val MAX_THUMBNAILS_IN_MEMORY = 60

class OrganizePagesViewModel(
    private val pdfRepository: PdfRepository,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrganizePagesUiState())
    val uiState: StateFlow<OrganizePagesUiState> = _uiState.asStateFlow()

    private val _thumbnails = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val thumbnails: StateFlow<Map<Int, Bitmap>> = _thumbnails.asStateFlow()

    private var sourceFile: PdfFile? = null
    private var renderer: PdfPageRenderer? = null

    fun open(filePath: String) {
        if (renderer != null) return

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
            _uiState.value = pageRenderer.open().fold(
                onSuccess = { count -> _uiState.value.copy(isLoading = false, pageCount = count) },
                onFailure = { _uiState.value.copy(isLoading = false, errorMessage = it.message) }
            )
        }
    }

    fun requestThumbnail(pageIndex: Int) {
        if (_thumbnails.value.containsKey(pageIndex)) return
        val pageRenderer = renderer ?: return
        viewModelScope.launch {
            pageRenderer.renderPage(pageIndex, THUMBNAIL_WIDTH_PX).onSuccess { bitmap ->
                val updated = _thumbnails.value + (pageIndex to bitmap)
                _thumbnails.value = if (updated.size > MAX_THUMBNAILS_IN_MEMORY) {
                    updated.entries
                        .sortedBy { kotlin.math.abs(it.key - pageIndex) }
                        .take(MAX_THUMBNAILS_IN_MEMORY)
                        .associate { it.key to it.value }
                } else {
                    updated
                }
            }
        }
    }

    fun toggleSelected(pageIndex: Int) {
        val current = _uiState.value.selectedPages
        val updated = if (pageIndex in current) current - pageIndex else current + pageIndex
        _uiState.value = _uiState.value.copy(selectedPages = updated, errorMessage = null)
    }

    fun selectAll() {
        val state = _uiState.value
        val all = (0 until state.pageCount).toSet()
        _uiState.value = state.copy(selectedPages = if (state.selectedPages == all) emptySet() else all)
    }

    /** Rotates the selected pages by [degrees] (90 = clockwise, -90 = counter-clockwise). */
    fun rotateSelected(degrees: Int) {
        val state = _uiState.value
        if (state.selectedPages.isEmpty()) return
        val updated = state.rotations.toMutableMap()
        state.selectedPages.forEach { index ->
            val next = (((updated[index] ?: 0) + degrees) % 360 + 360) % 360
            if (next == 0) updated.remove(index) else updated[index] = next
        }
        _uiState.value = state.copy(rotations = updated)
    }

    /** Marks the selected pages as deleted, or restores them if they are all already deleted. */
    fun toggleDeleteSelected() {
        val state = _uiState.value
        if (state.selectedPages.isEmpty()) return
        val allAlreadyDeleted = state.deletedPages.containsAll(state.selectedPages)
        val updated = if (allAlreadyDeleted) {
            state.deletedPages - state.selectedPages
        } else {
            state.deletedPages + state.selectedPages
        }
        if (updated.size >= state.pageCount) {
            _uiState.value = state.copy(errorMessage = "A PDF must keep at least one page")
            return
        }
        _uiState.value = state.copy(deletedPages = updated, selectedPages = emptySet(), errorMessage = null)
    }

    fun save() {
        val state = _uiState.value
        val source = sourceFile ?: return
        if (state.isProcessing || !state.hasChanges) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            // Rotating a page that is being deleted is pointless; drop it.
            val rotations = state.rotations.filterKeys { it !in state.deletedPages }
            val result = operationsRepository.organizePages(source, rotations, state.deletedPages)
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
