package com.holysteps.app.qa2

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2: Rewards offered "3 Faith Chat questions" for 150 points to everyone without unlimited chat, including a
 * teen (Teen Mode has no AI chat, TEEN-CONTRACT 3.1) and someone with smart features turned off. The points were spent
 * on questions that could never be asked.
 */
class RewardsChatQuestionsTest {
    private fun src(path: String): String = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @Test fun theOfferIsGoneNowThatChatComesWithAPlan() {
        // Owner, Dec 15: chat is for paid plans only, which already have unlimited questions, so points never buy chat.
        val ui = src("ui/screens/RewardsScreen.kt")
        assertTrue(!ui.contains("redeemForChatQuestions"))
    }

    @Test fun pointsAreNeverSpentOnChatThatCantBeUsed() {
        val vm = src("data/AppViewModel.kt")
        val f = vm.substringAfter("fun redeemForChatQuestions(").substringBefore("dataStore.edit")
        assertTrue(f.contains("if (TeenMode.isTeen || !_state.value.aiFeaturesOn || !_state.value.user.canUse(Feature.AI_UNLIMITED)) return false"))
        // The guard comes before any point is taken.
        assertTrue(f.indexOf("TeenMode.isTeen") < f.indexOf("rewardPoints < cost"))
    }
}
