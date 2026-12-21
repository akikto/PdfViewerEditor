package com.akik.pdfviewer.data.pdf.ops

import android.content.Context
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.util.Matrix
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

    /**
     * [xPt]/[yPt] are the top-left corner of the text block in display space
     * (top-left origin of the page as shown on screen, after CropBox and
     * /Rotate). [text] may contain line breaks; each line is drawn below the
     * previous one. [colorRgb] is a 0xRRGGBB colour.
     */
    suspend fun addText(
        inputFile: File,
        pageIndex: Int,
        text: String,
        xPt: Float,
        yPt: Float,
        fontSizePt: Float,
        outputFile: File,
        colorRgb: Int = 0x000000
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            val lines = PdfTextLayout.splitIntoLines(text)
            require(lines.any { it.isNotBlank() }) { "Enter some text to add" }
            require(fontSizePt > 0f) { "Font size must be positive" }

            val fontBytes = loadFontBytes()

            val document = PDDocument.load(inputFile)
            try {
                require(pageIndex in 0 until document.numberOfPages) {
                    "Page index $pageIndex is out of range"
                }

                val page = document.getPage(pageIndex)
                val geometry = page.geometry()

                // A fresh PDType0Font must be created per PDDocument (fonts are
                // tied to the document they're embedded into), so this loads
                // from the cached bytes rather than caching the PDFont itself.
                val font: PDFont = PDType0Font.load(
                    document,
                    fontBytes.inputStream(),
                    true // embedSubset: only embed glyphs actually used
                )

                // The UI positions the *top* of the text, but PDF text is drawn
                // from its baseline, so move down by the font's ascent.
                val ascentPt = fontAscentPt(font, fontSizePt)
                val leadingPt = fontSizePt * LINE_SPACING
                val angle = Math.toRadians(geometry.textAngleDegrees.toDouble())

                val contentStream = PDPageContentStream(
                    document,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                )
                try {
                    contentStream.setNonStrokingColor(
                        ((colorRgb shr 16) and 0xFF) / 255f,
                        ((colorRgb shr 8) and 0xFF) / 255f,
                        (colorRgb and 0xFF) / 255f
                    )
                    lines.forEachIndexed { lineIndex, line ->
                        if (line.isEmpty()) return@forEachIndexed
                        val baselineDisplayY = yPt + ascentPt + lineIndex * leadingPt
                        val (userX, userY) = geometry.displayToUser(xPt, baselineDisplayY)
                        contentStream.beginText()
                        contentStream.setFont(font, fontSizePt)
                        contentStream.setTextMatrix(Matrix.getRotateInstance(angle, userX, userY))
                        contentStream.showText(line)
                        contentStream.endText()
                    }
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

        /** Line height as a multiple of the font size. */
        const val LINE_SPACING = PdfTextLayout.LINE_SPACING

        /** Fallback ascent (fraction of font size) when the font has no usable descriptor. */
        private const val DEFAULT_ASCENT_RATIO = 0.8f

        private fun fontAscentPt(font: PDFont, fontSizePt: Float): Float {
            val ascent = font.fontDescriptor?.ascent ?: 0f
            val ratio = if (ascent > 0f) ascent / 1000f else DEFAULT_ASCENT_RATIO
            return ratio * fontSizePt
        }
    }
}
