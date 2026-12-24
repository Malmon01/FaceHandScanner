
package com.example.facehandscanner.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.facehandscanner.core.ConsentGate
import com.example.facehandscanner.core.ConsentStore
import com.example.facehandscanner.storage.SavedHandImage
import com.example.facehandscanner.ui.ConsentContent
import com.example.facehandscanner.ui.PrivacyText

@Composable
fun ScannerModal(
    onDismiss: () -> Unit,
    onImageSaved: ((SavedHandImage) -> Unit)? = null
) {
    val filesDir = LocalContext.current.applicationContext.filesDir
    val consentStore = remember(filesDir) { ConsentStore(filesDir, PrivacyText.VERSION) }
    var consented by remember(consentStore) { mutableStateOf(!ConsentGate.ENABLED || consentStore.givenAt() != null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "สแกนใบหน้าและฝ่ามือ",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium
                    )

                    TextButton(onClick = onDismiss) {
                        Text("ปิด")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // Without consent nothing of the camera or the models is started.
                    if (consented) CameraScreen(
                        modifier = Modifier.fillMaxSize(),
                        onImageSaved = onImageSaved
                    ) else ConsentContent(
                        onAgree = { consentStore.give(System.currentTimeMillis()).also { consented = it } },
                        onDecline = onDismiss
                    )
                }
            }
        }
    }
}