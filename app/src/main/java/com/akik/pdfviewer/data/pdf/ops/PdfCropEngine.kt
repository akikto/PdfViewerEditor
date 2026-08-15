package com.akik.pdfviewer.data.pdf.ops

import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Crops the given [pageIndices] (0-based) of [inputFile] to [cropRect],
 * saving the whole document as a new PDF at [outputFile]. Pages not in
 * [pageIndices] are copied unchanged. [inputFile] itself is left untouched.
 *
 * Both MediaBox and CropBox are set to the same rectangle for the widest
 * viewer compatibility.
 */
class PdfCropEngine {

    suspend fun cropPages(
        inputFile: File,
        pageIndices: List<Int>,
        cropRect: CropRectTopLeft,
        outputFile: File
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            require(pageIndices.isNotEmpty()) { "Select at least one page to crop" }
            require(cropRect.width > 0f && cropRect.height > 0f) { "Crop area must have a positive size" }

            val document = PDDocument.load(inputFile)
            try {
                val pageCount = document.numberOfPages
                pageIndices.forEach { index ->
                    require(index in 0 until pageCount) { "Page index $index is out of range" }

                    val page = document.getPage(index)
                    val pageHeight = page.mediaBox.height

                    // Flip the top-left-origin crop rect (matches the on-screen bitmap)
                    // into PDF's bottom-left-origin coordinate space.
                    val lowerLeftY = pageHeight - (cropRect.y + cropRect.height)
                    val newBox = PDRectangle(cropRect.x, lowerLeftY, cropRect.width, cropRect.height)

                    page.mediaBox = newBox
                    page.cropBox = newBox
                }
                document.save(outputFile)
            } finally {
                document.close()
            }
        }
    }
}
