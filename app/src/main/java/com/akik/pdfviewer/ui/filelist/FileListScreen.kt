package com.akik.pdfviewer.ui.filelist

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.ui.common.EmptyState
import com.akik.pdfviewer.ui.common.RenameDialog
import com.akik.pdfviewer.util.formatFileSize
import java.text.DateFormat
import java.util.Date

/** Every per-file action offered from the file list. */
data class FileActions(
    val onOpen: (PdfFile) -> Unit,
    val onSplit: (PdfFile) -> Unit,
    val onCrop: (PdfFile) -> Unit,
    val onAddText: (PdfFile) -> Unit,
    val onOrganizePages: (PdfFile) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListScreen(
    viewModel: FileListViewModel,
    fileActions: FileActions,
    onMergePdfs: () -> Unit,
    onScanToPdf: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val displayName = queryDisplayName(uri, context)
            viewModel.importPdf(uri, displayName)
        }
    }

    LaunchedEffect(uiState.userMessage) {
        val message = uiState.userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeUserMessage()
    }

    BackHandler(enabled = uiState.isSearchActive) { viewModel.closeSearch() }

    var toolsMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (uiState.isSearchActive) {
                SearchTopBar(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    onClose = viewModel::closeSearch
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.file_list_title)) },
                    actions = {
                        IconButton(onClick = viewModel::openSearch) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                        }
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
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!uiState.isSearchActive) {
                FloatingActionButton(onClick = { importLauncher.launch(arrayOf("application/pdf")) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.import_pdf))
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading && uiState.hasNoFilesAtAll -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                uiState.hasNoFilesAtAll -> {
                    EmptyState()
                }

                uiState.files.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.search_no_results, uiState.searchQuery.trim()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp)
                    )
                }

                else -> {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(uiState.files, key = { it.id }) { pdfFile ->
                            PdfListItem(
                                pdfFile = pdfFile,
                                fileActions = fileActions,
                                onRename = { viewModel.startRename(pdfFile) },
                                onShare = { sharePdf(context, viewModel.getShareUri(pdfFile)) },
                                onDelete = { viewModel.startDelete(pdfFile) }
                            )
                        }
                    }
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

    uiState.deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = { Text(stringResource(R.string.delete_dialog_message, target.displayName)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) {
                    Text(stringResource(R.string.rename_dialog_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear))
                }
            }
        }
    )
}

@Composable
private fun PdfListItem(
    pdfFile: PdfFile,
    fileActions: FileActions,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { fileActions.onOpen(pdfFile) },
        leadingContent = {
            Icon(
                imageVector = Icons.Outlined.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        headlineContent = {
            Text(pdfFile.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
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
                    MenuEntry(R.string.action_open) { menuExpanded = false; fileActions.onOpen(pdfFile) }
                    MenuEntry(R.string.action_rename) { menuExpanded = false; onRename() }
                    MenuEntry(R.string.action_share) { menuExpanded = false; onShare() }
                    HorizontalDivider()
                    MenuEntry(R.string.action_organize_pages) { menuExpanded = false; fileActions.onOrganizePages(pdfFile) }
                    MenuEntry(R.string.action_split) { menuExpanded = false; fileActions.onSplit(pdfFile) }
                    MenuEntry(R.string.action_crop) { menuExpanded = false; fileActions.onCrop(pdfFile) }
                    MenuEntry(R.string.action_add_text) { menuExpanded = false; fileActions.onAddText(pdfFile) }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    )
}

@Composable
private fun MenuEntry(labelRes: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(labelRes)) }, onClick = onClick)
}

private fun sharePdf(context: android.content.Context, uri: android.net.Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        // No app can receive the PDF; nothing else to do.
    }
}

internal fun queryDisplayName(uri: android.net.Uri, context: android.content.Context): String? {
    return runCatching {
        val cursor = context.contentResolver.query(uri, null, null, null, null) ?: return null
        cursor.use {
            val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && nameIndex >= 0) it.getString(nameIndex) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
}
