package com.holysteps.app.logic

import com.holysteps.app.audio.GraceExtras
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.ROUTINES
import com.holysteps.app.data.coachPackId
import com.holysteps.app.data.narrationKey
import com.holysteps.app.data.spokenText
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lists every coaching cue Grace must record, in English and Spanish, for the owner's Kokoro pipeline:
 * build/coach-cues.csv (or -DcoachCues=...), columns file_name, language, text.
 *
 * file_name is "<voice>/<pack>/<key>.mp3": the voice folder the app downloads from (af_heart = Grace in English,
 * es_heart = Grace in Spanish), the pack id (coach_cues = Grace's shared coaching pack; c_<routine> = one daily-coach
 * workout), and the clip key the app looks the line up by (narrationKey of the line as the app says it). The pipeline
 * joins a pack's clips into "<pack>.<hash>.pack" + its JSON index, exactly as for every other voice pack. text is
 * what Kokoro reads (spokenText). In Spanish the app looks up tr(line), so the Spanish key is of the translation.
 */
class CoachCueExportTest {
    @After fun english() = I18n.useForTest(null, "en")

    @Test fun exportCoachCues() {
        // pack id -> English lines the app can say from that pack
        val packs = linkedMapOf<String, List<String>>()
        packs[GraceExtras.COACH] = graceCoachCueLines()
        ROUTINES.filter { it.steps.isNotEmpty() }.forEach { r -> packs[coachPackId(r.id)] = routineCoachLines(r) }

        val rows = linkedMapOf<String, Triple<String, String, String>>()   // file_name -> (file, lang, text)
        val needsSpanish = HashSet<String>()   // Spanish file names whose line has no translation in es.json yet
        fun add(voice: String, pack: String, lang: String, line: String) {
            val file = "$voice/$pack/${narrationKey(line)}.mp3"
            rows.putIfAbsent(file, Triple(file, lang, spokenText(line)))
        }
        packs.forEach { (pack, lines) -> lines.forEach { add("af_heart", pack, "en", it) } }

        val es = listOf(File("src/main/assets/i18n/es.json"), File("app/src/main/assets/i18n/es.json")).firstOrNull { it.isFile }
        var untranslated = 0
        if (es != null) {
            I18n.useForTest(es.readText(), "es")
            packs.forEach { (pack, lines) ->
                lines.forEach { en ->
                    val line = tr(en)
                    if (line == en) { untranslated++; needsSpanish += "${VoicePacks.SPANISH_NARRATOR}/$pack/${narrationKey(line)}.mp3" }
                    add(VoicePacks.SPANISH_NARRATOR, pack, "es", line)
                }
            }
            I18n.useForTest(null, "en")
        }

        val out = File(System.getProperty("coachCues") ?: "build/coach-cues.csv")
        out.parentFile?.mkdirs()
        out.bufferedWriter(Charsets.UTF_8).use { w ->
            // needs_translation = yes: the Spanish line is still English in es.json; translate it before Grace records it.
            w.write("file_name,language,text,needs_translation\n")
            rows.values.forEach { (f, l, t) -> w.write("${csv(f)},${csv(l)},${csv(t)},${if (f in needsSpanish) "yes" else "no"}\n") }
        }
        println("coach cues: ${rows.size} clips in ${packs.size} packs ($untranslated Spanish lines have no translation yet) -> ${out.absolutePath}")
        assertTrue(rows.values.count { it.second == "en" } > 500)
        assertTrue("Spanish cues are listed too", es != null && rows.values.count { it.second == "es" } > 500)
    }

    private fun csv(s: String): String = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
