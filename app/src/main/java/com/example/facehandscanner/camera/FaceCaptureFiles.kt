package com.example.facehandscanner.camera

import java.io.File
import java.util.UUID
import java.util.concurrent.CancellationException

internal class FaceSavePermit {
    private var active = true
    @Synchronized fun isActive() = active
    @Synchronized fun cancel() { active = false }
    @Synchronized fun commit(action: () -> Boolean): Boolean = active && action()
    fun requireActive() { if (!isActive()) throw CancellationException("Capture cancelled") }
}

internal data class FaceStoredFiles(val directory: File) {
    val face get() = File(directory,"face.png")
    fun delete() { directory.deleteRecursively() }
}

/** Called only after quality passes. A complete set appears via one directory rename. */
internal object FaceCaptureFiles {
    fun commit(root: File, permit: FaceSavePermit, trace: FacePoseCaptureTrace? = null, write: (name: String, file: File) -> Unit): FaceStoredFiles {
        permit.requireActive()
        trace.timed("file.ensure_root") { check(root.isDirectory || root.mkdirs()) }
        val id = UUID.randomUUID().toString()
        val staging = File(root,".staging/$id")
        val target = File(root,"face_$id")
        val result = FaceStoredFiles(target)
        var committed = false
        try {
            trace.timed("file.create_staging") { check(staging.mkdirs()) }
            for (name in listOf("face.png")) {
                permit.requireActive()
                val file = File(staging,name); trace.timed("file.write_inclusive","pass=1") { write(name,file) }
                check(file.isFile && file.length()>0) { "Incomplete photo file" }
            }
            if (!trace.timed("file.commit_rename") { permit.commit { staging.renameTo(target) } }) throw CancellationException("Capture cancelled before save")
            committed = true
            return result
        } finally {
            if (!committed) staging.deleteRecursively()
        }
    }
}
