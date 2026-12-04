package com.pixel.pokecollect.ui

import com.pixel.pokecollect.catalogue.CardCategory
import com.pixel.pokecollect.catalogue.CatalogueCard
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
    else -> KindLabel(SleeveFoil.Plain, kind.replaceFirstChar { it.uppercase() }, kind)
}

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
