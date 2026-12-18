package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Consents
import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.LinkedUsage
import com.holysteps.app.data.LocalOnlyMigration
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.BgDark
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary

/**
 * One-time local-only notices, one at a time: the move from the old account, the anonymous usage counts notice (with
 * "Turn off"), and the Prayer Wall's first-post consent (B4). Each shows once.
 */
@Composable
fun LocalOnlyNotices() {
    val ctx = LocalContext.current
    var moved by remember { mutableStateOf(LocalOnlyMigration.noticeDue(ctx)) }
    var counts by remember { mutableStateOf(FeatureUse.noticeDue(ctx)) }
    val wall by Consents.wallAsk.collectAsState()
    val update by com.holysteps.app.data.AppConfig.askUpdate.collectAsState()
    val linkedDue by LinkedUsage.noticeDue.collectAsState()
    val m = moved
    val w = wall
    when {
        update -> AlertDialog(
            onDismissRequest = { com.holysteps.app.data.AppConfig.askUpdate.value = false },
            title = { Text(com.holysteps.app.data.AppConfig.UPDATE_TITLE) },
            text = { Text(com.holysteps.app.data.AppConfig.UPDATE_BODY) },
            confirmButton = { TextButton(onClick = {
                com.holysteps.app.data.AppConfig.askUpdate.value = false
                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://play.google.com/store/apps/details?id=" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text("Update") } },
            dismissButton = { TextButton(onClick = { com.holysteps.app.data.AppConfig.askUpdate.value = false }) { Text(Consents.NOT_NOW) } },
        )
        w != null -> ConsentDialog(Consents.WALL_TITLE, Consents.WALL_BODY, Consents.WALL_YES, Consents.NOT_NOW,
            onYes = { Consents.set(ctx, Consents.WALL, true); Consents.wallAsk.value = null; w() },
            onNo = { Consents.wallAsk.value = null })
        m != null -> AlertDialog(
            onDismissRequest = { LocalOnlyMigration.noticeShown(ctx); moved = null },
            title = { Text("Your data stays on this phone") },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { LocalOnlyMigration.noticeShown(ctx); moved = null }) { Text("OK") } },
        )
        !counts && linkedDue -> AlertDialog(
            // Linked usage details: asked once, only while the server allows it. Closing it means No thanks.
            onDismissRequest = { LinkedUsage.decline(ctx) },
            title = { Text(LinkedUsageText.TITLE) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(LinkedUsageText.QUESTION, fontWeight = FontWeight.SemiBold)
                Text(LinkedUsageText.notice(LinkedUsage.keepDays()))
            } },
            confirmButton = { TextButton(onClick = { LinkedUsage.accept(ctx) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { LinkedUsage.decline(ctx) }) { Text(LinkedUsageText.NO) } },
        )
        counts -> AlertDialog(
            onDismissRequest = { FeatureUse.noticeShown(ctx); counts = false },
            text = { Text(FeatureUse.NOTICE) },
            confirmButton = { TextButton(onClick = { FeatureUse.noticeShown(ctx); counts = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { FeatureUse.setOn(ctx, false); FeatureUse.noticeShown(ctx); counts = false }) { Text(FeatureUse.NOTICE_OFF) } },
        )
    }
}

/** One purpose, equal-weight buttons, nothing pre-ticked; closing it means No (CONSENT-TEXTS rules). */
@Composable
fun ConsentDialog(title: String, body: String, yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(body, fontSize = 15.sp) } },
        confirmButton = { OutlinedButton(onClick = onYes) { Text(yes) } },
        dismissButton = { OutlinedButton(onClick = onNo) { Text(no) } },
    )
}

/**
 * B1 at first use of a wellness area: shown over the area's screen until the person answers. "Not now" leaves the area.
 * [teen]: the teen variant.
 */
@Composable
fun AreaConsentGate(route: String?, teen: Boolean, onLeave: () -> Unit) {
    val ctx = LocalContext.current
    val area = Consents.areaForRoute(route) ?: return
    var answered by remember(area.id) { mutableStateOf(Consents.allowed(ctx, Consents.areaKey(area.id))) }
    if (answered) return
    ConsentDialog(Consents.title(area, teen), Consents.body(area, teen), Consents.yes(area, teen), Consents.NOT_NOW,
        onYes = { Consents.set(ctx, Consents.areaKey(area.id), true); answered = true },
        onNo = { onLeave() })
}

/** B2: Faith mode asks once; "Use Wellness mode instead" switches the app's mode. */
@Composable
fun FaithConsentGate(faith: Boolean, onWellness: () -> Unit) {
    val ctx = LocalContext.current
    var decided by remember { mutableStateOf(Consents.get(ctx, Consents.FAITH) != null) }
    if (!faith || decided) return
    ConsentDialog(Consents.FAITH_TITLE, Consents.FAITH_BODY, Consents.FAITH_YES, Consents.FAITH_NO,
        onYes = { Consents.set(ctx, Consents.FAITH, true); decided = true },
        onNo = { Consents.set(ctx, Consents.FAITH, false); decided = true; onWellness() })
}

