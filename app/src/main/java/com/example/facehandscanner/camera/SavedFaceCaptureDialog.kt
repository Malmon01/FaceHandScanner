package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun SavedFaceCaptureDialog(saved: SavedFaceCapture?, verified: Triple<Bitmap, Int, Int>?,
    onClose: () -> Unit, onRetake: () -> Unit, onRetakeDelete: () -> Unit = onRetake,
    labelSlot: (@Composable () -> Unit)? = null) {
    // 2026-11-25 (user approved, option 1): opens as soon as the photo passes; says "saved" only once the file exists.
    val saving = saved == null
    val width = saved?.width ?: verified?.second ?: 1
    val height = saved?.height ?: verified?.third ?: 1
    val eyeCheck = saved?.eyeCheck?.takeIf { !saving }
    FaceCaptureResultDialog({ if (!saving && eyeCheck == null) onClose() }) {
        FaceCaptureStatusIcon(FaceStatusSymbol.SAVED)
        Text(if (saving) "ภาพผ่านแล้ว กำลังบันทึก…" else "บันทึกภาพใบหน้าแล้ว", style=MaterialTheme.typography.headlineSmall,
            textAlign=TextAlign.Center)
        val shown = verified?.first
        if (shown != null) BoxWithConstraints(Modifier.fillMaxWidth()) {
            val previewHeight=(maxWidth/(width.toFloat()/height).coerceAtLeast(.1f)).coerceAtMost(320.dp)
            Image(shown.asImageBitmap(),"ภาพที่ผ่าน",Modifier.fillMaxWidth().height(previewHeight),contentScale=ContentScale.Fit)
        } else if (saved != null) key(saved.file.absolutePath) { FaceSavedPreview(saved.file, width.toFloat()/height) }
        if (eyeCheck != null) {
            Image(eyeCheck.asImageBitmap(), FaceGlassesEyeCheck.EYES_IMAGE, Modifier.fillMaxWidth(), contentScale=ContentScale.FillWidth)
            Text(FaceGlassesEyeCheck.TITLE, style=MaterialTheme.typography.titleMedium, textAlign=TextAlign.Center)
            Text(FaceGlassesEyeCheck.QUESTION, textAlign=TextAlign.Center)
        }
        labelSlot?.invoke()
        Text("$width × $height พิกเซล", style=MaterialTheme.typography.bodyMedium,
            color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text("ภาพผ่านเงื่อนไขการถ่าย", textAlign=TextAlign.Center)
        Text("ยังไม่ใช่ผลยืนยันตัวตน", style=MaterialTheme.typography.bodyMedium,
            color=MaterialTheme.colorScheme.onSurfaceVariant, textAlign=TextAlign.Center)
        Button(onClick=onClose,enabled=!saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(if (eyeCheck != null) FaceGlassesEyeCheck.ACCEPT else "เสร็จสิ้น") }
        TextButton(onClick=if (eyeCheck != null) onRetakeDelete else onRetake,enabled=!saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(if (eyeCheck != null) FaceGlassesEyeCheck.RETAKE else "ถ่ายใหม่") }
    }
}

@Composable
private fun FaceSavedPreview(file: File, aspectRatio: Float) {
    var failed by remember { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null,file.absolutePath) {
        var owned: Bitmap? = null
        try {
            withContext(Dispatchers.IO) {
                val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                BitmapFactory.decodeFile(file.absolutePath,bounds)
                var sample=1
                while(maxOf(bounds.outWidth,bounds.outHeight)/sample>1024) sample*=2
                // Stored PNG crops are already upright; no second EXIF rotation.
                owned=BitmapFactory.decodeFile(file.absolutePath,BitmapFactory.Options().apply {
                    inSampleSize=sample; inPreferredConfig=Bitmap.Config.ARGB_8888; inScaled=false
                })
            }
            value=owned; failed=owned==null
            awaitDispose { owned?.let { if(!it.isRecycled) it.recycle() }; owned=null }
        } catch(error: kotlinx.coroutines.CancellationException) {
            owned?.let { if(!it.isRecycled) it.recycle() }; throw error
        } catch(_: Exception) { owned?.let { if(!it.isRecycled) it.recycle() }; failed=true }
    }
    val image=bitmap
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val previewHeight=(maxWidth/aspectRatio.coerceAtLeast(.1f)).coerceAtMost(320.dp)
        Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment=Alignment.Center) {
            if(image!=null) Image(image.asImageBitmap(),"ภาพที่บันทึก",Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
            else Text(if(failed) "ไม่สามารถเปิดตัวอย่างภาพได้" else "กำลังเปิดภาพ")
        }
    }
}
