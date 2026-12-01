package com.example.facehandscanner.camera

import androidx.test.platform.app.InstrumentationRegistry
import com.example.facehandscanner.core.HandDetectionCore
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors

class HandNativeStartupDeviceTest {
    @Test fun facePreparationAndPalmStartupCanShareTheNativeRuntime() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val faceWorker = Executors.newSingleThreadExecutor()
        val face = FaceCaptureProcessor()
        val palm = HandDetectionCore(context)
        try {
            val prepareFace = faceWorker.submit { face.prepareHandCheck(context) }
            val preparePalm = palm.worker.submit<Boolean> { palm.initialize() && palm.prepareVerification() }
            prepareFace.get(30, TimeUnit.SECONDS)
            assertTrue(preparePalm.get(30, TimeUnit.SECONDS))
        } finally {
            faceWorker.execute { face.close() }
            faceWorker.shutdown()
            palm.close()
            assertTrue(faceWorker.awaitTermination(30, TimeUnit.SECONDS))
            assertTrue(palm.worker.awaitTermination(30, TimeUnit.SECONDS))
        }
    }

    @Test fun repeatedlyInitializeAndDrainNativeModels() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        repeat(3) { round ->
            val core=HandDetectionCore(context)
            try {
                assertTrue("Startup round $round",core.worker.submit<Boolean> {core.initialize()}.get(30,TimeUnit.SECONDS))
                assertTrue(core.worker.submit<Boolean> {core.prepareVerification()}.get(30,TimeUnit.SECONDS))
            } finally {
                core.close()
                assertTrue("Model cleanup round $round",core.worker.awaitTermination(30,TimeUnit.SECONDS))
            }
        }
    }
}
