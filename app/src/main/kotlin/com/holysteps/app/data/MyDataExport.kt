package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * "Download my data" (OWN-BACKUP-CONTRACT §6): a readable copy of what HolySteps keeps on this phone, made on the
 * phone and saved or shared wherever the person chooses. HolySteps never receives it. It is not the backup.
 *
 * `HolySteps-my-data-<yyyy-mm-dd>.zip`: README.txt (English and Spanish), all.json (everything) and one CSV per area
 * the phone has (UTF-8, a header row, ISO-8601 dates, US English column names). An area with nothing in it is left out.
 *
 * Pure: it reads the JSON Backup.snapshot(forExport = true) makes, so it is unit tested without a phone.
 * Secrets (keys, tokens, PIN hashes, signatures) and walk route recordings are never in it.
 */
object MyDataExport {
    const val FILES_ORDER = "README.txt,all.json,steps.csv,walks.csv,prayers.csv,journal.csv,devotional_progress.csv,bible_progress.csv," +
        "cycle.csv,symptoms.csv,mood.csv,workouts.csv,mens_health.csv,body_energy.csv,baby.csv,groups.csv,settings.json"

    /** Header rows, US English. */
    val HEADERS = mapOf(
        "steps.csv" to "date,steps",
        "walks.csv" to "walk_id,started_at,ended_at,place,plan,active_seconds,distance_meters,steps,average_kmh,calories,prayers",
        "prayers.csv" to "prayer_id,list,text,for_whom,created_at,answered_at,times_prayed,days_prayed,last_prayed_date,testimony",
        "journal.csv" to "entry_id,journal,date,written_at,text,reflection",
        "devotional_progress.csv" to "plan_id,current_day,last_read_date",
        "bible_progress.csv" to "item,value",
        "cycle.csv" to "date,flow,period_start",
        "symptoms.csv" to "date,cycle_day,symptoms",
        "mood.csv" to "date,mood_1_to_5",
        "workouts.csv" to "date,type,detail",
        "mens_health.csv" to "item,value",
        "body_energy.csv" to "date,energy_1_to_5,pain_1_to_5,sleep_1_to_5,mood_1_to_5,flare,symptoms,hot_flashes,stiff_minutes,dose_taken,note",
        "baby.csv" to "entry_id,baby,kind,started_at,ended_at,left_seconds,right_seconds,ml,ml_2,milk,diaper,weight_g,length_mm,head_mm,note",
        "groups.csv" to "group_id,share_my_numbers",
    )

    fun fileName(date: LocalDate): String = "HolySteps-my-data-$date.zip"

    /** Shared files that hold keys or tokens: never exported. */
    private val SECRET_FILES = setOf(PairKeys.FILE, SealedKeys.FILE, DuelChallengeStore.FILE, FaithFamily.FILE, "hs_vault", "hs_recovery", "hs_plan_claim")
    /** Snapshot parts that are signatures, sealed sections or raw recordings, not readable data. */
    private val SKIP_ROOT = setOf("stepsSig", "cycleSealed", "cycleTag", "cycleLeftOut", "walks", "main", "shared", "baby", "freedom", "mapPrivacy", "v", "createdAt", "app")
    private val SECRET_KEY = Regex("""(?i)(token|secret|password|pin_hash|pin_salt|wall_key|private_key|_key$|^key$|seed)""")

    /** Main settings that have their own CSV (or are records, not settings): not repeated in settings.json. */
    private val RECORD_KEYS = setOf(
        "step_history", "uncounted_steps", "walk_records_json", "prayer_requests_json", "intentions_json", "journal_entries_json",
        "wellness_journal_entries_json", "devotional_plan_id", "devotional_day", "devotional_date", "bible_day", "last_bible_date",
        "bible_last", "bible_highlights", "bible_translation", "period_days", "period_starts", "period_new_starts", "symptom_history",
        "program_done", "program_dates", "form_coach_log_json", "chat_history_json", "wellness_chat_history_json", "checkin_history_json",
        "coach_log_json", "service_log_json", "challenges_json", "named_stressors_json", "activity_log", "postpartum_checks", "kids_profiles",
        "cycle_prediction_json", "cycle_signs", "headache_log", "symptoms_today", "flow_today", "memorized_verses", "quiz_log",
        "body_days",
    )

