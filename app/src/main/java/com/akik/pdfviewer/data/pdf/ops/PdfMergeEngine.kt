package com.akik.pdfviewer.data.pdf.ops

import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Merges PDFs in the caller-supplied order into a single new PDF, leaving
 * every source file untouched.
 *
 * Pages are copied via [PDDocument.importPage] (rather than
 * `PDFMergerUtility`) so the merge order matches [orderedInputFiles]
 * exactly, which is what a user rearranging files in the UI expects.
 *
 * Documents are closed with explicit try/finally rather than Kotlin's
 * `.use {}` to avoid relying on whether [PDDocument] implements
 * `Closeable` in this library version.
 */
class PdfMergeEngine {

    suspend fun merge(orderedInputFiles: List<File>, outputFile: File): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                require(orderedInputFiles.size >= 2) { "Select at least two PDFs to merge" }

                val mergedDocument = PDDocument()
                try {
                    orderedInputFiles.forEach { inputFile ->
                        val sourceDocument = PDDocument.load(inputFile)
                        try {
                            sourceDocument.pages.forEach { page ->
                                mergedDocument.importPage(page)
                            }
                        } finally {
                            sourceDocument.close()
                        }
                    }
                    mergedDocument.save(outputFile)
                } finally {
                    mergedDocument.close()
                }
            }
        }
}
