package com.holysteps.app.logic
import com.holysteps.app.data.*
import org.junit.Test
import org.junit.Assert.*
class FaithArtTest {
    @Test fun rotation(){
        val a=FaithArt()
        assertEquals(30,(0..9).flatMap { day->DaySlot.values().map{a.current(it,day)} }.distinct().size)
        assertEquals(1,DaySlot.values().map{a.copy(often=false).current(it,15)}.distinct().size)
    }
    @Test fun filters(){
        val a=FaithArt()
        for(t in FaithArt.topics.drop(1).dropLast(1)) assertEquals(3,a.copy(topic=t).pool().size)
        val ref=a.pool().first()[0]
        assertEquals(ref,a.copy(topic="Favorites",saved=setOf(ref)).pool().single()[0])
        for (card in a.pool()) for(k in FaithArt.kinds) assertTrue(a.copy(kind=k).message(card).isNotBlank())
    }
}
