package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/**
 * What Firestore actually stores when the app writes one of its data classes with set(): every public getter becomes a
 * field, including computed properties. The security rules accept only listed fields, so a stray computed property
 * makes the whole write fail. These lists must stay equal to the hasOnly lists in firestore.rules.
 */
class FirestoreShapeTest {
    @Suppress("UNCHECKED_CAST")
    private fun fields(o: Any): Set<String> =
        (com.google.firebase.firestore.util.CustomClassMapper.convertToPlainJavaTypes(o) as Map<String, Any?>).keys

    @Test fun leagueMember() = assertEquals(setOf("displayName", "steps", "workouts", "joinedAt"), fields(LeagueMemberDoc()))
    @Test fun faithLeagueWeeklyStat() = assertEquals(setOf("displayName", "serviceActs", "prayerCount", "devotionalCount", "verseCount", "shared"), fields(FaithLeagueWeeklyStatDoc()))
    @Test fun habitCircle() = assertEquals(setOf("name", "templateId", "habit", "emoji", "proof", "days", "startDate", "memberUids", "inviteCode", "ownerUid", "createdAt"), fields(HabitCircleDoc()))
    @Test fun habitMember() = assertEquals(setOf("displayName", "joinedAt", "figure"), fields(HabitMemberDoc()))
    @Test fun habitCheckin() = assertEquals(setOf("uid", "name", "date", "verified", "note", "createdAt"), fields(HabitCheckinDoc()))
    @Test fun habitCheer() = assertEquals(setOf("fromUid", "fromName", "toUid", "emoji", "date", "createdAt"), fields(HabitCheerDoc()))
    @Test fun testimony() = assertEquals(setOf("authorKey", "authorName", "anonymous", "type", "text", "createdAt", "prayingCount", "commentCount",
        "lastCommentId", "reportCount", "flagged", "answered", "answeredNote"), fields(TestimonyPostDoc()))
    @Test fun testimonyComment() = assertEquals(setOf("authorKey", "authorName", "anonymous", "text", "createdAt", "flagged"), fields(TestimonyCommentDoc()))
    // Read shape: named posts have authorUid/authorName, anonymous ones only pseudonym. Writes use explicit maps
    // (FirebaseRepository.createPost / createAnonymousPost) with exactly the keys firestore.rules allows.
    @Test fun cyclePost() = assertEquals(setOf("authorUid", "authorName", "pseudonym", "text", "createdAt", "flagged", "hidden"), fields(CycleCirclePostDoc()))
    @Test fun inviteCode() = assertEquals(setOf("type", "targetId", "createdBy", "createdAt"), fields(InviteCodeDoc()))
    @Test fun partnerLink() = assertEquals(setOf("ownerUid", "ownerName", "partnerUid", "partnerName", "status", "inviteCode", "createdAt", "updatedAt"), fields(PartnerLinkDoc()))
    @Test fun partnerTip() = assertEquals(setOf("tipText", "cyclePhaseLabel", "generatedAt", "sharePredictions", "daysToPeriod", "fertileLevel", "pregnancyWeek"), fields(PartnerDailyTipDoc()))
    @Test fun duel() = assertEquals(setOf("player1Uid", "player1Name", "player2Uid", "player2Name", "status", "currentRound", "player1Score", "player2Score",
        "winnerUid", "createdAt", "endedBy", "mode", "rounds"), fields(DuelDoc()))
    @Test fun duelRound() = assertEquals(setOf("verseId", "blankedWords", "player1AnswerMs", "player1Correct", "player2AnswerMs", "player2Correct",
        "kind", "prompt", "options"), fields(DuelRoundDoc()))
}
