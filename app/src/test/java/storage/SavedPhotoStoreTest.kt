package com.example.facehandscanner.storage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedPhotoStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private val files get() = temp.root
    private val store get() = SavedPhotoStore(files)

    private fun write(path: String, text: String = "x", time: Long = 1_000_000L) = File(files, path).apply {
        parentFile!!.mkdirs(); writeText(text); setLastModified(time)
    }

    @Test fun `lists complete faces newest first`() {
        write("face_captures/face_old/face.png", time = 1_000_000L)
        write("face_captures/face_new/face.png", time = 9_000_000L)
        write("face_captures/face_empty/face.png", text = "")
        write("face_captures/.staging/a/face.png")
        write("face_captures/other/face.png")
        assertEquals(listOf("face_new", "face_old"), store.faces().map { it.directory.name })
    }

    @Test fun `missing folders are empty and can be cleared`() {
        assertTrue(store.faces().isEmpty()); assertFalse(store.hasAnyFile()); assertTrue(store.deleteAll())
    }

    @Test fun `deletes only the chosen face`() {
        write("face_captures/face_a/face.png"); val other = write("face_captures/face_b/face.png")
        assertTrue(store.deleteFace(store.faces().first { it.directory.name == "face_a" }))
        assertFalse(File(files, "face_captures/face_a").exists()); assertTrue(other.exists())
    }

    @Test fun `refuses folders that are not saved faces`() {
        for (path in listOf("hand_captures/face_a/face.png", "face_captures/other/face.png", "face_captures/face_a/face_b/face.png")) {
            val file = write(path)
            assertFalse(path, store.deleteFace(SavedPhotoStore.SavedFacePhoto(file.parentFile!!, file, 0)))
            assertTrue(path, file.exists())
        }
    }

    @Test fun `delete all clears both folders and nothing else`() {
        listOf("face_captures/face_a/face.png", "face_captures/.staging/b/face.png", "hand_captures/right_1.jpg",
            "hand_captures/right_1.jpg.quality.json", "hand_captures/palms/right_1.jpg", "hand_captures/.pending/c.jpg").forEach { write(it) }
        val kept = write("hand_debug_saved/keep.jpg"); val setting = write("memtest.txt")
        assertTrue(store.hasAnyFile()); assertTrue(store.deleteAll())
        assertFalse(store.hasAnyFile())
        assertEquals(0, File(files, "face_captures").list()!!.size); assertEquals(0, File(files, "hand_captures").list()!!.size)
        assertTrue(kept.exists()); assertTrue(setting.exists())
    }

    @Test fun `a file the lists cannot read still counts`() {
        write("hand_captures/.pending/broken.jpg")
        assertTrue(store.faces().isEmpty()); assertTrue(store.hasAnyFile())
    }
}
