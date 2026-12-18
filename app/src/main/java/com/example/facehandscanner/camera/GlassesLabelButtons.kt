package com.example.facehandscanner.camera

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** 2026-12-17, user approved: TEST BUILDS ONLY. Two label buttons on the face result dialog (D3 glasses dataset). */
@Composable
internal fun GlassesLabelButtons(
    kept: Pair<String, String>?,
    appOutcome: String,
    appMessage: String?
) {
    val context = LocalContext.current
    var selected by remember(kept?.second) { mutableStateOf<GlassesLabelStore.Label?>(null) }
    var completed by remember(kept?.second) { mutableStateOf<Boolean?>(null) }

    Column(Modifier.fillMaxWidth()) {
        if (kept == null) {
            Text(GlassesLabelStore.TEXT_WAITING)
        } else {
            Text(GlassesLabelStore.TEXT_TITLE, style = MaterialTheme.typography.titleMedium)
            GlassesLabelStore.Label.values().forEach { label ->
                OutlinedButton(
                    onClick = {
                        selected = label
                        completed = null
                        val destination = checkNotNull(kept)
                        GlassesLabelStore.writer.execute {
                            val success = GlassesLabelStore.label(
                                context.filesDir,
                                destination.first,
                                destination.second,
                                label,
                                appOutcome,
                                appMessage
                            )
                            Handler(Looper.getMainLooper()).post {
                                if (selected == label) completed = success
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp)
                ) {
                    Text(label.text)
                }
            }
            val result = completed
            val choice = selected
            if (result != null && choice != null) {
                Text(
                    if (result) GlassesLabelStore.TEXT_DONE + choice.text else GlassesLabelStore.TEXT_FAILED,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
