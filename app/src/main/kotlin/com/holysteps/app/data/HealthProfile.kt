package com.holysteps.app.data

/**
 * What each health-profile condition adds: a few symptoms to log and one practical, non-diagnostic care note
 * (movement included). PCOS and endometriosis keep their own lists in the cycle tracker.
 */
object HealthProfile {
    val SYMPTOMS: Map<GynCondition, List<String>> = mapOf(
        GynCondition.PMDD to listOf("😞 Hopeless or very low", "😤 Very irritable", "😰 On edge", "💤 Can't focus"),
        GynCondition.FIBROIDS to listOf("🩸 Very heavy bleeding", "⏳ Period over 7 days", "🫃 Belly pressure", "🚻 Peeing often"),
        GynCondition.IRREGULAR to listOf("❓ Late period", "🩸 Spotting between periods", "⏩ Short cycle"),
        GynCondition.THYROID to listOf("🥶 Always cold", "🥵 Too warm", "🐢 Sluggish", "💓 Racing heart"),
        GynCondition.ANEMIA to listOf("😵 Dizzy standing up", "🫁 Short of breath", "🥱 Worn out"),
        GynCondition.MIGRAINE to listOf("⚡ Migraine", "🌈 Aura", "🔆 Light hurts"),
        GynCondition.DIABETES to listOf("📉 Low sugar", "📈 High sugar", "🥤 Very thirsty"),
        GynCondition.HIGH_BP to listOf("🤕 Pounding headache", "😵 Lightheaded"),
    )

    fun care(c: GynCondition): String? = when (c) {
        GynCondition.PMDD -> "Mark the week before your period on your calendar and keep it lighter. Walks, steady meals and sleep help many women. If those days bring thoughts of hurting yourself, call your local emergency number or a crisis line where you live right away, and talk to your doctor: PMDD is treatable."
        GynCondition.FIBROIDS -> "On heavy days, iron-rich food and gentle movement usually feel better than hard workouts. Soaking a pad or tampon every hour, or feeling faint, is a reason to call your doctor."
        GynCondition.IRREGULAR -> "Predictions are rough guides for you. Log every period start so the app learns your real pattern, and mention big changes to your doctor."
        GynCondition.THYROID -> "Take your medicine at the same time each day as prescribed. Energy can swing, so let the plan go gentler on sluggish days."
        GynCondition.ANEMIA -> "On worn-out or dizzy days, choose walking or stretching over hard cardio. Iron-rich foods with vitamin C help your body absorb iron."
        GynCondition.MIGRAINE -> "Regular sleep, meals and water help many people. Logging what came before each migraine (food, sleep, your cycle) can show your triggers."
        GynCondition.DIABETES -> "A short walk after meals may support blood-sugar management. If you use insulin or medicine that can cause low blood sugar, follow your clinician's exercise plan and ask when to check and what fast-acting carbohydrate to carry."
        GynCondition.HIGH_BP -> "Brisk walking, cycling and swimming help blood pressure. Breathe out on the effort and skip very heavy lifts that make you hold your breath."
        else -> null
    }

    /** The conditions offered to this person: women see every item, men see the ones that aren't gynecological. */
    fun offered(gender: UserGender): List<GynCondition> =
        GynCondition.values().filter { !it.womenOnly || gender != UserGender.MALE }
}
