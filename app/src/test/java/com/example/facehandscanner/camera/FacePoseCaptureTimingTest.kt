package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePoseCaptureTimingTest {
    @Test fun nestedDurationsUseSameClockAndAreExplicitlyNonAdditive() {
        var time=0L;val lines=mutableListOf<String>()
        val trace=checkNotNull(FacePoseCaptureTrace.create(true,1,lines::add) { time })
        time=10_000_000
        val result=trace.measure("outer") {
            time=20_000_000
            trace.measure("inner") { time=50_000_000; "same result" }
            time=70_000_000; 42
        }
        assertEquals(42,result)
        val inner=lines.single { it.contains("stage=timing ") && it.contains("work=inner ") }
        val outer=lines.single { it.contains("stage=timing ") && it.contains("work=outer ") }
        assertTrue(inner.contains("durationMs=30.0"));assertTrue(inner.contains("parent=1"))
        assertTrue(outer.contains("durationMs=60.0"));assertTrue(outer.contains("elapsedMs=70.0"))
        assertTrue(inner.contains("additive=false"));assertTrue(outer.contains("inclusive=true"))
    }
    @Test fun queueWaitAndShutterOriginAreMeasuredSeparately() {
        var time=100_000_000L;val lines=mutableListOf<String>()
        val trace=checkNotNull(FacePoseCaptureTrace.create(true,1,lines::add) { time })
        time=120_000_000;trace.markShutter();val submitted=trace.nowNanos()
        time=145_000_000;trace.waited("queue",submitted)
        assertTrue(lines.single().contains("durationMs=25.0"));assertTrue(lines.single().contains("elapsedMs=25.0"))
    }
    @Test fun countersExplainOnlyActualCallsAndTraceFailuresPreserveExceptions() {
        val lines=mutableListOf<String>();val trace=checkNotNull(FacePoseCaptureTrace.create(true,2,lines::add))
        trace.invocation("attributes","primary");trace.invocation("attributes","confirm_1");trace.summary()
        assertTrue(lines.last().contains("attributes=2"))
        val error=IllegalArgumentException("production failure")
        val broken=checkNotNull(FacePoseCaptureTrace.create(true,3) { throw IllegalStateException("sink failed") })
        try { broken.measure("work") { throw error };fail() } catch (actual: IllegalArgumentException) { assertSame(error,actual) }
        var calls=0;val disabled:FacePoseCaptureTrace?=null
        assertEquals(7,disabled.timed("off") { calls++;7 });assertEquals(1,calls)
    }
}
