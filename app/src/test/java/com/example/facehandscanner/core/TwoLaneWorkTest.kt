package com.example.facehandscanner.core

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class TwoLaneWorkTest {
    @Test fun independentPassesActuallyOverlapAndResultsRetainInputOrder() {
        TwoLaneWork().use { work ->
            val both = CountDownLatch(2)
            val active = AtomicInteger()
            val peak = AtomicInteger()
            fun pass(i: Int): Int {
                val count = active.incrementAndGet()
                peak.updateAndGet { maxOf(it, count) }
                both.countDown()
                check(both.await(2, TimeUnit.SECONDS))
                active.decrementAndGet()
                return i * i
            }
            assertEquals(listOf(0, 1, 4, 9, 16), work.map((0..4).toList(), ::pass, ::pass))
            assertEquals(2, peak.get())
        }
    }
    @Test fun auxiliaryLaneIsReusedAndNeverRunsOnCallerThread() {
        TwoLaneWork().use { work ->
            val caller = Thread.currentThread()
            val preparedOn = work.prepare { Thread.currentThread() }.get()
            repeat(2) {
                val threads = work.map(listOf(0, 1, 2, 3), { Thread.currentThread() }, { Thread.currentThread() })
                assertSame(caller, threads[0]); assertSame(caller, threads[2])
                assertSame(preparedOn, threads[1]); assertSame(preparedOn, threads[3])
                assertNotSame(caller, preparedOn)
            }
        }
    }
    @Test fun callerFailureStillWaitsUntilBorrowedInputIsReleasedByAuxiliary() {
        TwoLaneWork().use { work ->
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val freed = AtomicBoolean(false)
            val outer = Executors.newSingleThreadExecutor()
            try {
                val result = outer.submit<Boolean> {
                    try {
                        work.map(listOf(0, 1), {
                            check(entered.await(2, TimeUnit.SECONDS))
                            error("caller failed")
                        }, {
                            entered.countDown()
                            check(release.await(2, TimeUnit.SECONDS))
                            freed.set(true)
                            1
                        })
                        false
                    } catch (_: IllegalStateException) { freed.get() }
                }
                assertTrue(entered.await(2, TimeUnit.SECONDS))
                assertFalse(result.isDone)
                release.countDown()
                assertTrue(result.get(2, TimeUnit.SECONDS))
            } finally { release.countDown(); outer.shutdownNow() }
        }
    }
    @Test fun auxiliaryFailureIsPropagatedAndDoesNotPoisonTheNextBatch() {
        TwoLaneWork().use { work ->
            try {
                work.map(listOf(0, 1), { it }, { throw IllegalArgumentException("bad input") })
                fail("must reject")
            } catch (expected: IllegalArgumentException) { assertEquals("bad input", expected.message) }
            assertEquals(listOf(0, 1), work.map(listOf(0, 1), { it }, { it }))
        }
    }
    @Test fun interruptedCallerJoinsThenRestoresInterruptFlag() {
        TwoLaneWork().use { work ->
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val finished = AtomicBoolean(false)
            val restored = AtomicBoolean(false)
            val caller = Thread {
                work.map(listOf(0, 1), { it }, {
                    entered.countDown(); release.await(); finished.set(true); it
                })
                restored.set(Thread.currentThread().isInterrupted)
            }
            caller.start()
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            caller.interrupt()
            assertFalse(finished.get())
            release.countDown(); caller.join(2000)
            assertFalse(caller.isAlive); assertTrue(finished.get()); assertTrue(restored.get())
        }
    }
    @Test fun emptySingletonAndClosedPoolAreHandled() {
        val work = TwoLaneWork()
        assertEquals(emptyList<Int>(), work.map(emptyList<Int>(), { it }, { it }))
        assertEquals(listOf(4), work.map(listOf(2), { it * 2 }, { error("unused") }))
        work.close(); work.close()
        try { work.map(listOf(1), { it }, { it }); fail("must reject after close") }
        catch (_: IllegalStateException) { }
    }
}
