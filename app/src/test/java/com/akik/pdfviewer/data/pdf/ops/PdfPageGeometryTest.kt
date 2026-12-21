package com.akik.pdfviewer.data.pdf.ops

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPageGeometryTest {

    private val delta = 0.001f

    // A 600 x 800 pt visible box whose lower-left corner is not at the origin.
    private fun geometry(rotation: Int) = PdfPageGeometry(
        boxLeft = 10f,
        boxBottom = 20f,
        boxWidth = 600f,
        boxHeight = 800f,
        rotationDegrees = rotation
    )

    private fun assertPoint(expectedX: Float, expectedY: Float, actual: Pair<Float, Float>) {
        assertEquals(expectedX, actual.first, delta)
        assertEquals(expectedY, actual.second, delta)
    }

    @Test
    fun `unrotated page maps top-left display origin to top-left of the box`() {
        val g = geometry(0)
        assertEquals(600f, g.displayWidth, delta)
        assertEquals(800f, g.displayHeight, delta)
        assertPoint(10f, 820f, g.displayToUser(0f, 0f))
        assertPoint(610f, 20f, g.displayToUser(600f, 800f))
        assertPoint(110f, 770f, g.displayToUser(100f, 50f))
    }

    @Test
    fun `page rotated 90 swaps displayed width and height`() {
        val g = geometry(90)
        assertEquals(800f, g.displayWidth, delta)
        assertEquals(600f, g.displayHeight, delta)
        // Displayed top-left is the unrotated bottom-left corner.
        assertPoint(10f, 20f, g.displayToUser(0f, 0f))
        // Displayed bottom-right is the unrotated top-right corner.
        assertPoint(610f, 820f, g.displayToUser(800f, 600f))
    }

    @Test
    fun `page rotated 180 maps display origin to unrotated bottom-right`() {
        val g = geometry(180)
        assertPoint(610f, 20f, g.displayToUser(0f, 0f))
        assertPoint(10f, 820f, g.displayToUser(600f, 800f))
    }

    @Test
    fun `page rotated 270 maps display origin to unrotated top-right`() {
        val g = geometry(270)
        assertEquals(800f, g.displayWidth, delta)
        assertPoint(610f, 820f, g.displayToUser(0f, 0f))
        assertPoint(10f, 20f, g.displayToUser(800f, 600f))
    }

    @Test
    fun `display rect converts to a normalised user-space rect`() {
        val rect = geometry(0).displayRectToUser(100f, 50f, 200f, 300f)
        assertArrayEquals(floatArrayOf(110f, 470f, 200f, 300f), rect, delta)

        val rotated = geometry(90).displayRectToUser(100f, 50f, 200f, 300f)
        // x range comes from display y (50..350), y range from display x (100..300).
        assertArrayEquals(floatArrayOf(60f, 120f, 300f, 200f), rotated, delta)
    }

    @Test
    fun `rotation is normalised to a right angle`() {
        assertEquals(0, PdfPageGeometry.normaliseRotation(360))
        assertEquals(270, PdfPageGeometry.normaliseRotation(-90))
        assertEquals(90, PdfPageGeometry.normaliseRotation(450))
        assertEquals(180, PdfPageGeometry.normaliseRotation(-180))
    }
}
