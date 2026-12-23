package com.example.facehandscanner.core

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.example.facehandscanner.BuildConfig

/** One device class for both scan modes, so face and hand never size their work differently. */
enum class DeviceTier { LOW, MID, HIGH }

internal data class DeviceProfile(
    val is64Bit: Boolean,
    val totalRam: Long,
    val heapLimit: Long,
    val cpuCount: Int,
    val isLowRam: Boolean,
    val measuredTier: DeviceTier,
    val tier: DeviceTier
) {
    fun describe() = "tier=$tier measured=$measuredTier is64Bit=$is64Bit ramMb=${totalRam shr 20} " +
        "heapMb=${heapLimit shr 20} cpu=$cpuCount lowRam=$isLowRam"
}

internal object DeviceTierPolicy {
    private const val GIB = 1024L * 1024 * 1024
    private const val MIB = 1024L * 1024

    /** Release photo models after each capture only on LOW tier devices. */
    fun releasePhotoModels(tier: DeviceTier) = tier == DeviceTier.LOW

    // 32-bit address space and physical RAM constrain native models independently of the Java heap,
    // and an unknown RAM reading is treated as the smallest device.
    fun classify(is64Bit: Boolean, totalRam: Long, heapLimit: Long, cpuCount: Int, isLowRam: Boolean): DeviceTier = when {
        is64Bit && totalRam >= 4 * GIB && heapLimit >= 256 * MIB && cpuCount >= 4 && !isLowRam -> DeviceTier.HIGH
        is64Bit && totalRam >= 3 * GIB && heapLimit >= 192 * MIB && cpuCount >= 4 && !isLowRam -> DeviceTier.MID
        else -> DeviceTier.LOW
    }

    /** A Debug override may only lower the tier; raising it would allocate models the device cannot hold. */
    fun effective(measured: DeviceTier, requested: DeviceTier?): DeviceTier =
        if (requested != null && requested < measured) requested else measured

    fun parseOverride(value: String): DeviceTier? = when (value) {
        "low" -> DeviceTier.LOW
        "mid" -> DeviceTier.MID
        "high" -> DeviceTier.HIGH
        else -> null
    }

    /** The optional third hand model runs only where the earlier SIGBUS path cannot recur. */
    fun parallelHandVerification(tier: DeviceTier) = tier == DeviceTier.HIGH

    /** Thread count follows cores, not RAM: the existing measured rule is kept for every tier. */
    fun faceParserThreads(requested: Int, cpuCount: Int) =
        requested.takeIf { it in listOf(1, 2, 4) } ?: if (cpuCount >= 4) 4 else 1
}

internal object DeviceProfiles {
    @Volatile private var cached: DeviceProfile? = null

    fun current(context: Context): DeviceProfile = cached ?: synchronized(this) {
        cached ?: read(context.applicationContext).also {
            cached = it
            Log.i("DeviceTier", it.describe())
        }
    }

    private fun read(context: Context): DeviceProfile {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val totalRam = runCatching {
            ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }.totalMem
        }.getOrDefault(0L)
        val is64Bit = android.os.Process.is64Bit()
        val heapLimit = Runtime.getRuntime().maxMemory()
        val cpuCount = Runtime.getRuntime().availableProcessors()
        val isLowRam = manager?.isLowRamDevice ?: true
        val measured = DeviceTierPolicy.classify(is64Bit, totalRam, heapLimit, cpuCount, isLowRam)
        val tier = DeviceTierPolicy.effective(measured, DeviceTierPolicy.parseOverride(BuildConfig.DEVICE_TIER))
        return DeviceProfile(is64Bit, totalRam, heapLimit, cpuCount, isLowRam, measured, tier)
    }
}
