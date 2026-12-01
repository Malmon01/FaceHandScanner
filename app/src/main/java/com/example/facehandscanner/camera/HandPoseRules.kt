package com.example.facehandscanner.camera

import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.tasks.components.containers.Landmark
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.acos
import kotlin.math.sqrt

enum class HandPose(val message: String) {
    OPEN("แบมือและกางนิ้ว"),
    CLOSED("กำมือ"),
    UNKNOWN("กรุณาเหยียดและกางนิ้วทั้งห้า")
}

object HandPoseRules {

    private var lastDebugAt = 0L

    // คงเกณฑ์เหยียดนิ้วเดิม
    private const val STRAIGHT_PIP_ANGLE = 140f
    private const val STRAIGHT_DIP_ANGLE = 125f
    private const val BENT_PIP_ANGLE = 110f

    // Legacy angle thresholds are retained only for Log comparison, never for OPEN.
    private const val MIN_INDEX_MIDDLE_ANGLE = 8f
    private const val MIN_MIDDLE_RING_ANGLE = 6f
    private const val MIN_RING_LITTLE_ANGLE = 8f

    // ระยะปลายนิ้วเทียบความกว้างฝ่ามือ
    private const val MIN_FINGER_GAP_RATIO = 0.25f
    // 22 Oct paired evidence: closed 0.256–0.292; spread >=0.329 in this recording.
    // Image centreline separation only; world/straightness/thumb guards stay unchanged.
    private const val MIN_IMAGE_FINGER_GAP_RATIO = 0.30

    private enum class FingerState {
        STRAIGHT,
        BENT,
        UNKNOWN
    }

    fun classify(
        points: List<Landmark>,
        diagnosticTag: String? = null,
        imagePoints: List<NormalizedLandmark>? = null,
        imageWidth: Int = 0,
        imageHeight: Int = 0,
        candidateObserver: ((HandPose) -> Unit)? = null
    ): HandPose {
        if (
            points.size != 21 ||
            points.any {
                !it.x().isFinite() ||
                        !it.y().isFinite() ||
                        !it.z().isFinite()
            }
        ) {
            return HandPose.UNKNOWN
        }

        val palmSize = distance(points[0], points[9])
        val palmWidth = distance(points[5], points[17])

        if (
            !palmSize.isFinite() ||
            !palmWidth.isFinite() ||
            palmSize < 0.000001f ||
            palmWidth < 0.000001f
        ) {
            return HandPose.UNKNOWN
        }

        val bases = listOf(5, 9, 13, 17)
        val fingers = bases.map { base ->
            fingerState(
                points,
                base,
                base + 1,
                base + 2,
                base + 3,
                palmSize
            )
        }

        val thumbAngle = angle(points[2], points[3], points[4])
        val thumbSpread = distance(points[4], points[5]) / palmSize

        val thumbOpen =
            thumbAngle.isFinite() &&
                    thumbAngle >= 145f &&
                    thumbSpread >= 0.45f

        // วัดทิศนิ้วจากโคนนิ้วไปปลายนิ้ว
        // จึงไม่ใช้เพียงระยะปลาย ซึ่งต่างกันได้เพราะความยาวนิ้ว
        val spreadAngles = listOf(
            directionAngle(points[5], points[8], points[9], points[12]),
            directionAngle(points[9], points[12], points[13], points[16]),
            directionAngle(points[13], points[16], points[17], points[20])
        )

        val gapRatios = listOf(
            distance(points[8], points[12]) / palmWidth,
            distance(points[12], points[16]) / palmWidth,
            distance(points[16], points[20]) / palmWidth
        )

        val minimumAngles = listOf(
            MIN_INDEX_MIDDLE_ANGLE,
            MIN_MIDDLE_RING_ANGLE,
            MIN_RING_LITTLE_ANGLE
        )

        // Diagnostic comparison only; these legacy flags never enter decidePose.
        val legacySeparatedPairs = spreadAngles.indices.map { index ->
            spreadAngles[index].isFinite() &&
                    gapRatios[index].isFinite() &&
                    spreadAngles[index] >= minimumAngles[index] &&
                    gapRatios[index] >= MIN_FINGER_GAP_RATIO
        }

        // Pixel coordinates correct for image aspect ratio. Mirror/rotation do not invent a gap.
        val imageGapRatios = if (imagePoints != null && imageWidth > 0 && imageHeight > 0) {
            HandFingerSeparation.gapRatios(imagePoints.map {
                FingerImagePoint(it.x().toDouble() * imageWidth, it.y().toDouble() * imageHeight)
            })
        } else List<Double?>(3) { null }
        // Image separation is authoritative for live and still paths. Missing image data fails closed.
        // Legacy angles remain diagnostic only and cannot rescue a failed image pair.
        val separatedPairs = imageSeparatedPairs(imageGapRatios, gapRatios)
        val fingersSeparated = separatedPairs.all { it }
        val imageExtensions=if(imagePoints!=null && imageWidth>0 && imageHeight>0)
            HandNaturalFingerRules.extensionRatios(imagePoints.map {
                FingerImagePoint(it.x().toDouble()*imageWidth,it.y().toDouble()*imageHeight)
            }) else List<Double?>(4){null}
        val pipAngles=bases.map {angle(points[it],points[it+1],points[it+2])}
        val dipAngles=bases.map {angle(points[it+1],points[it+2],points[it+3])}
        val naturalFingerConfirmed=fingers.none {it==FingerState.BENT} && pipAngles.any {it<STRAIGHT_PIP_ANGLE} &&
            HandNaturalFingerRules.confirms(pipAngles,dipAngles,imageExtensions)
        val pose = decidePose(
            allStraight = fingers.all { it == FingerState.STRAIGHT } || naturalFingerConfirmed,
            allBent = fingers.all { it == FingerState.BENT },
            thumbOpen = thumbOpen,
            imagePairs = separatedPairs
        )
        // Keep the diagnostic callback compatible; it now reports the active result.
        candidateObserver?.invoke(pose)

        val now = SystemClock.elapsedRealtime()
        if (diagnosticTag != null || now - lastDebugAt >= 1000L) {
            lastDebugAt = now

            val fingerAngles = bases.joinToString(" / ") { base ->
                val pip = angle(
                    points[base],
                    points[base + 1],
                    points[base + 2]
                )
                val dip = angle(
                    points[base + 1],
                    points[base + 2],
                    points[base + 3]
                )
                "PIP=$pip DIP=$dip"
            }

            Log.i(
                diagnosticTag ?: "HandPoseRules",
                "method=image_separation_v4_natural imageSpreadActive=true pose=$pose candidatePose=$pose fingers=$fingers " +
                        "naturalFingerConfirmed=$naturalFingerConfirmed imageExtension=$imageExtensions " +
                        "thumbAngle=$thumbAngle thumbSpread=$thumbSpread " +
                        "thumbOpen=$thumbOpen " +
                        "spreadAngles=$spreadAngles gapRatios=$gapRatios " +
                        "pairOrder=${HandFingerSeparation.pairNames} imageGapRatios=$imageGapRatios " +
                        "legacySeparatedPairs=$legacySeparatedPairs candidateSeparatedPairs=$separatedPairs separatedPairs=$separatedPairs " +
                        "fingersSeparated=$fingersSeparated " +
                        "angles=$fingerAngles"
            )
        }

        return pose
    }

