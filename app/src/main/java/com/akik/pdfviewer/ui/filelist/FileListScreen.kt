package com.akik.pdfviewer.ui.filelist

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.akik.pdfviewer.R
import com.akik.pdfviewer.domain.model.PdfCategory
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.ui.common.RenameDialog
import com.akik.pdfviewer.ui.theme.BookBlue
import com.akik.pdfviewer.ui.theme.BrandIndigo
import com.akik.pdfviewer.ui.theme.BrandViolet
import com.akik.pdfviewer.ui.theme.MergeOrange
import com.akik.pdfviewer.ui.theme.PdfRed
import com.akik.pdfviewer.ui.theme.ScanGreen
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

/** Accent colour, icon and label for each shelf. */
private data class CategoryStyle(val color: Color, val icon: ImageVector, val labelRes: Int)

private fun PdfCategory.style(): CategoryStyle = when (this) {
    PdfCategory.DOCUMENT -> CategoryStyle(PdfRed, Icons.Outlined.PictureAsPdf, R.string.category_pdfs)
    PdfCategory.SCAN -> CategoryStyle(ScanGreen, Icons.Outlined.DocumentScanner, R.string.category_scans)
    PdfCategory.BOOK -> CategoryStyle(BookBlue, Icons.Outlined.AutoStories, R.string.category_books)
}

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

    val importPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPdf(uri, queryDisplayName(uri, context), PdfCategory.DOCUMENT)
    }
    val importBookLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPdf(uri, queryDisplayName(uri, context), PdfCategory.BOOK)
    }

    LaunchedEffect(uiState.userMessage) {
        val message = uiState.userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeUserMessage()
    }

    BackHandler(enabled = uiState.isSearchActive) { viewModel.closeSearch() }

    // The gradient header sits under the status bar, so use light status-bar
    // icons while it is visible, and put the normal style back afterwards.
    LightStatusBarIcons(enabled = !uiState.isSearchActive)

    Scaffold(
        topBar = {
            if (uiState.isSearchActive) {
                SearchTopBar(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    onClose = viewModel::closeSearch
                )
            } else {
                HomeHeader(
                    totalCount = uiState.totalCount,
                    onSearch = viewModel::openSearch,
                    onMergePdfs = onMergePdfs,
                    onScanToPdf = onScanToPdf
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
        ) {
            if (!uiState.isSearchActive) {
                item(key = "quick_actions") {
                    QuickActions(
                        onScan = onScanToPdf,
                        onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                        onAddBook = { importBookLauncher.launch(arrayOf("application/pdf")) },
                        onMerge = onMergePdfs
                    )
                }
                item(key = "categories") {
                    CategoryCards(
                        counts = uiState.countsByCategory,
                        selected = uiState.selectedCategory,
                        onSelect = viewModel::selectCategory
                    )
                }
            }

            item(key = "section_title") {
                val selectedCategory = uiState.selectedCategory
                SectionHeader(
                    title = when {
                        uiState.isSearchActive -> stringResource(R.string.home_search_results)
                        selectedCategory != null -> stringResource(selectedCategory.style().labelRes)
                        else -> stringResource(R.string.home_all_files)
                    },
                    count = uiState.files.size,
                    showAllVisible = selectedCategory != null && !uiState.isSearchActive,
                    onShowAll = { viewModel.selectCategory(null) }
                )
            }

            when {
                uiState.isLoading && uiState.hasNoFilesAtAll -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.files.isEmpty() -> item(key = "empty") {
                    EmptyShelf(
                        category = uiState.selectedCategory,
                        isSearch = uiState.isSearchActive && uiState.searchQuery.isNotBlank(),
                        query = uiState.searchQuery.trim()
                    )
                }

                else -> items(uiState.files, key = { it.id }) { pdfFile ->
                    PdfFileCard(
                        pdfFile = pdfFile,
                        showCategory = uiState.selectedCategory == null,
                        fileActions = fileActions,
                        onRename = { viewModel.startRename(pdfFile) },
                        onShare = { sharePdf(context, viewModel.getShareUri(pdfFile)) },
                        onMove = { category -> viewModel.moveToCategory(pdfFile, category) },
                        onDelete = { viewModel.startDelete(pdfFile) }
                    )
                }
            }

            item(key = "bottom_inset") {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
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

// ---------------------------------------------------------------------------
// Header
// ---------------------------------------------------------------------------

@Composable
private fun HomeHeader(
    totalCount: Int,
    onSearch: () -> Unit,
    onMergePdfs: () -> Unit,
    onScanToPdf: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(BrandIndigo, BrandViolet)))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.home_file_count, totalCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options), tint = Color.White)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_merge_pdfs)) },
                            onClick = { menuExpanded = false; onMergePdfs() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_scan_to_pdf)) },
                            onClick = { menuExpanded = false; onScanToPdf() }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Search "pill" - tapping it opens the real search bar.
            Row(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable(onClick = onSearch)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.search_hint),
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Quick actions
// ---------------------------------------------------------------------------

