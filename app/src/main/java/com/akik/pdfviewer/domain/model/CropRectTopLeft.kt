package com.akik.pdfviewer.domain.model

/** A crop rectangle in PDF points, measured from the page's top-left corner (matches on-screen bitmap coordinates). */
data class CropRectTopLeft(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)
