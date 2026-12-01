package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Bible
import com.holysteps.app.live.LiveRole
import com.holysteps.app.live.LiveRoomManager
import com.holysteps.app.live.LiveStudy
import com.holysteps.app.live.StudySignal
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.ShareQuote
import com.holysteps.app.ui.theme.*
import java.util.Locale

private val StudyTabs = listOf("Passage", "Chat", "Questions", "Prayer", "Notes")

/** "John 3:16", "John 3:16-18" or "Psalm 23" → a passage the whole room can read, or null when it isn't one. */
private fun parsePassage(query: String, t: Bible.Text): StudySignal.Passage? {
    val range = Regex("""^(.*\d)\s*[-–]\s*(\d{1,3})\s*$""").find(query.trim())
    val base = range?.groupValues?.get(1) ?: query
    val end = range?.groupValues?.get(2)?.toIntOrNull()
    val ref = Bible.parseRef(base, t) ?: return null
    val size = t.chapter(ref.book, ref.ch).size
    if (size == 0) return null
    val from = ref.v ?: 1
    val to = if (ref.v == null) size else (end ?: from).coerceIn(from, size)
    return StudySignal.Passage(t.books.indexOfFirst { it.first == ref.book }, ref.book, ref.ch, from, to, if (ref.v != null) from else 0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStudySheet(ui: LiveRoomManager.Ui, onDismiss: () -> Unit) {
    val st by LiveStudy.state.collectAsState()
    DisposableEffect(Unit) { LiveStudy.setSheetOpen(true); onDispose { LiveStudy.setSheetOpen(false) } }
    val leader = ui.myRole == LiveRole.HOST || ui.myRole == LiveRole.COHOST
    var tab by remember { mutableStateOf(0) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SolidSurface) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).imePadding()) {
            ScrollableTabRow(selectedTabIndex = tab, containerColor = Color.Transparent, edgePadding = 8.dp) {
                StudyTabs.forEachIndexed { i, label ->
                    val badge = if (i == tab) 0 else when (i) { 1 -> st.unreadChat; 2 -> st.newQuestions; 3 -> st.newPrayers; else -> 0 }
                    Tab(selected = tab == i, onClick = { tab = i; LiveStudy.seen(i) },
                        text = { Text(if (badge > 0) "$label ($badge)" else label, fontSize = 13.sp, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) })
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> PassageTab(st, leader)
                    1 -> ChatTab(st, ui, leader)
                    2 -> QuestionsTab(st, ui, leader)
                    3 -> PrayerTab(st)
                    else -> NotesTab(st, ui, leader)
                }
            }
        }
    }
}

@Composable
private fun PassageTab(st: LiveStudy.State, leader: Boolean) {
    val ctx = LocalContext.current
    val translationId = remember { "KJV" }
    var text by remember { mutableStateOf<Bible.Text?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(translationId) {
        try { text = Bible.load(ctx, translationId) }
        catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; loadError = e.message ?: "Couldn't open the Bible." }
    }
    var query by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val p = st.passage
    val listState = rememberLazyListState()
    val t = text
    val bookName = if (p != null && t != null) (t.book(p.book)?.first ?: t.books.getOrNull(p.bi)?.first) else null
    val verses = if (bookName != null && p != null && t != null) t.chapter(bookName, p.ch) else emptyList()
    LaunchedEffect(p?.hl, p?.book, p?.ch, verses.size) {
        if (p != null && p.hl > 0 && verses.isNotEmpty()) runCatching { listState.animateScrollToItem((p.hl - p.from).coerceAtLeast(0)) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (leader) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(40); problem = null },
                    label = { Text("Passage, like John 3:16-18") }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Go)
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val tt = text
                    if (tt == null) { problem = "The Bible is still loading." }
                    else {
                        val np = parsePassage(query, tt)
                        if (np == null) problem = "I couldn't find that passage." else { LiveStudy.setPassage(np); problem = null; query = "" }
                    }
                }, enabled = query.isNotBlank()) { Text("Show") }
            }
            problem?.let { Text(it, color = Color(0xFFEF4444), fontSize = 12.sp) }
            if (p != null) TextButton(onClick = { LiveStudy.clearPassage() }) { Text("Clear the passage", color = TextMuted) }
        }
        when {
            p == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (leader) "Type a passage above to read it together." else "The leader hasn't shared a passage yet.", color = TextMuted, fontSize = 14.sp)
            }
            t == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(loadError ?: "Opening the Bible…", color = TextMuted, fontSize = 14.sp)
            }
            bookName == null || verses.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("That passage isn't in your Bible translation.", color = TextMuted, fontSize = 14.sp)
            }
            else -> {
                val last = p.to.coerceAtMost(verses.size)
                val first = p.from.coerceAtMost(last)
                val shown = verses.subList(first - 1, last)
                val title = buildString {
                    append(t.display(bookName, single = first == 1 && last == verses.size)).append(' ').append(p.ch)
                    if (!(first == 1 && last == verses.size)) append(':').append(first).append(if (last > first) "-$last" else "")
                }
                Text("$title · ${t.name}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                    itemsIndexed(shown) { i, v ->
                        val n = first + i
                        val hot = p.hl == n
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (hot) PurpleLight.copy(alpha = 0.22f) else Color.Transparent)
                                .let { if (leader) it.clickable { LiveStudy.setPassage(p.copy(hl = if (hot) 0 else n)) } else it }
                                .padding(8.dp)
                        ) {
                            Text("$n", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                            Text(v, color = TextPrimary, fontSize = 16.sp)
                        }
                    }
                }
                if (leader) Text("Tap a verse to point everyone to it.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp))
                else TextButton(onClick = { ShareQuote.send(ctx, shown.joinToString(" "), "$title (${t.name})") }) { Text("Share this passage", color = TextMuted) }
            }
        }
    }
}

