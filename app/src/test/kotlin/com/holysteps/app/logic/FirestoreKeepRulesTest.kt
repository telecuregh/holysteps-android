package com.holysteps.app.logic

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Release builds shrink the app with R8. Firestore turns documents into our data classes by reflection, so every class
 * it builds needs a keep rule. Classes ending in "Doc" are kept by one wildcard rule; a class stored INSIDE a document
 * (like ChurchChallenge inside ChurchDoc) is not, and when it was missing the whole church failed to load in release.
 * This test finds those nested classes in the source and checks each one is named in proguard-rules.pro.
 */
class FirestoreKeepRulesTest {

    private val appDir = listOf(File("."), File("app")).first { File(it, "proguard-rules.pro").exists() }
    private val sources = File(appDir, "src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.toList()
    private val rules = File(appDir, "proguard-rules.pro").readText()

    /** "data class Name(...)" → the text inside the brackets, for every data class in the app. */
    private val dataClasses: Map<String, String> = buildMap {
        sources.forEach { s ->
            Regex("""data class (\w+)\(""").findAll(s).forEach { m ->
                var depth = 0
                var end = m.range.last
                while (end < s.length) {
                    when (s[end]) { '(' -> depth++; ')' -> { depth--; if (depth == 0) break } }
                    end++
                }
                put(m.groupValues[1], s.substring(m.range.last + 1, end))
            }
        }
    }

    @Test
    fun everyClassStoredInsideAFirestoreDocumentIsKeptForRelease() {
        val nested = mutableSetOf<String>()
        val queue = ArrayDeque(dataClasses.keys.filter { it.endsWith("Doc") })
        val seen = mutableSetOf<String>()
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            if (!seen.add(c)) continue
            val body = dataClasses[c] ?: continue
            Regex(""":\s*(?:List<|Map<String,\s*)?(\w+)""").findAll(body).map { it.groupValues[1] }
                .filter { it in dataClasses && !it.endsWith("Doc") }
                .forEach { nested += it; queue.addLast(it) }
        }
        val missing = nested.filter { !rules.contains("com.holysteps.app.data.$it") }
        assertTrue("Add a keep rule in proguard-rules.pro for: $missing", missing.isEmpty())
    }
}
