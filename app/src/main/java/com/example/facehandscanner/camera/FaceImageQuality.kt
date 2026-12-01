package com.example.facehandscanner.camera

/** Fixed-size face sampling makes the blur score comparable across capture resolutions. */
internal object FaceImageQuality {
    const val SIZE = 96
    /** Live preview frames (smaller face box, noisier) only gate auto-capture. */
    const val MIN_LAPLACIAN_VARIANCE = 35f
    /** Captured photo. Saved crops 2026-11-10 scored 427-1,025; the same face blurred by Gaussian σ2/σ3/σ4
     * scored 174/92/56 with eyelashes and lid creases gone, which 35 still accepted (build/sharpness-20261110).
     * 2026-11-30/12-01: real blurry selfies 255/285/295 passed at 250; sharp app photos scored >= 354 (build/face-sharpness-set-20261130); 300 approved by the user. */
    const val MIN_PHOTO_LAPLACIAN_VARIANCE = 300f
    fun variance(luma: FloatArray): Float? {
        if (luma.size != SIZE * SIZE || luma.any { !it.isFinite() || it !in 0f..255f }) return null
        var sum = 0.0; var squares = 0.0; var count = 0
        for (y in 1 until SIZE - 1) for (x in 1 until SIZE - 1) {
            val i = y * SIZE + x
            val lap = luma[i - 1] + luma[i + 1] + luma[i - SIZE] + luma[i + SIZE] - 4f * luma[i]
            sum += lap; squares += lap * lap; count++
        }
        return (squares / count - (sum / count) * (sum / count)).toFloat().coerceAtLeast(0f)
    }
    fun isSharp(score: Float?): Boolean = score != null && score.isFinite() && score >= MIN_LAPLACIAN_VARIANCE
    fun isSharpPhoto(score: Float?): Boolean = score != null && score.isFinite() && score >= MIN_PHOTO_LAPLACIAN_VARIANCE
}
