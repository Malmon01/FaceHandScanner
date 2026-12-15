package com.example.facehandscanner.camera

// 2026-11-13: cloth over the mouth darkens the face to the same numbers as low light (live log
// build/head-cover-20261113/live-logcat.txt), so the dark and backlit messages also name a cover.
enum class FaceLightingStatus(val message: String) {
    TOO_DARK("ใบหน้ามืดเกินไป กรุณาหันหน้าเข้าหาแสง หากมีผ้าหรือมือปิดหน้า ให้เอาออก"),
    TOO_BRIGHT("ใบหน้าสว่างเกินไป กรุณาหลีกเลี่ยงแสงส่องตรงหน้า"),
    BACKLIT("แสงด้านหลังแรงกว่าใบหน้า กรุณาเปลี่ยนมุมหรือเพิ่มแสงด้านหน้า หากมีผ้าหรือมือปิดหน้า ให้เอาออก"),
    READY("แสงเหมาะสม"),
    UNKNOWN("ยังตรวจแสงไม่ได้")
}

object FaceLightingRules {
    // 2026-11-19 (build/face-light-20261119): mean/median/dark-pixel limits rejected well-lit darker skin
    // (4 licensed photos) and passed hazy backlit faces (3 live Redmi 9C shots). Exposure is now judged by the
    // face highlights (p90) and haze by the face's own spread (p90-p10) when the surround is brighter.
    const val MIN_HIGHLIGHT = 110
    const val MIN_SPREAD = 70
    // Dark room data (2026-12-09): face mean 79 vs surround 90 (1.14x) was called backlit;
    // real backlit cases were 1.26x, 1.35x (Redmi 9C) and 1.56x (white wall).
    const val MIN_BACKLIT_SURROUND_RATIO = 1.2f
    // 2026-11-23 (user approved option A, build/d3-20261123): backlit also needs a dim face. Real backlit/hazy faces
    // (Redmi 9C 11-19) had p90 107-129; evenly lit bright faces on a light wall (Tecno, 14 shots) had p90 161-179 and
    // spread 52-69, and were wrongly rejected. ISO/IEC 29794-5 counts even illumination as good, not bad.
    const val MAX_BACKLIT_HIGHLIGHT = 145
    private const val MAX_MEAN = 210f
    private const val MAX_BRIGHT_RATIO = 0.15f

    fun assess(measurement: FaceLightMeasurement): FaceLightingStatus {
        val mean = measurement.meanBrightness
        val median = measurement.medianBrightness
        val dark = measurement.darkRatio
        val bright = measurement.overexposedRatio
        val background = measurement.backgroundMean
        val study = measurement.study
        if (!valid(mean, 255f) || !valid(median, 255f) ||
            !valid(dark, 1f) || !valid(bright, 1f) ||
            (background != null && !valid(background, 255f)) ||
            study == null || study.p10 !in 0..255 || study.p90 !in study.p10..255) {
            return FaceLightingStatus.UNKNOWN
        }
        // Underexposed: even the brightest part of the face is dim (independent of skin tone).
        if (study.p90 < MIN_HIGHLIGHT) return FaceLightingStatus.TOO_DARK
        // Haze / backlight: a flat, grey face against a brighter surround. A flat face on a darker
        // studio background (e.g. hijab_pexels_34870036, spread 59) is not rejected.
        if (background != null && study.p90 - study.p10 < MIN_SPREAD && background > mean && study.p90 < MAX_BACKLIT_HIGHLIGHT) {
            return if (background >= mean * MIN_BACKLIT_SURROUND_RATIO) {
                FaceLightingStatus.BACKLIT
            } else {
                FaceLightingStatus.TOO_DARK
            }
        }
        if (mean > MAX_MEAN || bright >= MAX_BRIGHT_RATIO) {
            return FaceLightingStatus.TOO_BRIGHT
        }
        return FaceLightingStatus.READY
    }

    private fun valid(value: Float, maximum: Float): Boolean =
        value.isFinite() && value in 0f..maximum
}
