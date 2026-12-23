package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class VisionGoal(
    val year: Int, val id: String = UUID.randomUUID().toString(),
    val title: String = "", val category: String = "Personal", val inspiration: String = "",
    val photo: String = "", val memory: String = "", val metric: String = "Manual",
    val target: Int = 30, val milestones: List<String> = emptyList(),
    val checked: Set<String> = emptySet(), val finished: Boolean = false, val origin: String = "", val route: VisionRoute? = null
) {
    val total get() = if (metric == "Manual") milestones.size.coerceAtLeast(1) else target.coerceAtLeast(1)
    fun progress(recorded: Int) = when {
        route != null -> route.amount
        metric != "Manual" -> recorded.coerceAtLeast(0)
        finished -> total
        else -> milestones.count { it in checked }
    }
    fun nextYear() = copy(year = year + 1, id = UUID.randomUUID().toString(), origin = id,
        route = route?.copy(start = route.amount,entries = emptyMap()),
        milestones = milestones.filterNot { it in checked }, checked = emptySet(), finished = false, memory = "")

    fun json() = JSONObject().put("year",year).put("id",id).put("title",title).put("category",category)
        .put("inspiration",inspiration).put("photo",photo).put("memory",memory).put("metric",metric)
        .put("target",target).put("milestones",JSONArray(milestones)).put("checked",JSONArray(checked))
        .put("finished",finished).put("origin",origin).put("route",route?.json())

    companion object {
        val categories = listOf("Personal","Health","Family","Career","Finances","Education","Business","Travel","Relationships","Custom")
        val metrics = listOf("Roadmap","Manual","Steps","Workout days","Journal days")
        fun from(o: JSONObject): VisionGoal {
            fun list(k: String) = o.getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } }
            return VisionGoal(o.getInt("year"),o.getString("id"),o.getString("title"),o.getString("category").takeIf { it in categories } ?: "Personal",
                o.getString("inspiration"),o.getString("photo"),o.getString("memory"),o.getString("metric").takeIf { it in metrics } ?: "Manual",
                o.getInt("target"),list("milestones"),list("checked").toSet(),o.getBoolean("finished"),o.getString("origin"),o.optJSONObject("route")?.let { VisionRoute.from(it) })
        }
    }
}

internal data class VisionBook(val goals: List<VisionGoal> = emptyList(), val reflections: Map<Int,String> = emptyMap()) {
    fun put(goal: VisionGoal) = copy(goals = if (goals.any { it.id == goal.id })
        goals.map { if (it.id == goal.id) goal else it } else goals + goal)
    fun encode(): String {
        val notes = JSONObject()
        reflections.forEach { (year, text) -> notes.put(year.toString(), text) }
        return JSONObject().put("goals", JSONArray(goals.map { it.json() })).put("reflections", notes).toString()
    }
    companion object {
        const val FILE = "vision_board_v1"
        fun decode(raw: String): VisionBook {
            val obj = JSONObject(raw)
            val goals = obj.getJSONArray("goals")
            val notes = obj.getJSONObject("reflections")
            return VisionBook(List(goals.length()) { VisionGoal.from(goals.getJSONObject(it)) },
                notes.keys().asSequence().associate { it.toInt() to notes.getString(it) })
        }
        fun counts(state: AppState, year: Int, today: String): Map<String,Int> {
            fun valid(day: String) = day.startsWith("$year-") && day <= today
            val steps = state.stepHistory.filterKeys { it != today && valid(it) }.values.sum() +
                if (valid(today)) maxOf(state.todaySteps, state.stepHistory[today] ?: 0) else 0
            return mapOf("Steps" to steps,
                "Workout days" to (state.programDates + state.coachLog.map { it.date }).count(::valid),
                "Journal days" to state.journalEntries.map { it.dateKey }.toSet().count(::valid))
        }
    }
}
