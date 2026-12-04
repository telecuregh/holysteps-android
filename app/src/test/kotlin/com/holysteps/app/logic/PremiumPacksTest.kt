package com.holysteps.app.logic

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Writes build/premium-packs.json: the voice packs the server only serves to accounts with a plan (premium.json). */
class PremiumPacksTest {
    @Test fun exportPremiumPacks() {
        // Every list a paid session can come from: the Faith sleep library too (Bible stories, kids' stories, night prayers),
        // which was missing, so those packs were downloadable without a plan.
        // and the Mental Health sessions, talks and stories (they were downloadable without a plan too), and the paid
        // Faith Declarations.
        val all = (SANCTUARY_JOURNEYS + WELLNESS_SESSIONS + SleepLibrary.FAITH_ALL + SleepLibrary.CALM_ALL + MindLibrary.ALL.map { it.journey } + Declarations.ALL).distinctBy { it.id }
        val ids = all.filter { it.premium }.map { VoicePacks.journeyPackId(it.id) }.distinct().sorted()
        assertTrue(ids.isNotEmpty())
        // Free sessions must never be gated.
        val free = all.filter { !it.premium }.map { VoicePacks.journeyPackId(it.id) }.toSet()
        assertTrue(ids.none { it in free })
        File("build/premium-packs.json").writeText(JSONObject().put("packs", JSONArray(ids)).toString(1))
    }
}
