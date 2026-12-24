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

/** Dedicated header outside the camera. Its height never depends on the current message. */
@Composable
internal fun HandGuidanceOverlay(
    guidance: String, modifier: Modifier = Modifier, palmAngleText: String = "",
    reserveAngleSpace: Boolean = false,
    screenLight: Boolean = false
) {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.titleLarge
    val numberStyle = MaterialTheme.typography.bodyLarge
    val headerHeight = with(density) {
        (style.lineHeight.toPx() * 2 +
            if (reserveAngleSpace) numberStyle.lineHeight.toPx() * 2 else 0f).toDp() + 24.dp
    }.coerceAtMost(160.dp)
    Column(modifier.height(headerHeight).background(if (screenLight) Color.White else Color(0xFF202124))
        .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center) {
        Text(guidance, Modifier.fillMaxWidth().testTag("scan_primary_guidance")
            .semantics { liveRegion = LiveRegionMode.Polite }, color = if (screenLight) HandScreenLight.INK else Color.White,
            style = style, textAlign = TextAlign.Center)
        if (palmAngleText.isNotEmpty()) {
            Text(palmAngleText, Modifier.fillMaxWidth().testTag("hand_palm_angle_number"),
                color = if (screenLight) HandScreenLight.INK else Color.White, style = numberStyle, textAlign = TextAlign.Center)
        }
    }
}
