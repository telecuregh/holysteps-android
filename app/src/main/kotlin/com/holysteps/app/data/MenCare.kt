package com.holysteps.app.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.ZoneId

/**
 * Men's checkups, vaccines, monthly self-checks and the mood check-in. All on the phone.
 *
 * Rules as of Nov 2026, each carrying its source so a person can see where it came from:
 * USPSTF (no new statements since mid-2025; panel restarted Nov 2026), ACS prostate guideline (Nov 12, 2026), CDC adult
 * schedule (back to the 2025 schedule while ACIP votes after June 11, 2025 are stayed by AAP v. Kennedy, Mar 2026).
 * Guidance is moving, so [VERSION] dates the table; when it changes, update the table and bump the date.
 */
object MenCareRules {
    const val VERSION = "Nov 2026"

    /** [colonEvery]: years between colon screenings for the test chosen (USPSTF 2021: colonoscopy 10, FIT yearly,
     *  stool DNA-FIT every 1–3 years, CT colonography or flexible sigmoidoscopy every 5). */
    data class Profile(val age: Int, val smoked: Boolean, val heavySmoker: Boolean, val higherProstateRisk: Boolean, val boneRisk: Boolean = false,
                       val colonEvery: Int = 10)

    /** The colon tests a person can choose, with the years until the next one. */
    val COLON_TESTS: List<Pair<String, Int>> = listOf("Colonoscopy" to 10, "FIT (yearly)" to 1, "Stool DNA-FIT" to 3, "CT colonography" to 5)

    data class Rule(
        val id: String, val emoji: String, val title: String, val what: String,
        /** Years between checks; 0 = once in life. */
        val every: (Profile) -> Int,
        val applies: (Profile) -> Boolean,
        val source: String,
        val vaccine: Boolean = false,
        val note: String? = null,
    )

