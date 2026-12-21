package com.akik.pdfviewer.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.akik.pdfviewer.ui.crop.CropViewModel
import com.akik.pdfviewer.ui.edittext.EditTextViewModel
import com.akik.pdfviewer.ui.filelist.FileListViewModel
import com.akik.pdfviewer.ui.merge.MergeViewModel
import com.akik.pdfviewer.ui.organize.OrganizePagesViewModel
import com.akik.pdfviewer.ui.scan.ScanViewModel
import com.akik.pdfviewer.ui.split.SplitViewModel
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

            modelClass.isAssignableFrom(SplitViewModel::class.java) ->
                SplitViewModel(appContainer.pdfRepository, appContainer.pdfOperationsRepository) as T

            modelClass.isAssignableFrom(MergeViewModel::class.java) ->
                MergeViewModel(appContainer.pdfRepository, appContainer.pdfOperationsRepository) as T

            modelClass.isAssignableFrom(CropViewModel::class.java) ->
                CropViewModel(appContainer.pdfRepository, appContainer.pdfOperationsRepository) as T

            modelClass.isAssignableFrom(EditTextViewModel::class.java) ->
                EditTextViewModel(appContainer.pdfRepository, appContainer.pdfOperationsRepository) as T

            modelClass.isAssignableFrom(OrganizePagesViewModel::class.java) ->
                OrganizePagesViewModel(appContainer.pdfRepository, appContainer.pdfOperationsRepository) as T

            modelClass.isAssignableFrom(ScanViewModel::class.java) ->
                ScanViewModel(appContainer.appContext, appContainer.pdfOperationsRepository) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
