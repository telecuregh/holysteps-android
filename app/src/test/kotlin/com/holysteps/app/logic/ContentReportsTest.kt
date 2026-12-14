package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class ContentReportsTest {

    @Test fun aiReportsPointAtNothingAndOthersAtTheirDocument() {
        assertTrue(ContentReports.validPath(ReportKind.AI, ""))
        assertFalse(ContentReports.validPath(ReportKind.AI, "testimonies/abc"))
        assertTrue(ContentReports.validPath(ReportKind.TESTIMONY, "testimonies/abc123"))
        assertTrue(ContentReports.validPath(ReportKind.COMMENT, "testimonies/abc/comments/xyz"))
        assertTrue(ContentReports.validPath(ReportKind.READING_NOTE, "readingGroups/g1/notes/n1"))
        assertTrue(ContentReports.validPath(ReportKind.SERMON, "churches/c1/sermons/s1"))
        assertTrue(ContentReports.validPath(ReportKind.CIRCLE_POST, "cycleCircles/c1/posts/p1"))
        assertFalse(ContentReports.validPath(ReportKind.TESTIMONY, ""))
        assertFalse(ContentReports.validPath(ReportKind.TESTIMONY, "users/abc"))
        assertFalse(ContentReports.validPath(ReportKind.TESTIMONY, "testimonies/abc/../users/x"))
        assertFalse(ContentReports.validPath(ReportKind.SERMON, "churches/c1/sermons/s1/extra"))
        assertFalse(ContentReports.validPath(ReportKind.TESTIMONY, "testimonies/" + "a".repeat(129)))
    }

    @Test fun fieldsMatchWhatTheRulesAccept() {
        val f = ContentReports.fields("me", ReportKind.TESTIMONY, ReportReason.HARASSMENT, "testimonies/p1", "them", "  bad words  ", "details")!!
        assertEquals(setOf("reporterUid", "kind", "reason", "refPath", "authorUid", "excerpt", "details", "status"), f.keys)
        assertEquals("testimony", f["kind"]); assertEquals("harassment", f["reason"]); assertEquals("open", f["status"])
        assertEquals("bad words", f["excerpt"])
    }

    @Test fun refusesWhatTheRulesWouldRefuse() {
        assertNull(ContentReports.fields("", ReportKind.AI, ReportReason.OTHER, "", "", "x", ""))
        assertNull(ContentReports.fields("me", ReportKind.TESTIMONY, ReportReason.OTHER, "testimonies/p1", "me", "x", ""))
        assertNull(ContentReports.fields("me", ReportKind.READING_NOTE, ReportReason.OTHER, "testimonies/p1/x", "a", "x", ""))
    }

    @Test fun textIsTrimmedCappedAndCleanOfControlCharacters() {
        val f = ContentReports.fields("me", ReportKind.AI, ReportReason.HATE, "", "", "a\u0000b".padEnd(5000, 'z'), "d".repeat(900))!!
        assertEquals(ContentReports.MAX_EXCERPT, (f["excerpt"] as String).length)
        assertFalse((f["excerpt"] as String).contains('\u0000'))
        assertEquals(ContentReports.MAX_DETAILS, (f["details"] as String).length)
    }

    @Test fun aiExcerptCarriesTheQuestionOnlyWhenThereIsOne() {
        assertEquals("Reply: hello", ContentReports.aiExcerpt(" hello "))
        assertEquals("Asked: why?\n\nReply: because", ContentReports.aiExcerpt("because", "why?"))
        assertTrue(ContentReports.aiExcerpt("r".repeat(5000), "q").length <= ContentReports.MAX_EXCERPT)
    }

    @Test fun everyReasonAndKindHasARulesId() {
        val reasons = setOf("hate", "harassment", "sexual", "violence", "selfharm", "advice", "spam", "other")
        assertEquals(reasons, ReportReason.entries.map { it.id }.toSet())
        assertEquals(setOf("ai", "testimony", "testimonyComment", "readingNote", "sermon", "circlePost", "sgItem", "dcName"), ReportKind.entries.map { it.id }.toSet())
    }

    @Test fun hiddenPeopleRoundTripAndStayCapped() {
        var m = HiddenPeople.add(emptyMap(), "u1", "Ann")
        m = HiddenPeople.add(m, "u2", " ")
        assertEquals(mapOf("u1" to "Ann", "u2" to "Someone"), HiddenPeople.parse(HiddenPeople.serialize(m)))
        assertEquals(mapOf("u2" to "Someone"), HiddenPeople.remove(m, "u1"))
        assertEquals(m, HiddenPeople.add(m, "", "x"))
        var big = emptyMap<String, String>()
        for (i in 0..HiddenPeople.MAX + 4) big = HiddenPeople.add(big, "u$i", "n$i")
        assertEquals(HiddenPeople.MAX, big.size)
        assertFalse("u0" in big); assertTrue("u${HiddenPeople.MAX + 4}" in big)
        assertEquals(emptyMap<String, String>(), HiddenPeople.parse("not json"))
        assertEquals(emptyMap<String, String>(), HiddenPeople.parse(null))
    }
}
