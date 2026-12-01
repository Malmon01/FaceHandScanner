package com.example.facehandscanner.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Hand mode keeps its header. Face mode draws one instruction next to its guide. */
@Composable
internal fun ScanViewportLayout(
    guidance: String,
    modifier: Modifier = Modifier,
    showGuidanceHeader: Boolean = true,
    controls: @Composable () -> Unit,
    camera: @Composable () -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val messageLimit = (maxHeight * 0.35f).coerceAtLeast(48.dp).coerceAtMost(maxHeight)
        // Reserve three text lines independently of the current message. Otherwise a
        // wrap changes PreviewView size, rebinds CameraX and resets focus/hold repeatedly.
        val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
        val headerHeight = (lineHeight * 3 + 16.dp).coerceAtMost(messageLimit)
        Column(Modifier.fillMaxSize()) {
            if (showGuidanceHeader) Text(guidance,
                modifier = Modifier.fillMaxWidth().height(headerHeight)
                    .background(Color(0xFF202124))
                    .testTag("scan_primary_guidance")
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                color = Color.White, style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center)
            Box(Modifier.fillMaxWidth().weight(1f).testTag("scan_camera_viewport")) { camera() }
            controls()
        }
    }
}
