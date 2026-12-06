package com.holysteps.app.data

/**
 * Alcohol limits by sex, from NIAAA's low-risk drinking levels (the 2025–2030 Dietary Guidelines dropped numbers):
 * women no more than 3 drinks on any day and 7 a week; men no more than 4 on any day and 14 a week. Unknown sex gets
 * the women's (lower) limits. In pregnancy no amount is known to be safe (CDC, ACOG).
 */
object DrinkLimits {
    fun weekly(gender: UserGender): Int = if (gender == UserGender.MALE) 14 else 7
    fun daily(gender: UserGender): Int = if (gender == UserGender.MALE) 4 else 3

    /** What to say about the last 7 days of drinks ([perDay], one number a day), or null when it's within the limits. */
    fun warning(perDay: List<Int>, gender: UserGender, pregnant: Boolean = false): String? {
        val week = perDay.sum()
        val heavyDays = perDay.count { it > daily(gender) }
        return when {
            pregnant && week > 0 -> "No amount of alcohol is known to be safe in pregnancy. If it's hard to stop, your doctor or midwife can help, without judgment."
            week > weekly(gender) -> if (gender == UserGender.MALE)
                "That's more than ${weekly(gender)} drinks in a week, above the low-risk limit for men. Cutting back usually helps sleep, mood and weight within days."
                else "That's more than ${weekly(gender)} drinks in a week, above the low-risk limit for women. Cutting back usually helps sleep, mood and weight within days."
            heavyDays == 1 -> "More than ${daily(gender)} drinks on one day this week, above the low-risk daily limit. Spreading drinks out or cutting back lowers the risk."
            heavyDays > 1 -> "More than ${daily(gender)} drinks on $heavyDays days this week, above the low-risk daily limit. Spreading drinks out or cutting back lowers the risk."
            else -> null
        }
    }
}
