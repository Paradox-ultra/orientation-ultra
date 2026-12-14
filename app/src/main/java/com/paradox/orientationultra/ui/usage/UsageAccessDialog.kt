package com.paradox.orientationultra.ui.usage

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Explains Usage Access before sending the user to the system screen. */
@Composable
fun UsageAccessDialog(onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allow Usage Access?") },
        text = {
            Text(
                "Per-app rules need to know which app is on screen. Android only offers that through " +
                    "“Usage Access”.\n\n" +
                    "• Checked about once a second, only while rules are on and the screen is on.\n" +
                    "• Only the name of the current app is used, to pick a rule.\n" +
                    "• Nothing is stored as history and nothing leaves your phone. The app has no internet permission.\n\n" +
                    "On the next screen, find Orientation Ultra and switch it on. You can turn it off any time.",
            )
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("Open settings") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}
