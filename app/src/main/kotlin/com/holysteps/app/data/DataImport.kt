package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Reads the files other apps hand people when they ask for their data, so someone switching to HolySteps can bring
 * their history with them: period history (Clue, Flo and others), a journal (Day One and others) and a baby log
 * (Huckleberry and others). Plain rules, no Android, so they are tested on a computer (DataImportTest).
 *
 * Those apps don't publish their file layouts and change them between versions, so nothing here depends on one exact
 * layout. Each reader looks for what the data must contain whatever it is called: a day with a mark that it was a
 * period day, or a start and an end; a time with some writing; a time with a kind of baby care. The screen shows what
 * was found before anything is saved, and a file that holds nothing recognizable simply finds nothing.
 */
object DataImport {
    const val MAX_FILE_BYTES = 8 * 1024 * 1024
    /** The journal keeps this many entries (the newest), imported or written here. */
    const val MAX_JOURNAL = 200
    const val MAX_JOURNAL_TEXT = 4000
    const val MAX_BABY = 3000
    /** The longest streak that can be carried over from another app: ten years. */
    const val MAX_CARRIED_STREAK = 3650

    /** A period: its first day (yyyy-MM-dd) and how many days it lasted (0 = the file didn't say). */
    data class Period(val start: String, val days: Int = 0)
    data class JournalItem(val timestampMs: Long, val text: String)
    data class BabyItem(
        val kind: BabyLog.Kind, val start: Long, val end: Long = 0L, val side: BabyLog.Side? = null,
        val ml: Int = 0, val milk: BabyLog.Milk? = null, val diaper: BabyLog.Diaper? = null, val note: String = ""
    )

    // ── Dates and times ─────────────────────────────────────────────────────

    private val DAY_ISO = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val DAY_US = Regex("""^(\d{1,2})/(\d{1,2})/(\d{2,4})""")
    private val DAY_DOTS = Regex("""^(\d{1,2})\.(\d{1,2})\.(\d{4})""")

    /** A count of seconds or milliseconds since 1970, if [n] can be one. */
    private fun epoch(n: Long): Instant? = when (n) {
        in 600_000_000L..5_000_000_000L -> Instant.ofEpochSecond(n)
        in 600_000_000_000L..5_000_000_000_000L -> Instant.ofEpochMilli(n)
        else -> null
    }

