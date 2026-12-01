package com.holysteps.app.logic

import com.holysteps.app.data.DailySurprise
import com.holysteps.app.data.DailySurprise.Gift
import com.holysteps.app.data.DailySurprise.Kind
import org.junit.Assert.*
import org.junit.Test

class DailySurpriseTest {
    private val verses = listOf("v1", "v2", "v3")
    private val sermons = listOf("s1", "s2")

    @Test fun sameDaySameGift() {
        val a = DailySurprise.pick("uid2026-11-20", true, verses, sermons)
        repeat(5) { assertEquals(a, DailySurprise.pick("uid2026-11-20", true, verses, sermons)) }
    }

    @Test fun mixLooksRight() {
        val gifts = (0 until 2000).map { DailySurprise.pick("u$it-day", true, verses, sermons) }
        val share = gifts.groupingBy { it.kind }.eachCount().mapValues { it.value / 2000.0 }
        assertEquals(0.45, share[Kind.POINTS]!!, 0.06)
        assertEquals(0.25, share[Kind.VERSE]!!, 0.06)
        assertEquals(0.22, share[Kind.SERMON]!!, 0.06)
        assertEquals(0.08, share[Kind.SHIELD]!!, 0.04)
        gifts.filter { it.kind == Kind.POINTS }.forEach { assertTrue(it.points in setOf(15, 25, 50)) }
        gifts.filter { it.kind == Kind.VERSE }.forEach { assertTrue(it.ref in verses) }
    }

    @Test fun wellnessHasNoVerseOrSermon() {
        val gifts = (0 until 500).map { DailySurprise.pick("u$it", false, verses, sermons) }
        assertTrue(gifts.none { it.kind == Kind.VERSE || it.kind == Kind.SERMON })
    }

    @Test fun rollRangeAndEncoding() {
        (0 until 1000).forEach { assertTrue(DailySurprise.roll("s$it") in 0..99) }
        val g = Gift(Kind.SERMON, 0, "joel_peter")
        assertEquals(g, Gift.decode(g.encode()))
        assertNull(Gift.decode("nonsense"))
    }
}
