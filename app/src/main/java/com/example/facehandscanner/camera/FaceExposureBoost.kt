package com.example.facehandscanner.camera

/** 2026-12-09 option B (user approved): extra AE compensation for the face photo when the live face is darker than the background. */
internal object FaceExposureBoost {
    const val BOOST_EV = 0.5f
    const val MIN_BACKGROUND_RATIO = 1.35f   // white-wall shots were 1.39–1.65
    const val MAX_FACE_MEAN = 125f           // white-wall shots were 98–116; a face already bright enough gets nothing

    fun boostEv(m: FaceLightMeasurement?): Float {
        if (m == null) return 0f
        val mean = m.meanBrightness
        val background = m.backgroundMean ?: return 0f
        if (!mean.isFinite() || mean <= 0f || !background.isFinite()) return 0f
        if (mean > MAX_FACE_MEAN || background / mean < MIN_BACKGROUND_RATIO) return 0f
        return BOOST_EV
    }
}
