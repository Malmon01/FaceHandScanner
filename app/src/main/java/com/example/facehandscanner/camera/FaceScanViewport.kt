package com.example.facehandscanner.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** The face preview shows the camera's whole 3:4 frame (4:3 in landscape), centered between the app bar and
 * mode controls. 2026-11-23: the earlier 9:16 portrait box cut ~25% off the frame's sides, so the head only fitted
 * with the arm fully stretched (Tecno Spark 40 5G live logs, build/face-distance-20261123).
 */
@Composable
internal fun FaceScanViewport(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = if (maxWidth > maxHeight) 4f / 3f else 3f / 4f
        val width = minOf(maxWidth, maxHeight * ratio)
        Box(Modifier.size(width, width / ratio)) { content() }
    }
}
