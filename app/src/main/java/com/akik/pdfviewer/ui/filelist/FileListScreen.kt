package com.akik.pdfviewer.ui.filelist

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.ui.common.EmptyState
import com.akik.pdfviewer.ui.common.RenameDialog
import com.akik.pdfviewer.util.formatFileSize
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListScreen(
    viewModel: FileListViewModel,
    onOpenPdf: (PdfFile) -> Unit,
    onSplitPdf: (PdfFile) -> Unit,
    onCropPdf: (PdfFile) -> Unit,
    onAddTextToPdf: (PdfFile) -> Unit,
    onMergePdfs: () -> Unit,
    onScanToPdf: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val displayName = queryDisplayName(uri, context)
            viewModel.importPdf(uri, displayName)
        }
    }

    var toolsMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.file_list_title)) },
                actions = {
                    Box {
                        IconButton(onClick = { toolsMenuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = toolsMenuExpanded, onDismissRequest = { toolsMenuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_merge_pdfs)) },
                                onClick = { toolsMenuExpanded = false; onMergePdfs() }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_scan_to_pdf)) },
                                onClick = { toolsMenuExpanded = false; onScanToPdf() }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { importLauncher.launch(arrayOf("application/pdf")) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.import_pdf))
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading && uiState.files.isEmpty() -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                uiState.files.isEmpty() -> {
                    EmptyState()
                }

                else -> {
                    PdfFileList(
                        files = uiState.files,
                        onOpenPdf = onOpenPdf,
                        onRename = viewModel::startRename,
                        onShare = { pdfFile -> sharePdf(context, viewModel.getShareUri(pdfFile)) },
                        onSplit = onSplitPdf,
                        onCrop = onCropPdf,
                        onAddText = onAddTextToPdf
                    )
                }
            }
        }
    }

    uiState.renameTarget?.let { target ->
        RenameDialog(
            currentName = target.displayName,
            error = uiState.renameError,
            onConfirm = viewModel::confirmRename,
            onDismiss = viewModel::cancelRename
        )
    }
}

@Composable
private fun PdfFileList(
    files: List<PdfFile>,
    onOpenPdf: (PdfFile) -> Unit,
    onRename: (PdfFile) -> Unit,
    onShare: (PdfFile) -> Unit,
    onSplit: (PdfFile) -> Unit,
    onCrop: (PdfFile) -> Unit,
    onAddText: (PdfFile) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        items(files, key = { it.id }) { pdfFile ->
            PdfListItem(
                pdfFile = pdfFile,
                onOpen = { onOpenPdf(pdfFile) },
                onRename = { onRename(pdfFile) },
                onShare = { onShare(pdfFile) },
                onSplit = { onSplit(pdfFile) },
                onCrop = { onCrop(pdfFile) },
                onAddText = { onAddText(pdfFile) }
            )
        }
    }
}

@Composable
private fun PdfListItem(
    pdfFile: PdfFile,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onSplit: () -> Unit,
    onCrop: () -> Unit,
    onAddText: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        leadingContent = {
            Icon(
                imageVector = Icons.Outlined.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        headlineContent = { Text(pdfFile.displayName) },
        supportingContent = {
            Text(
                "${formatFileSize(pdfFile.sizeBytes)} • ${dateFormatter.format(Date(pdfFile.lastModified))}"
            )
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_open)) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        onClick = { menuExpanded = false; onShare() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_split)) },
                        onClick = { menuExpanded = false; onSplit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_crop)) },
                        onClick = { menuExpanded = false; onCrop() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_add_text)) },
                        onClick = { menuExpanded = false; onAddText() }
                    )
                }
            }
        }
    )
}

private fun sharePdf(context: android.content.Context, uri: android.net.Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}

private fun queryDisplayName(uri: android.net.Uri, context: android.content.Context): String? {
    val cursor = context.contentResolver.query(uri, null, null, null, null) ?: return null
    return cursor.use {
        val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (it.moveToFirst() && nameIndex >= 0) it.getString(nameIndex) else null
    }
}
