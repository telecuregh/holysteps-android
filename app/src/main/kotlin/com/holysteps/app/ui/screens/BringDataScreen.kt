package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.holysteps.app.data.*
import com.holysteps.app.health.HealthSync
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Bring your data: for someone coming to HolySteps from another app. Three ways in, so nobody starts from nothing:
 * health apps through Health Connect (steps, sleep, heart, and period history), a file the other app gave them
 * (period history, a journal, a baby log; see DataImport), and carrying a streak over from apps that keep their
 * data to themselves. Reached from Profile, and offered on the last step of setup. Everything is read on the phone:
 * a picked file never leaves it, and what was found is shown before anything is saved.
 */

private enum class BringKind { PERIODS, JOURNAL, BABY }

private class BringFound(
    val kind: BringKind,
    val periods: List<DataImport.Period> = emptyList(),
    val journal: List<DataImport.JournalItem> = emptyList(),
    val baby: List<DataImport.BabyItem> = emptyList()
) {
    val count: Int get() = periods.size + journal.size + baby.size
}

private val LONG_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private fun longDay(ymd: String): String = try { LocalDate.parse(ymd).format(LONG_DAY) } catch (_: Exception) { ymd }
private fun longDay(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(LONG_DAY)
private fun many(n: Int, one: String, more: String) = if (n == 1) "1 $one" else "$n $more"

/** Everything in [input], or null once it passes [max] bytes. */
private fun readCapped(input: InputStream, max: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        out.write(buf, 0, n)
        if (out.size() > max) return null
    }
    return out.toByteArray()
}

/** True when the first entry of a zip is encrypted (general-purpose flag bit 0 of the local file header). */
private fun zipLocked(data: ByteArray) = data.size > 7 && data[2] == 3.toByte() && data[3] == 4.toByte() && (data[6].toInt() and 1) == 1

/** Thrown when a picked zip needs a password, or the one given was wrong. */
private class ZipPasswordNeeded(val wrong: Boolean) : Exception()

private fun wanted(name: String): Boolean {
    val n = name.lowercase(Locale.US)
    return n.endsWith(".json") || n.endsWith(".csv") || n.endsWith(".txt") || n.endsWith(".cluedata")
}

/** Reads a password-locked zip (standard or AES encryption) in memory. Throws [ZipPasswordNeeded] on a wrong password. */
private fun readLockedZip(data: ByteArray, password: CharArray): List<String> {
    val texts = ArrayList<String>()
    try {
        net.lingala.zip4j.io.inputstream.ZipInputStream(ByteArrayInputStream(data), password).use { zip ->
            var total = 0
            var entry = zip.nextEntry
            while (entry != null && total <= 4 * DataImport.MAX_FILE_BYTES) {
                if (!entry.isDirectory && wanted(entry.fileName)) {
                    val part = readCapped(zip, DataImport.MAX_FILE_BYTES)
                    if (part != null) { total += part.size; texts.add(String(part, Charsets.UTF_8)) }
                }
                entry = zip.nextEntry
            }
        }
    } catch (e: net.lingala.zip4j.exception.ZipException) {
        if (e.type == net.lingala.zip4j.exception.ZipException.Type.WRONG_PASSWORD || texts.isEmpty()) throw ZipPasswordNeeded(wrong = true)
    } catch (e: java.io.IOException) {
        // A wrong standard-encryption password usually shows up as a bad inflate or checksum.
        if (texts.isEmpty()) throw ZipPasswordNeeded(wrong = true)
    } finally {
        java.util.Arrays.fill(password, ' ')
    }
    return texts
}

/**
 * The text of the picked file; for a zip, the text of each JSON, CSV or text file inside it. Null if it can't be read or
 * is too large. Throws [ZipPasswordNeeded] for a locked zip when [password] is missing or wrong.
 */
