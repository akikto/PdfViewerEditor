package com.akik.pdfviewer.data.pdf.ops

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfTextLayoutTest {

    @Test
    fun `single line text stays one line`() {
        assertEquals(listOf("Hello"), PdfTextLayout.splitIntoLines("Hello"))
    }

    @Test
    fun `all newline styles split into lines`() {
        assertEquals(listOf("a", "b", "c", "d"), PdfTextLayout.splitIntoLines("a\nb\r\nc\rd"))
    }

    @Test
    fun `tabs become spaces and other control characters are dropped`() {
        assertEquals(listOf("a    b"), PdfTextLayout.splitIntoLines("a\tb\u0007"))
    }

    @Test
    fun `empty lines are kept so spacing is preserved`() {
        assertEquals(listOf("top", "", "bottom"), PdfTextLayout.splitIntoLines("top\n\nbottom"))
    }

    @Test
    fun `bengali text passes through unchanged`() {
        assertEquals(listOf("আমার সোনার বাংলা"), PdfTextLayout.splitIntoLines("আমার সোনার বাংলা"))
    }
}
