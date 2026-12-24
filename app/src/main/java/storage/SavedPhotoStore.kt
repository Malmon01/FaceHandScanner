package com.example.facehandscanner.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files

/** 2026-12-24 (user approved): lists saved faces and deletes saved photos. Works only inside the two photo folders. */
internal class SavedPhotoStore(filesDir: File) {
    data class SavedFacePhoto(val directory: File, val file: File, val savedAtMs: Long)

    private val faceRoot = File(filesDir, "face_captures")
    private val handRoot = File(filesDir, "hand_captures")

    fun faces(): List<SavedFacePhoto> {
        if (!faceRoot.exists()) return emptyList()
        val children = faceRoot.listFiles() ?: throw IOException("Cannot list saved faces")
        return children
            .filter { it.name.startsWith(FACE_PREFIX) && it.isDirectory }
            .mapNotNull { directory ->
                val file = File(directory, "face.png")
                if (file.isFile && file.length() > 0) SavedFacePhoto(directory, file, file.lastModified()) else null
            }
            .sortedByDescending { it.savedAtMs }
    }

    fun deleteFace(photo: SavedFacePhoto): Boolean {
        val directory = photo.directory
        if (!directory.name.startsWith(FACE_PREFIX)) return false
        if (directory.absoluteFile.parentFile?.canonicalFile != faceRoot.canonicalFile) return false
        return deleteTree(directory)
    }

    fun hasAnyFile(): Boolean = listOf(faceRoot, handRoot).any(::holdsFile)

    /** Clears both folders, including files the lists cannot read. Keeps going after a failure. */
    fun deleteAll(): Boolean {
        var complete = true
        for (root in listOf(faceRoot, handRoot)) {
            if (!root.exists()) continue
            val children = root.listFiles()
            if (children == null) { complete = false; continue }
            for (child in children) if (!deleteTree(child)) complete = false
        }
        return complete
    }

    private fun holdsFile(file: File): Boolean = when {
        Files.isSymbolicLink(file.toPath()) -> true
        file.isDirectory -> file.listFiles()?.any(::holdsFile) ?: false
        else -> file.isFile
    }

    /** A symbolic link is removed itself; its target is never entered. */
    private fun deleteTree(file: File): Boolean {
        val link = Files.isSymbolicLink(file.toPath())
        if (!link && file.isDirectory) file.listFiles()?.forEach { deleteTree(it) }
        return try {
            Files.deleteIfExists(file.toPath())
            true
        } catch (_: IOException) {
            false
        }
    }

    private companion object { const val FACE_PREFIX = "face_" }
}
