package com.akik.pdfviewer.data.local

import java.io.File

/**
 * Owns the single directory where every PDF this app manages actually lives.
 *
 * Takes a plain [baseDir] rather than an Android `Context` so this class has
 * no framework dependency: it's pure file logic, directly unit-testable on
 * the JVM, and reusable as-is by future features (Edit, Split, Merge, Crop,
 * Scan to PDF, Add text) without duplicating path/naming logic.
 */
class PdfStorage(baseDir: File) {

    /** Directory holding every PDF managed by this app. Created immediately if missing. */
    val pdfsDir: File = File(baseDir, PDFS_DIR_NAME).apply { if (!exists()) mkdirs() }

    fun listPdfFiles(): List<File> =
        pdfsDir.listFiles { file -> file.isFile && file.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    /** Resolves a target [File] for [displayName], guaranteeing a `.pdf` extension. */
    fun resolveFile(displayName: String): File {
        val safeName = sanitizeFileName(displayName)
        val nameWithExtension = if (safeName.endsWith(".pdf", ignoreCase = true)) {
            safeName
        } else {
            "$safeName.pdf"
        }
        return File(pdfsDir, nameWithExtension)
    }

    /** Returns a name guaranteed not to collide with an existing file, adding " (2)", " (3)"... as needed. */
    fun uniqueFileFor(desiredDisplayName: String): File {
        var candidate = resolveFile(desiredDisplayName)
        if (!candidate.exists()) return candidate

        val baseName = candidate.nameWithoutExtension
        var counter = 2
        while (candidate.exists()) {
            candidate = resolveFile("$baseName ($counter)")
            counter++
        }
        return candidate
    }

    /** Strips characters that are invalid or awkward in filenames across Android/desktop filesystems. */
    private fun sanitizeFileName(name: String): String {
        val trimmed = name.trim()
        val cleaned = trimmed.replace(Regex("[/\\\\:*?\"<>|]"), "_")
        return cleaned.ifBlank { "Untitled" }
    }

    companion object {
        const val PDFS_DIR_NAME = "pdfs"
    }
}
