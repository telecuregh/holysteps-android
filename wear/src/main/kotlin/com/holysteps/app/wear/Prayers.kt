package com.holysteps.app.wear

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The four daily moments on the watch and today's progress. With faith on (the phone's Faith in Fitness = Full) they
 * are the four prayers of the phone app, with a verse of the day. Otherwise they are their neutral twins: four short
 * moves with a line of encouragement, and no prayer, verse or faith word anywhere. Every line is in English and Spanish
 * (the phone app's language, sent with the level; see [WearFaith]).
 */
object Prayers {
    /** [key] is stored as today's progress; it stays the same in both modes and languages. */
    data class Slot(val key: String, val hour: Int)

    val SLOTS = listOf(Slot("Morning", 7), Slot("Midday", 12), Slot("Evening", 18), Slot("Night", 21))

    /** One line in English and Spanish. */
    data class Line(val en: String, val es: String) {
        fun of(lang: String) = if (lang == "es") es else en
    }

    private val FAITH_NAMES = mapOf(
        "Morning" to Line("Morning prayer", "Oración de la mañana"),
        "Midday" to Line("Midday prayer", "Oración del mediodía"),
        "Evening" to Line("Evening prayer", "Oración de la tarde"),
        "Night" to Line("Night prayer", "Oración de la noche"),
    )
    private val FAITH_TEXTS = mapOf(
        "Morning" to Line("Lord, thank you for this new day. Guide my steps and my words. Amen.",
            "Señor, gracias por este nuevo día. Guía mis pasos y mis palabras. Amén."),
        "Midday" to Line("Jesus, be my peace in the middle of this day. Help me love the people in front of me. Amen.",
            "Jesús, sé mi paz en medio de este día. Ayúdame a amar a las personas que tengo delante. Amén."),
        "Evening" to Line("Father, thank you for what this day held. I give you what I couldn't finish. Amen.",
            "Padre, gracias por todo lo que trajo este día. Te entrego lo que no pude terminar. Amén."),
        "Night" to Line("Into your hands I place my rest tonight. Watch over those I love. Amen.",
            "En tus manos pongo mi descanso esta noche. Cuida de los que amo. Amén."),
    )
    private val MOVE_NAMES = mapOf(
        "Morning" to Line("Morning stretch", "Estiramiento de la mañana"),
        "Midday" to Line("Midday walk", "Caminata del mediodía"),
        "Evening" to Line("Evening walk", "Caminata de la tarde"),
        "Night" to Line("Wind-down", "Relajación de la noche"),
    )
    private val MOVE_TEXTS = mapOf(
        "Morning" to Line("Stand up, reach high and roll your shoulders. Take three slow breaths.",
            "Ponte de pie, estírate hacia arriba y gira los hombros. Respira lento tres veces."),
        "Midday" to Line("Take a 10-minute walk. Fresh air and a few hundred steps reset the afternoon.",
            "Camina 10 minutos. Un poco de aire fresco y unos cientos de pasos renuevan la tarde."),
        "Evening" to Line("A short walk after dinner helps you unwind and sleep better.",
            "Una caminata corta después de cenar te ayuda a relajarte y a dormir mejor."),
        "Night" to Line("Screens down, shoulders loose. Breathe in for 4, out for 6.",
            "Deja las pantallas y suelta los hombros. Inhala en 4 y exhala en 6."),
    )
    /** The slot's short name for small complications. */
    private val SHORT = mapOf(
        "Morning" to Line("Morning", "Mañana"), "Midday" to Line("Midday", "Mediodía"),
        "Evening" to Line("Evening", "Tarde"), "Night" to Line("Night", "Noche"),
    )

    /** KJV, and Reina-Valera 1909 in Spanish. Faith only. */
    val VERSES = listOf(
        Line("The Lord is my shepherd; I shall not want. Psalm 23:1", "Jehová es mi pastor; nada me faltará. Salmos 23:1"),
        Line("Be still, and know that I am God. Psalm 46:10", "Estad quietos, y conoced que yo soy Dios. Salmos 46:10"),
        Line("I can do all things through Christ which strengtheneth me. Philippians 4:13", "Todo lo puedo en Cristo que me fortalece. Filipenses 4:13"),
        Line("This is the day which the Lord hath made. Psalm 118:24", "Este es el día que hizo Jehová. Salmos 118:24"),
        Line("Come unto me, all ye that labour, and I will give you rest. Matthew 11:28", "Venid a mí todos los que estáis trabajados y cargados, que yo os haré descansar. Mateo 11:28"),
        Line("Cast all your care upon him; for he careth for you. 1 Peter 5:7", "Echando toda vuestra solicitud en él, porque él tiene cuidado de vosotros. 1 Pedro 5:7"),
        Line("Thy word is a lamp unto my feet. Psalm 119:105", "Lámpara es a mis pies tu palabra. Salmos 119:105"),
        Line("The joy of the Lord is your strength. Nehemiah 8:10", "El gozo de Jehová es vuestra fortaleza. Nehemías 8:10"),
        Line("Trust in the Lord with all thine heart. Proverbs 3:5", "Fíate de Jehová de todo tu corazón. Proverbios 3:5"),
        Line("His mercies are new every morning. Lamentations 3:23", "Nuevas son cada mañana; grande es tu fidelidad. Lamentaciones 3:23"),
    )

    /** The neutral twin of the verse: a line of encouragement. */
    val ENCOURAGEMENT = listOf(
        Line("Small, steady moves add up to big change.", "Los pasos pequeños y constantes suman grandes cambios."),
        Line("Every step today is a choice you make for yourself.", "Cada paso de hoy es una decisión que tomas por ti."),
        Line("Consistency beats intensity.", "La constancia vale más que la intensidad."),
        Line("Strong legs, steady breath, a clearer mind.", "Piernas fuertes, respiración tranquila, mente más clara."),
        Line("Done is better than perfect. Keep showing up.", "Hecho es mejor que perfecto. Sigue presentándote."),
    )

    /** Words around the moments, by mode: (faith, neutral). */
    object Words {
        fun progress(faith: Boolean, done: Int, lang: String) = if (faith)
            Line("🙏 $done of 4 prayers", "🙏 $done de 4 oraciones").of(lang) else Line("👣 $done of 4 moves", "👣 $done de 4 movimientos").of(lang)
        fun next(name: String, lang: String) = Line("Next: $name", "Siguiente: $name").of(lang)
        fun allDoneShort(lang: String) = Line("All done today", "Todo listo por hoy").of(lang)
        fun allDone(faith: Boolean, lang: String) = if (faith)
            Line("🙏 All four prayers done today", "🙏 Las cuatro oraciones de hoy, hechas").of(lang)
            else Line("👣 All four moves done today", "👣 Los cuatro movimientos de hoy, hechos").of(lang)
        fun button(faith: Boolean, lang: String) = if (faith) Line("Amen", "Amén").of(lang) else Line("Done", "Hecho").of(lang)
        fun today(done: Int, lang: String) = Line("$done of 4 today", "$done de 4 hoy").of(lang)
        fun mark(faith: Boolean) = if (faith) "🙏" else "👣"
        fun complicationDesc(faith: Boolean, label: String, lang: String) = if (faith)
            Line("HolySteps prayer: $label", "Oración de HolySteps: $label").of(lang) else Line("HolySteps move: $label", "Movimiento de HolySteps: $label").of(lang)
        fun timeFor(name: String, lang: String) = Line("Time for: $name", "Es hora de: $name").of(lang)
        fun allDoneLong(faith: Boolean, lang: String) = if (faith)
            Line("All prayers done today", "Todas las oraciones de hoy, hechas").of(lang) else Line("All moves done today", "Todos los movimientos de hoy, hechos").of(lang)
        /** Prayer nudges exist only with faith on. */
        fun nudgeText(lang: String) = Line("A moment with God. Tap to pray.", "Un momento con Dios. Toca para orar.").of(lang)
        fun nudgeChannel(lang: String) = Line("Prayer nudges", "Recordatorios de oración").of(lang)
    }

    fun name(slot: Slot, faith: Boolean, lang: String): String = ((if (faith) FAITH_NAMES else MOVE_NAMES)[slot.key] ?: Line(slot.key, slot.key)).of(lang)
    fun text(slot: Slot, faith: Boolean, lang: String): String = ((if (faith) FAITH_TEXTS else MOVE_TEXTS)[slot.key] ?: Line("", "")).of(lang)
    fun short(slot: Slot, lang: String): String = (SHORT[slot.key] ?: Line(slot.key, slot.key)).of(lang)

    /** Every line a mode can show, for the tests (no faith words when off; Spanish for every line). */
    internal fun allLines(faith: Boolean): List<Line> =
        (if (faith) FAITH_NAMES.values + FAITH_TEXTS.values + VERSES else MOVE_NAMES.values + MOVE_TEXTS.values + ENCOURAGEMENT) + SHORT.values

    private fun dayIndex(size: Int) = Math.floorMod(System.currentTimeMillis() / 86_400_000L, size.toLong()).toInt()

    /** The verse of the day with faith on, a line of encouragement otherwise. */
    fun lineOfDay(faith: Boolean, lang: String): String = (if (faith) VERSES[dayIndex(VERSES.size)] else ENCOURAGEMENT[dayIndex(ENCOURAGEMENT.size)]).of(lang)

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("pray", Context.MODE_PRIVATE)

    fun done(ctx: Context): Set<String> = prefs(ctx).let { p -> if (p.getString("day", "") == today()) p.getStringSet("done", emptySet())!! else emptySet() }

    fun markDone(ctx: Context, slot: String) {
        val d = done(ctx) + slot
        prefs(ctx).edit().putString("day", today()).putStringSet("done", d).apply()
    }

    /** The slot to do now: the latest one that has begun and isn't done, else the next one. */
    fun current(ctx: Context, now: Calendar = Calendar.getInstance()): Slot? {
        val h = now.get(Calendar.HOUR_OF_DAY)
        val d = done(ctx)
        return SLOTS.lastOrNull { it.hour <= h && it.key !in d } ?: SLOTS.firstOrNull { it.hour > h && it.key !in d }
    }
}
