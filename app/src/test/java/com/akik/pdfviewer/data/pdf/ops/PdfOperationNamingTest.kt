package com.akik.pdfviewer.data.pdf.ops

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfOperationNamingTest {

    @Test
    fun `splitOutputName uses a single page label when start equals end`() {
        val name = PdfOperationNaming.splitOutputName("Report", 4, 4)

        assertEquals("Report (p4)", name)
    }

    @Test
    fun `splitOutputName uses a range label when start differs from end`() {
        val name = PdfOperationNaming.splitOutputName("Report", 3, 5)

        assertEquals("Report (p3-5)", name)
    }

    @Test
    fun `mergeOutputNameDefault is stable and non-blank`() {
        val name = PdfOperationNaming.mergeOutputNameDefault()

        assertEquals("Merged PDF", name)
    }

    @Test
    fun `scanOutputNameDefault is stable and non-blank`() {
        val name = PdfOperationNaming.scanOutputNameDefault()

        assertEquals("Scan", name)
    }

    @Test
    fun `cropOutputName appends a cropped suffix`() {
        val name = PdfOperationNaming.cropOutputName("Invoice")

        assertEquals("Invoice (cropped)", name)
    }

    @Test
    fun `editOutputName appends an edited suffix`() {
        val name = PdfOperationNaming.editOutputName("Invoice")

        assertEquals("Invoice (edited)", name)
    }

    @Test
    fun `rotate, delete-pages and organize names describe the change`() {
        assertEquals("Report (rotated)", PdfOperationNaming.rotateOutputName("Report"))
        assertEquals("Report (pages removed)", PdfOperationNaming.deletePagesOutputName("Report"))
        assertEquals("Report (organized)", PdfOperationNaming.organizeOutputName("Report"))
    }
}
