package com.akik.pdfviewer.ui.edittext

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akik.pdfviewer.R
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
        ) {
            val bitmap = uiState.pageBitmap
            val position = uiState.positionPx

            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.errorMessage != null && bitmap == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(text = uiState.errorMessage ?: "", modifier = Modifier.padding(24.dp))
                    }
                }

                bitmap != null && position != null -> {
                    Text(
                        text = stringResource(R.string.edit_text_hint),
                        modifier = Modifier.padding(16.dp)
                    )

                    EditTextCanvas(
                        bitmap = bitmap,
                        text = uiState.text,
                        positionPx = position,
                        onPositionChanged = viewModel::updatePosition,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp)
                    )

                    OutlinedTextField(
                        value = uiState.text,
                        onValueChange = viewModel::updateText,
                        modifier = Modifier
                            .fillMaxWidth()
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

            Button(
                onClick = viewModel::save,
                enabled = !uiState.isProcessing && position != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                if (uiState.isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                }
                Text(stringResource(R.string.edit_text_action))
            }
        }
    }
}

@Composable
private fun EditTextCanvas(
    bitmap: android.graphics.Bitmap,
    text: String,
    positionPx: Pair<Float, Float>,
    onPositionChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val displayedWidthPx = with(density) { maxWidth.toPx() }
        val scale = displayedWidthPx / bitmap.width
        val displayedHeightPx = bitmap.height * scale
        val displayedHeightDp = with(density) { displayedHeightPx.toDp() }

        Box(
            modifier = Modifier
                .width(maxWidth)
                .height(displayedHeightDp)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )

            val (xPx, yPx) = positionPx
            val displayedX = xPx * scale
            val displayedY = yPx * scale

            Text(
                text = text.ifBlank { "Tap here, then type" },
                color = Color.Black,
                fontSize = 16.sp,
                modifier = Modifier
                    .offset {
                        IntOffset(displayedX.roundToInt(), displayedY.roundToInt())
                    }
                    .background(Color.White.copy(alpha = 0.75f))
                    .padding(4.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val newDisplayedX = (displayedX + dragAmount.x).coerceIn(0f, displayedWidthPx)
                            val newDisplayedY = (displayedY + dragAmount.y).coerceIn(0f, displayedHeightPx)
                            onPositionChanged(newDisplayedX / scale, newDisplayedY / scale)
                        }
                    }
            )
        }
    }
}
