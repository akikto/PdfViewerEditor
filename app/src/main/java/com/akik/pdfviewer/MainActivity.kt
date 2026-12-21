package com.akik.pdfviewer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.akik.pdfviewer.navigation.PdfNavGraph
import com.akik.pdfviewer.ui.theme.PdfViewerEditorTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /**
     * A PDF another app asked us to open ("Open with" / ACTION_VIEW), waiting
     * to be imported and shown. Cleared by the nav graph once handled.
     */
    private val incomingPdfUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PdfViewerApplication).appContainer

        // Only handle the launch intent once; after a configuration change or
        // process restore, savedInstanceState is non-null and it was already handled.
        if (savedInstanceState == null) {
            handleIntent(intent)
        }

        setContent {
            PdfViewerEditorTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val pendingUri by incomingPdfUri.collectAsState()
                    PdfNavGraph(
                        appContainer = appContainer,
                        incomingPdfUri = pendingUri,
                        onIncomingPdfHandled = { incomingPdfUri.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { incomingPdfUri.value = it }
        }
    }
}
