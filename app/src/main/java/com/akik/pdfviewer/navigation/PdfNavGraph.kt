package com.akik.pdfviewer.navigation

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.akik.pdfviewer.di.AppContainer
import com.akik.pdfviewer.di.ViewModelFactory
import com.akik.pdfviewer.ui.crop.CropScreen
import com.akik.pdfviewer.ui.crop.CropViewModel
import com.akik.pdfviewer.ui.edittext.EditTextScreen
import com.akik.pdfviewer.ui.edittext.EditTextViewModel
import com.akik.pdfviewer.ui.filelist.FileActions
import com.akik.pdfviewer.ui.filelist.FileListScreen
import com.akik.pdfviewer.ui.filelist.FileListViewModel
import com.akik.pdfviewer.ui.filelist.queryDisplayName
import com.akik.pdfviewer.ui.merge.MergeScreen
import com.akik.pdfviewer.ui.merge.MergeViewModel
import com.akik.pdfviewer.ui.organize.OrganizePagesScreen
import com.akik.pdfviewer.ui.organize.OrganizePagesViewModel
import com.akik.pdfviewer.ui.scan.ScanScreen
import com.akik.pdfviewer.ui.scan.ScanViewModel
import com.akik.pdfviewer.ui.split.SplitScreen
import com.akik.pdfviewer.ui.split.SplitViewModel
import com.akik.pdfviewer.ui.viewer.PdfViewerScreen
import com.akik.pdfviewer.ui.viewer.PdfViewerViewModel

@Composable
fun PdfNavGraph(
    appContainer: AppContainer,
    incomingPdfUri: Uri? = null,
    onIncomingPdfHandled: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    val viewModelFactory = ViewModelFactory(appContainer)
    val context = LocalContext.current
    val currentOnIncomingHandled by rememberUpdatedState(onIncomingPdfHandled)

    // "Open with" from another app: copy the PDF into local storage, then show it.
    LaunchedEffect(incomingPdfUri) {
        val uri = incomingPdfUri ?: return@LaunchedEffect
        val result = appContainer.pdfRepository.importPdf(uri, queryDisplayName(uri, context))
        result
            .onSuccess { pdfFile ->
                navController.navigate(Destination.Viewer.createRoute(pdfFile.id)) {
                    popUpTo(Destination.FileList.route)
                    launchSingleTop = true
                }
            }
            .onFailure { error ->
                Toast.makeText(
                    context,
                    error.message ?: "This PDF could not be opened",
                    Toast.LENGTH_LONG
                ).show()
            }
        currentOnIncomingHandled()
    }

    NavHost(
        navController = navController,
        startDestination = Destination.FileList.route
    ) {
        composable(Destination.FileList.route) {
            val viewModel: FileListViewModel = viewModel(factory = viewModelFactory)
            FileListScreen(
                viewModel = viewModel,
                fileActions = FileActions(
                    onOpen = { navController.navigate(Destination.Viewer.createRoute(it.id)) },
                    onSplit = { navController.navigate(Destination.Split.createRoute(it.id)) },
                    onCrop = { navController.navigate(Destination.Crop.createRoute(it.id)) },
                    onAddText = { navController.navigate(Destination.EditText.createRoute(it.id)) },
                    onOrganizePages = { navController.navigate(Destination.OrganizePages.createRoute(it.id)) }
                ),
                onMergePdfs = {
                    navController.navigate(Destination.Merge.route)
                },
                onScanToPdf = {
                    navController.navigate(Destination.Scan.route)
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

        composable(Destination.Split.route) { backStackEntry ->
            val filePath = backStackEntry.arguments
                ?.getString(Destination.Split.ARG_FILE_PATH)
                .orEmpty()
            val viewModel: SplitViewModel = viewModel(factory = viewModelFactory)
            SplitScreen(
                filePath = filePath,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }

        composable(Destination.Crop.route) { backStackEntry ->
            val filePath = backStackEntry.arguments
                ?.getString(Destination.Crop.ARG_FILE_PATH)
                .orEmpty()
            val viewModel: CropViewModel = viewModel(factory = viewModelFactory)
            CropScreen(
                filePath = filePath,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }

        composable(Destination.EditText.route) { backStackEntry ->
            val filePath = backStackEntry.arguments
                ?.getString(Destination.EditText.ARG_FILE_PATH)
                .orEmpty()
            val viewModel: EditTextViewModel = viewModel(factory = viewModelFactory)
            EditTextScreen(
                filePath = filePath,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }

        composable(Destination.OrganizePages.route) { backStackEntry ->
            val filePath = backStackEntry.arguments
                ?.getString(Destination.OrganizePages.ARG_FILE_PATH)
                .orEmpty()
            val viewModel: OrganizePagesViewModel = viewModel(factory = viewModelFactory)
            OrganizePagesScreen(
                filePath = filePath,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }

        composable(Destination.Merge.route) {
            val viewModel: MergeViewModel = viewModel(factory = viewModelFactory)
            MergeScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }

        composable(Destination.Scan.route) {
            val viewModel: ScanViewModel = viewModel(factory = viewModelFactory)
            ScanScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onDone = { navController.popBackStack() }
            )
        }
    }
}
