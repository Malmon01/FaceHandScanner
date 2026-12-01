package com.example.facehandscanner.camera

/** Text pacing only; capture decisions must always use the raw, fresh frame. */
internal class HandGuidancePresenter {
    private var shown: String? = null
    val currentText: String? get() = shown
    private var shownAt = 0L
    private var pending: String? = null
    private var pendingSince = 0L
    private var seenAt = 0L

    fun cancelPending() { pending = null }

    fun update(text: String, now: Long, immediate: Boolean = false): String? {
        if (immediate || shown == null) {
            cancelPending()
            if (text == shown) return null
            shown = text; shownAt = now
            return text
        }
        if (text == shown) { cancelPending(); return null }
        if (pending != text) { pending = text; pendingSince = now }
        seenAt = now
        return poll(now)
    }

    fun poll(now: Long): String? {
        val next = pending ?: return null
        // Never publish a queued diagnosis after its observations have stopped.
        if (now < seenAt || now - seenAt > 800L) { cancelPending(); return null }
        if (now - pendingSince < 500L || now - shownAt < 1800L) return null
        shown = next; shownAt = now; cancelPending()
        return next
    }
}
