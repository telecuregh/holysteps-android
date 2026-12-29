package com.holysteps.app.ui.screens

import com.holysteps.app.audio.VoicePacks
import androidx.compose.ui.semantics.contentDescription
import com.holysteps.app.ui.premium.Text
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import com.holysteps.app.audio.narratorVoice

private val KidSky = Color(0xFF38BDF8)
private val KidSun = Color(0xFFFDE047)

/** Parents: add a child, set the PIN that locks kids mode, and open a child's space. */
@Composable
fun KidsProfilesScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    var adding by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<Kids.Profile?>(null) }
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(6.dp))
                Text("🧸 Kids profiles", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() })
                Text(
                    "A safe space for each child: bedtime Bible stories read aloud, short prayers, a verse for the week and gentle Bible stories. " +
                        "No chat, no posts, no distractions. Leaving kids mode needs your PIN.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.04f))
                    .clickable { pinDialog = true }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔒", fontSize = 20.sp); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (state.kidsPinSet) "Parent PIN is set" else "Set a parent PIN", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (state.kidsPinSet) "Tap to change it" else "Needed before a child can use kids mode", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        item { KidsStoriesReady(state) }
        items(state.kidsProfiles, key = { it.id }) { k ->
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(KidSky.copy(alpha = 0.10f)).clickable(enabled = state.kidsPinSet) { onNavigate("kids_mode/${k.id}") }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(KidSky.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) { androidx.compose.material3.Text(k.emoji, fontSize = 26.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(k.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Age ${k.age} · tap to open their space", color = TextMuted, fontSize = 12.sp)
                }
                Text("✕", color = TextMuted, fontSize = 16.sp, modifier = Modifier.clip(CircleShape).clickable { confirmRemove = k }.padding(8.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("Remove") })
            }
        }
        item {
            Button(onClick = { adding = true }, enabled = state.kidsProfiles.size < 8, modifier = Modifier.padding(20.dp).fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) { Text("+ Add a child", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
        }
    }
    if (adding) AddKidDialog(onAdd = { n, a, e -> viewModel.addKid(n, a, e); adding = false }, onDismiss = { adding = false })
    if (pinDialog) {
        val pinScope = rememberCoroutineScope()
        var pinChangeError by remember { mutableStateOf<String?>(null) }
        // "Forgot the PIN?": after the phone's screen lock, a new PIN without the old one.
        var unlocked by remember { mutableStateOf(false) }
        val pinCtx = androidx.compose.ui.platform.LocalContext.current
        val canForgot = Kids.offerForgotPin(state.kidsPinSet, remember { CycleLock.deviceSecure(pinCtx) })
        val unlock = rememberScreenLockPrompt(Kids.FORGOT_PROMPT_TITLE, Kids.FORGOT_PROMPT_SUBTITLE,
            onSuccess = { viewModel.kidsScreenLockConfirmed(); unlocked = true; pinChangeError = null },
            onFail = { msg -> pinChangeError = msg.ifBlank { null } })
        if (unlocked) SetPinDialog(askCurrent = false, error = pinChangeError, title = Kids.NEW_PIN_TITLE, body = Kids.NEW_PIN_BODY,
            onSave = { _, new -> pinScope.launch {
                val r = viewModel.resetKidsPinAfterScreenLock(new)
                if (r == Kids.PinChange.OK) { pinDialog = false; unlocked = false; pinChangeError = null } else pinChangeError = Kids.pinChangeMessage(r)
            } },
            onDismiss = { pinDialog = false; unlocked = false; pinChangeError = null })
        else SetPinDialog(askCurrent = state.kidsPinSet, error = pinChangeError,
            onSave = { current, new -> pinScope.launch {
                val r = viewModel.changeKidsPin(current, new)
                if (r == Kids.PinChange.OK) { pinDialog = false; pinChangeError = null } else pinChangeError = Kids.pinChangeMessage(r)
            } },
            onDismiss = { pinDialog = false; pinChangeError = null },
            onForgot = if (canForgot) unlock else null)
    }
    confirmRemove?.let { k ->
        AlertDialog(onDismissRequest = { confirmRemove = null }, containerColor = SolidSurface,
            title = { Text("Remove ${k.name}'s profile?", color = TextPrimary) },
            confirmButton = { TextButton(onClick = { viewModel.removeKid(k.id); confirmRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddKidDialog(onAdd: (String, Int, String) -> Unit, onDismiss: () -> Unit) {
    // Saveable: tapping an emoji closes the keyboard and can rebuild the dialog; what was typed must survive it.
    var name by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var age by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(6) }
    var emoji by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Kids.EMOJIS.first()) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Add a child", color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it.take(24) }, label = { Text("First name or nickname") }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                Text("Age: $age", color = TextSecondary)
                Slider(value = age.toFloat(), onValueChange = { age = it.toInt() }, valueRange = 2f..12f, steps = 9)
                // These are selectable profile pictures, not decorative symbols to strip in premium mode.
                FlowRow(modifier = Modifier.fillMaxWidth().selectableGroup(), maxItemsInEachRow = 5,
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Kids.EMOJIS.forEach { picture ->
                        val selected = picture == emoji
                        Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(CircleShape)
                            .background(if (selected) KidSky.copy(alpha = 0.3f) else Color.Transparent)
                            .then(if (selected) Modifier.border(2.dp, KidSky, CircleShape) else Modifier)
                            .selectable(selected, role = Role.RadioButton) { emoji = picture },
                            contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Text(picture, fontSize = 24.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, age, emoji) }, enabled = name.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PinDialog(title: String, onPin: (String) -> Unit, onDismiss: () -> Unit, error: String? = null, onForgot: (() -> Unit)? = null) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) }, label = { Text("4 digits") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                error?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                onForgot?.let { ForgotPinLink(it) }
            }
        },
        confirmButton = { TextButton(onClick = { onPin(pin) }, enabled = Kids.validPin(pin)) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Set the parent PIN, or change it: a change asks for the current PIN first. Wrong length or a wrong PIN says so. */
@Composable
private fun SetPinDialog(askCurrent: Boolean, error: String?, onSave: (String, String) -> Unit, onDismiss: () -> Unit,
                         onForgot: (() -> Unit)? = null, title: String? = null, body: String? = null, dismissLabel: String = "Cancel") {
    var current by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(title ?: if (askCurrent) "Change parent PIN" else "Set a parent PIN", color = TextPrimary) },
        text = {
            Column {
                body?.let { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 8.dp)) }
                if (askCurrent) {
                    OutlinedTextField(current, { current = it.filter(Char::isDigit).take(4) }, label = { Text("Current PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    onForgot?.let { ForgotPinLink(it) }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) }, label = { Text(if (askCurrent) "New PIN" else "4 digits") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                error?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
        },
        // Always tappable, so a short PIN gets told why instead of a grayed-out button.
        confirmButton = { TextButton(onClick = { onSave(current, pin) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

/** A child's own space. Back (or "Grown-ups") asks for the parent PIN. */
@Composable
fun KidsModeScreen(viewModel: AppViewModel, state: AppState, kidId: String, onNavigate: (String) -> Unit, onExit: () -> Unit) {
    val kid = state.kidsProfiles.firstOrNull { it.id == kidId }
    val scope = rememberCoroutineScope()
    var askPin by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var openStory by remember { mutableStateOf<Kids.Story?>(null) }
    BackHandler { askPin = true }
    val kidsCtx = androidx.compose.ui.platform.LocalContext.current
    if (kid == null) { LaunchedEffect(Unit) { com.holysteps.app.data.KidsMode.leave(kidsCtx); onExit() }; return }
    // A child's space sends nothing and streams nothing (KidsMode), until the parent's PIN closes it.
    LaunchedEffect(kidId) { com.holysteps.app.data.KidsMode.enter(kidsCtx, kidId) }
    val faith = state.user.contentMode.isFaith
    val verse = remember { Kids.verseOfWeek(System.currentTimeMillis() / 86_400_000L) }
    val voice = state.narratorVoice()
    val full = state.user.canUse(Feature.SANCTUARY_FULL)
    val bedtime by produceState<List<SanctuaryJourney>?>(null, faith, voice, full) {
        value = null
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SleepLibrary.list(SleepKind.KIDS, faith).filter { j ->
                (!j.premium || full) && VoicePacks.savedNarration(kidsCtx, voice, VoicePacks.journeyPackId(j.id))
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(headerBrush(Brush.verticalGradient(listOf(Color(0xFF0C4A6E), Color(0xFF1E1B4B))))), contentPadding = PaddingValues(bottom = 80.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Text(kid.emoji, fontSize = 40.sp) // the child's own picture stays, even in the quiet look
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Hi, ${kid.name}!", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                    Text(if (faith) "God loves you so much." else "You are loved.", color = if (PremiumDark) TextSecondary else KidSun, fontSize = 15.sp)
                }
                Text("Grown-ups 🔒", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { askPin = true }.padding(8.dp))
            }
        }
        if (faith) item {
            Column(Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBrush(androidx.compose.ui.graphics.SolidColor(KidSun))).padding(18.dp)) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                Text("⭐ VERSE OF THE WEEK", color = if (PremiumDark) TextMuted else Color(0xFF713F12), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(verse.text, color = if (PremiumDark) TextPrimary else Color(0xFF422006), fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
                Text(verse.ref, color = if (PremiumDark) TextMuted else Color(0xFF713F12), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }}
        }
        item { KidHeader("🌙 Bedtime stories") }
        if (bedtime?.isEmpty() == true) item {
            Text("Ask a grown-up to save a bedtime story on this phone.", color = TextSecondary,
                fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        items(bedtime.orEmpty().filter { !it.premium || full }, key = { it.id }) { j ->
            KidTile(j.title, j.minutesLabel, "🧸") { onNavigate("sanctuary/${j.id}") }
        }
        if (faith) {
            item { KidHeader("📖 Bible stories") }
            items(Kids.STORIES, key = { it.title }) { s -> KidTile(s.title, s.ref, s.emoji) { openStory = s } }
            item { KidHeader("🙏 Prayers") }
            items(Kids.prayersFor(kid.age), key = { it.title }) { p ->
                Column(Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (PremiumDark) BgSurface else Color.White.copy(alpha = 0.10f)).padding(14.dp)) {
                    Text(p.title, color = if (PremiumDark) TextSecondary else KidSun, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(p.text, color = TextPrimary, fontSize = 16.sp, lineHeight = 23.sp)
                }
            }
        }
    }

    openStory?.let { s ->
        AlertDialog(onDismissRequest = { openStory = null }, containerColor = sheetFill(Color(0xFF1E3A8A)),
            title = { Text("${s.emoji} ${s.title}", color = TextPrimary) },
            text = { Column { Text(s.summary, color = TextPrimary, fontSize = 18.sp, lineHeight = 26.sp); Text(s.ref, color = if (PremiumDark) TextMuted else KidSun, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) } },
            confirmButton = { TextButton(onClick = { openStory = null }) { Text("The end! 🌟", color = if (PremiumDark) TextPrimary else KidSun) } })
    }
    // "Forgot the PIN?": the phone's own screen lock opens kids mode, then the parent sets a new PIN (or keeps the old).
    val canForgot = Kids.offerForgotPin(state.kidsPinSet, remember { CycleLock.deviceSecure(kidsCtx) })
    var newPinAfterUnlock by remember { mutableStateOf(false) }
    var newPinError by remember { mutableStateOf<String?>(null) }
    val unlock = rememberScreenLockPrompt(Kids.FORGOT_PROMPT_TITLE, Kids.FORGOT_PROMPT_SUBTITLE,
        onSuccess = { viewModel.kidsScreenLockConfirmed(); askPin = false; pinError = null; newPinAfterUnlock = true },
        onFail = { msg -> pinError = msg.ifBlank { null } })
    if (askPin) PinDialog(title = "Parent PIN", error = pinError, onPin = { pin ->
        scope.launch { if (viewModel.checkKidsPin(pin)) { askPin = false; com.holysteps.app.data.KidsMode.leave(kidsCtx); onExit() } else pinError = "That PIN isn't right." }
    }, onDismiss = { askPin = false; pinError = null }, onForgot = if (canForgot) unlock else null)
    if (newPinAfterUnlock) {
        fun leave() { newPinAfterUnlock = false; newPinError = null; com.holysteps.app.data.KidsMode.leave(kidsCtx); onExit() }
        SetPinDialog(askCurrent = false, error = newPinError, title = Kids.NEW_PIN_TITLE, body = Kids.NEW_PIN_BODY,
            onSave = { _, new -> scope.launch {
                val r = viewModel.resetKidsPinAfterScreenLock(new)
                if (r == Kids.PinChange.OK) leave() else newPinError = Kids.pinChangeMessage(r)
            } },
            // Not now: kids mode still closes (the screen lock proved a parent); the old PIN stays.
            onDismiss = { leave() }, dismissLabel = "Not now")
    }
}

/** "Forgot the PIN? Unlock with this phone's screen lock." Shown only when the phone has a secure screen lock. */
@Composable
private fun ForgotPinLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
        modifier = Modifier.padding(top = 4.dp).defaultMinSize(minHeight = 48.dp)) {
        Text(Kids.FORGOT_PIN, color = PurpleText, fontSize = 13.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun KidHeader(text: String) {
    Text(text, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp).semantics { heading() })
}

@Composable
private fun KidTile(title: String, sub: String, emoji: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (PremiumDark) BgSurface else Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = if (PremiumDark) 0.06f else 0.15f), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.Text(emoji, fontSize = 30.sp); Spacer(Modifier.width(12.dp))
        Column { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(sub, color = TextMuted, fontSize = 13.sp) }
    }
}


/**
 * A child's space streams nothing (KidsMode), so the bedtime stories are saved on the phone here, on the grown-up side,
 * before a child opens their space. Each one is downloaded once and then plays offline.
 */
@Composable
private fun KidsStoriesReady(state: AppState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val faith = state.user.contentMode.isFaith
    val full = state.user.canUse(Feature.SANCTUARY_FULL)
    val stories = remember(faith, full) { SleepLibrary.list(SleepKind.KIDS, faith).filter { !it.premium || full } }
    val voice = state.narratorVoice()
    var busy by remember { mutableStateOf(false) }
    var ready by remember(voice, stories.size) { mutableStateOf(stories.count { VoicePacks.savedNarration(context, voice, VoicePacks.journeyPackId(it.id)) }) }
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.04f))
            .clickable(enabled = !busy && ready < stories.size) {
                busy = true
                scope.launch {
                    for (j in stories) runCatching { com.holysteps.app.audio.VoicePacks.ensure(context, voice, com.holysteps.app.audio.VoicePacks.journeyPackId(j.id)) }
                    ready = stories.count { VoicePacks.savedNarration(context, voice, VoicePacks.journeyPackId(it.id)) }
                    busy = false
                }
            }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⬇️", fontSize = 20.sp); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (busy) "Getting bedtime stories ready…" else "Get bedtime stories ready", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("$ready of ${stories.size} saved on this phone. Kids mode plays only saved stories and sends nothing.", color = TextMuted, fontSize = 12.sp)
        }
    }
}
