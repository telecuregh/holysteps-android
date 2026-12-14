package com.holysteps.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The free week, said the same way everywhere: "free week" ("semana gratis"), never a trial, never "your plan" (the
 * person never chose one). While it runs, Profile and the plans screen show a small "Free week · ends Dec 17" badge,
 * and three days before it ends a reminder says so (see [PlanReminder]). Pure logic, unit-tested (FreeWeekTest).
 */
object FreeWeek {
    /** The server's slack when it tells a free week's end from a paid one (storeCore.ts paidEnd, WebStore.kt). */
    private const val SLACK_MS = 300_000L

    /** True when [end] is the end of the free week that started at [trialUsedAt]. */
    fun isFreeWeekEnd(trialUsedAt: Long, end: Long): Boolean =
        trialUsedAt > 0L && end > trialUsedAt && kotlin.math.abs(end - (trialUsedAt + WebStore.TRIAL_DAYS * WebStore.DAY_MS)) <= SLACK_MS

    /**
     * When the free week now running ends, or 0 when none is: all four plans are on and end together at the free week's
     * end. A plan bought during the week moves that plan's end, so the badge goes away then.
     */
    fun runningEnd(trialUsedAt: Long, ends: PlanEnds, now: Long): Long {
        val all = Plan.entries.map { ends[it] }
        val end = all.first()
        if (end <= now || all.any { it != end }) return 0L
        return if (isFreeWeekEnd(trialUsedAt, end)) end else 0L
    }

    fun runningEnd(user: UserProfile, now: Long): Long = runningEnd(user.trialUsedAt, user.planEnds, now)

    private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val MONTHS_ES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    private val SHORT_ES = listOf("ene.", "feb.", "mar.", "abr.", "may.", "jun.", "jul.", "ago.", "sept.", "oct.", "nov.", "dic.")
    private val DAYS_EN = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    private val DAYS_ES = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

    private fun at(ms: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(zone)

    /** "Dec 17" or "17 dic.": the badge's date. */
    fun shortDate(ms: Long, zone: ZoneId, spanish: Boolean): String {
        val d = at(ms, zone)
        return if (spanish) "${d.dayOfMonth} ${SHORT_ES[d.monthValue - 1]}" else "${MONTHS_EN[d.monthValue - 1].take(3)} ${d.dayOfMonth}"
    }

    /** "Thursday, December 17" or "jueves 17 de diciembre": the reminder's and the start message's date. */
    fun longDate(ms: Long, zone: ZoneId, spanish: Boolean): String {
        val d = at(ms, zone)
        val day = d.dayOfWeek.value - 1
        return if (spanish) "${DAYS_ES[day]} ${d.dayOfMonth} de ${MONTHS_ES[d.monthValue - 1]}"
        else "${DAYS_EN[day]}, ${MONTHS_EN[d.monthValue - 1]} ${d.dayOfMonth}"
    }

    // English in the code, Spanish beside it: each date is written in the app's language, so these are filled in after
    // the lookup (the Spanish table has the same lines, for the tests that check every line has its Spanish).
    const val BADGE = "Free week · ends {0}"
    const val BADGE_ES = "Semana gratis · termina el {0}"
    const val STARTED = "Your free week is on: everything is open until {0}. 🎉"
    const val STARTED_ES = "Tu semana gratis está activa: todo está abierto hasta el {0}. 🎉"
    const val ENDS_SOON_TITLE = "Your free week ends in 3 days"
    const val ENDS_SOON_BODY = "It ends {0}. Everything you save stays yours either way. Tap to see what each plan adds."
    const val ENDS_SOON_BODY_ES = "Termina el {0}. Todo lo que guardes sigue siendo tuyo, pase lo que pase. Toca para ver lo que agrega cada plan."
    const val ENDED_TITLE = "Your free week has ended"
    const val ENDED_BODY = "You're on the free app now, and everything you saved is still here. Tap to see what each plan adds."

    /** The badge's words: "Free week · ends Dec 17" / "Semana gratis · termina el 17 dic." */
    fun badge(endsAt: Long, zone: ZoneId = ZoneId.systemDefault(), spanish: Boolean = com.holysteps.app.i18n.I18n.spanish): String =
        (if (spanish) BADGE_ES else BADGE).replace("{0}", shortDate(endsAt, zone, spanish))

    /** Said once when the free week starts. */
    fun startedText(endsAt: Long, zone: ZoneId = ZoneId.systemDefault(), spanish: Boolean = com.holysteps.app.i18n.I18n.spanish): String =
        (if (spanish) STARTED_ES else STARTED).replace("{0}", longDate(endsAt, zone, spanish))

    /** The body of the "ends in 3 days" reminder, with the day it ends. */
    fun endsSoonBody(endsAt: Long, zone: ZoneId = ZoneId.systemDefault(), spanish: Boolean = com.holysteps.app.i18n.I18n.spanish): String =
        (if (spanish) ENDS_SOON_BODY_ES else ENDS_SOON_BODY).replace("{0}", longDate(endsAt, zone, spanish))
}
