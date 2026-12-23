package com.example.facehandscanner.camera

/** 2026-12-23 (user approved): the front camera barely lowers exposure for a very bright palm and its lines wash out. */
internal object HandPhotoExposure {
    const val BRIGHT_PALM_EV = -1f
    /** Live shots: at a median of 172-189 without this, 6 of 11 palms failed on palm detail. The message limit stays 190. */
    const val MIN_PALM_MEDIAN = 170

    /** Compensation for the photo from the palm brightness just before it; an unreadable palm changes nothing. */
    fun photoEv(isFront: Boolean, reading: HandBacklightReading?): Float =
        if (isFront && reading != null && reading.region == "landmarks" &&
            reading.palmMedian >= MIN_PALM_MEDIAN) BRIGHT_PALM_EV else 0f
}
