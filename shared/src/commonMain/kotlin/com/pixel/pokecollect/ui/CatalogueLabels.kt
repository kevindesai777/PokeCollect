package com.pixel.pokecollect.ui

import com.pixel.pokecollect.catalogue.CardCategory
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.data.EditionKinds
import com.pixel.pokecollect.designsystem.components.SleeveFoil

/** How a version kind ("reverse-pokeball") shows up: its sleeve, the sleeve's label, and its name in menus. */
internal class KindLabel(val foil: SleeveFoil, val short: String, val long: String)

internal fun kindLabel(kind: String): KindLabel = when (kind) {
    "normal" -> KindLabel(SleeveFoil.Plain, "Normal", "Normal")
    "holo" -> KindLabel(SleeveFoil.Holo, "Holo", "Holo")
    "reverse" -> KindLabel(SleeveFoil.Reverse, "Reverse", "Reverse holo")
    "reverse-pokeball" -> KindLabel(SleeveFoil.PokeBall, "Poké", "Poké Ball reverse")
    "reverse-masterball" -> KindLabel(SleeveFoil.MasterBall, "Master", "Master Ball reverse")
    "reverse-energy" -> KindLabel(SleeveFoil.Energy, "Energy", "Energy reverse")
    "reverse-duskball" -> KindLabel(SleeveFoil.DuskBall, "Dusk", "Dusk Ball reverse")
    "reverse-loveball" -> KindLabel(SleeveFoil.LoveBall, "Love", "Love Ball reverse")
    "reverse-friendball" -> KindLabel(SleeveFoil.FriendBall, "Friend", "Friend Ball reverse")
    "reverse-quickball" -> KindLabel(SleeveFoil.QuickBall, "Quick", "Quick Ball reverse")
    "reverse-team-rocket" -> KindLabel(SleeveFoil.TeamRocket, "Rocket", "Team Rocket reverse")
    "reverse-peelable-ditto" -> KindLabel(SleeveFoil.Ditto, "Ditto", "Peelable Ditto reverse")
    "1st-edition" -> KindLabel(SleeveFoil.FirstEdition, "1st Ed", "1st Edition")
    "shadowless" -> KindLabel(SleeveFoil.Shadowless, "Shadowless", "Shadowless")
    else -> KindLabel(SleeveFoil.Plain, kind.replaceFirstChar { it.uppercase() }, kind)
}

/** A rarity group's switch on the level step ("Set includes"). */
internal fun rarityGroupLabel(group: String): String = when (group) {
    "holo" -> "Holo rares"
    "pokemon-ex" -> "Pokémon-ex"
    "lv-x" -> "Pokémon LV.X"
    "prime" -> "Pokémon Prime"
    "legend" -> "Pokémon LEGEND"
    "pokemon-ex-caps" -> "Pokémon-EX"
    "break" -> "Pokémon BREAK"
    "pokemon-gx" -> "Pokémon-GX"
    "pokemon-v" -> "Pokémon V, VMAX, VSTAR"
    "double-rare" -> "Double rares"
    "shining" -> "Shining Pokémon"
    "gold-star" -> "Gold Stars"
    "shiny" -> "Shiny Pokémon"
    "shiny-ex" -> "Shiny Pokémon ex"
    "pikachu" -> "Pikachu rares"
    "illustration" -> "Illustration rares"
    "full-art" -> "Full arts"
    "alt-art" -> "Alt arts"
    "mega-attack" -> "Mega Attack rares"
    "special-illustration" -> "Special illustration rares"
    "futuristic" -> "Futuristic rares"
    "character" -> "Character rares"
    "rainbow" -> "Rainbow rares"
    "alt-art-secret" -> "Alt art secret rares"
    "secret" -> "Secret rares"
    else -> group.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

/**
 * A version's labels on its card: its kind's, unless [onCard] (the card's versions shown) has another of the same
 * kind. Then the foil or stamp in its ID tells them apart: BW13 Minccino's two holos are "Cosmos" and "Cracked"
 * on their sleeves, "Cosmos holo" and "Cracked Ice holo" on the card page. A promo's plain holo beside its Cosmos
 * holo stays "Holo". The sleeve's pattern stays the kind's. Beside a 1st Edition or Shadowless print, the card's
 * own print is its "Unlimited" one.
 */
internal fun versionLabel(version: CatalogueVersion, onCard: List<CatalogueVersion>): KindLabel {
    val label = kindLabel(version.kind)
    if (version.kind in setOf("normal", "holo") && onCard.any { it.kind in EditionKinds }) {
        return KindLabel(label.foil, "Unlim.", if (version.kind == "normal") "Unlimited" else "Unlimited holo")
    }
    if (onCard.count { it.kind == version.kind } < 2) return label
    val extra = version.id.substringAfter(':').removePrefix(version.kind).trimStart('-', '+')
    if (extra.isEmpty()) return label
    val parts = extra.split('+').map { part ->
        finishNames[part] ?: part.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }.let { it.substringBefore(' ') to it }
    }
    val name = parts.joinToString(" ") { it.second }
    val long = if (version.kind == "normal") name else "$name ${label.long.lowercase()}"
    return KindLabel(label.foil, parts.first().first, long)
}

