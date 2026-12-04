package com.chimu

import com.chimu.ui.BirdMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The perch bird's motion curves (v11): where each move starts, peaks and ends, so nothing pops or drifts. */
class BirdMotionTest {
    private val eps = 0.001f

    @Test
    fun theEyesAreOpenExceptForAShortBlinkAtTheEndOfEveryLoop() {
        assertEquals(1f, BirdMotion.blinkScaleY(0L), eps)
        assertEquals(1f, BirdMotion.blinkScaleY(3_000L), eps)
        assertEquals(0.08f, BirdMotion.blinkScaleY(3_540L), eps) // the middle of the blink
        assertEquals(1f, BirdMotion.blinkScaleY(3_600L), eps) // the next loop begins open
        assertEquals(1f, BirdMotion.blinkScaleY(3_600L * 5), eps)
    }

    @Test
    fun anOffsetMovesWhereTheLoopIs_soBirdsDoNotBlinkTogether() {
        assertEquals(0.08f, BirdMotion.blinkScaleY(0L, offsetMs = 3_540L), eps)
        assertEquals(BirdMotion.blinkScaleY(1_000L, 0L), BirdMotion.blinkScaleY(1_000L + 3_600L, 0L), eps)
    }

    @Test
    fun breathingStartsAtRest_peaksHalfwayAndComesBack() {
        assertEquals(0f, BirdMotion.breathe(0L), eps)
        assertEquals(1f, BirdMotion.breathe(1_100L), eps)
        assertEquals(0f, BirdMotion.breathe(2_200L), eps)
    }

    @Test
    fun theTailIsStillForMostOfTheLoop_thenFlicksAndSettles() {
        assertEquals(0f, BirdMotion.tailDegrees(0L), eps)
        assertEquals(0f, BirdMotion.tailDegrees(2_000L), eps)
        assertTrue(BirdMotion.tailDegrees(2_800L) > 5f) // the first swing
        assertEquals(0f, BirdMotion.tailDegrees(4_000L), eps)
    }

    @Test
    fun theCrownNodsUpToSixDegreesAndBack() {
        assertEquals(0f, BirdMotion.tuftDegrees(0L), eps)
        assertEquals(-6f, BirdMotion.tuftDegrees(1_500L), eps)
        assertEquals(0f, BirdMotion.tuftDegrees(3_000L), eps)
    }

    @Test
    fun theWingFlutterIsOnlyNearTheEndOfItsLoop() {
        assertEquals(0f, BirdMotion.flutterDegrees(0L), eps)
        assertEquals(0f, BirdMotion.flutterDegrees(3_900L), eps)
        assertEquals(-12f, BirdMotion.flutterDegrees(4_200L), eps)
        assertEquals(0f, BirdMotion.flutterDegrees(5_000L), eps)
    }

    @Test
    fun theRiseIsHiddenBeforeItsDelay_andSettledAtFullSizeAfter() {
        val before = BirdMotion.rise(100L, delayMs = 240L)
        assertEquals(0f, before.alpha, eps)
        val after = BirdMotion.rise(240L + 800L, delayMs = 240L)
        assertEquals(1f, after.alpha, eps)
        assertEquals(0f, after.dy, eps)
        assertEquals(1f, after.sx, eps)
        assertEquals(1f, after.sy, eps)
        // Partway it is already on its way up.
        val mid = BirdMotion.rise(240L + 300L, delayMs = 240L)
        assertTrue(mid.alpha in 0.1f..1f)
        assertTrue(mid.dy < 60f)
    }

    @Test
    fun aHopIsTwoJumpsThatEndOnTheGround_andNothingHappensOutsideThem() {
        val start = 1_000L
        assertEquals(0f, BirdMotion.hop(start - 1, start).dy, eps)
        assertEquals(-70f, BirdMotion.hop(start + 320L, start).dy, eps) // top of the first
        assertEquals(-70f, BirdMotion.hop(start + 640L + 320L, start).dy, eps) // top of the second
        assertEquals(0f, BirdMotion.hop(start + 1_280L, start).dy, eps) // over
        assertEquals(1f, BirdMotion.hop(start + 5_000L, start).sy, eps)
    }

    @Test
    fun theShadowNarrowsAtTheTopOfAHopAndIsFullWidthOtherwise() {
        assertEquals(1f, BirdMotion.hopShadow(0L, 1_000L), eps)
        assertEquals(0.62f, BirdMotion.hopShadow(1_320L, 1_000L), eps)
        assertEquals(1f, BirdMotion.hopShadow(9_000L, 1_000L), eps)
    }

    @Test
    fun theWaveSwingsOnceAndThenIsStill() {
        assertEquals(0f, BirdMotion.waveDegrees(0L, 900L), eps)
        assertTrue(BirdMotion.waveDegrees(900L + 280L, 900L) < -10f)
        assertEquals(0f, BirdMotion.waveDegrees(900L + 1_400L, 900L), eps)
        assertEquals(0f, BirdMotion.waveDegrees(60_000L, 900L), eps)
    }

    @Test
    fun theHeadTiltEasesToSevenDegreesAndStays() {
        assertEquals(0f, BirdMotion.leanDegrees(1_100L, 1_100L), eps)
        assertEquals(-7f, BirdMotion.leanDegrees(1_100L + 900L, 1_100L), eps)
        assertEquals(-7f, BirdMotion.leanDegrees(60_000L, 1_100L), eps)
        assertEquals(0f, BirdMotion.leanDegrees(0L, 1_100L), eps) // not started: still upright
    }

    @Test
    fun theHeartPopsInAndSettlesAtFullSize() {
        assertEquals(0f, BirdMotion.heart(0L, 1_300L).alpha, eps)
        val end = BirdMotion.heart(1_300L + 900L, 1_300L)
        assertEquals(1f, end.alpha, eps)
        assertEquals(1f, end.sx, eps)
        assertEquals(0f, end.dy, eps)
        assertTrue(BirdMotion.heart(1_300L + 630L, 1_300L).sx > 1f) // the overshoot
    }

    @Test
    fun theSparkleGlintsOnceAndIsGone() {
        assertEquals(0f, BirdMotion.spark(0L, 1_200L).alpha, eps)
        assertEquals(1f, BirdMotion.spark(1_200L + 640L, 1_200L).alpha, eps)
        assertEquals(0f, BirdMotion.spark(1_200L + 1_600L, 1_200L).alpha, eps)
    }

    @Test
    fun everyOneOffMoveIsOverByTheSettledTime() {
        val t = BirdMotion.SETTLED_MS
        assertEquals(0f, BirdMotion.hop(t, 1_000L).dy, eps)
        assertEquals(0f, BirdMotion.waveDegrees(t, 900L), eps)
        assertEquals(0f, BirdMotion.spark(t, 1_700L).alpha, eps)
        assertEquals(1f, BirdMotion.heart(t, 1_300L).alpha, eps)
        assertEquals(1f, BirdMotion.rise(t, 240L).alpha, eps)
    }
}
