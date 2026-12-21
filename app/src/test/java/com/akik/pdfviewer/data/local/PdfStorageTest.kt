package com.akik.pdfviewer.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Exercises [PdfStorage]'s file-naming logic on the plain JVM: no Android
 * device or emulator needed, since [PdfStorage] only depends on [java.io.File].
 */
class PdfStorageTest {

    private fun newStorage(): PdfStorage {
        val tempDir = Files.createTempDirectory("pdf_storage_test").toFile()
        tempDir.deleteOnExit()
        return PdfStorage(tempDir)
    }

    @Test
    fun `resolveFile appends pdf extension when missing`() {
        val storage = newStorage()

        val file = storage.resolveFile("My Document")

        assertEquals("My Document.pdf", file.name)
    }

    @Test
    fun `resolveFile does not double up pdf extension`() {
        val storage = newStorage()

        val file = storage.resolveFile("Report.pdf")

        assertEquals("Report.pdf", file.name)
    }

    @Test
    fun `resolveFile sanitizes illegal filename characters`() {
        val storage = newStorage()

        val file = storage.resolveFile("Invoice: Q1/Q2?")

        assertTrue(file.name.none { it in "/\\:*?\"<>|" })
    }

    @Test
    fun `resolveFile falls back to Untitled for blank input`() {
        val storage = newStorage()

        val file = storage.resolveFile("   ")

        assertEquals("Untitled.pdf", file.name)
    }

    @Test
    fun `uniqueFileFor appends a counter when the name is already taken`() {
        val storage = newStorage()
        File(storage.pdfsDir, "Notes.pdf").createNewFile()

        val file = storage.uniqueFileFor("Notes")

        assertEquals("Notes (2).pdf", file.name)
    }

    @Test
    fun `uniqueFileFor keeps incrementing past multiple collisions`() {
        val storage = newStorage()
        File(storage.pdfsDir, "Notes.pdf").createNewFile()
        File(storage.pdfsDir, "Notes (2).pdf").createNewFile()

        val file = storage.uniqueFileFor("Notes")

        assertEquals("Notes (3).pdf", file.name)
    }

    @Test
    fun `uniqueFileFor returns the plain name when available`() {
        val storage = newStorage()

        val file = storage.uniqueFileFor("Fresh Name")

        assertEquals("Fresh Name.pdf", file.name)
    }

    @Test
    fun `listPdfFiles ignores non-pdf files`() {
        val storage = newStorage()
        File(storage.pdfsDir, "Notes.pdf").createNewFile()
        File(storage.pdfsDir, "ignore.txt").createNewFile()

        val result = storage.listPdfFiles()

        assertEquals(1, result.size)
        assertEquals("Notes.pdf", result.first().name)
    }

    @Test
    fun `looksLikePdf accepts a file with the PDF signature`() {
        val storage = newStorage()
        val file = storage.resolveFile("real")
        file.writeText("%PDF-1.7\n%binary junk")

        assertTrue(PdfStorage.looksLikePdf(file))
    }

    @Test
    fun `looksLikePdf rejects non-PDF and empty files`() {
        val storage = newStorage()
        val image = storage.resolveFile("fake")
        image.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0x10))
        val empty = storage.resolveFile("empty")
        empty.writeText("")

        assertEquals(false, PdfStorage.looksLikePdf(image))
        assertEquals(false, PdfStorage.looksLikePdf(empty))
    }
}
