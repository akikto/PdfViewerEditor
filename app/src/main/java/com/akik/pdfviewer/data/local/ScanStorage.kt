package com.akik.pdfviewer.data.local

import android.content.Context
import java.io.File

/**
 * Owns the cache directory that holds camera-captured page photos while a
 * Scan to PDF session is in progress. Separate from [PdfStorage] (which
 * only ever holds finished PDFs) because these are throwaway intermediates:
 * cleared once [ScanToPdfEngine][com.akik.pdfviewer.data.pdf.ops.ScanToPdfEngine]
 * successfully builds the PDF, or left for the next app launch to ignore if
 * the user backs out mid-scan (cache dirs are safe for Android to reclaim).
 */
class ScanStorage(context: Context) {

    private val appContext = context.applicationContext

    val scansDir: File
        get() = File(appContext.cacheDir, SCANS_DIR_NAME).apply { if (!exists()) mkdirs() }

    /** A fresh, guaranteed-unused file path for the next camera capture. */
    fun newCaptureFile(): File {
        val fileName = "scan_${System.currentTimeMillis()}_${(0..9999).random()}.jpg"
        return File(scansDir, fileName)
    }

    /** Deletes every captured photo once the PDF has been built (or the session is abandoned). */
    fun clear() {
        scansDir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        const val SCANS_DIR_NAME = "scans"
    }
}
