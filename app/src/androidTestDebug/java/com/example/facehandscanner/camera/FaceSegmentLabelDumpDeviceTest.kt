package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Diagnostic only (2026-11-20): shows which pixels the segmenter labels as hair/skin on saved face crops pushed to
 * files/segment_dump/. For each image writes, into files/segment_dump/out/:
 *  - <name>_whole.png: labels from the whole crop (what the app does today, 256x256 stretched)
 *  - <name>_eyes.png:  labels from an eye-band zoom (x 10-90 %, y 30-62 % of the crop) to test a second, closer pass
 *  - <name>_hair.png:  MediaPipe Hair Segmenter (512x512, Apache 2.0, test assets only) hair mask in red
 * Overlay colours: hair red, face skin green, body skin yellow, clothes blue, accessory magenta, background none.
 */
class FaceSegmentLabelDumpDeviceTest {
    private val colours = intArrayOf(0, 0xFFFF0000.toInt(), 0xFFFFFF00.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFF00FF.toInt())

    private fun overlay(base: Bitmap, region: FacePixelRegion, labels: ByteArray): Bitmap {
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val n = FaceSegmentation.SIZE
        for (y in region.top until region.bottom) for (x in region.left until region.right) {
            val gx = ((x - region.left) * n / region.width()).coerceIn(0, n - 1)
            val gy = ((y - region.top) * n / region.height()).coerceIn(0, n - 1)
            val c = colours[labels[gy * n + gx].toInt() and 255]
            if (c == 0) continue
            val p = out.getPixel(x, y)
            fun mix(s: Int) = (((p shr s) and 255) * 55 + ((c shr s) and 255) * 45) / 100
            out.setPixel(x, y, (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0))
        }
        return out
    }

    @Test fun dumpLabels() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(target.filesDir, "segment_dump")
        val images = dir.listFiles { f -> f.isFile && (f.name.endsWith(".png") || f.name.endsWith(".jpg")) }?.sortedBy { it.name } ?: emptyList()
        assumeTrue("push images to files/segment_dump first", images.isNotEmpty())
        val out = File(dir, "out").apply { check(isDirectory || mkdirs()) }
        val hairBytes = target.assets.open(FaceHairSegmentation.ASSET).use { it.readBytes() }
        val hairBuffer = ByteBuffer.allocateDirect(hairBytes.size).order(ByteOrder.nativeOrder()).apply { put(hairBytes); rewind() }
        val hair = ImageSegmenter.createFromOptions(target, ImageSegmenter.ImageSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(hairBuffer).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE).setOutputCategoryMask(true).setOutputConfidenceMasks(false).build())
        FaceSegmentation(target).use { seg ->
            check(seg.prepare())
            for (f in images) {
                val bmp = checkNotNull(BitmapFactory.decodeFile(f.path))
                val src = FaceBitmapPixels(bmp)
                val whole = FacePixelRegion(0, 0, bmp.width, bmp.height)
                val eyes = FacePixelRegion((bmp.width * .10).toInt(), (bmp.height * .30).toInt(), (bmp.width * .90).toInt(), (bmp.height * .62).toInt())
                // MPImage.close() recycles its bitmap, so give MediaPipe its own copy.
                val image = BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build()
                hair.segment(image).categoryMask().get().let { mask ->
                    val buf = ByteBufferExtractor.extract(mask); buf.rewind()
                    val mw = mask.width; val mh = mask.height
                    val labels = ByteArray(mw * mh); buf.get(labels)
                    val o = bmp.copy(Bitmap.Config.ARGB_8888, true)
                    for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
                        val v = labels[(y * mh / bmp.height) * mw + (x * mw / bmp.width)].toInt() and 255
                        if (v == 1) { val p = o.getPixel(x, y)
                            fun mix(sh: Int, c: Int) = (((p shr sh) and 255) * 55 + c * 45) / 100
                            o.setPixel(x, y, (0xFF shl 24) or (mix(16, 255) shl 16) or (mix(8, 0) shl 8) or mix(0, 0)) }
                    }
                    File(out, "${f.nameWithoutExtension}_hair.png").outputStream().use { o.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    android.util.Log.i("HairStudy", "file=${f.name} mask=${mw}x${mh} image=${bmp.width}x${bmp.height}")
                    mask.close()
                }
                image.close()
                for ((tag, region) in listOf("whole" to whole, "eyes" to eyes)) {
                    val labels = seg.labels(src, region)
                    File(out, "${f.nameWithoutExtension}_$tag.png").outputStream().use {
                        overlay(bmp, region, labels).compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
        hair.close()
    }
}
