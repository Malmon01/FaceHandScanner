package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class FaceEyeContourRulesTest {
    private fun points(s: String)=s.split(" ").map { p -> p.split(",").let { FaceEyeContourRules.Point(it[0].toDouble(),it[1].toDouble()) } }
    private val open=points("491,778 495,776 500,773 508,769 520,766 531,766 543,768 552,772 555,775 551,777 544,780 533,784 521,786 509,785 501,783 496,781")
    private val closed=points("564,1130 571,1129 580,1128 595,1124 617,1122 639,1123 659,1126 672,1132 678,1136 673,1137 662,1139 644,1143 624,1145 602,1143 587,1140 575,1136")
    private fun candidate(enabled:Boolean=true,glasses:Boolean=true,a:Float?=.9982855f,b:Float?=.9917774f,
        parser:FaceEyeStatus?=FaceEyeStatus.READY,accessory:FaceAccessoryStatus=FaceAccessoryStatus.CLEAR,
        exposure:FaceEyeStatus=FaceEyeStatus.READY)=FaceEyeContourRules.candidate(enabled,accessory,parser,glasses,exposure,.2554111f,.02317375f,a,b)
    @Test fun recordedGlassesAndClosedContourMeasurementsStayDistinct() {
        val o=FaceEyeContourRules.aperture(open,FaceEyeContourRules.Point(520.1776,770.2803),155.5)
        val c=FaceEyeContourRules.aperture(closed,FaceEyeContourRules.Point(622.0,1134.0),280.0)
        assertEquals(.312545676,checkNotNull(o),1e-6)
        assertEquals(.199355433,checkNotNull(c),1e-6)
        assertTrue(FaceEyeContourRules.confirms(o,.297237569))
        assertFalse(FaceEyeContourRules.confirms(c,.180615385))
        assertFalse(FaceEyeContourRules.confirms(o,c))
    }
    @Test fun bothHighConfidenceHeadsGlassesAndEveryExistingGuardAreRequired() {
        assertTrue(candidate());assertFalse(candidate(enabled=false));assertFalse(candidate(glasses=false))
        for(v in listOf(null,Float.NaN,Float.POSITIVE_INFINITY,-.1f,1.01f,.899f)) {
            assertFalse(candidate(a=v));assertFalse(candidate(b=v))
        }
        for(s in FaceAccessoryStatus.entries.filter { it!=FaceAccessoryStatus.CLEAR }) assertFalse(candidate(accessory=s))
        for(s in FaceEyeStatus.entries.filter { it!=FaceEyeStatus.READY }) {
            assertFalse(candidate(parser=s));assertFalse(candidate(exposure=s))
        }
        assertFalse(candidate(parser=null))
    }
    @Test fun recordedLiveClosedAndWinkAttributeScoresCannotEnterTrial() {
        for(pair in listOf(.00089625455f to .00016305527f,.0036186068f to .0010972056f,
            .00054711936f to .004314983f,.00042142783f to .99999464f,.9998877f to .029388806f))
            assertFalse(candidate(a=pair.first,b=pair.second))
    }
    @Test fun missingMisalignedNonfiniteOrImplausibleGeometryCannotConfirm() {
        val center=FaceEyeContourRules.Point(520.0,770.0)
        assertNull(FaceEyeContourRules.aperture(open.dropLast(1),center,155.0))
        assertNull(FaceEyeContourRules.aperture(open,FaceEyeContourRules.Point(100.0,100.0),155.0))
        assertNull(FaceEyeContourRules.aperture(open,center,Double.NaN))
        assertNull(FaceEyeContourRules.aperture(open,center,19.0))
        assertNull(FaceEyeContourRules.aperture(open,center,25.0))
        assertNull(FaceEyeContourRules.aperture(open.toMutableList().apply { this[0]=FaceEyeContourRules.Point(Double.NaN,0.0) },center,155.0))
        for(v in listOf(null,Double.NaN,Double.POSITIVE_INFINITY,.259,.451))
            assertFalse(FaceEyeContourRules.confirms(v,.30))
    }
    @Test fun measuredApertureIsInvariantUnderRotationTranslationAndScaling() {
        val center=FaceEyeContourRules.Point(520.1776,770.2803)
        fun transform(p:FaceEyeContourRules.Point)=FaceEyeContourRules.Point(2*(p.x*cos(.4)-p.y*sin(.4))+300,2*(p.x*sin(.4)+p.y*cos(.4))-100)
        assertEquals(checkNotNull(FaceEyeContourRules.aperture(open,center,155.5)),
            checkNotNull(FaceEyeContourRules.aperture(open.map(::transform),transform(center),311.0)),1e-9)
    }
}
