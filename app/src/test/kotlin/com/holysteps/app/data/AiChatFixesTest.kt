package com.holysteps.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Build 411 regressions (Dec 9 2026): chat answered "I'm having trouble connecting" for every message, and the typed
 * text in the chat box didn't show while the keyboard was up.
 */
class AiChatFixesTest {
    private val adultYear = java.time.LocalDate.now().year - 30
    private fun history(vararg texts: String) = texts.mapIndexed { i, t -> ChatMessage(id = "m$i", role = if (i % 2 == 0) "user" else "assistant", content = t) }

    /** The server (baseline 41663e8 and subpoena-free) answers 400 to any chat without these two fields. */
    @Test fun bodyCarriesTheServersPrivacyGateFields() {
        val j = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, history("How can I pray more"), adultYear)!!)
        assertEquals(true, j.getBoolean("userInitiatedChat"))
        assertEquals("typed_text_only_v1", j.getString("privacyMode"))
        assertEquals(true, j.getBoolean("ageConfirmed"))
        val msgs = j.getJSONArray("messages")
        assertEquals(1, msgs.length())
        assertEquals("user", msgs.getJSONObject(0).getString("role"))
    }

    @Test fun blankMessagesAreDroppedAndEmptyHistorySendsNothing() {
        val j = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, history("hi", "   ", "and you?"), adultYear)!!)
        assertEquals(2, j.getJSONArray("messages").length())
        assertNull(AiProxy.body(AiProxy.Kind.CHAT, emptyList(), adultYear))
    }

    /** The body works on both servers: the old one (41663e8) ignores what it doesn't know, the new one needs nothing more. */
    @Test fun bodyHasNoAccountOrHealthFields() {
        val j = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, history("hi"), adultYear)!!)
        assertEquals(setOf("kind", "ageConfirmed", "userInitiatedChat", "privacyMode", "messages"), j.keys().asSequence().toSet())
    }

    @Test fun noAgeFlagWithoutAnAdultBirthYear() {
        val j = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, history("hi"), 0)!!)
        assertFalse(j.has("ageConfirmed"))
        assertEquals("typed_text_only_v1", j.getString("privacyMode"))
    }

    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()

    /** The input bar sits outside the weighted area (so it is measured first and never squeezed), keeps a full
     *  text-field height, and its typed text has an explicit color. */
    @Test fun chatInputIsNeverSqueezedOrColorless() {
        val s = src("ui/screens/AiChatScreen.kt")
        val weighted = s.indexOf("Column(Modifier.weight(1f).fillMaxWidth().clipToBounds())")
        val disclaimer = s.indexOf("This can make mistakes and isn't medical advice.")
        val field = s.indexOf("OutlinedTextField(\n                value = inputText")
        assertTrue("header + list are one weighted column", weighted > 0)
        assertTrue("disclaimer and input come after it", disclaimer > weighted && field > disclaimer)
        assertTrue(s.contains(".heightIn(min = 56.dp)"))
        assertTrue(s.contains("textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 20.sp, color = TextPrimary)"))
    }

    /** The tab bar's padding is consumed, so imePadding below it doesn't count the bar twice. */
    @Test fun barInsetIsConsumedForImePadding() {
        assertTrue(src("ui/theme/Theme.kt").contains(".padding(bottom = inset).consumeWindowInsets("))
        assertTrue(src("ui/theme/GoldGlass.kt").contains(".padding(bottom = inset).consumeWindowInsets("))
    }
}
