package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Edinburgh Postnatal Depression Scale (EPDS), the 10 original items, for the postpartum check-in.
 *
 * Source: Cox, J.L., Holden, J.M., and Sagovsky, R. 1987. Detection of postnatal depression: Development of the
 * 10-item Edinburgh Postnatal Depression Scale. British Journal of Psychiatry 150:782-786. Users may reproduce the
 * scale without further permission, providing they respect copyright by quoting the names of the authors, the
 * title and the source of the paper in all reproduced copies.
 *
 * Scoring: items 1, 2 and 4 score 0-3 from the top answer down; items 3 and 5-10 are reverse scored (3-0). Total 0-30.
 * 10 or more: possible depression; 13 or more: likely depression (needs a clinical assessment). Item 10 (thoughts of
 * self-harm) is always checked on its own: any answer other than "Never" shows the crisis card, whatever the total.
 * Kept on this phone only, sealed with the phone's key.
 */
object Epds {
    const val INTRO = "As you are pregnant or have recently had a baby, we would like to know how you are feeling. " +
        "Please choose the answer that comes closest to how you have felt IN THE PAST 7 DAYS, not just how you feel today."
    const val CREDIT = "Edinburgh Postnatal Depression Scale (EPDS). Source: Cox, J.L., Holden, J.M., and Sagovsky, R. 1987. " +
        "Detection of postnatal depression: Development of the 10-item Edinburgh Postnatal Depression Scale. " +
        "British Journal of Psychiatry 150:782-786."

    data class Item(val text: String, val answers: List<String>, val reversed: Boolean)

    val ITEMS = listOf(
        Item("I have been able to laugh and see the funny side of things",
            listOf("As much as I always could", "Not quite so much now", "Definitely not so much now", "Not at all"), false),
        Item("I have looked forward with enjoyment to things",
            listOf("As much as I ever did", "Rather less than I used to", "Definitely less than I used to", "Hardly at all"), false),
        Item("I have blamed myself unnecessarily when things went wrong",
            listOf("Yes, most of the time", "Yes, some of the time", "Not very often", "No, never"), true),
        Item("I have been anxious or worried for no good reason",
            listOf("No, not at all", "Hardly ever", "Yes, sometimes", "Yes, very often"), false),
        Item("I have felt scared or panicky for no very good reason",
            listOf("Yes, quite a lot", "Yes, sometimes", "No, not much", "No, not at all"), true),
        Item("Things have been getting on top of me",
            listOf("Yes, most of the time I haven't been able to cope at all", "Yes, sometimes I haven't been coping as well as usual",
                "No, most of the time I have coped quite well", "No, I have been coping as well as ever"), true),
        Item("I have been so unhappy that I have had difficulty sleeping",
            listOf("Yes, most of the time", "Yes, sometimes", "Not very often", "No, not at all"), true),
        Item("I have felt sad or miserable",
            listOf("Yes, most of the time", "Yes, quite often", "Not very often", "No, not at all"), true),
        Item("I have been so unhappy that I have been crying",
            listOf("Yes, most of the time", "Yes, quite often", "Only occasionally", "No, never"), true),
        Item("The thought of harming myself has occurred to me",
            listOf("Yes, quite often", "Sometimes", "Hardly ever", "Never"), true),
    )

    /** The score of answer [choice] (0 = the top answer as printed) on item [i]. */
    fun score(i: Int, choice: Int): Int = if (ITEMS[i].reversed) 3 - choice else choice

    /** Total 0-30 from the chosen answers (indexes as printed). */
    fun total(choices: List<Int>): Int = choices.indices.sumOf { score(it, choices[it]) }

    /** Item 10: any answer but "Never". Checked on its own, whatever the total. */
    fun selfHarm(choices: List<Int>): Boolean = choices.size == ITEMS.size && score(9, choices[9]) > 0

    enum class Band(val headline: String, val advice: String) {
        // Wellness wording (review M1): no clinical labels. The thresholds and the item-10 safety rule are unchanged.
        LOW("Mostly okay right now", "Check in again in two weeks; hard feelings can start any time in the first year."),
        POSSIBLE("Some harder feelings lately", "Many new parents feel this way. It may help to talk with your doctor, midwife or OB this week and show them this check-in."),
        LIKELY("A lot has been weighing on you: talk to a doctor this week", "You don't have to carry this alone. It's common after a birth, and support helps. Call your doctor, midwife or OB and show them this check-in."),
    }

    fun band(total: Int): Band = when { total >= 13 -> Band.LIKELY; total >= 10 -> Band.POSSIBLE; else -> Band.LOW }

    // ── Storage on this phone: "yyyy-MM-dd~0123012301" joined by "|" ──
    data class Check(val date: String, val choices: List<Int>) {
        val total get() = total(choices)
        val selfHarm get() = selfHarm(choices)
    }

    fun serialize(list: List<Check>): String = list.takeLast(100).joinToString("|") { "${it.date}~${it.choices.joinToString("")}" }
    fun parse(raw: String?): List<Check> = (raw ?: "").split("|").mapNotNull { e ->
        val p = e.split("~"); if (p.size != 2 || p[0].length != 10) return@mapNotNull null
        val c = p[1].map { it.digitToIntOrNull() ?: return@mapNotNull null }
        if (c.size != ITEMS.size || c.any { it !in 0..3 }) null else Check(p[0], c)
    }

    private const val PREFS = "epds"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun checks(ctx: Context): List<Check> = parse(LocalCrypto.openString(prefs(ctx).getString("checks", "")))
    fun save(ctx: Context, c: Check) {
        prefs(ctx).edit().putString("checks", LocalCrypto.sealString(serialize(checks(ctx) + c))).apply(); _version.value++
    }
    fun clear(ctx: Context) { prefs(ctx).edit().clear().apply(); _version.value++ }
}
