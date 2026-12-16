package com.holysteps.app

import com.holysteps.app.i18n.I18n
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class I18nTest {
    private val sample = """{
      "Today": "Hoy", "Steps": "Pasos", "steps": "pasos", "Morning prayer": "Oración de la mañana",
      "Next: {0}": "Siguiente: {0}", "Hi {0}, you walked {1} km": "Hola {0}, caminaste {1} km",
      "{0} of {1} done": "{1} en total, {0} hechos", "Rest day": "Día de descanso", "Walk": "Caminar", "1 Corinthians": "1 Corintios", "Psalm": "Salmos", "Song of Solomon": "Cantares"
    }"""

    @After fun reset() = I18n.useForTest(null, "en")

    @Test fun englishIsUntouched() {
        I18n.useForTest(sample, "en")
        assertEquals("Today", I18n.tr("Today"))
    }

    @Test fun exactTemplatesPartsAndFallbacks() {
        I18n.useForTest(sample, "es")
        assertEquals("Hoy", I18n.tr("Today"))
        assertEquals("Siguiente: Oración de la mañana", I18n.tr("Next: Morning prayer"))
        assertEquals("Hola Ana, caminaste 3.2 km", I18n.tr("Hi Ana, you walked 3.2 km"))
        assertEquals("5 en total, 2 hechos", I18n.tr("2 of 5 done"), )
        assertEquals("Día de descanso · Caminar", I18n.tr("Rest day · Walk"))
        assertEquals("4,200 pasos", I18n.tr("4,200 steps"))
        assertEquals("HOY", I18n.tr("TODAY"))
        assertEquals("  Hoy ", I18n.tr("  Today "))
        assertEquals("1 Corintios 10:13", I18n.tr("1 Corinthians 10:13"))
        assertEquals("Salmos 23:1-4", I18n.tr("Psalm 23:1-4"))
        assertEquals("Cantares 2:4", I18n.tr("Song of Solomon 2:4"))
        assertEquals("Grace Okafor", I18n.tr("Grace Okafor"))
        assertEquals("", I18n.tr(""))
    }

    @Test fun choiceFollowsThePhoneOnlyWhenAutomatic() {
        assertEquals("es-419", I18n.resolveForTest(I18n.Choice.SYSTEM, "es-MX"))
        assertEquals("es-ES", I18n.resolveForTest(I18n.Choice.SYSTEM, "es-ES"))
        assertEquals("de", I18n.resolveForTest(I18n.Choice.SYSTEM, "de-DE"))
        assertEquals("it", I18n.resolveForTest(I18n.Choice.SYSTEM, "it-IT"))
        assertEquals("en", I18n.resolveForTest(I18n.Choice.SYSTEM, "fr-CA"))
        assertEquals("en", I18n.resolveForTest(I18n.Choice.SYSTEM, "pt-BR"))
        assertEquals("en", I18n.resolveForTest(I18n.Choice.SYSTEM, "tl-PH"))
        assertEquals("en", I18n.resolveForTest(I18n.Choice.SYSTEM, "ja-JP"))
        assertEquals("en", I18n.resolveForTest(I18n.Choice.EN, "es"))
        assertEquals("es-419", I18n.resolveForTest(I18n.Choice.ES_419, "en"))
        assertEquals("de", I18n.resolveForTest(I18n.Choice.DE, "en"))
    }

    @Test fun firstRunSuggestionOnlyUsesCertifiedChoices() {
        assertEquals(I18n.Choice.DE, I18n.suggestedChoice("de-DE"))
        assertEquals(I18n.Choice.ES_419, I18n.suggestedChoice("es-MX"))
        assertEquals(I18n.Choice.ES_ES, I18n.suggestedChoice("es-ES"))
        assertEquals(I18n.Choice.IT, I18n.suggestedChoice("it-IT"))
        assertEquals(I18n.Choice.EN, I18n.suggestedChoice("fr-FR"))
        assertEquals(I18n.Choice.EN, I18n.suggestedChoice("ja-JP"))
    }

    @Test fun localeCoverageAndTranslationReadinessAreExplicit() {
        assertEquals(
            setOf("en", "de", "es-419", "es-ES", "pt-BR", "fr", "fil", "it"),
            I18n.Choice.entries.mapNotNull { it.languageTag }.toSet()
        )
        assertTrue(I18n.Choice.ES_419.contentReady)
        assertTrue(I18n.Choice.DE.contentReady)
        assertEquals(
            setOf(I18n.Choice.SYSTEM, I18n.Choice.EN, I18n.Choice.DE, I18n.Choice.ES_419,
                I18n.Choice.ES_ES, I18n.Choice.IT),
            I18n.selectableChoices.toSet()
        )
    }

    @Test fun aiRegionalInstructionsDoNotConfuseSpainAndLatinAmerica() {
        assertTrue(I18n.aiInstructionFor("es-ES").contains("Spain"))
        assertTrue(I18n.aiInstructionFor("es-419").contains("Latin American"))
        assertTrue(I18n.aiInstructionFor("de").contains("German"))
        assertTrue(I18n.aiInstructionFor("pt-BR").contains("Brazilian Portuguese"))
        assertTrue(I18n.aiInstructionFor("fr").contains("French"))
        assertTrue(I18n.aiInstructionFor("fil").contains("Filipino"))
        assertTrue(I18n.aiInstructionFor("it").contains("Italian"))
        assertEquals("", I18n.aiInstructionFor("en"))
    }

    /**
     * Every shipped pack covers every app line and keeps its placeholders: positional {0}, named {name}/{place}
     * (filled after lookup; a translated "{nome}" would show as text) and format specifiers like %,d and %.1f.
     */
    @Test fun shippedTablesAreCompleteAndSafe() {
        val ph = Regex("""\{\d+\}|\{[A-Za-z_][A-Za-z0-9_]*\}|%(?:\d+\$)?[-#+0,(]*\d*(?:\.\d+)?[sdfeEgGxXc@](?![A-Za-z])""")
        val required = (File("src/test/resources/i18n-required.txt").takeIf { it.exists() } ?: File("app/src/test/resources/i18n-required.txt"))
        for (locale in listOf("de", "es-419", "es-ES", "it")) {
            val asset = File("src/main/assets/i18n/$locale.json").takeIf { it.exists() }
                ?: File("app/src/main/assets/i18n/$locale.json")
            val translations = JSONObject(asset.readText())
            for (en in translations.keys()) {
                val translated = translations.getString(en)
                assertTrue("blank $locale translation for: $en", translated.isNotBlank())
                assertEquals("placeholders differ for $locale: $en",
                    ph.findAll(en).map { it.value }.toSortedSet(),
                    ph.findAll(translated).map { it.value }.toSortedSet())
            }
            val missing = required.readLines().filter { it.isNotEmpty() }
                .map { it.replace("\\n", "\n").replace("\\u0020", " ") }
                .filter { !translations.has(it) }
            assertTrue("$locale is missing ${missing.size} lines, e.g. ${missing.take(5)}", missing.isEmpty())
        }
    }

    @Test fun packManifestAndReleaseGateMatchAssetsExactly() {
        fun file(path: String) = File(path).takeIf { it.exists() } ?: File("app/$path")
        fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val manifest = JSONObject(file("src/main/assets/i18n/packs.json").readText())
        val required = file("src/test/resources/i18n-required.txt")
        assertEquals(manifest.getString("required_keys_sha256"), sha256(required.readBytes()))
        val packs = manifest.getJSONObject("packs")
        for (choice in I18n.Choice.entries.filter { it != I18n.Choice.SYSTEM }) {
            val p = packs.getJSONObject(choice.key)
            assertEquals("release gate differs for ${choice.key}", choice.contentReady,
                p.getString("status") in setOf("source", "complete"))
            if (p.optString("status") == "complete") {
                val asset = file("src/main/assets/i18n/${p.getString("asset")}")
                assertEquals("asset changed without manifest review for ${choice.key}", p.getString("asset_sha256"), sha256(asset.readBytes()))
                val translated = JSONObject(asset.readText())
                val missing = required.readLines().filter { it.isNotEmpty() }
                    .map { it.replace("\\n", "\n").replace("\\u0020", " ") }
                    .filterNot(translated::has)
                assertTrue("${choice.key} missing ${missing.take(5)}", missing.isEmpty())
            }
        }
    }
}
