package com.example.facehandscanner.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.os.SystemClock
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal enum class FaceStatusSymbol { CAMERA, SAVED, REJECTED }

/** Camera means acquired, check means committed. No icon makes an identity claim. */
@Composable
internal fun FaceCaptureStatusIcon(symbol: FaceStatusSymbol, modifier: Modifier = Modifier) {
    val ink = when (symbol) {
        FaceStatusSymbol.CAMERA -> MaterialTheme.colorScheme.primary
        FaceStatusSymbol.SAVED -> Color(0xFF8EF0B5)
        FaceStatusSymbol.REJECTED -> MaterialTheme.colorScheme.error
    }
    Canvas(modifier.size(72.dp)) {
        val stroke = Stroke(size.minDimension * .055f, cap = StrokeCap.Round)
        if (symbol == FaceStatusSymbol.CAMERA) {
            val body = Path().apply {
                moveTo(size.width*.12f,size.height*.30f)
                lineTo(size.width*.32f,size.height*.30f)
                lineTo(size.width*.39f,size.height*.18f)
                lineTo(size.width*.61f,size.height*.18f)
                lineTo(size.width*.68f,size.height*.30f)
                lineTo(size.width*.88f,size.height*.30f)
                lineTo(size.width*.88f,size.height*.79f)
                lineTo(size.width*.12f,size.height*.79f)
                close()
            }
            drawPath(body, ink, style = stroke)
            drawCircle(ink, size.minDimension*.17f, Offset(size.width*.5f,size.height*.53f), style = stroke)
        } else {
            drawCircle(ink.copy(alpha=.14f))
            if (symbol == FaceStatusSymbol.SAVED) {
                val check = Path().apply {
                    moveTo(size.width*.27f,size.height*.51f)
                    lineTo(size.width*.43f,size.height*.66f)
                    lineTo(size.width*.74f,size.height*.34f)
                }
                drawPath(check, ink, style = stroke)
            } else {
                drawLine(ink, Offset(size.width*.33f,size.height*.33f), Offset(size.width*.67f,size.height*.67f), stroke.width, StrokeCap.Round)
                drawLine(ink, Offset(size.width*.67f,size.height*.33f), Offset(size.width*.33f,size.height*.67f), stroke.width, StrokeCap.Round)
            }
        }
    }
}

@Composable
internal fun FacePhotoProcessing(saving: Boolean, stage: FacePhotoStage = FacePhotoStage.READ) {
    val startedAt = remember { SystemClock.elapsedRealtime() }
    var elapsedSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSeconds = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0) / 1000
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight).padding(24.dp)
            .testTag("face_photo_processing")
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
            FaceCaptureStatusIcon(FaceStatusSymbol.CAMERA)
            Text("ถ่ายภาพแล้ว", style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Text("ขยับตัวและลดโทรศัพท์ลงได้", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            CircularProgressIndicator(Modifier.size(32.dp))
            Text(if (saving) "กำลังบันทึกภาพ" else stage.message,
                modifier = Modifier.testTag("face_photo_stage"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text("รอแล้ว $elapsedSeconds วินาที", modifier = Modifier.testTag("face_photo_elapsed"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (elapsedSeconds >= 20) Text("ยังตรวจภาพอยู่ กรุณารอผลในหน้านี้",
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Scrollable full-screen result; all text/actions remain reachable with large fonts. */
@Composable
internal fun FaceCaptureResultDialog(
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(
        usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    content = content)
            }
        }
    }
}
