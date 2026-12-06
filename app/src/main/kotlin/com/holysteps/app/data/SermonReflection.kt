package com.holysteps.app.data

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * When someone keeps coming back to this week's sermon (2+ listens, or listens on 2+ days), the app invites them to
 * reflect on it instead of only replaying it. Recalling in your own words and planning one step holds a message far
 * longer than hearing it again (the testing effect: Roediger & Karpicke 2006, Karpicke 2025 review). Their answers go
 * into their Faith Journal; the step they choose comes back the following week as a gentle "how did it go?".
 * Everything stays on the phone (the step is stored sealed).
 */
object SermonReflection {
    private const val PREFS = "sermon_reflection"
    const val MIN_LISTENS = 2

    val PROMPTS = listOf(
        "In your own words, what was the main point?",
        "Which verse or story is staying with you?",
        "What is one thing you'll do about it this week?",
    )

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Pure: listens to [sermonId] in the last 7 days, and on how many different days. */
    fun listens(uses: List<Habits.Use>, sermonId: String, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Pair<Int, Int> {
        val mine = uses.filter { it.key == "play:$sermonId" && it.atMs >= now - 7 * 86_400_000L && it.atMs <= now }
        return mine.size to mine.map { Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate() }.distinct().size
    }

    fun shouldInvite(ctx: Context, uses: List<Habits.Use>, sermonId: String): Boolean {
        if (prefs(ctx).getString("done", null) == sermonId || prefs(ctx).getString("later", null) == "$sermonId|${LocalDate.now()}") return false
        val (n, days) = listens(uses, sermonId)
        return n >= MIN_LISTENS || days >= 2
    }

    fun later(ctx: Context, sermonId: String) { prefs(ctx).edit().putString("later", "$sermonId|${LocalDate.now()}").apply() }

    /** Saves that they reflected, and the step they chose (shown again next week). Returns the journal text. */
    fun save(ctx: Context, sermonId: String, title: String, answers: List<String>): String {
        val step = answers.getOrNull(2).orEmpty().trim()
        prefs(ctx).edit().putString("done", sermonId)
            .putString("step", if (step.isBlank()) null else LocalCrypto.sealString(step))
            .putString("stepSermon", sermonId).putString("stepTitle", title).putString("stepDay", LocalDate.now().toString())
            .remove("stepAsked").apply()
        return buildString {
            append("Reflecting on this week's sermon: ").append(title).append("\n\n")
            PROMPTS.zip(answers).filter { it.second.isNotBlank() }.forEach { (q, a) -> append(q).append('\n').append(a.trim()).append("\n\n") }
        }.trim()
    }

    /** Last week's step, once the next sermon is out (or 5+ days later): title to step. Null when there's nothing to ask. */
    fun followUp(ctx: Context, currentSermonId: String): Pair<String, String>? {
        val p = prefs(ctx)
        if (p.getBoolean("stepAsked", false)) return null
        val step = LocalCrypto.openString(p.getString("step", null)) ?: return null
        val day = runCatching { LocalDate.parse(p.getString("stepDay", "")) }.getOrNull() ?: return null
        val newWeek = p.getString("stepSermon", "") != currentSermonId
        if (!newWeek && LocalDate.now().isBefore(day.plusDays(5))) return null
        return (p.getString("stepTitle", "") ?: "") to step
    }

    fun followedUp(ctx: Context) { prefs(ctx).edit().putBoolean("stepAsked", true).apply() }
}
