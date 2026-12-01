package com.example.facehandscanner.camera

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Diagnostic replay (2026-11-13): licensed head-cover photos pushed to files/head_cover_cases/ run through the
 * production pre-save pipeline. Records each outcome and the parser measurements; asserts nothing yet.
 * Photos and their licences: build/head-cover-20261113/candidates/LICENSES.md (never bundled in the app).
 */
class FaceHeadCoverReplayDeviceTest {
    @Test fun replayHeadCoverPhotos() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(target.filesDir, "head_cover_cases")
        val photos = dir.listFiles { f -> f.name.endsWith(".jpg") || f.name.endsWith(".png") }?.sortedBy { it.name } ?: emptyList()
        assumeTrue("push photos to files/head_cover_cases first", photos.isNotEmpty())
        val keep = Regex("work=(segment[.]inference|segment[.]inclusive|segment[.]session_create|head[.]inference|attributes[.]inference|accessory_check_inclusive) |stage=(mediapipe_face_shadow|attrib_box_compare|eye_attributes|box_source|head_box|photo_box_compare|face_count|eye_open_source|mediapipe_eye_study|eye_mlkit|eye_decision|eye_corroboration|eye_geometry|pose_source|hair_lid|eye_exposure|jpeg_light|jpeg_pose|head_box|segment_measure|hat_scalar|eye_parser_summary|eye_parser|parser_hat|hair_cover|face_visibility|eye_gate|crop_size|jpeg_sharpness|lens_reflection_decision|memory|final) ")
        val results = JSONArray()
        FaceCaptureProcessor().use { processor ->
            FaceAccessoryClassifier(parserThreads = com.example.facehandscanner.BuildConfig.FACE_PARSER_THREADS, segmentContext = target) {
                com.example.facehandscanner.core.ModelAssets.map(target.assets, it)
            }.use { classifier ->
                processor.prepare()
                check(classifier.prepare())
                for (photo in photos) {
                    val bytes = photo.readBytes()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val lines = mutableListOf<String>()
                    val trace = FacePoseCaptureTrace.create(true, results.length().toLong()) { lines += it }
                    val started = SystemClock.elapsedRealtime()
                    var saved: SavedFaceCapture? = null
                    var outcome = "saved"; var message = ""
                    try {
                        saved = processor.verifyAndCommit(target, FaceCapturedJpeg(bytes, bounds.outWidth, bounds.outHeight, 0,
                            FacePixelRegion(0, 0, bounds.outWidth, bounds.outHeight), receivedAtMs = started),
                            classifier, FaceSavePermit(), trace)
                    } catch (rejected: FacePhotoRejected) {
                        outcome = "rejected"; message = rejected.message ?: ""
                    } catch (error: Exception) {
                        outcome = "error"; message = "${error.javaClass.simpleName}: ${error.message}"
                    } finally { saved?.delete() }
                    results.put(JSONObject().put("photo", photo.name).put("size", "${bounds.outWidth}x${bounds.outHeight}")
                        .put("outcome", outcome).put("message", message)
                        .put("durationMs", SystemClock.elapsedRealtime() - started)
                        .put("trace", JSONArray(lines.filter { keep.containsMatchIn(it) }
                            .map { it.replace(Regex("capture=\\S+ token=\\d+ "), "") })))
                    File(dir, "latest.json").writeText(JSONObject().put("cases", results).toString(2))
                }
            }
        }
    }
}
