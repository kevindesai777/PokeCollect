package com.pixel.pokecollect.ui

import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The navigation rules behind Remove from home, Start fresh and a look at the Dex Challenge (NavRules.kt). */
class NavRulesTest {

    private val dex = ChallengeEntity(1, ChallengeKind.Dex, null, null, emptySet(), 0)
    private val perfectOrder = ChallengeEntity(2, ChallengeKind.Set, "me03", ChallengeLevel.Set, emptySet(), 0)
    private val prismatic = ChallengeEntity(3, ChallengeKind.Set, "sv08.5", ChallengeLevel.Master, emptySet(), 0)

    // Where the app lands after Remove from home or its Undo: the launch rule, on what's left.

    @Test
    fun removingTheLastChallengeLandsOnTheFirstQuestion() {
        assertEquals(listOf(Home), startRoutes(emptyList()))
    }

    @Test
    fun oneChallengeLeftIsTheFirstScreen() {
        assertEquals(listOf(DexChallenge), startRoutes(listOf(dex)))
        assertEquals(listOf(SetChallenge(2)), startRoutes(listOf(perfectOrder)))
    }

    /** An illustrator's challenge counts like any other (Kevin, 2026-12-17): alone, the app opens on it. */
    @Test
    fun anIllustratorsChallengeCountsInTheLaunchRule() {
        val morii = ChallengeEntity(4, ChallengeKind.Illustrator, null, ChallengeLevel.Master, emptySet(), 0, illustratorId = "yuka-morii")
        assertEquals(SetChallenge(4), morii.route())
        assertEquals(listOf(SetChallenge(4)), startRoutes(listOf(morii)))
        assertEquals(listOf(Home), startRoutes(listOf(perfectOrder, morii)))
        assertEquals(listOf(Home), startRoutes(listOf(dex, morii)))
    }

    @Test
    fun twoOrMoreLeftLandOnHome() {
        assertEquals(listOf(Home), startRoutes(listOf(dex, perfectOrder)))
        assertEquals(listOf(Home), startRoutes(listOf(dex, perfectOrder, prismatic)))
    }

    // Picking the Dex Challenge.

    @Test
    fun withNothingCaughtTheDexChallengeIsOnlyALook() {
        assertEquals(DexOpening.Look, dexOpening(anyCaught = false))
    }

    @Test
    fun withProgressItComesStraightBack() {
        assertEquals(DexOpening.BackOnHome, dexOpening(anyCaught = true))
    }

    // The first card during a look: home goes under the Dex Challenge, so Back goes there.

    @Test
    fun aLookFromTheFirstQuestionAlreadyHasHomeUnderIt() {
        assertNull(stackOnceDexStarted(listOf(Home, DexChallenge)))
    }

    @Test
    fun aLookFromTrackSomethingGetsHomeUnderIt() {
        assertEquals(listOf(Home, DexChallenge), stackOnceDexStarted(listOf(Home, Track, DexChallenge)))
        // "Track something" from a set that's the first screen.
        assertEquals(listOf(Home, DexChallenge), stackOnceDexStarted(listOf(SetChallenge(2), Track, DexChallenge)))
    }

    /** Back from Ask still goes to the Dex Challenge, and from there to home. */
    @Test
    fun aFirstCardMarkedInAskGetsHomeUnderTheListToo() {
        assertEquals(
            listOf(Home, DexChallenge, Ask(listen = true)),
            stackOnceDexStarted(listOf(Home, Track, DexChallenge, Ask(listen = true))),
        )
    }

    @Test
    fun theStackIsLeftAloneWhenTheDexChallengeIsntOnTopOrIsTheFirstScreen() {
        assertNull(stackOnceDexStarted(listOf(Home, DexChallenge, Ask())))
        assertNull(stackOnceDexStarted(listOf(DexChallenge, Ask())))
        assertNull(stackOnceDexStarted(listOf(DexChallenge)))
        assertNull(stackOnceDexStarted(listOf(DexChallenge, About)))
        assertNull(stackOnceDexStarted(emptyList()))
    }

    // Start fresh: what the dialog says it clears, and when it's greyed out.

    @Test
    fun aSetSaysCardsAtTheSetLevelAndVersionsAtMaster() {
        assertEquals("88 of 124 cards", setProgressToClear(88, 124, ChallengeLevel.Set))
        assertEquals("120 of 203 versions", setProgressToClear(120, 203, ChallengeLevel.Master))
    }

    @Test
    fun theDexChallengeSaysCaughtWithThousands() {
        assertEquals("420 of 1,025 caught", dexProgressToClear(420, 1025))
        assertEquals("1,025 of 1,025 caught", dexProgressToClear(1025, 1025))
    }

    @Test
    fun nothingToClearGreysStartFreshOut() {
        assertNull(setProgressToClear(0, 124, ChallengeLevel.Set))
        assertNull(dexProgressToClear(0, 1025))
    }

    // The Undo.

    @Test
    fun theUndoMessageNamesTheChallenge() {
        assertEquals("Perfect Order removed from home. Your progress stays.", removedMessage("Perfect Order"))
    }

    @Test
    fun theUndoSitsAboveTheMicOnlyOnTheDexChallenge() {
        assertEquals(true, undoAboveMic(DexChallenge, micShown = true))
        assertEquals(false, undoAboveMic(Home, micShown = true))
        assertEquals(false, undoAboveMic(SetChallenge(2), micShown = true))
        assertEquals(false, undoAboveMic(null, micShown = true))
    }

    @Test
    fun anEmptyDexChallengeHasNoMicSoTheUndoStaysLow() {
        assertEquals(false, undoAboveMic(DexChallenge, micShown = false))
    }

    // Home holding the first question while the Dex Challenge slides over it.

    @Test
    fun nothingNewComesThroughWhileHeldAndTheLatestComesAfter() = runTest(UnconfinedTestDispatcher()) {
        val source = MutableStateFlow("question")
        val holding = MutableStateFlow(false)
        val seen = mutableListOf<String>()
        val job = source.heldWhile(holding).onEach { seen += it }.launchIn(this)

        holding.value = true
        source.value = "list with the Dex Challenge"
        assertEquals(listOf("question"), seen)

        holding.value = false
        assertEquals(listOf("question", "list with the Dex Challenge"), seen)
        job.cancel()
    }

    @Test
    fun aHoldFromTheStartShowsNothingUntilItLetsGo() = runTest(UnconfinedTestDispatcher()) {
        val holding = MutableStateFlow(true)
        val seen = mutableListOf<String>()
        val job = flowOf("list").heldWhile(holding).onEach { seen += it }.launchIn(this)
        assertEquals(emptyList(), seen)
        holding.value = false
        assertEquals(listOf("list"), seen)
        job.cancel()
    }
}
