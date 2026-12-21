package com.akik.pdfviewer.data.pdf.ops

import com.akik.pdfviewer.domain.model.CropRectTopLeft
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Crops the given [pageIndices] (0-based) of [inputFile] to [cropRect],
 * saving the whole document as a new PDF at [outputFile]. Pages not in
 * [pageIndices] are copied unchanged. [inputFile] itself is left untouched.
 *
 * [cropRect] is in display space (PDF points, top-left origin of the page as
 * it is shown on screen). It is converted per page through
 * [PdfPageGeometry], so pages with a non-zero box origin or a /Rotate value
 * are cropped where the user actually drew the rectangle.
 *
 * When cropping several pages with one rectangle, the rectangle is clamped
 * to each page's own bounds, so pages of different sizes still work.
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
                pageIndices.distinct().forEach { index ->
                    require(index in 0 until pageCount) { "Page index $index is out of range" }

                    val page = document.getPage(index)
                    val geometry = page.geometry()

                    // Clamp to this page's displayed bounds.
                    val left = cropRect.x.coerceIn(0f, geometry.displayWidth)
                    val top = cropRect.y.coerceIn(0f, geometry.displayHeight)
                    val right = (cropRect.x + cropRect.width).coerceIn(left, geometry.displayWidth)
                    val bottom = (cropRect.y + cropRect.height).coerceIn(top, geometry.displayHeight)
                    require(right - left > 1f && bottom - top > 1f) {
                        "Crop area is outside page ${index + 1}"
                    }

                    val box = geometry.displayRectToUser(left, top, right - left, bottom - top)
                    val newBox = PDRectangle(box[0], box[1], box[2], box[3])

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

/** Builds display-space geometry for a PDFBox page (visible CropBox + /Rotate). */
internal fun PDPage.geometry(): PdfPageGeometry {
    val box = cropBox
    return PdfPageGeometry(
        boxLeft = box.lowerLeftX,
        boxBottom = box.lowerLeftY,
        boxWidth = box.width,
        boxHeight = box.height,
        rotationDegrees = rotation
    )
}
