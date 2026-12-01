package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Eye-region sharpness study for archived face photos. Added 2026-11-30. */
@RunWith(AndroidJUnit4::class)
class FaceSharpnessStudyDeviceTest {
    private data class Metrics(val lapVar: Double, val lapNorm: Double, val edgeNorm: Double, val fineMid: Double)

    @Test fun measureArchivedFaceEyeSharpness() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val inputs = listOf("face_rejected", "face_debug_saved", "head_cover_cases").flatMap { folder ->
            val extensions = if (folder == "head_cover_cases") setOf("jpg", "png") else setOf("jpg")
            File(context.filesDir, folder).listFiles().orEmpty()
                .filter { it.isFile && it.extension.lowercase(Locale.ROOT) in extensions }
                .sortedBy { it.name }.map { folder to it }
        }
        val header = buildList {
            addAll(listOf("file", "folder", "rotation", "width", "height", "status", "eyeDist", "faceW"))
            for (grid in listOf("A", "B")) for (metric in listOf("lapVar", "lapNorm", "edgeNorm", "fineMid"))
                for (agg in listOf("mean", "min")) add("${grid}_${metric}_$agg")
            add("error")
        }
        val output = File(context.filesDir, "face_sharpness_study.csv")
        val shadow = FaceMeshShadow(context.applicationContext)
        try {
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.appendLine(header.joinToString(","))
                var rowCount = 0
                for ((folder, photo) in inputs) {
                    val rotation = if (folder == "head_cover_cases") 0 else
                        Regex("_rot(-?\\d+)", RegexOption.IGNORE_CASE).find(photo.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    var raw: Bitmap? = null
                    var upright: Bitmap? = null
                    var bitmap: Bitmap? = null
                    var width = "na"; var height = "na"; var faceW = "na"; var eyeDist = "na"
                    var status = "error"; var error = ""
                    val values = Array(2) { Array(4) { mutableListOf<Double>() } }
                    try {
                        raw = checkNotNull(BitmapFactory.decodeFile(photo.absolutePath)) { "decodeFile returned null" }
                        upright = if (rotation == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height,
                            Matrix().apply { postRotate(rotation.toFloat()) }, true)
                        bitmap = if (upright.config == Bitmap.Config.ARGB_8888) upright
                        else checkNotNull(upright.copy(Bitmap.Config.ARGB_8888, false)) { "ARGB_8888 conversion failed" }
                        width = bitmap.width.toString(); height = bitmap.height.toString()
                        val observation = shadow.observe(bitmap, null, null)
                        val first = observation?.firstEye
                        val second = observation?.secondEye
                        val box = observation?.faceBoxes?.singleOrNull()
                        if (first == null || second == null) status = "no_eyes"
                        else {
                            val d = hypot((second.x - first.x).toDouble(), (second.y - first.y).toDouble())
                            eyeDist = fmt(d)
                            faceW = box?.let { fmt((it.right - it.left).toDouble()) } ?: "na"
                            val sampler = EyeSampler(bitmap)
                            val side = .6 * d
                            val eyes = listOf(first, second)
                            for (eye in eyes) {
                                val a = sampler.metrics(eye.x.toDouble(), eye.y.toDouble(), side, 128)
                                val nativeSide = side.roundToInt().coerceIn(32, 512)
                                val b = sampler.metrics(eye.x.toDouble(), eye.y.toDouble(), nativeSide.toDouble(), nativeSide)
                                listOf(a, b).forEachIndexed { grid, m ->
                                    values[grid][0] += m.lapVar
                                    values[grid][1] += m.lapNorm
                                    values[grid][2] += m.edgeNorm
                                    values[grid][3] += m.fineMid
                                }
                            }
                            status = "ok"
                        }
                    } catch (t: Throwable) {
                        status = "error"
                        error = "${t.javaClass.simpleName}: ${t.message.orEmpty()}"
                    }
                    val row = mutableListOf(photo.name, folder, rotation.toString(), width, height, status, eyeDist, faceW)
                    for (grid in 0..1) for (metric in 0..3) {
                        val samples = values[grid][metric]
                        row += if (samples.isEmpty()) "na" else fmt(samples.average())
                        row += if (samples.isEmpty()) "na" else fmt(samples.minOrNull()!!)
                    }
                    row += error
                    writer.appendLine(row.joinToString(",") { csv(it) })
                    writer.flush()
                    rowCount++
                    val edgeMin = row[8 + 2 * 2 + 1]
                    Log.i("FaceSharpnessStudy", "file=${photo.name} status=$status A_edgeNorm_min=$edgeMin")
                    listOfNotNull(bitmap, upright, raw).distinct().forEach { it.recycle() }
                }
                assertEquals(inputs.size, rowCount)
            }
        } finally {
            shadow.close()
        }
    }

    private class EyeSampler(private val bitmap: Bitmap) {
        private val pixels = IntArray(bitmap.width * bitmap.height).also {
            bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        }

        private fun luma(x: Int, y: Int): Double {
            val p = pixels[y.coerceIn(0, bitmap.height - 1) * bitmap.width + x.coerceIn(0, bitmap.width - 1)]
            return .299 * ((p ushr 16) and 255) + .587 * ((p ushr 8) and 255) + .114 * (p and 255)
        }

        private fun sample(x: Double, y: Double): Double {
            val xx = x.coerceIn(0.0, (bitmap.width - 1).toDouble())
            val yy = y.coerceIn(0.0, (bitmap.height - 1).toDouble())
            val x0 = floor(xx).toInt(); val y0 = floor(yy).toInt()
            val fx = xx - x0; val fy = yy - y0
            val top = luma(x0, y0) * (1 - fx) + luma(x0 + 1, y0) * fx
            val bottom = luma(x0, y0 + 1) * (1 - fx) + luma(x0 + 1, y0 + 1) * fx
            return top * (1 - fy) + bottom * fy
        }

        fun metrics(cx: Double, cy: Double, side: Double, n: Int): Metrics {
            require(side.isFinite() && side > 0.0) { "invalid eye ROI side=$side" }
            val image = DoubleArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                val px = cx + ((x + .5) / n - .5) * side
                val py = cy + ((y + .5) / n - .5) * side
                image[y * n + x] = sample(px, py)
            }
            val box3 = box(image, n, 3); val box7 = box(image, n, 7)
            var count = 0; var sum = 0.0; var sq = 0.0; var lapSum = 0.0; var lapSq = 0.0
            var fineSum = 0.0; var fineSq = 0.0; var midSum = 0.0; var midSq = 0.0
            val gradients = ArrayList<Double>((n - 6) * (n - 6))
            val interiorLuma = ArrayList<Double>((n - 6) * (n - 6))
            for (y in 3 until n - 3) for (x in 3 until n - 3) {
                val i = y * n + x; val v = image[i]
                val lap = image[i - 1] + image[i + 1] + image[i - n] + image[i + n] - 4 * v
                val gx = (image[i - n - 1] + 2 * image[i - 1] + image[i + n - 1] -
                    image[i - n + 1] - 2 * image[i + 1] - image[i + n + 1]) / 8.0
                val gy = (image[i - n - 1] + 2 * image[i - n] + image[i - n + 1] -
                    image[i + n - 1] - 2 * image[i + n] - image[i + n + 1]) / 8.0
                val high = v - box3[i]; val mid = box3[i] - box7[i]
                sum += v; sq += v * v; lapSum += lap; lapSq += lap * lap
                fineSum += high; fineSq += high * high; midSum += mid; midSq += mid * mid
                gradients += sqrt(gx * gx + gy * gy)
                interiorLuma += v
                count++
            }
            val mean = sum / count; val variance = (sq / count - mean * mean).coerceAtLeast(0.0)
            val lapMean = lapSum / count
            val lapVar = (lapSq / count - lapMean * lapMean).coerceAtLeast(0.0)
            val fineMean = fineSum / count; val midMean = midSum / count
            val fineVar = (fineSq / count - fineMean * fineMean).coerceAtLeast(0.0)
            val midVar = (midSq / count - midMean * midMean).coerceAtLeast(0.0)
            val sorted = interiorLuma.sorted()
            val range = percentile(sorted, .95) - percentile(sorted, .05)
            return Metrics(lapVar, lapVar / maxOf(variance, 1.0),
                percentile(gradients.sorted(), .95) / maxOf(range, 1.0), fineVar / maxOf(midVar, 1e-6))
        }

        private fun box(src: DoubleArray, n: Int, size: Int): DoubleArray {
            val radius = size / 2; val result = DoubleArray(src.size)
            for (y in 0 until n) for (x in 0 until n) {
                var total = 0.0
                for (dy in -radius..radius) for (dx in -radius..radius)
                    total += src[(y + dy).coerceIn(0, n - 1) * n + (x + dx).coerceIn(0, n - 1)]
                result[y * n + x] = total / (size * size)
            }
            return result
        }

        private fun percentile(sorted: List<Double>, p: Double): Double =
            sorted[(ceil(p * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)]
    }

    private fun fmt(value: Double) = String.format(Locale.US, "%.4f", value)
    private fun csv(value: String) = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
        "\"${value.replace("\"", "\"\"")}\"" else value
}
