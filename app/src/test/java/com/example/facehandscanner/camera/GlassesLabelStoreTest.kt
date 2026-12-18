package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.io.File

class GlassesLabelStoreTest {
    private fun temp() = Files.createTempDirectory("glasses-label-test").toFile()

    @Test fun modeRoundTrip() {
        val dir = temp()
        assertFalse(GlassesLabelStore.isOn(dir))
        GlassesLabelStore.setOn(dir, true)
        assertTrue(GlassesLabelStore.isOn(dir))
        GlassesLabelStore.setOn(dir, false)
        assertFalse(GlassesLabelStore.isOn(dir))
    }

    @Test fun copiesFilesWritesFieldsAndRelabelsWithoutPruning() {
        val root = temp(); val source = File(root, "source").apply { mkdirs() }
        repeat(3) { index ->
            val stem = "photo$index"
            File(source, "$stem.jpg").writeBytes(byteArrayOf(1, 2))
            File(source, "$stem.txt").writeText("message")
            File(source, "$stem.log.txt").writeText("log")
            assertTrue(GlassesLabelStore.label(root, "source", stem, GlassesLabelStore.Label.CLEAR, "saved", null, 42))
        }
        val output = File(root, GlassesLabelStore.DIR)
        assertTrue(File(output, "photo0.jpg").exists())
        assertTrue(File(output, "photo0.txt").exists())
        assertTrue(File(output, "photo0.log.txt").exists())
        assertEquals("{\"schema\":1,\"stem\":\"photo0\",\"sourceDir\":\"source\",\"label\":\"eyes_clear\"," +
            "\"appOutcome\":\"saved\",\"appMessage\":null,\"labeledAtMs\":42}", File(output, "photo0.label.json").readText())
        assertTrue(GlassesLabelStore.label(root, "source", "photo0", GlassesLabelStore.Label.UNCLEAR, "rejected", "แสง \"ทับ\"\nตา", 43))
        assertEquals("{\"schema\":1,\"stem\":\"photo0\",\"sourceDir\":\"source\",\"label\":\"eyes_unclear\"," +
            "\"appOutcome\":\"rejected\",\"appMessage\":\"แสง \\\"ทับ\\\"\\nตา\",\"labeledAtMs\":43}",
            File(output, "photo0.label.json").readText())
        assertEquals(3, output.listFiles { f -> f.name.endsWith(".jpg") }!!.size)
        assertEquals(3, output.listFiles { f -> f.name.endsWith(".label.json") }!!.size)
    }

    @Test fun missingJpgReturnsFalseWithoutJson() {
        val root = temp(); File(root, "source").mkdirs()
        assertFalse(GlassesLabelStore.label(root, "source", "missing", GlassesLabelStore.Label.CLEAR, "saved", null))
        assertFalse(File(root, GlassesLabelStore.DIR).exists())
    }
}
