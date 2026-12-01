package com.example.facehandscanner.camera
import org.junit.Test
import org.junit.Assert.*
import com.example.facehandscanner.camera.FaceOccShadowGeometry.Point
class FaceOccPixelFootprintTest {
 private fun line(a:Point,b:Point)=listOf(a,b)
 @Test fun verticalAndHorizontalFootprintDistances() {
  assertEquals(1.5,FaceOccBoundaryEvidence.depthToPixelCell(line(Point(0.0,-10.0),Point(0.0,10.0)),2.0,0.0),1e-10)
  assertEquals(1.5,FaceOccBoundaryEvidence.depthToPixelCell(line(Point(-10.0,0.0),Point(10.0,0.0)),0.0,2.0),1e-10)
 }
 @Test fun intersectsAndDegenerateSegments() {
  assertEquals(0.0,FaceOccBoundaryEvidence.depthToPixelCell(line(Point(-2.0,0.0),Point(2.0,0.0)),0.0,0.0),0.0)
  assertEquals(kotlin.math.sqrt(.5),FaceOccBoundaryEvidence.depthToPixelCell(line(Point(1.0,1.0),Point(1.0,1.0)),0.0,0.0),1e-10)
 }
 @Test fun obliqueCellUsesActualGeometryNotFixedDiagonalRadius() {
  assertEquals(1/kotlin.math.sqrt(2.0),FaceOccBoundaryEvidence.depthToPixelCell(line(Point(-10.0,12.0),Point(12.0,-10.0)),0.0,0.0),1e-10)
  assertEquals(1.0,FaceOccBoundaryEvidence.depthToPixelCell(line(Point(1.5,-10.0),Point(1.5,10.0)),0.0,0.0),1e-10)
  assertTrue(FaceOccBoundaryEvidence.depthToPixelCell(line(Point(1.5001,-10.0),Point(1.5001,10.0)),0.0,0.0)>1)
 }
}
