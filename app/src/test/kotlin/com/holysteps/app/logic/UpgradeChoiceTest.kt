package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Test
import org.junit.Assert.*

class UpgradeChoiceTest {
    @Test fun audioShowsItemAndCorrectEdition(){
        val a = UpgradeChoice.Listening("Evening","7 min")
        assertEquals("Evening",a.headline())
        assertEquals(Plan.FAITH,a.plan)
        assertTrue(a.detail(true).contains("7 min"))
        assertTrue(a.detail(false).contains("Stillness"))
        assertFalse(a.detail(false).contains("Faith"))
    }
    @Test fun recommendations(){
        assertEquals(Plan.FITNESS,UpgradeChoice.Treadmill.plan)
        assertTrue(UpgradeChoice.Treadmill.detail(false).contains("Any plan"))
        assertEquals(Plan.FAITH,UpgradeChoice.Widget.plan)
    }
}
