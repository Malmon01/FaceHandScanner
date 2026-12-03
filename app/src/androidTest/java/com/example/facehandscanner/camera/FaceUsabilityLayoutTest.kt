package com.example.facehandscanner.camera

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import androidx.test.platform.app.InstrumentationRegistry
import java.io.FileInputStream
import java.io.File
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap

/** Production overlays only: no camera, model loading, or changes to saved user photos. */
class FaceUsabilityLayoutTest {
    private val compose = createComposeRule()
    // Bring the test-only empty activity forward through the shell first. On this device
    // ActivityScenario's in-app launch was left behind the launcher indefinitely.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val component = instrumentation.targetContext.packageName + "/androidx.activity.ComponentActivity"
            instrumentation.uiAutomation.executeShellCommand("am start -W -n $component").use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
            }
        }
    }).around(compose)

    private fun snapshot(name: String) {
        val root = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "face_usability_layout")
        check(root.isDirectory || root.mkdirs())
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(root, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun guide(width: Int, height: Int, font: Float) {
        val message = FaceGuidancePresenter.compact("ถือโทรศัพท์ระดับสายตา แล้วตั้งหน้าตรง")
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, font)) {
                MaterialTheme {
                    Box(Modifier.requiredSize(width.dp, height.dp)) {
                        FaceGuideOverlay(Modifier.fillMaxSize(), guidance = message)
                    }
                }
            }
        }
        val node = compose.onNodeWithTag("scan_primary_guidance").assertIsDisplayed().fetchSemanticsNode()
        val oval = FaceGuideGeometry.calculate(width.toFloat(), height.toFloat())
        assertTrue("Instruction must be above the face", node.boundsInRoot.bottom <= oval.top + 1f)
        compose.onAllNodesWithText(message).assertCountEquals(1)
        snapshot("guide-${width}x$height-font$font")
    }

    @Test fun portraitInstructionLeavesFaceVisible() = guide(320, 480, 1f)
    @Test fun landscapeLargeFontInstructionLeavesFaceVisible() = guide(640, 280, 2f)

    @Test fun captureKeepsGreenUntilPhotoReceivedEvenWhenPreviewStops() {
        val feedback = mutableStateOf(FaceGuideFeedback(FaceGuidePhase.HOLD, frameEligible = true))
        val correction = mutableStateOf("กำลังตรวจใบหน้าอีกครั้ง กรุณาค้างนิ่ง")
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,1f)) {
                MaterialTheme {
                    Box(Modifier.requiredSize(320.dp,480.dp)) {
                        FaceGuideOverlay(Modifier.fillMaxSize(), feedback.value, correction.value)
                    }
                }
            }
        }
        val oval = FaceGuideGeometry.calculate(320f,480f)
        fun border() = compose.onRoot().captureToImage().toPixelMap()[oval.center.x.toInt(),oval.top.toInt()]
        compose.onNodeWithText(FaceAttentionCue.INSTRUCTION).assertIsDisplayed()
        compose.runOnIdle {
            feedback.value = FaceGuideFeedback(FaceGuidePhase.HOLD, progress = .6f, greenFrame = true)
        }
        compose.onNodeWithText(FaceAttentionCue.holdMessage(.6f)).assertIsDisplayed()
        compose.onNodeWithText(correction.value).assertDoesNotExist()
        compose.runOnIdle { feedback.value = FaceGuideFeedback(FaceGuidePhase.CAPTURE) }
        compose.onNodeWithText(feedback.value.message).assertIsDisplayed()
        val green = border()
        assertTrue("Capture border stays green",green.green > .85f && green.red < .8f)
        snapshot("capture-green")
        compose.runOnIdle { feedback.value = FaceGuideFeedback(FaceGuidePhase.VERIFY, countStep = 3) }
        compose.onNodeWithText(FaceAttentionCue.countMessage(3)).assertIsDisplayed()
        val verifyingGreen = border()
        assertTrue("Verify border stays green",verifyingGreen.green > .85f && verifyingGreen.red < .8f)
        compose.runOnIdle {
            feedback.value = FaceGuideFeedback(FaceGuidePhase.ALIGN)
            correction.value = "จัดใบหน้าให้อยู่กลางกรอบ"
        }
        compose.onNodeWithText(correction.value).assertIsDisplayed()
        val white = border()
        assertTrue("Reset border returns to white",white.red > .9f && white.green > .9f && white.blue > .9f)
    }

    @Test fun processingShowsActualStageAndOnlySavingAfterVerification() {
        val stage = mutableStateOf(FacePhotoStage.READ)
        val saving = mutableStateOf(false)
        compose.setContent { MaterialTheme { FacePhotoProcessing(saving.value, stage.value) } }
        compose.onNodeWithText("ขยับตัวและลดโทรศัพท์ลงได้").assertIsDisplayed()
        compose.onNodeWithTag("face_photo_stage", useUnmergedTree = true).assertTextEquals(FacePhotoStage.READ.message)
        compose.runOnIdle { stage.value = FacePhotoStage.HAND }
        compose.onNodeWithTag("face_photo_stage", useUnmergedTree = true).assertTextEquals(FacePhotoStage.HAND.message)
        snapshot("processing-hand")
        compose.onNodeWithText("กำลังบันทึกภาพ").assertDoesNotExist()
        compose.runOnIdle { saving.value = true }
        compose.onNodeWithTag("face_photo_stage", useUnmergedTree = true).assertTextEquals("กำลังบันทึกภาพ")
        compose.onNodeWithTag("face_photo_elapsed", useUnmergedTree = true).assertIsDisplayed()
    }
}
