package com.example.facehandscanner.camera

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign

@Composable
internal fun FaceCaptureFailureDialog(reason: String, onClose: () -> Unit, onRetake: () -> Unit, labelSlot: (@Composable () -> Unit)? = null) {
    FaceCaptureResultDialog(onClose) {
        FaceCaptureStatusIcon(FaceStatusSymbol.REJECTED)
        Text(com.example.facehandscanner.core.StorageFull.titleFor(reason, "ภาพยังไม่ผ่าน"), style=MaterialTheme.typography.headlineSmall, textAlign=TextAlign.Center)
        Text(reason, style=MaterialTheme.typography.titleMedium, textAlign=TextAlign.Center)
        labelSlot?.invoke()
        Text("ไม่ได้บันทึกภาพนี้", color=MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign=TextAlign.Center)
        Button(onClick=onRetake,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("ถ่ายใหม่") }
        TextButton(onClick=onClose,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text("ปิด") }
    }
}
