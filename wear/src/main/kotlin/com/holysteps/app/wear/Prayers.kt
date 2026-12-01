package com.holysteps.app.wear

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The four daily prayer moments (as in the phone app), today's progress on this watch, and the verse of the day. */
object Prayers {
    data class Slot(val name: String, val hour: Int, val text: String)

    val SLOTS = listOf(
        Slot("Morning", 7, "Lord, thank you for this new day. Guide my steps and my words. Amen."),
        Slot("Midday", 12, "Jesus, be my peace in the middle of this day. Help me love the people in front of me. Amen."),
        Slot("Evening", 18, "Father, thank you for what this day held. I give you what I couldn't finish. Amen."),
        Slot("Night", 21, "Into your hands I place my rest tonight. Watch over those I love. Amen.")
    )

    val VERSES = listOf(
        "The Lord is my shepherd; I shall not want. Psalm 23:1",
        "Be still, and know that I am God. Psalm 46:10",
        "I can do all things through Christ which strengtheneth me. Philippians 4:13",
        "This is the day which the Lord hath made. Psalm 118:24",
        "Come unto me, all ye that labour, and I will give you rest. Matthew 11:28",
        "Cast all your care upon him; for he careth for you. 1 Peter 5:7",
        "Thy word is a lamp unto my feet. Psalm 119:105",
        "The joy of the Lord is your strength. Nehemiah 8:10",
        "Trust in the Lord with all thine heart. Proverbs 3:5",
        "His mercies are new every morning. Lamentations 3:23"
    )

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("pray", Context.MODE_PRIVATE)

    fun verseOfDay(): String = VERSES[Math.floorMod(System.currentTimeMillis() / 86_400_000L, VERSES.size.toLong()).toInt()]

    fun done(ctx: Context): Set<String> = prefs(ctx).let { p -> if (p.getString("day", "") == today()) p.getStringSet("done", emptySet())!! else emptySet() }

    fun markDone(ctx: Context, slot: String) {
        val d = done(ctx) + slot
        prefs(ctx).edit().putString("day", today()).putStringSet("done", d).apply()
    }

    /** The slot to pray now: the latest one that has begun and isn't done, else the next one. */
    fun current(ctx: Context, now: Calendar = Calendar.getInstance()): Slot? {
        val h = now.get(Calendar.HOUR_OF_DAY)
        val d = done(ctx)
        return SLOTS.lastOrNull { it.hour <= h && it.name !in d } ?: SLOTS.firstOrNull { it.hour > h && it.name !in d }
    }
}