private fun readPicked(ctx: Context, uri: Uri, password: CharArray? = null): List<String>? {
    var bytes: ByteArray? = null
    try {
        val input = ctx.contentResolver.openInputStream(uri)
        if (input != null) bytes = input.use { readCapped(it, DataImport.MAX_FILE_BYTES) }
    } catch (_: Exception) {
        bytes = null
    }
    val data = bytes ?: return null
    val isZip = data.size > 3 && data[0] == 'P'.code.toByte() && data[1] == 'K'.code.toByte()
    if (!isZip) return listOf(String(data, Charsets.UTF_8))
    if (zipLocked(data)) {
        if (password == null || password.isEmpty()) throw ZipPasswordNeeded(wrong = false)
        return readLockedZip(data, password)
    }
    val texts = ArrayList<String>()
    try {
        ZipInputStream(ByteArrayInputStream(data)).use { zip ->
            var total = 0
            var entry = zip.nextEntry
            while (entry != null && total <= 4 * DataImport.MAX_FILE_BYTES) {
                if (!entry.isDirectory && wanted(entry.name)) {
                    val part = readCapped(zip, DataImport.MAX_FILE_BYTES)
                    if (part != null) {
                        total += part.size
                        texts.add(String(part, Charsets.UTF_8))
                    }
                }
                entry = zip.nextEntry
            }
        }
    } catch (e: java.util.zip.ZipException) {
        // A locked entry further in (the first was a folder): ask for the password and read it again with zip4j.
        if ("encrypt" in (e.message ?: "").lowercase(Locale.US)) {
            if (password == null || password.isEmpty()) throw ZipPasswordNeeded(wrong = false)
            return readLockedZip(data, password)
        }
    } catch (_: Exception) {
        // A damaged zip: whatever was read before it stopped is still used.
    }
    return texts
}

/** What is in the picked file, read as [kind]. Null when the file couldn't be opened. */
private fun findIn(ctx: Context, uri: Uri, kind: BringKind, password: CharArray? = null): BringFound? {
    val texts = readPicked(ctx, uri, password) ?: return null
    return try {
        when (kind) {
            BringKind.PERIODS -> BringFound(kind, periods = texts.flatMap { DataImport.readPeriods(it) }.distinctBy { it.start }.sortedBy { it.start })
            BringKind.JOURNAL -> BringFound(kind, journal = texts.flatMap { DataImport.readJournal(it) }.distinct()
                .sortedByDescending { it.timestampMs }.take(DataImport.MAX_JOURNAL))
            BringKind.BABY -> BringFound(kind, baby = texts.flatMap { DataImport.readBaby(it) }.distinctBy { it.kind to it.start })
        }
    } catch (_: Exception) {
        BringFound(kind)
    }
}

private fun nothingFound(kind: BringKind): String = when (kind) {
    BringKind.PERIODS -> "No period history was found in that file. If it came from Flo, make sure you picked the data file Flo sent, not the email."
    BringKind.JOURNAL -> "No journal entries were found in that file. Pick the JSON or CSV file your journal app exported."
    BringKind.BABY -> "No feeds, sleeps or diapers were found in that file. Pick the CSV file your baby tracker exported."
}

private fun foundTitle(f: BringFound): String = when (f.kind) {
    BringKind.PERIODS -> "Found ${many(f.periods.size, "period", "periods")}"
    BringKind.JOURNAL -> "Found ${many(f.journal.size, "journal entry", "journal entries")}"
    BringKind.BABY -> "Found ${many(f.baby.size, "baby record", "baby records")}"
}

private fun foundSummary(f: BringFound): String = when (f.kind) {
    BringKind.PERIODS -> {
        val first = f.periods.first().start
        val last = f.periods.last().start
        (if (f.periods.size == 1) "It started on ${longDay(first)}." else "From ${longDay(first)} to ${longDay(last)}. The most recent started on ${longDay(last)}.") +
            " HolySteps keeps your last 24 periods and uses them for your predictions."
    }
    BringKind.JOURNAL -> {
        val newest = f.journal.first().timestampMs
        val oldest = f.journal.last().timestampMs
        "From ${longDay(oldest)} to ${longDay(newest)}. The journal keeps your newest ${DataImport.MAX_JOURNAL} entries."
    }
    BringKind.BABY -> {
        val feeds = f.baby.count { it.kind == BabyLog.Kind.BREAST || it.kind == BabyLog.Kind.BOTTLE || it.kind == BabyLog.Kind.SOLIDS || it.kind == BabyLog.Kind.PUMP }
        val sleeps = f.baby.count { it.kind == BabyLog.Kind.SLEEP }
        val diapers = f.baby.count { it.kind == BabyLog.Kind.DIAPER }
        "${many(feeds, "feed", "feeds")}, ${many(sleeps, "sleep", "sleeps")} and ${many(diapers, "diaper", "diapers")}, from ${longDay(f.baby.last().start)} to ${longDay(f.baby.first().start)}. " +
            "They go to the baby picked in your Baby tracker."
    }
}

