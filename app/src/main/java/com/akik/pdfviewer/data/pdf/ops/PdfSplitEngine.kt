package com.akik.pdfviewer.data.pdf.ops

import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Extracts a page range from [inputFile] into a new PDF at [outputFile],
 * leaving [inputFile] untouched. [pageRange] is 1-based and inclusive
 * (page 1 is the document's first page), matching what [PdfPageRangeParser]
 * validates and what a user expects to type.
 */
class PdfSplitEngine {

    suspend fun extractRange(inputFile: File, pageRange: IntRange, outputFile: File): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                val sourceDocument = PDDocument.load(inputFile)
                try {
                    val pageCount = sourceDocument.numberOfPages
                    require(pageRange.first in 1..pageCount && pageRange.last in 1..pageCount) {
                        "Page range is outside this document's $pageCount page(s)"
                    }

                    val outputDocument = PDDocument()
                    try {
                        // Convert the 1-based inclusive user range to 0-based indices.
                        for (zeroBasedIndex in (pageRange.first - 1)..(pageRange.last - 1)) {
                            outputDocument.importPage(sourceDocument.getPage(zeroBasedIndex))
                        }
                        outputDocument.save(outputFile)
                    } finally {
                        outputDocument.close()
                    }
                } finally {
                    sourceDocument.close()
                }
            }
        }
}
