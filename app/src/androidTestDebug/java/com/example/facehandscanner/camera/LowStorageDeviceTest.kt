package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import com.example.facehandscanner.core.ModelAssets
import com.example.facehandscanner.core.StorageFull
import com.example.facehandscanner.storage.HandImageStore
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 2026-12-23, measurement only: runs the real face and palm save code while /data is full.
 * -e fill none   rehearsal: writes one 1 GB filler (to time it) and never gets near full.
 * -e fill simulate  writes no filler: a test-build switch makes the photo writes fail like a full phone.
 * -e fill full   fills to 2 GB free, then to zero only around the saves; the filler is deleted in finally.
 * WARNING: "full" makes Android delete about 1 GB of OTHER apps' caches (seen on the Tecno, 2026-12-23). Do not run it
 * on a phone in daily use without the owner's OK.
 * Photos: files/head_cover_cases/<-e face name> and files/hand_debug_saved/<-e palm name>. Only files created here
 * are deleted.
 */
class LowStorageDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val filler = File(context.filesDir, "low_storage_filler")
    private fun log(text: String) = Log.i("LowStorage", text)
    private fun free() = context.filesDir.usableSpace
    private fun listing() = listOf("face_captures", "hand_captures").flatMap { d ->
        File(context.filesDir, d).walkTopDown().filter { it.isFile }.map { it.absolutePath }.toList() }.toSet()

    /** Allocates blocks until [leave] bytes are free, or no more can be taken. */
    private fun fillTo(leave: Long, tag: String) {
        filler.mkdirs()
        val began = SystemClock.elapsedRealtime()
        var index = 0; var chunk = 2L shl 30
        while (chunk >= 4096) {
            val want = minOf(chunk, free() - leave)
            if (want < 4096) break
            val file = File(filler, "$tag${index++}")
            val ok = try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE)
                    .use { Os.posix_fallocate(it.fileDescriptor, 0, want) }
                true
            } catch (_: ErrnoException) { file.delete(); false }
            if (!ok) chunk = want / 2
        }
        log("fill tag=$tag freeBytes=${free()} ms=${SystemClock.elapsedRealtime() - began}")
    }

    @Test fun saveWhileFull() {
        val args = InstrumentationRegistry.getArguments()
        val full = args.getString("fill") == "full"
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.executeShellCommand("am start -W -n ${context.packageName}/androidx.activity.ComponentActivity").use {
            java.io.FileInputStream(it.fileDescriptor).use { s -> s.readBytes() } }
        val faceFile = File(context.filesDir, "head_cover_cases/${args.getString("face")}")
        val palmFile = File(context.filesDir, "hand_debug_saved/${args.getString("palm")}")
        val faceBytes = faceFile.readBytes()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(faceBytes, 0, faceBytes.size, bounds)
        filler.deleteRecursively()
        val before = listing()
        val core = HandDetectionCore(context); val analyzer = HandFrameAnalyzer(context, core, onResult = {})
        val processor = FaceCaptureProcessor()
        val classifier = FaceAccessoryClassifier(segmentContext = context) { ModelAssets.map(context.assets, it) }
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            processor.prepare(); check(classifier.prepare())
            val rotation = Regex("_rot(-?\\d+)").find(palmFile.name)?.groupValues?.get(1)?.toFloat() ?: 0f
            val decoded = BitmapFactory.decodeFile(palmFile.absolutePath)
            val palm = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation) }, true)
            val verified = core.worker.submit<HandCaptureVerification> { analyzer.verifyForCapture(palm) }.get(60, TimeUnit.SECONDS)
            log("palm status=${verified.status}")
            val store = HandImageStore(context)

            fun attempt(stage: String) {
                val known = listing()
                var saved: SavedFaceCapture? = null
                val simulated = stage == "simulated"
                fun describe(error: Exception): String {
                    if (simulated) check(StorageFull.causedBy(error, free())) { "not seen as storage full: $error" }
                    return "${error.javaClass.simpleName}: ${error.message}"
                }
                val face = try {
                    saved = processor.verifyAndCommit(context, FaceCapturedJpeg(faceBytes.copyOf(), bounds.outWidth, bounds.outHeight, 0,
                        FacePixelRegion(0, 0, bounds.outWidth, bounds.outHeight), receivedAtMs = SystemClock.elapsedRealtime()),
                        classifier, FaceSavePermit(), null)
                    "saved"
                } catch (error: Exception) { describe(error) }
                log("stage=$stage face=$face freeBytes=${free()} leftover=${if (saved == null) (listing() - known).size else 0}")
                if (simulated) assertEquals("face partial files", known, listing())
                if (simulated) check(saved == null) { "face saved during simulated failure" }
                saved?.delete()
                val palmResult = core.worker.submit<String> {
                    try {
                        store.saveVerifiedCrops(palm, verified.frame, verified.frame.handSides.single(),
                            validateEncodedPair = { HandCaptureStatus.PASSED_HAND_CHECKS }).deleteFiles()
                        "saved"
                    } catch (error: Exception) { describe(error) }
                }.get(60, TimeUnit.SECONDS)
                log("stage=$stage palm=$palmResult freeBytes=${free()} leftover=${(listing() - known).size}")
                if (simulated) { check(palmResult != "saved"); assertEquals("palm partial files", known, listing()) }
            }
            attempt("normal")
            if (args.getString("fill") == "simulate") {
                val switch = File(context.filesDir, "simulate_storage_full.txt")
                try { switch.writeText("1"); attempt("simulated") } finally { switch.delete() }
            } else if (full) {
                fillTo(2L shl 30, "slow")
                fillTo(300L * 1024, "near"); attempt("300KB_free")
                fillTo(0, "zero"); attempt("full")
            } else {
                fillTo(free() - (1L shl 30), "rehearsal"); attempt("rehearsal")
            }
            log("filler removed=${filler.deleteRecursively()} freeBytes=${free()}")
            attempt("after_cleanup")
        } finally {
            filler.deleteRecursively()
            analyzer.close(); core.close(); processor.close(); classifier.close()
        }
        assertEquals("no photo file added or lost", before, listing())
    }
}