/**
 * Profile → Privacy (IN-APP-STRINGS 7, B6, U2, L1): the header, the consents with their switches, usage counts and
 * the app lock.
 */
@Composable
fun LocalPrivacyScreen(teen: Boolean, faith: Boolean, onSetWellness: () -> Unit, onOpenLock: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var askDelete by remember { mutableStateOf<Consents.Area?>(null) }
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(36.dp))
        TextButton(onClick = onBack) { Text("Back") }
        Text("Privacy", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Your logs are on this phone, encrypted with keys that stay here, and our servers don't keep them. HolySteps makes an anonymous account for this phone that holds only your plans, the codes you redeem and a few settings. Group messages are end-to-end encrypted; Prayer Wall posts are public.", color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Text(Consents.SCREEN_TITLE, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(Consents.SCREEN_INTRO, color = TextMuted, fontSize = 12.sp)
        @Suppress("UNUSED_EXPRESSION") refresh
        for (a in Consents.AREAS) {
            val rec = Consents.get(ctx, Consents.areaKey(a.id))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, color = TextPrimary, fontSize = 14.sp)
                    if (rec?.on == true) Text("Allowed ${rec.day}", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = rec?.on == true, onCheckedChange = { on ->
                    Consents.set(ctx, Consents.areaKey(a.id), on); refresh++
                    if (!on) askDelete = a
                })
            }
        }
        if (!teen) {
            val f = Consents.get(ctx, Consents.FAITH)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Faith mode", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(checked = faith && f?.on == true, onCheckedChange = { on ->
                    Consents.set(ctx, Consents.FAITH, on); refresh++
                    if (!on) onSetWellness()
                })
            }
            val wl = Consents.get(ctx, Consents.WALL)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Prayer Wall posts", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(checked = wl?.on == true, onCheckedChange = { on -> Consents.set(ctx, Consents.WALL, on); refresh++ })
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(com.holysteps.app.data.AiDisclosure.NEUTRAL, color = TextMuted, fontSize = 12.sp)
        if (!teen && !com.holysteps.app.data.KidsMode.active) {
            // My authorizations: the signed AI Chat authorization (A5a v3), revocable here.
            val day = com.holysteps.app.data.AiAuthorization.signedDay(ctx, com.holysteps.app.data.AiAuthorization.CHAT)
            val inForce = com.holysteps.app.data.AiAuthorization.allowed(ctx, com.holysteps.app.data.AiAuthorization.CHAT)
            Text("My authorizations", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AI Chat", color = TextPrimary, fontSize = 14.sp)
                    Text(if (inForce && day != null) "Signed $day, ends ${com.holysteps.app.data.AiAuthorization.expiryOf(day)}" else "Not signed", color = TextMuted, fontSize = 11.sp)
                }
                if (inForce) TextButton(onClick = { com.holysteps.app.data.AiAuthorization.revoke(ctx, com.holysteps.app.data.AiAuthorization.CHAT); refresh++ }) { Text("Revoke") }
            }
        }
        Text("Usage counts", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (teen || com.holysteps.app.data.KidsMode.active) Text("Not sent in Teen Mode or Kids Profiles.", color = TextMuted, fontSize = 12.sp)
        else {
            val on = FeatureUse.isOn(ctx)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (on) "On. Anonymous daily totals of which features are opened. No ID, nothing you log." else "Off. Nothing is sent.",
                    color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Switch(checked = on, onCheckedChange = { FeatureUse.setOn(ctx, it); refresh++ })
            }
        }
        val linkedShown by LinkedUsage.switchShown.collectAsState()
        val linkedOn by LinkedUsage.on.collectAsState()
        if (!teen && !com.holysteps.app.data.KidsMode.active && linkedShown) {
            val countsOn = FeatureUse.isOn(ctx)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LinkedUsageText.SWITCH, color = TextPrimary, fontSize = 14.sp)
                    Text(if (!countsOn) LinkedUsageText.NEEDS_COUNTS else if (linkedOn) LinkedUsageText.ON else LinkedUsageText.OFF, color = TextMuted, fontSize = 12.sp)
                }
                Switch(checked = linkedOn, enabled = countsOn, onCheckedChange = { want -> if (want) LinkedUsage.askAgain(ctx) else LinkedUsage.switchOff(ctx); refresh++ })
            }
        }
        if (!teen && !com.holysteps.app.data.KidsMode.active && linkedShown && linkedOn) LinkedNameField()
        Spacer(Modifier.height(6.dp))
        Text("Lock HolySteps", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(if (com.holysteps.app.data.AppLock.enabled(ctx)) "On." else "Off. Anyone who can unlock this phone can open HolySteps.", color = TextMuted, fontSize = 12.sp)
        Button(onClick = onOpenLock) { Text("Lock settings") }
    }
    askDelete?.let { a ->
        AlertDialog(onDismissRequest = { askDelete = null }, text = { Text(Consents.DELETE_ASK) },
            confirmButton = { if (a.id == "cycle") TextButton(onClick = { Consents.deleteAreaData(ctx, a.id); askDelete = null }) { Text(Consents.DELETE) } },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text(Consents.KEEP) } })
    }
}


