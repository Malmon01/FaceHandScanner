package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class PixelRowCacheTest {
    @Test fun exactPixelsMatchDirectReadsInEveryDirection() {
        val left = 7; val top = 11; val width = 39; val height = 71
        val cache = PixelRowCache(left, top, width, height, width * 5) { y, rows, dst ->
            for (dy in 0 until rows) for (x in 0 until width)
                dst[dy * width + x] = (y + dy) * 10000 + left + x
        }
        for (y in top + height - 1 downTo top) for (x in left until left + width)
            assertEquals(y * 10000 + x, cache.pixel(x, y))
        val random = Random(123)
        repeat(5000) {
            val x = left + random.nextInt(width); val y = top + random.nextInt(height)
            assertEquals(y * 10000 + x, cache.pixel(x, y))
        }
    }
    @Test fun upwardBilinearSamplingLoadsOneTileWhenRoiFitsBudget() {
        var reads = 0
        val width = 200; val height = 160
        val cache = PixelRowCache(0, 0, width, height, 262144) { y, rows, dst ->
            reads++
            for (dy in 0 until rows) for (x in 0 until width) dst[dy * width + x] = x + y + dy
        }
        for (y in 158 downTo 1) for (x in 1 until 198) {
            cache.pixel(x, y); cache.pixel(x + 1, y)
            cache.pixel(x, y + 1); cache.pixel(x + 1, y + 1)
        }
        assertEquals(1, reads)
    }
    @Test fun finalPartialTileAndMemoryBudgetAreRespected() {
        val sizes = mutableListOf<Int>()
        val cache = PixelRowCache(0, 0, 7, 8, 21) { y, rows, dst ->
            assertEquals(21, dst.size); sizes += rows
            for (i in 0 until rows * 7) dst[i] = y * 7 + i
        }
        assertEquals(0, cache.pixel(0, 0))
        assertEquals(21, cache.pixel(0, 3))
        assertEquals(55, cache.pixel(6, 7))
        assertEquals(listOf(3, 3, 2), sizes)
        try { cache.pixel(7, 0); fail("must reject") } catch (_: IllegalArgumentException) { }
    }
}
