package com.example.facehandscanner.camera

import android.util.Log

enum class HandSide(val message: String) {
    LEFT("มือซ้าย"),
    RIGHT("มือขวา"),
    UNKNOWN("ยังแยกข้างไม่ได้")
}

object HandSideRules {

    /** Each image must identify the same known side as the fresh shutter observation. */
    fun matchesCapture(expected: HandSide, actual: HandSide?): Boolean =
        expected != HandSide.UNKNOWN && actual == expected

    // คงเกณฑ์เดิมไว้ เก็บคะแนนก่อนพิจารณาปรับ
    private const val MIN_SCORE = 0.75f

    fun classify(
        modelLabel: String?,
        score: Float
    ): HandSide {
        val reason = when {
            !score.isFinite() -> "NON_FINITE_SCORE"
            score !in 0f..1f -> "SCORE_OUT_OF_RANGE"
            score < MIN_SCORE -> "LOW_SCORE"
            modelLabel != "Left" && modelLabel != "Right" -> "UNKNOWN_LABEL"
            else -> "ACCEPTED"
        }

        val side = if (reason != "ACCEPTED") {
            HandSide.UNKNOWN
        } else {
            when (modelLabel) {
                "Left" -> HandSide.LEFT
                "Right" -> HandSide.RIGHT
                else -> HandSide.UNKNOWN
            }
        }

        Log.i(
            "HandSideScore",
            "label=$modelLabel score=$score minScore=$MIN_SCORE " +
                    "side=$side reason=$reason " +
                    "thread=${Thread.currentThread().name}"
        )

        return side
    }
}
