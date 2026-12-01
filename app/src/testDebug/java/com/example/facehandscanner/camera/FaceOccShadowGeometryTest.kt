package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test
import java.io.DataInputStream
import kotlin.math.abs
import java.util.concurrent.CancellationException
internal class FaceOccShadowGeometryTest {
 private val five=listOf(p(70,80),p(170,80),p(120,130),p(90,170),p(150,170))
 private fun p(x:Int,y:Int)=FaceOccShadowGeometry.Point(x.toDouble(),y.toDouble())
 private fun input(w:Int,h:Int,a:FaceOccShadowGeometry.Alignment,active:()->Unit={}):FloatArray =
  FaceOccShadowGeometry.tensor(w,h,a,{ y,row -> for(x in row.indices) row[x]=(((x*7+y*3)%256) shl 16) or (((x*13+y*5)%256) shl 8) or ((x+y*11)%256) },active)
 @Test fun originalPosAlignmentMatchesPythonReference() {
  val a=FaceOccShadowGeometry.alignment(listOf(p(100,150),p(220,146),p(160,210),p(120,260),p(205,263)),480)
  assertEquals(0.6593709806810284,a.scale,1e-10);assertEquals(20.998440995113327,a.dx,1e-9);assertEquals(-1.013789559789302,a.dy,1e-9)
 }
 @Test fun originalOpenCvSamplingMatchesWithinOneRgbQuantizationStep() {
  DataInputStream(checkNotNull(javaClass.getResourceAsStream("/faceocc_shadow_reference.bin"))).use { reference ->
  run { val a=FaceOccShadowGeometry.Alignment(1.0,0.0,0.0);val actual=input(320,480,a);var worst=0;for(v in actual) worst=maxOf(worst,abs(Math.round(v*255f)-reference.readUnsignedByte()));assertTrue("Scalar vs OpenCV max RGB difference=$worst",worst<=1) }
  run { val a=FaceOccShadowGeometry.Alignment(2.3,60.7,22.3);val actual=input(64,96,a);var worst=0;for(v in actual) worst=maxOf(worst,abs(Math.round(v*255f)-reference.readUnsignedByte()));assertTrue("Scalar vs OpenCV max RGB difference=$worst",worst<=1) }
  run { val a=FaceOccShadowGeometry.Alignment(0.6593709806810284,20.998440995113327,-1.013789559789302);val actual=input(320,480,a);var worst=0;for(v in actual) worst=maxOf(worst,abs(Math.round(v*255f)-reference.readUnsignedByte()));assertTrue("Scalar vs OpenCV max RGB difference=$worst",worst<=1) }
  assertEquals(-1,reference.read())
  }
 }
 @Test fun rgbChannelsAndNormalizationArePreserved() {
  val t=input(320,480,FaceOccShadowGeometry.Alignment(1.0,0.0,0.0));val i=10*256+20
  assertEquals(170/255f,t[i],0f);assertEquals(54/255f,t[65536+i],0f);assertEquals(130/255f,t[131072+i],0f)
 }
 @Test fun localNonvisibilityDoesNotBecomeWholeFaceOcclusion() {
  val patches=FaceOccShadowGeometry.patches(five,listOf(p(80,140),p(160,140)))
  assertEquals(6,patches.size);assertTrue(patches.none { it.name.contains("jaw") })
  val logits=FloatArray(65536) { i -> if(patches.first().contains((i%256).toDouble(),(i/256).toDouble())) -1f else 1f }
  val r=FaceOccShadowGeometry.measure(logits,FaceOccShadowGeometry.Alignment(1.0,0.0,0.0),patches,256,256)
  assertEquals(1.0,r.first().ratio!!,0.0);r.drop(1).forEach { assertEquals(0.0,it.ratio!!,0.0) }
 }
 @Test fun missingCheeksAreNotInventedAndNoSamplesIsUnknown() {
  val patches=FaceOccShadowGeometry.patches(five,emptyList());assertEquals(4,patches.size)
  val r=FaceOccShadowGeometry.measure(FloatArray(65536),FaceOccShadowGeometry.Alignment(1.0,-1000.0,0.0),patches,256,256)
  assertTrue(r.all { it.samples==0 && it.ratio==null })
 }
 @Test fun invalidLandmarksAndNonfiniteOutputAreNotClear() {
  assertThrows(IllegalArgumentException::class.java) { FaceOccShadowGeometry.patches(listOf(five[0],five[0])+five.drop(2),emptyList()) }
  assertThrows(IllegalArgumentException::class.java) { FaceOccShadowGeometry.measure(FloatArray(65536) { Float.NaN },FaceOccShadowGeometry.Alignment(1.0,0.0,0.0),emptyList(),256,256) }
 }
 @Test fun cancellationStopsInputWork() {
  var checks=0
  assertThrows(CancellationException::class.java) { input(320,480,FaceOccShadowGeometry.Alignment(1.0,0.0,0.0)) { if(++checks==3) throw CancellationException() } }
  assertEquals(3,checks)
 }
 @Test fun cancellationStopsMeasurement() {
  var checks=0
  assertThrows(CancellationException::class.java) { FaceOccShadowGeometry.measure(FloatArray(65536),FaceOccShadowGeometry.Alignment(1.0,0.0,0.0),emptyList(),256,256) { if(++checks==2) throw CancellationException() } }
  assertEquals(2,checks)
 }
 @Test fun confirmedGlassesFrameIsDroppedOnlyFromCheekCountsNeverMadeVisible() {
  val patches=FaceOccShadowGeometry.patches(five,listOf(p(80,140),p(160,140)))
  val a=FaceOccShadowGeometry.Alignment(1.0,0.0,0.0)
  val logits=FloatArray(65536) { i -> if(i/256 in 125..135) -1f else 1f } // a dark frame row band
  val plain=FaceOccShadowGeometry.measure(logits,a,patches,256,256)
  val glasses=FaceOccShadowGeometry.measure(logits,a,patches,256,256,excluded={ name,_,y -> name.startsWith("cheek_") && y in 125.0..135.0 })
  for(name in listOf("cheek_image_left_patch","cheek_image_right_patch")) {
   val before=plain.single { it.name==name };val after=glasses.single { it.name==name }
   assertTrue(before.nonvisible>0);assertEquals(0,after.nonvisible);assertTrue(after.samples<before.samples)
  }
  // Non-cheek patches are untouched even inside the excluded band.
  assertEquals(plain.filterNot { it.name.startsWith("cheek_") },glasses.filterNot { it.name.startsWith("cheek_") })
 }
}
