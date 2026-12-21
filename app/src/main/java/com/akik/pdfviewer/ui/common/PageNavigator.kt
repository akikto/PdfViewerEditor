package com.akik.pdfviewer.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.akik.pdfviewer.R

/** "‹  Page 3 of 10  ›" row used by single-page editing screens (Crop, Add text). */
@Composable
fun PageNavigator(
    pageIndex: Int,
    pageCount: Int,
    enabled: Boolean,
    onPageSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { onPageSelected(pageIndex - 1) },
            enabled = enabled && pageIndex > 0
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.page_previous)
            )
        }
        Text(
            text = stringResource(R.string.viewer_page_indicator, pageIndex + 1, pageCount),
            style = MaterialTheme.typography.titleSmall
        )
        IconButton(
            onClick = { onPageSelected(pageIndex + 1) },
            enabled = enabled && pageIndex < pageCount - 1
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.page_next)
            )
        }
    }
}
