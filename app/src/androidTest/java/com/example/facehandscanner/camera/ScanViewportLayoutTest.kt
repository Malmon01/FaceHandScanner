package com.example.facehandscanner.camera

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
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

/** Exercises the production shared layout without opening a camera or storing any images. */
class ScanViewportLayoutTest {
    @get:Rule val compose = createComposeRule()
    private fun layout(width: Int, height: Int, fontScale: Float, message: String) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,fontScale)) {
                MaterialTheme {
                    Box(Modifier.requiredSize(width.dp,height.dp)) {
                        ScanViewportLayout(message,
                            controls = { TextButton(onClick = {}) { Text("สลับกล้อง") } },
                            camera = { Box(Modifier.fillMaxSize()) })
                    }
                }
            }
        }
        compose.onAllNodesWithTag("scan_primary_guidance").assertCountEquals(1)
        compose.onAllNodesWithText(message).assertCountEquals(1)
        compose.onAllNodesWithText("ดูคำแนะนำ").assertCountEquals(0)
        val banner = compose.onNodeWithTag("scan_primary_guidance").fetchSemanticsNode().boundsInRoot
        val camera = compose.onNodeWithTag("scan_camera_viewport").fetchSemanticsNode().boundsInRoot
        assertTrue(banner.height > 0f)
        assertTrue(camera.height > 0f)
        assertTrue(banner.bottom <= camera.top)
    }
    @Test fun messageChangesNeverResizeTheCameraOrRebindItsSession() {
        val message = mutableStateOf("อยู่นิ่ง")
        compose.setContent {
            MaterialTheme {
                Box(Modifier.requiredSize(320.dp,480.dp)) {
                    ScanViewportLayout(message.value, controls = {}, camera = { Box(Modifier.fillMaxSize()) })
                }
            }
        }
        val before = compose.onNodeWithTag("scan_camera_viewport").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { message.value = "กรุณาจัดใบหน้าให้เห็นครบในกรอบและเพิ่มแสงด้านหน้า" }
        val after = compose.onNodeWithTag("scan_camera_viewport").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(before,after)
        compose.onAllNodesWithTag("scan_primary_guidance").assertCountEquals(1)
    }

    @Test fun facePortraitSmallScreenHasOneInstructionAboveCamera() =
        layout(320,480,1f,"มองข้อความนี้และอยู่นิ่ง")
    @Test fun handLandscapeLargeFontKeepsInstructionAboveCamera() =
        layout(640,280,2f,"ถ่ายแล้ว ลดมือลงได้ กำลังตรวจภาพ")
}
