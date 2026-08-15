package com.akik.pdfviewer

import android.app.Application
import com.akik.pdfviewer.di.AppContainer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class PdfViewerApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Required once before any PDFBox operation (Merge, Split, Crop, Edit, Scan).
        PDFBoxResourceLoader.init(applicationContext)
        appContainer = AppContainer(this)
    }
}
