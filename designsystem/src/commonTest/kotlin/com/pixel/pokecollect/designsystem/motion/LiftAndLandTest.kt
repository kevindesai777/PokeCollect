package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The numbers behind lift and land, checked against the mockup Kevin signed off (2026-12-08, "Softer"). */
class LiftAndLandTest {
    private val from = Rect(16f, 600f, 72f, 678f) // a row's thumbnail
    private val to = Rect(80f, 120f, 310f, 441f) // the card page's image

    @Test
    fun springMatchesItsStartAndEnd() {
        assertEquals(0f, PokeMotion.Fly.at(0f))
        assertTrue(abs(1f - PokeMotion.Fly.at(2000f)) < 0.001f)
        // The softer pop has no overshoot you can see (0.15%).
        assertTrue((0..400 step 5).all { PokeMotion.Rise.at(it.toFloat()) <= 1.002f })
    }

    @Test
    fun theFlightStartsAndEndsOnTheTwoCopies() {
        assertClose(from, arcRect(from, to, 0f, PokeMotion.ArcLean))
        assertClose(to, arcRect(from, to, 1f, PokeMotion.ArcLean))
        val spec = Flight().spec.vectorize(Rect.VectorConverter)
        val a = AnimationVector4D(from.left, from.top, from.right, from.bottom)
        val b = AnimationVector4D(to.left, to.top, to.right, to.bottom)
        val zero = AnimationVector4D(0f, 0f, 0f, 0f)
        // Frame by frame, as Compose plays it, to the end of the change.
        val frame = (PokeMotion.FrameMillis * 1_000_000).toLong()
        var end = spec.getValueFromNanos(0L, a, b, zero)
        for (nanos in frame..spec.getDurationNanos(a, b, zero) step frame) end = spec.getValueFromNanos(nanos, a, b, zero)
        assertTrue(abs(end.v1 - to.left) < 0.5f && abs(end.v4 - to.bottom) < 0.5f, "ends at $end")
    }

    @Test
    fun theCurveLetsTheVerticalMoveLead() {
        // Halfway along, the card has covered more of the way up than of the way across.
        val mid = arcRect(from, to, 0.5f, PokeMotion.ArcLean).center
        val across = (mid.x - from.center.x) / (to.center.x - from.center.x)
        val up = (mid.y - from.center.y) / (to.center.y - from.center.y)
        assertTrue(up > across, "up $up, across $across")
    }

    @Test
    fun aThingLiftsThenLandsWithAHalfPressAndSettles() {
        assertEquals(0f, PokeMotion.flightLift(0f))
        val inTheAir = PokeMotion.flightLift(PokeMotion.LandAtMillis - 1f)
        assertTrue(inTheAir > 0.95f, "in the air: $inTheAir")
        val deepest = (0..400).minOf { PokeMotion.flightLift(PokeMotion.LandAtMillis + it) }
        // Below rest, but only about half way into a 4 dp shadow (Kevin: less jump).
        val sunk = PokeMotion.shadowExtraPx(deepest, basePx = 4f, liftByPx = 4f)
        assertTrue(sunk in -2.5f..-1f, "sinks $sunk px of 4")
        assertTrue(abs(PokeMotion.flightLift(PokeMotion.FlightMillis.toFloat())) < 0.01f)
    }

    @Test
    fun aLiftNeverSinksPastTheShadow() {
        assertEquals(-4f, PokeMotion.shadowExtraPx(-1f, basePx = 4f, liftByPx = 4f))
        assertEquals(0f, abs(PokeMotion.shadowExtraPx(-0.5f, basePx = 0f, liftByPx = 4f)))
        assertEquals(4f, PokeMotion.shadowExtraPx(1f, basePx = 0f, liftByPx = 4f))
    }

    @Test
    fun theFlightCoversTheLandingAndTheShine() {
        assertTrue(PokeMotion.FlightMillis >= PokeMotion.GlintAtMillis + PokeMotion.GlintMillis)
        assertTrue(PokeMotion.LandAtMillis in 250f..450f, "lands at ${PokeMotion.LandAtMillis}")
        // Long enough to land, short enough not to feel slow: under a second.
        assertTrue(PokeMotion.FlightMillis in 700..1000, "flight ${PokeMotion.FlightMillis} ms")
    }

