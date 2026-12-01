package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/** Only instructional artwork. Never used by the hand detector or capture rules. */
internal fun DrawScope.drawHandInstruction(correct: Boolean) {
    val unit = minOf(size.width / 108f, size.height / 114f)
    val skin = Color(0xFFF0BA9B)
    val ink = Color(0xFF354252)
    withTransform({
        translate((size.width - 100f * unit) / 2f, (size.height - 108f * unit) / 2f)
        scale(unit, unit, pivot = Offset.Zero)
    }) {
        val stroke = Stroke(1.7f, cap = StrokeCap.Round)
        fun shape(path: Path) {
            drawPath(path, skin)
            drawPath(path, ink, style = stroke)
        }
        fun crease(path: Path) = drawPath(path, ink.copy(alpha = 0.80f), style = stroke)
        if (correct) {
            shape(HandGuideGeometry.createHandPath(Rect(0f, 0f, 100f, 108f)))
            // Two transverse palm folds and the curved thumb-base fold.
            crease(Path().apply {
                moveTo(39f, 63f); cubicTo(53f, 64f, 66f, 72f, 83f, 73f)
            })
            crease(Path().apply {
                moveTo(35f, 73f); cubicTo(48f, 73f, 60f, 83f, 72f, 86f)
            })
            crease(Path().apply {
                moveTo(29f, 69f); cubicTo(42f, 76f, 49f, 91f, 48f, 105f)
            })
            // Short flexion creases, not fingernails: this is the palm side.
            for ((x, y) in listOf(31f to 32f, 34f to 46f, 50f to 28f,
                50f to 43f, 70f to 35f, 68f to 48f, 88f to 48f)) {
                drawLine(ink.copy(alpha = 0.75f), Offset(x - 2.3f, y),
                    Offset(x + 2.3f, y + 0.6f), 1.4f, StrokeCap.Round)
            }
        } else {
            // Upright palm-facing fist. Draw palm, four folded pads, then crossing thumb.
            shape(Path().apply {
                moveTo(31f, 108f); lineTo(31f, 95f)
                cubicTo(16f, 84f, 12f, 67f, 16f, 49f)
                cubicTo(18f, 39f, 29f, 35f, 41f, 37f)
                lineTo(86f, 43f)
                cubicTo(91f, 61f, 88f, 83f, 72f, 95f)
                lineTo(72f, 108f); close()
            })
            shape(Path().apply {
                moveTo(28f, 45f); lineTo(30f, 20f)
                cubicTo(31f, 7f, 47f, 9f, 48f, 21f)
                lineTo(46f, 52f); cubicTo(45f, 64f, 27f, 60f, 28f, 45f); close()
            })
            shape(Path().apply {
                moveTo(46f, 44f); lineTo(48f, 17f)
                cubicTo(49f, 6f, 66f, 10f, 65f, 23f)
                lineTo(61f, 55f); cubicTo(59f, 67f, 43f, 61f, 46f, 44f); close()
            })
            shape(Path().apply {
                moveTo(62f, 47f); lineTo(65f, 23f)
                cubicTo(67f, 12f, 82f, 17f, 80f, 30f)
                lineTo(75f, 58f); cubicTo(73f, 69f, 58f, 62f, 62f, 47f); close()
            })
            shape(Path().apply {
                moveTo(76f, 49f); lineTo(80f, 31f)
                cubicTo(83f, 21f, 96f, 27f, 92f, 39f)
                lineTo(87f, 61f); cubicTo(84f, 72f, 72f, 64f, 76f, 49f); close()
            })
            shape(Path().apply {
                moveTo(16f, 62f)
                cubicTo(12f, 52f, 16f, 34f, 28f, 32f)
                cubicTo(36f, 30f, 48f, 32f, 53f, 36f)
                cubicTo(60f, 43f, 52f, 53f, 42f, 54f)
                lineTo(30f, 54f)
                cubicTo(25f, 55f, 23f, 59f, 22f, 62f)
                cubicTo(20f, 66f, 17f, 66f, 16f, 62f)
                close()
            })
            crease(Path().apply {
                moveTo(30f, 55f); cubicTo(41f, 60f, 49f, 69f, 49f, 77f)
                moveTo(49f, 77f); cubicTo(54f, 69f, 65f, 65f, 76f, 65f)
            })
        }
    }
}
