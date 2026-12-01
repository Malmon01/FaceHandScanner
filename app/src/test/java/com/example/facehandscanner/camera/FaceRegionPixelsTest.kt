package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceRegionPixelsTest {
    @Test fun snapshotOwnsPixelsAndPreservesOriginalCoordinates() {
        var value = 0x123456
        val source = object : FacePixelSource {
            override val width = 8; override val height = 6
            override fun rgb(x: Int, y: Int) = value + x + y
        }
        val snapshot = FaceRegionPixels.copy(source, FacePixelRegion(2, 1, 6, 5))
        value = 0
        assertEquals(8, snapshot.width); assertEquals(6, snapshot.height)
        assertEquals(0x123456 + 3, snapshot.rgb(2, 1))
        val row = IntArray(2); snapshot.readRgbRow(3, 2, 2, row)
        assertArrayEquals(intArrayOf(0x123456+5, 0x123456+6), row)
        assertThrows(IllegalArgumentException::class.java) { snapshot.rgb(1, 1) }
    }
    @Test fun snapshotAndLiveSourceProduceIdenticalModelInput() {
        val source = object : FacePixelSource {
            override val width = 100; override val height = 100
            override fun rgb(x: Int, y: Int) = ((x*2) shl 16) or ((y*2) shl 8) or (x+y)
        }
        val search = FacePixelRegion(10, 20, 90, 95)
        val head = FacePixelRegion(15, 25, 85, 90)
        val snapshot = FaceRegionPixels.copy(source, search)
        assertArrayEquals(FacePixelSampling.accessoryTensor(source, head), FacePixelSampling.accessoryTensor(snapshot, head), 0f)
        assertArrayEquals(FacePixelSampling.rgbTensor(source, search, 64, 48), FacePixelSampling.rgbTensor(snapshot, search, 64, 48), 0f)
    }
}
