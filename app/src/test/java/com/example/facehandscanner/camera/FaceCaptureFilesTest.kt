package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.CancellationException

class FaceCaptureFilesTest {
    @Test fun successfulSetBecomesVisibleAsOneCompleteDirectory() {
        val temp=Files.createTempDirectory("face-store").toFile()
        try {
            val root=java.io.File(temp,"captures")
            val saved=FaceCaptureFiles.commit(root,FaceSavePermit()){_,file->
                assertFalse(root.listFiles()!!.any{it.name.startsWith("face_")})
                file.writeBytes(byteArrayOf(1,2,3))
            }
            assertEquals(listOf("face.png"),saved.directory.listFiles()!!.map{it.name})
            assertTrue(saved.face.isFile)
            saved.delete(); assertFalse(saved.directory.exists())
        } finally {temp.deleteRecursively()}
    }
    @Test fun cancelledPermitCannotWriteAnyPhotoOrEvenCreateRoot() {
        val temp=Files.createTempDirectory("face-store").toFile()
        try {
            val root=java.io.File(temp,"captures"); val permit=FaceSavePermit(); permit.cancel()
            assertThrows(CancellationException::class.java){FaceCaptureFiles.commit(root,permit){_,_->fail("No write allowed")}}
            assertFalse(root.exists())
        } finally {temp.deleteRecursively()}
    }
    @Test fun encodingFailureRemovesEveryPartialPhotoAndKeepsExistingSets() {
        val temp=Files.createTempDirectory("face-store").toFile()
        try {
            val existing=java.io.File(temp,"face_existing/keep.jpg").apply{parentFile.mkdirs();writeText("accepted")}
            assertThrows(IllegalStateException::class.java){FaceCaptureFiles.commit(temp,FaceSavePermit()){_,file->
                file.writeText("partial"); error("encoding failed")
            }}
            assertEquals(listOf(existing),temp.walkTopDown().filter{it.isFile}.toList())
        } finally {temp.deleteRecursively()}
    }
    @Test fun cancellingDuringEncodingCannotCommitOrRetainPhotos() {
        val temp=Files.createTempDirectory("face-store").toFile()
        try {
            val permit=FaceSavePermit()
            assertThrows(CancellationException::class.java){FaceCaptureFiles.commit(temp,permit){name,file->
                file.writeText("pixels"); if(name=="face.png") permit.cancel()
            }}
            assertTrue(temp.walkTopDown().none{it.isFile})
        } finally {temp.deleteRecursively()}
    }
    @Test fun emptyEncodedFaceCannotBeCommitted() {
        val temp=Files.createTempDirectory("face-store").toFile()
        try {
            assertThrows(IllegalStateException::class.java){FaceCaptureFiles.commit(temp,FaceSavePermit()){_,file->file.createNewFile()}}
            assertTrue(temp.walkTopDown().none{it.isFile})
        } finally {temp.deleteRecursively()}
    }
}
