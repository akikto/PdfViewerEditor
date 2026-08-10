package com.akik.pdfviewer.navigation

import android.net.Uri

/**
 * All navigation destinations for the app. Kept as a single sealed type so
 * future screens (Edit, Split, Merge, Crop, Scan, Add text) have one obvious
 * place to register their route.
 */
sealed class Destination(val route: String) {

    data object FileList : Destination("file_list")

    data object Viewer : Destination("viewer/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "viewer/${Uri.encode(filePath)}"
    }
}
