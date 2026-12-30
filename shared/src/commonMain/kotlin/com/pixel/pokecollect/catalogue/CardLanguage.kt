package com.pixel.pokecollect.catalogue

/**
 * The language a set's cards are printed in. English is the catalogue's own; another language is a file of names
 * beside it ([CatalogueLanguages]), so a language here is offered only once the build has its file.
 *
 * The entries' [code]s are stored with people's challenges and are TCGdex's folders for pictures: never change one.
 */
enum class CardLanguage(val code: String, val label: String) {
    English("en", "English"),
    French("fr", "French"),
    ;

    companion object {
        fun of(code: String): CardLanguage? = entries.firstOrNull { it.code == code }
    }
}
