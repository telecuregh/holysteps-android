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

/**
 * The in-app AI disclosure (owner, Dec 15): one neutral line on the Privacy screen and in the policy. The app never
 * names an AI provider; the chat screen shows no provider text.
 */
object AiDisclosure {
    const val NEUTRAL = "AI chat is sent to our AI provider to answer you. HolySteps doesn't keep it."
    const val ON_PHONE = "Daily notes, coach notes, journal reflections and the walk check are written on your phone and are never sent."

    fun lines(): List<String> = listOf(NEUTRAL)
}
