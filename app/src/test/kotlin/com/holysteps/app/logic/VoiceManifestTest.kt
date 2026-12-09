package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Exports every line the app can speak, grouped into the voice packs the app
 * downloads (one per Sanctuary journey, "breath", "coach"), with the exact key the
 * app looks each recording up by. The Kokoro renderer reads this file, so the app
 * and the recordings can never disagree. Output: build/voice-manifest.json
 * (or the path in -DvoiceManifest=...).
 */
class VoiceManifestTest {
    private fun says(segments: List<ScriptSegment>) =
        narrationItems(segments).filterIsInstance<NarrationItem.Say>().map { it.text }

    @Test fun exportVoiceManifest() {
        val packs = linkedMapOf<String, Pair<Double, List<String>>>()
        // The sleep library is read slower (0.74), by its own narrator; the Wellness sleep library has packs too.
        (SANCTUARY_JOURNEYS + SleepLibrary.CALM_ALL).forEach { j -> packs["j_${j.id}"] = (if (j.narrator != null) 0.74 else 0.78) to says(j.segments).distinct() }
        // The weekly sermons: Onyx at about Joel's pace (~15 characters a second); the renderer paces each sentence (style "preach").
        Sermons.ALL.filter { it.recordedUrl == null }.forEach { j -> packs["j_${j.id}"] = 0.9 to narrationItems(j.segments, wholeParagraphs = true).filterIsInstance<NarrationItem.Say>().map { it.text }.distinct() }
        val breath = BreathPattern.values().flatMap { p -> BREATH_MINUTES.flatMap { m -> says(breathJourney(p, m).segments) } } +
            BreathPhase.values().map { it.cue } + VOICE_PREVIEW_LINE
        packs["breath"] = 0.78 to breath.distinct()
        // Every Freedom urge session in one pack, so the download never reveals which struggle.
        // Wellness-mode urge sessions share the same pack (journeyPackId maps "wfreedom_" there too), so Grace records them as well.
        packs["freedom"] = 0.78 to (FREEDOM_URGE_JOURNEYS + WELLNESS_URGE_JOURNEYS).flatMap { says(it.segments) }.distinct()
        // One small pack per workout, so a workout only downloads its own cues.
        // Wellness mode swaps a few cue lines (forMode), so both versions are recorded.
        ROUTINES.filter { it.steps.isNotEmpty() }.forEach { r -> packs[coachPackId(r.id)] = 0.95 to routineCoachLines(r) }
        // The wake-up alarm: every prayer, verse and motivation the narrator can wake someone with.
        packs[WakeScripts.PACK_ID] = 0.9 to WakeScripts.allLines()

        val root = JSONObject()
        val packsJson = JSONObject()
        var lines = 0; var words = 0
        packs.forEach { (id, v) ->
            val (speed, texts) = v
            val arr = JSONArray()
            val seen = HashMap<String, String>()
            texts.forEach { t ->
                val key = narrationKey(t)
                val spoken = spokenText(t)
                val prior = seen.put(key, spoken)
                if (prior != null) assertEquals("key collision in $id", prior, spoken)
                else arr.put(JSONObject().put("key", key).put("text", spoken))
                words += spoken.split(" ").size
            }
            lines += arr.length()
            packsJson.put(id, JSONObject().put("speed", speed).put("lines", arr).also { if (id.startsWith("j_sermon_")) it.put("style", "preach") })
        }
        root.put("packs", packsJson)
        val out = File(System.getProperty("voiceManifest") ?: "build/voice-manifest.json")
        out.parentFile?.mkdirs()
        out.writeText(root.toString(1))
        println("voice manifest: ${packs.size} packs, $lines lines, $words words -> ${out.absolutePath}")
        assertTrue(packs.size >= 40)
        assertTrue(packs.keys.all { Regex("^[a-z0-9_]{1,80}$").matches(it) }) // the server only serves these names
    }

