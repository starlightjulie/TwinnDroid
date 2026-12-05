package com.twinndroid.lab.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import top.niunaijun.blackboxa.R

/** Tells the user a newer Lab exists. [onOpen] sends them to the release page; nothing is installed here. */
@Composable
fun UpdateDialog(version: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lab_update_title)) },
        text = { Text(stringResource(R.string.lab_update_body, version)) },
        confirmButton = { TextButton(onClick = onOpen) { Text(stringResource(R.string.lab_update_open)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.lab_update_later)) } },
    )
}
