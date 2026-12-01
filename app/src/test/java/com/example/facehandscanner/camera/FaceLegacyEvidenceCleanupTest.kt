package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.io.File

class FaceLegacyEvidenceCleanupTest {
    @Test fun removesOnlyExplicitLegacyFaceEvidenceAndIsIdempotent() {
        val root=Files.createTempDirectory("face-cleanup-test").toFile()
        try {
            val files=File(root,"files").apply { mkdir() };val noBackup=File(root,"no_backup").apply { mkdir() }
            val evidence=listOf(File(files,"face_diagnostics/sample.txt"),File(files,"face-diagnostics.enabled"),File(noBackup,"face_evidence/latest/report.txt"))
            val keep=listOf(File(files,"face_captures/accepted.txt"),File(files,"hand_captures/accepted.txt"),File(files,"hand_capture_diagnostic/latest/report.txt"),File(noBackup,"other.txt"))
            (evidence+keep).forEach { checkNotNull(it.parentFile).mkdirs();it.writeText("fixture") }
            assertTrue(FaceLegacyEvidenceCleanup.remove(files,noBackup))
            assertTrue(evidence.none { it.exists() });assertTrue(keep.all { it.readText()=="fixture" })
            assertTrue(FaceLegacyEvidenceCleanup.remove(files,noBackup))
            assertTrue(keep.all { it.isFile })
        } finally { root.deleteRecursively() }
    }
}
