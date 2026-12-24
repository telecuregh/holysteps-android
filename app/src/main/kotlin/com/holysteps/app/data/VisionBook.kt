package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class VisionGoal(
    val year: Int, val id: String = UUID.randomUUID().toString(),
    val title: String = "", val category: String = "Personal", val inspiration: String = "",
    val photo: String = "", val memory: String = "", val metric: String = "Manual",
    val target: Int = 30, val milestones: List<String> = emptyList(),
    val checked: Set<String> = emptySet(), val finished: Boolean = false, val origin: String = "", val route: VisionRoute? = null, val due:String = "",
    val pending:Boolean=false, val achievedOn:String=""
) {
    val total get() = if (metric == "Manual") milestones.size.coerceAtLeast(1) else target.coerceAtLeast(1)
    fun progress(recorded: Int) = when {
        route != null -> route.amount
        metric != "Manual" -> recorded.coerceAtLeast(0)
        finished -> total
        else -> milestones.count { it in checked }
    }
    fun ideas(done:Boolean,today:String):List<String> {
        if(done) return listOf("What made the biggest difference? Save that lesson while it’s fresh.", "Add a photo that reminds you of this moment.", "Who helped you get here? Consider sending a thank-you message.")
        val words=title.lowercase().split(Regex("[^a-z]+")).toSet()
        val groups=listOf(
            "home house mortgage apartment property condo".split(" ") to listOf("Compare two neighborhoods you like. Check the commute and what everyday life would cost.", "List costs beyond the purchase price, such as moving, repairs and insurance.", "Write down three things the home must have and one you could compromise on."),
            "save savings saving money emergency budget finances financial debt loan".split(" ") to listOf("Pick one recurring expense and check whether you still use it.", "Look at last week’s spending. Choose one change that would be easy to repeat.", "Set a calendar reminder to review your balance after payday."),
            "trip travel holiday vacation passport abroad flight japan paris london".split(" ") to listOf("Compare the same trip on two different dates before booking.", "Check the entry requirements for your destination before you buy tickets.", "Choose one experience you really want and estimate what it will cost."),
            "business startup company shop customers sales launch brand".split(" ") to listOf("Ask one potential customer what they do today to solve the problem you want to fix.", "Describe what you offer in one sentence. Ask someone to explain it back to you.", "Make the smallest version you can show to a real customer this week."),
            "career job promotion interview resume work salary".split(" ") to listOf("Save a job description you like and highlight one skill you could practice.", "Write down one result you’re proud of and how you made it happen.", "Ask someone in the role you want what they wish they had learned earlier."),
            "spanish french german language italian speak".split(" ") to listOf("Learn a phrase you can use in a conversation today.", "Listen to a short clip and repeat the last sentence out loud.", "Record a one-minute introduction. Listen back and choose one phrase to improve."),
            "read reading books book".split(" ") to listOf("Keep your book somewhere you already spend time each day.", "Try reading a few pages before opening your usual evening apps.", "Tell someone one idea you remember from your last chapter."),
            "education degree study studying exam learn college school course certificate skills".split(" ") to listOf("Put a short practice session on your calendar and decide what you’ll practice.", "Close your notes and explain one idea in your own words.", "Try a practice question. Use the result to choose what to revisit."),
            "family marriage children relationships friends partner parents".split(" ") to listOf("Invite someone to choose an activity you can do together this week.", "Send a message naming something specific you appreciate about them.", "Set aside a little time together without phones or other interruptions."),
            "run running walk walking fitness health gym workout marathon exercise".split(" ") to listOf("Pick a comfortable activity and a time that fits your usual day.", "Prepare what you need tonight so it’s easier to begin tomorrow.", "Think back to a day when movement felt easy. What made it work?"),
            "wellness confidence rest sleep calm stress peace".split(" ") to listOf("Protect a few quiet minutes in a part of your day that feels rushed.", "Think of a recent moment when you felt at ease. What could you repeat?", "Choose one nonessential commitment you could put off this week."),
            "car vehicle driving".split(" ") to listOf("Compare two options using insurance and upkeep as well as price.", "List the features you actually need for your everyday journeys.", "Ask an owner what surprised them about the cost of maintenance."),
            "write writing art create music draw painting".split(" ") to listOf("Set a timer for ten minutes and make a rough first draft.", "Save one example you admire and name a detail you want to practice.", "Show a small piece of your work to someone you trust and ask for one suggestion."),
        )
        val result=groups.firstOrNull { it.first.any(words::contains) }?.second
            ?: groups.firstOrNull { category.lowercase() in it.first }?.second
            ?: listOf("Set aside ten minutes today to begin. What could you do with what you already have?", "Choose someone who has done this before and ask what helped them get started.", "Picture what finishing would look like. Write down one sign that you’re getting closer.")
        return if(due.isNotEmpty() && due<today)result+"Your date has passed. Keep what you’ve done and pick a date that fits your life now." else result
    }
    fun marked(complete:Boolean, today:String) = copy(finished=complete, pending=false, achievedOn=if(complete)today else "",
        checked=if(!complete && milestones.isNotEmpty() && checked.containsAll(milestones))checked-milestones.last() else checked)
    fun nextYear() = copy(year = year + 1, id = UUID.randomUUID().toString(), origin = id, due = "", achievedOn = "",
        route = route?.copy(start = route.amount,entries = emptyMap()),
        milestones = milestones.filterNot { it in checked }, checked = emptySet(), finished = false, memory = "")

    fun json() = JSONObject().put("year",year).put("id",id).put("title",title).put("category",category)
        .put("inspiration",inspiration).put("photo",photo).put("memory",memory).put("metric",metric)
        .put("target",target).put("milestones",JSONArray(milestones)).put("checked",JSONArray(checked))
        .put("finished",finished).put("origin",origin).put("due",due).put("pending",pending).put("achievedOn",achievedOn).put("route",route?.json())

    companion object {
        val categories = listOf("Personal","Health","Family","Career","Finances","Education","Business","Travel","Relationships","Lifestyle","Wellness","Custom")
        val metrics = listOf("Roadmap","Manual","Steps","Workout days","Journal days")
        fun from(o: JSONObject): VisionGoal {
            fun list(k: String) = o.getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } }
            return VisionGoal(o.getInt("year"),o.getString("id"),o.getString("title"),o.getString("category").takeIf { it in categories } ?: "Personal",
                o.getString("inspiration"),o.getString("photo"),o.getString("memory"),o.getString("metric").takeIf { it in metrics } ?: "Manual",
                o.getInt("target"),list("milestones"),list("checked").toSet(),o.getBoolean("finished"),o.getString("origin"),o.optJSONObject("route")?.let { VisionRoute.from(it) },o.optString("due",""),o.optBoolean("pending",false),o.optString("achievedOn",""))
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
