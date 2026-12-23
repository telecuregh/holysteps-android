package com.holysteps.app.logic

import com.holysteps.app.data.RingReport
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RingReportTest {
    private val today = LocalDate.parse("2026-05-20")
    @Test fun weeks() {
        val report = RingReport()
        val csv = "day;steps\n2026-05-13;6000\n2026-05-20;0\n2026-05-14;4000\n2026-05-21;8000"
        repeat(2) { assertTrue(report.add(csv, today)) }
        assertTrue(report.summary().last().contains("2000.0 steps (2/7 days)"))
        assertTrue(report.summary().last().contains("6000.0 steps (1/7 days)"))
    }
    @Test fun sleep() {
        val report = RingReport()
        assertTrue(report.add("Date,Total Sleep Duration,Average HRV,type\n\"2026-05-20\",25200,43,long_sleep\n2026-05-20,3600,10,nap", today))
        assertTrue(report.summary()[1].contains("420.0 min"))
        assertTrue(report.summary()[2].contains("43.0 ms"))
    }
    @Test fun scoresByFile() {
        val report = RingReport()
        val row = "day,score\n2026-05-20,89"
        assertFalse(report.add(row, today, "dailyreadiness.csv"))
        assertFalse(report.add("day,readiness_score\n2026-05-20,89", today))
        assertTrue(report.add(row, today, "dailyactivity.csv"))
        assertTrue(report.add(row, today, "dailysleep.csv"))
        assertTrue(report.summary()[1].startsWith("Sleep score"))
        assertTrue(report.summary()[2].startsWith("Activity score"))
    }
    @Test fun invalid() {
        val report = RingReport()
        assertFalse(report.add("day,steps\n2026-05-20,NaN\n2026-05-20,-1", today))
        assertFalse(report.add("day,score\n2026-05-20,95", today))
        assertTrue(report.summary().isEmpty())
    }
}
