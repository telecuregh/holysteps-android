package com.holysteps.app.logic

import com.holysteps.app.data.PlayUpdateRule
import org.junit.Assert.*
import org.junit.Test

class PlayUpdateRuleTest {
    @Test fun onlyOneFailurePerAttempt() {
        val flow = com.holysteps.app.data.PlayUpdateFeedback()
        assertFalse(flow.failure())
        flow.begin()
        assertTrue(flow.failure())
        assertFalse(flow.failure())
        flow.begin()
        assertTrue(flow.failure())
    }

    @Test fun voluntaryCancelDoesNotLookLikeAnError() {
        val flow = com.holysteps.app.data.PlayUpdateFeedback()
        flow.begin()
        flow.cancel()
        assertFalse(flow.failure())
    }

    @Test fun onlyWhenInstallable() {
        assertTrue(PlayUpdateRule.block(440,446,446,true))
        assertFalse(PlayUpdateRule.block(440,446,445,true))
        assertFalse(PlayUpdateRule.block(440,446,446,false))
        assertFalse(PlayUpdateRule.block(446,446,449,true))
        assertFalse(PlayUpdateRule.block(440,0,446,true))
    }
}