private suspend fun saveFound(viewModel: AppViewModel, f: BringFound): String = when (f.kind) {
    BringKind.PERIODS -> {
        val n = viewModel.importPeriods(f.periods)
        if (n == 0) "Those periods were already in your history." else "${many(n, "period", "periods")} added. Your predictions are updated."
    }
    BringKind.JOURNAL -> {
        val n = viewModel.importJournal(f.journal)
        if (n == 0) "Those entries were already in your journal." else "${many(n, "entry", "entries")} added to your journal."
    }
    BringKind.BABY -> {
        val n = viewModel.importBaby(f.baby)
        when {
            n < 0 -> "Add your baby in the Baby tracker first, then bring the file in again."
            n == 0 -> "Those records were already in your Baby tracker."
            else -> "${many(n, "record", "records")} added to your Baby tracker."
        }
    }
}

@Composable
fun BringDataScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val faith = state.user.contentMode.isFaith
    val tracksCycle = state.user.gender != UserGender.MALE
    val legacy by viewModel.legacyTrackers.collectAsState()
    val babyOpen = state.user.canUse(Feature.BABY_TRACKER) || legacy?.contains("baby") == true
    var picking by remember { mutableStateOf(BringKind.PERIODS) }
    var found by remember { mutableStateOf<BringFound?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // A locked zip waiting for its password (Clue shows the password in the app when you request your data).
    var lockedUri by remember { mutableStateOf<Uri?>(null) }
    var lockedKind by remember { mutableStateOf(BringKind.PERIODS) }
    var wrongPassword by remember { mutableStateOf(false) }

    fun openPicked(uri: Uri, kind: BringKind, password: CharArray?) {
        busy = true
        message = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try { Result.success(findIn(ctx.applicationContext, uri, kind, password)) } catch (e: ZipPasswordNeeded) { Result.failure(e) }
            }
            busy = false
            val err = result.exceptionOrNull() as? ZipPasswordNeeded
            if (err != null) { lockedUri = uri; lockedKind = kind; wrongPassword = err.wrong; return@launch }
            lockedUri = null
            val f = result.getOrNull()
            when {
                f == null -> message = "That file couldn't be opened, or it is larger than 8 MB."
                f.count == 0 -> message = nothingFound(kind)
                else -> found = f
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openPicked(uri, picking, null)
    }

    lockedUri?.let { lu ->
        var pw by remember(lu) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { lockedUri = null },
            title = { Text("This file has a password", color = TextPrimary) },
            text = {
                Column {
                    Text(if (wrongPassword) "That password didn't open it. Check it and try again." else "Type the password the other app gave you. Clue shows it on screen when you tap Request data.",
                        color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Password") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
                }
            },
            confirmButton = { TextButton(enabled = pw.isNotEmpty(), onClick = { openPicked(lu, lockedKind, pw.toCharArray()); pw = "" }) { Text("Open", color = PurpleText, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { lockedUri = null }) { Text("Cancel", color = TextMuted) } }
        )
    }
    val pick: (BringKind) -> Unit = { kind ->
        picking = kind
        message = ""
        try { picker.launch(arrayOf("*/*")) } catch (_: Exception) { message = "No app on this phone can pick files." }
    }

    val f = found
    if (f != null) {
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text(foundTitle(f), color = TextPrimary) },
            text = { Text(foundSummary(f), color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp) },
            confirmButton = {
                TextButton(onClick = {
                    found = null
                    busy = true
                    scope.launch {
                        val said = try { saveFound(viewModel, f) } catch (_: Exception) { "Something went wrong and nothing was changed. Please try again." }
                        busy = false
                        message = said
                    }
                }) { Text("Bring it in", color = PurpleText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { found = null }) { Text("Cancel", color = TextMuted) } }
        )
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush(Brush.verticalGradient(listOf(Color(0xFF2A1A55), BgDark))))
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
        ) {
            Column {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(6.dp))
                Text("📦 BRING YOUR DATA", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Coming from another app?", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text("Bring your history with you, so you don't start from nothing. Files are read on this phone and never leave it, and you see what was found before anything is saved.",
                    color = Color(0xFFE9E3FF), fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        if (busy || message.isNotBlank()) {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text(if (busy) "Working on it…" else message, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            }
            Spacer(Modifier.height(12.dp))
        }

        // ── 1. Health apps ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            BringHeading("⌚ Health apps and wearables")
            BringBody("Fitbit, Samsung Health, Google Fit, Garmin and others share steps, sleep and heart rate through Health Connect. Connect once and they keep coming in.")
            BringButton("Connect health apps", enabled = !busy) { onNavigate("health_connect") }
            if (tracksCycle && HealthSync.ready(ctx)) {
                Spacer(Modifier.height(14.dp))
                BringBody("If your period tracker (Flo, Clue, Samsung Health…) shares with Health Connect, your period history can come in from there too.")
                PeriodsFromHealthConnect(enabled = !busy, onBusy = { busy = it }, onMessage = { message = it }, onFound = { found = it })
            }
        }

        Spacer(Modifier.height(12.dp))
        RingExportCard(busy)

        // ── 1b. Moving from Flo or Clue ──
        if (tracksCycle) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                BringHeading("🌸 Moving from Flo or Clue?")
                BringBody("Your period history can come with you, so your predictions start from what you've already logged. Nothing is uploaded: the file is read on this phone.")
                Spacer(Modifier.height(10.dp))
                BringBody("Clue: tap the menu (☰), then Settings, \"Download my data\" and \"Request data\". Copy the password Clue shows you. Clue emails a download link that expires after 72 hours, so save the zip right away, then pick it below and type the password when HolySteps asks.")
                Spacer(Modifier.height(8.dp))
                BringBody("Flo: Flo gives your data on request. In Flo, open Help, then Contact us, and ask for a copy of your data. It arrives as a text or JSON file. Pick it below.")
                Spacer(Modifier.height(8.dp))
                BringBody("Only period dates and cycle length come in from these files. Symptoms and moods stay in the old app, so export them there first if you want to keep them.")
                BringButton("Pick my Flo or Clue file", enabled = !busy) { pick(BringKind.PERIODS) }
            }
        }

        // ── 2. A file from the other app ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            BringHeading("📄 A file from your other app")
            BringBody("Most apps will give you a copy of your data if you ask: look for \"Export\" or \"Download my data\" in the other app's settings or help page. It arrives as a JSON, CSV or zip file. Pick it here.")
            if (tracksCycle) {
                Spacer(Modifier.height(8.dp))
                BringBody("Period history: from Clue, Flo, or any tracker that exports a file.")
                BringButton("Pick a period history file", enabled = !busy) { pick(BringKind.PERIODS) }
            }
            Spacer(Modifier.height(12.dp))
            BringBody("Journal: from Day One or any journal that exports a file.")
            BringButton("Pick a journal file", enabled = !busy) { pick(BringKind.JOURNAL) }
            Spacer(Modifier.height(12.dp))
            BringBody("Baby log: feeds, sleep and diapers from Huckleberry or another baby tracker's CSV file.")
            BringButton(if (babyOpen) "Pick a baby log file" else "Pick a baby log file  " + com.holysteps.app.data.Feature.BABY_TRACKER.lockLabel(), enabled = !busy && babyOpen) {
                pick(BringKind.BABY)
            }
        }

        // ── 3. A streak from an app that keeps its data ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            BringHeading("🔥 Carry over your streak")
            BringBody(
                if (faith) "Some Bible, prayer and step apps don't let your history out. You shouldn't lose a streak you earned: tell HolySteps how many days it was and carry on from there. Once for each streak."
                else "Some apps don't let your history out. You shouldn't lose a streak you earned: tell HolySteps how many days it was and carry on from there. Once for each streak."
            )
            Spacer(Modifier.height(8.dp))
            StreakRow(if (faith) "Prayer streak" else "Practice streak", state.user.prayerStreak, enabled = !busy) { days ->
                scope.launch {
                    message = if (viewModel.carryOverStreak(prayer = true, days = days)) "Done. Your streak carries on from $days days." else "That streak has already been carried over."
                }
            }
            Spacer(Modifier.height(10.dp))
            StreakRow("Walking streak", state.user.walkStreak, enabled = !busy) { days ->
                scope.launch {
                    message = if (viewModel.carryOverStreak(prayer = false, days = days)) "Done. Your walking streak carries on from $days days." else "That streak has already been carried over."
                }
            }
        }
    }
}

