package com.akik.pdfviewer.domain.repository

import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.akik.pdfviewer.domain.model.PdfFile
import java.io.File

/**
 * Every operation that produces a new local PDF: Merge, Split, Crop, Add
 * text (Edit), and Scan to PDF. Each method saves its result through the
 * same [PdfStorage][com.akik.pdfviewer.data.local.PdfStorage] naming/
 * collision logic [PdfRepository] uses, and the result immediately shows up
 * in [PdfRepository.pdfFiles] - callers don't need to call `refresh()`
 * themselves.
 */
interface PdfOperationsRepository {

    /** Merges [orderedSourceFiles] (already in the desired output order) into one new PDF. */
    suspend fun mergePdfs(orderedSourceFiles: List<PdfFile>, desiredName: String?): Result<PdfFile>

    /** Extracts [pageRange] (1-based, inclusive) from [sourceFile] into a new PDF. */
    suspend fun splitPdf(sourceFile: PdfFile, pageRange: IntRange): Result<PdfFile>

    /** Crops page [pageIndex] (0-based) of [sourceFile] to [cropRect], saving the whole document as a new PDF. */
    suspend fun cropPdfPage(sourceFile: PdfFile, pageIndex: Int, cropRect: CropRectTopLeft): Result<PdfFile>

    /** Draws [text] onto page [pageIndex] (0-based) of [sourceFile] at the given position, saving as a new PDF. */
    suspend fun addTextToPage(
        sourceFile: PdfFile,
        pageIndex: Int,
        text: String,
        xPt: Float,
        yPt: Float,
        fontSizePt: Float
    ): Result<PdfFile>

    /** Builds a new PDF from [orderedImageFiles] (one captured page image per PDF page, in order). */
    suspend fun createPdfFromScans(orderedImageFiles: List<File>, desiredName: String?): Result<PdfFile>
}
