package com.holysteps.app.data

/**
 * What the AI may be told about a person's health: nothing. Since 1.4.392 health details never leave the phone, and
 * since the Dec 15 privacy review (C2) only what a person types in a chat goes to the AI service at all (AiDataUse,
 * AiProxy). The old "Use my health info in coaching" switch, its consent screen and its text are gone; its saved value
 * is kept but no longer read.
 */
object AiHealthContext {
    /** Shown on every AI chat surface. */
    const val AI_LABEL = "AI, not a person. Not therapy or medical advice."

    /** The life-stage sentence for a woman's chat prompt: only with health context on, which is never. */
    fun lifeStageClause(lifeStage: LifeStage, healthOn: Boolean): String = if (!healthOn) "" else when (lifeStage) {
        LifeStage.POSTMENOPAUSE -> " She is post-menopausal: never refer to periods, cycle phases, ovulation or fertility unless she brings them up; strength, bone and heart health, sleep, and this season of life are relevant."
        LifeStage.PERIMENOPAUSE -> " She is in perimenopause: her cycles may be irregular and she may have hot flashes, poor sleep or mood changes."
        LifeStage.CYCLING -> ""
    }
}
