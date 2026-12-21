package com.akik.pdfviewer.domain.model

/**
 * A PDF document stored in this app's private local storage.
 *
 * [id] is the absolute file path and doubles as a stable identifier, since the
 * repository stores exactly one file per name inside each managed folder.
 */
data class PdfFile(
    val id: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val category: PdfCategory = PdfCategory.DOCUMENT
)
