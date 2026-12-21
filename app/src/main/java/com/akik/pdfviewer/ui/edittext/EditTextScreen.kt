package com.akik.pdfviewer.ui.edittext

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.akik.pdfviewer.R
import com.akik.pdfviewer.data.pdf.ops.PdfTextLayout
import com.akik.pdfviewer.ui.common.PageNavigator
import com.akik.pdfviewer.ui.common.fitScale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTextScreen(
    filePath: String,
    viewModel: EditTextViewModel,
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
                title = { Text(stringResource(R.string.edit_text_title)) },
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
                .imePadding()
        ) {
            val bitmap = uiState.pageBitmap
            val position = uiState.positionPx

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

                bitmap == null || position == null -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(text = uiState.errorMessage ?: "", modifier = Modifier.padding(24.dp))
                    }
                }

                else -> {
                    EditTextCanvas(
                        bitmap = bitmap,
                        pageWidthPt = uiState.pageWidthPt,
                        text = uiState.text,
                        fontSizePt = uiState.fontSizePt,
                        textColor = Color(0xFF000000 or uiState.color.rgb.toLong()),
                        positionPx = position,
                        onPositionChanged = viewModel::updatePosition,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp)
                    )
                }
            }

            TextStyleRow(
                fontSizePt = uiState.fontSizePt,
                color = uiState.color,
                onFontSizeSelected = viewModel::updateFontSize,
                onColorSelected = viewModel::updateColor
            )

            OutlinedTextField(
                value = uiState.text,
                onValueChange = viewModel::updateText,
                label = { Text(stringResource(R.string.edit_text_hint)) },
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            if (uiState.errorMessage != null && bitmap != null) {
                Text(
                    text = uiState.errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Button(
                onClick = viewModel::save,
                enabled = !uiState.isProcessing && !uiState.isLoading && position != null,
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
                Text(stringResource(R.string.edit_text_action))
            }
        }
    }
}

@Composable
private fun TextStyleRow(
    fontSizePt: Float,
    color: TextColorOption,
    onFontSizeSelected: (Float) -> Unit,
    onColorSelected: (TextColorOption) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FONT_SIZE_OPTIONS_PT.forEach { size ->
            FilterChip(
                selected = size == fontSizePt,
                onClick = { onFontSizeSelected(size) },
                label = { Text(stringResource(R.string.edit_text_font_size, size.roundToInt())) }
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextColorOption.entries.forEach { option ->
            val selected = option == color
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF000000 or option.rgb.toLong()))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onColorSelected(option) }
            )
        }
    }
}

/**
 * Shows the page with a draggable preview of the text. The preview is drawn
 * at the same size (relative to the page) as the text that will be saved,
 * so what the user places is what ends up in the PDF.
 */
@Composable
private fun EditTextCanvas(
    bitmap: android.graphics.Bitmap,
    pageWidthPt: Float,
    text: String,
    fontSizePt: Float,
    textColor: Color,
    positionPx: Pair<Float, Float>,
    onPositionChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // The drag handler lives in a long-running pointerInput coroutine, so it must
    // read the latest position, not the one captured at first composition.
    val currentPosition by rememberUpdatedState(positionPx)
    val currentOnPositionChanged by rememberUpdatedState(onPositionChanged)

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        val scale = fitScale(bitmap, with(density) { maxWidth.toPx() }, with(density) { maxHeight.toPx() })
        val displayedWidthPx = bitmap.width * scale
        val displayedHeightPx = bitmap.height * scale
        val currentScale by rememberUpdatedState(scale)

        // Screen pixels per PDF point, used to size the preview text like the saved text.
        val pxPerPt = if (pageWidthPt > 0f) displayedWidthPx / pageWidthPt else 1f
        val previewFontSize = with(density) { (fontSizePt * pxPerPt).toSp() }
        val previewLineHeight = with(density) { (fontSizePt * PdfTextLayout.LINE_SPACING * pxPerPt).toSp() }

        Box(
            modifier = Modifier
                .width(with(density) { displayedWidthPx.toDp() })
                .height(with(density) { displayedHeightPx.toDp() })
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )

            val (xPx, yPx) = positionPx
            Text(
                text = text.ifBlank { stringResource(R.string.edit_text_placeholder) },
                color = if (text.isBlank()) Color.Gray else textColor,
                fontSize = previewFontSize,
                lineHeight = previewLineHeight,
                modifier = Modifier
                    .offset { IntOffset((xPx * scale).roundToInt(), (yPx * scale).roundToInt()) }
                    .background(Color(0x33FFEB3B))
                    .pointerInput(bitmap) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val s = currentScale
                            val (oldX, oldY) = currentPosition
                            val newX = (oldX + dragAmount.x / s).coerceIn(0f, bitmap.width.toFloat())
                            val newY = (oldY + dragAmount.y / s).coerceIn(0f, bitmap.height.toFloat())
                            currentOnPositionChanged(newX, newY)
                        }
                    }
            )
        }
    }
}
