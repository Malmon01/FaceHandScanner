package com.example.facehandscanner.camera

/** Pure planning only; never configures live capture or changes acceptance rules. */
internal object HandSizeTestPlan {
    fun dimensions(width: Int, height: Int, edge: Int?): Pair<Int, Int> {
        val scale = edge?.let { minOf(1.0, it.toDouble() / maxOf(width, height)) } ?: 1.0
        return maxOf(1, kotlin.math.round(width * scale).toInt()) to
            maxOf(1, kotlin.math.round(height * scale).toInt())
    }

    fun groups(width: Int, height: Int): List<List<Int?>> {
        require(width > 0 && height > 0)
        val cropWidth = (width * 0.65f).toInt().coerceIn(1, width)
        val cropHeight = (height * 0.65f).toInt().coerceIn(1, height)
        // Include crop and rotated dimensions, not just the full-frame dimensions.
        return listOf<Int?>(640, 480, 320, 256, 224, 192).groupBy { edge ->
            listOf(
                dimensions(width, height, edge),
                dimensions(cropWidth, cropHeight, edge),
                dimensions(height, width, edge)
            )
        }.values.toList()
    }

    fun order(edges: List<Int?>, offset: Int, round: Int): List<Int?> {
        require(edges.isNotEmpty() && round >= 0)
        val shift = Math.floorMod(offset + round / 2, edges.size)
        val rotated = edges.drop(shift) + edges.take(shift)
        return if (round % 2 == 0) rotated else rotated.reversed()
    }
}
