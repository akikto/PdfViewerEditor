package com.akik.pdfviewer.ui.scan

import android.Manifest
import android.widget.Toast
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    viewModel: ScanViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(uiState.didComplete) {
        if (uiState.didComplete) onDone()
    }

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success -> viewModel.onCaptureResult(success) }

    var pendingPermissionCapture by remember { mutableStateOf(false) }
    val permissionDeniedMessage = stringResource(R.string.scan_camera_permission_needed)
    val noCameraMessage = stringResource(R.string.scan_no_camera_app)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingPermissionCapture) {
            captureLauncher.launch(viewModel.prepareNextCaptureUri())
        } else if (!granted) {
            Toast.makeText(context, permissionDeniedMessage, Toast.LENGTH_LONG).show()
        }
        pendingPermissionCapture = false
    }

    fun capturePage() {
        val hasPermission = context.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            try {
                captureLauncher.launch(viewModel.prepareNextCaptureUri())
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(context, noCameraMessage, Toast.LENGTH_LONG).show()
            }
        } else {
            pendingPermissionCapture = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scan_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Text(
                text = stringResource(R.string.scan_pages_captured, uiState.capturedFiles.size),
                modifier = Modifier.padding(16.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(uiState.capturedFiles, key = { it.absolutePath }) { file ->
                    ScanPageRow(
                        file = file,
                        onMoveUp = { viewModel.moveUp(file) },
                        onMoveDown = { viewModel.moveDown(file) },
                        onRemove = { viewModel.removePage(file) }
                    )
                }
            }

            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { capturePage() },
                    enabled = !uiState.isProcessing,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.scan_capture_page))
                }

                Button(
                    onClick = viewModel::createPdf,
                    enabled = !uiState.isProcessing && uiState.capturedFiles.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (uiState.isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                    }
                    Text(stringResource(R.string.scan_create_pdf))
                }
            }
        }
    }
}

@Composable
private fun ScanPageRow(
    file: File,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val thumbnail = rememberDownsampledThumbnail(file)

    ListItem(
        leadingContent = {
            Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                if (thumbnail != null) {
                    Image(bitmap = thumbnail.asImageBitmap(), contentDescription = null)
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }
        },
        headlineContent = { Text(file.name) },
        trailingContent = {
            Row {
                IconButton(onClick = onMoveUp) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.merge_move_up))
                }
                IconButton(onClick = onMoveDown) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.merge_move_down))
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_remove))
                }
            }
        }
    )
}

@Composable
private fun rememberDownsampledThumbnail(file: File): Bitmap? {
    val state by produceState<Bitmap?>(initialValue = null, key1 = file.absolutePath) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > THUMBNAIL_TARGET_PX ||
                    bounds.outHeight / sampleSize > THUMBNAIL_TARGET_PX
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeFile(file.absolutePath, options)
            }.getOrNull()
        }
    }
    return state
}

private const val THUMBNAIL_TARGET_PX = 150
