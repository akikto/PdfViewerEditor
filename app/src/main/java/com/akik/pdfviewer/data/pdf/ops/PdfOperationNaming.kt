package com.akik.pdfviewer.data.pdf.ops

/**
 * Pure filename-building helpers for every PDF-generating feature.
 * Kept free of Android/PDFBox dependencies so this logic is directly
 * unit-testable on the JVM, the same way [com.akik.pdfviewer.data.local.PdfStorage]
 * is tested. Actual collision handling (e.g. appending " (2)") is left to
 * [com.akik.pdfviewer.data.local.PdfStorage.uniqueFileFor], which every engine
 * calls with the base name produced here.
 */
object PdfOperationNaming {

    /** e.g. splitOutputName("Report", 3, 5) -> "Report (p3-5)" ; splitOutputName("Report", 4, 4) -> "Report (p4)" */
    fun splitOutputName(sourceBaseName: String, startPage: Int, endPage: Int): String {
        val suffix = if (startPage == endPage) "p$startPage" else "p$startPage-$endPage"
        return "$sourceBaseName ($suffix)"
    }

    /** Default suggested name for a merge result, before the user edits it. */
    fun mergeOutputNameDefault(): String = "Merged PDF"

    /** Default suggested name for a Scan to PDF result, before the user edits it. */
    fun scanOutputNameDefault(): String = "Scan"

    /** e.g. cropOutputName("Report") -> "Report (cropped)" */
    fun cropOutputName(sourceBaseName: String): String = "$sourceBaseName (cropped)"

    /** e.g. editOutputName("Report") -> "Report (edited)" */
    fun editOutputName(sourceBaseName: String): String = "$sourceBaseName (edited)"

    /** e.g. rotateOutputName("Report") -> "Report (rotated)" */
    fun rotateOutputName(sourceBaseName: String): String = "$sourceBaseName (rotated)"

    /** e.g. deletePagesOutputName("Report") -> "Report (pages removed)" */
    fun deletePagesOutputName(sourceBaseName: String): String = "$sourceBaseName (pages removed)"

    /** e.g. organizeOutputName("Report") -> "Report (organized)" */
    fun organizeOutputName(sourceBaseName: String): String = "$sourceBaseName (organized)"
}
