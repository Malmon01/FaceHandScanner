package com.example.facehandscanner.core

import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** The caller owns lane 0. One reusable background thread owns lane 1.
 * Always joins BOTH lanes before returning/throwing: tasks may borrow a caller-owned Bitmap.
 */
internal class TwoLaneWork : AutoCloseable {
    private val background = Executors.newSingleThreadExecutor { task ->
        Thread(task, "HandVerificationAux")
    }
    private var closed = false

    @Synchronized
    fun <T> prepare(action: () -> T): Future<T> {
        check(!closed)
        return background.submit(Callable { action() })
    }

    @Synchronized
    fun <T, R> map(
        items: List<T>,
        caller: (T) -> R,
        auxiliary: (T) -> R
    ): List<R> {
        check(!closed)
        if (items.size < 2) return items.map(caller)
        val remote = background.submit(Callable {
            items.withIndex().filter { it.index % 2 == 1 }
                .map { it.index to auxiliary(it.value) }
        })
        var failure: Throwable? = null
        val local = ArrayList<Pair<Int, R>>()
        try {
            items.withIndex().filter { it.index % 2 == 0 }
                .forEach { local += it.index to caller(it.value) }
        } catch (error: Throwable) {
            failure = error
        }
        var interrupted = false
        var remoteValues: List<Pair<Int, R>> = emptyList()
        try {
            while (true) {
                try {
                    remoteValues = remote.get()
                    break
                } catch (_: InterruptedException) {
                    // Cancellation cannot let the caller recycle an image still read by lane 1.
                    interrupted = true
                } catch (error: ExecutionException) {
                    val cause = error.cause ?: error
                    if (failure == null) failure = cause else failure.addSuppressed(cause)
                    break
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
        }
        failure?.let { throw it }
        return (local + remoteValues).sortedBy { it.first }.map { it.second }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        background.shutdown() // No interrupt: ownership must be released by task finally blocks.
    }
}
