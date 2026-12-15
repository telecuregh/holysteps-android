package com.holysteps.app.data

/**
 * Whether AI chat may run now (owner decision, Dec 15). Pure, so it is tested (AiPrivacyFixesTest).
 * Chat runs only:
 *  - for a paid plan (Feature.AI_UNLIMITED): the free app gets the usual upgrade prompt;
 *  - never in Teen Mode (no AI for anyone under 18) and never while a child's space (Kids profile) is open.
 * When chat can't run nothing is sent. The daily notes, coach notes and walk check are written on the phone anyway.
 */
object AiAvailability {
    enum class Block { TEEN, KIDS, PLAN }

    /** Pure: chat for this person's plan. */
    fun paidChat(paid: Boolean): Boolean = paid

    /** Why chat can't run, or null when it can. */
    fun block(teen: Boolean, kids: Boolean, paid: Boolean): Block? = when {
        teen -> Block.TEEN
        kids -> Block.KIDS
        !paidChat(paid) -> Block.PLAN
        else -> null
    }

    const val TEEN_TITLE = "No chat in Teen Mode"
    const val TEEN_BODY = "Teen Mode has no AI chat. Nothing you write is sent."
    const val PLAN_TITLE = "Chat comes with a plan"
    const val PLAN_BODY = "Faith Chat and Coach Chat are part of every plan. Everything else you use stays free."

    fun title(b: Block): String = when (b) { Block.TEEN, Block.KIDS -> TEEN_TITLE; Block.PLAN -> PLAN_TITLE }
    fun message(b: Block): String = when (b) { Block.TEEN, Block.KIDS -> TEEN_BODY; Block.PLAN -> PLAN_BODY }
}

/** The in-app AI disclosure (Profile and the Privacy summary): accurate to what this version and the server do. */
object AiDisclosure {
    const val SENDS = "AI chat sends only what you type, through HolySteps' server, to one of our AI providers (OpenAI, Google (Gemini), xAI (Grok), and Groq). No name, profile, steps or health information goes with it."
    /** The provider HolySteps uses today (the iPhone app's free-tier note). */
    const val PROVIDER_NOW = "Right now HolySteps uses Gemini's free tier, so Google may keep what is sent and use it to improve its services, and people at Google may read it. Don't type anything you want to keep private."
    const val ON_PHONE = "Daily notes, coach notes, journal reflections and the walk check are written on your phone and are never sent."
    /** Connecticut (CTDPA) and similar laws: whether personal data trains large language models. */
    const val TRAINING = "HolySteps doesn't use your personal data to train AI or large language models. What you type in chat may be used by the AI provider to improve its models, as described above."

    fun lines(): List<String> = listOf(SENDS, PROVIDER_NOW, ON_PHONE, TRAINING)
}
