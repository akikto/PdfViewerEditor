package com.akik.pdfviewer.domain.repository

import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.akik.pdfviewer.domain.model.PdfFile
import java.io.File

/**
 * Every operation that produces a new local PDF: Merge, Split, Crop, Add
 * text (Edit), Scan to PDF, Rotate pages and Delete pages. Each method saves its result through the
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

    /**
     * Crops pages [pageIndices] (0-based) of [sourceFile] to [cropRect]
     * (display-space points, top-left origin), saving the whole document as a new PDF.
     */
    suspend fun cropPdfPages(sourceFile: PdfFile, pageIndices: List<Int>, cropRect: CropRectTopLeft): Result<PdfFile>

    /**
     * Draws [text] (may be multi-line) onto page [pageIndex] (0-based) of [sourceFile]
     * with its top-left corner at ([xPt], [yPt]) in display space, saving as a new PDF.
     * [colorRgb] is 0xRRGGBB.
     */
    suspend fun addTextToPage(
        sourceFile: PdfFile,
        pageIndex: Int,
        text: String,
        xPt: Float,
        yPt: Float,
        fontSizePt: Float,
        colorRgb: Int
    ): Result<PdfFile>

    /** Rotates pages [pageIndices] (0-based) clockwise by [degrees] (90/180/270), saving as a new PDF. */
    suspend fun rotatePages(sourceFile: PdfFile, pageIndices: List<Int>, degrees: Int): Result<PdfFile>

    /** Removes pages [pageIndices] (0-based) from [sourceFile], saving the rest as a new PDF. */
    suspend fun deletePages(sourceFile: PdfFile, pageIndices: List<Int>): Result<PdfFile>

    /**
     * Rotates and/or removes pages in one step, saving as a new PDF.
     * [rotations]: 0-based page index -> extra clockwise degrees (multiple of 90).
     * [deletions]: 0-based page indices to remove.
     */
    suspend fun organizePages(sourceFile: PdfFile, rotations: Map<Int, Int>, deletions: Set<Int>): Result<PdfFile>

    /** Builds a new PDF from [orderedImageFiles] (one captured page image per PDF page, in order). */
    suspend fun createPdfFromScans(orderedImageFiles: List<File>, desiredName: String?): Result<PdfFile>
}
