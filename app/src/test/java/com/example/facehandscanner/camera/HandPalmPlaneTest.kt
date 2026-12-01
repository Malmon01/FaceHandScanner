package com.example.facehandscanner.camera
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class HandPalmPlaneTest {
    private fun palm(angle: Double, mirror: Boolean=false): List<HandPalmPlane.Point> {
        val a=Math.toRadians(angle)
        return listOf(0.0 to 0.0, -0.03 to 0.06, -0.01 to 0.075, 0.01 to 0.07, 0.03 to 0.055).map { (x,y) ->
            HandPalmPlane.Point(if(mirror) -x else x, y*cos(a),y*sin(a))
        }
    }
    @Test fun knownPlaneTiltsAndMirrorKeepTheirMagnitude() {
        for(a in listOf(0.0,10.0,15.0,25.0)) for(mirror in listOf(false,true)) {
            val measured=HandPalmAngleRules.fromNormalCosine(HandPalmPlane.normalZ(palm(a,mirror)))
            assertNotNull(measured); assertEquals(a,measured!!.toDouble(),0.001)
        }
    }
    @Test fun translationDoesNotChangeNormal() {
        val p=palm(12.0)
        val shifted=p.map { HandPalmPlane.Point(it.x+1,it.y-2,it.z+3) }
        assertEquals(HandPalmPlane.normalZ(p)!!,HandPalmPlane.normalZ(shifted)!!,0.0001f)
    }
    @Test fun degenerateOrMissingPalmCannotPass() {
        assertNull(HandPalmPlane.normalZ(emptyList()))
        assertNull(HandPalmPlane.normalZ(List(5){HandPalmPlane.Point(0.0,0.0,0.0)}))
    }
}
