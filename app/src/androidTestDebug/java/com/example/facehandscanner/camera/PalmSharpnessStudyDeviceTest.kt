package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.PointF
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.facehandscanner.core.HandDetectionCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.StringWriter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** On-device palm sharpness measurements for the archived hand photos. Added 2026-11-30. */
@RunWith(AndroidJUnit4::class)
class PalmSharpnessStudyDeviceTest {
    private data class GridMetrics(
        val n: Int, val lapVar: Double, val tenengrad: Double, val meanAbsGrad: Double,
        val std: Double, val lapVarNorm: Double, val tenNorm: Double, val fineMid: Double,
        val directional: List<Double>, val dirMinMax: Double, val dirMinNorm: Double,
        val tileLapP50: Double, val tileLapP75: Double, val tileLapP90: Double,
        val tileLapNormP75: Double, val tileLapNormP90: Double,
        val tileDirMinNormP75: Double, val tileDirMinNormP90: Double
    )

    private data class Quad(val lb: PointF, val rb: PointF, val lt: PointF, val rt: PointF) {
        val width get() = hypot((rb.x - lb.x).toDouble(), (rb.y - lb.y).toDouble())
        val height get() = hypot((lt.x - lb.x).toDouble(), (lt.y - lb.y).toDouble())
        val points get() = listOf(lb, rb, lt, rt)
    }

