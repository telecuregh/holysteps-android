package com.holysteps.app

import com.holysteps.app.data.TeenMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** The 18 re-check runs on the phone (the server's age-band routes answer 410): same month-and-year rule as the age gate. */
class TeenRaiseLocalTest {
    @Test fun adultOnlyAfterTheBirthdayMonth() {
        assertEquals(TeenMode.Raise.Adult, TeenMode.raiseDecision(2000, 1, 2026, 12))
        assertEquals(TeenMode.Raise.NotYet, TeenMode.raiseDecision(2008, 12, 2026, 12))   // turning 18 this month: not yet
        assertEquals(TeenMode.Raise.Adult, TeenMode.raiseDecision(2008, 11, 2026, 12))
        assertEquals(TeenMode.Raise.NotYet, TeenMode.raiseDecision(2012, 6, 2026, 12))
        assertEquals(TeenMode.Raise.NotYet, TeenMode.raiseDecision(2020, 6, 2026, 12))    // never lowers or blocks from here
    }
    @Test fun impossibleDatesAreInconsistent() {
        assertEquals(TeenMode.Raise.Inconsistent, TeenMode.raiseDecision(2027, 1, 2026, 12))
        assertEquals(TeenMode.Raise.Inconsistent, TeenMode.raiseDecision(1800, 5, 2026, 12))
        assertEquals(TeenMode.Raise.Inconsistent, TeenMode.raiseDecision(2000, 13, 2026, 12))
    }
}
