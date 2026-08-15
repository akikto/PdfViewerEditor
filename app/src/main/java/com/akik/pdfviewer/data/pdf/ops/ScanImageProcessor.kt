package com.akik.pdfviewer.data.pdf.ops

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Prepares a raw camera-captured photo for embedding into a PDF page:
 * downsamples it (camera photos are routinely 10+ MP, far more than a
 * scanned document page needs) and corrects EXIF rotation (phone cameras
 * usually store portrait photos as landscape pixel data plus a rotation
 * tag, which would otherwise make scanned pages appear sideways).
 *
 * Returns re-encoded JPEG bytes plus the resulting pixel dimensions, ready
 * for [com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory].
 */
class ScanImageProcessor {

    data class ProcessedImage(val jpegBytes: ByteArray, val widthPx: Int, val heightPx: Int)

    suspend fun process(imageFile: File): Result<ProcessedImage> = withContext(Dispatchers.Default) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not a readable image" }

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(imageFile.absolutePath, decodeOptions)
                ?: error("Could not decode captured image")

            val rotationDegrees = readExifRotationDegrees(imageFile)
            val rotated = if (rotationDegrees != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (result !== decoded) decoded.recycle()
                result
            } else {
                decoded
            }

            val outputStream = ByteArrayOutputStream()
            rotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            val width = rotated.width
            val height = rotated.height
            rotated.recycle()

            ProcessedImage(outputStream.toByteArray(), width, height)
        }
    }

    private fun readExifRotationDegrees(imageFile: File): Int {
        return try {
            val exif = ExifInterface(imageFile.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDimension: Int): Int {
        var sampleSize = 1
        var width = rawWidth
        var height = rawHeight
        while (width / 2 >= maxDimension || height / 2 >= maxDimension) {
            width /= 2
            height /= 2
            sampleSize *= 2
        }
        return sampleSize
    }

    private companion object {
        const val MAX_DIMENSION_PX = 2000
        const val JPEG_QUALITY = 85
    }
}
