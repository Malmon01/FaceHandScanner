package com.example.facehandscanner.camera

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

object HandGuideGeometry {

    private const val WIDTH_FRACTION = 0.82f
    private const val MAX_HEIGHT_FRACTION = 0.72f
    private const val HEIGHT_TO_WIDTH = 1.30f

    const val CENTER_TOLERANCE_FRACTION = 0.15f

    fun calculate(
        previewWidth: Float,
        previewHeight: Float
    ): Rect {
        if (
            !previewWidth.isFinite() ||
            !previewHeight.isFinite() ||
            previewWidth <= 0f ||
            previewHeight <= 0f
        ) {
            return Rect(0f, 0f, 0f, 0f)
        }

        val width = minOf(
            previewWidth * WIDTH_FRACTION,
            previewHeight *
                    MAX_HEIGHT_FRACTION / HEIGHT_TO_WIDTH
        )

        val height = width * HEIGHT_TO_WIDTH
        val left = (previewWidth - width) / 2f
        val top = (previewHeight - height) / 2f

        return Rect(
            left = left,
            top = top,
            right = left + width,
            bottom = top + height
        )
    }

    // รูปมือสำหรับช่วยจัดทิศและท่า
    // คงฟังก์ชันนี้ไว้ให้จุดเรียกเดิมยังใช้งานได้
    fun createHandPath(
        guide: Rect,
        thumbOnLeft: Boolean = true
    ): Path {
        if (
            !guide.left.isFinite() ||
            !guide.top.isFinite() ||
            !guide.right.isFinite() ||
            !guide.bottom.isFinite() ||
            !guide.width.isFinite() ||
            !guide.height.isFinite() ||
            guide.width <= 0f ||
            guide.height <= 0f
        ) {
            return Path()
        }

        fun x(value: Float): Float {
            val fraction = if (thumbOnLeft) {
                value
            } else {
                1f - value
            }

            return guide.left + fraction * guide.width
        }

        fun y(value: Float): Float {
            return guide.top + value * guide.height
        }

        return Path().apply {
            moveTo(x(0.30f), y(1.00f))

            cubicTo(
                x(0.30f), y(0.88f),
                x(0.23f), y(0.81f),
                x(0.16f), y(0.73f)
            )

            lineTo(x(0.025f), y(0.57f))

            cubicTo(
                x(-0.005f), y(0.53f),
                x(0.015f), y(0.49f),
                x(0.055f), y(0.48f)
            )

            cubicTo(
                x(0.085f), y(0.47f),
                x(0.11f), y(0.49f),
                x(0.13f), y(0.51f)
            )

            lineTo(x(0.25f), y(0.63f))

            cubicTo(
                x(0.28f), y(0.66f),
                x(0.31f), y(0.64f),
                x(0.30f), y(0.59f)
            )

            // นิ้วชี้
            lineTo(x(0.24f), y(0.15f))

            cubicTo(
                x(0.23f), y(0.10f),
                x(0.25f), y(0.07f),
                x(0.29f), y(0.07f)
            )

            cubicTo(
                x(0.33f), y(0.07f),
                x(0.35f), y(0.10f),
                x(0.36f), y(0.14f)
            )

            lineTo(x(0.41f), y(0.47f))

            quadraticTo(
                x(0.42f), y(0.50f),
                x(0.44f), y(0.47f)
            )

            // นิ้วกลาง
            lineTo(x(0.44f), y(0.065f))

            cubicTo(
                x(0.44f), y(0.025f),
                x(0.46f), y(0.00f),
                x(0.50f), y(0.00f)
            )

            cubicTo(
                x(0.54f), y(0.00f),
                x(0.56f), y(0.025f),
                x(0.56f), y(0.065f)
            )

            lineTo(x(0.57f), y(0.46f))

            quadraticTo(
                x(0.58f), y(0.49f),
                x(0.60f), y(0.46f)
            )

            // นิ้วนาง
            lineTo(x(0.65f), y(0.13f))

            cubicTo(
                x(0.66f), y(0.09f),
                x(0.68f), y(0.07f),
                x(0.72f), y(0.075f)
            )

            cubicTo(
                x(0.76f), y(0.08f),
                x(0.78f), y(0.11f),
                x(0.77f), y(0.15f)
            )

            lineTo(x(0.72f), y(0.49f))

            quadraticTo(
                x(0.72f), y(0.52f),
                x(0.75f), y(0.50f)
            )

            // นิ้วก้อย
            lineTo(x(0.86f), y(0.29f))

            cubicTo(
                x(0.88f), y(0.25f),
                x(0.91f), y(0.24f),
                x(0.94f), y(0.255f)
            )

            cubicTo(
                x(0.98f), y(0.27f),
                x(0.99f), y(0.30f),
                x(0.97f), y(0.34f)
            )

            lineTo(x(0.86f), y(0.62f))

            cubicTo(
                x(0.83f), y(0.70f),
                x(0.84f), y(0.79f),
                x(0.78f), y(0.87f)
            )

            quadraticTo(
                x(0.74f), y(0.92f),
                x(0.74f), y(1.00f)
            )

            lineTo(x(0.30f), y(1.00f))
            close()
        }
    }
}

@Composable
fun HandGuideOverlay(
    modifier: Modifier = Modifier,
    thumbOnLeft: Boolean = true,
    captureProgress: Float = 0f,
    captureObtained: Boolean = false,
    screenLight: Boolean = false
) {
    // A fixed border is a placement guide, not a pass/progress indicator.
    // Capture state is communicated by the single guidance and processing UI.
    Canvas(modifier = modifier) {
        val guide = HandGuideGeometry.calculate(
            previewWidth = size.width,
            previewHeight = size.height
        )

        if (guide.width <= 0f || guide.height <= 0f) {
            return@Canvas
        }

        val radius = minOf(
            24.dp.toPx(),
            guide.width * 0.10f
        )

        val cornerRadius = CornerRadius(
            x = radius,
            y = radius
        )

        // เปิดภาพกล้องภายในกรอบนอกทั้งหมด
        // เพื่อให้เห็นนิ้วที่ไม่ตรงเส้นตัวอย่างได้ด้วย
        val opening = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = guide,
                    cornerRadius = cornerRadius
                )
            )
        }

        val fullArea = Path().apply {
            addRect(
                Rect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height
                )
            )
        }

        val outsideMask = Path.combine(
            operation = PathOperation.Difference,
            path1 = fullArea,
            path2 = opening
        )

        drawPath(
            path = outsideMask,
            color = if (screenLight) Color.White.copy(alpha = 0.95f) else Color.Black.copy(alpha = 0.85f)
        )

        // Fixed outer border uses the same geometry as placement checks.
        // กรอบนอกเป็นขอบเขตสำหรับเก็บมือให้ครบ
        drawRoundRect(
            color = if (screenLight) HandScreenLight.INK else Color.White,
            topLeft = guide.topLeft,
            size = guide.size,
            cornerRadius = cornerRadius,
            style = Stroke(width = 3.dp.toPx())
        )
    }
}
