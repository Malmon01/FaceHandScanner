package com.example.facehandscanner.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Acquired is set only by the current ImageCapture success callback. */
@Composable
internal fun HandCaptureProcessing(stage: String, acquired: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
            FaceCaptureStatusIcon(FaceStatusSymbol.CAMERA)
            Text(if (acquired) "ถ่ายภาพมือแล้ว" else "กำลังถ่ายภาพมือ",
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(if (acquired) "ลดมือลงได้ กำลังตรวจภาพที่ถ่ายแล้ว" else "ค้างมือให้นิ่งจนกว่าจะถ่ายภาพเสร็จ",
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            CircularProgressIndicator(Modifier.size(32.dp))
            Text(stage, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun HandCaptureFailureDialog(reason: String, onRetake: () -> Unit) {
    FaceCaptureResultDialog(onClose = onRetake) {
        FaceCaptureStatusIcon(FaceStatusSymbol.REJECTED)
        Text(com.example.facehandscanner.core.StorageFull.titleFor(reason, "ภาพมือใช้ไม่ได้"), style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center)
        Text(reason, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text("วิธีแก้ไข", style = MaterialTheme.typography.titleMedium)
        Text(HandCaptureHelp.forReason(reason), textAlign = TextAlign.Center)
        Text("ไม่ได้บันทึกภาพมือและฝ่ามือชุดนี้",
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick = onRetake, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("ถ่ายใหม่")
        }
    }
}
