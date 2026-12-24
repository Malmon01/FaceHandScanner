package com.example.facehandscanner.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ConsentStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private fun store(version: Int = 1, dir: File = temp.root) = ConsentStore(dir, version)

    @Test fun `nothing given`() { assertNull(store().givenAt()); assertTrue(store().withdraw()) }

    @Test fun `given consent is read back and can be renewed`() {
        assertTrue(store().give(5_000)); assertEquals(5_000L, store().givenAt())
        assertTrue(store().give(9_000)); assertEquals(9_000L, store().givenAt())
        assertEquals(listOf("consent.properties"), temp.root.list()!!.toList())
    }

    @Test fun `a new policy version asks again`() { store(1).give(5_000); assertNull(store(2).givenAt()) }

    @Test fun `damaged files are not consent`() {
        for (text in listOf("", "version=1", "givenAt=5", "version=1\ngivenAt=x", "version=1\ngivenAt=0", "\\u00zz")) {
            File(temp.root, "consent.properties").writeText(text); assertNull(text, store().givenAt())
        }
    }

    @Test fun `withdraw ends consent`() { store().give(5_000); assertTrue(store().withdraw()); assertNull(store().givenAt()) }

    @Test fun `give reports a failed write`() {
        val blocker = temp.newFile("blocker")
        assertFalse(store(dir = File(blocker, "files")).give(5_000))
    }
}
