package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.firebase.FirebaseRepository
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════════
// Accountability partner screens. Opt-in, two people, and the person chooses every item that is shared.
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun FreedomPartnerScreen(state: AppState, onBack: () -> Unit) {
    FreedomGate(onBack = onBack) { fs ->
        val link = fs.partner
        if (link == null) PartnerSetup(state, fs, onBack) else PartnerHome(fs, link, onBack)
    }
}

// ── Plain-language explanations (shared by setup and the home screen) ────────

@Composable
private fun WhatIsShared() {
    FCard {
        PCardTitle("What your partner can see")
        PBullet("The name you choose to give them.")
        PBullet("Only if you switch them on: how many days you've been free (the date your streak began), the date of your last check-in, and a message when you slip or when the protection on your phone is switched off.")
        PBullet("The kind words and requests for support you send each other.")
        Text(
            "Never what you're working on, your urge log, your reasons, or anything else in Freedom. If you share your streak, your partner will see it start over after a slip.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun WhatTheServerKeeps() {
    FCard {
        PCardTitle("What HolySteps stores")
        Text(
            "That the two of you are paired, the items above that you switched on, and your messages. It doesn't store what you're working on. Ending the partnership deletes your shared items and messages, and deleting your account removes them too.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
        )
        Text(
            "Messages show up when either of you opens the app, or within about 15 minutes or more (later in battery saver) as a quiet notification that doesn't say what it's about. This isn't an emergency line. If you need someone now, call your trusted person, or call your local emergency number or a crisis line where you live.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun PBullet(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("•", color = PurpleText, fontSize = 14.sp, modifier = Modifier.width(14.dp))
        Text(text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) TextPrimary else TextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked && enabled, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = accentTrack(PurplePrimary))
        )
    }
}

/** Which struggle the shared numbers come from, when there's more than one (or none, to only support). */
@Composable
private fun StrugglePicker(fs: FreedomState, selectedId: String, onPick: (String) -> Unit) {
    if (fs.struggles.isEmpty()) return
    Text("Share numbers from", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fs.struggles.forEach { s -> ChoiceChip(s.displayName().replaceFirstChar { it.uppercase() }, s.id == selectedId) { onPick(s.id) } }
        ChoiceChip("Nothing, I only support", selectedId.isBlank()) { onPick("") }
    }
}

// ── Setup ────────────────────────────────────────────────────────────────────

@Composable
private fun PartnerSetup(state: AppState, fs: FreedomState, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(state.user.name.take(PARTNER_NAME_MAX)) }
    var struggleId by rememberSaveable { mutableStateOf(fs.active?.id ?: "") }
    var streak by rememberSaveable { mutableStateOf(false) }
    var checkIns by rememberSaveable { mutableStateOf(false) }
    var slips by rememberSaveable { mutableStateOf(false) }
    var protection by rememberSaveable { mutableStateOf(false) }
    val invited = remember { com.holysteps.app.data.InvitePrefill.take("PAIR") }   // opened from an invite link
    var joining by rememberSaveable { mutableStateOf(invited != null) }
    var code by rememberSaveable { mutableStateOf(invited ?: "") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val canShare = struggleId.isNotBlank()

    fun template() = PartnerLink(
        pairId = "", myName = name.trim().ifBlank { "Your partner" }.take(PARTNER_NAME_MAX), struggleId = struggleId,
        shareStreak = canShare && streak, shareCheckIns = canShare && checkIns, alertSlips = canShare && slips, alertProtection = canShare && protection
    )

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        FreedomTopBar("Accountability partner", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Two people who look out for each other. It's your choice, it's private between the two of you, and you decide exactly what is shared.",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
            WhatIsShared()
            FCard {
                PCardTitle("How you'll appear")
                FreedomField(name, { name = it.take(PARTNER_NAME_MAX) }, "Name your partner sees", "A first name or nickname")
                if (fs.struggles.isEmpty()) {
                    Text(
                        "You haven't set up Freedom, so you'll be a supporter: you can send and receive kind words, and nothing about you is shared. You can change that later.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp)
                    )
                } else {
                    StrugglePicker(fs, struggleId) { struggleId = it }
                }
            }
            if (fs.struggles.isNotEmpty()) {
                FCard {
                    PCardTitle("What to share (all off until you switch them on)")
                    ToggleRow("Days free", "They see how many days you've been free.", streak, canShare) { streak = it }
                    ToggleRow("Check-ins", "They see the date of your last check-in.", checkIns, canShare) { checkIns = it }
                    ToggleRow("Tell them when I slip", "Sends a kind, short message the moment you record a slip.", slips, canShare) { slips = it }
                    ToggleRow("Tell them if protection is switched off", "Sends a message if the protection on this phone is turned off.", protection, canShare) { protection = it }
                }
            }
            WhatTheServerKeeps()

            if (error.isNotBlank()) Text(error, color = Warning, fontSize = 13.sp, lineHeight = 18.sp)

            if (!joining) {
                Button(
                    enabled = !busy && name.isNotBlank(),
                    onClick = {
                        busy = true; error = ""
                        scope.launch {
                            val made = PartnerSync.invite(template())
                            if (made == null) error = when (PartnerSync.lastInviteProblem) {
                                PartnerSync.InviteProblem.NOT_SIGNED_IN -> "HolySteps is still connecting your account. Try again in a moment."
                                PartnerSync.InviteProblem.NOT_READY -> "Freedom is still opening. Try again in a moment."
                                PartnerSync.InviteProblem.ALREADY_PAIRED -> "You already have a partner or an open invitation."
                                PartnerSync.InviteProblem.OFFLINE -> "You're offline. Connect and try again."
                                PartnerSync.InviteProblem.REFUSED -> "The server didn't accept the invitation. Try again later."
                                PartnerSync.InviteProblem.FAILED -> "Couldn't create the invitation. Check your connection and try again."
                            }
                            busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                ) { Text(if (busy) "One moment…" else "Invite a partner", fontWeight = FontWeight.Bold, color = PremiumText) }
                OutlinedButton(
                    onClick = { joining = true; error = "" }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(25.dp)
                ) { Text("I have an invitation code", color = TextPrimary) }
            } else {
                FCard {
                    PCardTitle("Enter the code your partner gave you")
                    FreedomField(code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(40) }, "Code", "PAIR-ABC2345678-…")
                    com.holysteps.app.ui.components.ScanQrButton({ scanned -> code = scanned.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(40); error = "" })
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = !busy && code.length >= 8 && name.isNotBlank(),
                        onClick = {
                            busy = true; error = ""
                            scope.launch {
                                error = when (PartnerSync.accept(code, template())) {
                                    is FirebaseRepository.PartnerJoinResult.Joined -> ""
                                    FirebaseRepository.PartnerJoinResult.NotFound -> "That code wasn't found. Check it and try again."
                                    FirebaseRepository.PartnerJoinResult.Own -> "That's your own invitation. Send it to your partner instead."
                                    FirebaseRepository.PartnerJoinResult.Unavailable -> "That invitation isn't available any more. It may already have a partner, or it was ended."
                                    FirebaseRepository.PartnerJoinResult.Failed -> "Couldn't join. Check your connection and try again."
                                }
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(25.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                    ) { Text(if (busy) "Joining…" else "Join", fontWeight = FontWeight.Bold, color = PremiumText) }
                    TextButton(onClick = { joining = false; error = "" }) { Text("Back", color = TextMuted) }
                }
            }
            Spacer(Modifier.height(8.dp))
            PrivacyFooter()
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ── Home ─────────────────────────────────────────────────────────────────────

@Composable
private fun PartnerHome(fs: FreedomState, link: PartnerLink, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = LocalContentMode.current.isFaith
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val me = PartnerSync.uid()
    val live by remember(link.pairId) { PartnerSync.live(link.pairId) }.collectAsState(initial = PartnerLive())
    var status by remember { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf("") }
    var confirmEnd by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }

    // Everything on screen counts as read.
    val newest = live.messages.maxOfOrNull { it.createdAt } ?: 0L
    LaunchedEffect(newest) { if (newest > 0) PartnerSync.markSeen(newest) }

    val pair = live.pair
    val otherUid = pair?.memberUids?.firstOrNull { it != me }
    val theirs = otherUid?.let { live.shares[it] }
    val theirName = theirs?.displayName?.takeIf { it.isNotBlank() } ?: "Your partner"
    val waiting = pair != null && pair.memberUids.size < 2

    fun send(kind: PartnerKind, text: String, clearCustom: Boolean = false) {
        scope.launch {
            status = when (PartnerSync.send(kind, text)) {
                PartnerSync.Outcome.SENT -> { if (clearCustom) custom = ""; "Sent." }
                PartnerSync.Outcome.ALREADY_SENT -> "You've already sent one of these this hour. Try again a little later."
                PartnerSync.Outcome.FAILED -> "Couldn't send. Check your connection and try again."
            }
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        FreedomTopBar("Accountability partner", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                live.ended -> FCard {
                    PCardTitle("This partnership has ended")
                    Text("Your partner ended it, or it's no longer available. Nothing of yours is still shared.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { scope.launch { PartnerSync.leave() } },
                        shape = RoundedCornerShape(24.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                    ) { Text("Clear this", fontWeight = FontWeight.Bold, color = PremiumText) }
                }
                !live.loaded -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurpleText) }
                else -> {
                    if (waiting) {
                        FCard {
                            PCardTitle("Waiting for your partner to join")
                            Text(
                                "Send them this code. It works once, for one person.",
                                color = TextMuted, fontSize = 12.sp
                            )
                            if (link.inviteCode.isNotBlank()) {
                                Text(
                                    link.inviteCode, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                )
                                Button(
                                    onClick = {
                                        com.holysteps.app.ui.components.InviteShare.send(context, "Invite a partner", com.holysteps.app.i18n.tr(partnerInviteText(link.inviteCode)), link.inviteCode)
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                                ) { Text("Share the invitation", fontWeight = FontWeight.Bold, color = PremiumText) }
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { com.holysteps.app.ui.components.ShowQrButton(link.inviteCode, "Show QR code to scan") }
                            }
                        }
                    } else {
                        FCard {
                            Text(theirName, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            val start = theirs?.streakStart
                            val last = theirs?.lastCheckIn
                            if (start != null) {
                                val days = partnerStreakDays(start, now)
                                val (n, unit) = freedomCounterLabel((now - start).coerceAtLeast(0L))
                                Text("$n $unit", color = FreeGreen.readable(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                if (days == 0) Text("Just starting again. Encouragement matters most now.", color = TextMuted, fontSize = 12.sp)
                            }
                            if (last != null) {
                                val label = daysAgoLabel(last, todayString())
                                if (label != null) Text("Last check-in: $label", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                            if (start == null && last == null) {
                                Text(
                                    "$theirName hasn't chosen to share any progress. You can still encourage them.",
                                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
                                )
                            }
                            theirs?.takeIf { it.updatedAt > 0 }?.let {
                                Text("Updated ${agoLabel(it.updatedAt, now)}", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }

                    // ── Send ──
                    if (!waiting) FCard {
                        PCardTitle("Encourage $theirName")
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            partnerEncouragements(faith).forEach { t -> ChoiceChip(t, false) { send(PartnerKind.ENCOURAGE, t) } }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = custom, onValueChange = { custom = it.take(PARTNER_MESSAGE_MAX) },
                            label = { Text("Write your own", fontSize = 13.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                                focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.15f),
                                focusedLabelColor = PurpleLight, unfocusedLabelColor = TextMuted
                            )
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PSmallAction("Send") { if (custom.isNotBlank()) send(PartnerKind.ENCOURAGE, custom, clearCustom = true) }
                            PSmallAction("Check in on them") { send(PartnerKind.NUDGE, PARTNER_NUDGE_TEXT) }
                        }
                    }
                    if (!waiting) FCard {
                        PCardTitle("If you need support")
                        Text(if (faith) "Tell $theirName you're struggling, so they can pray for you or call." else "Tell $theirName you're struggling, so they can be there for you or call.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { send(PartnerKind.STRUGGLING, partnerStrugglingText(faith)) },
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HelpCoral, contentColor = Color.White)
                        ) { Text("I'm struggling right now", fontWeight = FontWeight.Bold) }
                    }
                    if (status.isNotBlank()) Text(status, color = if (status == "Sent.") FreeGreen.readable() else Warning, fontSize = 13.sp)

                    // ── Messages ──
                    if (live.messages.isNotEmpty()) FCard {
                        PCardTitle("Messages")
                        live.messages.take(15).forEach { m ->
                            val mine = m.fromUid == me
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Row {
                                    Text(if (mine) "You" else theirName, color = if (mine) PurpleText else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("  ·  ${agoLabel(m.createdAt, now)}", color = TextMuted, fontSize = 11.sp)
                                }
                                if (m.kindType != PartnerKind.ENCOURAGE) Text(m.kindType.label.uppercase(), color = HelpCoral, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(m.text, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                            }
                        }
                    }

                    // ── What I share ──
                    FCard {
                        PCardTitle("What I share")
                        FreedomField(link.myName, { v -> PartnerSync.updateLink { it.copy(myName = v.take(PARTNER_NAME_MAX)) } }, "Name your partner sees", "")
                        StrugglePicker(fs, link.struggleId) { id ->
                            PartnerSync.updateLink { it.copy(struggleId = id, shareStreak = it.shareStreak && id.isNotBlank(), shareCheckIns = it.shareCheckIns && id.isNotBlank(),
                                alertSlips = it.alertSlips && id.isNotBlank(), alertProtection = it.alertProtection && id.isNotBlank()) }
                        }
                        val canShare = link.struggleId.isNotBlank()
                        Spacer(Modifier.height(6.dp))
                        ToggleRow("Days free", "They see how many days you've been free.", link.shareStreak, canShare) { v -> PartnerSync.updateLink { it.copy(shareStreak = v) } }
                        ToggleRow("Check-ins", "They see the date of your last check-in.", link.shareCheckIns, canShare) { v -> PartnerSync.updateLink { it.copy(shareCheckIns = v) } }
                        ToggleRow("Tell them when I slip", "A kind, short message the moment you record a slip.", link.alertSlips, canShare) { v -> PartnerSync.updateLink { it.copy(alertSlips = v) } }
                        ToggleRow("Tell them if protection is switched off", "A message if the protection on this phone is turned off.", link.alertProtection, canShare) { v -> PartnerSync.updateLink { it.copy(alertProtection = v) } }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = NeutralOverlay(0.08f))
                        Text("What your partner sees right now", color = TextMuted, fontSize = 11.sp)
                        Text(partnerPreviewLines(fs, link, now).joinToString("\n"), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    WhatTheServerKeeps()

                    TextButton(onClick = { confirmEnd = true }, enabled = !ending, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(if (ending) "Ending…" else "End this partnership", color = Warning, fontWeight = FontWeight.SemiBold)
                    }
                    if (link.pending.isNotEmpty()) {
                        Text("A message is waiting for a connection and will be sent automatically.", color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PrivacyFooter()
            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false; ending = true
                    scope.launch {
                        val ok = PartnerSync.leave()
                        ending = false
                        if (!ok) status = "Couldn't reach the server to end it. Check your connection and try again."
                    }
                }) { Text("End it", color = Warning, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep it", color = TextMuted) } },
            title = { Text("End this partnership?", color = TextPrimary) },
            text = { Text("What you've shared and the messages you sent are deleted from the server, and your partner is told it has ended.", color = TextSecondary) },
            containerColor = SolidSurface
        )
    }
}

/** The same items [partnerShareFields] publishes, in words, so the person sees exactly what their partner sees. */
private fun partnerPreviewLines(fs: FreedomState, link: PartnerLink, nowMs: Long): List<String> {
    val fields = partnerShareFields(fs, link, nowMs)
    val lines = mutableListOf("Name: ${fields["displayName"]}")
    (fields["streakStart"] as? Long)?.let { start ->
        val (n, unit) = freedomCounterLabel((nowMs - start).coerceAtLeast(0L))
        lines += "$n $unit"
    }
    (fields["lastCheckIn"] as? String)?.let { lines += "Last check-in: ${daysAgoLabel(it, todayString()) ?: it}" }
    if (link.struggleId.isNotBlank() && link.alertSlips) lines += "A message when you slip"
    if (link.struggleId.isNotBlank() && link.alertProtection) lines += "A message if protection is switched off"
    return lines
}

@Composable
private fun PCardTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PSmallAction(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(PurplePrimary.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(label, color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}
