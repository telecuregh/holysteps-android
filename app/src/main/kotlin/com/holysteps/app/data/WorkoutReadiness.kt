package com.holysteps.app.data

import android.content.Context

/**
 * A 7-question readiness check before the first workout or program, in the style of the PAR-Q+ general health
 * questions (heart, chest pain, dizziness, other conditions, medicines, joints, medically supervised activity), in
 * plain words. Any "yes" routes to "talk to your doctor first". Re-asked after a year. Kept on this phone only.
 */
object WorkoutReadiness {
    val QUESTIONS = listOf(
        "Has a doctor ever said you have a heart condition or high blood pressure?",
        "Do you feel pain in your chest at rest, in daily life, or when you're active?",
        "In the past 12 months, have you lost your balance from dizziness or passed out? (Answer no if it only happened from breathing hard during hard exercise.)",
        "Have you been diagnosed with another long-term medical condition, such as diabetes, lung disease, cancer or osteoporosis?",
        "Do you take prescribed medicine for a long-term medical condition?",
        "Do you have a bone, joint or muscle problem (now or in the past 12 months) that being more active could make worse?",
        "Has a doctor ever said you should only be active under medical supervision?",
    )
    const val TITLE = "Before your first workout"
    const val INTRO = "7 quick questions so the workouts fit you. Your answers stay on this phone."
    const val PREGNANT_NOTE = "Pregnant or had a baby in the last few months? Check with your doctor or midwife before starting."
    const val DOCTOR_FIRST = "Talk to your doctor first"
    const val DOCTOR_FIRST_BODY = "You answered yes to at least one question. Please talk to your doctor before you start harder exercise, and show them the workout you'd like to do. " +
        "Gentle walking and stretching are usually fine while you wait, but stop and get help if you feel chest pain, faintness or severe shortness of breath."
    /** Shown on every routine without its own caution, and under any routine's own. */
    const val GENERAL_CAUTION = "Go at your own pace. Stop if you feel chest pain, dizziness, faintness or severe shortness of breath, and get medical help. Pain that is sharp or doesn't ease: stop and talk to your doctor."

    private const val YEAR_MS = 365L * 86_400_000L

    enum class Status { NOT_DONE, CLEAR, SEE_DOCTOR, DOCTOR_OK }

    /** Pure: what the answers mean. */
    fun outcome(answers: List<Boolean>): Status = if (answers.any { it }) Status.SEE_DOCTOR else Status.CLEAR

    /** Pure: whether a workout may start without asking again. */
    fun mayStart(status: Status, doneAtMs: Long, nowMs: Long): Boolean =
        (status == Status.CLEAR || status == Status.DOCTOR_OK) && nowMs - doneAtMs < YEAR_MS

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("readiness", Context.MODE_PRIVATE)
    fun status(ctx: Context): Status = runCatching { Status.valueOf(prefs(ctx).getString("status", "NOT_DONE")!!) }.getOrDefault(Status.NOT_DONE)
    fun doneAt(ctx: Context): Long = prefs(ctx).getLong("at", 0L)
    fun mayStart(ctx: Context): Boolean = mayStart(status(ctx), doneAt(ctx), System.currentTimeMillis())
    fun save(ctx: Context, s: Status) { prefs(ctx).edit().putString("status", s.name).putLong("at", System.currentTimeMillis()).apply() }
}
