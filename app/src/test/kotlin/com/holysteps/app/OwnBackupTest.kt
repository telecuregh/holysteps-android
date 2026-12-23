package com.holysteps.app

import com.holysteps.app.data.PhoneProfiles
import com.holysteps.app.data.Backup
import com.holysteps.app.data.MyDataExport
import com.holysteps.app.data.OwnBackupFile
import com.holysteps.app.data.Vault
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipInputStream

/** Own backup and "Download my data" (OWN-BACKUP-CONTRACT §1, §2, §5, §6). */
class OwnBackupTest {
    @Test fun localProfileRequiresBothUidAndKey() {
        val code = Vault.newRecoveryCode()
        val snapshot = JSONObject().put("v", 1).put("main", JSONObject().put("name", "Alice"))
            .put("localProfile", PhoneProfiles.slot("alpha"))
        val bytes = OwnBackupFile.make(Vault.backupKeys(code), snapshot.toString().toByteArray(), 1234L)
        val copy = PhoneProfiles.validate(bytes, "alpha", code) as Backup.Fetched.Ok
        assertEquals("Alice", copy.snapshot.getJSONObject("main").getString("name"))
        assertTrue(PhoneProfiles.validate(bytes, "beta", code) is Backup.Fetched.Failed)
        assertTrue(PhoneProfiles.validate(bytes, "alpha", Vault.newRecoveryCode()) is Backup.Fetched.Failed)
        assertTrue(PhoneProfiles.validate(byteArrayOf(), "alpha", code) is Backup.Fetched.Failed)
    }

    private fun app(): File = File("src").takeIf { it.isDirectory } ?: File("app/src")
    private fun res(name: String) = File(app(), "test/resources/$name")
    private fun b64(s: String) = java.util.Base64.getDecoder().decode(s)

    // ── §1 the file ─────────────────────────────────────────────────────────

    @Test fun headerIsExactlyTheContractLine() {
        assertEquals("HSB1 android 1765468800\n", OwnBackupFile.header("android", 1765468800))
        assertEquals("HSB1 ios 0\n", OwnBackupFile.header("ios", 0))
        assertEquals("HolySteps-backup.hsb", OwnBackupFile.NAME)
        assertEquals("own-backup/HolySteps-backup.hsb", OwnBackupFile.PRIVATE_PATH)
    }

    @Test fun fileRoundTripsAndIsTheSealedBlobAfterTheHeader() {
        val code = Vault.newRecoveryCode()
        val k = Vault.backupKeys(code)
        val plain = JSONObject().put("v", 1).put("main", JSONObject().put("step_goal", JSONArray().put("i").put(9000))).toString().toByteArray()
        val file = OwnBackupFile.make(k, plain, 1_800_000_000L)
        val p = OwnBackupFile.parse(file)!!
        assertEquals("android", p.platform)
        assertEquals(1_800_000_000L, p.createdAtSeconds)
        // The part after the header is exactly what the server backup was: it opens with the server's own context.
        assertArrayEquals(plain, Vault.gunzip(Vault.open(k.key, p.sealed, "holysteps-backup-v1:${k.lookup}")!!))
        val o = OwnBackupFile.open(k, file) as OwnBackupFile.Opened.Ok
        assertArrayEquals(plain, o.json)
        assertTrue(OwnBackupFile.open(Vault.backupKeys(Vault.newRecoveryCode()), file) is OwnBackupFile.Opened.WrongCode)
        // Nothing readable in the file.
        assertFalse(String(file, Charsets.ISO_8859_1).contains("step_goal"))
        // Through the restore path.
        val f = Backup.openFileBytes(file, code)
        assertTrue(f is Backup.Fetched.Ok)
    }

