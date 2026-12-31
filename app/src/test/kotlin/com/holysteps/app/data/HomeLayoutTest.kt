package com.holysteps.app.data

import org.junit.Assert.*
import org.junit.Test

class HomeLayoutTest {
    @Test fun preferencesAreOrderedAndValidated() {
        val raw = "WALK,DEVOTION,PRAYER,WALK,BOGUS,WEEK"
        assertEquals(listOf(HomeBlock.WALK, HomeBlock.DEVOTION, HomeBlock.PRAYER, HomeBlock.WEEK), HomeBlock.read(raw,true))
        assertEquals(listOf(HomeBlock.WALK, HomeBlock.WEEK), HomeBlock.read(raw,false))
        for (missing in listOf(null, "", "unknown", "BIBLE,VERSE,SEASON")) assertEquals(HomeBlock.defaults, HomeBlock.read(missing,false))
    }
    @Test fun movesPreserveHiddenItemsAndRespectEdges() {
        val initial = listOf(HomeBlock.WALK, HomeBlock.SLEEP)
        val moved = HomeBlock.move(initial,1,-1)
        assertEquals(initial.reversed(),moved)
        assertEquals(initial,HomeBlock.move(moved,0,1))
        assertEquals(initial,HomeBlock.move(initial,0,-1))
        assertEquals(initial,HomeBlock.move(initial,1,1))
        assertEquals(moved,HomeBlock.read(moved.joinToString(",") { it.name }, true))
    }
}
