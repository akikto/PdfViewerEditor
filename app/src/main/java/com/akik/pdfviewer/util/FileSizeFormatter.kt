package com.akik.pdfviewer.util

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

/** Formats a byte count as a short human-readable string, e.g. "2.4 MB". */
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroup = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroup)
    return if (digitGroup == 0) {
        "${bytes} ${units[digitGroup]}"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[digitGroup])
    }
}