    @Test fun badHeadersAreNotBackups() {
        for (h in listOf("", "HSB1 android\n", "HSB2 android 1\n", "HSB1 windows 1\n", "HSB1 android -1\n", "HSB1 android 12a\n", "HSB1 android 1"))
            assertNull(h, OwnBackupFile.parse((h + "x".repeat(80)).toByteArray()))
        assertNull(OwnBackupFile.parse("HSB1 android 5\n".toByteArray()))   // nothing after the header
        assertNull(OwnBackupFile.parse("hello".toByteArray()))
        assertTrue(Backup.openFileBytes("not a backup".toByteArray(), Vault.newRecoveryCode()) is Backup.Fetched.Failed)
    }

    @Test fun androidTestVectorRestores() {
        val v = JSONObject(res("own-backup-test-vector-android.json").readText())
        val code = v.getString("recoveryCode")
        val k = Vault.backupKeys(code)
        assertEquals(v.getString("lookup"), k.lookup)
        assertEquals(v.getString("backupAuth"), k.secret)
        val file = b64(v.getString("fileBase64"))
        assertTrue(String(file, Charsets.US_ASCII).startsWith(v.getString("header")))
        val o = OwnBackupFile.open(k, file) as OwnBackupFile.Opened.Ok
        assertEquals("android", o.platform)
        assertEquals(v.getString("plaintextSha256"), Vault.hex(Vault.sha256(o.json)))
        val f = Backup.openFileBytes(file, Vault.grouped(code).lowercase().let { Vault.normalizeRecoveryCode(it)!! }) as Backup.Fetched.Ok
        assertEquals(8000, f.snapshot.getJSONObject("main").getJSONArray("step_goal").getInt(1))
    }

    @Test fun iPhoneTestVectorOpensOnAndroid() {
        val v = JSONObject(res("own-backup-test-vector-ios.json").readText())
        val k = Vault.backupKeys(Vault.normalizeRecoveryCode(v.getString("recoveryCode"))!!)
        assertEquals(v.getString("lookup"), k.lookup)
        val file = b64(v.getString("fileBase64"))
        val o = OwnBackupFile.open(k, file) as OwnBackupFile.Opened.Ok
        assertEquals("ios", o.platform)
        assertEquals(v.getLong("createdAtSeconds"), o.createdAtSeconds)
        val json = JSONObject(String(o.json, Charsets.UTF_8))
        val plist = b64(json.getString("defaults"))
        assertEquals("bplist00", String(plist, 0, 8, Charsets.US_ASCII))
        assertTrue(String(plist, Charsets.ISO_8859_1).contains(v.getJSONObject("expectedDefaults").getString("name")))
        // Its contents are laid out for iPhone: Android says so plainly instead of restoring something half right.
        val f = Backup.parsePlain(o.json)
        assertTrue(f is Backup.Fetched.Failed && f.message == Backup.FROM_IPHONE)
        assertTrue(OwnBackupFile.open(Vault.backupKeys(Vault.newRecoveryCode()), file) is OwnBackupFile.Opened.WrongCode)
    }

    // ── §2 only the one file goes into Android backup ───────────────────────

