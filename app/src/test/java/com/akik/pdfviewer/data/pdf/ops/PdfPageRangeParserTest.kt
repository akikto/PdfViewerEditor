package com.akik.pdfviewer.data.pdf.ops

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPageRangeParserTest {

    @Test
    fun `parse accepts a valid in-bounds range`() {
        val result = PdfPageRangeParser.parse("2", "5", totalPages = 10)

        assertTrue(result.isSuccess)
        assertEquals(2..5, result.getOrNull())
    }

    @Test
    fun `parse accepts a single-page range`() {
        val result = PdfPageRangeParser.parse("3", "3", totalPages = 10)

        assertTrue(result.isSuccess)
        assertEquals(3..3, result.getOrNull())
    }

    @Test
    fun `parse rejects non-numeric input`() {
        val result = PdfPageRangeParser.parse("abc", "5", totalPages = 10)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse rejects blank input`() {
        val result = PdfPageRangeParser.parse("", "5", totalPages = 10)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse rejects start greater than end`() {
        val result = PdfPageRangeParser.parse("6", "2", totalPages = 10)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse rejects pages below 1`() {
        val result = PdfPageRangeParser.parse("0", "2", totalPages = 10)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse rejects end page beyond total pages`() {
        val result = PdfPageRangeParser.parse("1", "11", totalPages = 10)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse rejects when document has no pages`() {
        val result = PdfPageRangeParser.parse("1", "1", totalPages = 0)

        assertTrue(result.isFailure)
    }

    @Test
    fun `parse accepts the full document range`() {
        val result = PdfPageRangeParser.parse("1", "10", totalPages = 10)

        assertTrue(result.isSuccess)
        assertEquals(1..10, result.getOrNull())
    }
}
