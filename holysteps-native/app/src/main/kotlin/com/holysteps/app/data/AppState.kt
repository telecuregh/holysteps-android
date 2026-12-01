package com.holysteps.app.data

data class UserProfile(
    val name: String = "Jordan",
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val lastPeriodStart: String = "2026-10-26",
    val stepGoal: Int = 10000,
    val prayerStreak: Int = 12,
    val walkStreak: Int = 8,
    val totalSteps: Long = 284920L,
    val rewardPoints: Int = 1240
)

enum class CyclePhase(val label: String, val emoji: String, val colorHex: String) {
    MENSTRUAL("Menstrual", "🌹", "#F43F5E"),
    FOLLICULAR("Follicular", "🌱", "#10B981"),
    OVULATION("Ovulation", "✨", "#F59E0B"),
    LUTEAL("Luteal", "🌙", "#8B5CF6")
}

data class DailyVerse(val text: String, val reference: String)

data class AppState(
    val user: UserProfile = UserProfile(),
    val todaySteps: Int = 6842,
    val currentCycleDay: Int = 14,
    val cyclePhase: CyclePhase = CyclePhase.OVULATION,
    val prayerStreakDays: Int = 12,
    val bibleReadingDay: Int = 12,
    val dailyVerse: DailyVerse = DAILY_VERSES[0],
    val hasCompletedOnboarding: Boolean = false
)

val DAILY_VERSES = listOf(
    DailyVerse("Be still and know that I am God.", "Psalm 46:10 · ESV"),
    DailyVerse("I can do all things through Christ who strengthens me.", "Philippians 4:13 · NKJV"),
    DailyVerse("The Lord is my shepherd; I shall not want.", "Psalm 23:1 · KJV"),
    DailyVerse("Trust in the Lord with all your heart.", "Proverbs 3:5 · NIV"),
    DailyVerse("For I know the plans I have for you, declares the Lord.", "Jeremiah 29:11 · ESV"),
    DailyVerse("Cast all your anxiety on him because he cares for you.", "1 Peter 5:7 · NIV"),
    DailyVerse("The Lord your God is with you, the Mighty Warrior who saves.", "Zephaniah 3:17 · NIV"),
    DailyVerse("She is clothed with strength and dignity; she can laugh at the days to come.", "Proverbs 31:25 · NIV"),
    DailyVerse("Come to me, all who labor and are heavy laden, and I will give you rest.", "Matthew 11:28 · ESV"),
    DailyVerse("The joy of the Lord is your strength.", "Nehemiah 8:10 · NIV"),
    DailyVerse("I praise you because I am fearfully and wonderfully made.", "Psalm 139:14 · NIV"),
    DailyVerse("Let your light shine before others, that they may see your good deeds.", "Matthew 5:16 · NIV"),
    DailyVerse("Do not be anxious about anything, but in every situation present your requests to God.", "Philippians 4:6 · NIV"),
    DailyVerse("He gives strength to the weary and increases the power of the weak.", "Isaiah 40:29 · NIV"),
)
