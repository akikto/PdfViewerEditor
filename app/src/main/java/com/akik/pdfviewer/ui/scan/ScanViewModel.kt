package com.akik.pdfviewer.ui.scan

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akik.pdfviewer.data.local.ScanStorage
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class ScanUiState(
    val capturedFiles: List<File> = emptyList(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val didComplete: Boolean = false
)

class ScanViewModel(
    private val appContext: Context,
    private val operationsRepository: PdfOperationsRepository
) : ViewModel() {

    private val scanStorage = ScanStorage(appContext)
    private val fileProviderAuthority = "${appContext.packageName}.fileprovider"

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var pendingCaptureFile: File? = null

    init {
        // Drop photos left behind by an earlier scan session that was abandoned.
        scanStorage.clear()
    }

    /** Prepares a fresh destination file and returns its shareable Uri for the camera intent to write to. */
    fun prepareNextCaptureUri(): Uri {
        val file = scanStorage.newCaptureFile()
        pendingCaptureFile = file
        return FileProvider.getUriForFile(appContext, fileProviderAuthority, file)
    }

    /** Call with the result of the TakePicture activity result contract. */
    fun onCaptureResult(success: Boolean) {
        val file = pendingCaptureFile
        pendingCaptureFile = null
        if (success && file != null && file.exists() && file.length() > 0) {
            _uiState.value = _uiState.value.copy(capturedFiles = _uiState.value.capturedFiles + file)
        }
    }

    fun removePage(file: File) {
        _uiState.value = _uiState.value.copy(capturedFiles = _uiState.value.capturedFiles.filterNot { it == file })
        file.delete()
    }

    fun moveUp(file: File) {
        val current = _uiState.value.capturedFiles.toMutableList()
        val index = current.indexOf(file)
        if (index > 0) {
            val temp = current[index - 1]
            current[index - 1] = current[index]
            current[index] = temp
            _uiState.value = _uiState.value.copy(capturedFiles = current)
        }
    }

    fun moveDown(file: File) {
        val current = _uiState.value.capturedFiles.toMutableList()
        val index = current.indexOf(file)
        if (index in 0 until current.lastIndex) {
            val temp = current[index + 1]
            current[index + 1] = current[index]
            current[index] = temp
            _uiState.value = _uiState.value.copy(capturedFiles = current)
        }
    }

    fun createPdf() {
        val files = _uiState.value.capturedFiles
        if (files.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Capture at least one page first")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)
            val result = operationsRepository.createPdfFromScans(files, desiredName = null)
            _uiState.value = result.fold(
                onSuccess = {
                    scanStorage.clear()
                    ScanUiState(didComplete = true)
                },
                onFailure = { _uiState.value.copy(isProcessing = false, errorMessage = it.message) }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Leaving the screen ends the scan session; captured photos are temporary.
        scanStorage.clear()
    }
}
