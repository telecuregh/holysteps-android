package com.holysteps.app.ui.screens

import com.holysteps.app.data.Engagement
import com.holysteps.app.data.Persona
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.fittingPlans
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.WebStore
import com.holysteps.app.i18n.I18n
import java.text.DateFormat
import java.util.Date

/** Display only. Never use these labels to decide access, pricing or whether to offer a purchase. */
internal object PlanPresentation {
    const val NO_END = "You already have this with no end date."
    const val GIFT_CODE = "Sent to you by email as a gift code."
    const val GIFT_TERMS = "Pick just what you need, or all four in Complete.\nOne payment each, nothing renews by itself."
    const val FREE_WEEK = "No card, no charge, and it ends automatically."

    // Per-plan server ends use Number.MAX_SAFE_INTEGER. AccountPass maps an open-ended
    // account grant to Long.MAX_VALUE. Zero in PlanEnds means absent, unlike the legacy account.
    fun noEnd(end: Long): Boolean = end >= 9_007_199_254_740_991L

    fun lifetimeGrant(account: WebStore.Account): Boolean =
        WebStore.isLifetime(account) || (account.isPremium && noEnd(account.premiumExpiresAt) &&
            (account.adminGrantedPremium || account.redeemedLicenseCode.isNotBlank()))

    fun hasOpenEnd(account: WebStore.Account, running: Set<Plan>, ends: PlanEnds): Boolean =
        lifetimeGrant(account) || running.any { noEnd(ends[it]) }

    /** Group Complete only when every plan has the same visible end. */
    fun completeEnd(running: Set<Plan>, ends: PlanEnds): Long? {
        if (!running.containsAll(Plan.ALL)) return null
        val first = ends[Plan.FAITH]
        return first.takeIf { first > 0L && Plan.entries.all { ends[it] == first || (noEnd(first) && noEnd(ends[it])) } }
    }

    fun accessLine(name: String, end: Long): String =
        if (noEnd(end)) "$name · $NO_END"
        else "$name runs until ${I18n.date(Date(end), DateFormat.LONG)}."

    fun profileDetail(end: Long, now: Long, gift: Boolean = false): String {
        val prefix = if (gift) "Gift · " else ""
        if (noEnd(end)) return prefix + NO_END
        val left = WebStore.daysLeft(end, now) ?: 0
        val date = I18n.date(Date(end), DateFormat.LONG)
        return "${prefix}Until $date · $left day${if (left == 1) "" else "s"} left"
    }

    fun endingSoon(end: Long, now: Long): Boolean =
        !noEnd(end) && (WebStore.daysLeft(end, now) ?: 0) in 1..7

    // Ownership alone says nothing about the current renewal setting or who paid.
    fun ownedNote(end: Long?): String =
        if (end != null && noEnd(end)) NO_END else "Included in your plan"

    fun giftPrice(item: WebStore.Item): String = "${item.priceText} · ${item.term.days} days"

    // The older translated warning states that every other plan renews, including gifts.
    fun playOverlapWarning(language: String = I18n.locale.language): String = when (language) {
        "de" -> "Komplett ist ein neues Abo. Andere Abos können sich weiter verlängern. Kündige sie dort, wo du sie abgeschlossen hast, um nicht doppelt zu zahlen."
        "es" -> "Completo es una suscripción nueva. Otras suscripciones pueden seguir renovándose. Para evitar pagar dos veces, cancélalas donde las compraste."
        "it" -> "Completo è un nuovo abbonamento. Altri abbonamenti potrebbero continuare a rinnovarsi. Per evitare di pagare due volte, annullali dove li hai acquistati."
        else -> "Complete is a new subscription. Other subscriptions may keep renewing. Cancel them where you bought them to avoid paying twice."
    }
}

internal fun UserProfile.setupPlans(interests: List<Persona>): List<Plan> = interests.mapNotNull {
    when (it) {
        Persona.FITNESS -> Plan.FITNESS
        Persona.CYCLE -> Plan.CYCLE.takeIf { gender == UserGender.FEMALE }
        Persona.MENS_HEALTH -> Plan.WELLNESS.takeIf { gender == UserGender.MALE }
        Persona.FAITH -> Plan.FAITH.takeIf { contentMode.isFaith }
        Persona.UNSET -> null
    }
}.distinct().ifEmpty { fittingPlans() }

internal fun UserProfile.preferredPlans(context: android.content.Context): List<Plan> {
    val focus = Engagement.focus(context)
    return setupPlans(if (focus == Persona.UNSET) Engagement.personas(context) else listOf(focus))
}
