package com.example.facehandscanner.camera

/** Owned RGB search region retaining the original upright coordinate space. */
internal class FaceRegionPixels private constructor(
    override val width: Int, override val height: Int,
    private val region: FacePixelRegion, private val pixels: IntArray
) : FacePixelSource {
    override fun rgb(x: Int, y: Int): Int {
        require(x in region.left until region.right && y in region.top until region.bottom)
        return pixels[(y - region.top) * region.width() + x - region.left]
    }
    override fun readRgbRow(left: Int, y: Int, count: Int, destination: IntArray) {
        require(left >= region.left && left + count <= region.right && y in region.top until region.bottom)
        pixels.copyInto(destination, 0, (y - region.top) * region.width() + left - region.left,
            (y - region.top) * region.width() + left - region.left + count)
    }
    companion object {
        fun copy(source: FacePixelSource, region: FacePixelRegion): FaceRegionPixels {
            require(region.left >= 0 && region.top >= 0 && region.right <= source.width && region.bottom <= source.height)
            require(region.width() > 0 && region.height() > 0)
            val pixels = IntArray(Math.multiplyExact(region.width(), region.height()))
            val row = IntArray(region.width())
            for (y in region.top until region.bottom) {
                source.readRgbRow(region.left, y, row.size, row)
                row.copyInto(pixels, (y - region.top) * row.size)
            }
            return FaceRegionPixels(source.width, source.height, region, pixels)
        }
    }
}
