package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueFiles
import com.pixel.pokecollect.catalogue.catalogueFileText
import com.pixel.pokecollect.catalogue.searchWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A set's screen on the real catalogue: sections, Have / Missing per level and kind, search, kept cards. */
class SetViewTest {

    private val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))
    private fun set(id: String) = index.sets.single { it.id == id }
    private fun cards(vararg ids: String): List<CatalogueCard> =
        ids.flatMap { CatalogueFiles.parseSet(set(it), catalogueFileText("$it.json")) }
    private val names = index.sets.associate { it.id to it.name }

    private val prismatic = set("sv08.5")
    private val prismaticCards = cards("sv08.5")
    private val brilliantStars = set("swsh9")
    private val brilliantStarsCards = cards("swsh9", "swsh9tg")
    private val exeggcute = listOf("normal", "reverse", "reverse-pokeball", "reverse-masterball").map { "sv08.5-001:$it" }.toSet()

    private fun sections(
        set: CardSet,
        cards: List<CatalogueCard>,
        subsets: List<CardSet> = emptyList(),
        ticks: Set<String> = emptySet(),
        level: ChallengeLevel = ChallengeLevel.Master,
        off: Set<String> = emptySet(),
        view: SetViewOptions = SetViewOptions(),
        keep: Set<String> = emptySet(),
        query: String = "",
        groupByRarity: Boolean = false,
    ) = setSections(set, subsets, names, cards, ticks, level, off, view, keep, query, groupByRarity)

    // ---- An illustrator's cards (Kevin, 2026-12-17) --------------------------------------------------------

    private val setsById = index.sets.associateBy { it.id }
    private val allCards by lazy { index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) } }
    private fun cardsBy(illustratorId: String) = allCards.filter { illustratorId in it.illustratorIds }

    @Test
    fun anIllustratorsCardsAreASectionPerSetOldestFirst() {
        val morii = cardsBy("yuka-morii")
        val sections = illustratorSections(morii, setsById, emptySet(), ChallengeLevel.Master, emptySet(), SetViewOptions(order = SetOrder.OldestFirst))
        assertEquals(listOf("Neo Discovery", "Neo Revelation", "Neo Destiny"), sections.take(3).map { it.title })
        assertEquals("2001", sections.first().subtitle)
        assertEquals(listOf("37", "53", "56", "60"), sections.first().cards.map { it.number }, "a set's cards in number order")
        assertEquals(morii.size, sections.sumOf { it.cards.size }, "every card once")
        assertEquals(morii.map { it.setId }.toSet().size, sections.size, "one section per set")
        val dates = sections.map { s -> setsById.values.single { it.name == s.title && s.cards.first().setId == it.id }.releaseDate }
        assertEquals(dates.sorted(), dates)

        val newest = illustratorSections(morii, setsById, emptySet(), ChallengeLevel.Master, emptySet(), SetViewOptions(order = SetOrder.NewestFirst))
        assertEquals(listOf("37", "53", "56", "60"), newest.last().cards.map { it.number }, "still number order inside a set")
        // Newest first: the sets' dates turned round, and a subset still after its own set (same date).
        val newestIds = newest.map { it.cards.first().setId }
        assertEquals(newestIds.map { setsById.getValue(it).releaseDate }.sortedDescending(), newestIds.map { setsById.getValue(it).releaseDate })
        assertTrue(newestIds.indexOf("swsh12.5") < newestIds.indexOf("swsh12.5gg"), "Crown Zenith before its Galarian Gallery")
        assertTrue(sections.map { it.cards.first().setId }.let { it.indexOf("swsh12.5") < it.indexOf("swsh12.5gg") })
    }

    @Test
    fun anIllustratorsScreenShowsHaveAndMissingAndFindsBySetName() {
        val morii = cardsBy("yuka-morii")
        val corsola = morii.single { it.id == "neo2-37" }
        val ticks = setOf(corsola.versions.first().id)
        fun shown(show: SetShow, level: ChallengeLevel = ChallengeLevel.Set) =
            illustratorSections(morii, setsById, ticks, level, emptySet(), SetViewOptions(show = show, order = SetOrder.OldestFirst)).flatMap { it.cards }
        assertEquals(listOf(corsola.id), shown(SetShow.Have).map { it.id })
        assertEquals(morii.size - 1, shown(SetShow.Missing).size)
        // At Master, one of Corsola's two prints is ticked: it's still missing something.
        assertTrue(corsola.id in shown(SetShow.Missing, ChallengeLevel.Master).map { it.id })

        fun find(query: String) = illustratorSections(morii, setsById, emptySet(), ChallengeLevel.Master, emptySet(), SetViewOptions(order = SetOrder.OldestFirst), query = query)
        assertEquals(listOf("Neo Discovery"), find("neo disc").map { it.title }, "every card of a set, by its name")
        assertEquals(4, find("neo disc").single().cards.size)
        assertEquals(listOf("neo2-37"), find("corsola").flatMap { it.cards }.map { it.id })
    }

    @Test
    fun theOrdersAreEachScreensOwn() {
        assertEquals(SetOrder.NumberUp, SetOrders.first())
        assertEquals(listOf(SetOrder.OldestFirst, SetOrder.NewestFirst), IllustratorOrders)
        assertTrue(IllustratorOrders.none { it in SetOrders })
    }

    @Test
    fun unnumberedEnergiesAreNotSecretRares() {
        // Sun & Moon's 2017 basic Energies: TCGdex numbers them 164-172, past the 149 printed.
        val sunMoon = sections(set("sm1"), cards("sm1")).associate { it.title to it.cards }
        assertEquals((150..163).map { "$it" }, sunMoon.getValue("Secret rares").map { it.number }.sortedBy { it.toInt() })
        assertTrue(sunMoon.getValue("Main set").any { it.number == "164" })
    }

    @Test
    fun aquapolisLetteredAndHoloNumbersAreInTheMainSet() {
        // 50a/147 and H1/H32 print within a total; 148-150/147 are the secret rares (Bulbapedia).
        val aquapolis = sections(set("ecard2"), cards("ecard2")).associate { it.title to it.cards }
        assertEquals(listOf("148", "149", "150"), aquapolis.getValue("Secret rares").map { it.number })
        val main = aquapolis.getValue("Main set").map { it.number }
        assertEquals(183, main.size)
        assertTrue("50a" in main && "H01" in main)
        assertEquals(listOf("49", "50a", "50b", "51"), main.subList(main.indexOf("49"), main.indexOf("49") + 4))
        assertEquals("H01", main[main.indexOf("147") + 1], "the H holos come after the numbered cards")

        fun find(query: String) = sections(set("ecard2"), cards("ecard2"), query = query).single().cards.map { it.number }
        assertEquals(listOf("50a", "50b"), find("50"))
        assertEquals(listOf("50a"), find("50a"))
        assertEquals(listOf("H01") + (10..19).map { "H$it" }, find("h1"), "as TG1 finds TG01 and TG10-TG19 while typed")
        assertEquals(listOf("H01"), find("h01"))
    }

    @Test
    fun theMainSetSecretRaresAndSubsetsAreSections() {
        val bySection = sections(brilliantStars, brilliantStarsCards, subsets = listOf(set("swsh9tg"))).associate { it.title to it.cards.size }
        assertEquals(mapOf<String?, Int>("Main set" to 172, "Secret rares" to 14, "Trainer Gallery" to 30), bySection)

        val galleryOff = sections(brilliantStars, brilliantStarsCards, subsets = listOf(set("swsh9tg")), off = setOf("swsh9tg"))
        assertEquals(listOf("Main set", "Secret rares"), galleryOff.map { it.title })
    }

    @Test
    fun cardsFiledFromAnotherSetGetTheirOwnSection() {
        // MEE 009-016 count in 30th Celebration (plan.md, rule 3).
        val titles = sections(set("30th"), cards("30th")).associate { it.title to it.cards.size }
        assertEquals(8, titles["Mega Evolution Energy"])
        assertEquals(128, titles["Main set"])
        assertEquals(30, titles["Secret rares"], "the RGB Mews are a subset of their own")

        // Filed from 30th Celebration itself, they're still a subset: its section, in R, G, B order.
        val withMews = sections(set("30th"), cards("30th", "30th-rgb"), subsets = listOf(set("30th-rgb")))
        assertEquals(listOf("30th-R", "30th-G", "30th-B"), withMews.single { it.title == "RGB Mews" }.cards.map { it.id })
    }

    @Test
    fun missingDependsOnTheLevel() {
        fun missing(level: ChallengeLevel, ticks: Set<String>) =
            sections(prismatic, prismaticCards, ticks = ticks, level = level, view = SetViewOptions(show = SetShow.Missing)).sumOf { it.cards.size }

        val oneReverse = setOf("sv08.5-001:reverse")
        // Set level: one ticked version is the card. Master: every version.
        assertEquals(179, missing(ChallengeLevel.Set, oneReverse))
        assertEquals(180, missing(ChallengeLevel.Master, oneReverse))
        assertEquals(179, missing(ChallengeLevel.Master, exeggcute))
    }

    @Test
    fun theVersionFilterNarrowsToOneKind() {
        val missingMasterBalls = sections(
            prismatic, prismaticCards, ticks = exeggcute,
            view = SetViewOptions(show = SetShow.Missing, kind = "reverse-masterball"),
        ).sumOf { it.cards.size }
        assertEquals(66, missingMasterBalls, "67 Master Ball reverses, one ticked")

        val allWithPokeBall = sections(prismatic, prismaticCards, view = SetViewOptions(kind = "reverse-pokeball")).sumOf { it.cards.size }
        assertEquals(100, allWithPokeBall)
    }

    @Test
    fun aCardTickedUnderMissingStaysUntilTheViewChanges() {
        val missing = SetViewOptions(show = SetShow.Missing)
        val shown = sections(prismatic, prismaticCards, ticks = exeggcute, view = missing, keep = setOf("sv08.5-001"))
        assertTrue(shown.flatMap { it.cards }.any { it.id == "sv08.5-001" })
    }

    @Test
    fun searchFindsByNameOrNumberAndIgnoresTheView() {
        fun find(query: String) = sections(
            brilliantStars, brilliantStarsCards, subsets = listOf(set("swsh9tg")), query = query,
            view = SetViewOptions(show = SetShow.Have),
        ).single().cards.map { it.id }

        assertEquals(listOf("swsh9-001"), find("1").filter { it == "swsh9-001" })
        assertEquals(listOf("swsh9tg-TG01"), find("TG01"))
        assertTrue(find("charizard").isNotEmpty())
        assertTrue(find("charizard").all { "charizard" in brilliantStarsCards.first { c -> c.id == it }.name.lowercase() })
    }

    @Test
    fun aLetteredNumberIsFoundWhileItIsTyped() {
        fun find(query: String) = sections(brilliantStars, brilliantStarsCards, subsets = listOf(set("swsh9tg")), query = query)
            .single().cards
        assertEquals((1..9).map { "swsh9tg-TG0$it" }, find("TG0").map { it.id })
        assertEquals(30, find("tg").size)
        assertEquals(listOf("swsh9tg-TG01") + (10..19).map { "swsh9tg-TG$it" }, find("tg1").map { it.id })
        assertEquals(listOf("swsh9tg-TG01"), find("tg01").map { it.id })
        // One letter stays a name search...
        assertTrue(find("t").all { card -> searchWords(card.name).any { it.startsWith("t") } })
        // ...except for a card numbered just that letter.
        val mews = sections(set("30th"), cards("30th", "30th-rgb"), subsets = listOf(set("30th-rgb")), query = "b").single().cards
        assertTrue(mews.any { it.id == "30th-B" })
    }

    @Test
    fun theOwnPrintIsNormalThenHoloThenTheOnlyVersion() {
        val exeggcuteCard = prismaticCards.single { it.id == "sv08.5-001" }
        assertEquals("normal", exeggcuteCard.ownPrint(emptySet())?.kind)
        val holoOnly = prismaticCards.first { card -> card.versions.map { it.kind } == listOf("holo") }
        assertEquals("holo", holoOnly.ownPrint(emptySet())?.kind)
        // McDonald's 2021 has both a normal and a holo of each card.
        val mcdonalds = cards("2021swsh").first { card -> card.versions.map { it.kind }.containsAll(listOf("normal", "holo")) }
        assertEquals("normal", mcdonalds.ownPrint(emptySet())?.kind)
        // Two holos (a promo and its cosmos holo): the first, the plain one.
        val dondozo = cards("svp").single { it.number == "012" }
        assertEquals("svp-012:holo", dondozo.ownPrint(emptySet())?.id)
    }

    @Test
    fun theSetLevelTickRecordsTheOwnPrintAndUnticksEveryVersion() {
        val card = prismaticCards.single { it.id == "sv08.5-001" }
        fun v(kind: String) = card.versions.single { it.kind == kind }

        assertEquals(listOf(TickChange(v("normal"), true)), card.setLevelTick(emptySet(), emptySet(), ticked = true))
        // Unticking takes off every counted version, a reverse from the card page included...
        assertEquals(
            listOf(TickChange(v("normal"), false), TickChange(v("reverse"), false)),
            card.setLevelTick(setOf(v("normal").id, v("reverse").id), emptySet(), ticked = false),
        )
        // ...but not a switched-off one, which isn't on screen.
        assertEquals(
            listOf(TickChange(v("normal"), false)),
            card.setLevelTick(setOf(v("normal").id, v("reverse-masterball").id), setOf("reverse-masterball"), ticked = false),
        )
    }

    @Test
    fun cardsTickedAsTheirOwnPrintAreCountedForTheMoveToMaster() {
        val ticks = setOf(
            "sv08.5-001:normal", // only its own print: counted
            "sv08.5-002:normal", "sv08.5-002:reverse", // two versions ticked: the person said which
            "sv08.5-003:reverse", // a reverse, ticked on the card page
        )
        val holoOnly = prismaticCards.first { card -> card.versions.map { it.kind } == listOf("holo") }
        // A card with one version can't be anything else.
        assertEquals(1, ticksAsOwnPrint(prismaticCards, ticks + holoOnly.versions.single().id, emptySet()))
    }

    /** By letter, whatever its accent: French names from É or Œ on aren't after Z. */
    @Test
    fun accentedNamesAreInTheirPlaceAToZ() {
        val french = listOf("Zeraora", "Évoli", "Feunard", "Œuf", "Dracaufeu", "Ossatueur", "Échange")
        val cards = prismaticCards.take(french.size).mapIndexed { i, card -> card.copy(name = french[i]) }
        fun names(order: SetOrder) = sections(prismatic, cards, view = SetViewOptions(order = order)).single().cards.map { it.name }
        val aToZ = listOf("Dracaufeu", "Échange", "Évoli", "Feunard", "Œuf", "Ossatueur", "Zeraora")
        assertEquals(aToZ, names(SetOrder.NameUp))
        assertEquals(aToZ.reversed(), names(SetOrder.NameDown))
    }

    @Test
    fun ordersByNameAndRarity() {
        val byName = sections(prismatic, prismaticCards, view = SetViewOptions(order = SetOrder.NameUp)).first().cards
        assertEquals(byName.map { it.name.lowercase() }, byName.map { it.name.lowercase() }.sorted())
        val commonest = sections(prismatic, prismaticCards, view = SetViewOptions(order = SetOrder.CommonestFirst)).first().cards
        assertEquals("Common", commonest.first().rarity)
        val rarest = sections(prismatic, prismaticCards, view = SetViewOptions(order = SetOrder.RarestFirst)).first().cards
        val ranks = rarest.map { rarityRank(it.rarity) }
        assertEquals(ranks.maxOf { it }, ranks.first())
        assertEquals(ranks.sortedDescending(), ranks)
        assertEquals(rarest.size, commonest.size)
    }

    @Test
    fun thePreviewGroupsTheWholeSetByRarity() {
        val gallery = listOf(set("swsh9tg"))
        fun preview(order: SetOrder) =
            sections(brilliantStars, brilliantStarsCards, subsets = gallery, view = SetViewOptions(order = order), groupByRarity = true)

        val rarest = preview(SetOrder.RarestFirst)
        // One section per rarity, the rarest first, with the Trainer Gallery's cards among the rest.
        assertEquals(rarest.map { rarityRank(it.title) }.sortedDescending(), rarest.map { rarityRank(it.title) })
        assertTrue(rarest.all { section -> section.cards.all { it.rarity == section.title } })
        assertEquals(brilliantStarsCards.size, rarest.sumOf { it.cards.size })
        // Secret Rare: the main set's gold cards (173-186) and the Trainer Gallery's two, together.
        assertEquals("Secret Rare", rarest.first().title)
        assertEquals(setOf("swsh9", "swsh9tg"), rarest.first().cards.mapTo(HashSet()) { it.setId })
        assertEquals("Common", preview(SetOrder.CommonestFirst).first().title)

        // Number order keeps the set's own sections, and the set screen keeps them for rarity too.
        assertEquals(listOf("Main set", "Secret rares", "Trainer Gallery"), preview(SetOrder.NumberUp).map { it.title })
        val tracked = sections(brilliantStars, brilliantStarsCards, subsets = gallery, view = SetViewOptions(order = SetOrder.RarestFirst))
        assertEquals(listOf("Main set", "Secret rares", "Trainer Gallery"), tracked.map { it.title })
    }

    @Test
    fun aSwitchedOffRarityGroupLeavesTheSetsScreen() {
        val evolvingSkies = set("swsh7")
        val all = sections(evolvingSkies, cards("swsh7")).associate { it.title to it.cards.size }
        assertEquals(mapOf<String?, Int>("Main set" to 203, "Secret rares" to 34), all)
        // "Secret rares" off leaves the gold cards out; the section keeps the rainbow cards and alternate-art VMAX.
        val withoutGold = sections(evolvingSkies, cards("swsh7"), off = setOf(raritySwitch("secret"))).associate { it.title to it.cards.size }
        assertEquals(mapOf<String?, Int>("Main set" to 203, "Secret rares" to 22), withoutGold)
        val pastTheNumber = setOf(raritySwitch("rainbow"), raritySwitch("alt-art-secret"), raritySwitch("secret"))
        val asNumbered = sections(evolvingSkies, cards("swsh7"), off = pastTheNumber)
        assertEquals(203, asNumbered.single().cards.size, "one section, so no title")
        val regularOnly = sections(evolvingSkies, cards("swsh7"), off = pastTheNumber + raritySwitch("full-art") + raritySwitch("alt-art"))
        assertEquals((1..165).map { "$it" }, regularOnly.single().cards.map { it.number })
        // Search doesn't find a card that isn't counted.
        assertEquals(0, sections(evolvingSkies, cards("swsh7"), off = pastTheNumber, query = "215").single().cards.size)
    }

    @Test
    fun tickingAtTheSetLevelNeverTouchesASwitchedOffGroup() {
        val umbreonVmaxAlt = cards("swsh7").single { it.number == "215" }
        val off = setOf(raritySwitch("alt-art-secret"))
        val ticked = setOf("swsh7-215:holo")
        assertEquals(0, umbreonVmaxAlt.countedVersions(off).size)
        assertEquals(null, umbreonVmaxAlt.ownPrint(off))
        // The card isn't on screen while its group is off; nothing can tick or untick it.
        assertEquals(0, umbreonVmaxAlt.setLevelTick(ticked, off, ticked = false).size)
        assertEquals(0, umbreonVmaxAlt.setLevelTick(emptySet(), off, ticked = true).size)
        assertEquals(null, umbreonVmaxAlt.has(ticked, ChallengeLevel.Set, off, kind = null))
        // With the group on, it behaves like any card.
        assertEquals(listOf("swsh7-215:holo"), umbreonVmaxAlt.setLevelTick(ticked, emptySet(), ticked = false).map { it.version.id })
    }
}
