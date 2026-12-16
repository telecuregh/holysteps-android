package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Feature
import com.holysteps.app.data.canUse
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.ChatMessage
import com.holysteps.app.data.LOCAL_NOTE_PREFIX
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.LocalContentMode
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.OfflineBanner
import com.holysteps.app.ui.theme.*

@Composable
fun AiChatScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}, onBack: (() -> Unit)? = null) {
    if (!state.aiFeaturesOn) { AiTurnedOff(state.user.contentMode.isFaith, onTurnOn = { viewModel.setAiFeatures(true) }); return }
    // Teen Mode, a child's space, or the free app (chat comes with a plan): nothing is sent, and the screen says why,
    // with the usual upgrade prompt for the free app (AiAvailability).
    val aiBlock = com.holysteps.app.data.AiAvailability.block(com.holysteps.app.data.TeenMode.isTeen, com.holysteps.app.data.KidsMode.active,
        state.user.canUse(Feature.AI_UNLIMITED))
    aiBlock?.let { b -> AiBlocked(b, onPlans = { viewModel.showPaywall(com.holysteps.app.data.PaywallReason.AI_CHAT_LIMIT) }); return }
    // 18+ only: the birth year is asked once (one given in Profile or before a stake is reused).
    val aiYear = remember(state.user.birthYear) { viewModel.aiBirthYear() }
    if (aiYear == 0) { AiAgeQuestion(onSave = { viewModel.setAiBirthYear(it) }); return }
    if (!com.holysteps.app.data.AiAge.adult(aiYear)) { AiUnder18(); return }
    // The signed authorization (IN-APP-STRINGS A5a auth.ai.chat.v3) before anything is sent; asked again after a year.
    val authCtx = androidx.compose.ui.platform.LocalContext.current
    var authorized by remember { mutableStateOf(com.holysteps.app.data.AiAuthorization.allowed(authCtx, com.holysteps.app.data.AiAuthorization.CHAT)) }
    if (!authorized) { AiAuthorizationSheet(com.holysteps.app.data.AiAuthorization.CHAT, onSigned = { authorized = true }, onNotNow = { onBack?.invoke() ?: onNavigate("home") }); return }
    // No memory between chats (teen legal package §4.2; the 2027 companion-chatbot laws): each time chat opens it starts
    // empty. Going to a verse and back keeps this chat (the flag survives in the back stack); nothing is saved.
    var started by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!started) { started = true; if (!state.chatLoading) viewModel.clearChatHistory() } }
    val listState = rememberLazyListState()
    // What is being typed survives turning the phone, a theme change or the app being closed in the background.
    var inputText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val faith = state.user.contentMode.isFaith

    // Auto-scroll to bottom when new message arrives
    LaunchedEffect(state.chatHistory.size) {
        if (state.chatHistory.isNotEmpty()) {
            listState.animateScrollToItem(state.chatHistory.size - 1)
        }
    }

    // The real paywall (with live Google Play plans/prices) is rendered globally by
    // Navigation.kt whenever state.showPaywall is true — nothing to show locally here.

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            // Edge-to-edge: lift the input above the keyboard so you can see what you type.
            .imePadding()
    ) {
        // While the keyboard is up the header shrinks to its title, so the conversation keeps room.
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        val typing = WindowInsets.isImeVisible
        // Header and conversation share what's left AFTER the input bar: a Column measures its unweighted children
        // first, so the input bar below always gets its full height. (Build 411: with the keyboard up the bar was
        // measured last and squeezed below one line; the text field then scrolled its typed line out of view, so the
        // placeholder vanished but nothing typed showed.)
        Column(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush(Brush.verticalGradient(listOf(Deep(0xFF1E0A3C), BgDark))))
                .padding(top = if (typing) 12.dp else if (onBack != null) 4.dp else 48.dp, start = 20.dp, end = 20.dp, bottom = if (typing) 8.dp else 16.dp)
        ) {
            if (typing) Text(if (faith) "✝️ Faith Chat" else "💬 Coach Chat", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            else Column {
                onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it) }
                Text(if (faith) "✝️ Faith Chat" else "💬 Coach Chat", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text("Ask Anything", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (faith) "Unlimited faith guidance" else "Unlimited coaching",
                    color = if (state.user.canUse(Feature.AI_UNLIMITED)) GreenPrimary else TextMuted,
                    fontSize = 12.sp
                )
                com.holysteps.app.ui.components.AiNotAPersonLabel(Modifier.padding(top = 4.dp, bottom = 2.dp))
                Text(
                    "Answers are generated and can be wrong. " + (if (faith) "Weigh them against Scripture and wise people you trust." else "Check anything important with someone qualified."),
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp
                )
            }
        }

        if (state.isOffline) {
            OfflineBanner(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                text = "You're offline — chat needs a connection, but nothing you type is lost."
            )
        }

        // Empty state
        if (state.chatHistory.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (faith) "🙏" else "💬", fontSize = 48.sp)
                Spacer(Modifier.height(16.dp))
                Text(if (faith) "Ask me about faith, prayer,\nscripture, or spiritual growth."
                    else "Ask me about fitness, sleep, stress,\nhabits, or building a healthier routine.",
                    color = TextMuted, fontSize = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 24.sp)
                Spacer(Modifier.height(24.dp))
                // Quick prompt chips
                val gender = state.user.gender
                val prompts = if (faith) quickPrompts(gender) else wellnessQuickPrompts(gender)
                prompts.forEach { prompt ->
                    QuickPromptChip(text = prompt) {
                        viewModel.sendChatMessage(prompt)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        } else {
            // Chat list
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(state.chatHistory, key = { _, m -> m.id }) { i, msg ->
                    Column {
                        // Crisis words: the local crisis card (no AI), shown before any reply.
                        if (msg.id.startsWith(com.holysteps.app.data.CrisisWords.CHAT_NOTE_ID_PREFIX))
                            com.holysteps.app.ui.components.CrisisCard(onSafetyPlan = { onNavigate(com.holysteps.app.data.CrisisWords.SAFETY_PLAN_ROUTE) })
                        else ChatBubble(msg = msg, onNavigate = onNavigate)
                        // Anything the AI wrote can be reported right here (Google Play's AI-generated content policy).
                        if (msg.role != "user" && !msg.id.startsWith(LOCAL_NOTE_PREFIX) && msg.content.isNotBlank()) {
                            val question = state.chatHistory.subList(0, i).lastOrNull { it.role == "user" }?.content.orEmpty()
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
                            Row(Modifier.padding(start = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    clip.setText(androidx.compose.ui.text.AnnotatedString(com.holysteps.app.ui.ChatMarkdown.plain(msg.content)))
                                    android.widget.Toast.makeText(ctx, com.holysteps.app.i18n.tr("Answer copied"), android.widget.Toast.LENGTH_SHORT).show()
                                }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("📋 Copy", color = TextMuted, fontSize = 13.sp) }
                                TextButton(onClick = {
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, com.holysteps.app.ui.ChatMarkdown.plain(msg.content))
                                    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, com.holysteps.app.i18n.tr("Share answer"))) }
                                }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("↗ Share", color = TextMuted, fontSize = 13.sp) }
                            }
                            com.holysteps.app.ui.components.AiReportLink(viewModel, msg.content, question, Modifier.padding(start = 34.dp))
                        }
                    }
                }
                if (state.chatLoading) {
                    item {
                        TypingIndicator()
                    }
                }
            }
        }

        }
        Text(
            "This can make mistakes and isn't medical advice. In an emergency, call your local emergency number.",
            color = TextSubtle, fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().background(BgSurface).padding(start = 16.dp, end = 16.dp, top = 6.dp)
        )
        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .focusRequester(focusRequester),
                placeholder = { Text(if (faith) "Ask about faith, prayer..." else "Ask about fitness, sleep, stress...", color = TextMuted, fontSize = 13.sp) },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PurplePrimary,
                    unfocusedBorderColor = NeutralOverlay(0.1f),
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = PurpleLight,
                    focusedContainerColor = BgSurface,
                    unfocusedContainerColor = BgSurface
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (inputText.isNotBlank() && !state.chatLoading) {
                        viewModel.sendChatMessage(inputText.trim())
                        inputText = ""
                    }
                }),
                maxLines = 4,
                // The typed text's color is set on the style itself, so no inherited style or theme can hide it.
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 20.sp, color = TextPrimary)
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank() && !state.chatLoading) {
                        viewModel.sendChatMessage(inputText.trim())
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (inputText.isNotBlank()) PurplePrimary else Color(0xFF2D1B69),
                        CircleShape
                    )
                    .clip(CircleShape),
                enabled = inputText.isNotBlank() && !state.chatLoading
            ) {
                Icon(Icons.Default.Send, contentDescription = com.holysteps.app.i18n.tr("Send"), tint = Color.White)
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage, onNavigate: (String) -> Unit = {}) {
    val isUser = msg.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(PurplePrimary.copy(alpha = 0.2f), CircleShape)
                    .border(1.dp, PurplePrimary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(if (LocalContentMode.current.isFaith) "✝️" else "💬", fontSize = 14.sp)
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = if (isUser) 18.dp else 4.dp,
                        topEnd = if (isUser) 4.dp else 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    )
                )
                .background(
                    if (isUser) PurplePrimary.copy(alpha = 0.85f)
                    else BgSurface
                )
                .border(
                    1.dp,
                    if (isUser) Color.Transparent else NeutralOverlay(0.08f),
                    RoundedCornerShape(
                        topStart = if (isUser) 18.dp else 4.dp,
                        topEnd = if (isUser) 4.dp else 18.dp,
                        bottomStart = 18.dp, bottomEnd = 18.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                androidx.compose.material3.Text(
                    // AI answers come in light Markdown: show **bold** as bold instead of asterisks.
                    if (isUser) androidx.compose.ui.text.AnnotatedString(msg.content) else remember(msg.content) { com.holysteps.app.ui.ChatMarkdown.render(msg.content) },
                    color = if (isUser) Color.White else TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 22.sp
                )
                // Scripture the answer mentions, so the real text is one tap away.
                if (!isUser && LocalContentMode.current.isFaith) {
                    val refs = remember(msg.content) { com.holysteps.app.data.Experts.references(msg.content) }
                    refs.forEach { l ->
                        Text("📖 Read ${l.book} ${l.ch}", color = PurplePrimary, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp).clickable { onNavigate("bible?book=${android.net.Uri.encode(l.book)}&ch=${l.ch}") })
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(PurplePrimary.copy(alpha = 0.2f), CircleShape)
                .border(1.dp, PurplePrimary.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(if (LocalContentMode.current.isFaith) "✝️" else "💬", fontSize = 14.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .background(BgSurface)
                .border(1.dp, NeutralOverlay(0.08f),
                    RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = PurpleText,
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun QuickPromptChip(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = BgSurface,
        border = ButtonDefaults.outlinedButtonBorder
    ) {
        Text(text, color = PurpleText, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

private fun quickPrompts(gender: UserGender): List<String> = when (gender) {
    UserGender.FEMALE -> listOf(
        "How can I deepen my prayer life?",
        "What does the Bible say about strength for women?",
        "I'm feeling overwhelmed — help me find peace in scripture"
    )
    UserGender.MALE -> listOf(
        "How can I be a man of God?",
        "What does the Bible say about purpose and strength?",
        "I'm struggling with discipline — what does scripture say?"
    )
    UserGender.UNSET -> listOf(
        "How can I deepen my prayer life?",
        "What does the Bible say about strength?",
        "Help me find peace in scripture"
    )
}

private fun wellnessQuickPrompts(gender: UserGender): List<String> = when (gender) {
    UserGender.FEMALE -> listOf(
        "How can I build a walking routine I will keep?",
        "What helps me sleep better when I feel stressed?",
        "I'm feeling overwhelmed. Help me reset today"
    )
    UserGender.MALE -> listOf(
        "How can I build strength without burning out?",
        "What helps me stay disciplined with workouts?",
        "I'm feeling stressed. Help me reset today"
    )
    UserGender.UNSET -> listOf(
        "How can I build a walking routine I will keep?",
        "What helps me sleep better when I feel stressed?",
        "Help me reset and feel calm today"
    )
}

/** Chat with AI turned off in Profile: say so, and offer to turn it back on. */
@Composable
private fun AiTurnedOff(faith: Boolean, onTurnOn: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Chat is turned off", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            (if (faith) "Faith Chat" else "Coach Chat") + " is generated, so it's off while smart features are off. Nothing you write is sent to the service.",
            color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onTurnOn) { Text("Turn smart features on") }
    }
}

/** Chat can't run here now (AiAvailability): why, and that nothing is sent. */
@Composable
private fun AiBlocked(block: com.holysteps.app.data.AiAvailability.Block, onPlans: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(com.holysteps.app.data.AiAvailability.title(block), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(com.holysteps.app.data.AiAvailability.message(block), color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        if (block == com.holysteps.app.data.AiAvailability.Block.PLAN) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onPlans) { Text("See plans") }
        }
    }
}

/** Asked once, before the first chat. */
@Composable
private fun AiAgeQuestion(onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val year = text.toIntOrNull() ?: 0
    Column(Modifier.fillMaxSize().background(BgDark).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(com.holysteps.app.data.AiAge.ASK_TITLE, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(com.holysteps.app.data.AiAge.ASK_BODY, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = text, onValueChange = { v -> text = v.filter { it.isDigit() }.take(4) }, singleLine = true,
            label = { Text("Birth year") },
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done))
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onSave(year) }, enabled = com.holysteps.app.data.AiAge.valid(year)) { Text("Continue") }
    }
}

/** Under 18: no chat, and nothing is sent. */
@Composable
private fun AiUnder18() {
    Column(Modifier.fillMaxSize().background(BgDark).padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Chat isn't available", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(com.holysteps.app.data.AiAge.UNDER_18, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** A signed AI authorization (A5a / A5b v3): the full text, a name-or-initials field and the date. Nothing is sent. */
@Composable
fun AiAuthorizationSheet(key: String, onSigned: () -> Unit, onNotNow: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val today = remember { java.time.LocalDate.now().toString() }
    val t = remember(key) { com.holysteps.app.data.AiAuthorization.textNow(key, com.holysteps.app.data.AiAuthorization.expiryOf(today)) }
    var sig by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp, vertical = 48.dp)) {
        androidx.compose.material3.Text(t.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.Text(t.body, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = sig, onValueChange = { sig = it.take(80) }, singleLine = true, label = { androidx.compose.material3.Text(t.signLabel) })
        androidx.compose.material3.Text(today, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onNotNow) { androidx.compose.material3.Text(t.notNow) }
            Button(enabled = sig.isNotBlank(), onClick = { if (com.holysteps.app.data.AiAuthorization.sign(ctx, key, sig)) onSigned() }) { androidx.compose.material3.Text(t.sign) }
        }
    }
}
