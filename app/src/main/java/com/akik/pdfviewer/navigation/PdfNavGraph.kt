package com.akik.pdfviewer.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.akik.pdfviewer.di.AppContainer
import com.akik.pdfviewer.di.ViewModelFactory
import com.akik.pdfviewer.ui.filelist.FileListScreen
import com.akik.pdfviewer.ui.filelist.FileListViewModel
import com.akik.pdfviewer.ui.viewer.PdfViewerScreen
import com.akik.pdfviewer.ui.viewer.PdfViewerViewModel

@Composable
fun PdfNavGraph(
    appContainer: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    val viewModelFactory = ViewModelFactory(appContainer)

    NavHost(
        navController = navController,
        startDestination = Destination.FileList.route
    ) {
        composable(Destination.FileList.route) {
            val viewModel: FileListViewModel = viewModel(factory = viewModelFactory)
            FileListScreen(
                viewModel = viewModel,
                onOpenPdf = { pdfFile ->
                    navController.navigate(Destination.Viewer.createRoute(pdfFile.id))
                }
            )
        }

        composable(Destination.Viewer.route) { backStackEntry ->
            val filePath = backStackEntry.arguments
                ?.getString(Destination.Viewer.ARG_FILE_PATH)
                .orEmpty()
            val viewModel: PdfViewerViewModel = viewModel(factory = viewModelFactory)
            PdfViewerScreen(
                filePath = filePath,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