    val ALL: List<Rule> = listOf(
        Rule("bp", "❤️", "Blood pressure", "A quick cuff reading at a clinic, pharmacy or at home.",
            { if (it.age >= 40) 1 else 3 }, { it.age >= 18 }, "USPSTF 2021 (A)"),
        Rule("chol", "🩸", "Cholesterol & heart risk", "A lipid blood test and a talk about whether a statin fits your 10-year risk.",
            { 5 }, { it.age in 40..75 }, "USPSTF 2022 (B)"),
        Rule("sugar", "🍬", "Blood sugar (diabetes)", "An A1C or fasting glucose test.",
            { 3 }, { it.age in 35..70 }, "USPSTF 2021 (B, if overweight) · ADA: everyone 35+"),
        Rule("colon", "🔎", "Colon cancer screening", "Colonoscopy every 10 years, a FIT stool test every year, a stool DNA-FIT test every 1–3 years, or CT colonography every 5. Ask which fits you, then pick it below so the reminder comes at the right time.",
            { it.colonEvery.coerceIn(1, 10) }, { it.age in 45..75 }, "USPSTF 2021 (A at 50–75, B at 45–49)"),
        Rule("psa", "🧔", "Prostate (PSA) — talk with your doctor",
            "At 55–69, whether to have a PSA blood test is a decision to make with your doctor after talking over the possible benefits and harms (false alarms, biopsies, treating a cancer that would never have caused trouble). The American Cancer Society (Nov 2026) goes further and advises a test every 2 years from 50.",
            { if (it.higherProstateRisk) 1 else 2 },
            { if (it.higherProstateRisk) it.age in 45..69 else it.age in 50..69 },
            "USPSTF 2018 (C): shared decision at 55–69 · ACS Nov 2026: every 2 yrs at 50–69, yearly from 45 for Black men or a close relative diagnosed before 65",
            note = "Only one relative, diagnosed at 65 or older? ACS says every 2 years from 45. At 70 and older, USPSTF advises against routine PSA screening."),
        Rule("lung", "🫁", "Lung cancer CT", "A yearly low-dose CT scan.",
            { 1 }, { it.heavySmoker && it.age in 50..80 }, "USPSTF 2021 (B): 20+ pack-years, smoke now or quit within 15 years"),
        Rule("aaa", "🫀", "Aorta ultrasound (AAA)", "One painless belly ultrasound.",
            { 0 }, { it.smoked && it.age in 65..75 }, "USPSTF 2019 (B): men 65–75 who ever smoked"),
        Rule("hepc", "🧪", "Hepatitis C test", "A one-time blood test.", { 0 }, { it.age in 18..79 }, "USPSTF 2020 (B)"),
        Rule("hiv", "🧪", "HIV test", "A one-time blood test (more often if at risk).", { 0 }, { it.age in 15..65 }, "USPSTF 2019 (A)"),
        // Vaccines
        Rule("flu", "💉", "Flu shot", "Every fall.", { 1 }, { it.age >= 18 }, "CDC adult schedule", vaccine = true,
            note = "At 65+, ask for a high-dose, recombinant or adjuvanted flu shot."),
        Rule("covid", "💉", "COVID-19 shot", "Federal guidance is changing — ask your doctor or pharmacist what's right for you this year.",
            { 1 }, { it.age >= 18 }, "Guidance in flux (FDA label vs AAFP 2026–27)", vaccine = true),
        Rule("tdap", "💉", "Tetanus booster (Td/Tdap)", "Every 10 years, and Tdap once as an adult.", { 10 }, { it.age >= 19 }, "CDC adult schedule", vaccine = true),
        Rule("shingles", "💉", "Shingles (Shingrix)", "Two doses, 2–6 months apart.", { 0 }, { it.age >= 50 }, "CDC adult schedule", vaccine = true),
        Rule("pneumo", "💉", "Pneumonia (pneumococcal)", "One dose of PCV20 or PCV21 (or PCV15 then PPSV23).", { 0 }, { it.age >= 50 }, "CDC adult schedule", vaccine = true),
        Rule("hpv", "💉", "HPV", "Routine through 26; at 27–45 talk it over with your doctor.", { 0 }, { it.age in 19..45 }, "CDC adult schedule", vaccine = true),
        Rule("hepb", "💉", "Hepatitis B", "A 2- or 3-dose series if you never had it.", { 0 }, { it.age in 19..59 }, "CDC adult schedule", vaccine = true),
        Rule("rsv", "💉", "RSV", "One dose at 75+, or 50–74 if you have heart or lung disease, diabetes or another risk.", { 0 }, { it.age >= 75 }, "CDC adult schedule", vaccine = true,
            note = "50–74 with a chronic condition? Ask about it too."),
    )

