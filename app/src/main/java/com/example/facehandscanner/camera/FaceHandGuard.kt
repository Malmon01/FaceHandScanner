package com.example.facehandscanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.tasks.vision.core.RunningMode

/** Face-mode-owned instance, never CameraCore.handDetectionCore or the hand scanner's detector. */
internal class FaceHandGuard(context: Context,private val photo: Boolean=false): AutoCloseable {
    // LIVE_ENABLED: preview hand pass is off (device 2026-11-02: 0.3-1 s per frame kept the hold
    // resetting on stale hand results). The captured JPEG is still checked before saving.
    companion object { const val ENABLED=true; const val LIVE_ENABLED=false }
    private val app=context.applicationContext
    private var detector: HandDetector?=null
    private var closed=false
    private var lastLogAt=0L
    private var lastReason=""
    fun prepare() {
        check(!closed)
        if (detector != null) return
        val created = HandDetector(app, 2, if (photo) RunningMode.IMAGE else RunningMode.VIDEO)
        try {
            check(created.initialize())
            detector = created
        } catch (error: Throwable) {
            created.close()
            throw error
        }
    }

    fun live(proxy: com.example.facehandscanner.core.CameraFrame,sequence: Long,imageAtMs: Long): FaceHandScan {
        val begin=SystemClock.elapsedRealtimeNanos()
        var raw: Bitmap?=null;var upright: Bitmap?=null
        return try {
            raw=proxy.toBitmap()
            check(raw.width==proxy.width && raw.height==proxy.height) { "Unexpected cropped camera bitmap" }
            val rotation=proxy.rotationDegrees
            upright=if(rotation==0) raw else Bitmap.createBitmap(raw,0,0,raw.width,raw.height,
                Matrix().apply { setRotate(rotation.toFloat()) },true)
            val preparedAt=SystemClock.elapsedRealtimeNanos()
            scan(checkNotNull(upright),sequence,imageAtMs,null,(preparedAt-begin)/1_000_000.0)
        } catch(cancelled: java.util.concurrent.CancellationException) { throw cancelled }
        catch(_: Exception) { unavailable(sequence,imageAtMs,proxy.width,proxy.height,"hand_input_error") }
        catch(_: OutOfMemoryError) { unavailable(sequence,imageAtMs,proxy.width,proxy.height,"hand_input_memory_error") }
        finally { listOfNotNull(upright,raw).distinct().forEach { if(!it.isRecycled) it.recycle() } }
    }
    fun scan(bitmap: Bitmap,sequence: Long,imageAtMs: Long,trace: FacePoseCaptureTrace?=null,
             inputMs: Double=0.0): FaceHandScan {
        val begin=SystemClock.elapsedRealtimeNanos()
        var loadMs=0.0;var modelMs=0.0;var copyMs=0.0
        val result=try {
            check(!closed)
            if (detector == null) {
                val loadAt=SystemClock.elapsedRealtimeNanos()
                try { prepare() }
                finally { loadMs=(SystemClock.elapsedRealtimeNanos()-loadAt)/1_000_000.0 }
            }
            val checker = checkNotNull(detector)
            val found=checker.detect(bitmap,maxLongEdge=if(photo) 960 else 640,stage=if(photo) "face_jpeg" else "face_preview",
                timing={ copyMs=it.inputCopyMs;modelMs=it.modelMs })
                ?: return unavailable(sequence,imageAtMs,bitmap.width,bitmap.height,"hand_detector_unavailable")
            FaceHandScan(sequence,imageAtMs,bitmap.width,bitmap.height,FaceHandScanStatus.AVAILABLE,
                found.landmarks().map { hand -> hand.map { FaceHandPoint(it.x().toDouble(),it.y().toDouble()) } },"completed")
        } catch(cancelled: java.util.concurrent.CancellationException) { throw cancelled }
        catch(_: Exception) { unavailable(sequence,imageAtMs,bitmap.width,bitmap.height,"hand_inference_error") }
        catch(_: LinkageError) { unavailable(sequence,imageAtMs,bitmap.width,bitmap.height,"hand_native_error") }
        catch(_: OutOfMemoryError) { unavailable(sequence,imageAtMs,bitmap.width,bitmap.height,"hand_memory_error") }
        val totalMs=(SystemClock.elapsedRealtimeNanos()-begin)/1_000_000.0+inputMs
        val fields="frame=$sequence imageAtMs=$imageAtMs result=${result.status} reason=${result.reason} hands=${result.hands.size} " +
            "inputMs=$inputMs loadMs=$loadMs copyResizeMs=$copyMs inferenceMs=$modelMs totalMs=$totalMs " +
            "upright=${bitmap.width}x${bitmap.height} mirrorApplied=false queue=single_frame additive=false"
        if(photo) trace?.event("hand_jpeg") { fields }
        else {
            val now=SystemClock.elapsedRealtime()
            if(result.reason!=lastReason||now-lastLogAt>=1000) {
                lastLogAt=now;lastReason=result.reason
                Log.i("FacePoseCapture","stage=hand_preview $fields")
            }
        }
        return result
    }
    private fun unavailable(seq: Long,time: Long,w: Int,h: Int,why: String)=
        FaceHandScan(seq,time,w,h,FaceHandScanStatus.UNAVAILABLE,emptyList(),why)
    fun release() { detector?.close(); detector=null }
    override fun close() { if(!closed) { closed=true;release() } }
}