    // Pure decision seams used by recorded-evidence regressions; no model or Android calls.
    internal fun imageSeparatedPairs(imageGaps: List<Double?>, worldGaps: List<Float>): List<Boolean> {
        if (imageGaps.size != 3 || worldGaps.size != 3) return List(3) { false }
        return imageGaps.indices.map { index ->
            val imageGap = imageGaps[index]
            imageGap != null && imageGap.isFinite() && imageGap >= MIN_IMAGE_FINGER_GAP_RATIO &&
                    worldGaps[index].isFinite() && worldGaps[index] >= MIN_FINGER_GAP_RATIO
        }
    }

    internal fun decidePose(
        allStraight: Boolean,
        allBent: Boolean,
        thumbOpen: Boolean,
        imagePairs: List<Boolean>
    ): HandPose = when {
        allBent -> HandPose.CLOSED
        allStraight && thumbOpen && imagePairs.size == 3 && imagePairs.all { it } -> HandPose.OPEN
        else -> HandPose.UNKNOWN
    }

    private fun fingerState(
        points: List<Landmark>,
        mcp: Int,
        pip: Int,
        dip: Int,
        tip: Int,
        palmSize: Float
    ): FingerState {
        val pipAngle = angle(points[mcp], points[pip], points[dip])
        val dipAngle = angle(points[pip], points[dip], points[tip])

        if (!pipAngle.isFinite() || !dipAngle.isFinite()) {
            return FingerState.UNKNOWN
        }

        if (
            pipAngle >= STRAIGHT_PIP_ANGLE &&
            dipAngle >= STRAIGHT_DIP_ANGLE
        ) {
            return FingerState.STRAIGHT
        }

        val tipNearBase =
            distance(points[tip], points[mcp]) / palmSize < 0.55f

        if (
            pipAngle <= BENT_PIP_ANGLE ||
            (pipAngle < 140f && tipNearBase)
        ) {
            return FingerState.BENT
        }

        return FingerState.UNKNOWN
    }

    private fun distance(a: Landmark, b: Landmark): Float {
        val dx = a.x() - b.x()
        val dy = a.y() - b.y()
        val dz = a.z() - b.z()
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private fun directionAngle(
        startA: Landmark,
        endA: Landmark,
        startB: Landmark,
        endB: Landmark
    ): Float = vectorAngle(
        endA.x() - startA.x(),
        endA.y() - startA.y(),
        endA.z() - startA.z(),
        endB.x() - startB.x(),
        endB.y() - startB.y(),
        endB.z() - startB.z()
    )

    private fun angle(
        a: Landmark,
        b: Landmark,
        c: Landmark
    ): Float = vectorAngle(
        a.x() - b.x(),
        a.y() - b.y(),
        a.z() - b.z(),
        c.x() - b.x(),
        c.y() - b.y(),
        c.z() - b.z()
    )

    private fun vectorAngle(
        ux: Float,
        uy: Float,
        uz: Float,
        vx: Float,
        vy: Float,
        vz: Float
    ): Float {
        val uLength = sqrt(ux * ux + uy * uy + uz * uz)
        val vLength = sqrt(vx * vx + vy * vy + vz * vz)
        val denominator = uLength * vLength

        if (
            !denominator.isFinite() ||
            denominator < 0.000000000001f
        ) {
            return Float.NaN
        }

        val cosine =
            ((ux * vx + uy * vy + uz * vz) / denominator)
                .coerceIn(-1f, 1f)

        return Math.toDegrees(acos(cosine.toDouble())).toFloat()
    }
}