    @Test
    fun piecesAreDealtTopToBottomAndTheLastOnesTogether() {
        assertTrue(PokeMotion.dealStartMillis(1) > PokeMotion.dealStartMillis(0))
        assertEquals(PokeMotion.dealStartMillis(PokeMotion.DealMax), PokeMotion.dealStartMillis(40))
        // The first pieces land with what travels.
        val firstLands = PokeMotion.dealStartMillis(0) + PokeMotion.DealHoldMillis
        assertTrue(firstLands < PokeMotion.LandAtMillis)
        assertEquals(1f, PokeMotion.dealLift(0f))
    }

    @Test
    fun goingBackPlaysTheOpeningBackwards() {
        // Opening, the opened box wipes in over the pressed one, whose content fades.
        assertTrue(PokeMotion.wipe(0f, opening = true) < 0.001f)
        assertTrue(PokeMotion.wipe(400f, opening = true) > 0.999f)
        assertEquals(1f, PokeMotion.pressedContentAlpha(0f, opening = true))
        assertEquals(0f, PokeMotion.pressedContentAlpha(PokeMotion.BoxContentFadeMillis.toFloat(), opening = true))
        // Back, it starts whole and shrinks away, and the pressed box's content comes back by the end.
        assertTrue(PokeMotion.wipe(0f, opening = false) > 0.999f)
        assertTrue(PokeMotion.wipe(400f, opening = false) < 0.001f)
        assertEquals(0f, PokeMotion.pressedContentAlpha(0f, opening = false))
        assertEquals(1f, PokeMotion.pressedContentAlpha(PokeMotion.FlightMillis.toFloat(), opening = false))
        // The same frames in the other order.
        val span = 2 * PokeMotion.WipeDelayMillis + PokeMotion.WipeMillis
        for (ms in 0..span.toInt() step 10) {
            val t = ms.toFloat()
            assertTrue(abs(PokeMotion.wipe(t, opening = false) - PokeMotion.wipe(span - t, opening = true)) < 0.001f, "wipe at $t")
            assertTrue(
                abs(PokeMotion.pressedContentAlpha(t, opening = false) - PokeMotion.pressedContentAlpha(span - t, opening = true)) < 0.001f,
                "content at $t",
            )
        }
    }

    @Test
    fun smoothFramesKeepTheClock() {
        val time = FlightTime()
        for (frame in 0..60) {
            val play = frame * PokeMotion.FrameMillis
            assertTrue(abs(time.of(play) - play) < 0.01f, "frame $frame")
        }
    }

    @Test
    fun aStalledFirstFrameDoesNotEatTheFlight() {
        // The simulator, 2026-12-08: the set screen's first frame took 475 ms.
        val time = FlightTime()
        assertEquals(0f, time.of(0f))
        val after = time.of(475f)
        assertTrue(abs(after - PokeMotion.FrameMillis) < 0.01f, "one frame in, not $after")
        // Asked again in the same frame (the bounds, then each copy's draw), the same answer.
        assertEquals(after, time.of(475f))
        // Then on, frame by frame.
        assertTrue(abs(time.of(475f + PokeMotion.FrameMillis) - (after + PokeMotion.FrameMillis)) < 0.01f)
    }

    @Test
    fun anAnimationsFirstFrameIsNeverAStall() {
        // Bounds re-aimed mid-flight start a new animation 300 ms into the change: it goes on from there.
        val time = FlightTime()
        assertEquals(300f, time.of(300f))
        assertEquals(300f + PokeMotion.FrameMillis, time.of(300f + PokeMotion.FrameMillis))
    }

    @Test
    fun askingForVelocityIsNotAFrame() {
        val time = FlightTime()
        time.of(0f)
        assertEquals(900f, time.peek(900f))
        assertEquals(PokeMotion.FrameMillis, time.of(PokeMotion.FrameMillis))
    }

    @Test
    fun stallsAreWaitedOutOnlyUpToTheAllowance() {
        val time = FlightTime()
        time.of(0f)
        assertEquals(5000f - PokeMotion.StallAllowanceMillis, time.of(5000f))
    }