    /**
     * Women's checkups and vaccines (same storage and status logic as the men's; ids start with "w_" where they differ).
     * USPSTF: breast 2024 (B, every 2 years 40–74); cervical (21–29 Pap every 3 years; 30–65 HPV test every 5, clinician-
     * or self-collected, or Pap every 3 / co-test every 5); osteoporosis Jan 2025 (B, 65+ and younger postmenopausal at
     * risk); chlamydia/gonorrhea 2021 (B, sexually active 24 and younger). Pregnancy vaccines per the CDC schedule.
     */
    val WOMEN: List<Rule> = ALL.filter { it.id in setOf("bp", "chol", "sugar", "colon", "lung", "hepc", "hiv") } + listOf(
        Rule("w_breast", "🎗️", "Mammogram", "A breast X-ray (2D or 3D) every 2 years.",
            { 2 }, { it.age in 40..74 }, "USPSTF 2024 (B): every 2 years, ages 40–74",
            note = "A mother or sister with breast cancer, or told you have dense breasts? Ask your doctor what else fits you."),
        Rule("w_cervix", "🌸", "Cervical cancer screening",
            "Ages 21–29: a Pap test every 3 years. Ages 30–65: an HPV test every 5 years (you can collect it yourself where offered), or a Pap every 3 years.",
            { if (it.age < 30) 3 else 5 }, { it.age in 21..65 }, "USPSTF: Pap 21–29, HPV test 30–65 (clinician- or self-collected)",
            note = "Had a hysterectomy that removed the cervix (not for cancer)? You likely don't need this. Ask your doctor."),
        Rule("w_bone", "🦴", "Bone density (DXA scan)", "A quick, painless scan that checks for osteoporosis.",
            { 0 }, { it.age >= 65 || (it.boneRisk && it.age >= 45) }, "USPSTF Jan 2025 (B): women 65+, and younger after menopause if at risk",
            note = "Your doctor will tell you when to repeat it."),
        Rule("w_sti", "🧪", "Chlamydia & gonorrhea test", "A urine test or swab once a year if you're sexually active.",
            { 1 }, { it.age in 15..24 }, "USPSTF 2021 (B): sexually active women 24 and younger",
            note = "25 or older with a new or more than one partner? It's worth it too."),
    ) + ALL.filter { it.vaccine }.map { r ->
        when (r.id) {
            "tdap" -> r.copy(note = "Pregnant? Get a Tdap shot in every pregnancy, at 27–36 weeks.")
            "rsv" -> r.copy(note = "Pregnant between September and January? An RSV shot at 32–36 weeks protects your baby.")
            "hpv" -> r.copy(what = "Routine through 26; at 27–45 talk it over with your doctor. It protects against HPV types that cause most cervical cancers.")
            else -> r
        }
    }

    /** The checkups (not vaccines) that apply to [p], from the one table (men's or women's). */
    fun checkupsFor(p: Profile, women: Boolean): List<Rule> = (if (women) WOMEN else ALL).filter { !it.vaccine && it.applies(p) }

    enum class Status { DUE, SOON, OK }

    /** Next due epoch day, or null for a one-time check already done. */
    fun nextDue(r: Rule, p: Profile, doneEpoch: Long, today: Long): Long? {
        if (doneEpoch <= 0L) return today
        val yrs = r.every(p)
        return if (yrs == 0) null else doneEpoch + yrs * 365L
    }

    /** Earliest date a "Done" can be back-dated to (the picker's first year). */
    const val EARLIEST_DONE_YEARS = 30

    /**
     * The day a check counts as done: the date the person picked, never in the future and never earlier than
     * [EARLIEST_DONE_YEARS] ago. A colonoscopy done 6 years ago is then due in 4 years, not 10.
     */
    fun doneDay(picked: Long?, today: Long): Long =
        (picked ?: today).coerceIn(today - EARLIEST_DONE_YEARS * 366L, today)

    fun status(next: Long?, today: Long): Status = when {
        next == null -> Status.OK
        next <= today -> Status.DUE
        next <= today + 60 -> Status.SOON
        else -> Status.OK
    }
}

object PHQ {
    val ITEMS = listOf(
        "Little interest or pleasure in doing things",
        "Feeling down, depressed, or hopeless",
        "Trouble falling or staying asleep, or sleeping too much",
        "Feeling tired or having little energy",
        "Poor appetite or overeating",
        "Feeling bad about yourself — or that you are a failure or have let yourself or your family down",
        "Trouble concentrating on things, such as reading or watching TV",
        "Moving or speaking so slowly that other people could have noticed — or being so fidgety or restless that you've been moving more than usual",
        "Thoughts that you would be better off dead, or of hurting yourself in some way",
    )
    val ANSWERS = listOf("Not at all", "Several days", "More than half the days", "Nearly every day")

    /** PHQ-2 (first two items) of 3 or more suggests the full PHQ-9. */
    fun phq2Positive(a: List<Int>) = a.take(2).sum() >= 3
    fun band(score: Int) = when {
        score <= 4 -> "Minimal"; score <= 9 -> "Mild"; score <= 14 -> "Moderate"; score <= 19 -> "Moderately severe"; else -> "Severe"
    }
}

object MenCare {
    const val ACTION = "com.holysteps.app.alarm.MEN_MONTHLY"
    private const val PREFS = "men_care"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version
    private fun bump() { _version.value++ }
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun today() = LocalDate.now().toEpochDay()

