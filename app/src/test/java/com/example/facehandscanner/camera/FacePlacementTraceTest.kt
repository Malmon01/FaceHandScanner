package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class FacePlacementTraceTest {
    @Test fun onlyTransitionsEmitAndReleaseNeverEvaluatesFields() {
        val lines=mutableListOf<String>();val t=FacePlacementTrace(true) { lines+=it }
        t.changed("no_face") { "reason=no_face frame=1" }
        repeat(20) { t.changed("no_face") { error("same reason must not evaluate frame fields") } }
        t.changed("ready") { "reason=ready frame=22" }
        assertEquals(2,lines.size);assertTrue(lines.all { it.startsWith("stage=placement ") })
        FacePlacementTrace(false) { fail("release") }.changed("x") { error("release fields") }
    }
    @Test fun failedSinkDoesNotAffectCaptureFlowOrRepeatEveryFrame() {
        var calls=0;val t=FacePlacementTrace(true) { calls++;throw IllegalStateException() }
        t.changed("x") { "x" };t.changed("x") { "x" };assertEquals(1,calls)
        t.reset();t.changed("x") { "x" };assertEquals(2,calls)
    }
    @Test fun metricsUseActualInitialAndContinuingThresholds() {
        // 2026-11-23: limit 0.95 (+0.04 continuing); 0.97 fails initially and passes while continuing.
        val g=Rect(0f,0f,100f,100f);val f=Rect(1.5f,12f,98.5f,88f)
        val initial=FacePlacementTrace.metrics(f,g,false)
        assertTrue(initial.contains("widthRatio=0.97"));assertTrue(initial.contains("width_above_max"))
        assertTrue(FacePlacementTrace.metrics(f,g,true).contains("failed=[none]"))
        val moved=Rect(20f,12f,92f,88f)
        assertTrue(FacePlacementTrace.metrics(moved,g,false).contains("centerOffsetX=0.06"))
        assertTrue(FacePlacementTrace.metrics(null,g,false).contains("ratios=unavailable"))
    }
}
