package com.pixel.pokecollect.catalogue

import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.RarityGroups
import com.pixel.pokecollect.data.bulkAdds
import com.pixel.pokecollect.data.bulkPieces
import com.pixel.pokecollect.data.countsWith
import com.pixel.pokecollect.data.isComplete
import com.pixel.pokecollect.data.raritySwitch
import com.pixel.pokecollect.data.switchedOffAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tick in bulk over the whole bundled catalogue (Kevin, 2026-12-21): for every set someone can track, at both levels,
 * with every switch on and with every rarity group off, choosing every row completes the set, and nothing a row
 * ticks is outside what the challenge counts. The rows can't miss a card, whatever TCGdex's data does.
 */
class BulkTickCatalogueTest {

    @Test
    fun choosingEveryRowCompletesEverySet() {
        val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))
        val cardsOf = index.sets.associate { it.id to CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        var checked = 0
        for (set in index.sets.filter { it.isTrackable }) {
            val subsets = index.sets.filter { it.parentSetId == set.id }
            val cards = cardsOf.getValue(set.id) + subsets.flatMap { cardsOf.getValue(it.id) }
            for (level in ChallengeLevel.entries) {
                for (switches in listOf(emptySet(), RarityGroups.map { raritySwitch(it) }.toSet())) {
                    val off = switchedOffAt(level, switches)
                    if (cards.none { card -> card.versions.any { it.countsWith(off) } }) continue
                    val pieces = bulkPieces(set, subsets, cards, emptySet(), level, off)
                    val adds = bulkAdds(pieces, cards, emptySet(), level, off)
                    assertTrue(adds.all { it.countsWith(off) }, "${set.id} at $level ticks something it doesn't count")
                    assertEquals(adds.size, adds.distinctBy { it.id }.size, "${set.id} at $level ticks a version twice")
                    assertTrue(isComplete(cards, adds.mapTo(HashSet()) { it.id }, level, off), "${set.id} at $level, switched off $switches")
                    checked++
                }
            }
        }
        assertTrue(checked > 400, "only $checked sets checked")
    }
}
