package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.holysteps.app.i18n.tr
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A one- or two-page summary of the last 30 or 90 days to show a doctor: steps and walks, sleep, resting heart rate,
 * check-ins, cycle, headaches and medicines. Made on the phone from what the person logged and shared only to the
 * app they pick. It says plainly that it isn't a diagnosis.
 */
object DoctorSummary {

    /** The summary as sections of lines (pure, so it can be tested and shown on screen too). */
    fun sections(s: AppState, days: Int, today: String = todayString()): List<Pair<String, List<String>>> {
        val from = shiftDate(today, -(days - 1))
        val inRange = { d: String -> d in from..today }
        val out = mutableListOf<Pair<String, List<String>>>()
        val unit = s.user.distanceUnit
        val w = runCatching { com.holysteps.app.health.HealthSync.ui.value.snapshot }.getOrNull()

        // Activity
        val stepDays = s.stepHistory.filter { inRange(it.key) && it.value > 0 }
        val walks = s.walkRecords.filter { inRange(java.time.Instant.ofEpochMilli(it.startMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()) }
        val act = mutableListOf<String>()
        if (stepDays.isNotEmpty()) {
            act += "Average steps a day: ${"%,d".format(Locale.US, stepDays.values.sum() / stepDays.size)} (${stepDays.size} days with steps)"
            act += "Days at their step goal (${"%,d".format(Locale.US, s.user.stepGoal)}): ${stepDays.count { it.value >= s.user.stepGoal }}"
        }
        // Total time, and the part of it at a moderate pace or faster: "active minutes" means the second to a clinician.
        if (walks.isNotEmpty()) act += "Recorded walks: ${walks.size}, ${unit.compactText(walks.sumOf { it.distanceM } / 1000.0)}, ${walks.sumOf { it.activeSec } / 60} minutes (${walks.sumOf { it.moderateSec + it.vigorousSec } / 60} at a moderate pace or faster)"
        val prog = s.programDates.count(inRange)
        if (prog > 0) act += "Program workouts: $prog"
        if (act.isNotEmpty()) out += "Activity" to act

        // Sleep and heart
        val sh = mutableListOf<String>()
        w?.sleepByDay?.filter { inRange(it.key) && it.value > 0 }?.takeIf { it.isNotEmpty() }?.let { m ->
            sh += "Average sleep (watch): ${com.holysteps.app.health.HealthLogic.formatMinutes(m.values.sum() / m.size)} over ${m.size} nights"
            sh += "Nights under 6 hours: ${m.count { it.value < 360 }}"
        }
        val rated = s.checkIns.filter { inRange(it.date) && it.sleep.isNotBlank() }
        if (rated.isNotEmpty()) sh += "Sleep they rated: ${rated.count { it.sleep == "great" }} great, ${rated.count { it.sleep == "okay" }} okay, ${rated.count { it.sleep == "poor" }} poor"
        w?.restingHrByDay?.filter { inRange(it.key) }?.takeIf { it.isNotEmpty() }?.let { m ->
            sh += "Resting heart rate (watch): average ${m.values.sum() / m.size} bpm, lowest ${m.values.min()}, highest ${m.values.max()}"
        }
        if (sh.isNotEmpty()) out += "Sleep and heart" to sh

        // Check-ins
        val c = s.checkIns.filter { inRange(it.date) }
        if (c.isNotEmpty()) {
            fun avg(f: (DailyCheckIn) -> Int) = "%.1f".format(Locale.US, c.map(f).average())
            val lines = mutableListOf(
                "Daily check-ins: ${c.size}",
                "Average mood ${avg { it.mood }}, energy ${avg { it.energy }}, focus ${avg { it.clarity }} (out of 5)",
                "Low-mood days (1 or 2 out of 5): ${c.count { it.mood in 1..2 }}",
            )
            val sym = c.flatMap { it.symptoms }.groupingBy { symptomWords(it) }.eachCount().entries.sortedByDescending { it.value }.take(6)
            if (sym.isNotEmpty()) lines += "Symptoms noted most: ${sym.joinToString(", ") { "${tr(it.key)} (${it.value})" }}"
            out += "Check-ins" to lines
        }

        // Cycle
        if (HealthToday.tracksCycle(s)) {
            val starts = s.periodStarts.sorted()
            val gaps = starts.zipWithNext { a, b -> runCatching { LocalDate.parse(b).toEpochDay() - LocalDate.parse(a).toEpochDay() }.getOrNull() }.filterNotNull().filter { it in 15..60 }
            val lines = mutableListOf<String>()
            starts.filter(inRange).takeIf { it.isNotEmpty() }?.let { lines += "Periods started: ${it.joinToString(", ") { d -> shortDate(d) }}" }
            if (gaps.isNotEmpty()) lines += "Cycle length: average ${gaps.sum() / gaps.size} days, shortest ${gaps.min()}, longest ${gaps.max()} (last ${gaps.size} cycles)"
            // What was logged day by day, so a doctor sees patterns and not only dates.
            val syms = s.symptomHistory.filter { inRange(it.date) }
            if (syms.isNotEmpty()) {
                val top = syms.flatMap { it.symptoms }.groupingBy { tr(it) }.eachCount().entries.sortedByDescending { it.value }.take(8)
                lines += "Symptoms logged on ${syms.map { it.date }.distinct().size} days. Most often: ${top.joinToString(", ") { "${it.key} (${it.value})" }}"
                val byDay = syms.filter { it.cycleDay > 0 }.groupBy { it.cycleDay }.mapValues { e -> e.value.flatMap { it.symptoms }.size }.entries.sortedByDescending { it.value }.take(3)
                if (byDay.isNotEmpty()) lines += "Busiest cycle days for symptoms: ${byDay.joinToString(", ") { "day ${it.key}" }}"
            }
            val signs = s.cycleSigns.values.filter { inRange(it.date) }
            if (signs.isNotEmpty()) {
                val temps = signs.count { it.bbtF != null }
                val mucus = signs.count { it.mucus != null }
                val unprot = signs.count { it.sex == CycleSigns.Sex.UNPROTECTED }
                lines += "Fertility signs logged: temperature on $temps days, cervical mucus on $mucus days" + if (unprot > 0) ", unprotected sex on $unprot days" else ""
            }
            if (lines.isNotEmpty()) out += "Cycle" to lines
            // "Is this normal?": her numbers beside the adult ranges, so the visit can start from the question she has.
            if (starts.size >= 2) {
                val cmp = CycleSigns.normals(starts, s.user.periodLength, s.user.cycleLength).map { n ->
                    "${n.label}: ${n.value} (typical ${n.typical})" + if (n.ok) "" else " — outside the typical range"
                }.toMutableList()
                val longGap = PeriStage.gaps(starts.filter(inRange)).maxOrNull() ?: 0
                if (longGap >= 60) cmp += "Longest gap between periods in this time: $longGap days"
                if (s.isPerimenopause()) cmp += "Pattern against the menopause-transition criteria (STRAW+10): ${PeriStage.read(starts, today).title.lowercase()}"
                cmp += "Typical ranges are for adults (ACOG, NIH). This compares logged dates only and is not a diagnosis."
                out += "Compared with typical ranges" to cmp
            }
        }

        // Headaches
        val h = s.headaches.filter { inRange(it.date) }
        if (h.isNotEmpty()) {
            val lines = mutableListOf(
                "Headaches logged: ${h.size}, average pain ${"%.1f".format(Locale.US, h.map { it.pain }.average())} out of 10",
                "With aura: ${h.count { it.aura }} · Took medicine for it: ${h.count { it.tookMeds }}",
            )
            HealthToday.headaches(s).take(3).forEach { f -> lines += "Often before a headache: ${tr(f.text).lowercase()} (${f.withRate}% vs ${f.baseRate}% of other days)" }
            out += "Headaches" to lines
        }

        // Medicines
        val meds = HealthHelper.meds.value
        if (meds.isNotEmpty()) {
            val taken = HealthHelper.taken.value.filter { inRange(it.date) }
            out += "Medicines with reminders" to meds.map { m ->
                "${m.name}: ${m.times.joinToString(", ") { HealthHelper.timeText(it) }} · marked taken on ${taken.filter { it.medId == m.id }.map { it.date }.distinct().size} days"
            }
        }
        return out
    }

    /** Period products, heavy-flow signs and birth control (women); checkups and mood check-ins (men). */
    fun careSections(ctx: Context, s: AppState): List<Pair<String, List<String>>> = runCatching {
        val out = mutableListOf<Pair<String, List<String>>>()
        val ch = PeriodCare.changes(ctx)
        val signs = HeavyFlowLogic.signs(ch, PeriodCare.flag(ctx, "clots"), PeriodCare.flag(ctx, "double"), PeriodCare.flag(ctx, "night"),
            if (s.cyclePhase == CyclePhase.MENSTRUAL) s.currentCycleDay else 0)
        if (ch.isNotEmpty() || signs.isNotEmpty()) out += "Period products (last 48 hours)" to (
            ch.groupingBy { it.product }.eachCount().map { (p, n) -> "${PeriodProduct.label(p)}: ${PeriodProduct.verb(p).lowercase()} $n times" } +
            signs.map { "Heavy-bleeding sign: $it" })
        val m = BirthControl.method(ctx)
        if (m != BcMethod.NONE) out += "Birth control" to listOfNotNull(
            m.label,
            BirthControl.start(ctx).takeIf { it > 0 }?.let { "Started/placed: ${LocalDate.ofEpochDay(it)}" },
            if (m.isPill) BirthControl.hoursLate(ctx).takeIf { it > 0 }?.let { "Current pill is about ${it.toInt()} hours late" } else null)
        // Each scale on its own line, so a PHQ-2 score is never read as a PHQ-9 score.
        val mood = MenCare.moodHistory(ctx).takeLast(6)
        if (mood.isNotEmpty()) out += "Depression check-ins (PHQ-9, 0-27)" to mood.map { (d, sc) -> "${LocalDate.ofEpochDay(d)}: $sc of 27" }
        val quick = MenCare.phq2History(ctx).takeLast(6)
        if (quick.isNotEmpty()) out += "Quick mood check-ins (PHQ-2, 0-6)" to quick.map { (d, sc) -> "${LocalDate.ofEpochDay(d)}: $sc of 6" }
        val older = MenCare.legacyMoodHistory(ctx).takeLast(6)
        if (older.isNotEmpty()) out += "Earlier mood check-ins (PHQ-2 or PHQ-9, not labeled)" to older.map { (d, sc) -> "${LocalDate.ofEpochDay(d)}: score $sc" }
        val done = MenCareRules.ALL.mapNotNull { r -> MenCare.done(ctx, r.id).takeIf { it > 0 }?.let { "${r.title}: ${LocalDate.ofEpochDay(it)}" } }
        if (done.isNotEmpty()) out += "Checkups and vaccines logged" to done
        out
    }.getOrDefault(emptyList())

    private fun shortDate(d: String) = runCatching { LocalDate.parse(d).format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) }.getOrDefault(d)

