package com.example.facehandscanner.camera
import java.nio.file.Files
import java.io.File
import org.junit.Assert.*
import org.junit.Test
class FaceOccEvidenceTriggerTest {
 @Test fun clearPreservesArmAndExistingCompletedEvidence() {
  val dir=Files.createTempDirectory("faceocc-arm").toFile()
  try {
   val arm=File(dir,"arm").apply { writeText("") }
   val result=File(dir,"result.json").apply { writeText("completed-old") }
   repeat(2) { assertFalse(FaceOccEvidenceTrigger.consume(arm,FaceOccRules.State.CLEAR)) }
   assertTrue(arm.isFile);assertEquals("completed-old",result.readText())
  } finally { dir.deleteRecursively() }
 }
 @Test fun clearThenEachRejectedStateClaimsExactlyOneExport() {
  for(state in listOf(FaceOccRules.State.UNAVAILABLE,FaceOccRules.State.OCCLUDED)) {
   val dir=Files.createTempDirectory("faceocc-arm").toFile()
   try {
    val arm=File(dir,"arm").apply { writeText("") };var calls=0
    fun attempt(s:FaceOccRules.State) { if(FaceOccEvidenceTrigger.consume(arm,s)) calls++ }
    attempt(FaceOccRules.State.CLEAR);assertEquals(0,calls);assertTrue(arm.exists())
    attempt(state);assertEquals(1,calls);assertFalse(arm.exists())
    attempt(state);assertEquals(1,calls)
    arm.writeText("");attempt(state);assertEquals(2,calls)
   } finally { dir.deleteRecursively() }
  }
 }
 @Test fun absentOrDirectoryMarkerDoesNotAuthorizeExport() {
  val dir=Files.createTempDirectory("faceocc-arm").toFile()
  try {
   assertFalse(FaceOccEvidenceTrigger.consume(File(dir,"missing"),FaceOccRules.State.UNAVAILABLE))
   assertFalse(FaceOccEvidenceTrigger.consume(dir,FaceOccRules.State.OCCLUDED));assertTrue(dir.isDirectory)
  } finally { dir.deleteRecursively() }
 }
}
