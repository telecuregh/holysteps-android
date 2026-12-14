package com.holysteps.app.qa2

import com.holysteps.app.data.Bible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2: the Bible reader. When the server published a new edition of a translation (a new hashed file name) and
 * it couldn't be downloaded right then (a weak signal, a captive Wi-Fi page), the reader showed "Couldn't download"
 * although the earlier edition was still on the phone. It now opens that copy, and fetches the new one another time.
 */
class BibleOlderCopyTest {
    @Test fun findsTheEditionAlreadyOnThePhone() {
        val names = listOf("kjv.0123456789ab.json.gz", "asv.aaaaaaaaaaaa.json.gz", "index.json", "kjv.ffffffffffff.json.gz.part")
        assertEquals("kjv.0123456789ab.json.gz", Bible.olderCopy(names, "KJV", "kjv.bbbbbbbbbbbb.json.gz"))
        assertEquals("asv.aaaaaaaaaaaa.json.gz", Bible.olderCopy(names, "ASV", "asv.cccccccccccc.json.gz"))
    }

    @Test fun nothingElseCounts() {
        val names = listOf("kjv.0123456789ab.json.gz", "kjvx.0123456789ab.json.gz", "kjv.ffffffffffff.json.gz.part", "index.json")
        assertNull(Bible.olderCopy(names, "KJV", "kjv.0123456789ab.json.gz"))   // only the current one
        assertNull(Bible.olderCopy(names, "YLT", "ylt.0123456789ab.json.gz"))   // none at all
        assertNull(Bible.olderCopy(emptyList(), "KJV", "kjv.0123456789ab.json.gz"))
    }

    @Test fun loadOpensTheOlderCopyBeforeGivingUp() {
        // A newer edition the server lists that isn't here yet: the copy already on the phone opens now, and the new
        // one is only fetched (in the background), so offline reading never stops working.
        val listed = Bible.Translation(id = "ASV", name = "ASV", file = "asv.cccccccccccc.json.gz")
        val p = Bible.plan("ASV", listed, listOf("asv.aaaaaaaaaaaa.json.gz"), bundled = null)
        assertEquals(Bible.Source.Downloaded("asv.aaaaaaaaaaaa.json.gz"), p.open)
        assertEquals("asv.cccccccccccc.json.gz", p.fetch)
    }
}
