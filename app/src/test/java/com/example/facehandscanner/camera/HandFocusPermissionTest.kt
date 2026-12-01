package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class HandFocusPermissionTest {
    @Test fun preparedAcquisitionNeedsFreshPostFocusPoseButNoTimedHold() {
        val p = HandFocusPermission()
        p.begin(1000)
        p.afterFocus(1500)
        p.observePreparedFrame(1400,true,1600)
        assertFalse(p.canCapture(1400,1600))
        p.observePreparedFrame(1600,false,1700)
        assertFalse(p.canCapture(1600,1700))
        p.observePreparedFrame(1700,true,1800)
        assertTrue(p.canCapture(1700,1800))
        assertFalse(p.canCapture(1000,1800))
        assertTrue(p.expire(1700+HandLivePolicy.MAX_IMAGE_AGE_MS+1))
        assertFalse(p.canCapture(1700,2700))
        p.observePreparedFrame(3000,true,2900)
        assertFalse(p.canCapture(3000,2900))
        p.observePreparedFrame(1700,true,3000)
        assertFalse(p.canCapture(1700,3000))
    }
    @Test fun ageIsMeasuredFromImageRatherThanDeliveryOrFocusCompletion() {
        val permission = HandFocusPermission()
        permission.begin(1000)
        val deadline=1000+HandLivePolicy.MAX_IMAGE_AGE_MS
        assertTrue(permission.canCapture(1000,deadline))
        assertTrue(permission.expire(deadline+1))
        assertFalse(permission.canCapture(1000,deadline+1))
        assertFalse(permission.expire(deadline+100))
    }

    @Test fun preFocusImageDeliveredAfterFocusCannotRestorePermission() {
        val permission = HandFocusPermission()
        permission.begin(1000)
        permission.afterFocus(1500)
        permission.observe(1400,true,true,1600)
        assertFalse(permission.canCapture(1400,1600))
        permission.observe(1600,true,false,1700)
        assertFalse(permission.canCapture(1600,1700))
        permission.observe(2100,true,true,2200)
        assertTrue(permission.canCapture(2100,2200))
    }

    @Test fun badPoseRequiresANewHoldEvenIfTheNextPoseIsOpen() {
        val permission = HandFocusPermission()
        permission.begin(1000)
        permission.observe(1200,false,false,1300)
        permission.observe(1400,true,false,1500)
        assertFalse(permission.canCapture(1400,1500))
        permission.observe(2000,true,true,2100)
        assertTrue(permission.canCapture(2000,2100))
        assertFalse(permission.canCapture(1400,2100))
    }

    @Test fun expiredPermissionNeedsNewStabilityAndCannotUseStaleOrFutureImages() {
        val permission = HandFocusPermission()
        permission.begin(1000)
        assertTrue(permission.expire(2600)) // well outside the image-age window
        permission.observe(2600,true,false,2700)
        assertFalse(permission.canCapture(2600,2700))
        permission.observe(3100,true,true,3200)
        assertTrue(permission.canCapture(3100,3200))
        permission.observe(1000,true,true,3300)
        assertFalse(permission.canCapture(1000,3300))
        permission.observe(4000,true,true,3900)
        assertFalse(permission.canCapture(4000,3900))
    }
}
