package com.akik.pdfviewer.data.pdf.ops

/**
 * Pure text-layout helpers for [PdfTextEditEngine], kept free of
 * Android/PDFBox types so they are unit-testable on the plain JVM.
 */
object PdfTextLayout {

    /** Line height as a multiple of the font size (used by both the PDF and the on-screen preview). */
    const val LINE_SPACING = 1.25f

    /**
     * Splits user text into drawable lines. PDF `showText` cannot draw line
     * breaks or most control characters, so newlines become separate lines,
     * tabs become spaces, other control characters are dropped and trailing
     * spaces are trimmed.
     */
    fun splitIntoLines(text: String): List<String> =
        text.replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace("\t", "    ")
            .split('\n')
            .map { line -> line.filter { !it.isISOControl() }.trimEnd() }
}
