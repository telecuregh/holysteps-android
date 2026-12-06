package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MyMusicTest {
    @Test fun titleFromFileName() {
        assertEquals("01 Great Is Thy Faithfulness", trackTitleFromName("01_Great_Is_Thy_Faithfulness.mp3"))
        assertEquals("How Great Thou Art", trackTitleFromName("How Great Thou Art.m4a"))
        assertEquals("Untitled track", trackTitleFromName(null))
        assertEquals("Untitled track", trackTitleFromName("   "))
        assertEquals("noextension", trackTitleFromName("noextension"))
        assertEquals("a b", trackTitleFromName("a___b.wav"))
        assertTrue(trackTitleFromName("x".repeat(500) + ".mp3").length <= 120)
    }

    @Test fun jsonRoundTripKeepsOrder() {
        val t = listOf(MyTrack("content://a/1", "One"), MyTrack("content://a/2", "Two \"quoted\""))
        assertEquals(t, parseMyTracks(myTracksToJson(t)))
    }

    @Test fun parseIgnoresGarbageAndNonContentUris() {
        assertEquals(emptyList<MyTrack>(), parseMyTracks(null))
        assertEquals(emptyList<MyTrack>(), parseMyTracks(""))
        assertEquals(emptyList<MyTrack>(), parseMyTracks("not json"))
        val json = """[{"u":"file:///sdcard/x.mp3","t":"No"},{"u":"content://ok/1","t":""},7,{"t":"nouri"}]"""
        assertEquals(listOf(MyTrack("content://ok/1", "Untitled track")), parseMyTracks(json))
    }

    @Test fun parseDropsDuplicatesKeepingFirst() {
        val json = """[{"u":"content://x/1","t":"First"},{"u":"content://x/1","t":"Second"}]"""
        assertEquals(listOf(MyTrack("content://x/1", "First")), parseMyTracks(json))
    }

    @Test fun mergeSkipsExistingAndRespectsLimit() {
        val a = listOf(MyTrack("content://x/1", "A"))
        assertEquals(listOf(a[0], MyTrack("content://x/2", "B")), mergeMyTracks(a, listOf(MyTrack("content://x/1", "Dup"), MyTrack("content://x/2", "B"))))
        val many = (1..MAX_MY_TRACKS + 40).map { MyTrack("content://x/$it", "T$it") }
        assertEquals(MAX_MY_TRACKS, mergeMyTracks(emptyList(), many).size)
        assertEquals(MAX_MY_TRACKS, parseMyTracks(myTracksToJson(many)).size)
    }
}