    /** The day [raw] names (2024-03-09, 2024-03-09T07:00:00Z, 3/9/2024, 9.3.2024, or a count since 1970), or null. Never a day still to come. */
    fun parseDay(raw: String?, today: LocalDate = LocalDate.now()): LocalDate? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        val day: LocalDate? = try {
            val iso = DAY_ISO.find(s)
            val us = DAY_US.find(s)
            val dots = DAY_DOTS.find(s)
            when {
                iso != null -> LocalDate.of(iso.groupValues[1].toInt(), iso.groupValues[2].toInt(), iso.groupValues[3].toInt())
                us != null -> {
                    val y = us.groupValues[3].toInt()
                    LocalDate.of(if (y < 100) 2000 + y else y, us.groupValues[1].toInt(), us.groupValues[2].toInt())
                }
                dots != null -> LocalDate.of(dots.groupValues[3].toInt(), dots.groupValues[2].toInt(), dots.groupValues[1].toInt())
                else -> s.toLongOrNull()?.let { epoch(it) }?.atZone(ZoneOffset.UTC)?.toLocalDate()
            }
        } catch (_: Exception) { null }
        return if (day != null && day.year >= 1990 && !day.isAfter(today.plusDays(1))) day else null
    }

    private val TIME_FORMATS: List<DateTimeFormatter> = listOf(
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd h:mm a",
        "M/d/yyyy H:mm:ss", "M/d/yyyy H:mm", "M/d/yyyy h:mm a", "M/d/yy h:mm a", "M/d/yy H:mm"
    ).map { DateTimeFormatter.ofPattern(it, Locale.US) }
    private val AM_PM = Regex("(?i)\\b([ap])\\.?m\\.?")
    private val FRACTION = Regex("\\.\\d+$")
    private val SPACES = Regex("\\s+")

    /** The moment [raw] names, in milliseconds since 1970; a time with no zone is taken as [zone]'s. Null if it isn't a time. */
    fun parseInstant(raw: String?, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        val n = s.toLongOrNull()
        if (n != null) return epoch(n)?.toEpochMilli()
        try { return Instant.parse(s).toEpochMilli() } catch (_: Exception) {}
        try { return OffsetDateTime.parse(s).toInstant().toEpochMilli() } catch (_: Exception) {}
        val cleaned = AM_PM.replace(SPACES.replace(FRACTION.replace(s.replace(",", " "), ""), " ")) { m -> m.groupValues[1].uppercase(Locale.US) + "M" }
        for (f in TIME_FORMATS) {
            try { return LocalDateTime.parse(cleaned, f).atZone(zone).toInstant().toEpochMilli() } catch (_: Exception) {}
        }
        return parseDay(s)?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
    }

    // ── CSV ─────────────────────────────────────────────────────────────────

    /** The rows of a CSV file (comma, semicolon or tab; quoted cells may hold the separator, line breaks and "" for a quote). */
    fun parseCsv(raw: String): List<List<String>> {
        val text = raw.removePrefix("﻿")
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val delim = listOf(',', ';', '\t').maxByOrNull { d -> firstLine.count { it == d } } ?: ','
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else { quoted = false }
                } else {
                    cell.append(ch)
                }
            } else if (ch == '"') {
                quoted = true
            } else if (ch == delim) {
                row.add(cell.toString()); cell.setLength(0)
            } else if (ch == '\n') {
                row.add(cell.toString()); cell.setLength(0)
                rows.add(row); row = ArrayList()
            } else if (ch != '\r') {
                cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    private fun looksLikeJson(t: String) = t.startsWith("{") || t.startsWith("[")

    private fun jsonRoot(t: String): Any? = try { if (t.startsWith("{")) JSONObject(t) else JSONArray(t) } catch (_: Exception) { null }

    private fun low(s: String) = s.trim().lowercase(Locale.US)

    // ── Periods ─────────────────────────────────────────────────────────────

    private fun periodWord(s: String) = "period" in s || "menstru" in s || "bleed" in s
    private val DATE_KEYS = setOf("date", "day", "datetime", "timestamp", "time", "start_date", "startdate", "log_date", "logged_at", "isodate")
    private val TYPE_KEYS = setOf("type", "category", "name", "kind", "event", "symptom", "measurement", "key")
    private val MARK_KEYS = setOf("period", "flow", "bleeding", "menstruation", "menstrual_flow", "period_flow", "menstrual_bleeding")
    private val NOT_A_MARK = setOf("", "none", "no", "false", "0", "null", "spotting", "n/a")

    /** True when [v] says "yes, a period that day": anything but empty, none, false, zero or only spotting. */
    private fun marked(v: Any?): Boolean = when (v) {
        null, JSONObject.NULL -> false
        is Boolean -> v
        is Number -> v.toDouble() > 0.0
        is String -> low(v) !in NOT_A_MARK
        is JSONArray -> v.length() > 0 && "spotting" !in low(v.toString())
        is JSONObject -> v.length() > 0 && "spotting" !in low(v.toString())
        else -> false
    }

    private fun walkPeriods(node: Any?, path: String, days: MutableSet<LocalDate>, ranges: MutableList<Pair<LocalDate, LocalDate?>>, today: LocalDate) {
        if (node is JSONArray) {
            for (i in 0 until node.length()) walkPeriods(node.opt(i), path, days, ranges, today)
            return
        }
        if (node !is JSONObject) return
        val keys = ArrayList<String>()
        val iter = node.keys()
        while (iter.hasNext()) keys.add(iter.next())
        val lower = keys.associateWith { k -> low(k) }
        // Predictions and pregnancy records aren't period history.
        val skip = "predict" in path || "pregnan" in path || keys.any { k -> "predict" in lower.getValue(k) }
        if (!skip) {
            // A period (or a cycle, which begins with one) given as a start, perhaps with an end.
            val startKey = keys.firstOrNull { k ->
                val l = lower.getValue(k)
                "start" in l && (periodWord(l) || periodWord(path) || "cycle" in l || "cycle" in path) && parseDay(node.optString(k), today) != null
            }
            if (startKey != null) {
                val start = parseDay(node.optString(startKey), today)
                // A cycle's end is the day before the next period, not the end of this one: only a period's own end counts.
                val endKey = keys.firstOrNull { k ->
                    val l = lower.getValue(k)
                    "end" in l && "cycle" !in l && (periodWord(l) || periodWord(path))
                }
                if (start != null) ranges.add(start to (if (endKey != null) parseDay(node.optString(endKey), today) else null))
            } else {
                // One day, marked as a period day.
                val dateKey = keys.firstOrNull { k -> lower.getValue(k) in DATE_KEYS }
                val day = if (dateKey != null) parseDay(node.optString(dateKey), today) else null
                if (day != null) {
                    val byType = keys.any { k ->
                        lower.getValue(k) in TYPE_KEYS && node.opt(k) is String && periodWord(low(node.optString(k))) &&
                            "predict" !in low(node.optString(k)) && "spotting" !in low(node.toString())
                    }
                    val byMark = keys.any { k -> lower.getValue(k) in MARK_KEYS && marked(node.opt(k)) }
                    if (byType || byMark) days.add(day)
                }
            }
        }
        for (k in keys) {
            val v = node.opt(k)
            if (v is JSONObject || v is JSONArray) walkPeriods(v, path + "/" + lower.getValue(k), days, ranges, today)
        }
    }

    private fun csvPeriods(rows: List<List<String>>, days: MutableSet<LocalDate>, ranges: MutableList<Pair<LocalDate, LocalDate?>>, today: LocalDate) {
        if (rows.isEmpty()) return
        // No header row: a plain list of dates, each the first day of a period.
        if (parseDay(rows[0].getOrNull(0), today) != null) {
            for (r in rows) {
                val d = parseDay(r.getOrNull(0), today)
                if (d != null) ranges.add(d to parseDay(r.getOrNull(1), today))
            }
            return
        }
        val header = rows[0].map { low(it) }
        val startIdx = header.indexOfFirst { "start" in it || it == "first day" }
        if (startIdx >= 0) {
            val endIdx = header.indexOfFirst { ("end" in it || it == "last day") && "cycle" !in it }
            for (r in rows.drop(1)) {
                val s = parseDay(r.getOrNull(startIdx), today) ?: continue
                ranges.add(s to (if (endIdx >= 0) parseDay(r.getOrNull(endIdx), today) else null))
            }
            return
        }
        val dateIdx = header.indexOfFirst { it == "date" || it == "day" || "date" in it }
        if (dateIdx < 0) return
        val markCols = header.indices.filter { i -> i != dateIdx && (periodWord(header[i]) || "flow" in header[i]) }
        val typeIdx = header.indexOfFirst { it in TYPE_KEYS }
        for (r in rows.drop(1)) {
            val d = parseDay(r.getOrNull(dateIdx), today) ?: continue
            val byType = typeIdx >= 0 && periodWord(low(r.getOrNull(typeIdx).orEmpty())) && "spotting" !in low(r.joinToString(" "))
            val byMark = markCols.any { i -> low(r.getOrNull(i).orEmpty()) !in NOT_A_MARK }
            // A file with nothing but dates is a list of period days.
            val onlyDates = markCols.isEmpty() && typeIdx < 0
            if (byType || byMark || onlyDates) days.add(d)
        }
    }

    /** The periods in a file from a period tracker (JSON or CSV), oldest first. Empty when none can be recognized. */
    fun readPeriods(raw: String, today: LocalDate = LocalDate.now()): List<Period> {
        val t = raw.removePrefix("﻿").trim()
        val days = sortedSetOf<LocalDate>()
        val ranges = ArrayList<Pair<LocalDate, LocalDate?>>()
        if (looksLikeJson(t)) walkPeriods(jsonRoot(t) ?: return emptyList(), "", days, ranges, today)
        else csvPeriods(parseCsv(t), days, ranges, today)

        val out = ArrayList<Period>()
        for ((s, e) in ranges) {
            val len = if (e != null && !e.isBefore(s)) (ChronoUnit.DAYS.between(s, e).toInt() + 1).coerceIn(1, 14) else 0
            out.add(Period(s.toString(), len))
        }
        // Marked days in a row (a one-day gap allowed) are one period.
        val list = days.toList()
        var i = 0
        while (i < list.size) {
            var j = i
            while (j + 1 < list.size && ChronoUnit.DAYS.between(list[j], list[j + 1]) <= 2) j++
            out.add(Period(list[i].toString(), (ChronoUnit.DAYS.between(list[i], list[j]).toInt() + 1).coerceIn(1, 14)))
            i = j + 1
        }
        // Starts less than 10 days apart are the same period seen twice: keep the first day and the longer length.
        val kept = ArrayList<Period>()
        for (p in out.sortedBy { it.start }) {
            val last = kept.lastOrNull()
            if (last != null && ChronoUnit.DAYS.between(LocalDate.parse(last.start), LocalDate.parse(p.start)) < 10) {
                if (p.days > last.days) kept[kept.size - 1] = last.copy(days = p.days)
            } else {
                kept.add(p)
            }
        }
        return kept
    }

    // ── Journal ─────────────────────────────────────────────────────────────

    private val TEXT_KEYS = setOf("text", "body", "content", "entry", "note", "notes", "markdown")
    private val TIME_KEYS = setOf("creationdate", "date", "created", "createdat", "created_at", "timestamp", "datetime", "date_journal", "time", "modifieddate")

    private fun walkJournal(node: Any?, out: MutableList<JournalItem>, zone: ZoneId) {
        if (node is JSONArray) {
            for (i in 0 until node.length()) walkJournal(node.opt(i), out, zone)
            return
        }
        if (node !is JSONObject) return
        val keys = ArrayList<String>()
        val iter = node.keys()
        while (iter.hasNext()) keys.add(iter.next())
        val textKey = keys.firstOrNull { k -> low(k) in TEXT_KEYS && node.opt(k) is String && node.optString(k).isNotBlank() }
        val timeKey = keys.firstOrNull { k -> low(k) in TIME_KEYS && parseInstant(node.optString(k), zone) != null }
        if (textKey != null && timeKey != null) {
            val at = parseInstant(node.optString(timeKey), zone)
            if (at != null) out.add(JournalItem(at, node.optString(textKey).trim()))
            return
        }
        for (k in keys) {
            val v = node.opt(k)
            if (v is JSONObject || v is JSONArray) walkJournal(v, out, zone)
        }
    }

    /** The entries in a journal app's file (Day One's JSON, or any JSON or CSV with a time and some writing), newest first. */
    fun readJournal(raw: String, zone: ZoneId = ZoneId.systemDefault()): List<JournalItem> {
        val t = raw.removePrefix("﻿").trim()
        val out = ArrayList<JournalItem>()
        if (looksLikeJson(t)) {
            walkJournal(jsonRoot(t) ?: return emptyList(), out, zone)
        } else {
            val rows = parseCsv(t)
            if (rows.size < 2) return emptyList()
            val header = rows[0].map { low(it) }
            val timeIdx = header.indexOfFirst { it in TIME_KEYS || "date" in it }
            val textIdx = header.indexOfFirst { it in TEXT_KEYS || "text" in it || "entry" in it }
            if (timeIdx < 0 || textIdx < 0) return emptyList()
            for (r in rows.drop(1)) {
                val at = parseInstant(r.getOrNull(timeIdx), zone) ?: continue
                val text = r.getOrNull(textIdx).orEmpty().trim()
                if (text.isNotEmpty()) out.add(JournalItem(at, text))
            }
        }
        val now = System.currentTimeMillis() + 86_400_000L
        return out.filter { it.text.isNotBlank() && it.timestampMs in 1L..now }
            .map { it.copy(text = it.text.take(MAX_JOURNAL_TEXT)) }
            .distinct().sortedByDescending { it.timestampMs }.take(MAX_JOURNAL)
    }

    // ── Baby ────────────────────────────────────────────────────────────────

    private val AMOUNT = Regex("""(\d+(?:\.\d+)?)\s*(ml|oz)""")

    /** Millilitres named in [detail] ("120ml", "4 oz"), or 0. */
    private fun amountMl(detail: String): Int {
        val m = AMOUNT.find(detail) ?: return 0
        val n = m.groupValues[1].toDoubleOrNull() ?: return 0
        val ml = if (m.groupValues[2] == "oz") n * 29.5735 else n
        return Math.round(ml).toInt().coerceIn(0, 2000)
    }

    /**
     * The feeds, sleeps and diapers in a baby tracker's CSV file (Huckleberry's "Type, Start, End, …" layout, or any
     * with a kind and a start time), newest first. Kinds HolySteps doesn't keep (medicine, temperature…) are left out.
     */
    fun readBaby(raw: String, zone: ZoneId = ZoneId.systemDefault()): List<BabyItem> {
        val rows = parseCsv(raw.trim())
        if (rows.size < 2) return emptyList()
        val header = rows[0].map { low(it) }
        val typeIdx = header.indexOfFirst { it == "type" || it == "activity" || it == "event" || it == "category" || it == "kind" }
        val startIdx = header.indexOfFirst { it == "start" || it == "time" || it == "date" || it == "datetime" || it.startsWith("start time") || it.startsWith("start date") }
        if (typeIdx < 0 || startIdx < 0) return emptyList()
        val endIdx = header.indexOfFirst { it == "end" || it.startsWith("end time") || it.startsWith("end date") }
        val noteIdx = header.indexOfFirst { it == "notes" || it == "note" || it == "comment" }
        val out = ArrayList<BabyItem>()
        val latest = System.currentTimeMillis() + 86_400_000L
        for (r in rows.drop(1)) {
            val type = low(r.getOrNull(typeIdx).orEmpty())
            val start = parseInstant(r.getOrNull(startIdx), zone) ?: continue
            if (start > latest) continue
            val endRaw = if (endIdx >= 0) parseInstant(r.getOrNull(endIdx), zone) else null
            val end = if (endRaw != null && endRaw > start && endRaw - start <= 24L * 3_600_000L) endRaw else 0L
            // Everything else on the row (side, amount, what was in the diaper) is read as one line of detail.
            val detail = r.withIndex().filter { (i, _) -> i != typeIdx && i != startIdx && i != endIdx && i != noteIdx }
                .joinToString(" ") { low(it.value) }
            val note = if (noteIdx >= 0) r.getOrNull(noteIdx).orEmpty().trim() else ""
            val all = "$type $detail"
            val side = if ("left" in detail && "right" !in detail) BabyLog.Side.LEFT else if ("right" in detail && "left" !in detail) BabyLog.Side.RIGHT else null
            val ml = amountMl(detail)
            val item: BabyItem? = when {
                "sleep" in type || "nap" in type -> if (end > 0L) BabyItem(BabyLog.Kind.SLEEP, start, end, note = note) else null
                "diaper" in type || "nappy" in type -> {
                    val wet = "pee" in all || "wet" in all || "urine" in all
                    val dirty = "poo" in all || "dirty" in all || "stool" in all || "bm" in detail.split(' ')
                    val kind = if ((wet && dirty) || "both" in all || "mixed" in all) BabyLog.Diaper.BOTH
                        else if (dirty) BabyLog.Diaper.DIRTY else if ("dry" in all) BabyLog.Diaper.DRY else BabyLog.Diaper.WET
                    BabyItem(BabyLog.Kind.DIAPER, start, diaper = kind, note = note)
                }
                "pump" in type -> BabyItem(BabyLog.Kind.PUMP, start, end, ml = ml, note = note)
                "solid" in type -> BabyItem(BabyLog.Kind.SOLIDS, start, note = note)
                "feed" in type || "nurs" in type || "breast" in type || "bottle" in type ->
                    if ("bottle" in all || "formula" in all || ml > 0) {
                        val milk = if ("formula" in all) BabyLog.Milk.FORMULA else if ("breast" in all) BabyLog.Milk.BREAST_MILK else null
                        BabyItem(BabyLog.Kind.BOTTLE, start, ml = ml, milk = milk, note = note)
                    } else {
                        BabyItem(BabyLog.Kind.BREAST, start, end, side = side, note = note)
                    }
                else -> null
            }
            if (item != null) out.add(item)
        }
        return out.distinctBy { it.kind to it.start }.sortedByDescending { it.start }.take(MAX_BABY)
    }
}
