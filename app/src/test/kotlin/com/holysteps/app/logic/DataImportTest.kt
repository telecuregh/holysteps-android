package com.holysteps.app.logic

import com.holysteps.app.data.BabyLog
import com.holysteps.app.data.DataImport
import com.holysteps.app.data.DataImport.Period
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Bringing data in from other apps. Their files aren't documented and change between versions, so these cover the
 * shapes the readers must cope with (a day marked as a period day, a start and an end, a time with some writing, a
 * time with a kind of baby care) rather than one app's exact file.
 */
class DataImportTest {
    private val today = LocalDate.of(2026, 11, 17)
    private val utc = ZoneOffset.UTC

    @Test fun daysAndTimesAreReadInTheUsualForms() {
        assertEquals(LocalDate.of(2024, 3, 9), DataImport.parseDay("2024-03-09", today))
        assertEquals(LocalDate.of(2024, 3, 9), DataImport.parseDay("2024-03-09T07:30:00Z", today))
        assertEquals(LocalDate.of(2024, 3, 9), DataImport.parseDay("3/9/2024", today))
        assertEquals(LocalDate.of(2024, 3, 9), DataImport.parseDay("9.3.2024", today))
        assertEquals(LocalDate.of(2024, 3, 9), DataImport.parseDay("1709971200", today))
        assertNull(DataImport.parseDay("soon", today))
        assertNull(DataImport.parseDay("2031-01-01", today))          // not yet
        assertNull(DataImport.parseDay("2024-13-40", today))
        assertEquals(1_709_971_200_000L, DataImport.parseInstant("2024-03-09T08:00:00Z", utc))
        assertEquals(1_709_971_200_000L, DataImport.parseInstant("2024-03-09 08:00", utc))
        assertEquals(1_709_971_200_000L, DataImport.parseInstant("3/9/2024 8:00 am", utc))
        assertEquals(1_709_971_200_000L, DataImport.parseInstant("1709971200000", utc))
        assertNull(DataImport.parseInstant("yesterday", utc))
    }

