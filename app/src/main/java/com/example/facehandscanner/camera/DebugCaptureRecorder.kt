package com.example.facehandscanner.camera

import android.content.Context
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.example.facehandscanner.BuildConfig
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit

// 2026-12-01: TEST BUILDS ONLY capture log and context sidecars.
internal object DebugCaptureRecorder {
    private val executor by lazy { Executors.newSingleThreadExecutor { task ->
        Thread(task, "debug-capture-recorder").apply { isDaemon = true }
    } }

    @Volatile var startedWallMs = 0L
    @Volatile var startedKind = ""
    @Volatile var startedLens = ""

    fun markStart(kind: String, lens: String) {
        if (!BuildConfig.DEBUG) return
        try {
            startedWallMs = System.currentTimeMillis()
            startedKind = kind
            startedLens = lens
            Log.i("DebugCapture", "event=start kind=$kind lens=$lens")
        } catch (error: Exception) {
            Log.w("DebugCapture", "Could not mark capture start", error)
        }
    }

    fun writeSidecars(
        context: Context,
        dir: File,
        baseName: String,
        kind: String,
        lens: String?,
        rotation: Int,
        decision: String,
        message: String?,
        startWallMsOverride: Long
    ) {
        if (!BuildConfig.DEBUG) return
        try {
            val keptWallMs = System.currentTimeMillis()
            val startWallMs = startWallMsOverride.takeIf { it != 0L }?.minus(1000L) ?: (keptWallMs - 30_000L)
            val startSeconds = startWallMs / 1000L
            val startMillis = startWallMs % 1000L
            val command = listOf(
                "logcat", "-d", "-v", "threadtime", "--pid=${Process.myPid()}",
                "-T", "$startSeconds.${startMillis.toString().padStart(3, '0')}"
            )
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            val collectedLines = AtomicReference<List<String>?>(null)
            val reader = Thread {
                val readerLines = ArrayList<String>(1024)
                try {
                    process.inputStream.bufferedReader().useLines { sequence ->
                        sequence.take(20_000).forEach { readerLines.add(it) }
                    }
                } catch (error: Exception) {
                    Log.w("DebugCapture", "Could not read capture logcat", error)
                } finally {
                    collectedLines.set(readerLines.toList())
                }
            }
            reader.start()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
            reader.join(2_000L)
            if (reader.isAlive) {
                process.destroyForcibly()
                reader.interrupt()
                reader.join(2_000L)
            }
            val lines = if (!reader.isAlive) collectedLines.get().orEmpty() else emptyList()
            File(dir, "$baseName.log.txt").writeText(lines.joinToString(separator = "\n", postfix = if (lines.isEmpty()) "" else "\n"))

            fun jsonFloat(value: Float): Any = if (value.isNaN() || value.isInfinite()) JSONObject.NULL else value.toDouble()
            val gravity = JSONObject()
                .put("x", jsonFloat(DebugGravity.x))
                .put("y", jsonFloat(DebugGravity.y))
                .put("z", jsonFloat(DebugGravity.z))
                .put("ageMs", if (DebugGravity.atMs == 0L) JSONObject.NULL else SystemClock.elapsedRealtime() - DebugGravity.atMs)
            val json = JSONObject()
                .put("schema", "capture_v1")
                .put("kind", kind)
                .put("lens", lens ?: JSONObject.NULL)
                .put("rotation", rotation)
                .put("decision", decision)
                .put("message", message ?: JSONObject.NULL)
                .put("startedWallMs", startWallMsOverride)
                .put("keptWallMs", keptWallMs)
                .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("sdk", Build.VERSION.SDK_INT)
                .put("appVersion", BuildConfig.VERSION_NAME)
                .put("buildType", BuildConfig.BUILD_TYPE)
                .put("gravity", gravity)
                .put("logLines", lines.size)
            File(dir, "$baseName.json").writeText(json.toString(2))
        } catch (error: Exception) {
            Log.w("DebugCapture", "Could not write capture sidecars", error)
        }
    }

    fun recordAsync(
        context: Context,
        dir: File,
        baseName: String,
        kind: String,
        lens: String?,
        rotation: Int,
        decision: String,
        message: String?,
        maxJpgs: Int
    ) {
        if (!BuildConfig.DEBUG) return
        val startWallMs = startedWallMs
        runCatching {
            executor.execute {
                writeSidecars(context, dir, baseName, kind, lens, rotation, decision, message, startWallMs)
                prune(dir, maxJpgs)
            }
        }.onFailure { error ->
            Log.w("DebugCapture", "Could not queue capture sidecars", error)
        }
    }

    fun prune(dir: File, maxJpgs: Int) {
        if (!BuildConfig.DEBUG) return
        try {
            dir.listFiles { file -> file.name.endsWith(".jpg") }
                ?.sortedByDescending { it.name }
                ?.drop(maxJpgs)
                ?.forEach { old ->
                    old.delete()
                    val baseName = old.name.removeSuffix(".jpg")
                    File(dir, "$baseName.txt").delete()
                    File(dir, "$baseName.log.txt").delete()
                    File(dir, "$baseName.json").delete()
                }
        } catch (error: Exception) {
            Log.w("DebugCapture", "Could not prune capture files", error)
        }
    }
}