    /**
     * The lines Grace reads outside the Sanctuary, Bible and workout packs: the journey-stop stories, "Pray about…",
     * and every coaching cue (program steps, walk plans, Form Coach). Writes voice-new/manifest_grace_extras.json,
     * which voice-new/generate_grace_extras.py records.
     */
    @Test fun exportGraceExtrasManifest() {
        val packs = linkedMapOf<String, List<String>>()
        packs[com.holysteps.app.audio.GraceExtras.STORIES] =
            ALL_JOURNEYS.flatMap { j -> j.stops.map { com.holysteps.app.ui.screens.stopNarration(it) } }
        packs[com.holysteps.app.audio.GraceExtras.PRAYERS] =
            PrayerGuide.TOPICS.flatMap { t -> PrayerGuide.spokenLines(t, false) + PrayerGuide.spokenLines(t, true) }

        packs[com.holysteps.app.audio.GraceExtras.COACH] = graceCoachCueLines()

        val root = JSONObject(); val packsJson = JSONObject(); var lines = 0
        packs.forEach { (id, texts) ->
            val arr = JSONArray(); val seen = HashMap<String, String>()
            texts.forEach { t ->
                val key = narrationKey(t); val spoken = spokenText(t)
                val prior = seen.put(key, spoken)
                if (prior != null) assertEquals("key collision in $id", prior, spoken)
                else arr.put(JSONObject().put("key", key).put("text", spoken))
            }
            lines += arr.length()
            packsJson.put(id, JSONObject().put("speed", if (id == com.holysteps.app.audio.GraceExtras.COACH) 0.95 else 0.78).put("lines", arr))
        }
        root.put("packs", packsJson)
        val dir = File("../../voice-new")
        val out = if (dir.isDirectory) File(dir, "manifest_grace_extras.json") else File("build/grace-extras-manifest.json")
        out.parentFile?.mkdirs()
        out.writeText(root.toString(1))
        println("grace extras manifest: ${packs.size} packs, $lines lines -> ${out.absolutePath}")
        assertTrue(lines > 500)
    }

    @Test fun keysMatchWhatThePlayerLooksUp() {
        val line = "Let your breathing return to its own easy rhythm. “Be still, and know that I am God.”"
        assertEquals(narrationKey(line), narrationKey(line.replace("  ", " ")))
        assertEquals("The Lord is my shepherd; I shall lack nothing. He makes me lie down in green pastures.", spokenText(VOICE_PREVIEW_LINE))
        assertEquals("In 4, hold 4, out 4", spokenText("In 4 · hold 4 · out 4"))
        assertEquals("Squat jumps, round 1 of 3.", spokenText("Squat jumps, round 1/3."))
        assertEquals("lower until both knees are about 90 degrees.", spokenText("lower until both knees are about 90°."))
    }

    @Test fun durationsAreSpokenTheWayACoachSaysThem() {
        assertEquals("45 seconds", spokenDuration(45))
        assertEquals("1 minute", spokenDuration(60))
        assertEquals("90 seconds", spokenDuration(90))
        assertEquals("2 and a half minutes", spokenDuration(150))
        assertEquals("4 minutes", spokenDuration(240))
        val warmUp = listOf(RoutineStep("Warm-up walk", 240, "Start easy."), RoutineStep("Rest", 90, "", isRest = true), RoutineStep("Fast effort 1/6", 60, "Go."))
        assertEquals("Warm-up walk. 4 minutes. Start easy.", stepAnnouncement(warmUp, 0))
        assertEquals("Rest. 90 seconds. Next up: Fast effort 1 of 6.", spokenText(stepAnnouncement(warmUp, 1)))
    }
}

/** Every line the daily coach can say during [r], in Faith and in Wellness mode (pack "c_<id>"). */
internal fun routineCoachLines(r: GuidedRoutine): List<String> =
    (routineCueTexts(r) + routineCueTexts(r.forMode(false))).distinct()

/**
 * Every line in Grace's shared coaching pack ([com.holysteps.app.audio.GraceExtras.COACH]): program steps, walk-plan
 * phases, Form Coach cues and rep counts. [com.holysteps.app.audio.TrainingVoice] looks each one up by narrationKey.
 */
internal fun graceCoachCueLines(): List<String> {
    val coach = mutableListOf<String>()
    Programs.ALL.forEach { p ->
        (1..p.dayCount).forEach { day ->
            Programs.Tune.values().forEach { tune ->
                val steps = Programs.workout(p, day, tune)
                steps.indices.forEach { coach += TrainingCues.programStep(steps, it) }
            }
            coach += TrainingCues.programDone(day)
        }
    }
    coach += listOf(TEN_SECONDS_CUE, WORKOUT_DONE_CUE, TrainingCues.PLAN_DONE, TrainingCues.FORM_INTRO, TrainingCues.FORM_READY, TrainingCues.FORM_LOST)
    // Coach-paced reps: the move, "Hold." and "Set complete." (rep numbers and corrections are below).
    coach += TrainingCues.pacedLines()
    WALK_PLANS.forEach { plan ->
        listOf(plan, plan.withoutWarmCool()).forEach { pl ->
            pl.phases.forEachIndexed { i, ph ->
                coach += TrainingCues.phaseStart(ph)
                pl.phases.getOrNull(i + 1)?.let { coach += "Ten seconds. Next: ${TrainingCues.phaseName(it)}." }
            }
        }
    }
    (1..150).forEach { reps ->
        val n = "${TrainingCues.spokenNumber(reps)}."
        coach += n
        if (reps % 5 == 0) { coach += "$n Nice work."; coach += "$n Keep going." }
        else FormExercise.values().forEach { coach += "$n ${TrainingCues.shallowCorrection(it)}" }
    }
    return coach.distinct()
}
