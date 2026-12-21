package com.akik.pdfviewer.domain.model

/**
 * The shelf a PDF lives on in the home screen. Stored on disk as a
 * sub-folder of the app's `pdfs/` folder, so the filesystem stays the single
 * source of truth (no database needed).
 *
 * [folderName] is empty for [DOCUMENT]: ordinary PDFs live directly in `pdfs/`,
 * which keeps every file imported before categories existed where it was.
 */
enum class PdfCategory(val folderName: String) {
    DOCUMENT(""),
    SCAN("scans"),
    BOOK("books")
}
