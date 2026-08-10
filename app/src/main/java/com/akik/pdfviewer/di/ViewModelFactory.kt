package com.akik.pdfviewer.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.akik.pdfviewer.ui.filelist.FileListViewModel
import com.akik.pdfviewer.ui.viewer.PdfViewerViewModel

/**
 * Creates ViewModels with their dependencies pulled from [AppContainer].
 * Add a new `is XyzViewModel ->` branch here whenever a new screen/ViewModel
 * is introduced by a future feature.
 */
class ViewModelFactory(private val appContainer: AppContainer) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        return when {
            modelClass.isAssignableFrom(FileListViewModel::class.java) ->
                FileListViewModel(appContainer.pdfRepository) as T

            modelClass.isAssignableFrom(PdfViewerViewModel::class.java) ->
                PdfViewerViewModel(appContainer.pdfRepository) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
