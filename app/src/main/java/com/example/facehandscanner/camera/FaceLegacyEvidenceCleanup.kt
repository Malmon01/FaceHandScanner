package com.example.facehandscanner.camera

import java.io.File

/** Removal only. Never creates evidence; never traverses accepted captures or hand data. */
internal object FaceLegacyEvidenceCleanup {
    fun remove(files: File, noBackup: File): Boolean {
        var complete = true
        for ((base, name) in listOf(files to "face_diagnostics", files to "face-diagnostics.enabled", noBackup to "face_evidence")) {
            val removed = runCatching {
                val root = base.canonicalFile
                val target = File(root,name)
                // Do not follow a redirected root outside the explicitly named private directory.
                target.canonicalFile.parentFile == root && (!target.exists() || target.deleteRecursively())
            }.getOrDefault(false)
            complete = complete && removed
        }
        return complete
    }
}
