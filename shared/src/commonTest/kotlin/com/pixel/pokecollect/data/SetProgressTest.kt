package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CatalogueVersion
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

    /** An illustrator's "Also collect" (Kevin, 2026-12-17): a switched-off kind of set leaves out every set of it. */
    @Test
    fun anIllustratorsPromosAndMcDonaldsCardsCanBeLeftOut() {
        fun set(id: String, kind: com.pixel.pokecollect.catalogue.SetKind) = com.pixel.pokecollect.catalogue.CardSet(
            id = id, eraId = "sv", serie = "sv", name = id, code = null, kind = kind, parentSetId = null, releaseDate = "2024-01-01",
            printedTotal = 0, cardCount = 1, masterCount = 1, aliases = emptyList(), totals = emptyMap(),
        )
        val sets = listOf(
            set("sv01", com.pixel.pokecollect.catalogue.SetKind.Main), set("svp", com.pixel.pokecollect.catalogue.SetKind.Promo),
            set("mep", com.pixel.pokecollect.catalogue.SetKind.Promo), set("2024sv", com.pixel.pokecollect.catalogue.SetKind.McDonalds),
        )
        val versions = listOf(
            CatalogueVersion("sv01-1:normal", "sv01-1", "sv01", "normal"),
            CatalogueVersion("svp-1:holo", "svp-1", "svp", "holo"),
            CatalogueVersion("mep-1:holo", "mep-1", "mep", "holo"),
            CatalogueVersion("2024sv-1:holo", "2024sv-1", "2024sv", "holo"),
        )
        fun total(vararg off: String) = setProgress(versions, emptySet(), ChallengeLevel.Set, withSetKinds(off.toSet(), sets)).total

        assertEquals("sets:promo", setKindSwitch(com.pixel.pokecollect.catalogue.SetKind.Promo))
        assertEquals("sets:mcdonalds", setKindSwitch(com.pixel.pokecollect.catalogue.SetKind.McDonalds))
        assertEquals(4, total())
        assertEquals(2, total("sets:promo"), "both promo sets, one released later too")
        assertEquals(3, total("sets:mcdonalds"))
        assertEquals(1, total("sets:promo", "sets:mcdonalds"))
        // A set's switches have none of these keys: they pass through as they are.
        assertEquals(setOf("rarity:secret", "swsh9tg"), withSetKinds(setOf("rarity:secret", "swsh9tg"), sets))
    }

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

    @Test
    fun ascendedHeroesWithoutItsSpecialIllustrationRares() {
        // "Set includes": the regular cards always count; the groups above them are switches.
        val ascended = catalogueVersions("me02.5")
        assertEquals(
            listOf("double-rare" to 39, "illustration" to 33, "full-art" to 14, "mega-attack" to 7, "special-illustration" to 22, "secret" to 2),
            rarityGroups(ascended),
        )
        fun total(level: ChallengeLevel, vararg groups: String) =
            setProgress(ascended, emptySet(), level, switchedOffAt(level, groups.map { raritySwitch(it) }.toSet())).total
        assertEquals(295, total(Set))
        assertEquals(613, total(Master))
        assertEquals(273, total(Set, "special-illustration"), "a rarity group is switched at the Set level")
        assertEquals(591, total(Master, "special-illustration"), "and at Master: its cards have one print each")
        assertEquals(217, total(Set, "illustration", "full-art", "mega-attack", "special-illustration", "secret"), "the set as numbered, /217")
        assertEquals(178, total(Set, *RarityGroups.toTypedArray()), "and without its Double Rares: Common to Rare")
    }

    @Test
    fun aTickInASwitchedOffRarityGroupIsKeptButNotCounted() {
        val evolvingSkies = catalogueVersions("swsh7")
        val umbreonVmaxAlt = setOf("swsh7-215:holo")
        assertEquals(listOf("pokemon-v" to 33, "full-art" to 38, "secret" to 34), rarityGroups(evolvingSkies))
        assertEquals(1, setProgress(evolvingSkies, umbreonVmaxAlt, Master, emptySet()).ticked)
        val withoutSecrets = setProgress(evolvingSkies, umbreonVmaxAlt, Master, setOf(raritySwitch("secret")))
        assertEquals(0, withoutSecrets.ticked)
        assertEquals(335, withoutSecrets.total)
        assertEquals(203, withoutSecrets.cards, "the set as numbered, /203")
    }

    @Test
    fun rarityGroupsWhereTcgdexsRarityDoesntSayIt() {
        fun groups(setId: String) = rarityGroups(catalogueVersions(setId))
        fun group(setId: String, number: String) = catalogueVersions(setId).first { it.cardId == "$setId-$number" }.rarityGroup
        // XY and Sun & Moon: "Ultra Rare" is the regular EX and GX cards too; the full arts are the block at the end.
        assertEquals(listOf("pokemon-ex-caps" to 11, "full-art" to 12, "secret" to 5), groups("xy7"), "Ancient Origins: 84-95, then 96-100")
        assertEquals("pokemon-ex-caps", group("xy7", "7"), "the regular Sceptile-EX")
        assertEquals("full-art", group("xy7", "84"), "its full art")
        assertEquals(listOf("pokemon-ex-caps" to 8, "break" to 6, "full-art" to 10, "secret" to 2), groups("xy8"), "BREAKthrough")
        assertEquals(listOf("pokemon-gx" to 16, "full-art" to 27, "secret" to 35), groups("sm12"))
        assertEquals(emptyList<Pair<String, Int>>(), groups("det1"), "Detective Pikachu's four Ultra Rares aren't GX cards")
        assertEquals(listOf("pokemon-ex-caps" to 12), groups("g1"), "Generations' full arts are its Radiant Collection, a subset")
        // A number past the set's own is a secret rare, whatever the rarity.
        assertEquals("secret", group("base5", "83"), "Team Rocket's Dark Raichu")
        assertEquals(listOf("lv-x" to 5, "shiny" to 3, "secret" to 3), groups("dp7"), "Stormfront's SH1-SH3 and its Charizard line")
        assertEquals(listOf("holo" to 32, "secret" to 6), groups("ecard3"), "Skyridge's H holos, and its Crystal Pokémon past /144")
        assertEquals(emptyList<Pair<String, Int>>(), groups("si1"), "Southern Islands has no rarities")
        // Set by hand, where TCGdex's rarity doesn't say it (Kevin, 2026-12-16).
        assertEquals(listOf("pokemon-gx" to 4, "shining" to 6, "full-art" to 3, "secret" to 5), groups("sm3.5"), "Shining Legends' Shining Pokémon")
        assertEquals("shining", group("sm3.5", "40"), "Shining Mew")
        assertEquals("pokemon-gx", group("sm3.5", "39"), "the regular Mewtwo-GX beside it")
        assertEquals("pokemon-gx", group("sm3.5", "10"), "Entei-GX, a Holo Rare in TCGdex")
        assertEquals(listOf("gold-star" to 2), groups("pop5"), "POP Series 5's Espeon and Umbreon")
    }

    @Test
    fun aSubsetIsOneSwitchWithNoGroupsOfItsOwn() {
        // Crown Zenith's Galarian Gallery has Ultra and Secret Rares; its one switch is the subset's.
        val crownZenith = catalogueVersions("swsh12.5", "swsh12.5gg")
        assertEquals(listOf("pokemon-v" to 30, "full-art" to 13, "secret" to 1), rarityGroups(crownZenith), "its second Rayquaza VMAX, 102, is a regular one")
        assertEquals(true, crownZenith.filter { it.setId == "swsh12.5gg" }.all { it.rarityGroup == null })
        val off = setOf(raritySwitch("full-art"), raritySwitch("secret"))
        assertEquals(230 - 14, setProgress(crownZenith, emptySet(), Set, off).total, "the gallery's 70 cards still count")
    }

    @Test
    fun olderErasTopRegularCardsAreASwitch() {
        // Kevin, 2026-12-16: each era's top pull can be left out.
        fun groups(setId: String) = rarityGroups(catalogueVersions(setId))
        assertEquals(listOf("holo" to 16), groups("base1"))
        assertEquals(listOf("holo" to 17, "secret" to 1), groups("base5"), "Dark Raichu is a holo, and the secret rare")
        assertEquals(listOf("holo" to 16, "shining" to 8), groups("neo4"))
        assertEquals(listOf("pokemon-ex" to 10, "gold-star" to 2), groups("ex15"))
        assertEquals(listOf("pokemon-ex" to 2), groups("pop1"), "POP's ex cards, set by hand")
        assertEquals(listOf("prime" to 6, "legend" to 6, "secret" to 1), groups("hgss2"))
        assertEquals(listOf("pokemon-ex-caps" to 6, "full-art" to 8, "secret" to 6), groups("bw9"), "Plasma Freeze's Pokémon-EX, \"Rare\" in TCGdex")
        // Base Set without its holos, at each level: a holo's Unlimited, Shadowless and 1st Edition prints go together.
        val baseSet = catalogueVersions("base1")
        val nonHolo = setOf(raritySwitch("holo"))
        assertEquals(86, setProgress(baseSet, emptySet(), Set, nonHolo).total)
        assertEquals(304 - 46, setProgress(baseSet, emptySet(), Master, nonHolo).total)
    }

    @Test
    fun paldeanFatesShinyPokemonExAreTheirOwnSwitch() {
        val paldeanFates = catalogueVersions("sv04.5")
        assertEquals(
            listOf("double-rare" to 10, "shiny" to 120, "shiny-ex" to 12, "illustration" to 3, "full-art" to 5, "special-illustration" to 8, "secret" to 6),
            rarityGroups(paldeanFates),
        )
        assertEquals(245 - 12, setProgress(paldeanFates, emptySet(), Set, setOf(raritySwitch("shiny-ex"))).total)
    }

    @Test
    fun switchingAGroupOffAndOnAgainBringsItsTicksBack() {
        // Someone tracking Evolving Skies ticks a secret rare, leaves the secret rares out, then wants them again.
        val evolvingSkies = catalogueVersions("swsh7")
        val ticks = setOf("swsh7-1:normal", "swsh7-215:holo")
        val before = setProgress(evolvingSkies, ticks, Master, emptySet())
        val off = setProgress(evolvingSkies, ticks, Master, setOf(raritySwitch("secret")))
        assertEquals(2, before.ticked)
        assertEquals(1, off.ticked)
        assertEquals(before, setProgress(evolvingSkies, ticks, Master, emptySet()), "the ticks never changed, only what's counted")
        // A switch for a group the set doesn't have changes nothing.
        assertEquals(before, setProgress(evolvingSkies, ticks, Master, setOf(raritySwitch("gold-star"))))
    }

    @Test
    fun aMasterSwitchSaysOnlyTheVersionsItWouldAdd() {
        // The level step's "1st Edition · 101 versions". With the holo rares left out it's 86: a holo's editions go too.
        val baseSet = catalogueVersions("base1")
        assertEquals(mapOf("shadowless" to 101, "1st-edition" to 101), masterSwitchCounts(baseSet, emptySet()))
        assertEquals(mapOf("shadowless" to 86, "1st-edition" to 86), masterSwitchCounts(baseSet, setOf(raritySwitch("holo"))))
        // Its own switch being off doesn't empty its count: that's what switching it on would add.
        assertEquals(mapOf("shadowless" to 86, "1st-edition" to 86), masterSwitchCounts(baseSet, setOf(raritySwitch("holo"), "1st-edition")))
        assertEquals(258 - 86, setProgress(baseSet, emptySet(), Master, setOf(raritySwitch("holo"), "1st-edition")).total)
        // A switched-off subset's patterns aren't counted either, as before.
        assertEquals(mapOf("reverse-pokeball" to 100, "reverse-masterball" to 67), masterSwitchCounts(prismatic, emptySet()))
    }
}
