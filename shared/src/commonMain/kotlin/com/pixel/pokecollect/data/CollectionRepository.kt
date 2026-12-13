package com.pixel.pokecollect.data

import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.MenuChoice
import com.pixel.pokecollect.analytics.NoAnalytics
import com.pixel.pokecollect.query.Catalog
import com.pixel.pokecollect.query.CollectionQuery
import com.pixel.pokecollect.voice.CardName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The Dex Challenge's caught cards. The only class that knows about Room. ViewModels talk to this,
 * never to the DAO.
 *
 * Catching a card is what starts the Dex Challenge (Kevin, 2026-12-10): opening it from the first
 * question is only a look, so the first card caught (ticked, said or asked) puts it on home, or back
 * on home if it was removed.
 */
class CollectionRepository(
    private val dao: PokemonDao,
    private val challenges: ChallengeRepository,
    private val analytics: Analytics = NoAnalytics,
) {

    private val seeder = DatasetSeeder(dao)

    /**
     * Every species with its caught flag, re-emitted whenever either table changes.
     * Seeds the bundled dataset first, so the first emission is always the full list.
     */
    fun observeCollection(): Flow<List<PokemonWithCollection>> = flow {
        seeder.seedIfNeeded()
        emitAll(dao.observeAll())
    }

    /** Live results for a planned query; re-emits when the collection changes. */
    fun observeMatching(query: CollectionQuery): Flow<List<PokemonWithCollection>> =
        dao.observeMatching(query.generations.isEmpty(), query.generations, query.type, query.caught)

    suspend fun catalog(): Catalog {
        seeder.seedIfNeeded()
        return Catalog(maxGeneration = dao.maxGeneration() ?: 0, types = dao.types())
    }

    /** Every card's name, for matching what was said. */
    suspend fun cardNames(): List<CardName> {
        seeder.seedIfNeeded()
        return dao.allPokemon().map { CardName(it.id, it.name, it.slug) }
    }

    suspend fun setCaught(pokemonId: Int, caught: Boolean) {
        if (!caught) {
            dao.upsertCollection(CollectionEntity(pokemonId, caught = false))
            return
        }
        catching { dao.upsertCollection(CollectionEntity(pokemonId, caught = true)) }
    }

    suspend fun markCaught(pokemonIds: Collection<Int>) {
        if (pokemonIds.isEmpty()) return
        catching { dao.upsertCollection(pokemonIds.map { CollectionEntity(it, caught = true) }) }
    }

    /** One catch at a time, so two quick ones can't both see the last card go in. */
    private val catches = Mutex()

    /** Writes a catch: it starts the Dex Challenge, and the one that fills it reports it completed. */
    private suspend fun catching(write: suspend () -> Unit) = catches.withLock {
        val missingBefore = dao.missingCount()
        write()
        challenges.startDexChallenge()
        if (missingBefore > 0 && dao.missingCount() == 0) {
            analytics.track(AnalyticsEvent.ChallengeCompleted(ChallengeKind.Dex, setId = null, level = null))
        }
    }

    /** Whether anything is caught: a Dex Challenge with progress, even one removed from home. */
    suspend fun anyCaught(): Boolean = dao.caughtCount() > 0

    /** Start fresh: no Pokémon caught. Sets keep their own ticks. */
    suspend fun clearCaught() {
        dao.clearCollection()
        analytics.track(AnalyticsEvent.ChallengeMenu(MenuChoice.StartFresh, ChallengeKind.Dex))
    }
}
