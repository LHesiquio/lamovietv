package com.lamovie.tv

// Names/short labels mirror the site's siteConfig.datas taxonomies.
object Taxonomy {
    private val genres = mapOf(
        8 to "Música", 17 to "Drama", 18 to "Comedia", 32 to "Acción", 33 to "Suspense",
        96 to "Terror", 97 to "Misterio", 115 to "Romance", 130 to "Aventura", 131 to "Ciencia ficción",
        164 to "Documental", 165 to "Historia", 180 to "Crimen", 229 to "Fantasía", 398 to "Familia",
        520 to "Animación", 674 to "Western", 703 to "Kids", 704 to "Sci-Fi & Fantasy",
        705 to "Action & Adventure", 786 to "War & Politics", 3056 to "Bélica",
        6787 to "Película de TV", 12485 to "Reality", 19824 to "Soap"
    )

    private val langs = mapOf(
        58651 to "latino", 58652 to "ingles", 58653 to "castellano", 58654 to "japones",
        58655 to "subtitulado", 58656 to "sueco", 58657 to "hindi", 58658 to "italiano",
        58660 to "aleman", 58661 to "portugues", 58663 to "taiwanes", 58665 to "frances",
        58666 to "polaco", 58667 to "coreano", 93520 to "chino", 95167 to "arabe",
        95619 to "filipino", 95685 to "indonesio"
    )

    fun genreNames(ids: List<Int>): List<String> = ids.mapNotNull { genres[it] }

    fun langShort(ids: List<Int>): String =
        ids.mapNotNull { langs[it] }.distinct().map { it.take(3).uppercase() }.joinToString(" ")

    fun langNames(ids: List<Int>): String =
        ids.mapNotNull { langs[it] }.distinct().joinToString(" / ")
}