    @Test fun measureArchivedPalmSharpness() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folders = listOf("hand_rejected", "hand_debug_saved")
        val photos = folders.flatMap { folder ->
            File(context.filesDir, folder).listFiles().orEmpty()
                .filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
                .sortedBy { it.name }.map { folder to it }
        }
        val output = File(context.filesDir, "palm_sharpness_study.csv")
        val core = HandDetectionCore(context)
        var analyzer: HandFrameAnalyzer? = null
        try {
            core.worker.submit { check(core.initialize()) }.get(60, TimeUnit.SECONDS)
            analyzer = HandFrameAnalyzer(context, core, onResult = {})
            val csv = StringWriter()
            val header = buildList {
                addAll(listOf("file", "folder", "lens", "rotation", "width", "height", "status", "points",
                    "palmWidthPx", "quadHeightPx", "prodVar", "prodContrast", "prodDetailContrast", "prodRelative", "prodEnough"))
                for (g in listOf("n96", "n192", "n384", "native"))
                    addAll(listOf("${g}_N", "${g}_lapVar", "${g}_tenengrad", "${g}_meanAbsGrad", "${g}_std",
                        "${g}_lapVarNorm", "${g}_tenNorm", "${g}_fineMid"))
                for (g in listOf("n192", "native")) {
                    addAll(listOf("${g}_dirE0", "${g}_dirE45", "${g}_dirE90", "${g}_dirE135",
                        "${g}_dirMinMax", "${g}_dirMinNorm", "${g}_tileLapP50", "${g}_tileLapP75",
                        "${g}_tileLapP90", "${g}_tileLapNormP75", "${g}_tileLapNormP90",
                        "${g}_tileDirMinNormP75", "${g}_tileDirMinNormP90"))
                }
                for (finger in listOf("idx", "mid", "ring", "lit"))
                    addAll(listOf("edge_${finger}_step", "edge_${finger}_rise", "edge_${finger}_norm", "edge_${finger}_grad"))
                add("error")
            }
            csv.appendLine(header.joinToString(","))
            for ((folder, photo) in photos) {
                var input: Bitmap? = null
                var raw: Bitmap? = null
                var rotated: Bitmap? = null
                var status = "ERROR"
                var pointCount = 0
                var width = ""
                var height = ""
                var palmWidth = ""
                var quadHeight = ""
                val product = MutableList(5) { "" }
                val gridValues = MutableList(4) { List(8) { "" } }
                val directionValues = MutableList(26) { "" }
                val fingerEdgeValues = MutableList(16) { "na" }
                var errorText = ""
                val lens = Regex("_(front|back)_rot").find(photo.name)?.groupValues?.get(1).orEmpty()
                val rotation = Regex("_rot(-?\\d+)\\.jpg$", RegexOption.IGNORE_CASE)
                    .find(photo.name)?.groupValues?.get(1).orEmpty()
                try {
                    raw = checkNotNull(BitmapFactory.decodeFile(photo.path)) { "decodeFile returned null" }
                    val rotationDegrees = rotation.toIntOrNull() ?: 0
                    val upright = if (rotationDegrees == 0) raw else Bitmap.createBitmap(
                        raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotationDegrees.toFloat()) }, true
                    ).also { rotated = it }
                    input = if (upright.config == Bitmap.Config.ARGB_8888) upright
                    else checkNotNull(upright.copy(Bitmap.Config.ARGB_8888, false)) { "ARGB_8888 conversion failed" }
                    width = input.width.toString(); height = input.height.toString()
                    val verification = core.worker.submit(java.util.concurrent.Callable<HandCaptureVerification> { analyzer!!.verifyForCapture(input!!) })
                        .get(120, TimeUnit.SECONDS)
                    status = verification.status.name
                    val points = verification.frame.handPoints.singleOrNull()
                    pointCount = points?.size ?: 0
                    var nativeLap = ""
                    if (points != null && points.size == 21) {
                        PalmDetailQuality.measure(input, points)?.let { m ->
                            product[0] = number(m.laplacianVariance)
                            product[1] = number(m.contrast)
                            product[2] = number(m.detailContrast)
                            product[3] = number(m.relativeDetail)
                            product[4] = PalmDetailQuality.hasEnoughDetail(m).toString()
                        }
                        val q = makeQuad(points)
                        fingerEdgeValues.indices.forEach { fingerEdgeValues[it] = "na" }
                        measureFingerEdges(input, points).forEachIndexed { i, value -> fingerEdgeValues[i] = value }
                        palmWidth = number(hypot((points[5].x - points[17].x).toDouble(), (points[5].y - points[17].y).toDouble()))
                        quadHeight = number(q.height)
                        val sizes = listOf(96, 192, 384, maxOf(96, maxOf(q.width, q.height).roundToInt()).coerceAtMost(768))
                        val sampler = PalmSampler(input, q)
                        for (i in sizes.indices) {
                            val metric = sampler.metrics(sizes[i])
                            gridValues[i] = listOf(metric.n.toString(), number(metric.lapVar), number(metric.tenengrad),
                                number(metric.meanAbsGrad), number(metric.std), number(metric.lapVarNorm),
                                number(metric.tenNorm), number(metric.fineMid))
                            if (i == 1 || i == 3) {
                                val offset = if (i == 1) 0 else 13
                                val added = metric.directional + listOf(metric.dirMinMax, metric.dirMinNorm,
                                    metric.tileLapP50, metric.tileLapP75, metric.tileLapP90,
                                    metric.tileLapNormP75, metric.tileLapNormP90,
                                    metric.tileDirMinNormP75, metric.tileDirMinNormP90)
                                added.forEachIndexed { j, value -> directionValues[offset + j] = number(value) }
                            }
                            if (i == 3) nativeLap = number(metric.lapVar)
                        }
                    }
                    Log.i("PalmSharpnessStudy", "file=${photo.name} status=$status nativeLapVar=$nativeLap")
                } catch (e: Exception) {
                    errorText = e.message ?: e.javaClass.simpleName
                    Log.i("PalmSharpnessStudy", "file=${photo.name} status=$status nativeLapVar= error=$errorText")
                } finally {
                    listOf(input, rotated, raw).filterNotNull().distinct().forEach { if (!it.isRecycled) it.recycle() }
                }
                val cells = mutableListOf(photo.name, folder, lens, rotation, width, height, status, pointCount.toString(),
                    palmWidth, quadHeight)
                cells.addAll(product)
                gridValues.forEach(cells::addAll)
                cells.addAll(directionValues)
                cells.addAll(fingerEdgeValues)
                cells.add(errorText)
                csv.appendLine(cells.joinToString(",") { csvCell(it) })
            }
            output.writeText(csv.toString(), Charsets.UTF_8)
            assertTrue("CSV was not created", output.isFile)
            assertEquals("CSV must contain one data row per photo", photos.size,
                output.readLines(Charsets.UTF_8).size - 1)
        } finally {
            analyzer?.close()
            core.close()
        }
    }

    private fun makeQuad(points: List<PointF>): Quad {
        val wrist = points[0]
        fun toward(p: PointF, t: Float) = PointF(wrist.x + (p.x - wrist.x) * t, wrist.y + (p.y - wrist.y) * t)
        return Quad(toward(points[5], .35f), toward(points[17], .35f),
            toward(points[5], .85f), toward(points[17], .85f))
    }

    /** Contrast-normalized finger-edge profiles added for the sharpness study on 2026-11-30. */
    private fun measureFingerEdges(bitmap: Bitmap, points: List<PointF>): List<String> {
        val step = minOf(bitmap.width, bitmap.height) / 480.0
        val palmWidth = hypot((points[5].x - points[17].x).toDouble(), (points[5].y - points[17].y).toDouble())
        val radius = (palmWidth / step * 0.22).toInt().coerceIn(8, 48)
        val halfSpan = (radius + 4) * step
        val out = mutableListOf<String>()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        fun luma(x: Double, y: Double): Double? {
            if (x < 0.0 || y < 0.0 || x >= bitmap.width - 1.0 || y >= bitmap.height - 1.0) return null
            val ix = floor(x).toInt(); val iy = floor(y).toInt(); val fx = x - ix; val fy = y - iy
            fun gray(px: Int, py: Int): Double {
                val c = pixels[py * bitmap.width + px]
                return .299 * ((c ushr 16) and 255) + .587 * ((c ushr 8) and 255) + .114 * (c and 255)
            }
            val top = gray(ix, iy) * (1 - fx) + gray(ix + 1, iy) * fx
            val bottom = gray(ix, iy + 1) * (1 - fx) + gray(ix + 1, iy + 1) * fx
            return top * (1 - fy) + bottom * fy
        }
        for (pip in listOf(6, 10, 14, 18)) {
            val a = points[pip]; val b = points[pip + 1]
            val dx = (b.x - a.x).toDouble(); val dy = (b.y - a.y).toDouble()
            val length = hypot(dx, dy)
            if (length <= 0.0 || !length.isFinite()) { out.addAll(listOf("na", "na", "na", "na")); continue }
            val alongX = dx / length; val alongY = dy / length
            val crossX = -alongY; val crossY = alongX
            val centerX = (a.x + b.x) * .5; val centerY = (a.y + b.y) * .5
            val offsets = mutableListOf<Double>()
            var offset = -halfSpan
            while (offset <= halfSpan + 1e-9) { offsets.add(offset); offset += 1.0 }
            val profile = DoubleArray(offsets.size)
            var valid = true
            for (i in offsets.indices) {
                var sum = 0.0
                for (s in -5..5) {
                    val value = luma(centerX + crossX * offsets[i] + alongX * s,
                        centerY + crossY * offsets[i] + alongY * s)
                    if (value == null) { valid = false; break }
                    sum += value
                }
                if (!valid) break
                profile[i] = sum / 11.0
            }
            if (!valid || profile.size < 5) { out.addAll(listOf("na", "na", "na", "na")); continue }
            val smooth = DoubleArray(profile.size) { i ->
                (profile[(i - 1).coerceAtLeast(0)] + 2 * profile[i] +
                    profile[(i + 1).coerceAtMost(profile.lastIndex)]) / 4.0
            }
            val gradient = DoubleArray(profile.size)
            for (i in 1 until profile.lastIndex) gradient[i] = abs(smooth[i + 1] - smooth[i - 1]) / 2.0
            val peak = gradient.indices.filter { abs(offsets[it]) >= 3 * step }.maxByOrNull { gradient[it] }
            if (peak == null) { out.addAll(listOf("na", "na", "na", "na")); continue }
            val peakIndex: Int = peak
            val peakOffset = offsets[peak]
            val towardSign = if (peakOffset >= 0.0) -1.0 else 1.0
            fun median(values: List<Double>): Double? {
                if (values.isEmpty()) return null
                val sorted = values.sorted()
                val m = sorted.size / 2
                return if (sorted.size % 2 == 1) sorted[m] else (sorted[m - 1] + sorted[m]) / 2.0
            }
            fun rawAt(target: Double): Double {
                val clamped = target.coerceIn(offsets.first(), offsets.last())
                val right = offsets.indexOfFirst { it >= clamped }.let { if (it < 0) offsets.lastIndex else it }
                val left = (right - 1).coerceAtLeast(0)
                if (left == right) return profile[right]
                val fraction = (clamped - offsets[left]) / (offsets[right] - offsets[left])
                return profile[left] * (1 - fraction) + profile[right] * fraction
            }
            val inner = median((6..14).map { rawAt(peakOffset + towardSign * it) })
            val outer = median((6..14).map { rawAt(peakOffset - towardSign * it) })
            if (inner == null || outer == null) { out.addAll(listOf("na", "na", "na", "na")); continue }
            val stepHeight = abs(inner - outer)
            val low = outer + (inner - outer) * .1
            val high = outer + (inner - outer) * .9
            fun crossing(level: Double, direction: Int): Double? {
                var i = peakIndex
                while (i + direction in smooth.indices) {
                    val next = i + direction
                    val v1 = smooth[i]; val v2 = smooth[next]
                    if ((level - v1) * (level - v2) <= 0 && v1 != v2) {
                        val t = (level - v1) / (v2 - v1)
                        return offsets[i] + (offsets[next] - offsets[i]) * t
                    }
                    i = next
                }
                return null
            }
            // Offsets increase with indices, so the sign also gives the index direction.
            val lowAt = crossing(low, -towardSign.toInt())
            val highAt = crossing(high, towardSign.toInt())
            val rise = if (lowAt != null && highAt != null) abs(highAt - lowAt) else null
            out.add(String.format(Locale.US, "%.2f", stepHeight))
            out.add(rise?.let { String.format(Locale.US, "%.2f", it) } ?: "na")
            out.add(String.format(Locale.US, "%.2f", gradient[peak] / maxOf(stepHeight, 1.0)))
            out.add(String.format(Locale.US, "%.2f", gradient[peak]))
        }
        return out
    }

    private class PalmSampler(private val bitmap: Bitmap, private val quad: Quad) {
        private val left = floor(quad.points.minOf { it.x }.toDouble()).toInt()
        private val top = floor(quad.points.minOf { it.y }.toDouble()).toInt()
        private val right = (ceil(quad.points.maxOf { it.x }.toDouble()).toInt() + 2).coerceAtMost(bitmap.width)
        private val bottom = (ceil(quad.points.maxOf { it.y }.toDouble()).toInt() + 2).coerceAtMost(bitmap.height)
        private val tileWidth = right - left
        private val tileHeight = bottom - top
        private val pixels = IntArray(tileWidth * tileHeight).also { bitmap.getPixels(it, 0, tileWidth, left, top, tileWidth, tileHeight) }

        private fun gray(x: Int, y: Int): Double {
            val p = pixels[(y - top) * tileWidth + (x - left)]
            return .299 * ((p ushr 16) and 255) + .587 * ((p ushr 8) and 255) + .114 * (p and 255)
        }
        private fun sample(x: Double, y: Double): Double {
            val ix = floor(x).toInt(); val iy = floor(y).toInt(); val fx = x - ix; val fy = y - iy
            val a = gray(ix, iy) * (1 - fx) + gray(ix + 1, iy) * fx
            val b = gray(ix, iy + 1) * (1 - fx) + gray(ix + 1, iy + 1) * fx
            return a * (1 - fy) + b * fy
        }
        fun metrics(n: Int): GridMetrics {
            val image = DoubleArray(n * n)
            for (y in 0 until n) {
                val v = y.toDouble() / (n - 1)
                val lx = quad.lb.x + (quad.lt.x - quad.lb.x) * v; val ly = quad.lb.y + (quad.lt.y - quad.lb.y) * v
                val rx = quad.rb.x + (quad.rt.x - quad.rb.x) * v; val ry = quad.rb.y + (quad.rt.y - quad.rb.y) * v
                for (x in 0 until n) {
                    val u = .15 + .70 * x / (n - 1)
                    image[y * n + x] = sample(lx + (rx - lx) * u, ly + (ry - ly) * u)
                }
            }
            val smooth3 = box(image, n, 3); val smooth7 = box(image, n, 7)
            var count = 0; var sum = 0.0; var sq = 0.0; var lapSum = 0.0; var lapSq = 0.0
            var ten = 0.0; var grad = 0.0
            val directionSums = DoubleArray(4)
            val tilePixels = Array(36) { mutableListOf<Double>() }
            val tileLaps = Array(36) { mutableListOf<Double>() }
            val tileDirections = Array(36) { DoubleArray(4) }
            val tileDirectionCounts = Array(36) { IntArray(4) }
            var fine = 0.0; var fineSum = 0.0; var mid = 0.0; var midSum = 0.0
            for (y in 3 until n - 3) for (x in 3 until n - 3) {
                val i = y * n + x; val v = image[i]
                val lap = image[i - 1] + image[i + 1] + image[i - n] + image[i + n] - 4 * v
                val gx = (image[i - n - 1] + 2 * image[i - 1] + image[i + n - 1] -
                    image[i - n + 1] - 2 * image[i + 1] - image[i + n + 1]) / 8.0
                val gy = (image[i - n - 1] + 2 * image[i - n] + image[i - n + 1] -
                    image[i + n - 1] - 2 * image[i + n] - image[i + n + 1]) / 8.0
                val fgx = image[i + 1] - v; val fgy = image[i + n] - v
                val diffs = doubleArrayOf(image[i + 1] - v, image[i + n + 1] - v,
                    image[i + n] - v, image[i + n - 1] - v)
                for (d in 0..3) directionSums[d] += diffs[d] * diffs[d]
                val tileX = ((x - 3) * 6 / (n - 6)).coerceIn(0, 5)
                val tileY = ((y - 3) * 6 / (n - 6)).coerceIn(0, 5)
                val tile = tileY * 6 + tileX
                tilePixels[tile].add(v)
                tileLaps[tile].add(lap)
                sum += v; sq += v * v; lapSum += lap; lapSq += lap * lap
                ten += gx * gx + gy * gy; grad += abs(fgx) + abs(fgy)
                val high = v - smooth3[i]; val band = smooth3[i] - smooth7[i]
                fine += high * high; fineSum += high
                mid += band * band; midSum += band
                count++
            }
            val mean = sum / count; val variance = (sq / count - mean * mean).coerceAtLeast(0.0)
            val lv = (lapSq / count - (lapSum / count) * (lapSum / count)).coerceAtLeast(0.0)
            val std = sqrt(variance); val base = maxOf(variance, 1.0)
            val fineVariance = (fine / count - (fineSum / count) * (fineSum / count)).coerceAtLeast(0.0)
            val midVariance = (mid / count - (midSum / count) * (midSum / count)).coerceAtLeast(0.0)
            val directional = directionSums.map { it / count }
            val dirMin = directional.minOrNull() ?: 0.0
            val tileLap = DoubleArray(36)
            val tileLapNorm = DoubleArray(36)
            val tileDirMinNorm = DoubleArray(36)
            // Added 2026-11-30: keep directional pairs inside each tile so edges do not borrow adjacent pixels.
            for (t in 0 until 36) {
                val values = tilePixels[t]
                val tileMean = values.average()
                val tileVariance = (values.sumOf { it * it } / values.size - tileMean * tileMean).coerceAtLeast(0.0)
                val lapValues = tileLaps[t]
                val lapMean = lapValues.average()
                tileLap[t] = (lapValues.sumOf { it * it } / lapValues.size - lapMean * lapMean).coerceAtLeast(0.0)
                val denom = maxOf(tileVariance, 1.0)
                tileLapNorm[t] = tileLap[t] / denom
                val tileX = t % 6; val tileY = t / 6
                val x0 = 3 + ceil(tileX * (n - 6) / 6.0).toInt()
                val x1 = 3 + ceil((tileX + 1) * (n - 6) / 6.0).toInt() - 1
                val y0 = 3 + ceil(tileY * (n - 6) / 6.0).toInt()
                val y1 = 3 + ceil((tileY + 1) * (n - 6) / 6.0).toInt() - 1
                for (y in y0..y1) for (x in x0..x1) {
                    val i = y * n + x; val v = image[i]
                    val neighbors = intArrayOf(i + 1, i + n + 1, i + n, i + n - 1)
                    val nx = intArrayOf(x + 1, x + 1, x, x - 1)
                    val ny = intArrayOf(y, y + 1, y + 1, y + 1)
                    for (d in 0..3) if (nx[d] in x0..x1 && ny[d] in y0..y1) {
                        val diff = image[neighbors[d]] - v
                        tileDirections[t][d] += diff * diff
                        tileDirectionCounts[t][d]++
                    }
                }
                val tileDirectional = (0..3).map { d ->
                    if (tileDirectionCounts[t][d] == 0) 0.0
                    else tileDirections[t][d] / tileDirectionCounts[t][d]
                }
                tileDirMinNorm[t] = (tileDirectional.minOrNull() ?: 0.0) / denom
            }
            fun percentile(values: DoubleArray, p: Double): Double = values.sorted()[ceil(p * values.size).toInt() - 1]
            return GridMetrics(n, lv, ten / count, grad / count, std, lv / base, ten / base,
                fineVariance / maxOf(midVariance, 1e-6), directional,
                dirMin / maxOf(directional.maxOrNull() ?: 0.0, 1e-9), dirMin / base,
                percentile(tileLap, .50), percentile(tileLap, .75), percentile(tileLap, .90),
                percentile(tileLapNorm, .75), percentile(tileLapNorm, .90),
                percentile(tileDirMinNorm, .75), percentile(tileDirMinNorm, .90))
        }
        private fun box(src: DoubleArray, n: Int, size: Int): DoubleArray {
            val radius = size / 2; val dst = DoubleArray(src.size)
            for (y in 0 until n) for (x in 0 until n) {
                var sum = 0.0
                for (dy in -radius..radius) for (dx in -radius..radius)
                    sum += src[(y + dy).coerceIn(0, n - 1) * n + (x + dx).coerceIn(0, n - 1)]
                dst[y * n + x] = sum / (size * size)
            }
            return dst
        }
    }

    private fun number(value: Double) = String.format(Locale.US, "%.8f", value)
    private fun csvCell(value: String) = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
        "\"${value.replace("\"", "\"\"")}\"" else value
}