    /** Writes the PDF (US Letter) and returns it. */
    fun writePdf(ctx: Context, s: AppState, days: Int): File {
        val today = todayString()
        val doc = PdfDocument()
        val W = 612; val H = 792; val margin = 48f
        val title = Paint().apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(30, 27, 75); isAntiAlias = true }
        val head = Paint().apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(76, 29, 149); isAntiAlias = true }
        val body = Paint().apply { textSize = 11f; color = Color.rgb(31, 41, 55); isAntiAlias = true }
        val small = Paint().apply { textSize = 9f; color = Color.rgb(107, 114, 128); isAntiAlias = true }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            y = margin
        }
        fun wrap(text: String, p: Paint, maxW: Float): List<String> {
            val words = text.split(' '); val lines = mutableListOf<String>(); var cur = ""
            for (w in words) { val t = if (cur.isEmpty()) w else "$cur $w"; if (p.measureText(t) > maxW && cur.isNotEmpty()) { lines += cur; cur = w } else cur = t }
            if (cur.isNotEmpty()) lines += cur
            return lines
        }
        fun line(text: String, p: Paint, indent: Float = 0f, gap: Float = 4f) {
            for (l in wrap(text, p, W - margin * 2 - indent)) {
                if (y + p.textSize > H - margin) newPage()
                y += p.textSize
                page!!.canvas.drawText(l, margin + indent, y, p)
                y += gap
            }
        }
        newPage()
        line(tr("Health summary for your doctor"), title, gap = 6f)
        val name = s.user.name.ifBlank { "" }
        line((if (name.isNotEmpty()) "$name · " else "") + tr("Last {0} days").replace("{0}", days.toString()) +
            " (${shortDate(shiftDate(today, -(days - 1)))} – ${shortDate(today)}, ${LocalDate.now().year})", body)
        line(tr("Made by the HolySteps app from what this person logged and, if connected, their watch. It is not a diagnosis."), small, gap = 10f)
        val patterns = runCatching { WholeYou.analyze(ctx, s).first.take(5) }.getOrDefault(emptyList())
        val secs = sections(s, days, today) + careSections(ctx, s) + (if (patterns.isEmpty()) emptyList() else listOf(
            "Patterns in their own logs (associations, not causes)" to patterns.map { "${tr(it.detail)} ${tr(it.evidence)}" }))
        if (secs.isEmpty()) line(tr("Nothing was logged in these days yet."), body)
        for ((h, lines) in secs) {
            y += 6f
            line(tr(h), head, gap = 6f)
            lines.forEach { line("•  " + tr(it), body, indent = 6f) }
        }
        y += 10f
        line(tr("Notes for the visit:"), head, gap = 6f)
        repeat(4) { if (y + 24 > H - margin) newPage(); y += 22f; page!!.canvas.drawLine(margin, y, W - margin, y, small) }
        page?.let { doc.finishPage(it) }
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "holysteps-health-summary-$today.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    fun share(ctx: Context, s: AppState, days: Int) {
        val f = writePdf(ctx, s, days)
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri("", uri)
        ctx.startActivity(Intent.createChooser(send, tr("Share your health summary")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
