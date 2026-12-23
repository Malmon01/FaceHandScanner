package com.example.facehandscanner.core

import com.example.facehandscanner.camera.HandCaptureHelp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class StorageFullTest {
    @Test fun lowSpaceRequiresAnError() {
        assertFalse(StorageFull.causedBy(null, 0))
        assertTrue(StorageFull.causedBy(IOException("write failed"), 0))
        assertTrue(StorageFull.causedBy(IOException("write failed"), StorageFull.LOW_BYTES - 1))
        assertFalse(StorageFull.causedBy(IOException("write failed"), StorageFull.LOW_BYTES))
    }

    @Test fun recognizesNoSpaceInCauseChain() {
        assertTrue(StorageFull.causedBy(IOException("ENOSPC"), Long.MAX_VALUE))
        assertTrue(StorageFull.causedBy(IOException("outer", IOException("No space left")), Long.MAX_VALUE))
    }

    @Test fun onlyStorageMessageChangesTheHeading() {
        assertEquals(StorageFull.TITLE, StorageFull.titleFor(StorageFull.MESSAGE, "other"))
        assertEquals("other", StorageFull.titleFor("blurred", "other"))
    }

    @Test fun usesStorageHelpForStorageMessage() {
        assertEquals(StorageFull.HELP, HandCaptureHelp.forReason(StorageFull.MESSAGE))
    }
}
