package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.catalogueVersions
import com.pixel.pokecollect.data.ChallengeLevel.Master
import com.pixel.pokecollect.data.ChallengeLevel.Set
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Counting on the real catalogue. Prismatic Evolutions has the pattern reverses (100 Poké Ball, only
 * 67 Master Ball); Brilliant Stars has a subset, its Trainer Gallery.
 */
class SetProgressTest {

    private val prismatic = catalogueVersions("sv08.5")
    private val brilliantStars = catalogueVersions("swsh9", "swsh9tg")

    private val exeggcute = listOf("normal", "reverse", "reverse-pokeball", "reverse-masterball").map { "sv08.5-001:$it" }
    private val umbreonSir = "sv08.5-161:holo"

    private fun prismatic(level: ChallengeLevel, ticks: kotlin.collections.Set<String> = emptySet(), off: kotlin.collections.Set<String> = emptySet()) =
        setProgress(prismatic, ticks, level, off)

    @Test
    fun prismaticTotalsForEachWayOfCollectingIt() {
        assertEquals(180, prismatic(Set).total, "every card once")
        assertEquals(447, prismatic(Master).total, "the whole thing (TCG Watchtower's count)")
        assertEquals(380, prismatic(Master, off = setOf("reverse-masterball")).total, "all but Master Ball")
        assertEquals(280, prismatic(Master, off = setOf("reverse-pokeball", "reverse-masterball")).total, "all but the patterns")
        assertEquals(180, prismatic(Master, off = setOf("reverse", "reverse-pokeball", "reverse-masterball")).total, "no reverses")
    }

    @Test
    fun setLevelCountsCardsAndMasterCountsVersions() {
        val ticks = exeggcute.toSet() + umbreonSir
        assertEquals(2, prismatic(Set, ticks).ticked)
        assertEquals(5, prismatic(Master, ticks).ticked)
        assertEquals(2, prismatic(Master, ticks).cardsTicked)
    }

    @Test
    fun theBreakdownIsByKind() {
        val progress = prismatic(Master, setOf("sv08.5-001:normal", "sv08.5-001:reverse-pokeball"))
        assertEquals(
            listOf(
                KindProgress("normal", 1, 79),
                KindProgress("holo", 0, 101),
                KindProgress("reverse", 0, 100),
                KindProgress("reverse-pokeball", 1, 100),
                KindProgress("reverse-masterball", 0, 67),
            ),
            progress.byKind,
        )
        // The breakdown is in versions at the Set level too.
        assertEquals(progress.byKind, prismatic(Set, setOf("sv08.5-001:normal", "sv08.5-001:reverse-pokeball")).byKind)
    }

    @Test
    fun aSwitchedOffKindKeepsItsTicksButDoesntCount() {
        val masterBallOnly = setOf("sv08.5-001:reverse-masterball")
        assertEquals(1, prismatic(Set, masterBallOnly).ticked)
        assertEquals(0, prismatic(Set, masterBallOnly, off = setOf("reverse-masterball")).ticked)
        assertEquals(0, prismatic(Master, masterBallOnly, off = setOf("reverse-masterball")).ticked)
    }

    @Test
    fun aTickWhoseVersionLeftTheCatalogueDoesntCount() {
        val orphan = setOf("sv08.5-001:reverse-cosmos")
        assertEquals(0, prismatic(Set, orphan).ticked)
        assertEquals(0, prismatic(Master, orphan).ticked)
        assertEquals(447, prismatic(Master, orphan + exeggcute).total)
    }

    @Test
    fun brilliantStarsWithAndWithoutItsTrainerGallery() {
        assertEquals(216, setProgress(brilliantStars, emptySet(), Set, emptySet()).total)
        assertEquals(340, setProgress(brilliantStars, emptySet(), Master, emptySet()).total, "PokéCottage's count")
        assertEquals(186, setProgress(brilliantStars, emptySet(), Set, setOf("swsh9tg")).total)
        assertEquals(310, setProgress(brilliantStars, emptySet(), Master, setOf("swsh9tg")).total)
        // With every reverse off, Master is one of each card, like Set.
        assertEquals(216, setProgress(brilliantStars, emptySet(), Master, setOf("reverse")).total)
    }

