package com.example.facehandscanner.camera
import java.io.File
/** Consume once only after inference/geometry has produced a non-clear decision. */
internal object FaceOccEvidenceTrigger {
    @Synchronized fun consume(arm: File,state: FaceOccRules.State): Boolean =
        state != FaceOccRules.State.CLEAR && arm.isFile && arm.delete()
}