    @Test
    fun theBoundsKeepTheArrivingCopysTime() {
        // Whatever Compose's own play time, the bounds go where the pose and wipe are.
        val flight = Flight().apply { arrivingMillis = { PokeMotion.LandAtMillis + 400f } }
        val spec = flight.spec.vectorize(Rect.VectorConverter)
        val a = AnimationVector4D(from.left, from.top, from.right, from.bottom)
        val b = AnimationVector4D(to.left, to.top, to.right, to.bottom)
        val zero = AnimationVector4D(0f, 0f, 0f, 0f)
        val landed = spec.getValueFromNanos(0L, a, b, zero)
        assertTrue(abs(landed.v2 - to.top) < 1f, "at $landed")
    }

    @Test
    fun aCardTurnedBackKeepsGoingFromWhereItWas() {
        // Opening: the bounds keep the page copy's clock, 120 ms in.
        var opening = 120f
        val flight = Flight()
        val pageClock = { opening }
        flight.arrivingMillis = pageClock
        val spec = flight.spec.vectorize(Rect.VectorConverter)
        val a = AnimationVector4D(from.left, from.top, from.right, from.bottom)
        val b = AnimationVector4D(to.left, to.top, to.right, to.bottom)
        val zero = AnimationVector4D(0f, 0f, 0f, 0f)
        val frame = (PokeMotion.FrameMillis * 1_000_000).toLong()
        val before = spec.getValueFromNanos(7 * frame, a, b, zero)
        assertEquals(to, flight.to)
        // Closed: the list copy's flight starts from 0. This one goes on by its own time from 120 ms,
        // one frame on, not back to its start.
        flight.arrivingMillis = { 0f }
        opening = PokeMotion.FlightMillis.toFloat()
        val after = spec.getValueFromNanos(8 * frame, a, b, zero)
        val expected = arcRect(from, to, PokeMotion.flyProgress(120f + PokeMotion.FrameMillis), PokeMotion.ArcLean)
        assertTrue(abs(after.v2 - expected.top) < 0.5f && after.v2 < before.v2, "before $before, after $after, expected $expected")
    }

    @Test
    fun aBackSwipeFlightFollowsTheFinger() {
        val time = FlightTimeline()
        // The timeline is the swipe's progress: half a swipe, half the trip's time; back and forth.
        assertEquals(0.5f * PokeMotion.SwipeMillis, time.millis(0.5f, swiping = true))
        assertEquals(0.2f * PokeMotion.SwipeMillis, time.millis(0.2f, swiping = true))
        assertEquals(0.3f * PokeMotion.SwipeMillis, time.millis(0.3f, swiping = true))
        // Let go: no jump, then the clock again from there.
        val letGo = time.millis(0.3f, swiping = false)
        assertEquals(0.3f * PokeMotion.SwipeMillis, letGo)
        val later = time.millis(0.3f + 100f / PokeMotion.FlightMillis, swiping = false)
        assertTrue(abs(later - (letGo + 100f)) < 0.5f, "100 ms on: $later")
    }

    @Test
    fun withoutASwipeTheTimelineIsTheClock() {
        val time = FlightTimeline()
        assertEquals(0f, time.millis(0f, swiping = false))
        val frame = PokeMotion.FrameMillis / PokeMotion.FlightMillis
        assertTrue(abs(time.millis(frame, swiping = false) - PokeMotion.FrameMillis) < 0.01f)
    }

    @Test
    fun aFlightGoesWithItsLastCopy() {
        val flights = SharedFlights()
        val key = object : SharedKey {}
        // The list's copy, then the page's: one flight for both.
        val flight = flights.of(key)
        flights.hold(key, flight)
        assertTrue(flights.of(key) === flight)
        flights.hold(key, flight)
        flights.release(key, flight)
        assertEquals(1, flights.size)
        flights.release(key, flight)
        assertEquals(0, flights.size)
        // A copy composed before the last one went keeps its flight, and brings it back.
        val late = flights.of(key)
        flights.hold(key, late)
        flights.release(key, late)
        flights.hold(key, late)
        assertTrue(flights.of(key) === late)
    }

