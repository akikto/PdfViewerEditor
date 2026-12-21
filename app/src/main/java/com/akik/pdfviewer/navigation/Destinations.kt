package com.akik.pdfviewer.navigation

import android.net.Uri

/**
 * All navigation destinations for the app. Kept as a single sealed type so
 * every screen (Edit, Split, Merge, Crop, Scan, Add text, Organize pages) has one obvious
 * place to register its route.
 */
sealed class Destination(val route: String) {

    data object FileList : Destination("file_list")

    data object Viewer : Destination("viewer/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "viewer/${Uri.encode(filePath)}"
    }

    data object Split : Destination("split/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "split/${Uri.encode(filePath)}"
    }

    data object Crop : Destination("crop/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "crop/${Uri.encode(filePath)}"
    }

    data object EditText : Destination("edit_text/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "edit_text/${Uri.encode(filePath)}"
    }

    data object OrganizePages : Destination("organize/{filePathArg}") {
        const val ARG_FILE_PATH = "filePathArg"

        fun createRoute(filePath: String): String =
            "organize/${Uri.encode(filePath)}"
    }

    data object Merge : Destination("merge")

    data object Scan : Destination("scan")
}
