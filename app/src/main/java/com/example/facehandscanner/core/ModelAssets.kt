package com.example.facehandscanner.core

import android.content.res.AssetManager
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest

/**
 * Model bytes for ONNX Runtime without a Java-heap copy. ONNX assets are stored uncompressed in the APK
 * (see `androidResources.noCompress`), so they map straight from the installed file; the kernel can drop
 * those pages under pressure instead of the process holding a 50 MB byte array during session creation.
 */
internal object ModelAssets {
    fun map(assets: AssetManager, path: String): ByteBuffer =
        runCatching {
            assets.openFd(path).use { fd ->
                FileInputStream(fd.fileDescriptor).use { stream ->
                    stream.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }
        }.getOrElse {
            // A compressed asset cannot be mapped; keep loading it, off the Java heap.
            val bytes = assets.open(path).use { it.readBytes() }
            ByteBuffer.allocateDirect(bytes.size).put(bytes).apply { flip() }
        }

    fun sha256(buffer: ByteBuffer): String =
        MessageDigest.getInstance("SHA-256").apply { update(buffer.duplicate()) }.digest()
            .joinToString("") { "%02x".format(it.toInt() and 255) }
}
