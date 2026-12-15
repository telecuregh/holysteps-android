package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Temperatures taken with a real thermometer (typed in) or shared by a watch, ring or Pixel through Health Connect, and
 * what each one means for the person it was taken for.
 *
 * A phone can't measure body temperature on its own (only phones with an infrared sensor, like the Pixel 8 Pro, have an
 * FDA-cleared thermometer), so HolySteps never estimates one. The rules below are the published ones:
 *  - What counts as a fever depends on where it was taken: rectal, forehead or ear 100.4 °F, mouth 100 °F, armpit 99 °F
 *    (AAP, Mayo Clinic, Seattle and St. Louis Children's).
 *  - Babies under 3 months: 100.4 °F or more (rectal) means call the doctor now, day or night; a rectal temperature
 *    under 97.5 °F is also a reason to call (AAP, Kaiser Permanente newborn care). An armpit reading is a screen only:
 *    over 99 °F, re-check rectally (St. Louis Children's).
 *  - 3 to 6 months: call at 101 °F or more; 6 months and older: 103 °F or more (AAP, healthychildren.org).
 *  - Under 2 years, a fever lasting more than 24 hours; 2 years and older, more than 3 days (AAP).
 *  - Any age, a fever that rises above 104 °F repeatedly (AAP).
 *  - Adults: call at 103 °F or more, or a fever lasting more than 3 days (Mayo Clinic); under 95 °F is hypothermia,
 *    an emergency (Mayo Clinic).
 *  - Pregnant, or gave birth within the last year: 100.4 °F or more means get medical care right away (CDC Hear Her).
 * Not a diagnosis: how the person looks and acts matters as much as the number, and the screen says so.
 */
object TempLog {
    /** Shown at the top of the temperature log, always (a safety pointer, review M1). */
    const val BABY_SAFETY = "For a baby under 3 months, any temperature of 100.4°F (38°C) or higher: call your doctor now, day or night."
    const val LOG_NOTE = "A private log of your own thermometer readings. It doesn't diagnose anything; ask your doctor about any reading that worries you."

    enum class Site(val label: String, val feverF: Double) {
        RECTAL("Rectal", 100.4), FOREHEAD("Forehead", 100.4), EAR("Ear", 100.4), ORAL("Mouth", 100.0), ARMPIT("Armpit", 99.0), OTHER("Other", 100.4)
    }

    enum class Age(val label: String) {
        UNDER_3M("Baby under 3 months"), M3_6("Baby 3 to 6 months"), M6_24("6 months to 2 years"), Y2_PLUS("Child 2 years and older"), ADULT("Teen or adult")
    }

    enum class Level { CHECK, LOW_OK, NORMAL, FEVER, CALL_DOCTOR, CALL_NOW }

    data class Entry(
        val ms: Long, val f: Double, val site: Site, val age: Age,
        /** "me", or a name for someone else, so each person's fever is followed on its own. */
        val who: String = ME,
        /** "manual", or the app that shared it through Health Connect. */
        val source: String = "manual",
    )

    data class Advice(val level: Level, val title: String, val lines: List<String>)

    const val ME = "me"
    fun cToF(c: Double) = c * 9.0 / 5.0 + 32.0
    fun fToC(f: Double) = (f - 32.0) * 5.0 / 9.0

    /** Thermometer readings outside this range are almost certainly a typo or a misread. */
    fun plausible(f: Double) = f in 90.0..110.0

    fun isFever(e: Entry) = e.f >= e.site.feverF

    /** Hours this person has had a fever: from the first fever reading with no normal reading after it, to [e]. */
    fun feverHours(e: Entry, history: List<Entry>): Double {
        if (!isFever(e)) return 0.0
        val mine = history.filter { it.who == e.who && it.ms <= e.ms && it.ms >= e.ms - 7 * 86_400_000L }.sortedBy { it.ms }
        var start = e.ms
        for (h in mine.asReversed()) { if (isFever(h)) start = minOf(start, h.ms) else break }
        return (e.ms - start) / 3_600_000.0
    }

    /** Fever readings above 104 °F for this person in the last 3 days. */
    private fun over104Times(e: Entry, history: List<Entry>) =
        (history + e).distinct().count { it.who == e.who && it.f > 104.0 && it.ms in (e.ms - 3 * 86_400_000L)..e.ms }

    fun assess(e: Entry, history: List<Entry>, pregnantOrRecentBirth: Boolean = false): Advice {
        if (!plausible(e.f)) return Advice(Level.CHECK, "Check that reading", listOf("${fmt(e.f)} is outside what a body temperature can be. Take it again and check the °F or °C setting."))
        val fever = isFever(e)
        val hours = feverHours(e, history)
        val baby = e.age != Age.ADULT
        val emergency = if (baby) "Call your local emergency number for trouble breathing, blue or gray lips, a seizure, or if your child is very hard to wake."
            else "Get emergency care for trouble breathing, chest pain, confusion, a seizure, a stiff neck with a severe headache, or a rash that doesn't fade when pressed."
        val how = if (baby) "How your child looks and acts matters as much as the number. A child who is playing and drinking is usually less worrying than one who is limp or won't drink."
            else "Rest and drink plenty. How you feel matters as much as the number."

        // ── Low readings ──
        if (e.age == Age.UNDER_3M && e.f < 97.5 && e.site in setOf(Site.RECTAL, Site.FOREHEAD))
            return Advice(Level.CALL_NOW, "Low temperature: call the doctor now", listOf(
                "Under 97.5°F is low for a young baby and can be a sign of infection.",
                "Hold your baby skin-to-skin, add a layer and a hat, and call your baby's doctor now, day or night.", emergency))
        if (e.age == Age.ADULT && e.f < 95.0)
            return Advice(Level.CALL_NOW, "Very low: get emergency care", listOf("A body temperature under 95°F is hypothermia, a medical emergency. Call your local emergency number, and warm up slowly with dry clothes and blankets."))

        if (!fever) {
            val armpitNote = if (e.site == Site.ARMPIT && e.f >= 98.6 && baby) listOf("Armpit readings run lower than rectal ones. If your child seems unwell, check with a rectal or forehead thermometer.") else emptyList()
            return Advice(Level.NORMAL, "No fever", listOf("A fever ${e.site.label.lowercase()} starts at ${fmt(e.site.feverF)}.") + armpitNote)
        }

        // ── Fevers ──
        if (pregnantOrRecentBirth && e.age == Age.ADULT && e.who == ME)
            return Advice(Level.CALL_NOW, "Get medical care right away", listOf(
                "A fever of 100.4°F or higher during pregnancy or in the year after giving birth is one of the CDC's urgent warning signs.",
                "Call your doctor or midwife now, or go to urgent care, and say you're pregnant or had a baby in the last year.", emergency))
        when (e.age) {
            Age.UNDER_3M -> return if (e.site == Site.ARMPIT)
                Advice(Level.CALL_DOCTOR, "Re-check now", listOf("An armpit reading over 99°F in a baby under 3 months needs a rectal check right away.",
                    "If the rectal temperature is 100.4°F or higher, call the doctor now, day or night.", emergency))
                else Advice(Level.CALL_NOW, "Call the doctor now", listOf("Any fever of 100.4°F or more in a baby under 3 months needs a doctor now, day or night, even if your baby seems fine.",
                    "Don't give fever medicine before talking to the doctor.", emergency))
            Age.M3_6 -> if (e.f >= 101.0 || hours > 24) return Advice(Level.CALL_DOCTOR, "Call your baby's doctor",
                listOf(if (e.f >= 101.0) "For a baby 3 to 6 months old, 101°F or higher is a reason to call." else "This fever has lasted more than 24 hours.", how, emergency))
            Age.M6_24 -> if (e.f >= 103.0 || hours > 24 || over104Times(e, history) >= 2) return Advice(Level.CALL_DOCTOR, "Call your child's doctor",
                listOf(if (e.f >= 103.0) "For a child 6 months or older, 103°F or higher is a reason to call." else "Under age 2, a fever lasting more than 24 hours is a reason to call.", how, emergency))
            Age.Y2_PLUS -> if (hours > 72 || over104Times(e, history) >= 2) return Advice(Level.CALL_DOCTOR, "Call your child's doctor",
                listOf(if (hours > 72) "This fever has lasted more than 3 days." else "The fever has gone above 104°F more than once.", how, emergency))
            Age.ADULT -> if (e.f >= 103.0 || hours > 72) return Advice(Level.CALL_DOCTOR, "Call your doctor",
                listOf(if (e.f >= 103.0) "For an adult, 103°F or higher is a reason to call your doctor." else "This fever has lasted more than 3 days.", how, emergency))
        }
        val until = when (e.age) { Age.M3_6, Age.M6_24 -> "more than 24 hours"; else -> "more than 3 days" }
        return Advice(Level.FEVER, "Fever", listOf("A fever is the body fighting an infection. Check again in a few hours; call the doctor if it lasts $until.", how, emergency))
    }

    fun fmt(f: Double) = "%.1f°F".format(java.util.Locale.US, f)

    // ── Night skin temperature (watch or ring) ──

    /**
     * Last night's skin temperature against this person's own usual nights. Watches and rings measure skin, not core
     * temperature, and makers compare each night with the person's own range rather than a fixed fever line (UCSF
     * TemPredict with Oura). A rise of 1 °C (1.8 °F) or more over the median of the earlier nights is shown as a reason
     * to take a real temperature, never as a fever.
     */
    data class Trend(val lastDate: String, val riseF: Double, val nights: Int, val notable: Boolean)

    fun trend(nights: List<Pair<String, Double>>): Trend? {
        val s = nights.sortedBy { it.first }
        if (s.size < 8) return null
        val last = s.last()
        val prior = s.dropLast(1).takeLast(30).map { it.second }.sorted()
        val median = prior[prior.size / 2]
        val riseC = last.second - median
        return Trend(last.first, riseC * 1.8, prior.size, riseC >= 1.0)
    }

    // ── Storage: on this phone only, sealed ──

    private const val PREFS = "temp_log"
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _entries.value = parse(LocalCrypto.openString(p.getString("entries", null)))
        loaded = true
    }

    fun add(ctx: Context, e: Entry) { init(ctx); store(ctx, (_entries.value + e).sortedBy { it.ms }) }
    fun delete(ctx: Context, ms: Long) { init(ctx); store(ctx, _entries.value.filter { it.ms != ms }) }

    private fun store(ctx: Context, list: List<Entry>) {
        val kept = list.filter { it.ms >= System.currentTimeMillis() - 400L * 86_400_000L }.takeLast(1000)
        _entries.value = kept
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("entries", LocalCrypto.sealString(serialize(kept))).apply()
    }

    fun serialize(list: List<Entry>): String = JSONArray().also { a ->
        list.forEach { e -> a.put(JSONObject().put("t", e.ms).put("f", e.f).put("s", e.site.name).put("a", e.age.name).put("w", e.who).put("o", e.source)) }
    }.toString()

    fun parse(raw: String?): List<Entry> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val f = o.optDouble("f"); if (f.isNaN() || !plausible(f)) return@mapNotNull null
            Entry(o.optLong("t"), f, Site.values().firstOrNull { it.name == o.optString("s") } ?: Site.OTHER,
                Age.values().firstOrNull { it.name == o.optString("a") } ?: Age.ADULT, o.optString("w", ME).ifBlank { ME }, o.optString("o", "manual"))
        }
    } catch (_: Exception) { emptyList() }
}
