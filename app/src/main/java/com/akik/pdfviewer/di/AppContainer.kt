package com.akik.pdfviewer.di

import android.content.Context
import com.akik.pdfviewer.data.local.LocalPdfOperationsRepository
import com.akik.pdfviewer.data.local.LocalPdfRepository
import com.akik.pdfviewer.domain.repository.PdfOperationsRepository
import com.akik.pdfviewer.domain.repository.PdfRepository

/**
 * Small, explicit dependency container. A DI framework (e.g. Hilt) can
 * replace this later if the dependency graph grows, but for this app's size
 * a plain container keeps things simple and easy to follow.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val pdfRepository: PdfRepository = LocalPdfRepository(appContext)
    val pdfOperationsRepository: PdfOperationsRepository =
        LocalPdfOperationsRepository(appContext, pdfRepository)
}
