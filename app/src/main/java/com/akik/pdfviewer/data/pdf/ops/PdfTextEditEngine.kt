package com.akik.pdfviewer.data.pdf.ops

import android.content.Context
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Draws [text] onto page [pageIndex] (0-based) of [inputFile] at the given
 * position, saving the whole document as a new PDF at [outputFile].
 * [inputFile] itself is left untouched.
 *
 * [xPt]/[yPt] are in PDF points measured from the page's top-left corner
 * (matching on-screen bitmap coordinates); this class converts them to
 * PDF's bottom-left-origin space internally.
 *
 * Opens the content stream in [PDPageContentStream.AppendMode.APPEND] so
 * existing page content is preserved and the new text is layered on top.
 *
 * ## Unicode / Bengali support
 * Text is drawn with an embedded [PDType0Font] loaded from
 * [FONT_ASSET_PATH] (Noto Sans Bengali, SIL Open Font License - see
 * `app/src/main/assets/fonts/OFL.txt`), **not** [com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA].
 * The standard 14 Type1 fonts only cover Latin/WinAnsi characters and throw
 * on anything outside that range, which would make typing Bengali (or any
 * other non-Latin script) fail outright. Noto Sans Bengali also covers
 * Latin, so the same font serves English text too - no font-switching
 * logic is needed.
 *
 * `embedSubset = true` in [PDType0Font.load] means only the glyphs actually
 * used get embedded in the output PDF, keeping file size down even though
 * the bundled source font covers the full Bengali block.
 *
 * Caveat: PDFBox draws each Unicode code point as its own glyph in
 * sequence. It does not run a text-shaping engine (no OpenType
 * GSUB/GPOS), so Bengali conjunct formation and vowel-sign reordering
 * that a shaping-aware renderer (e.g. HarfBuzz) would perform are not
 * guaranteed. Simple Bengali text renders correctly; visually complex
 * conjunct clusters may not compose exactly as they would in a browser
 * or word processor.
 */
class PdfTextEditEngine(private val appContext: Context) {

    @Volatile
    private var cachedFontBytes: ByteArray? = null

    suspend fun addText(
        inputFile: File,
        pageIndex: Int,
        text: String,
        xPt: Float,
        yPt: Float,
        fontSizePt: Float,
        outputFile: File
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            require(text.isNotBlank()) { "Enter some text to add" }

            val fontBytes = loadFontBytes()

            val document = PDDocument.load(inputFile)
            try {
                require(pageIndex in 0 until document.numberOfPages) {
                    "Page index $pageIndex is out of range"
                }

                val page = document.getPage(pageIndex)
                val pageHeight = page.mediaBox.height
                // Flip the top-left-origin position (matches the on-screen bitmap)
                // into PDF's bottom-left-origin coordinate space.
                val pdfY = pageHeight - yPt

                // A fresh PDType0Font must be created per PDDocument (fonts are
                // tied to the document they're embedded into), so this loads
                // from the cached bytes rather than caching the PDFont itself.
                val font: PDFont = PDType0Font.load(
                    document,
                    fontBytes.inputStream(),
                    true // embedSubset: only embed glyphs actually used
                )

                val contentStream = PDPageContentStream(
                    document,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                )
                try {
                    contentStream.beginText()
                    contentStream.setFont(font, fontSizePt)
                    contentStream.newLineAtOffset(xPt, pdfY)
                    contentStream.showText(text)
                    contentStream.endText()
                } finally {
                    contentStream.close()
                }

                document.save(outputFile)
            } finally {
                document.close()
            }
        }
    }

    /** Loads and caches the bundled Unicode font's raw bytes from assets. */
    private fun loadFontBytes(): ByteArray {
        cachedFontBytes?.let { return it }

        val bytes = try {
            appContext.assets.open(FONT_ASSET_PATH).use { it.readBytes() }
        } catch (e: IOException) {
            throw IOException(
                "Unicode text font is missing from the app (expected assets/$FONT_ASSET_PATH). " +
                    "See app/src/main/assets/fonts/ATTRIBUTION.md for details on this font asset.",
                e
            )
        }
        cachedFontBytes = bytes
        return bytes
    }

    companion object {
        const val FONT_ASSET_PATH = "fonts/NotoSansBengali-Regular.ttf"
    }
}
