package com.example.facehandscanner.camera

/** Fixed-size face sampling makes the blur score comparable across capture resolutions. */
internal object FaceImageQuality {
    const val SIZE = 96
    const val PHOTO_SIZE = 192
    /** Live preview frames (smaller face box, noisier) only gate auto-capture. */
    const val MIN_LAPLACIAN_VARIANCE = 35f
    /** Captured photo uses the same Laplacian variance on a 192×192 sample of the face crop.
     * 2026-12-09: on 66 labelled Tecno photos (49 sharp, 17 blurry), the old 96×96 ≥ 300 rule
     * rejected 6 sharp photos taken with a darker face in front of a bright wall, and passed 4
     * blurry ones. 192×192 ≥ 90 rejected 0 sharp and passed 3 mildly blurry ones
     * (docs/face/FACE_SHARPNESS_LIGHT_STUDY_2026-12-09_addendum.md).
     */
    const val MIN_PHOTO_LAPLACIAN_VARIANCE = 90f
    fun variance(luma: FloatArray, size: Int = SIZE): Float? {
        if (size < 3 || luma.size != size * size || luma.any { !it.isFinite() || it !in 0f..255f }) return null
        var sum = 0.0; var squares = 0.0; var count = 0
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            val lap = luma[i - 1] + luma[i + 1] + luma[i - size] + luma[i + size] - 4f * luma[i]
            sum += lap; squares += lap * lap; count++
        }
        return (squares / count - (sum / count) * (sum / count)).toFloat().coerceAtLeast(0f)
    }
    fun isSharp(score: Float?): Boolean = score != null && score.isFinite() && score >= MIN_LAPLACIAN_VARIANCE
    fun isSharpPhoto(score: Float?): Boolean = score != null && score.isFinite() && score >= MIN_PHOTO_LAPLACIAN_VARIANCE
}