/** What a foil or stamp in a version's ID is called: (on a sleeve, which has room for about 7 letters; in full). */
private val finishNames = mapOf(
    "cosmos" to ("Cosmos" to "Cosmos"),
    "cracked-ice" to ("Cracked" to "Cracked Ice"),
    "tinsel" to ("Tinsel" to "Tinsel"),
    "mirror" to ("Mirror" to "Mirror"),
    "rainbow" to ("Rainbow" to "Rainbow"),
    "gold" to ("Gold" to "Gold"),
    "pre-release" to ("Prerel." to "Prerelease"),
    "player-rewards-program" to ("Rewards" to "Player Rewards"),
    "asia-2023-24" to ("Asia" to "Asia 2023–24"),
    "high-plains" to ("Plains" to "High Plains"),  // XY Vivillon's second wing pattern
    "sequin" to ("Sequin" to "Sequin"),  // SM promos' second print
)

/**
 * The breakdown's names, in the plural ("Reverse 32/79"). Normal and holo prints are "Cards": a
 * card's own print, whichever finish it has.
 */
internal fun breakdownLabel(kind: String): String = when (kind) {
    "reverse" -> "Reverse"
    "reverse-pokeball" -> "Poké Ball"
    "reverse-masterball" -> "Master Ball"
    else -> kindLabel(kind).long.removeSuffix(" reverse")
}

/** TCGdex's types use the card game's names; the design system's colours and effects use the games'. */
internal fun designType(tcgType: String?): String? = when (tcgType) {
    null -> null
    "lightning" -> "electric"
    "darkness" -> "dark"
    "metal" -> "steel"
    "colorless" -> "normal"
    else -> tcgType
}

/** What the card page's tag says for a trainer or an energy. */
internal fun subtypeLabel(card: CatalogueCard): String? = when (card.subtype) {
    null -> null
    "supporter" -> "Supporter"
    "item" -> "Item"
    "tool" -> "Pokémon Tool"
    "stadium" -> "Stadium"
    "technical-machine" -> "Technical Machine"
    "rockets-secret-machine" -> "Rocket's Secret Machine"
    "basic" -> "Basic Energy"
    "special" -> "Special Energy"
    else -> card.subtype.replaceFirstChar { it.uppercase() }
}.takeIf { card.category != CardCategory.Pokemon }

/** "Mar 2026" from "2026-03-27". */
internal fun releaseMonth(date: String): String {
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val month = date.substring(5, 7).toIntOrNull()?.let { months.getOrNull(it - 1) } ?: return date.take(4)
    return "$month ${date.take(4)}"
}
