package com.akik.pdfviewer.data.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders individual PDF pages to [Bitmap]s on demand instead of loading a
 * whole document into memory, which is what keeps large PDFs fast to open:
 * only the pages currently visible on screen are ever decoded.
 *
 * One instance owns one open [PdfRenderer]; call [close] when the viewer is
 * done with the document (e.g. from `ViewModel.onCleared`).
 */
class PdfPageRenderer(private val file: File) {

    private var parcelFileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null

    // android.graphics.pdf.PdfRenderer only allows one open page at a time,
    // so every render call is serialized through this mutex.
    private val renderMutex = Mutex()

    // Small in-memory cache so re-scrolling to a page already rendered at the
    // same width doesn't re-decode it. Keyed by "pageIndex:targetWidth" and
    // limited by total bitmap bytes (not entry count), so large pages on
    // low-memory devices can't exhaust the heap.
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    @Volatile
    private var isClosed = false

    suspend fun open(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            parcelFileDescriptor = pfd
            pdfRenderer = renderer
            renderer.pageCount
        }
    }

    /**
     * Renders [pageIndex] scaled to [targetWidthPx], preserving aspect ratio.
     * Returns a cached bitmap when available.
     */
    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            val cacheKey = "$pageIndex:$targetWidthPx"
            bitmapCache.get(cacheKey)?.let { return@withContext Result.success(it) }

            renderMutex.withLock {
                // Re-check after acquiring the lock in case another coroutine
                // rendered this exact page/width while we were waiting.
                bitmapCache.get(cacheKey)?.let { return@withLock Result.success(it) }

                runCatching {
                    val renderer = pdfRenderer ?: error("Renderer is not open")
                    require(pageIndex in 0 until renderer.pageCount) { "Page ${pageIndex + 1} does not exist" }
                    require(targetWidthPx > 0) { "Invalid render width" }
                    renderer.openPage(pageIndex).use { page ->
                        val scale = targetWidthPx.toFloat() / page.width
                        val targetHeightPx = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(
                            targetWidthPx,
                            targetHeightPx,
                            Bitmap.Config.ARGB_8888
                        )
                        // White background: PDF pages are transparent by default,
                        // which would otherwise render as black on some devices.
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(cacheKey, bitmap)
                        bitmap
                    }
                }
            }
        }

    /**
     * Returns page [pageIndex]'s true size in PDF points (not pixels) -
     * needed by Crop and Add-text to convert on-screen bitmap coordinates
     * back into the PDF's own coordinate space.
     */
    suspend fun getPageSizePt(pageIndex: Int): Result<Pair<Float, Float>> =
        withContext(Dispatchers.IO) {
            renderMutex.withLock {
                runCatching {
                    val renderer = pdfRenderer ?: error("Renderer is not open")
                    renderer.openPage(pageIndex).use { page ->
                        page.width.toFloat() to page.height.toFloat()
                    }
                }
            }
        }

    /**
     * Releases the renderer. Safe to call while a render is still running:
     * the actual close waits for the render mutex on a background thread, so
     * an in-flight `openPage`/`render` never sees a closed renderer.
     */
    fun close() {
        if (isClosed) return
        isClosed = true
        CoroutineScope(Dispatchers.IO).launch {
            renderMutex.withLock {
                bitmapCache.evictAll()
                runCatching { pdfRenderer?.close() }
                runCatching { parcelFileDescriptor?.close() }
                pdfRenderer = null
                parcelFileDescriptor = null
            }
        }
    }

    private companion object {
        /** Up to 1/8 of the app's max heap, capped at 48 MB. */
        fun cacheSizeBytes(): Int {
            val maxHeap = Runtime.getRuntime().maxMemory()
            return minOf(maxHeap / 8, 48L * 1024 * 1024).toInt()
        }
    }
}
