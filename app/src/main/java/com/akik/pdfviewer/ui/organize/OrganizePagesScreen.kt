package com.akik.pdfviewer.ui.organize

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizePagesScreen(
    filePath: String,
    viewModel: OrganizePagesViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val thumbnails by viewModel.thumbnails.collectAsState()

    LaunchedEffect(filePath) { viewModel.open(filePath) }
    LaunchedEffect(uiState.didComplete) { if (uiState.didComplete) onDone() }

    val hasSelection = uiState.selectedPages.isNotEmpty()
    val busy = uiState.isProcessing || uiState.isLoading

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (hasSelection) {
                            stringResource(R.string.organize_selected_count, uiState.selectedPages.size)
                        } else {
                            stringResource(R.string.organize_title)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::selectAll, enabled = !busy && uiState.pageCount > 0) {
                        Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.organize_select_all))
                    }
                    TextButton(onClick = viewModel::save, enabled = !busy && uiState.hasChanges) {
                        if (uiState.isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        Text(stringResource(R.string.organize_save))
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    BottomAction(
                        label = stringResource(R.string.organize_rotate_left),
                        enabled = hasSelection && !busy,
                        onClick = { viewModel.rotateSelected(-90) }
                    ) { Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null) }
                    BottomAction(
                        label = stringResource(R.string.organize_rotate_right),
                        enabled = hasSelection && !busy,
                        onClick = { viewModel.rotateSelected(90) }
                    ) { Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null) }
                    BottomAction(
                        label = stringResource(R.string.organize_delete_restore),
                        enabled = hasSelection && !busy,
                        onClick = viewModel::toggleDeleteSelected
                    ) { Icon(Icons.Filled.Delete, contentDescription = null) }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Text(
                text = uiState.errorMessage ?: stringResource(R.string.organize_hint),
                color = if (uiState.errorMessage != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(count = uiState.pageCount, key = { it }) { pageIndex ->
                        LaunchedEffect(pageIndex) { viewModel.requestThumbnail(pageIndex) }
                        PageThumbnail(
                            pageNumber = pageIndex + 1,
                            bitmap = thumbnails[pageIndex],
                            rotationDegrees = uiState.rotations[pageIndex] ?: 0,
                            isSelected = pageIndex in uiState.selectedPages,
                            isDeleted = pageIndex in uiState.deletedPages,
                            onClick = { if (!busy) viewModel.toggleSelected(pageIndex) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, enabled = enabled) { icon() }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.alpha(if (enabled) 1f else 0.4f)
        )
    }
}

@Composable
private fun PageThumbnail(
    pageNumber: Int,
    bitmap: android.graphics.Bitmap?,
    rotationDegrees: Int,
    isSelected: Boolean,
    isDeleted: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = shape,
            tonalElevation = 1.dp,
            border = if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.organize_page_label, pageNumber),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = rotationDegrees.toFloat() }
                            .border(0.5.dp, Color.LightGray)
                            .alpha(if (isDeleted) 0.25f else 1f)
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                if (isDeleted) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.organize_marked_deleted),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp)
                    )
                }
                if (isSelected) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                    )
                }
            }
        }
        Text(
            text = pageNumber.toString(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
