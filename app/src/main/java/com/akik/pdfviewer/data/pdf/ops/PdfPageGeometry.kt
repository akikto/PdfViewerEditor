package com.akik.pdfviewer.data.pdf.ops

import kotlin.math.max
import kotlin.math.min

/**
 * Converts between the on-screen "display" coordinate space and PDF user
 * space for one page.
 *
 * Display space is what the user sees and touches: points measured from the
 * top-left corner of the page *as rendered* - i.e. after the page's visible
 * box (CropBox) has been applied and after the page's /Rotate value has
 * been applied. This is exactly the space `android.graphics.pdf.PdfRenderer`
 * reports page width/height in.
 *
 * PDF user space has its origin at the bottom-left, is not rotated, and may
 * have a non-zero origin (CropBox/MediaBox lower-left corner is not always
 * at 0,0).
 *
 * Kept free of PDFBox/Android types so it is unit-testable on the plain JVM.
 */
class PdfPageGeometry(
    /** Visible box lower-left X in PDF user space. */
    private val boxLeft: Float,
    /** Visible box lower-left Y in PDF user space. */
    private val boxBottom: Float,
    /** Visible box width in PDF user space (unrotated). */
    private val boxWidth: Float,
    /** Visible box height in PDF user space (unrotated). */
    private val boxHeight: Float,
    rotationDegrees: Int
) {

    /** Page rotation normalised to one of 0, 90, 180, 270 (clockwise, as in the PDF /Rotate entry). */
    val rotation: Int = normaliseRotation(rotationDegrees)

    /** Width of the page as displayed (after rotation). */
    val displayWidth: Float get() = if (rotation == 90 || rotation == 270) boxHeight else boxWidth

    /** Height of the page as displayed (after rotation). */
    val displayHeight: Float get() = if (rotation == 90 || rotation == 270) boxWidth else boxHeight

    /** Maps a display-space point (top-left origin) to a PDF user-space point. */
    fun displayToUser(displayX: Float, displayY: Float): Pair<Float, Float> {
        // (ux, uy) = offset inside the unrotated box, bottom-left origin.
        val (ux, uy) = when (rotation) {
            90 -> displayY to displayX
            180 -> (boxWidth - displayX) to displayY
            270 -> (boxWidth - displayY) to (boxHeight - displayX)
            else -> displayX to (boxHeight - displayY)
        }
        return (boxLeft + ux) to (boxBottom + uy)
    }

    /**
     * Maps a display-space rectangle (top-left origin) to a PDF user-space
     * rectangle, returned as (lowerLeftX, lowerLeftY, width, height).
     */
    fun displayRectToUser(x: Float, y: Float, width: Float, height: Float): FloatArray {
        val (x1, y1) = displayToUser(x, y)
        val (x2, y2) = displayToUser(x + width, y + height)
        val left = min(x1, x2)
        val bottom = min(y1, y2)
        return floatArrayOf(left, bottom, max(x1, x2) - left, max(y1, y2) - bottom)
    }

    /**
     * Angle (degrees, counter-clockwise in PDF user space) to rotate drawn
     * text by so that it reads left-to-right on the displayed page.
     */
    val textAngleDegrees: Int get() = rotation

    companion object {
        fun normaliseRotation(degrees: Int): Int {
            val positive = ((degrees % 360) + 360) % 360
            // Only right angles are valid for /Rotate; snap anything else.
            return (positive / 90) * 90
        }
    }
}
