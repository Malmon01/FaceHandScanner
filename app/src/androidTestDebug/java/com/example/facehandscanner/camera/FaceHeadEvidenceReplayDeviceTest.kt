package com.example.facehandscanner.camera

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.ModelAssets
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.nio.channels.FileChannel

/**
 * Replays the armed evidence JPEG (cache/face_eye_evidence/latest) with the bundled FP16 models and with the
 * FP32 originals placed in cache/fp32_models, so a head-cover result can be attributed to the conversion or not.
 * Writes files/face_audit_tests/head-replay.json. Never saves a usable photo.
 */
@RunWith(AndroidJUnit4::class)
class FaceHeadEvidenceReplayDeviceTest {
    private val fp32Checksums = mapOf(
        "hhc_is_l_48x48.onnx" to "6c76c0e8d88dd8c6e5671992e850a2ebb3c5a374edf211d4fea31a39f7f2a825",
        "mwc_l_48x48.onnx" to "bf0eba5e50c7196fb25b5a61c76d2f62354f0b216050739066bc07ab4b50ee6e",
        "face_attrib_net.onnx" to "1bf7c6453bec2fb28e0830f3a76dceb9ffd020124f87b28da5355940a7bc6e48",
        "face_hat_parsing.onnx" to "c6c062ded71380a6e4b546ed69940c48e79a553f60f5f43c11c007b049ba2eb8"
    )

    @Test fun replayRecordedHeadCoverWithFp16AndFp32() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val latest = File(target.cacheDir, "face_eye_evidence/latest")
        val jpeg = File(latest, "capture.jpg")
        assumeTrue("No recorded evidence JPEG", jpeg.isFile)
        val meta = JSONObject(File(latest, "result.json").readText())
        val fp32Dir = File(target.cacheDir, "fp32_models")
        check(fp32Checksums.keys.all { File(fp32Dir, it).isFile }) { "Push the FP32 models into ${fp32Dir.path}" }
        val v = meta.getJSONArray("viewport")
        // verifyAndCommit consumes the JPEG bytes, so each variant reads its own copy.
        fun captured() = FaceCapturedJpeg(jpeg.readBytes(), meta.getInt("cameraWidth"), meta.getInt("cameraHeight"),
            meta.getInt("rotationApplied"), FacePixelRegion(v.getInt(0), v.getInt(1), v.getInt(2), v.getInt(3)))
        val report = JSONObject().put("captureId", meta.optString("captureId"))
            .put("inputSha256", meta.optString("inputSha256")).put("recordedRejection", meta.optString("rejectionCode"))
        val keep = Regex("stage=(jpeg_sharpness|parser_hat|parser_hat_layout|head_cover_wording|glasses_confirm|eye_gate|jpeg_check|final) ")
        for (variant in listOf("fp16", "fp32")) {
            val loader: (String) -> java.nio.ByteBuffer = { path ->
                val local = File(fp32Dir, path.substringAfterLast('/'))
                if (variant == "fp32" && local.isFile) FileInputStream(local).use {
                    it.channel.map(FileChannel.MapMode.READ_ONLY, 0, local.length())
                } else ModelAssets.map(target.assets, path)
            }
            val lines = mutableListOf<String>()
            val trace = FacePoseCaptureTrace.create(true, 0L) { lines += it }
            var outcome = "saved"
            var message = ""
            FaceCaptureProcessor().use { processor ->
                FaceAccessoryClassifier(loadAsset = loader, segmentContext = target,
                    checksumOverrides = if (variant == "fp32") fp32Checksums else emptyMap()).use { classifier ->
                    processor.prepare()
                    check(classifier.prepare())
                    var saved: SavedFaceCapture? = null
                    try {
                        saved = processor.verifyAndCommit(target, captured().copy(receivedAtMs = System.currentTimeMillis()),
                            classifier, FaceSavePermit(), trace)
                    } catch (rejected: FacePhotoRejected) {
                        outcome = "rejected"; message = rejected.message ?: ""
                    } finally { saved?.delete() }
                }
            }
            report.put(variant, JSONObject().put("outcome", outcome).put("message", message)
                .put("trace", JSONArray(lines.filter { keep.containsMatchIn(it) })))
        }
        val output = File(target.filesDir, "face_audit_tests").apply { check(isDirectory || mkdirs()) }
        File(output, "head-replay.json").writeText(report.toString(2))
    }
}
