package com.akik.pdfviewer.data.local

import com.akik.pdfviewer.domain.model.PdfCategory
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

    /** Folder holding PDFs of [category]. Created if missing. */
    fun dirFor(category: PdfCategory): File =
        if (category.folderName.isEmpty()) {
            pdfsDir
        } else {
            File(pdfsDir, category.folderName).apply { if (!exists()) mkdirs() }
        }

    /** Every managed PDF across all categories, newest first. */
    fun listPdfFiles(): List<File> =
        PdfCategory.entries
            .flatMap { category ->
                dirFor(category).listFiles { file ->
                    file.isFile && file.extension.equals("pdf", ignoreCase = true)
                }?.toList().orEmpty()
            }
            .sortedByDescending { it.lastModified() }

    /** Which category folder [file] is in (files outside a known sub-folder count as documents). */
    fun categoryOf(file: File): PdfCategory {
        val parentName = file.parentFile?.name
        return PdfCategory.entries.firstOrNull {
            it.folderName.isNotEmpty() && it.folderName == parentName &&
                file.parentFile?.parentFile?.canonicalPath == pdfsDir.canonicalPath
        } ?: PdfCategory.DOCUMENT
    }

    /** True if [file] sits directly inside one of the managed category folders. */
    fun isManaged(file: File): Boolean {
        val parent = file.parentFile?.canonicalPath ?: return false
        return PdfCategory.entries.any { dirFor(it).canonicalPath == parent }
    }

    /** Resolves a target [File] for [displayName] in [category], guaranteeing a `.pdf` extension. */
    fun resolveFile(displayName: String, category: PdfCategory = PdfCategory.DOCUMENT): File {
        val safeName = sanitizeFileName(displayName)
        val nameWithExtension = if (safeName.endsWith(".pdf", ignoreCase = true)) {
            safeName
        } else {
            "$safeName.pdf"
        }
        return File(dirFor(category), nameWithExtension)
    }

    /** Returns a name guaranteed not to collide with an existing file, adding " (2)", " (3)"... as needed. */
    fun uniqueFileFor(desiredDisplayName: String, category: PdfCategory = PdfCategory.DOCUMENT): File {
        var candidate = resolveFile(desiredDisplayName, category)
        if (!candidate.exists()) return candidate

        val baseName = candidate.nameWithoutExtension
        var counter = 2
        while (candidate.exists()) {
            candidate = resolveFile("$baseName ($counter)", category)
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

        /**
         * True if [file] starts with the `%PDF-` signature. The spec allows a
         * little leading junk, so the first 1024 bytes are searched.
         */
        fun looksLikePdf(file: File): Boolean {
            if (!file.isFile || file.length() < 5) return false
            val header = ByteArray(1024)
            val read = file.inputStream().use { it.read(header) }
            if (read < 5) return false
            val text = String(header, 0, read, Charsets.ISO_8859_1)
            return text.contains("%PDF-")
        }
    }
}