@Composable
private fun QuickActions(
    onScan: () -> Unit,
    onImportPdf: () -> Unit,
    onAddBook: () -> Unit,
    onMerge: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(R.string.home_quick_actions),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickActionTile(Icons.Outlined.DocumentScanner, R.string.quick_scan, ScanGreen, onScan, Modifier.weight(1f))
            QuickActionTile(Icons.Outlined.UploadFile, R.string.quick_import_pdf, PdfRed, onImportPdf, Modifier.weight(1f))
            QuickActionTile(Icons.Outlined.AutoStories, R.string.quick_add_book, BookBlue, onAddBook, Modifier.weight(1f))
            QuickActionTile(Icons.Outlined.Layers, R.string.quick_merge, MergeOrange, onMerge, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    labelRes: Int,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Category cards (PDFs / Scans / Books)
// ---------------------------------------------------------------------------

@Composable
private fun CategoryCards(
    counts: Map<PdfCategory, Int>,
    selected: PdfCategory?,
    onSelect: (PdfCategory?) -> Unit
) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)) {
        Text(
            text = stringResource(R.string.home_my_library),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PdfCategory.entries.forEach { category ->
                CategoryCard(
                    category = category,
                    count = counts[category] ?: 0,
                    isSelected = category == selected,
                    onClick = { onSelect(category) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: PdfCategory,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = category.style()
    val background = if (isSelected) {
        Brush.linearGradient(listOf(style.color, style.color.copy(alpha = 0.75f)))
    } else {
        Brush.linearGradient(listOf(style.color.copy(alpha = 0.14f), style.color.copy(alpha = 0.06f)))
    }
    val contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) Color.White.copy(alpha = 0.22f) else style.color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(style.icon, contentDescription = null, tint = if (isSelected) Color.White else style.color)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
        Text(
            text = stringResource(style.labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor.copy(alpha = 0.85f)
        )
    }
}

// ---------------------------------------------------------------------------
// File list
// ---------------------------------------------------------------------------

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    showAllVisible: Boolean,
    onShowAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(8.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (showAllVisible) {
            TextButton(onClick = onShowAll) { Text(stringResource(R.string.home_show_all)) }
        }
    }
}

@Composable
private fun PdfFileCard(
    pdfFile: PdfFile,
    showCategory: Boolean,
    fileActions: FileActions,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onMove: (PdfCategory) -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val style = pdfFile.category.style()

    Card(
        onClick = { fileActions.onOpen(pdfFile) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(style.color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(style.icon, contentDescription = null, tint = style.color)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pdfFile.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showCategory) {
                        Text(
                            text = stringResource(style.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = style.color,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(style.color.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "${formatFileSize(pdfFile.sizeBytes)} • ${dateFormatter.format(Date(pdfFile.lastModified))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    PdfCategory.entries.filter { it != pdfFile.category }.forEach { target ->
                        val label = stringResource(R.string.action_move_to, stringResource(target.style().labelRes))
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = { menuExpanded = false; onMove(target) }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyShelf(category: PdfCategory?, isSearch: Boolean, query: String) {
    val style = (category ?: PdfCategory.DOCUMENT).style()
    val title: String
    val subtitle: String?
    when {
        isSearch -> {
            title = stringResource(R.string.search_no_results, query)
            subtitle = null
        }
        category == PdfCategory.SCAN -> {
            title = stringResource(R.string.empty_scans_title)
            subtitle = stringResource(R.string.empty_scans_subtitle)
        }
        category == PdfCategory.BOOK -> {
            title = stringResource(R.string.empty_books_title)
            subtitle = stringResource(R.string.empty_books_subtitle)
        }
        category == PdfCategory.DOCUMENT -> {
            title = stringResource(R.string.empty_pdfs_title)
            subtitle = stringResource(R.string.empty_state_subtitle)
        }
        else -> {
            title = stringResource(R.string.empty_state_title)
            subtitle = stringResource(R.string.empty_state_subtitle)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(style.color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isSearch) Icons.Filled.Search else style.icon,
                contentDescription = null,
                tint = style.color,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        subtitle?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Search bar & helpers
// ---------------------------------------------------------------------------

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

/** Switches status-bar icons to light (white) while [enabled], restoring the theme default afterwards. */
@Composable
private fun LightStatusBarIcons(enabled: Boolean) {
    val view = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    DisposableEffect(enabled, darkTheme) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = if (enabled) false else !darkTheme
        onDispose { controller?.isAppearanceLightStatusBars = !darkTheme }
    }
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
