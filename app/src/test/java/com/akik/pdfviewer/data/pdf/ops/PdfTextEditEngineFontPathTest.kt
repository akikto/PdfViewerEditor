package com.akik.pdfviewer.data.pdf.ops

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A narrow, plain-JVM-safe guard: [PdfTextEditEngine.FONT_ASSET_PATH] is a
 * compile-time `const val`, so referencing it here does not require
 * loading any Android/PDFBox runtime class - unlike the actual Bengali
 * text-drawing behavior, which is covered on-device by
 * `androidTest/.../PdfTextEditEngineBengaliTest`.
 *
 * This only catches the filename drifting out of sync with what
 * `assets/fonts/NOTICE.md` tells someone to download; it does not verify
 * the font renders Bengali correctly.
 */
class PdfTextEditEngineFontPathTest {

    @Test
    fun `font asset path matches the documented Noto Sans Bengali filename`() {
        assertEquals("fonts/NotoSansBengali-Regular.ttf", PdfTextEditEngine.FONT_ASSET_PATH)
    }
}
