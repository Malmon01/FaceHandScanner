package com.example.facehandscanner.core

import com.example.facehandscanner.BuildConfig
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/** 2026-12-24 (user approved): when consent was given and for which policy version. Kept only on this phone. */
internal class ConsentStore(filesDir: File, private val version: Int) {
    private val file = File(filesDir, "consent.properties")

    /** Null unless a readable record for this policy version exists. */
    fun givenAt(): Long? = runCatching {
        val properties = Properties()
        file.inputStream().use(properties::load)
        val savedVersion = properties.getProperty("version")?.toIntOrNull()
        properties.getProperty("givenAt")?.toLongOrNull()?.takeIf { savedVersion == version && it > 0 }
    }.getOrNull()

    fun give(nowMs: Long): Boolean = try {
        val temp = File(file.parentFile, "${file.name}.${System.nanoTime()}.tmp")
        try {
            val properties = Properties().apply { setProperty("version", version.toString()); setProperty("givenAt", nowMs.toString()) }
            temp.outputStream().use { properties.store(it, null) }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            givenAt() == nowMs
        } finally { if (temp.exists()) temp.delete() }
    } catch (_: Exception) { false }

    fun withdraw(): Boolean = try { if (file.exists()) file.delete(); !file.exists() } catch (_: Exception) { false }
}

internal object ConsentGate {
    /** Blank policy fields must be filled before Release turns this on. */
    val ENABLED = BuildConfig.DEBUG
}
