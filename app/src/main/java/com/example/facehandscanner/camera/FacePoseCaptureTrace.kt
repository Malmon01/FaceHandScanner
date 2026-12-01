package com.example.facehandscanner.camera

import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** Debug text only. Durations use one monotonic clock; inclusive spans are NOT additive. */
internal class FacePoseCaptureTrace private constructor(
    val captureId: String, private val token: Long, private val sink: (String) -> Unit,
    private val clockNanos: () -> Long
) {
    @Volatile private var originNs = clockNanos()
    private val sequence = AtomicInteger()
    private val parents = ThreadLocal.withInitial { java.util.ArrayDeque<Int>() }
    private val calls = linkedMapOf<String,Int>()
    fun nowNanos(): Long = clockNanos()
    fun markShutter() { originNs = clockNanos() }
    fun event(stage: String, fields: () -> String) {
        try {
            val at = clockNanos()
            sink("capture=$captureId token=$token stage=$stage elapsedMs=${(at-originNs)/1_000_000.0} " +
                "thread=${Thread.currentThread().name} ${fields()}")
        } catch (_: Exception) { }
        catch (_: LinkageError) { }
        catch (_: OutOfMemoryError) { }
    }
    fun <T> measure(work: String, details: String = "", action: () -> T): T {
        val stack = checkNotNull(parents.get())
        val parent = stack.peekLast() ?: 0
        val id = sequence.incrementAndGet()
        val start = clockNanos()
        stack.addLast(id)
        event("timing_begin") { "work=$work span=$id parent=$parent $details" }
        var outcome = "error"
        try { return action().also { outcome = "completed" } }
        finally {
            val end = clockNanos()
            stack.removeLast()
            event("timing") {
                "work=$work span=$id parent=$parent durationMs=${(end-start)/1_000_000.0} " +
                    "startElapsedMs=${(start-originNs)/1_000_000.0} endElapsedMs=${(end-originNs)/1_000_000.0} " +
                    "inclusive=true additive=false outcome=$outcome $details"
            }
        }
    }
    fun waited(work: String, submittedAtNs: Long?, details: String = "") {
        if (submittedAtNs == null) return
        val end = clockNanos()
        event("timing") { "work=$work durationMs=${(end-submittedAtNs)/1_000_000.0} " +
            "startElapsedMs=${(submittedAtNs-originNs)/1_000_000.0} endElapsedMs=${(end-originNs)/1_000_000.0} " +
            "inclusive=true additive=false overlap=may_overlap_other_threads $details" }
    }
    fun historical(work: String, start: Long, end: Long) = event("prior_prepare") {
        "work=$work durationMs=${(end-start)/1_000_000.0} startElapsedMs=${(start-originNs)/1_000_000.0} " +
            "endElapsedMs=${(end-originNs)/1_000_000.0} window=startup_or_queue_before_check historical=true additive=false"
    }
    @Synchronized fun invocation(model: String, reason: String) {
        val count = (calls[model] ?: 0) + 1
        calls[model] = count
        event("model_call") { "model=$model count=$count reason=$reason" }
    }
    @Synchronized fun summary() = event("model_counts") { calls.entries.joinToString(" ") { "${it.key}=${it.value}" } }
    companion object {
        fun create(debug: Boolean, token: Long, sink: (String) -> Unit): FacePoseCaptureTrace? =
            create(debug,token,sink,System::nanoTime)
        internal fun create(debug: Boolean, token: Long, sink: (String) -> Unit, clock: () -> Long): FacePoseCaptureTrace? =
            if (!debug) null else FacePoseCaptureTrace(UUID.randomUUID().toString(),token,sink,clock)
    }
}

/** Disabled tracing executes the same work once, without timing or logging. */
internal fun <T> FacePoseCaptureTrace?.timed(work: String, details: String = "", action: () -> T): T =
    if (this == null) action() else measure(work,details,action)