    @Test fun csvCellsMayHoldCommasQuotesAndLineBreaks() {
        val rows = DataImport.parseCsv("a,b\n\"one, two\",\"she said \"\"hi\"\"\"\n\"line\nbreak\",x\n\n")
        assertEquals(listOf(listOf("a", "b"), listOf("one, two", "she said \"hi\""), listOf("line\nbreak", "x")), rows)
        assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), DataImport.parseCsv("a;b\r\n1;2\r\n"))
    }

    @Test fun periodDaysMarkedOneByOneBecomePeriods() {
        // A row a day, the way Clue has written it, in an older and a newer shape.
        val older = """{"data":[
            {"day":"2026-08-01T00:00:00Z","period":"heavy"},{"day":"2026-08-02T00:00:00Z","period":"medium"},
            {"day":"2026-08-03T00:00:00Z","period":"light"},{"day":"2026-08-10T00:00:00Z","period":"spotting"},
            {"day":"2026-08-12T00:00:00Z","mood":"happy"},
            {"day":"2026-08-29T00:00:00Z","period":"heavy"},{"day":"2026-08-30T00:00:00Z","period":"light"}]}"""
        assertEquals(listOf(Period("2026-08-01", 3), Period("2026-08-29", 2)), DataImport.readPeriods(older, today))
        val newer = """[{"type":"period","date":"2026-09-26","value":[{"option":"heavy"}]},
            {"type":"period","date":"2026-09-27","value":[{"option":"medium"}]},
            {"type":"period","date":"2026-09-29","value":[{"option":"light"}]},
            {"type":"spotting","date":"2026-10-08","value":[{"option":"red"}]},
            {"type":"feelings","date":"2026-10-09","value":[{"option":"calm"}]}]"""
        assertEquals(listOf(Period("2026-09-26", 4)), DataImport.readPeriods(newer, today))
    }

    @Test fun periodsGivenAsAStartAndAnEndAreRead() {
        // The shape Flo-style files use: one object per cycle.
        val json = """{"user":{"email":"x@example.com"},"cycles":[
            {"period_start_date":"2026-07-04","period_end_date":"2026-07-08","cycle_length":28},
            {"period_start_date":"2026-08-01","period_end_date":"2026-08-05"},
            {"period_start_date":"2026-08-29"}],
            "predictions":[{"predicted_period_start_date":"2026-11-10"}]}"""
        assertEquals(listOf(Period("2026-07-04", 5), Period("2026-08-01", 5), Period("2026-08-29", 0)), DataImport.readPeriods(json, today))
        // A cycle's own end is not the end of the period.
        val cycles = """{"cycles":[{"start_date":"2026-07-04","end_date":"2026-07-31"}]}"""
        assertEquals(listOf(Period("2026-07-04", 0)), DataImport.readPeriods(cycles, today))
    }

    @Test fun periodsAreReadFromSpreadsheets() {
        assertEquals(listOf(Period("2026-07-04", 5), Period("2026-08-01", 4)),
            DataImport.readPeriods("Period start,Period end\n2026-07-04,2026-07-08\n8/1/2026,8/4/2026\n", today))
        assertEquals(listOf(Period("2026-07-04", 2)),
            DataImport.readPeriods("date,category,value\n2026-07-04,period,heavy\n2026-07-05,period,light\n2026-07-09,mood,happy\n", today))
        assertEquals(listOf(Period("2026-07-04", 2)),
            DataImport.readPeriods("Date,Flow,Notes\n2026-07-04,Heavy,\n2026-07-05,Light,cramps\n2026-07-20,None,\n", today))
        assertEquals(listOf(Period("2026-07-04", 0), Period("2026-08-01", 0)), DataImport.readPeriods("2026-07-04\n2026-08-01\n", today))
    }

    @Test fun aFileWithNoPeriodsFindsNone() {
        assertTrue(DataImport.readPeriods("", today).isEmpty())
        assertTrue(DataImport.readPeriods("{not json", today).isEmpty())
        assertTrue(DataImport.readPeriods("""{"settings":{"period_length":5,"cycle_length":28},"name":"Ada"}""", today).isEmpty())
        assertTrue(DataImport.readPeriods("name,email\nAda,a@example.com\n", today).isEmpty())
    }

    @Test fun journalEntriesAreReadNewestFirst() {
        // Day One's export: {"entries":[{"creationDate":…,"text":…}]}
        val dayOne = """{"metadata":{"version":"1.0"},"entries":[
            {"uuid":"A","creationDate":"2024-03-09T08:00:00Z","text":"First entry"},
            {"uuid":"B","creationDate":"2024-03-10T08:00:00Z","text":"Second entry","tags":["x"]},
            {"uuid":"C","creationDate":"2024-03-11T08:00:00Z","text":"   "}]}"""
        val got = DataImport.readJournal(dayOne, utc)
        assertEquals(listOf("Second entry", "First entry"), got.map { it.text })
        assertEquals(1_709_971_200_000L, got.last().timestampMs)
        val csv = DataImport.readJournal("Date,Entry\n2024-03-09 08:00,\"Walked, then prayed\"\n,no date\n", utc)
        assertEquals(listOf(DataImport.JournalItem(1_709_971_200_000L, "Walked, then prayed")), csv)
        assertTrue(DataImport.readJournal("""{"cycles":[{"period_start_date":"2026-07-04"}]}""", utc).isEmpty())
    }

    @Test fun aBabyLogIsReadKindByKind() {
        val csv = """Type,Start,End,Duration,Start Condition,Start Location,End Condition,Notes
Sleep,2026-10-01 19:30,2026-10-02 06:15,10:45,,,,slept well
Feed,2026-10-02 06:30,2026-10-02 06:50,00:20,,Left,,
Feed,2026-10-02 09:00,,,Formula,Bottle,120ml,
Feed,2026-10-02 12:00,,,Breast Milk,Bottle,4oz,
Diaper,2026-10-02 07:00,,,,,Both,
Diaper,2026-10-02 10:00,,,,,Pee,
Diaper,2026-10-02 13:00,,,,,Poo,
Solids,2026-10-02 17:00,,,,,,banana
Temp,2026-10-02 18:00,,,,,98.6,
Sleep,2026-10-02 13:30,,,,,,still asleep
"""
        val got = DataImport.readBaby(csv, utc).sortedBy { it.start }
        assertEquals(8, got.size)
        val sleep = got.first { it.kind == BabyLog.Kind.SLEEP }
        assertEquals("slept well", sleep.note)
        assertEquals(10 * 3_600_000L + 45 * 60_000L, sleep.end - sleep.start)
        val breast = got.first { it.kind == BabyLog.Kind.BREAST }
        assertEquals(BabyLog.Side.LEFT, breast.side)
        assertEquals(20 * 60_000L, breast.end - breast.start)
        val bottles = got.filter { it.kind == BabyLog.Kind.BOTTLE }
        assertEquals(listOf(120, 118), bottles.map { it.ml })
        assertEquals(listOf(BabyLog.Milk.FORMULA, BabyLog.Milk.BREAST_MILK), bottles.map { it.milk })
        assertEquals(listOf(BabyLog.Diaper.BOTH, BabyLog.Diaper.WET, BabyLog.Diaper.DIRTY), got.filter { it.kind == BabyLog.Kind.DIAPER }.map { it.diaper })
        assertEquals("banana", got.first { it.kind == BabyLog.Kind.SOLIDS }.note)
        assertTrue(DataImport.readBaby("name,email\nAda,a@example.com\n", utc).isEmpty())
    }
}
