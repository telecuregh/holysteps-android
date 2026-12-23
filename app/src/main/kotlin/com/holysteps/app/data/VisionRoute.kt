package com.holysteps.app.data

import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

internal data class VisionRoute(
    val unit: String = "sessions", val month: Int = 12,
    val start: Int = 0, val entries: Map<String,Int> = emptyMap()
) {
    val amount get() = start + entries.values.sum()
    fun deadline(year: Int) = YearMonth.of(year,month).atEndOfMonth()
    fun days(year:Int, today:LocalDate) =
        ChronoUnit.DAYS.between(maxOf(today,LocalDate.of(year,1,1)),deadline(year)).toInt()+1
    fun lastWeek(today:LocalDate) = (0L..6L).sumOf { entries[today.minusDays(it).toString()] ?: 0 }
    fun pace(target:Int,year:Int,today:LocalDate,span:Int):Int {
        val days = days(year,today).coerceAtLeast(1)
        return (((target-amount).coerceAtLeast(0).toLong()*minOf(span,days)+days-1)/days).toInt()
    }
    fun milestone(target:Int) = listOf(10,25,50,75,100).map { ((target.toLong()*it+99)/100).toInt() }
        .firstOrNull { it>amount } ?: target
    fun action(target:Int,year:Int,today:LocalDate):String {
        if(amount>=target) return "You did it. Take a moment to remember what worked."
        if(year>today.year) return "Get ready by setting aside time for your first step."
        if(days(year,today)<=0) return "Keep your progress. Choose a new deadline or carry this goal forward."
        val n=pace(target,year,today,1)
        entries[today.toString()]?.let { return "You added $it today. Nice work. Next stop is ${milestone(target)}." }
        return when(unit) {
            "savings" -> "Set aside $n today. A smaller amount still counts."
            "pages" -> "Read $n more " + if(n==1) "page." else "pages."
            "sessions" -> "Set aside 15 minutes for one focused session."
            "tasks" -> "Pick the smallest unfinished task and spend 10 minutes on it."
            "hours" -> "Block an hour on your calendar for focused work."
            "km" -> "Plan a comfortable route. Aim for $n km if it feels right."
            else -> "Work on $n more " + if(n==1) "item." else "items."
        }
    }
    fun json() = JSONObject().put("unit",unit).put("month",month).put("start",start).put("entries",JSONObject(entries))
    companion object {
        val units = listOf("sessions","savings","pages","km","tasks","hours","items")
        fun from(o:JSONObject): VisionRoute {
            val e=o.getJSONObject("entries")
            return VisionRoute(o.getString("unit"),o.getInt("month"),o.getInt("start"),
                e.keys().asSequence().associateWith { e.getInt(it) })
        }
    }
}