/** Kept apart so Health Connect's own classes are only touched on phones that have it. */
@Composable
private fun PeriodsFromHealthConnect(enabled: Boolean, onBusy: (Boolean) -> Unit, onMessage: (String) -> Unit, onFound: (BringFound) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { _ ->
        onBusy(true)
        scope.launch {
            val got = HealthSync.periods(ctx)
            onBusy(false)
            when {
                got == null -> onMessage("HolySteps wasn't allowed to read period history in Health Connect.")
                got.isEmpty() -> onMessage("Health Connect has no period history yet. Turn on sharing with Health Connect in your other app first, or pick its file below.")
                else -> onFound(BringFound(BringKind.PERIODS, periods = got.map { DataImport.Period(it.first, it.second) }))
            }
        }
    }
    BringButton("Bring period history from Health Connect", enabled = enabled) {
        try { request.launch(HealthSync.periodPermissions()) } catch (_: Exception) { onMessage("Health Connect couldn't be opened on this phone.") }
    }
}

@Composable
private fun StreakRow(label: String, current: Int, enabled: Boolean, onCarry: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val days = text.toIntOrNull() ?: 0
    Text("$label (now $current)", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { v -> text = v.filter { ch -> ch.isDigit() }.take(4) },
            label = { Text("Days") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(120.dp)
        )
        Spacer(Modifier.width(12.dp))
        Button(
            onClick = { onCarry(days.coerceAtMost(DataImport.MAX_CARRIED_STREAK)) },
            enabled = enabled && days > current,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
        ) { Text("Carry over", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
    }
}

@Composable
private fun BringHeading(text: String) {
    Text(text, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun BringBody(text: String) {
    Text(text, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun BringButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
    ) { Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

@Composable
private fun RingExportCard(busy: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(emptyList<String>()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isNotEmpty()) {
            reading = true
            results = emptyList()
            scope.launch {
                try {
                    results = withContext(Dispatchers.IO) {
                        if (files.size > 10) return@withContext listOf("Choose up to 10 CSV files.")
                        val report = RingReport()
                        val used = files.count { uri ->
                            runCatching {
                                val bytes = ctx.contentResolver.openInputStream(uri)?.use {
                                    readCapped(it, DataImport.MAX_FILE_BYTES)
                                } ?: return@runCatching false
                                val column = android.provider.OpenableColumns.DISPLAY_NAME
                                val name = runCatching {
                                    ctx.contentResolver.query(uri, arrayOf(column), null, null, null)?.use {
                                        if (it.moveToFirst()) it.getString(0) else null
                                    }
                                }.getOrNull().orEmpty()
                                report.add(String(bytes, Charsets.UTF_8), fileName = name)
                            }.getOrDefault(false)
                        }
                        val summary = report.summary()
                        if (used == files.size) summary else
                            listOf("Skipped ${files.size - used} files. Choose readable daily CSVs up to 8 MB each with a Day or Date column and supported measurements.") + summary
                    }
                } finally {
                    reading = false
                }
            }
        }
    }
    GlassCard(Modifier.padding(horizontal = 20.dp)) {
        BringHeading("Oura weekly trends")
        BringBody("Unzip your Oura export and select daily sleep and activity CSVs together. This preview stays on your phone and clears when you leave.")
        BringButton(if (reading) "Reading…" else "Choose Oura CSVs", enabled = !reading && !busy) {
            try { picker.launch(arrayOf("*/*")) } catch (_: Exception) { results = listOf("Couldn’t open the file picker.") }
        }
        results.forEach { BringBody(it) }
        if (results.isNotEmpty()) BringButton("Clear preview", enabled = true) { results = emptyList() }
    }
}