    fun birthYear(ctx: Context, profileYear: Int) = if (profileYear > 0) profileYear else prefs(ctx).getInt("birth_year", 0)
    fun setBirthYear(ctx: Context, y: Int) { prefs(ctx).edit().putInt("birth_year", y).apply(); bump() }

    fun flag(ctx: Context, k: String) = prefs(ctx).getBoolean("f_$k", false)
    fun setFlag(ctx: Context, k: String, v: Boolean) { prefs(ctx).edit().putBoolean("f_$k", v).apply(); bump() }

    fun profile(ctx: Context, profileYear: Int): MenCareRules.Profile? {
        val y = birthYear(ctx, profileYear); if (y <= 0) return null
        return MenCareRules.Profile(LocalDate.now().year - y, flag(ctx, "smoked"), flag(ctx, "heavy"), flag(ctx, "prostate_risk"), flag(ctx, "bone_risk"),
            colonEvery(ctx))
    }

    /** Years until the next colon screening, for the test the person chose (10 = colonoscopy, the default). */
    fun colonEvery(ctx: Context) = prefs(ctx).getInt("colon_every", 10).coerceIn(1, 10)
    fun setColonEvery(ctx: Context, years: Int) { prefs(ctx).edit().putInt("colon_every", years.coerceIn(1, 10)).apply(); bump() }

    fun done(ctx: Context, id: String) = prefs(ctx).getLong("done_$id", 0L)
    /** Saves the day it was done (past days only; see [MenCareRules.doneDay]) and keeps the earlier date for [undoDone]. */
    fun markDone(ctx: Context, id: String, epoch: Long = today()) {
        val p = prefs(ctx)
        p.edit().putLong("prev_$id", p.getLong("done_$id", 0L))
            .putLong("done_$id", MenCareRules.doneDay(epoch, today())).apply()
        bump()
    }
    fun clearDone(ctx: Context, id: String) { prefs(ctx).edit().remove("done_$id").remove("prev_$id").apply(); bump() }
    /** Undo the last "Done": back to the date logged before it (or not logged at all). */
    fun undoDone(ctx: Context, id: String) {
        val p = prefs(ctx)
        if (!p.contains("prev_$id")) { clearDone(ctx, id); return }
        val prev = p.getLong("prev_$id", 0L)
        val e = p.edit().remove("prev_$id")
        if (prev > 0L) e.putLong("done_$id", prev) else e.remove("done_$id")
        e.apply()
        bump()
    }

    /** Monthly self-checks: done this calendar month? */
    fun selfCheckThisMonth(ctx: Context, id: String): Boolean {
        val d = prefs(ctx).getLong("self_$id", 0L); if (d <= 0L) return false
        val a = LocalDate.ofEpochDay(d); val n = LocalDate.now()
        return a.year == n.year && a.month == n.month
    }
    fun markSelfCheck(ctx: Context, id: String) {
        val p = prefs(ctx)
        p.edit().putLong("selfprev_$id", p.getLong("self_$id", 0L)).putLong("self_$id", today()).apply(); bump()
    }
    /** Takes back this month's self-check (marked by mistake): the date before it comes back. */
    fun undoSelfCheck(ctx: Context, id: String) {
        val p = prefs(ctx)
        p.edit().putLong("self_$id", p.getLong("selfprev_$id", 0L)).remove("selfprev_$id").apply(); bump()
    }

