package com.example.facehandscanner.camera

import java.io.File
import java.security.MessageDigest

/** One explicitly armed diagnostic JPEG, separate from accepted captures. No bitmap copies. */
internal object FaceEyeEvidenceStore {
    const val DIRECTORY="face_eye_evidence"
    const val MAX_JPEG_BYTES=24*1024*1024
    const val ARM_TTL_MS=30*60*1000L

    @Synchronized fun record(cache: File, bytes: ByteArray, eligible: Boolean,
                             directory: String=DIRECTORY,metadata: (String)->String): Boolean {
        require(directory in setOf(DIRECTORY,"face_hand_evidence"))
        val base=File(cache,directory)
        if(base.canonicalFile.parentFile!=cache.canonicalFile) return false
        val arm=File(base,"arm")
        if(!eligible || !arm.isFile || arm.canonicalFile.parentFile!=base.canonicalFile) return false
        val age=System.currentTimeMillis()-arm.lastModified()
        if(age !in 0..ARM_TTL_MS) { arm.delete();return false }
        if(bytes.size !in 2..MAX_JPEG_BYTES || bytes[0].toInt() and 255!=255 || bytes[1].toInt() and 255!=216) return false
        // Consume before attempting IO: failures cannot accidentally enable persistent recording.
        if(!arm.delete()) return false
        val latest=File(base,"latest")
        check(latest.canonicalFile.parentFile==base.canonicalFile)
        check(latest.isDirectory || latest.mkdirs())
        val names=listOf("capture.jpg","result.json","capture.jpg.part","result.json.part")
        val files=names.associateWith { name -> File(latest,name).also {
            check(it.canonicalFile.parentFile==latest.canonicalFile)
        } }
        // Only the fixed previous diagnostic pair is replaced; never traverse accepted photos.
        files.values.forEach { check(!it.exists() || it.delete()) }
        try {
            val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            checkNotNull(files["capture.jpg.part"]).writeBytes(bytes)
            checkNotNull(files["result.json.part"]).writeText(metadata(sha))
            check(checkNotNull(files["capture.jpg.part"]).renameTo(checkNotNull(files["capture.jpg"])))
            check(checkNotNull(files["result.json.part"]).renameTo(checkNotNull(files["result.json"])))
            return true
        } catch(error: Throwable) {
            // A complete pair exists only when result.json has been published last.
            files.values.forEach { runCatching { it.delete() } }
            throw error
        }
    }
}
