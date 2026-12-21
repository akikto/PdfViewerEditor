package com.akik.pdfviewer.data.local

import android.content.Context
import com.akik.pdfviewer.data.pdf.ops.PdfCropEngine
import com.akik.pdfviewer.data.pdf.ops.PdfMergeEngine
import com.akik.pdfviewer.data.pdf.ops.PdfOperationNaming
import com.akik.pdfviewer.data.pdf.ops.PdfPageEditEngine
import com.akik.pdfviewer.data.pdf.ops.PdfSplitEngine
import com.akik.pdfviewer.data.pdf.ops.PdfTextEditEngine
import com.akik.pdfviewer.data.pdf.ops.ScanToPdfEngine
import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.akik.pdfviewer.domain.model.PdfCategory
import com.akik.pdfviewer.domain.model.PdfFile
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository
import java.io.File

/**
 * [PdfOperationsRepository] backed by the PDFBox engines in
 * [com.akik.pdfviewer.data.pdf.ops]. Every method resolves its output
 * filename through the same [PdfStorage] collision-safe naming used
 * elsewhere, then calls [pdfRepository]'s `refresh()` so the new file
 * appears in the file list immediately - callers never touch the
 * filesystem or [PdfRepository] internals directly.
 */
class LocalPdfOperationsRepository(
    context: Context,
    private val pdfRepository: PdfRepository,
    private val storage: PdfStorage = PdfStorage(context.applicationContext.filesDir),
    private val mergeEngine: PdfMergeEngine = PdfMergeEngine(),
    private val splitEngine: PdfSplitEngine = PdfSplitEngine(),
    private val cropEngine: PdfCropEngine = PdfCropEngine(),
    private val textEditEngine: PdfTextEditEngine = PdfTextEditEngine(context.applicationContext),
    private val scanEngine: ScanToPdfEngine = ScanToPdfEngine(),
    private val pageEditEngine: PdfPageEditEngine = PdfPageEditEngine()
) : PdfOperationsRepository {

    override suspend fun mergePdfs(orderedSourceFiles: List<PdfFile>, desiredName: String?): Result<PdfFile> {
        val inputFiles = orderedSourceFiles.map { File(it.id) }
        val baseName = desiredName?.trim()?.ifBlank { null } ?: PdfOperationNaming.mergeOutputNameDefault()
        val outputFile = storage.uniqueFileFor(baseName)

        return mergeEngine.merge(inputFiles, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun splitPdf(sourceFile: PdfFile, pageRange: IntRange): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val baseName = PdfOperationNaming.splitOutputName(sourceFile.displayName, pageRange.first, pageRange.last)
        val outputFile = storage.uniqueFileFor(baseName, storage.categoryOf(inputFile))

        return splitEngine.extractRange(inputFile, pageRange, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun cropPdfPages(
        sourceFile: PdfFile,
        pageIndices: List<Int>,
        cropRect: CropRectTopLeft
    ): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val baseName = PdfOperationNaming.cropOutputName(sourceFile.displayName)
        val outputFile = storage.uniqueFileFor(baseName, storage.categoryOf(inputFile))

        return cropEngine.cropPages(inputFile, pageIndices, cropRect, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun addTextToPage(
        sourceFile: PdfFile,
        pageIndex: Int,
        text: String,
        xPt: Float,
        yPt: Float,
        fontSizePt: Float,
        colorRgb: Int
    ): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val baseName = PdfOperationNaming.editOutputName(sourceFile.displayName)
        val outputFile = storage.uniqueFileFor(baseName, storage.categoryOf(inputFile))

        return textEditEngine.addText(inputFile, pageIndex, text, xPt, yPt, fontSizePt, outputFile, colorRgb)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun createPdfFromScans(orderedImageFiles: List<File>, desiredName: String?): Result<PdfFile> {
        val baseName = desiredName?.trim()?.ifBlank { null } ?: PdfOperationNaming.scanOutputNameDefault()
        val outputFile = storage.uniqueFileFor(baseName, PdfCategory.SCAN)

        return scanEngine.createFromImages(orderedImageFiles, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun rotatePages(sourceFile: PdfFile, pageIndices: List<Int>, degrees: Int): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val outputFile = storage.uniqueFileFor(PdfOperationNaming.rotateOutputName(sourceFile.displayName), storage.categoryOf(inputFile))

        return pageEditEngine.rotatePages(inputFile, pageIndices, degrees, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun deletePages(sourceFile: PdfFile, pageIndices: List<Int>): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val outputFile = storage.uniqueFileFor(PdfOperationNaming.deletePagesOutputName(sourceFile.displayName), storage.categoryOf(inputFile))

        return pageEditEngine.deletePages(inputFile, pageIndices, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    override suspend fun organizePages(
        sourceFile: PdfFile,
        rotations: Map<Int, Int>,
        deletions: Set<Int>
    ): Result<PdfFile> {
        val inputFile = File(sourceFile.id)
        val outputFile = storage.uniqueFileFor(PdfOperationNaming.organizeOutputName(sourceFile.displayName), storage.categoryOf(inputFile))

        return pageEditEngine.applyPageChanges(inputFile, rotations, deletions, outputFile)
            .mapCatching { outputFile.toPdfFile() }
            .also { if (it.isSuccess) pdfRepository.refresh() }
    }

    private fun File.toPdfFile(): PdfFile = PdfFile(
        id = absolutePath,
        displayName = nameWithoutExtension,
        sizeBytes = length(),
        lastModified = lastModified(),
        category = storage.categoryOf(this)
    )
}
