package com.holysteps.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * HolySteps is used worldwide, so the app never names a crisis hotline or gives a hotline or emergency number: people
 * are told to call their local emergency number, or reach out to a crisis line where they live, and call buttons open
 * the phone's dialer empty. This reads every script the app narrates and every string it shows (the Kotlin sources, where
 * the sermons, stories, sessions and screens live) and the Spanish string table it ships, and fails on any hotline
 * number, spoken or written. Prices, verse numbers and ids don't match (a number inside a longer number or word is skipped).
 */
class NoHotlineNumbersTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")

    private val hotline = Regex(
        """(?<![\w.,])(988|911|741741|838255)(?![\w])|\b1-8\d\d-[\dA-Z]|nine[ ,-]+eight[ ,-]+eight|nine[ ,-]+one[ ,-]+one|""" +
            """one,? eight (hundred|three three)|nueve[ ,-]+ocho[ ,-]+ocho|Crisis Text Line|Crisis Lifeline|TLC.MAMA|(?<![\w./])SAMHSA(?![\w.])|National Helpline|Violence Hotline""",
        RegexOption.IGNORE_CASE
    )

    /** Generated from the iPhone app (tools/gen_android_mind.py); its own check is [mindAudioHasNoHotline]. */
    private val generated = setOf("MindAudio.kt")

    private fun hits(f: File): List<String> =
        f.readLines().mapIndexedNotNull { i, line -> hotline.find(line)?.let { "${f.name}:${i + 1}: …${line.substring((it.range.first - 40).coerceAtLeast(0), (it.range.last + 40).coerceAtMost(line.length))}…" } }

    @Test fun noHotlineInAnyScriptOrString() {
        val root = main()
        val sources = listOf(File(root, "kotlin"), File(root, "java")).filter { it.isDirectory }
            .flatMap { d -> d.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name !in generated }.toList() }
        val tables = File(root, "assets/i18n").listFiles { f -> f.extension == "json" }.orEmpty().toList()
        assertTrue("no sources found under ${root.absolutePath}", sources.size > 100)
        assertTrue("no string table found", tables.isNotEmpty())
        val found = (sources + tables).flatMap { hits(it) }
        assertTrue("${found.size} hotline mentions, e.g.\n" + found.take(15).joinToString("\n"), found.isEmpty())
    }

    /** MindAudio.kt is generated from the iPhone app's content; this passes once it is regenerated from the fixed scripts. */
    @Test fun mindAudioHasNoHotline() {
        val f = File(main(), "kotlin/com/holysteps/app/data/MindAudio.kt")
        val found = hits(f)
        assertTrue("${found.size} hotline mentions in the generated MindAudio.kt, e.g.\n" + found.take(10).joinToString("\n"), found.isEmpty())
    }
}
