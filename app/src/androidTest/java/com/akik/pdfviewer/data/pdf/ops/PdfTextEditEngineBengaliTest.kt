package com.akik.pdfviewer.data.pdf.ops

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Exercises [PdfTextEditEngine] end to end with real Bengali text, on a
 * real Android runtime (needed because [PdfTextEditEngine] reads a font
 * from `AssetManager` and drives real PDFBox-Android font-embedding code).
 *
 * Requires:
 * - The font asset at `assets/fonts/NotoSansBengali-Regular.ttf` to
 *   actually be present (see `assets/fonts/NOTICE.md`) - without it this
 *   test fails with the engine's own "font is missing" error, which is
 *   the correct, honest failure mode rather than a silent skip.
 * - A connected device or emulator, since this lives under
 *   `androidTest` (instrumented tests), not `test` (plain JVM). The
 *   current `.github/workflows/build.yml` only runs `assembleDebug`, so
 *   this test does not execute in that CI job as configured.
 */
@RunWith(AndroidJUnit4::class)
class PdfTextEditEngineBengaliTest {

    private val bengaliSample = "বাংলা লেখা পরীক্ষা" // "Bengali writing test"

    @Test
    fun addText_withBengaliText_producesAValidPdfWithoutThrowing() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val engine = PdfTextEditEngine(context)

        val inputFile = File(context.cacheDir, "bengali_test_input_${System.currentTimeMillis()}.pdf")
        val outputFile = File(context.cacheDir, "bengali_test_output_${System.currentTimeMillis()}.pdf")
        createSinglePageBlankPdf(inputFile)

        try {
            val result = engine.addText(
                inputFile = inputFile,
                pageIndex = 0,
                text = bengaliSample,
                xPt = 50f,
                yPt = 50f,
                fontSizePt = 18f,
                outputFile = outputFile
            )

            assertTrue(
                "Expected addText to succeed with Bengali input, but failed with: ${result.exceptionOrNull()}",
                result.isSuccess
            )
            assertTrue("Output PDF should exist", outputFile.exists())
            assertTrue("Output PDF should be non-empty", outputFile.length() > 0)

            // Confirm the output is actually a valid, openable PDF with the same page count.
            PDDocument.load(outputFile).use { doc ->
                assertEquals(1, doc.numberOfPages)
            }
        } finally {
            inputFile.delete()
            outputFile.delete()
        }
    }

    @Test
    fun addText_withLatinText_stillSucceeds() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val engine = PdfTextEditEngine(context)

        val inputFile = File(context.cacheDir, "latin_test_input_${System.currentTimeMillis()}.pdf")
        val outputFile = File(context.cacheDir, "latin_test_output_${System.currentTimeMillis()}.pdf")
        createSinglePageBlankPdf(inputFile)

        try {
            val result = engine.addText(
                inputFile = inputFile,
                pageIndex = 0,
                text = "Hello, world",
                xPt = 50f,
                yPt = 50f,
                fontSizePt = 18f,
                outputFile = outputFile
            )

            assertTrue(
                "Expected addText to still succeed with Latin input: ${result.exceptionOrNull()}",
                result.isSuccess
            )
        } finally {
            inputFile.delete()
            outputFile.delete()
        }
    }

    private fun createSinglePageBlankPdf(target: File) {
        val document = PDDocument()
        try {
            document.addPage(PDPage())
            document.save(target)
        } finally {
            document.close()
        }
    }
}

/** Closes a [PDDocument] with explicit try/finally, avoiding any assumption about Closeable. */
private inline fun <T> PDDocument.use(block: (PDDocument) -> T): T {
    try {
        return block(this)
    } finally {
        close()
    }
}
