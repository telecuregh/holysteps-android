package com.holysteps.app.data

/**
 * The prayer wall's daily discussion question: the same one for everyone on a given day (by the UTC date), so the
 * whole community answers together. Answers are wall posts of type DISCUSSION; the question is worked out from the
 * day a post was made, so nothing extra is stored.
 */
object DailyQuestion {
    val QUESTIONS = listOf(
        "Which verse has carried you through a hard season, and why?",
        "Where did you see God at work in an ordinary moment this week?",
        "What is one prayer God answered differently than you expected?",
        "Who first showed you what faith looks like in real life?",
        "What helps you pray when you don't feel like praying?",
        "What does rest look like for you on the Sabbath?",
        "Which Bible character do you relate to most right now?",
        "What is one thing you're grateful for today that you usually overlook?",
        "How do you keep going when God feels quiet?",
        "What is a small act of kindness someone did for you that you still remember?",
        "What psalm would you read to a friend who is anxious?",
        "How has your walk with God changed in the last year?",
        "What habit has helped your faith grow the most?",
        "What does forgiveness look like when it's hard?",
        "Where do you feel closest to God: outdoors, in church, in music, in silence?",
        "What is a promise of God you're holding on to this week?",
        "How do you share your faith without words?",
        "What worship song has been on repeat for you lately?",
        "What did you learn from a season of waiting?",
        "How can this community pray for you today?",
        "What does it mean to you that God's mercies are new every morning?",
        "What is one way you serve your family or neighbors?",
        "Which parable speaks to you most, and what does it teach you?",
        "How do you care for your body as a gift from God?",
        "What brings you peace at the end of a long day?",
        "What would you tell your younger self about faith?",
        "Who are you praying for by name this week?",
        "What does trusting God look like with money or work?",
        "How do you make time for Scripture on busy days?",
        "What has fasting, or giving something up, taught you?",
        "What is a hymn or prayer from your tradition that you love?",
        "How do you find joy when life is heavy?",
        "What is God teaching you through your body or your health right now?",
        "What does a good Sunday look like for you?",
        "Where do you need courage this week?",
        "What is one way your church family has loved you well?",
        "Which name of God means the most to you, and why?",
        "How do you pray for people you find hard to love?",
        "What story of God's faithfulness do you want your children to remember?",
        "What is one step of faith you're taking this month?"
    )

    fun dayOf(ms: Long): Long = Math.floorDiv(ms, 86_400_000L)

    fun forDay(epochDay: Long): String = QUESTIONS[Math.floorMod(epochDay, QUESTIONS.size.toLong()).toInt()]

    fun today(nowMs: Long = System.currentTimeMillis()): String = forDay(dayOf(nowMs))

    fun isToday(postMs: Long, nowMs: Long = System.currentTimeMillis()) = dayOf(postMs) == dayOf(nowMs)
}
