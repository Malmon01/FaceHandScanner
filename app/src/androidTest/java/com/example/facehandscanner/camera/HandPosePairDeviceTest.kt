package com.example.facehandscanner.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mediapipe.tasks.vision.core.RunningMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class HandPosePairDeviceTest {
    @Test fun replayPair() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val output=JSONArray()
        val failures=mutableListOf<String>()
        val fixtures=File(context.cacheDir,"hand_pose_pair").listFiles()?.filter { it.extension=="png" }?.sortedBy { it.name }.orEmpty() +
            File(context.filesDir,"hand_captures/right_4d7ee627-e46f-4770-a2de-b3e428a17bf9.jpg")
        check(fixtures.size==11) { "Need the same six spread/four close frames and the original negative" }
        val detector=HandDetector(context,runningMode=RunningMode.IMAGE)
        try {
            check(detector.initialize())
            for(file in fixtures) {
                val original=checkNotNull(BitmapFactory.decodeFile(file.path))
                val mirrored=file.extension=="png"
                val input=if(mirrored) Bitmap.createBitmap(original,0,0,original.width,original.height,
                    Matrix().apply { setScale(-1f,1f) },false) else original
                try {
                    val result=checkNotNull(detector.detect(input,maxLongEdge=640))
                    val hands=JSONArray(result.landmarks().indices.map { i ->
                        val world=result.worldLandmarks()[i]
                        val pose=HandPoseRules.classify(world,"HandPosePair",
                            imagePoints=result.landmarks()[i],imageWidth=input.width,imageHeight=input.height)
                        JSONObject().put("pose",pose.name)
                            .put("image",JSONArray(result.landmarks()[i].map { listOf(it.x().toDouble(),it.y().toDouble(),it.z().toDouble()) }))
                            .put("world",JSONArray(world.map { listOf(it.x().toDouble(),it.y().toDouble(),it.z().toDouble()) }))
                    })
                    val expectedOpen=file.name.startsWith("spread-")
                    val matches=hands.length()==1 &&
                        ((hands.getJSONObject(0).getString("pose")=="OPEN")==expectedOpen)
                    if(!matches) failures.add(file.name)
                    val row=JSONObject().put("expectedOpen",expectedOpen).put("matchesExpected",matches)
                        .put("file",file.name).put("mirrorUndone",mirrored)
                        .put("width",input.width).put("height",input.height).put("hands",hands)
                    output.put(row);android.util.Log.i("HandPosePair",row.toString())
                } finally { if(input!==original && !input.isRecycled)input.recycle();original.recycle() }
            }
        } finally {detector.close()}
        File(context.cacheDir,"hand-pose-pair-latest.json").writeText(output.toString())
        check(failures.isEmpty()) { "Active image-separation pair validation failed: $failures" }
    }
}