    /** The zip's files, in order, each with its UTF-8 bytes. [cycleOnly]: just the cycle areas (Cycle's own button). */
    fun files(snapshot: JSONObject, exportedAtMs: Long, cycleOnly: Boolean = false): LinkedHashMap<String, ByteArray> {
        val main = readable(snapshot.optJSONObject("main"))
        val sharedRaw = snapshot.optJSONObject("shared") ?: JSONObject()
        val shared = JSONObject()
        for (name in sharedRaw.keys()) if (name !in SECRET_FILES) shared.put(name, readable(sharedRaw.optJSONObject(name)))
        val groupIds = sharedRaw.optJSONObject(SealedKeys.FILE)?.keys()?.asSequence()?.filter { it.startsWith("g:") }?.map { it.removePrefix("g:") }?.sorted()?.toList() ?: emptyList()

        val csv = LinkedHashMap<String, List<List<String>>>()
        if (!cycleOnly) {
            csv["steps.csv"] = steps(main)
            csv["walks.csv"] = walks(main)
            csv["prayers.csv"] = prayers(main)
            csv["journal.csv"] = journal(main)
            csv["devotional_progress.csv"] = devotional(main)
            csv["bible_progress.csv"] = bible(main)
        }
        csv["cycle.csv"] = cycle(main)
        csv["symptoms.csv"] = symptoms(main)
        csv["mood.csv"] = mood(shared)
        if (!cycleOnly) {
            csv["workouts.csv"] = workouts(main, shared)
            csv["mens_health.csv"] = mensHealth(shared)
            // Body & energy and the baby tracker: readable after a plan ends too, not only inside all.json.
            csv["body_energy.csv"] = bodyEnergy(main)
            csv["baby.csv"] = baby(readable(snapshot.optJSONObject("baby")))
            csv["groups.csv"] = groupIds.map { listOf(it, (shared.optJSONObject("group_sharing")?.optBoolean("share_numbers") ?: false).toString()) }
        }

        val all = JSONObject()
            .put("exported_at", iso(exportedAtMs))
            .put("app", "HolySteps")
            .put("app_version", snapshot.optString("app"))
        if (cycleOnly) {
            val c = JSONObject()
            for (k in main.keys()) if (k in Backup.CYCLE_MAIN_KEYS) c.put(k, main.get(k))
            for (k in shared.keys()) if (k in Backup.CYCLE_FILES) c.put(k, shared.get(k))
            all.put("cycle", c)
        } else {
            all.put("main", main).put("shared", shared)
            snapshot.optJSONObject("baby")?.let { all.put("baby", readable(it)) }
            snapshot.optString("freedom").takeIf { it.isNotBlank() }?.let { all.put("freedom", parseIfJson(it)) }
            snapshot.optString("mapPrivacy").takeIf { it.isNotBlank() }?.let { all.put("map_privacy", parseIfJson(it)) }
            for (k in snapshot.keys()) if (k !in SKIP_ROOT && !SECRET_KEY.containsMatchIn(k)) all.put(k, snapshot.get(k))
        }

        val out = LinkedHashMap<String, ByteArray>()
        out["README.txt"] = readme(cycleOnly).toByteArray(Charsets.UTF_8)
        out["all.json"] = all.toString(2).toByteArray(Charsets.UTF_8)
        for ((name, rows) in csv) if (rows.isNotEmpty()) out[name] = toCsv(HEADERS.getValue(name), rows).toByteArray(Charsets.UTF_8)
        if (!cycleOnly) {
            val settings = JSONObject()
            for (k in main.keys()) if (k !in RECORD_KEYS && k !in Backup.CYCLE_MAIN_KEYS) settings.put(k, main.get(k))
            if (settings.length() > 0) out["settings.json"] = settings.toString(2).toByteArray(Charsets.UTF_8)
        }
        return out
    }