@Composable
private fun InputRow(hint: String, enabled: Boolean = true, disabledNote: String? = null, onSend: (String) -> String?) {
    var value by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        (problem ?: disabledNote)?.let { Text(it, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = value, onValueChange = { value = it.take(StudySignal.MAX_TEXT); problem = null },
                placeholder = { Text(hint) }, modifier = Modifier.weight(1f), maxLines = 3, enabled = enabled,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send)
            )
            IconButton(enabled = enabled && value.isNotBlank(), onClick = {
                val err = onSend(value)
                if (err == null) value = "" else problem = err
            }) { Icon(Icons.Default.Send, contentDescription = "Send", tint = if (enabled && value.isNotBlank()) PurpleLight else TextSubtle) }
        }
    }
}

@Composable
private fun ChatTab(st: LiveStudy.State, ui: LiveRoomManager.Ui, leader: Boolean) {
    val listState = rememberLazyListState()
    LaunchedEffect(st.chat.size) { if (st.chat.isNotEmpty()) runCatching { listState.animateScrollToItem(st.chat.size - 1) } }
    Column(Modifier.fillMaxSize()) {
        if (leader) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Chat is ${if (st.chatOff) "off" else "on"} for the room", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Switch(checked = !st.chatOff, onCheckedChange = { LiveStudy.setChatOff(!it) })
            }
        }
        if (st.chat.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No messages yet. Chat only lasts while the room is open.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(24.dp))
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                itemsIndexed(st.chat, key = { _, m -> m.id }) { _, m ->
                    val mine = m.uid == ui.me
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (mine) "You" else m.name, color = if (mine) PurpleLight else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (leader) {
                                Spacer(Modifier.width(10.dp))
                                Text("Delete", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.clickable { LiveStudy.deleteChat(m.id) })
                            }
                        }
                        Text(m.text, color = TextPrimary, fontSize = 14.sp)
                    }
                }
            }
        }
        InputRow("Message", enabled = !st.chatOff || leader, disabledNote = if (st.chatOff && !leader) "The leader turned chat off for now." else null) { LiveStudy.sendChat(it) }
    }
}

@Composable
private fun QuestionsTab(st: LiveStudy.State, ui: LiveRoomManager.Ui, leader: Boolean) {
    Column(Modifier.fillMaxSize()) {
        if (st.questions.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Questions for the leader show up here.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(24.dp))
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(st.questions, key = { _, q -> q.id }) { _, q ->
                    val person = ui.people.firstOrNull { it.uid == q.uid }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(PurpleLight.copy(alpha = 0.10f)).padding(12.dp)) {
                        Text(if (q.uid == ui.me) "You asked" else "${q.name} asked", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(q.text, color = TextPrimary, fontSize = 14.sp)
                        if (leader) {
                            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (person != null && person.role == LiveRole.LISTENER && ui.info?.openMic != true)
                                    Text("Invite to speak", color = PurpleLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { LiveRoomManager.invite(q.uid) })
                                Text("Done", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clickable { LiveStudy.dismissQuestion(q.id) })
                            }
                        }
                    }
                }
            }
        }
        InputRow("Ask the leader a question") { LiveStudy.sendQuestion(it) }
    }
}

@Composable
private fun PrayerTab(st: LiveStudy.State) {
    Column(Modifier.fillMaxSize()) {
        if (st.prayers.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Share a prayer request. Everyone in the room can see it, and it disappears when the room ends.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(24.dp))
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(st.prayers, key = { _, q -> q.id }) { _, q ->
                    val done = q.id in st.prayed
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GoldText.copy(alpha = 0.10f)).padding(12.dp)) {
                        Text(q.name, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(q.text, color = TextPrimary, fontSize = 14.sp)
                        Text(if (done) "🙏 You prayed for this" else "I prayed for this", color = if (done) GoldText else TextMuted, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp).clickable { LiveStudy.togglePrayed(q.id) })
                    }
                }
            }
        }
        InputRow("Add a prayer request") { LiveStudy.sendPrayer(it) }
    }
}

@Composable
private fun NotesTab(st: LiveStudy.State, ui: LiveRoomManager.Ui, leader: Boolean) {
    val ctx = LocalContext.current
    var draft by remember { mutableStateOf(st.notes) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (leader) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(StudySignal.MAX_NOTES) },
                label = { Text("Notes and discussion points") }, modifier = Modifier.fillMaxWidth().weight(1f),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { LiveStudy.shareNotes(draft) }, modifier = Modifier.fillMaxWidth(), enabled = draft.trim() != st.notes) {
                Text(if (st.notes.isEmpty()) "Share with the room" else "Update for the room")
            }
        } else if (st.notes.isBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("The leader's notes show up here.", color = TextMuted, fontSize = 13.sp)
            }
        } else {
            Text(st.notes, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { ShareQuote.send(ctx, st.notes, ui.title.ifBlank { "Bible study notes" }) }) { Text("Share these notes", color = TextMuted) }
        }
    }
}