    @Test
    fun aSwitchsFlightsTakeOffInTurnFromTheTop() {
        // A binder page's two lines, given out of order: left to right on a line, then the next line.
        val flights = listOf(
            Rect(130f, 400f, 240f, 555f),
            Rect(16f, 400.5f, 126f, 555.5f),
            Rect(16f, 200f, 126f, 355f),
            Rect(250f, 400f, 360f, 555f),
        ).map { r -> Flight().apply { from = r } }
        assertEquals(listOf(2, 1, 0, 3), flights.map { takeOffRank(it, flights) })
        assertEquals(0f, PokeMotion.switchDelayMillis(0))
        assertEquals(PokeMotion.SwitchStaggerMillis, PokeMotion.switchDelayMillis(1))
        // Past the last step, the rest go together.
        assertEquals(PokeMotion.switchDelayMillis(PokeMotion.SwitchStaggerMax), PokeMotion.switchDelayMillis(40))
    }

    @Test
    fun everythingInASwitchHasLandedBeforeItEnds() {
        val lastLands = PokeMotion.switchDelayMillis(PokeMotion.SwitchStaggerMax) + PokeMotion.LandAtMillis + PokeMotion.Land.settleMillis(0.004f)
        assertTrue(lastLands <= PokeMotion.SwitchMillis, "the last card settles at $lastLands of ${PokeMotion.SwitchMillis}")
        assertTrue(PokeMotion.dealEndMillis(PokeMotion.DealMax) <= PokeMotion.SwitchMillis)
        // Still well under a second and a half, with room past the last landing for a slow first frame.
        assertTrue(PokeMotion.SwitchMillis in 900..1100, "switch ${PokeMotion.SwitchMillis} ms")
    }

    @Test
    fun aCardLeavingLateInASwitchWaitsItsTurnAndEndsOnItsPlace() {
        val delay = PokeMotion.switchDelayMillis(PokeMotion.SwitchStaggerMax)
        var now = 0f
        val flight = Flight().apply {
            lengthMillis = PokeMotion.SwitchMillis
            arrivingMillis = { now - delay }
        }
        val spec = flight.spec.vectorize(Rect.VectorConverter)
        val a = AnimationVector4D(from.left, from.top, from.right, from.bottom)
        val b = AnimationVector4D(to.left, to.top, to.right, to.bottom)
        val zero = AnimationVector4D(0f, 0f, 0f, 0f)
        assertEquals(PokeMotion.SwitchMillis * 1_000_000L, spec.getDurationNanos(a, b, zero))
        val frame = (PokeMotion.FrameMillis * 1_000_000).toLong()
        var end = a
        for (nanos in 0L..spec.getDurationNanos(a, b, zero) step frame) {
            now = nanos / 1_000_000f
            end = spec.getValueFromNanos(nanos, a, b, zero)
            // Still in its pocket until its turn and the lift before it leaves.
            if (now <= delay + PokeMotion.FlyDelayMillis) assertTrue(abs(end.v2 - from.top) < 0.01f, "left early: $end at $now ms")
        }
        assertTrue(abs(end.v1 - to.left) < 0.5f && abs(end.v4 - to.bottom) < 0.5f, "ends at $end")
    }

    @Test
    fun theOldLayoutDropsBackAsThePageUnderALiftedCardDoes() {
        assertEquals(1f, PokeMotion.dropBackAlpha(0f))
        assertEquals(0f, PokeMotion.dropBackAlpha(PokeMotion.DropBackFadeMillis.toFloat()))
        assertEquals(1f, PokeMotion.dropBackScale(0f))
        assertEquals(PokeMotion.DropBackScale, PokeMotion.dropBackScale(PokeMotion.DropBackMillis.toFloat()))
        // Gone by the time the old layout stops taking up the screen.
        assertTrue(PokeMotion.DropBackMillis <= PokeMotion.LeaveMillis)
    }

    private fun assertClose(expected: Rect, actual: Rect) {
        val close = abs(expected.left - actual.left) < 0.01f && abs(expected.top - actual.top) < 0.01f &&
            abs(expected.right - actual.right) < 0.01f && abs(expected.bottom - actual.bottom) < 0.01f
        assertTrue(close, "expected $expected, was $actual")
    }
}
