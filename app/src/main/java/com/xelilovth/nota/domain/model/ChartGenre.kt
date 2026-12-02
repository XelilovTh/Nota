package com.xelilovth.nota.domain.model

/** A Deezer chart category. [id] is the Deezer genre id (0 = overall top chart). */
data class ChartGenre(
    val id: Int,
    val name: String,
)

object ChartGenres {
    /**
     * Genres whose charts are well filled. Deezer charts follow the listener's region, so smaller
     * genres (Reggae, Blues, Metal...) returned only 1-8 tracks from Azerbaijan and are left out.
     */
    val all: List<ChartGenre> = listOf(
        ChartGenre(0, "Top 100"),
        ChartGenre(132, "Pop"),
        ChartGenre(116, "Rap / Hip-Hop"),
        ChartGenre(152, "Rock"),
        ChartGenre(113, "Dance"),
        ChartGenre(165, "R&B"),
        ChartGenre(85, "Alternative"),
        ChartGenre(106, "Electro"),
        ChartGenre(197, "Latin"),
        ChartGenre(129, "Jazz"),
        ChartGenre(98, "Classical"),
        ChartGenre(173, "Films & Games"),
        ChartGenre(16, "Asian"),
    )

    fun byId(id: Int): ChartGenre = all.firstOrNull { it.id == id } ?: ChartGenre(id, "Top charts")
}
