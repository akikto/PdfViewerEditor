package com.akik.pdfviewer.data.pdf.ops

import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Page-level edits that don't touch page content: rotating pages and
 * removing pages. Each call reads [inputFile] and writes a new PDF to
 * `outputFile`; [inputFile] is never modified.
 */
class PdfPageEditEngine {

    /**
     * Rotates the given 0-based [pageIndices] clockwise by [degrees]
     * (90, 180 or 270), on top of any rotation the page already has.
     */
    suspend fun rotatePages(
        inputFile: File,
        pageIndices: List<Int>,
        degrees: Int,
        outputFile: File
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            require(pageIndices.isNotEmpty()) { "Select at least one page to rotate" }
            val step = PdfPageGeometry.normaliseRotation(degrees)
            require(step != 0) { "Rotation must be 90, 180 or 270 degrees" }

            val document = PDDocument.load(inputFile)
            try {
                val pageCount = document.numberOfPages
                pageIndices.distinct().forEach { index ->
                    require(index in 0 until pageCount) { "Page index $index is out of range" }
                    val page = document.getPage(index)
                    page.rotation = PdfPageGeometry.normaliseRotation(page.rotation + step)
                }
                document.save(outputFile)
            } finally {
                document.close()
            }
        }
    }

    /** Removes the given 0-based [pageIndices]. At least one page must remain. */
    suspend fun deletePages(
        inputFile: File,
        pageIndices: List<Int>,
        outputFile: File
    ): Result<Unit> = applyPageChanges(inputFile, emptyMap(), pageIndices.toSet(), outputFile)

    /**
     * Applies several page edits in one pass: [rotations] maps a 0-based page
     * index to extra clockwise rotation in degrees (multiples of 90), and
     * [deletions] lists 0-based pages to remove. At least one page must remain.
     */
    suspend fun applyPageChanges(
        inputFile: File,
        rotations: Map<Int, Int>,
        deletions: Set<Int>,
        outputFile: File
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            val effectiveRotations = rotations
                .mapValues { PdfPageGeometry.normaliseRotation(it.value) }
                .filterValues { it != 0 }
            require(effectiveRotations.isNotEmpty() || deletions.isNotEmpty()) { "No changes to save" }

            val document = PDDocument.load(inputFile)
            try {
                val pageCount = document.numberOfPages
                (effectiveRotations.keys + deletions).forEach { index ->
                    require(index in 0 until pageCount) { "Page index $index is out of range" }
                }
                require(deletions.size < pageCount) { "A PDF must keep at least one page" }

                effectiveRotations.forEach { (index, degrees) ->
                    val page = document.getPage(index)
                    page.rotation = PdfPageGeometry.normaliseRotation(page.rotation + degrees)
                }
                // Remove from the end so earlier indices stay valid.
                deletions.sortedDescending().forEach { index -> document.removePage(index) }

                document.save(outputFile)
            } finally {
                document.close()
            }
        }
    }
}
