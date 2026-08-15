package com.akik.pdfviewer.data.pdf.ops

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Builds a new PDF from a sequence of captured page images, one image per
 * page, in the given order. Each image is downscaled and rotation-corrected
 * by [ScanImageProcessor] first, so large camera photos don't bloat the
 * resulting PDF or spike memory use.
 */
class ScanToPdfEngine(
    private val imageProcessor: ScanImageProcessor = ScanImageProcessor()
) {

    suspend fun createFromImages(orderedImageFiles: List<File>, outputFile: File): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                require(orderedImageFiles.isNotEmpty()) { "Capture at least one page first" }

                val document = PDDocument()
                try {
                    orderedImageFiles.forEach { imageFile ->
                        val processed = imageProcessor.process(imageFile).getOrThrow()
                        val pdImage = JPEGFactory.createFromByteArray(document, processed.jpegBytes)

                        // Page size in points, at a scan-appropriate DPI, so a phone
                        // photo produces a normally-proportioned document page rather
                        // than an oversized one.
                        val pageWidthPt = processed.widthPx * POINTS_PER_INCH / SCAN_DPI
                        val pageHeightPt = processed.heightPx * POINTS_PER_INCH / SCAN_DPI

                        val page = PDPage(PDRectangle(pageWidthPt, pageHeightPt))
                        document.addPage(page)

                        val contentStream = PDPageContentStream(document, page)
                        try {
                            contentStream.drawImage(pdImage, 0f, 0f, pageWidthPt, pageHeightPt)
                        } finally {
                            contentStream.close()
                        }
                    }
                    document.save(outputFile)
                } finally {
                    document.close()
                }
            }
        }

    private companion object {
        const val POINTS_PER_INCH = 72f
        const val SCAN_DPI = 150f
    }
}
