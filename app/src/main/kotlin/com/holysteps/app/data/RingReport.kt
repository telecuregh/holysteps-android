package com.holysteps.app.data

import java.time.LocalDate
import java.util.Locale

/** Session-only summary of daily CSV exports. Never enters account or backup state. */
class RingReport {
    private class Metric(val name: String, val unit: String, val range: IntRange, vararg val keys: String)
    private val metrics = listOf(
        Metric("Steps", "steps", 0..250000, "steps"),
        Metric("Sleep", "min", 1..86400, "totalsleepduration", "totalsleep"),
        Metric("Deep sleep", "min", 0..86400, "deepsleepduration", "deepsleep"),
        Metric("REM sleep", "min", 0..86400, "remsleepduration", "remsleep"),
        Metric("Average heart rate", "bpm", 1..300, "averageheartrate", "averagerestingheartrate"),
        Metric("Average HRV", "ms", 0..1000, "averagehrv"),
        Metric("Sleep score", "/100", 0..100, "sleepscore"),
        Metric("Activity score", "/100", 0..100, "activityscore")
    )
    private val values = mutableMapOf<Metric, MutableMap<LocalDate, Double>>()
    private val days = sortedSetOf<LocalDate>()
    private fun key(s: String) = s.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    fun add(csv: String, today: LocalDate = LocalDate.now(), fileName: String = ""): Boolean {
        val lines = csv.removePrefix("\uFEFF").lineSequence().iterator()
        if (!lines.hasNext()) return false
        val header = lines.next()
        if (header.length > 8192) return false
        val score = when (key(fileName.substringBeforeLast('.'))) {
            "dailysleep" -> "sleepscore"
            "dailyactivity" -> "activityscore"
            else -> "score"
        }
        val fields = DataImport.parseCsv(header).firstOrNull()?.map {
            val name = key(it)
            if (name == "score") score else name
        } ?: return false
        val date = fields.indexOfFirst { it == "day" || it == "date" }
        val type = fields.indexOf("type")
        val columns = metrics.mapNotNull { m ->
            fields.indexOfFirst { it in m.keys }.takeIf { it >= 0 }?.let { m to it }
        }
        if (date < 0 || columns.isEmpty()) return false
        val delimiter = listOf(',', ';', '\t').maxBy { d -> header.count { it == d } }
        var found = false
        for (line in lines) {
            if (line.length > 262144 || line.count { it == '"' } % 2 != 0) continue
            // Reuse the header delimiter even for rows containing quoted JSON.
            val row = if ('"' in line) DataImport.parseCsv(header + "\n" + line).getOrNull(1)
                ?: continue else line.split(delimiter)
            if (row.size != fields.size) continue
            val day = runCatching { LocalDate.parse(row[date].trim()) }.getOrNull() ?: continue
            if (day.year < 2015 || day > today) continue
            if (type >= 0 && key(row[type]) in setOf("nap", "rest", "latesleep", "deleted")) continue
            for ((metric, index) in columns) {
                val value = row[index].trim().toDoubleOrNull() ?: continue
                if (value !in metric.range.first.toDouble()..metric.range.last.toDouble()) continue
                values.getOrPut(metric) { mutableMapOf() }[day] = if (metric.unit == "min") value / 60 else value
                days.add(day)
                found = true
            }
        }
        return found
    }

    fun summary(): List<String> {
        if (days.isEmpty()) return emptyList()
        val end = days.last()
        return buildList {
            add("Daily averages for ${end.minusDays(6)} to $end compared with the previous week. Missing days are excluded.")
            for (metric in metrics) {
                val data = values[metric] ?: continue
                fun week(offset: Long): String {
                    val samples = (0L..6L).mapNotNull { data[end.minusDays(offset + it)] }
                    if (samples.isEmpty()) return "No data"
                    return String.format(Locale.US, "%.1f %s (%d/7 days)", samples.average(), metric.unit, samples.size)
                }
                add("${metric.name}\n${week(0)}\nPrevious week · ${week(7)}")
            }
        }
    }
}
