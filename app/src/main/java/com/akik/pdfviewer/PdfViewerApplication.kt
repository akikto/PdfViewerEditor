package com.akik.pdfviewer

import android.app.Application
import com.akik.pdfviewer.di.AppContainer

class PdfViewerApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
