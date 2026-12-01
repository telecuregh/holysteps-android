package com.holysteps.app.audio

/**
 * Instrumental hymns the app plays by itself: old public-domain tunes (every one written before 1900 by composers who
 * died long ago), played by a synthesizer on the phone, so there's nothing to license, download or stream. The notes
 * were checked against published public-domain transcriptions. See [parseScore] for the notation.
 */
class Hymn(
    val id: String,
    val title: String,
    val tune: String,
    val composer: String,
    val year: String,
    val key: String,
    /** Quarter notes per minute. */
    val bpm: Int,
    val blurb: String,
    val notation: String
) {
    val subtitle: String get() = "$tune · $composer, $year"
    /** Bump when a hymn's notes or the sound change, so saved renderings are made again. */
    val version: Int get() = HYMN_RENDER_VERSION
}

const val HYMN_RENDER_VERSION = 1

val HYMNS: List<Hymn> = listOf(
    Hymn(
        id = "amazing_grace", title = "Amazing Grace", tune = "New Britain", composer = "traditional American", year = "1829",
        key = "G", bpm = 72,
        blurb = "John Newton's words (1779) to a tune sung across America for nearly two centuries.",
        notation = """
            D12 | G24 B6 G6 | B24 A12 | G24 E12 | D24 D12 |
            G24 B6 G6 | B24 A6 B6 | d36- | d12 z12 B12 |
            d24 B6 G6 | B24 A12 | G24 E12 | D24 D12 |
            G24 B4 A4 G4 | B24 A12 | G36- | G24
        """.trimIndent()
    ),
    Hymn(
        id = "abide_with_me", title = "Abide with Me", tune = "Eventide", composer = "William H. Monk", year = "1861",
        key = "Eb", bpm = 56,
        blurb = "Henry Lyte's evening prayer for God's nearness, written near the end of his life.",
        notation = """
            G12 G6 F6 E12 B12 | c6 B6 B6 A6 G24 |
            G12 A6 B6 c12 B12 | A6 F6 G6 =A6 B24 |
            G12 G6 F6 E12 B12 | B6 _A6 A6 G6 F24 |
            F12 G6 A6 G6 F6 E6 A6 | G12 F12 E24
        """.trimIndent()
    ),
    Hymn(
        id = "joy_to_the_world", title = "Joy to the World", tune = "Antioch", composer = "arr. from G. F. Handel", year = "1836",
        key = "D", bpm = 100,
        blurb = "Isaac Watts's Psalm 98 hymn, a song of the Lord's coming that isn't only for Christmas.",
        notation = """
            d12 c9 B3 | A18 G6 | F12 E12 | D18 A6 |
            B18 B6 | c18 c6 | d18 d6 | d6 c6 B6 A6 |
            A9 G3 A6 d6 | d6 c6 B6 A6 | A9 G3 F6 F6 | F6 F6 F6 F3 G3 |
            A18 G3 F3 | E6 E6 E6 E3 F3 | G18 F3 E3 | D6 d12 B6 |
            A9 G3 F6 G6 | F12 E12 | D24
        """.trimIndent()
    ),
    Hymn(
        id = "ode_to_joy", title = "Joyful, Joyful, We Adore Thee", tune = "Hymn to Joy", composer = "Ludwig van Beethoven", year = "1824",
        key = "D", bpm = 96,
        blurb = "Beethoven's theme from his Ninth Symphony, the tune Henry van Dyke's hymn of praise is sung to.",
        notation = """
            F12 F12 G12 A12 | A12 G12 F12 E12 | D12 D12 E12 F12 | F18 E6 E24 |
            F12 F12 G12 A12 | A12 G12 F12 E12 | D12 D12 E12 F12 | E18 D6 D24
        """.trimIndent()
    )
)

fun hymnById(id: String): Hymn? = HYMNS.firstOrNull { it.id == id }
