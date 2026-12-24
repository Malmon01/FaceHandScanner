package com.example.facehandscanner.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Instructions are shown before any camera is bound. Hand scanning code is unchanged. */
@Composable
internal fun ScanInstructions(hand: Boolean, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var labelMode by remember(context) { mutableStateOf(com.example.facehandscanner.BuildConfig.DEBUG && !hand && GlassesLabelStore.isOn(context.filesDir)) }
    val steps = if (hand) listOf(
        "เช็ดเลนส์ และอยู่ในบริเวณที่มีแสงเพียงพอ",
        "แบมือ เหยียดและกางนิ้วทั้งห้า หันฝ่ามือเข้ากล้อง",
        "ให้นิ้วและข้อมืออยู่ในกรอบ พร้อมเว้นพื้นที่รอบมือ",
        "ค้างมือนิ่ง แอปจะถ่ายอัตโนมัติและเก็บภาพมือกับฝ่ามือเป็นคู่"
    ) else listOf(
        "เช็ดเลนส์ ถอดหน้ากาก ผ้าคลุมหรือหมวกใส่ได้ถ้าเห็นตา จมูก ปาก แก้ม และกรามครบ ปัดผมไม่ให้บังใบหน้า",
        "แว่นเลนส์ใสไม่มีสีใส่ได้เมื่อเห็นตาชัด กรอบแว่นต้องไม่บังตา ถอดแว่นเลนส์สี แว่นดำ หรือแว่นเปลี่ยนสีก่อนสแกน",
        "อยู่ในแสงเพียงพอ หลีกเลี่ยงแสงย้อนและแสงสะท้อนบนแว่น",
        "เปิดตาทั้งสองข้างตามธรรมชาติ มองกล้อง จัดใบหน้ากลางกรอบ และนำมือออกจากบริเวณใบหน้า",
        "หลังโฟกัส ค้างนิ่ง 1 วินาที แอปจะถ่ายอัตโนมัติและตรวจภาพจริงก่อนบันทึก"
    ).let { steps -> if (hand) steps else steps.toMutableList().apply { add(3, FaceGlassesEyeCheck.INSTRUCTION_STEP) } }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(if (hand) "เตรียมสแกนมือและฝ่ามือ" else "เตรียมสแกนใบหน้า",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("เตรียมให้พร้อมก่อนเริ่ม เพื่อให้ถ่ายได้ง่ายและได้ภาพครบ",
                style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InstructionExample(hand, false, Modifier.weight(1f))
                InstructionExample(hand, true, Modifier.weight(1f))
            }
            Text("ขั้นตอน", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            steps.forEachIndexed { index, text ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (hand) Text("กล้องหลังมีปุ่มไฟส่องมือ กดเปิดได้เมื่อฝ่ามือมืด",
                style = MaterialTheme.typography.bodyMedium)
            Text("ภาพจะถูกเก็บในแอปเพื่อใช้ในขั้นตอนยืนยันตัวตน การถ่ายสำเร็จยังไม่ใช่ผลยืนยันตัวตน",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!hand && com.example.facehandscanner.BuildConfig.DEBUG) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = labelMode, onCheckedChange = { enabled ->
                        labelMode = enabled
                        GlassesLabelStore.setOn(context.filesDir, enabled)
                    })
                    Text(GlassesLabelStore.TEXT_TOGGLE, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Button(onClick = onContinue,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(52.dp),
            shape = RoundedCornerShape(18.dp)) { Text("ดำเนินการต่อ") }
    }
}

@Composable
private fun InstructionExample(hand: Boolean, correct: Boolean, modifier: Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = if (correct) {
        if (dark) Color(0xFF8ED9B0) else Color(0xFF14653D)
    } else {
        if (dark) Color(0xFFFFB4AB) else Color(0xFFAA231C)
    }
    val badge = if (correct) Color(0xFF14653D) else Color(0xFFAA231C)
    val label = if (hand) {
        if (correct) "กางนิ้ว มือครบ" else "กำมือ / นิ้วงอ"
    } else {
        if (correct) "เห็นใบหน้าชัด" else "มีสิ่งปิดบัง"
    }
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(30.dp).background(badge, CircleShape), contentAlignment = Alignment.Center) {
                Text(if (correct) "✓" else "×", color = Color.White,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = label }) {
                val w = size.width; val h = size.height
                val skin = Color(0xFFF0BA9B)
                val ink = Color(0xFF354252)
                if (hand) {
                    drawHandInstruction(correct)
                } else {
                    drawOval(skin, Offset(w * 0.23f, h * 0.15f), Size(w * 0.54f, h * 0.72f))
                    drawArc(ink, 185f, 170f, false, Offset(w * 0.20f, h * 0.08f),
                        Size(w * 0.60f, h * 0.67f), style = Stroke(w * 0.10f))
                    if (correct) {
                        // Eyebrows belong to the instruction portrait, not the live alignment guide.
                        for (center in listOf(0.39f, 0.61f)) {
                            val brow = Path().apply {
                                moveTo(w * (center - 0.055f), h * 0.35f)
                                quadraticTo(w * center, h * 0.32f,
                                    w * (center + 0.055f), h * 0.35f)
                            }
                            drawPath(brow, ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                    drawCircle(ink, w * 0.025f, Offset(w * 0.39f, h * 0.44f))
                    drawCircle(ink, w * 0.025f, Offset(w * 0.61f, h * 0.44f))
                    drawLine(ink, Offset(w * 0.5f, h * 0.49f), Offset(w * 0.48f, h * 0.59f), 2.dp.toPx())
                    drawLine(ink, Offset(w * 0.42f, h * 0.69f), Offset(w * 0.58f, h * 0.69f),
                        2.dp.toPx(), StrokeCap.Round)
                    if (!correct) {
                        drawRoundRect(ink, Offset(w * 0.28f, h * 0.36f), Size(w * 0.20f, h * 0.17f), CornerRadius(5f))
                        drawRoundRect(ink, Offset(w * 0.52f, h * 0.36f), Size(w * 0.20f, h * 0.17f), CornerRadius(5f))
                        drawLine(ink, Offset(w * 0.47f, h * 0.4f), Offset(w * 0.53f, h * 0.4f), 3.dp.toPx())
                        drawRoundRect(Color(0xFF8CC8D9), Offset(w * 0.27f, h * 0.56f),
                            Size(w * 0.46f, h * 0.22f), CornerRadius(8f))
                        val hat = Path().apply {
                            moveTo(w * 0.25f, h * 0.22f); lineTo(w * 0.32f, h * 0.02f)
                            lineTo(w * 0.66f, h * 0.02f); lineTo(w * 0.75f, h * 0.22f); close()
                        }
                        drawPath(hat, Color(0xFF876123))
                        drawLine(Color(0xFF876123), Offset(w * 0.15f, h * 0.24f), Offset(w * 0.85f, h * 0.24f),
                            7.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.bodyMedium, color = accent)
        }
    }
}
