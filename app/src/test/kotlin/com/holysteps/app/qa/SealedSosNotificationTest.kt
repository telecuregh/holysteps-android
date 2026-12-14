package com.holysteps.app.qa

import com.holysteps.app.data.SafetyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10: a sealed alert's push names nobody (no fromUid, CONTRACT 2.6), so every sealed SOS and every sealed
 * "I'm safe" shared one notification slot: someone else's "I'm safe" took a real SOS off the screen, and a second SOS
 * replaced the first.
 */
class SealedSosNotificationTest {
    private fun key(kind: String, from: String = "", alertId: String = "", at: String = "", urgent: Boolean = kind in setOf("SOS", "OVERDUE", "SAFE", "CHECKIN")) =
        SafetyLogic.alertNotificationKey(kind, urgent, from, alertId, at)

    @Test fun anotherPersonsSealedSafeNeverReplacesASealedSos() {
        val sos = key("SOS", alertId = "a1b2c3d4e5f6a7b8c9d0_REQ1aaaaaaaaaaaaaaaa", at = "1765400000000")
        val safe = key("SAFE", alertId = "ffffeeeeddddccccbbbb_REQ2bbbbbbbbbbbbbbbb", at = "1765400060000")
        assertNotEquals(sos, safe)
        assertNotEquals(SafetyLogic.alertNotificationId(sos), SafetyLogic.alertNotificationId(safe))
    }

    @Test fun twoSealedSosStayTwoNotifications() {
        assertNotEquals(key("SOS", alertId = "x_1111111111111111"), key("SOS", alertId = "y_2222222222222222"))
        // No alert id at all: the push time keeps them apart.
        assertNotEquals(key("SOS", at = "1765400000000"), key("SOS", at = "1765400005000"))
    }

    @Test fun aNamedPersonsSafeStillReplacesTheirOwnSos() {
        assertEquals(key("SOS", from = "uidAlice"), key("SAFE", from = "uidAlice"))
        assertEquals(key("OVERDUE", from = "uidAlice"), key("CHECKIN", from = "uidAlice"))
        assertNotEquals(key("SOS", from = "uidAlice"), key("SAFE", from = "uidBob"))
        // The person's uid wins over the alert id (an older app's readable alert carries both).
        assertEquals(key("SOS", from = "uidAlice", alertId = "a"), key("SAFE", from = "uidAlice", alertId = "b"))
    }

    @Test fun updatesKeepOnePerKindAndPerson() {
        assertNotEquals(key("START", from = "uidAlice"), key("ARRIVED", from = "uidAlice"))
        assertEquals(key("START", from = "uidAlice"), key("START", from = "uidAlice"))
    }

    @Test fun idsStayInTheirRange() {
        listOf("", "alarm|", "alarm|a:x", "START|uid", "alarm|t:SOS:1765400000000").forEach {
            val id = SafetyLogic.alertNotificationId(it)
            assertTrue("$it -> $id", id in 4000..4899)
        }
    }

    @Test fun thePushHandlerUsesTheAlertId() {
        val src = (File("src/main/kotlin/com/holysteps/app/data/SafetyPush.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/data/SafetyPush.kt")).readText()
        assertTrue(src.contains("SafetyLogic.alertNotificationKey(kind, urgent, from, clip(d[\"alertId\"]"))
        assertTrue("the old shared slot is gone", !src.contains("\"alarm|\$from\""))
    }
}