    fun zip(files: Map<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z ->
            for ((name, data) in files) { z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() }
        }
        return bytes.toByteArray()
    }

    fun build(snapshot: JSONObject, exportedAtMs: Long, cycleOnly: Boolean = false): ByteArray = zip(files(snapshot, exportedAtMs, cycleOnly))

    // ── Areas ───────────────────────────────────────────────────────────────

    private val DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val ANY_DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    private fun steps(m: JSONObject): List<List<String>> =
        m.optString("step_history").split('|').mapNotNull { part ->
            val i = part.indexOf(':'); if (i <= 0) return@mapNotNull null
            val d = part.substring(0, i); val n = part.substring(i + 1).toIntOrNull() ?: return@mapNotNull null
            if (DATE.matches(d)) listOf(d, n.toString()) else null
        }.distinctBy { it[0] }.sortedBy { it[0] }

    private fun walks(m: JSONObject): List<List<String>> = arr(m, "walk_records_json").mapNotNull { o ->
        val id = o.optString("id").ifBlank { return@mapNotNull null }
        listOf(id, iso(o.optLong("s")), iso(o.optLong("e")), o.optString("v").lowercase(), o.optString("p"), o.optInt("a").toString(),
            o.optInt("d").toString(), o.optInt("n").toString(), num(o.optDouble("kmh", 0.0)), o.optInt("kc").toString(), o.optInt("pr").toString())
    }.sortedBy { it[1] }

    private fun prayers(m: JSONObject): List<List<String>> =
        listOf("prayer_requests_json" to "prayer", "intentions_json" to "intention").flatMap { (key, list) ->
            arr(m, key).mapNotNull { o ->
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                listOf(id, list, o.optString("t"), o.optString("w"), iso(o.optLong("c")), o.optLong("a").takeIf { it > 0 }?.let { iso(it) } ?: "",
                    o.optInt("n").toString(), o.optInt("d").toString(), o.optString("ld"), o.optString("ty"))
            }
        }

    private fun journal(m: JSONObject): List<List<String>> =
        listOf("journal_entries_json" to "faith", "wellness_journal_entries_json" to "wellness").flatMap { (key, which) ->
            arr(m, key).mapNotNull { o ->
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                listOf(id, which, o.optString("dk"), o.optLong("ts").takeIf { it > 0 }?.let { iso(it) } ?: "", o.optString("text"), o.optString("ai"))
            }
        }.sortedBy { it[2] }

    private fun devotional(m: JSONObject): List<List<String>> {
        val plan = m.optString("devotional_plan_id")
        if (plan.isBlank() && !m.has("devotional_day")) return emptyList()
        return listOf(listOf(plan, m.optInt("devotional_day").toString(), m.optString("devotional_date")))
    }

    private fun bible(m: JSONObject): List<List<String>> = buildList {
        m.optString("bible_translation").takeIf { it.isNotBlank() }?.let { add(listOf("translation", it)) }
        if (m.has("bible_day")) add(listOf("reading_plan_day", m.optInt("bible_day").toString()))
        m.optString("last_bible_date").takeIf { it.isNotBlank() }?.let { add(listOf("last_read_date", it)) }
        m.opt("bible_last")?.takeIf { it.toString().isNotBlank() }?.let { add(listOf("last_place_read", it.toString())) }
        m.opt("bible_highlights")?.takeIf { it.toString().isNotBlank() }?.let { add(listOf("highlights", it.toString())) }
        m.opt("memorized_verses")?.takeIf { it.toString().isNotBlank() }?.let { add(listOf("memorized_verses", it.toString())) }
    }

    private fun cycle(m: JSONObject): List<List<String>> {
        val flows = sortedMapOf<String, String>()
        m.optString("period_days").split('|').forEach { part ->
            val i = part.indexOf(':'); if (i > 0) { val d = part.substring(0, i).trim(); if (DATE.matches(d)) flows[d] = part.substring(i + 1).trim().lowercase() }
        }
        val starts = (ANY_DATE.findAll(m.optString("period_starts")).map { it.value } + listOfNotNull(m.optString("last_period").takeIf { DATE.matches(it) })).toSet()
        return (flows.keys + starts).toSortedSet().map { d -> listOf(d, flows[d] ?: "", (d in starts).toString()) }
    }

    private fun symptoms(m: JSONObject): List<List<String>> =
        m.optString("symptom_history").split('|').mapNotNull { part ->
            val p = part.split('~'); if (p.size < 3 || !DATE.matches(p[0])) return@mapNotNull null
            listOf(p[0], p[1], p[2].split(',').filter { it.isNotBlank() }.joinToString("; "))
        }.sortedBy { it[0] }

    private fun mood(shared: JSONObject): List<List<String>> =
        (shared.optJSONObject("cycle_log")?.optString("mood") ?: "").split(';').mapNotNull { part ->
            val p = part.split(','); if (p.size != 2 || !DATE.matches(p[0]) || p[1].toIntOrNull() == null) null else listOf(p[0], p[1])
        }.distinctBy { it[0] }.sortedBy { it[0] }

    private fun workouts(m: JSONObject, shared: JSONObject): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        ANY_DATE.findAll(m.optString("program_dates")).map { it.value }.toSortedSet().forEach { rows += listOf(it, "program_workout", "") }
        val lifts = shared.optJSONObject("body_basics")?.opt("lifts")
        if (lifts is JSONArray) for (i in 0 until lifts.length()) {
            val o = lifts.optJSONObject(i) ?: continue
            val sets = o.optJSONArray("s")?.let { s -> (0 until s.length()).mapNotNull { s.optJSONObject(it) }.joinToString("; ") { "${it.optInt("r")} reps x ${num(it.optDouble("w", 0.0))} lb" } } ?: ""
            rows += listOf(o.optString("d"), "strength", listOf(o.optString("e"), sets).filter { it.isNotBlank() }.joinToString(": "))
        }
        arr(m, "form_coach_log_json").forEach { o ->
            val d = ANY_DATE.find(o.toString())?.value ?: return@forEach
            rows += listOf(d, "form_coach", o.toString())
        }
        return rows.sortedBy { it[0] }
    }

    private fun mensHealth(shared: JSONObject): List<List<String>> {
        val o = shared.optJSONObject("men_care") ?: return emptyList()
        return o.keys().asSequence().sorted().map { k ->
            val v = o.get(k)
            // Checkup dates are kept as days since 1970: written as dates.
            val text = if ((k.startsWith("done_") || k.startsWith("prev_")) && v is Number && v.toLong() > 0) LocalDate.ofEpochDay(v.toLong()).toString() else v.toString()
            listOf(k, text)
        }.toList()
    }

    private fun bodyEnergy(m: JSONObject): List<List<String>> =
        BodyEnergy.parse(m.optString("body_days")).map { d ->
            fun r(v: Int) = if (v > 0) v.toString() else ""
            listOf(d.date, r(d.energy), r(d.pain), r(d.sleep), r(d.mood), d.flare.toString(), d.symptoms.sorted().joinToString("; "),
                if (d.hotFlashes >= 0) d.hotFlashes.toString() else "", if (d.stiffMinutes >= 0) d.stiffMinutes.toString() else "",
                d.dose?.toString() ?: "", d.note)
        }.sortedBy { it[0] }

    private fun baby(b: JSONObject): List<List<String>> {
        val names = BabyLog.parseBabies(b.optString("babies")).associate { it.id to it.name }
        return BabyLog.parse(b.optString("entries")).map { e ->
            fun n(v: Int) = if (v > 0) v.toString() else ""
            listOf(e.id, names[e.babyId] ?: "", e.kind.label.lowercase(), iso(e.start), iso(e.end), n(e.leftSec), n(e.rightSec),
                n(e.ml), n(e.ml2), e.milk?.label?.lowercase() ?: "", e.diaper?.label?.lowercase() ?: "", n(e.weightG), n(e.lengthMm), n(e.headMm), e.note)
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    /** The snapshot's typed values (["s", "text"], ["i", 3] …) as plain JSON, with secrets left out and JSON text opened. */
    internal fun readable(obj: JSONObject?): JSONObject {
        val out = JSONObject()
        obj ?: return out
        for (k in obj.keys()) {
            if (SECRET_KEY.containsMatchIn(k)) continue
            val a = obj.optJSONArray(k) ?: continue
            val v: Any = when (a.optString(0)) {
                "b" -> a.optBoolean(1)
                "i", "l" -> a.optLong(1)
                "f", "d" -> a.optDouble(1)
                "s" -> parseIfJson(a.optString(1))
                "ss" -> a.optJSONArray(1) ?: JSONArray()
                else -> continue
            }
            out.put(k, v)
        }
        return out
    }

    private fun parseIfJson(s: String): Any {
        val t = s.trim()
        if (t.startsWith("{")) runCatching { return JSONObject(t) }
        if (t.startsWith("[")) runCatching { return JSONArray(t) }
        return s
    }

    private fun arr(m: JSONObject, key: String): List<JSONObject> {
        val a = when (val v = m.opt(key)) { is JSONArray -> v; is String -> runCatching { JSONArray(v) }.getOrNull(); else -> null } ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    internal fun iso(ms: Long): String = if (ms <= 0) "" else Instant.ofEpochMilli(ms).toString()
    private fun num(d: Double): String = if (d.isNaN()) "" else if (d == Math.floor(d)) d.toLong().toString() else "%.2f".format(java.util.Locale.US, d)

    internal fun cell(v: String): String = if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    internal fun toCsv(header: String, rows: List<List<String>>): String =
        header + "\n" + rows.joinToString("") { r -> r.joinToString(",") { cell(it) } + "\n" }

    internal fun readme(cycleOnly: Boolean): String = buildString {
        append("HolySteps: your data\n")
        append("====================\n\n")
        append("This copy was made on your phone. HolySteps did not receive it. It is not your backup: to move to a new phone, use Backup in Profile.\n")
        append("Dates are ISO-8601 (2026-12-11, and times in UTC like 2026-12-11T15:04:05Z). CSV files are UTF-8 with a header row. A file is missing when there was nothing to put in it.\n\n")
        val en = linkedMapOf(
            "all.json" to "Everything HolySteps keeps on this phone, in one file.",
            "steps.csv" to "Your steps for each day.",
            "walks.csv" to "Each walk you recorded.",
            "prayers.csv" to "Your prayer list and intentions.",
            "journal.csv" to "Your journal entries.",
            "devotional_progress.csv" to "Where you are in your devotional plan.",
            "bible_progress.csv" to "Your Bible reading progress and highlights.",
            "cycle.csv" to "Your period days and flow.",
            "symptoms.csv" to "Symptoms you logged.",
            "mood.csv" to "Your mood check-ins (1 to 5).",
            "workouts.csv" to "Workouts and strength sets you logged.",
            "mens_health.csv" to "Your checkups and self-checks.",
            "body_energy.csv" to "Your Body & energy days.",
            "baby.csv" to "Your baby tracker: feeds, sleep, diapers and growth.",
            "groups.csv" to "The groups this phone is part of.",
            "settings.json" to "Your settings.",
        )
        val es = linkedMapOf(
            "all.json" to "Todo lo que HolySteps guarda en este teléfono, en un solo archivo.",
            "steps.csv" to "Tus pasos de cada día.",
            "walks.csv" to "Cada caminata que registraste.",
            "prayers.csv" to "Tu lista de oración e intenciones.",
            "journal.csv" to "Las entradas de tu diario.",
            "devotional_progress.csv" to "Dónde vas en tu plan devocional.",
            "bible_progress.csv" to "Tu avance de lectura de la Biblia y tus resaltados.",
            "cycle.csv" to "Tus días de periodo y flujo.",
            "symptoms.csv" to "Los síntomas que registraste.",
            "mood.csv" to "Cómo te sentiste (de 1 a 5).",
            "workouts.csv" to "Los entrenamientos y series de fuerza que registraste.",
            "mens_health.csv" to "Tus chequeos y autoexámenes.",
            "body_energy.csv" to "Tus días de Cuerpo y energía.",
            "baby.csv" to "Tu registro del bebé: tomas, sueño, pañales y crecimiento.",
            "groups.csv" to "Los grupos de los que este teléfono forma parte.",
            "settings.json" to "Tus ajustes.",
        )
        val cycleFiles = setOf("all.json", "cycle.csv", "symptoms.csv", "mood.csv")
        for ((f, d) in en) if (!cycleOnly || f in cycleFiles) append("$f: $d\n")
        append("\n")
        append("HolySteps: tus datos\n")
        append("====================\n\n")
        append("Esta copia se hizo en tu teléfono. HolySteps no la recibió. No es tu copia de seguridad: para pasar a un teléfono nuevo, usa Copia de seguridad en Perfil.\n")
        append("Las fechas están en ISO-8601 (2026-12-11, y las horas en UTC como 2026-12-11T15:04:05Z). Los archivos CSV están en UTF-8 con una fila de encabezado. Si falta un archivo, es porque no había nada que poner en él.\n\n")
        for ((f, d) in es) if (!cycleOnly || f in cycleFiles) append("$f: $d\n")
    }
}
