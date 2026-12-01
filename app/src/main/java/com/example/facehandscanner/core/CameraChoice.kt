package com.example.facehandscanner.core

/**
 * One camera as Camera2 reports it, reduced to what the choice needs (2026-11-17).
 * [hardwareRank]: LIMITED 0 < LEGACY 1 < FULL 2 < LEVEL_3 3; anything else -1.
 */
internal data class CameraCandidate(
    val id: String,
    val maxPhotoPixels: Long,
    val logicalMultiCamera: Boolean,
    val hardwareRank: Int
)

/**
 * Picks the main camera of one facing instead of whatever the system lists first.
 * Phones with several cameras on one side can list a low-resolution secondary lens or a logical
 * camera that switches lenses by itself. Rule, in order:
 * 1. largest photo (main sensors are the highest-resolution ones);
 * 2. a single camera before a logical multi-camera, so the device cannot switch lenses mid-scan;
 * 3. higher hardware level;
 * 4. smaller numeric ID, so the result is stable.
 * Redmi 9C (build/camera-selection-20261117): back 0/20/22/61 -> 0, front 1 -> 1, same as the system default.
 */
internal object CameraChoiceRules {
    private fun numeric(id: String) = id.toLongOrNull() ?: Long.MAX_VALUE

    fun choose(candidates: List<CameraCandidate>): CameraCandidate? = candidates
        .filter { it.maxPhotoPixels > 0 }
        .sortedWith(
            compareByDescending<CameraCandidate> { it.maxPhotoPixels }
                .thenBy { it.logicalMultiCamera }
                .thenByDescending { it.hardwareRank }
                .thenBy { numeric(it.id) }
                .thenBy { it.id }
        )
        .firstOrNull()

    fun describe(candidates: List<CameraCandidate>) = candidates.joinToString(";") {
        "${it.id}:${it.maxPhotoPixels / 1000}kpx${if (it.logicalMultiCamera) ",logical" else ""},hw=${it.hardwareRank}"
    }
}
