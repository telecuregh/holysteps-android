package com.holysteps.app.logic

import com.holysteps.app.data.PlayUpdateRule
import org.junit.Assert.*
import org.junit.Test

class PlayUpdateRuleTest {
    @Test fun onlyWhenInstallable() {
        assertTrue(PlayUpdateRule.block(440,446,446,true))
        assertFalse(PlayUpdateRule.block(440,446,445,true))
        assertFalse(PlayUpdateRule.block(440,446,446,false))
        assertFalse(PlayUpdateRule.block(446,446,449,true))
        assertFalse(PlayUpdateRule.block(440,0,446,true))
    }
}