    @Test fun manifestAndBackupRulesIncludeOnlyTheOneFile() {
        val manifest = File(app(), "main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:allowBackup=\"true\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        assertFalse(manifest.contains("android:backupAgent"))
        for (flavor in listOf("play", "galaxy")) File(app(), "$flavor/AndroidManifest.xml").takeIf { it.exists() }?.readText()?.let {
            assertFalse("$flavor must not change backup", it.contains("allowBackup") || it.contains("fullBackupContent") || it.contains("dataExtractionRules"))
        }
        val dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        fun elements(n: org.w3c.dom.Node): List<org.w3c.dom.Element> =
            (0 until n.childNodes.length).map { n.childNodes.item(it) }.filterIsInstance<org.w3c.dom.Element>()
        fun checkIncludes(section: org.w3c.dom.Element) {
            val kids = elements(section)
            assertEquals(section.tagName, 1, kids.size)
            assertEquals("include", kids[0].tagName)
            assertEquals("file", kids[0].getAttribute("domain"))
            assertEquals(OwnBackupFile.PRIVATE_PATH, kids[0].getAttribute("path"))
        }
        val rules = dbf.newDocumentBuilder().parse(File(app(), "main/res/xml/data_extraction_rules.xml")).documentElement
        assertEquals("data-extraction-rules", rules.tagName)
        val sections = elements(rules)
        assertEquals(setOf("cloud-backup", "device-transfer"), sections.map { it.tagName }.toSet())
        assertEquals(2, sections.size)
        sections.forEach { checkIncludes(it) }
        assertEquals("true", sections.first { it.tagName == "cloud-backup" }.getAttribute("disableIfNoEncryptionCapabilities"))
        val full = dbf.newDocumentBuilder().parse(File(app(), "main/res/xml/backup_rules.xml")).documentElement
        assertEquals("full-backup-content", full.tagName)
        checkIncludes(full)
    }

    // ── §5 never PUT a backup to the server again ───────────────────────────

    @Test fun noServerBackupUploadRemains() {
        val sources = File(app(), "main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val offenders = sources.flatMap { f -> f.readLines().mapIndexedNotNull { i, l ->
            if (Regex("""request\(\s*"PUT"\s*,\s*"/backup""").containsMatchIn(l)) "${f.name}:${i + 1}" else null } }
        assertTrue("server backup PUT still in $offenders", offenders.isEmpty())
        val backup = File(app(), "main/kotlin/com/holysteps/app/data/Backup.kt").readText()
        assertFalse(backup.contains("\"PUT\""))
        // The one server call left for the old backup is the single DELETE after the first own backup (and the GET restore).
        assertTrue(File(app(), "main/kotlin/com/holysteps/app/data/OwnBackup.kt").readText().contains("request(\"DELETE\", \"/backup/"))
    }

    // ── §6 Download my data ─────────────────────────────────────────────────

    private fun t(type: String, v: Any) = JSONArray().put(type).put(v)

    private fun sampleSnapshot(): JSONObject {
        val main = JSONObject()
            .put("step_history", t("s", "2026-12-09:4200|2026-12-10:8100"))
            .put("walk_records_json", t("s", JSONArray().put(JSONObject().put("id", "w1").put("s", 1765468800000L).put("e", 1765470600000L)
                .put("v", "OUTDOOR").put("p", "free").put("a", 1700).put("d", 2400).put("n", 3100).put("kmh", 4.8).put("kc", 120).put("pr", 2)).toString()))
            .put("prayer_requests_json", t("s", JSONArray().put(JSONObject().put("id", "p1").put("t", "For my mom, \"healing\"").put("w", "Mom").put("c", 1765468800000L).put("n", 3)).toString()))
            .put("journal_entries_json", t("s", JSONArray().put(JSONObject().put("id", "j1").put("dk", "2026-12-10").put("text", "Line one,\nline two").put("ts", 1765468800000L)).toString()))
            .put("devotional_plan_id", t("s", "strength_women")).put("devotional_day", t("i", 4)).put("devotional_date", t("s", "2026-12-10"))
            .put("bible_day", t("i", 12)).put("bible_translation", t("s", "kjv"))
            .put("period_days", t("s", "2026-11-28:medium|2026-11-29:light")).put("period_starts", t("s", "2026-11-28"))
            .put("symptom_history", t("s", "2026-11-28~1~cramps,headache"))
            .put("program_dates", t("s", "2026-12-01|2026-12-03"))
            .put("step_goal", t("i", 8000)).put("theme_mode", t("s", "dark"))
            .put("wall_key", t("s", "SECRET-WALL")).put("kids_pin_hash", t("s", "SECRET-PIN"))
            .put("body_days", t("s", com.holysteps.app.data.BodyEnergy.serialize(listOf(com.holysteps.app.data.BodyEnergy.Day("2026-12-09", energy = 2, pain = 3, flare = true)))))
        val shared = JSONObject()
            .put("cycle_log", JSONObject().put("mood", t("s", "2026-12-09,4;2026-12-10,2")))
            .put("body_basics", JSONObject().put("lifts", t("s", JSONArray().put(JSONObject().put("d", "2026-12-02").put("e", "Squat")
                .put("s", JSONArray().put(JSONObject().put("r", 8).put("w", 135)))).toString())))
            .put("men_care", JSONObject().put("done_psa", t("l", 20432L)).put("birth_year", t("i", 1980)))
            .put("group_sharing", JSONObject().put("share_numbers", t("b", true)))
            .put("hs_sealed_keys", JSONObject().put("g:grp42", t("s", "{\"seed\":\"SECRET-SEED\"}")))
            .put("hs_pairkeys", JSONObject().put("doc", t("s", "SECRET-PAIR")))
        return JSONObject().put("v", 1).put("createdAt", 1765468800000L).put("app", "1.4.430").put("main", main).put("shared", shared)
            .put("stepsSig", "SECRET-SIG").put("walks", JSONObject().put("w1.rt", "AAAA"))
            .put("baby", JSONObject()
                .put("babies", t("s", com.holysteps.app.data.BabyLog.serializeBabies(listOf(com.holysteps.app.data.BabyLog.Baby("b1", "Ana", "2026-10-01", com.holysteps.app.data.BabyLog.Sex.UNSET)))))
                .put("entries", t("s", com.holysteps.app.data.BabyLog.serialize(listOf(com.holysteps.app.data.BabyLog.Entry("e1", "b1", com.holysteps.app.data.BabyLog.Kind.BOTTLE, 1765468800000L, ml = 90))))))
    }

