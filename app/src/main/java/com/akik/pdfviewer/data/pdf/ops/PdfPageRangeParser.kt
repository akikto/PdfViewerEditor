package com.akik.pdfviewer.data.pdf.ops

/**
 * Parses and validates a user-entered "start,end" page range against a
 * document's actual page count. Pages are 1-based from the user's point of
 * view (page 1 is the first page), matching what people expect to type.
 *
 * Kept dependency-free so it's directly unit-testable, independent of
 * PDFBox or any Android class.
 */
object PdfPageRangeParser {

    /**
     * Returns a validated 1-based [IntRange] (inclusive) on success.
     * Fails with a descriptive message the UI can show directly if the
     * input is blank, non-numeric, out of bounds, or start > end.
     */
    fun parse(startText: String, endText: String, totalPages: Int): Result<IntRange> {
        val start = startText.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid start page"))
        val end = endText.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid end page"))

        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("Document has no pages"))
        }
        if (start < 1 || end < 1) {
            return Result.failure(IllegalArgumentException("Pages must be 1 or greater"))
        }
        if (start > totalPages || end > totalPages) {
            return Result.failure(IllegalArgumentException("This document only has $totalPages page(s)"))
        }
        if (start > end) {
            return Result.failure(IllegalArgumentException("Start page must not be after end page"))
        }

        return Result.success(start..end)
    }
}
