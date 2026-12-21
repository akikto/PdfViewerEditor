package com.akik.pdfviewer.ui.common

import android.graphics.Bitmap

/** Largest uniform scale at which [bitmap] fits inside [maxWidthPx] x [maxHeightPx]. */
fun fitScale(bitmap: Bitmap, maxWidthPx: Float, maxHeightPx: Float): Float {
    val byWidth = maxWidthPx / bitmap.width
    val byHeight = if (maxHeightPx.isFinite() && maxHeightPx > 0f) maxHeightPx / bitmap.height else byWidth
    return minOf(byWidth, byHeight)
}
