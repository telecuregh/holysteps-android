package com.holysteps.app.qa

import com.holysteps.app.data.SafetyAlert
import com.holysteps.app.data.SafetyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10: Walk Safety mixed the phone's clock with the server's.
 *  - The safe-walk deadline went to the server on the phone's clock; the server runs it on its own. A phone 10 minutes
 *    slow with a 30-minute timer had its circle told "hasn't checked in" before its own "Are you okay?" came up.
 *  - The readable walk's `updatedAt` was the phone's clock; the rules refuse one more than 5 minutes ahead of theirs,
 *    so a phone set a few minutes fast (a common habit) never reached members on an older app.
 *  - The circle screen judged the 24-hour "needs help" window of an SOS (server time) against the phone's clock.
 */
class SafetyClockTest {
    private val min = 60_000L
    private val server = 1_765_400_000_000L

    @Test fun noServerTimeYetMeansNoChange() {
        assertEquals(0L, SafetyLogic.serverSkewMs(anchored = false, serverNow = server, phoneNow = server - 10 * min))
        assertEquals(server, SafetyLogic.toServerTime(server, 0L))
    }

    @Test fun aSlowPhonesTimerIsDueWhenThePersonExpectsIt() {
        val phone = server - 10 * min                                   // phone clock 10 minutes slow
        val skew = SafetyLogic.serverSkewMs(anchored = true, serverNow = server, phoneNow = phone)
        assertEquals(10 * min, skew)
        val dueOnPhone = phone + 30 * min                               // "Timer 30 min"
        val sent = SafetyLogic.toServerTime(dueOnPhone, skew)
        assertEquals(server + 30 * min, sent)
        // Before: the server would have alerted at server + 20 min + grace, before the phone's own prompt at 30.
        assertTrue(dueOnPhone + 3 * min < server + 30 * min)
        assertTrue(sent + 3 * min > server + 30 * min)
    }

    @Test fun aFastPhonesWalkPassesTheRulesFiveMinuteCheck() {
        val phone = server + 7 * min                                    // phone clock 7 minutes fast
        val skew = SafetyLogic.serverSkewMs(anchored = true, serverNow = server, phoneNow = phone)
        val updatedAt = SafetyLogic.toServerTime(phone, skew)
        assertTrue("rules: updatedAt <= request.time + 5 min", updatedAt <= server + 5 * min)
        assertFalse("before: refused", phone <= server + 5 * min)
    }

    @Test fun noTimerStaysNoTimer() {
        assertEquals(0L, SafetyLogic.toServerTime(0L, 10 * min))
        assertEquals(0L, SafetyLogic.toServerTime(0L, -10 * min))
    }

    @Test fun anSosStaysInTheWindowOnTheServersClock() {
        val sos = SafetyAlert("p_rid1234567890123456", "uidA", "Ama", "SOS", server - 2 * 3_600_000L, 5.6, -0.19)
        assertTrue(SafetyLogic.activeAlerts(listOf(sos), server).containsKey("uidA"))
        // A phone clock a day ahead would have dropped it.
        assertFalse(SafetyLogic.activeAlerts(listOf(sos), server + 23 * 3_600_000L).containsKey("uidA"))
    }

    @Test fun theAppUsesTheServersClockForSafety() {
        fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()
        val mgr = src("data/SafetyManager.kt")
        // Local-only: no server timer; the deadline goes to the circle (sealed) and each phone works out "overdue".
        assertTrue(mgr.contains("groups.setState(cid, \"due:${'$'}me\""))
        assertTrue(mgr.contains("SafetyLogic.toServerTime(now, skew)"))
        val screen = src("ui/screens/SafetyScreens.kt")
        val circle = screen.substring(screen.indexOf("fun SafetyScreen("))
        assertTrue(circle.contains("var now by remember { mutableLongStateOf(SafetyLogic.screenNow()) }"))
        assertTrue(circle.contains("now = SafetyLogic.screenNow()"))
    }
}
