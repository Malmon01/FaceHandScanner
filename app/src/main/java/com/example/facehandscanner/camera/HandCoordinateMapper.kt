package com.example.facehandscanner.camera

import android.graphics.Matrix
import android.graphics.PointF
import android.util.Log

object HandCoordinateMapper {

    /**
     * 2026-11-26 C10-3: Camera2 only. Preview-snapshot results ([HandFrameResult.viewSpace], already in view pixels) are
     * scaled from their image size to [viewW] x [viewH]; Camera2 photos ([HandFrameResult.camera2Upright]) use the
     * centre crop and mirror of Camera2Rules.
     */
    fun map(
        result: HandFrameResult,
        viewW: Float,
        viewH: Float
    ): List<List<PointF>>? {
        if (result.error || result.handCount < 0) return null
        if (result.handCount == 0) return emptyList()

        if (
            result.imageWidth <= 0 ||
            result.imageHeight <= 0 ||
            result.handPoints.size != result.handCount ||
            result.handPoints.any { points ->
                points.size != 21 || points.any { point ->
                    !point.x.isFinite() || !point.y.isFinite()
                }
            }
        ) return null

        return try {
            val imageToView = Matrix()

            if (result.camera2Upright) {
                // C7 Camera2 photo: same 4:3 field of view as the preview; centre crop + mirror (Camera2Rules).
                if (viewW <= 0f || viewH <= 0f) return null
                return result.handPoints.map { points ->
                    points.map { p ->
                        val m = com.example.facehandscanner.core.Camera2Rules.mapToView(p.x, p.y, p.x, p.y,
                            result.imageWidth, result.imageHeight, viewW, viewH, result.camera2Mirror) ?: return null
                        PointF(m[0], m[1])
                    }
                }.takeIf { hands -> hands.all { pts -> pts.all { it.x.isFinite() && it.y.isFinite() } } }
            } else if (result.viewSpace) {
                // C6 Camera2: the snapshot is the view itself; only a size change (normally none) remains.
                if (viewW <= 0f || viewH <= 0f) return null
                imageToView.setScale(viewW / result.imageWidth, viewH / result.imageHeight)
            } else {
                Log.w("HandCoordinateMapper", "ผลนี้ไม่มีพิกัดที่แปลงได้ (ไม่ใช่ภาพจากพรีวิวหรือภาพถ่าย Camera2)")
                return null
            }

            val mappedHands = result.handPoints.map { points ->
                val coordinates = FloatArray(points.size * 2)
                points.forEachIndexed { index, point ->
                    coordinates[index * 2] = point.x
                    coordinates[index * 2 + 1] = point.y
                }
                imageToView.mapPoints(coordinates)
                List(points.size) { index ->
                    PointF(coordinates[index * 2], coordinates[index * 2 + 1])
                }
            }

            if (mappedHands.any { points ->
                    points.any { point -> !point.x.isFinite() || !point.y.isFinite() }
                }
            ) return null

            mappedHands
        } catch (error: IllegalArgumentException) {
            Log.e("HandCoordinateMapper", "แปลงตำแหน่งมือบนหน้าจอไม่สำเร็จ", error)
            null
        } catch (error: IllegalStateException) {
            Log.e("HandCoordinateMapper", "ข้อมูลแปลงพิกัดกล้องยังไม่พร้อม", error)
            null
        }
    }
}