    @Test
    fun aTrainerGalleryTickCountsOnlyWhileTheGalleryIsOn() {
        val flareon = setOf("swsh9tg-TG01:holo")
        assertEquals(1, setProgress(brilliantStars, flareon, Set, emptySet()).ticked)
        assertEquals(0, setProgress(brilliantStars, flareon, Set, setOf("swsh9tg")).ticked)
        assertEquals(
            listOf(KindProgress("normal", 0, 114), KindProgress("holo", 1, 102), KindProgress("reverse", 0, 124)),
            setProgress(brilliantStars, flareon, Master, emptySet()).byKind,
        )
    }

    @Test
    fun theLevelDecidesReversesAndPatternsAreMasterOnly() {
        val stored = setOf("reverse", "reverse-masterball", "swsh9tg")
        assertEquals(setOf("swsh9tg"), switchedOffAt(Set, stored), "the Set level ignores every reverse switch")
        assertEquals(setOf("reverse-masterball", "swsh9tg"), switchedOffAt(Master, stored), "the old reverse switch is ignored")
        assertEquals(380, prismatic(Master, off = switchedOffAt(Master, setOf("reverse", "reverse-masterball"))).total)
        assertEquals(180, prismatic(Set, off = switchedOffAt(Set, setOf("reverse-pokeball", "reverse-masterball"))).total)
    }

    @Test
    fun aPatternTickStillCountsTheCardAtTheSetLevel() {
        val masterBallOnly = setOf("sv08.5-001:reverse-masterball")
        assertEquals(1, prismatic(Set, masterBallOnly, off = switchedOffAt(Set, setOf("reverse-masterball"))).ticked)
    }

    @Test
    fun baseSetsEditionsAreMasterSwitchesAndAnyEditionIsTheCard() {
        // Base Set: every card's Unlimited, Shadowless and 1st Edition prints; Machamp's starter-deck holo is one.
        val baseSet = catalogueVersions("base1")
        fun base(level: ChallengeLevel, ticks: kotlin.collections.Set<String> = emptySet(), off: kotlin.collections.Set<String> = emptySet()) =
            setProgress(baseSet, ticks, level, switchedOffAt(level, off))
        assertEquals(102, base(Set).total)
        assertEquals(304, base(Master).total)
        assertEquals(203, base(Master, off = setOf("1st-edition")).total, "without the 1st Editions")
        assertEquals(102, base(Master, off = setOf("1st-edition", "shadowless")).total, "Unlimited only, which is the Set level")
        assertEquals(102, base(Set, off = setOf("1st-edition", "shadowless")).total, "the Set level ignores edition switches")
        // A 1st Edition Charizard is Charizard at the Set level.
        assertEquals(1, base(Set, setOf("base1-4:holo+1st-edition")).ticked)
        assertEquals(0, base(Master, setOf("base1-4:holo+1st-edition"), off = setOf("1st-edition")).ticked)
    }

    @Test
    fun masterAddsReversesOnlyWhereTheyStandBesideTheCard() {
        assertEquals(SetReverses.BesideTheCard, setReverses(prismatic))
        assertEquals(SetReverses.None, setReverses(catalogueVersions("base4")))
        // Southern Islands' six foils are reverse holos and the cards' only print: Master is its 18 cards.
        val southernIslands = catalogueVersions("si1")
        assertEquals(SetReverses.OnlyPrint, setReverses(southernIslands))
        assertEquals(18, setProgress(southernIslands, emptySet(), Set, emptySet()).total)
        assertEquals(18, setProgress(southernIslands, emptySet(), Master, emptySet()).total)
        // The Wizards promos' Entei and Pichu are reverse-only.
        assertEquals(SetReverses.OnlyPrint, setReverses(catalogueVersions("basep")))
    }
}