    /**
     * Each scale keeps its own history, so a PHQ-2 score (0-6) is never read as a PHQ-9 score (0-27): "phq9" and "phq2".
     * "phq" is the older mixed history (before they were split), kept and shown only as "earlier check-ins".
     */
    private fun history(ctx: Context, key: String): List<Pair<Long, Int>> = (LocalCrypto.openString(prefs(ctx).getString(key, "")) ?: "").split(";").mapNotNull {
        val f = it.split(":"); if (f.size == 2) (f[0].toLongOrNull() ?: return@mapNotNull null) to (f[1].toIntOrNull() ?: return@mapNotNull null) else null
    }
    /** PHQ-9 totals (0-27). */
    fun moodHistory(ctx: Context): List<Pair<Long, Int>> = history(ctx, "phq9")
    /** PHQ-2 totals (0-6), from check-ins that stopped after the first two questions. */
    fun phq2History(ctx: Context): List<Pair<Long, Int>> = history(ctx, "phq2")
    /** Check-ins saved before the scales were split (PHQ-2 and PHQ-9 mixed together). */
    fun legacyMoodHistory(ctx: Context): List<Pair<Long, Int>> = history(ctx, "phq")
    fun saveMood(ctx: Context, score: Int, fullPhq9: Boolean = true) {
        val key = if (fullPhq9) "phq9" else "phq2"
        val list = (history(ctx, key) + (today() to score)).takeLast(52)
        prefs(ctx).edit().putString(key, LocalCrypto.sealString(list.joinToString(";") { "${it.first}:${it.second}" })).apply(); bump()
    }

    /** GAD-7 (0-21) and AUDIT-C (0-12) totals, each in its own history like the PHQ-9 ([GAD7.HISTORY_KEY], [AuditC.HISTORY_KEY]). */
    fun scaleHistory(ctx: Context, key: String): List<Pair<Long, Int>> = history(ctx, key)
    fun saveScale(ctx: Context, key: String, score: Int) {
        require(key == GAD7.HISTORY_KEY || key == AuditC.HISTORY_KEY)
        val list = (history(ctx, key) + (today() to score)).takeLast(52)
        prefs(ctx).edit().putString(key, LocalCrypto.sealString(list.joinToString(";") { "${it.first}:${it.second}" })).apply(); bump()
    }

    /** Off until she or he sets up the care screen (a profile there), unless turned on or off by hand. */
    fun remindersOn(ctx: Context) = prefs(ctx).getBoolean("remind", profile(ctx, 0) != null)
    fun setRemindersOn(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("remind", on).apply(); schedule(ctx); bump() }

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(ctx, 3180, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** The first Saturday of each month at 10 AM. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(android.app.AlarmManager::class.java) ?: return
        if (!remindersOn(ctx)) { runCatching { am.cancel(pi(ctx)) }; return }
        val zone = ZoneId.systemDefault()
        fun firstSat(d: LocalDate): LocalDate { var x = d.withDayOfMonth(1); while (x.dayOfWeek != java.time.DayOfWeek.SATURDAY) x = x.plusDays(1); return x }
        var day = firstSat(LocalDate.now())
        var at = ReminderClock.at(day, 10 * 60, zone).toInstant().toEpochMilli()
        if (at <= System.currentTimeMillis()) { day = firstSat(LocalDate.now().plusMonths(1)); at = ReminderClock.at(day, 10 * 60, zone).toInstant().toEpochMilli() }
        runCatching { am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi(ctx)) }
    }
    fun rearm(ctx: Context) = schedule(ctx)

    fun fire(ctx: Context) {
        schedule(ctx)
        if (!remindersOn(ctx)) return
        val p = profile(ctx, 0)
        val women = flag(ctx, "women")
        val due = if (p == null) 0 else (if (women) MenCareRules.WOMEN else MenCareRules.ALL).count { r ->
            r.applies(p) && MenCareRules.status(MenCareRules.nextDue(r, p, done(ctx, r.id), today()), today()) == MenCareRules.Status.DUE }
        val text = if (due > 0) tr("Your monthly check-in is ready — {0} checkups to look at.").replace("{0}", due.toString())
                   else tr("Your monthly check-in is ready — two minutes, private.")
        // Neutral wording on purpose: nothing on the lock screen says what the check is.
        WomenAlarms.notify(ctx, 2420, "🛡️ ${tr("Monthly check-in")}", text, if (women) "women_care" else "men_care", null)
    }
}
