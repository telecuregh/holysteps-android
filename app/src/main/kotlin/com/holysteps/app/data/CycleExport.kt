package com.holysteps.app.data

/** The cycle log as a spreadsheet (CSV): one row per thing logged, readable in any spreadsheet app or by a doctor. */
object CycleExport {
    private fun cell(v: String): String = if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun csv(s: AppState, ctx: android.content.Context? = null): String {
        val rows = mutableListOf<Triple<String, String, String>>()   // date, kind, detail
        (s.periodStarts + listOf(s.user.lastPeriodStart)).filter { it.length == 10 }.distinct().forEach { rows += Triple(it, "period_start", "") }
        s.symptomHistory.forEach { rows += Triple(it.date, "symptoms", "cycle day ${it.cycleDay}: " + it.symptoms.sorted().joinToString("; ")) }
        s.cycleSigns.values.forEach { d ->
            d.bbtF?.let { rows += Triple(d.date, "basal_temperature_f", it.toString()) }
            d.mucus?.let { rows += Triple(d.date, "cervical_mucus", it.label) }
            d.sex?.let { rows += Triple(d.date, "sex", it.label) }
        }
        ctx?.let { c ->
            com.holysteps.app.ui.screens.CycleLog.moods(c).forEach { (d, v) -> rows += Triple(d, "mood_1to5", v.toString()) }
            com.holysteps.app.ui.screens.SeverityLog.all(c).forEach { (d, v) -> rows += Triple(d, "severity", "pain ${v[0]}/10; irritability ${v[1]}/3; anxiety ${v[2]}/3; low mood ${v[3]}/3; fatigue ${v[4]}/3") }
            com.holysteps.app.ui.screens.CycleLog.tests(c).forEach { (d, r) -> rows += Triple(d, "pregnancy_test", r) }
        }
        return "date,type,detail\n" + rows.sortedWith(compareBy({ it.first }, { it.second })).joinToString("\n") { "${it.first},${it.second},${cell(it.third)}" } + "\n"
    }
}
