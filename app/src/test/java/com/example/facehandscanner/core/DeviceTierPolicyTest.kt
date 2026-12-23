package com.example.facehandscanner.core

import org.junit.Assert.*
import org.junit.Test

class DeviceTierPolicyTest {
    @Test fun onlyLowTierReleasesPhotoModels() {
        assertTrue(DeviceTierPolicy.releasePhotoModels(DeviceTier.LOW))
        assertFalse(DeviceTierPolicy.releasePhotoModels(DeviceTier.MID))
        assertFalse(DeviceTierPolicy.releasePhotoModels(DeviceTier.HIGH))
    }
    private val gib=1024L*1024*1024
    private val mib=1024L*1024
    private fun tier(is64Bit: Boolean,ram: Long,heap: Long,cpu: Int,lowRam: Boolean)=
        DeviceTierPolicy.classify(is64Bit,ram,heap,cpu,lowRam)

    @Test fun thirtyTwoBitDevicesAreLowAndNeverAllocateTheAuxiliaryModel() {
        assertEquals(DeviceTier.LOW,tier(false,8*gib,gib,8,false))
        // The test phone: armeabi-v7a, 2838688 kB RAM, 256 MiB heap, 8 cores.
        assertEquals(DeviceTier.LOW,tier(false,2838688L*1024,256*mib,8,false))
        assertFalse(DeviceTierPolicy.parallelHandVerification(DeviceTier.LOW))
    }
    @Test fun physicalMemoryAndUnknownMemoryCannotBeReplacedByALargeHeap() {
        assertEquals(DeviceTier.LOW,tier(true,2*gib,gib,8,false))
        assertEquals(DeviceTier.LOW,tier(true,0,gib,8,false))
    }
    @Test fun parallelVerificationKeepsThePreviousResourceConditions() {
        assertEquals(DeviceTier.HIGH,tier(true,4*gib,256*mib,4,false))
        assertTrue(DeviceTierPolicy.parallelHandVerification(DeviceTier.HIGH))
        assertNotEquals(DeviceTier.HIGH,tier(true,4*gib,128*mib,4,false))
        assertNotEquals(DeviceTier.HIGH,tier(true,4*gib,gib,2,false))
        assertNotEquals(DeviceTier.HIGH,tier(true,4*gib,gib,8,true))
        assertFalse(DeviceTierPolicy.parallelHandVerification(DeviceTier.MID))
    }
    @Test fun midTierSitsBetweenThreeAndFourGib() {
        assertEquals(DeviceTier.MID,tier(true,3*gib,192*mib,8,false))
        assertEquals(DeviceTier.LOW,tier(true,3*gib,128*mib,8,false))
        assertEquals(DeviceTier.LOW,tier(true,3*gib,gib,2,false))
        assertEquals(DeviceTier.LOW,tier(true,3*gib,gib,8,true))
    }
    @Test fun debugOverrideCanOnlyLowerTheMeasuredTier() {
        assertEquals(DeviceTier.LOW,DeviceTierPolicy.effective(DeviceTier.HIGH,DeviceTier.LOW))
        assertEquals(DeviceTier.MID,DeviceTierPolicy.effective(DeviceTier.HIGH,DeviceTier.MID))
        assertEquals(DeviceTier.LOW,DeviceTierPolicy.effective(DeviceTier.LOW,DeviceTier.HIGH))
        assertEquals(DeviceTier.MID,DeviceTierPolicy.effective(DeviceTier.MID,null))
        assertNull(DeviceTierPolicy.parseOverride(""))
        assertNull(DeviceTierPolicy.parseOverride("LOW"))
        assertEquals(DeviceTier.LOW,DeviceTierPolicy.parseOverride("low"))
    }
    @Test fun faceParserThreadsKeepTheExistingRule() {
        assertEquals(4,DeviceTierPolicy.faceParserThreads(0,8))
        assertEquals(1,DeviceTierPolicy.faceParserThreads(0,2))
        assertEquals(2,DeviceTierPolicy.faceParserThreads(2,8))
        assertEquals(4,DeviceTierPolicy.faceParserThreads(3,4))
    }
}