    private fun unzip(bytes: ByteArray): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; out[e.name] = String(z.readBytes(), Charsets.UTF_8) }
        }
        return out
    }

    @Test fun exportZipHasTheContractFilesAndHeaders() {
        val files = unzip(MyDataExport.build(sampleSnapshot(), 1765468800000L))
        val allowed = MyDataExport.FILES_ORDER.split(',').toSet()
        assertTrue(files.keys.toString(), files.keys.all { it in allowed })
        for (f in listOf("README.txt", "all.json", "steps.csv", "walks.csv", "prayers.csv", "journal.csv", "devotional_progress.csv",
            "bible_progress.csv", "cycle.csv", "symptoms.csv", "mood.csv", "workouts.csv", "mens_health.csv", "body_energy.csv", "baby.csv",
            "groups.csv", "settings.json"))
            assertTrue("missing $f", f in files)
        // Body & energy and the baby tracker are readable after a plan ends (plan-lapse L2), not only inside all.json.
        assertTrue(files["body_energy.csv"]!!.contains("2026-12-09,2,3,,,true,"))
        assertTrue(files["baby.csv"]!!.contains("e1,Ana,bottle,2025-12-11T16:00:00Z,,,,90,"))
        assertFalse(JSONObject(files["settings.json"]!!).has("body_days"))
        for ((name, header) in MyDataExport.HEADERS) assertEquals(name, header, files.getValue(name).lineSequence().first())
        assertEquals("date,steps\n2026-12-09,4200\n2026-12-10,8100\n", files["steps.csv"])
        assertTrue(files["walks.csv"]!!.contains("w1,2025-12-11T16:00:00Z,2025-12-11T16:30:00Z,outdoor,free,1700,2400,3100,4.80,120,2"))
        assertTrue(files["prayers.csv"]!!.contains("\"For my mom, \"\"healing\"\"\""))
        assertTrue(files["journal.csv"]!!.contains("\"Line one,\nline two\""))
        assertTrue(files["cycle.csv"]!!.contains("2026-11-28,medium,true"))
        assertTrue(files["symptoms.csv"]!!.contains("2026-11-28,1,cramps; headache"))
        assertEquals("date,mood_1_to_5\n2026-12-09,4\n2026-12-10,2\n", files["mood.csv"])
        assertTrue(files["workouts.csv"]!!.contains("2026-12-02,strength,Squat: 8 reps x 135 lb"))
        assertTrue(files["mens_health.csv"]!!.contains("done_psa,2025-12-10"))
        assertEquals("group_id,share_my_numbers\ngrp42,true\n", files["groups.csv"])
        assertEquals(8000, JSONObject(files["settings.json"]!!).getInt("step_goal"))
        val readme = files.getValue("README.txt")
        assertTrue(readme.contains("HolySteps: your data") && readme.contains("HolySteps: tus datos"))
        val all = JSONObject(files.getValue("all.json"))
        assertEquals(4200, parseSteps(all))
        // Secrets never leave in the export.
        val everything = files.values.joinToString("\n")
        for (s in listOf("SECRET-WALL", "SECRET-PIN", "SECRET-SEED", "SECRET-PAIR", "SECRET-SIG")) assertFalse(s, everything.contains(s))
    }

    private fun parseSteps(all: JSONObject) = all.getJSONObject("main").getString("step_history").substringAfter(':').substringBefore('|').toInt()

    @Test fun missingAreasAreLeftOut() {
        val snap = JSONObject().put("v", 1).put("app", "x").put("main", JSONObject().put("step_history", t("s", "2026-12-10:10"))).put("shared", JSONObject())
        val names = unzip(MyDataExport.build(snap, 0L)).keys
        assertEquals(setOf("README.txt", "all.json", "steps.csv"), names)
        assertEquals("HolySteps-my-data-2026-12-11.zip", MyDataExport.fileName(java.time.LocalDate.of(2026, 12, 11)))
    }

    @Test fun cycleOnlyExportHasOnlyCycleFiles() {
        val names = unzip(MyDataExport.build(sampleSnapshot(), 0L, cycleOnly = true)).keys
        assertEquals(setOf("README.txt", "all.json", "cycle.csv", "symptoms.csv", "mood.csv"), names)
    }

    @Test fun exportIsUtf8() {
        val snap = JSONObject().put("main", JSONObject().put("journal_entries_json", t("s", JSONArray().put(JSONObject().put("id", "j").put("dk", "2026-12-10").put("text", "Gracias, Señor ✝")).toString())))
        val files = unzip(MyDataExport.build(snap, 0L))
        assertNotNull(files["journal.csv"])
        assertTrue(files["journal.csv"]!!.contains("Gracias, Señor ✝"))
    }

    // ── Plan-recovery record (server: POST /recovery/plan-record) ───────────

    @Test fun planRecordIsSentWhenTheCodeIsNewChangedOwedOrAWeekOld() {
        val now = 10_000_000_000L
        val week = com.holysteps.app.data.PlanRecord.WEEK_MS
        fun due(teen: Boolean = false, hasCode: Boolean = true, force: Boolean = false, changed: Boolean = false, pending: Boolean = false, last: Long = now - 1000) =
            com.holysteps.app.data.PlanRecord.due(teen, hasCode, force, changed, pending, last, now)
        assertFalse(due())                                   // recorded a moment ago
        assertTrue(due(force = true))                        // code made, turned on, restored
        assertTrue(due(changed = true))                      // a new recovery code
        assertTrue(due(pending = true))                      // the last try failed
        assertTrue(due(last = 0L))                           // never recorded
        assertFalse(due(last = now - week + 1))
        assertTrue(due(last = now - week))                   // weekly
        assertTrue(due(last = now + 60_000))                 // clock set back
        assertFalse(due(teen = true, force = true))          // never in Teen Mode
        assertFalse(due(hasCode = false, force = true))      // nothing to record
    }

    @Test fun planRecordBodyAndAnswers() {
        val k = Vault.backupKeys(Vault.newRecoveryCode())
        val b = JSONObject(com.holysteps.app.data.PlanRecord.body(k))
        assertEquals(setOf("lookup", "auth"), b.keys().asSequence().toSet())
        assertTrue(Regex("^[0-9a-f]{32}$").matches(b.getString("lookup")))
        assertTrue(Regex("^[0-9a-f]{64}$").matches(b.getString("auth")))
        assertEquals("/recovery/plan-record", com.holysteps.app.data.PlanRecord.PATH)
        assertTrue(com.holysteps.app.data.PlanRecord.done(200))
        for (c in listOf(0, 400, 404, 429, 500)) assertFalse(com.holysteps.app.data.PlanRecord.done(c))
    }

    @Test fun planRecordIsCalledWhereTheContractSays() {
        val backup = File(app(), "main/kotlin/com/holysteps/app/data/Backup.kt").readText()
        fun body(fn: String): String = backup.substring(backup.indexOf(fn)).let { it.substring(0, it.indexOf("\n    }\n").coerceAtLeast(0)) }
        assertTrue("turnOn", body("suspend fun turnOn(").contains("PlanRecord.ensure(ctx, force = true)"))
        assertTrue("setAutomatic", body("suspend fun setAutomatic(").contains("PlanRecord.ensure(app, force = true)"))
        assertTrue("setCode", body("fun setCode(").contains("PlanRecord.ensure(ctx, force = true)"))
        assertTrue("restore", body("suspend fun restore(").contains("PlanRecord.ensure(app, force = true)"))
        assertTrue("after backups", body("suspend fun backUpNow(").contains("PlanRecord.ensure(ctx)"))
        // Local-only: the server's plan-recovery record is retired; nothing calls it at start.
        assertFalse("no weekly call at start", File(app(), "main/kotlin/com/holysteps/app/HolyStepsApp.kt").readText().contains("PlanRecord.ensure(this)"))
    }

    @Test fun serverCopyDeleteCountsOnly200OrRepeatedNothingThere() {
        val d = com.holysteps.app.data.OwnBackup::serverDeleteDone
        assertTrue(d(200, 0))
        assertFalse(d(404, 1)); assertFalse(d(500, 0)); assertFalse(d(0, 0))
        assertTrue(d(404, com.holysteps.app.data.OwnBackup.DELETE_MAX_MISSES))
    }

    // ── Teen Mode: no own backup (owner decision Dec 11 2026) ───────────────

    @Test fun teenModeHasNoOwnBackup() {
        val k = "main/kotlin/com/holysteps/app/"
        val backup = File(app(), k + "data/Backup.kt").readText()
        val bu = backup.substring(backup.indexOf("suspend fun backUpNow("))
        assertTrue(bu.substring(0, 400).contains("if (TeenMode.isTeen) return Result.failure"))
        assertTrue(backup.contains("if (on && TeenMode.isTeen) return@withContext Result.failure"))
        assertTrue(File(app(), k + "HolyStepsApp.kt").readText().contains("if (com.holysteps.app.data.TeenMode.isTeen) runCatching { com.holysteps.app.data.OwnBackup.removeForTeenMode(this) }"))
        val own = File(app(), k + "data/OwnBackup.kt").readText()
        assertTrue(own.contains("!TeenMode.isTeen && onboardingDone"))
        assertTrue(own.substring(own.indexOf("fun onBackground(")).substring(0, 200).contains("if (TeenMode.isTeen) return"))
        assertTrue(File(app(), k + "navigation/Navigation.kt").readText().contains("mutableStateOf(!isTeen && !escrowFarewell"))
        val onboarding = File(app(), k + "ui/screens/OnboardingScreen.kt").readText()
        val teenBranch = onboarding.substring(onboarding.indexOf("Text(TEEN_STAYS_ON_PHONE"), onboarding.indexOf("Text(TEEN_STAYS_ON_PHONE") + 300)
        assertFalse(teenBranch.contains("SignupBackupSwitch"))
        val profile = File(app(), k + "ui/screens/ProfileScreen.kt").readText()
        assertFalse(profile.contains("OwnBackupSection"))
        assertTrue(profile.contains("if (!com.holysteps.app.data.TeenMode.isTeen) SettingsItem(\"🔒\", \"Backup & restore\""))
    }
}
