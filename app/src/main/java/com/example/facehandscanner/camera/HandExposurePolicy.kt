package com.example.facehandscanner.camera

internal enum class HandExposureProfile { NORMAL, FIXED_30 }

internal object HandExposurePolicy {
    fun select(isFront: Boolean, supportsFixed30: Boolean, forceNormal: Boolean): HandExposureProfile =
        if (isFront && supportsFixed30 && !forceNormal) HandExposureProfile.FIXED_30
        else HandExposureProfile.NORMAL
}
