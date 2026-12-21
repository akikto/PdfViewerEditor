package com.akik.pdfviewer.ui.crop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R
import com.akik.pdfviewer.ui.common.PageNavigator
import com.akik.pdfviewer.ui.common.fitScale
import kotlin.math.roundToInt

private const val HANDLE_SIZE_DP = 24
private const val MIN_CROP_SIZE_PX = 40f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
    filePath: String,
    viewModel: CropViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(filePath) {
        viewModel.open(filePath)
    }

    LaunchedEffect(uiState.didComplete) {
        if (uiState.didComplete) onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.crop_title)) },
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
            val bitmap = uiState.pageBitmap
            val cropRect = uiState.cropRect

            if (uiState.pageCount > 1) {
                PageNavigator(
                    pageIndex = uiState.pageIndex,
                    pageCount = uiState.pageCount,
                    enabled = !uiState.isProcessing,
                    onPageSelected = viewModel::selectPage
                )
            }

            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.errorMessage != null && bitmap == null -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(text = uiState.errorMessage ?: "", modifier = Modifier.padding(24.dp))
                    }
                }

                bitmap != null && cropRect != null -> {
                    CropCanvas(
                        bitmap = bitmap,
                        cropRect = cropRect,
                        onCropRectChanged = viewModel::updateCropRect,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp)
                    )
                }
            }

            if (uiState.errorMessage != null && bitmap != null) {
                Text(
                    text = uiState.errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (uiState.pageCount > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Checkbox(
                        checked = uiState.applyToAllPages,
                        onCheckedChange = viewModel::setApplyToAllPages,
                        enabled = !uiState.isProcessing
                    )
                    Text(stringResource(R.string.crop_apply_all_pages))
                }
            }

            Button(
                onClick = viewModel::applyCrop,
                enabled = !uiState.isProcessing && !uiState.isLoading && cropRect != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                if (uiState.isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
                Text(stringResource(R.string.crop_action))
            }
        }
    }
}

/**
 * Renders the page bitmap plus a draggable crop rectangle. All touch
 * handling happens in this composable's own displayed-pixel space; rect
 * values are converted to/from the bitmap's intrinsic pixel space (what
 * [CropViewModel] stores) via [scale].
 */
@Composable
private fun CropCanvas(
    bitmap: android.graphics.Bitmap,
    cropRect: CropRectPx,
    onCropRectChanged: (CropRectPx) -> Unit,
    modifier: Modifier = Modifier
) {
    // Drag callbacks live inside long-running pointerInput coroutines, so they
    // must read the *latest* rect, not the one captured at first composition
    // (otherwise each drag restarts from the initial rect and the handle jumps back).
    val currentRect by rememberUpdatedState(cropRect)
    val currentOnChanged by rememberUpdatedState(onCropRectChanged)

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        // Fit the whole page inside the available area (width *and* height),
        // so tall pages are not cut off at the bottom.
        val scale = fitScale(bitmap, with(density) { maxWidth.toPx() }, with(density) { maxHeight.toPx() })
        val displayedWidthDp = with(density) { (bitmap.width * scale).toDp() }
        val displayedHeightDp = with(density) { (bitmap.height * scale).toDp() }
        val handleSizePx = with(density) { HANDLE_SIZE_DP.dp.toPx() }

        Box(
            modifier = Modifier
                .width(displayedWidthDp)
                .height(displayedHeightDp)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )

            // Displayed-space rectangle, derived from the bitmap-space one the ViewModel owns.
            val displayedLeft = cropRect.left * scale
            val displayedTop = cropRect.top * scale
            val displayedRight = cropRect.right * scale
            val displayedBottom = cropRect.bottom * scale

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = Color(0xFF2E7D5B),
                    topLeft = Offset(displayedLeft, displayedTop),
                    size = Size(displayedRight - displayedLeft, displayedBottom - displayedTop),
                    style = Stroke(width = 3f)
                )
            }

            CropHandle(
                centerPx = Offset(displayedLeft, displayedTop),
                handleSizePx = handleSizePx,
                onDrag = { dragAmountPx ->
                    val rect = currentRect
                    val newLeft = (rect.left + dragAmountPx.x / scale)
                        .coerceIn(0f, (rect.right - MIN_CROP_SIZE_PX).coerceAtLeast(0f))
                    val newTop = (rect.top + dragAmountPx.y / scale)
                        .coerceIn(0f, (rect.bottom - MIN_CROP_SIZE_PX).coerceAtLeast(0f))
                    currentOnChanged(rect.copy(left = newLeft, top = newTop))
                }
            )

            CropHandle(
                centerPx = Offset(displayedRight, displayedBottom),
                handleSizePx = handleSizePx,
                onDrag = { dragAmountPx ->
                    val rect = currentRect
                    val maxRight = bitmap.width.toFloat()
                    val maxBottom = bitmap.height.toFloat()
                    val newRight = (rect.right + dragAmountPx.x / scale)
                        .coerceIn((rect.left + MIN_CROP_SIZE_PX).coerceAtMost(maxRight), maxRight)
                    val newBottom = (rect.bottom + dragAmountPx.y / scale)
                        .coerceIn((rect.top + MIN_CROP_SIZE_PX).coerceAtMost(maxBottom), maxBottom)
                    currentOnChanged(rect.copy(right = newRight, bottom = newBottom))
                }
            )
        }
    }
}

/** A small draggable circle centered on [centerPx] (displayed-pixel space), reporting raw drag deltas. */
@Composable
private fun CropHandle(
    centerPx: Offset,
    handleSizePx: Float,
    onDrag: (Offset) -> Unit
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (centerPx.x - handleSizePx / 2).roundToInt(),
                    (centerPx.y - handleSizePx / 2).roundToInt()
                )
            }
            .size(HANDLE_SIZE_DP.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    currentOnDrag(dragAmount)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(color = Color(0xFF2E7D5B))
            drawCircle(color = Color.White, radius = size.minDimension / 4)
        }
    }
}

