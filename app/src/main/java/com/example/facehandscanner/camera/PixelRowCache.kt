package com.example.facehandscanner.camera

/** Fixed, aligned row tiles. Reads exactly the same pixels without repeatedly reloading
 * the ROI when palm sampling walks upward through the image. At most maxPixels ints.
 */
internal class PixelRowCache(
    private val left: Int,
    private val top: Int,
    private val width: Int,
    private val height: Int,
    maxPixels: Int,
    private val readRows: (startY: Int, rows: Int, destination: IntArray) -> Unit
) {
    init { require(width > 0 && height > 0 && maxPixels >= width) }
    private val rowsPerTile = (maxPixels / width).coerceAtMost(height)
    private val pixels = IntArray(width * rowsPerTile)
    private var cachedTop = -1
    private var cachedRows = 0

    fun pixel(x: Int, y: Int): Int {
        require(x >= left && x < left + width && y >= top && y < top + height)
        val startY = top + ((y - top) / rowsPerTile) * rowsPerTile
        if (cachedTop != startY) {
            cachedRows = minOf(rowsPerTile, top + height - startY)
            readRows(startY, cachedRows, pixels)
            cachedTop = startY
        }
        return pixels[(y - cachedTop) * width + x - left]
    }
}
