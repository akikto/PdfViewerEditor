package com.akik.pdfviewer.ui.common

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.akik.pdfviewer.R
import com.akik.pdfviewer.ui.filelist.RenameError

@Composable
fun RenameDialog(
    currentName: String,
    error: RenameError?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.rename_dialog_label)) },
                isError = error != null,
                supportingText = {
                    val messageRes = when (error) {
                        RenameError.EMPTY_NAME -> R.string.rename_error_empty
                        RenameError.DUPLICATE_NAME -> R.string.rename_error_duplicate
                        RenameError.FAILED -> R.string.rename_error_failed
                        null -> null
                    }
                    messageRes?.let { Text(stringResource(it)) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.rename_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.rename_dialog_cancel))
            }
        }
    )
}
