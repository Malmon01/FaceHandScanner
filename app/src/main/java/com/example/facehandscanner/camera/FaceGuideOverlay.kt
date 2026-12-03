package com.example.facehandscanner.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal enum class FaceGuidePhase { ALIGN, LOOK, HOLD, FOCUS, CAPTURE, VERIFY, SAVED }
internal data class FaceGuideFeedback(
    val phase: FaceGuidePhase = FaceGuidePhase.ALIGN,
    val progress: Float = 0f,
    val message: String = when (phase) {
        FaceGuidePhase.ALIGN -> FacePlacementGuidance.WAITING
        FaceGuidePhase.LOOK, FaceGuidePhase.HOLD, FaceGuidePhase.FOCUS -> FaceAttentionCue.INSTRUCTION
        FaceGuidePhase.CAPTURE -> FaceAttentionCue.countMessage(2)
        FaceGuidePhase.VERIFY -> FaceAttentionCue.countMessage(3)
        FaceGuidePhase.SAVED -> "บันทึกภาพใบหน้าแล้ว"
    },
    val countStep: Int = 0,
    val preparationActive: Boolean = phase in listOf(FaceGuidePhase.FOCUS,FaceGuidePhase.HOLD),
    val frameEligible: Boolean = false,
    // Display state only. CAPTURE already passed synchronous shutter authorization;
    // a brief supported hold pause may retain green without granting a shutter.
    val greenFrame: Boolean = phase in listOf(FaceGuidePhase.CAPTURE, FaceGuidePhase.VERIFY) ||
        (frameEligible && phase in listOf(FaceGuidePhase.FOCUS, FaceGuidePhase.HOLD))
)

@Composable
internal fun FaceGuideOverlay(
    modifier: Modifier = Modifier,
    feedback: FaceGuideFeedback = FaceGuideFeedback(),
    guidance: String = "",
    poseNumbers: String = ""
) {
    // Text pacing and historical hold progress are never capture permission.
    val ready = feedback.greenFrame
    // The countdown follows the same state as the green frame, including brief hold pauses.
    val visibleGuidance = when {
        feedback.phase in listOf(FaceGuidePhase.CAPTURE, FaceGuidePhase.VERIFY) ->
            if (feedback.countStep in 1..3) FaceAttentionCue.countMessage(feedback.countStep) else feedback.message
        feedback.phase == FaceGuidePhase.HOLD && ready -> FaceAttentionCue.holdMessage(feedback.progress)
        else -> guidance
    }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val guide = FaceGuideGeometry.calculate(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        // 2026-11-24 (user approved): build the mask once per size. A new Path on every draw made the renderer cache a
        // new full-screen mask texture each time: ~278 MB / 421 entries on Tecno, GL 316-366 MB -> 8 MB without the
        // overlay (build/memory-face-20261124/switch).
        val maskW = constraints.maxWidth.toFloat(); val maskH = constraints.maxHeight.toFloat()
        val mask = remember(guide, maskW, maskH) {
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, maskW, maskH))
                addOval(guide)
            }
        }
        val textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
        val numberStyle = MaterialTheme.typography.bodyMedium
        val requestedTextHeight = with(density) {
            textStyle.lineHeight.toPx() * 3 + 24.dp.toPx() +
                if (poseNumbers.isNotEmpty()) numberStyle.lineHeight.toPx() * 3 else 0f
        }
        val textBounds = FaceGuideGeometry.guidanceBounds(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
            requestedTextHeight, with(density) { 12.dp.toPx() }, with(density) { 16.dp.toPx() })
        Canvas(Modifier.fillMaxSize().semantics {
            contentDescription = "กรอบวงรีสำหรับวางใบหน้า ให้เห็นศีรษะและคางครบ"
        }) {
            if (guide.width <= 0f) return@Canvas
            val ink = if (ready) Color(0xFF8EF0B5) else Color.White
            drawPath(mask, Color.Black.copy(alpha = 0.88f))
            val origin = Offset(guide.left, guide.top)
            val ovalSize = Size(guide.width, guide.height)
            drawOval(Color.Black.copy(alpha = 0.8f), origin, ovalSize, style = Stroke(5.dp.toPx()))
            drawOval(ink, origin, ovalSize, style = Stroke(2.dp.toPx()))

            if (ready && feedback.phase == FaceGuidePhase.HOLD && feedback.progress.isFinite()) {
                drawArc(Color(0xFF8EF0B5), -90f, 360f * feedback.progress.coerceIn(0f, 1f),
                    false, origin, ovalSize, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        // No inner contour, eye band, arrow or on-face text.
        if (visibleGuidance.isNotEmpty() && textBounds.height > 0f) {
            // Overlay placement never changes PreviewView's measured size or rebinds CameraX.
            Box(Modifier
                    .offset(with(density) { textBounds.left.toDp() }, with(density) { textBounds.top.toDp() })
                    .width(with(density) { textBounds.width.toDp() })
                    .height(with(density) { textBounds.height.toDp() })) {
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .heightIn(max = with(density) { textBounds.height.toDp() })
                    .background(Color(0xE6202124), RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(visibleGuidance, modifier = Modifier.fillMaxWidth()
                        .testTag("scan_primary_guidance")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                        color = Color.White, style = textStyle, textAlign = TextAlign.Center)
                    if (poseNumbers.isNotEmpty()) {
                        // Separate from the live region: angle updates must not repeatedly announce guidance.
                        Text(poseNumbers, modifier = Modifier.fillMaxWidth()
                            .testTag("face_pose_numbers"),
                            color = Color.White, style = numberStyle, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