/** Settings → About → Imprint (Impressum, DDG § 5): placeholders the owner fills in are marked {LIKE THIS}. */
@Composable
fun ImprintScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Spacer(Modifier.height(36.dp))
        TextButton(onClick = onBack) { Text("Back") }
        Text(ImprintText.TITLE, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        for (l in ImprintText.LINES) Text(l, color = TextPrimary, fontSize = 14.sp)
    }
}

object ImprintText {
    const val TITLE = "Imprint"
    val LINES = listOf(
        "AMDAN HOLDINGS LLC",
        "{ADDRESS}",
        "Springfield, MA {ZIP}",
        "United States",
        "Represented by: Samuel Amoah Danquah",
        "Email: support@holysteps.org",
        "Responsible for content: Samuel Amoah Danquah, address above",
    )
}

/** The words for linked usage details (the web app's linkedStrings.ts, worded for the phone). Faith-neutral: it shows in Wellness mode too. */
object LinkedUsageText {
    const val TITLE = "Help us improve HolySteps"
    const val QUESTION = "Is it OK if HolySteps sends more detailed usage?"
    const val NO = "No thanks"
    const val SWITCH = "Screens and features I use"
    const val ON = "On. Which screens and features you open, and when, tied to a random ID (not your name or device). Nothing you write or log."
    const val OFF = "Off. Only the anonymous daily counts above, if they're on."
    const val NEEDS_COUNTS = "Turn on usage counts first."
    const val SUPPORT_ID = "Support ID"
    const val SUPPORT_ID_SUB = "Share it with support so we can see what went wrong. It's random and isn't your name or device."
    const val NAME_LABEL = "Name for support (optional)"
    const val NAME_HELP = "Only you choose this. It is kept with your random Support ID so we can help you, until you delete it or turn this off."
    const val NAME_ERROR = "Use 2 to 24 letters, numbers or spaces (. _ - ' are fine). No emails, links or long numbers."
    const val NAME_SAVED = "Saved."
    const val NAME_CLEARED = "Name cleared."
    const val NAME_FAILED = "Couldn't save it. Check your connection and try again."
    const val SAVE = "Save"
    const val CLEAR = "Clear"
    const val COPIED = "Copied. Paste it in your message to support."
    /** [days] is how long the server keeps events (90 unless the owner sets less). */
    fun notice(days: Int) = "To make the app experience better (fixing problems and deciding what to build next), HolySteps can send which screens and features you open, when, and any errors, tied to a random ID made on this phone. It never includes anything you write or log (no journal entries, health values, places or email). If you choose to add a name for support, it is kept with the ID too. We keep it $days days, then only daily totals. You can turn it off anytime in Profile → Privacy, and Delete my account deletes it."
}

/** The optional "Name for support" under the linked switch: typed by the person, checked on the phone with the server's rules. */
@Composable
private fun LinkedNameField() {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val saved by LinkedUsage.name.collectAsState()
    var text by remember(saved) { mutableStateOf(saved.orEmpty()) }
    var msg by remember { mutableStateOf<String?>(null) }
    var bad by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.material3.OutlinedTextField(text, { text = it.take(40); msg = null; bad = false }, label = { Text(LinkedUsageText.NAME_LABEL) },
            singleLine = true, isError = bad, supportingText = { Text(if (bad) LinkedUsageText.NAME_ERROR else msg ?: LinkedUsageText.NAME_HELP) }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch {
                when (LinkedUsage.saveName(ctx, text)) {
                    LinkedUsage.NameResult.SAVED -> { bad = false; msg = LinkedUsageText.NAME_SAVED }
                    LinkedUsage.NameResult.CLEARED -> { bad = false; msg = LinkedUsageText.NAME_CLEARED }
                    LinkedUsage.NameResult.INVALID -> bad = true
                    LinkedUsage.NameResult.UNAVAILABLE -> { bad = false; msg = LinkedUsageText.NAME_FAILED }
                }
            } }) { Text(LinkedUsageText.SAVE) }
            OutlinedButton(onClick = { scope.launch { text = ""; LinkedUsage.saveName(ctx, ""); bad = false; msg = LinkedUsageText.NAME_CLEARED } }, enabled = saved != null || text.isNotEmpty()) { Text(LinkedUsageText.CLEAR) }
        }
    }
}
