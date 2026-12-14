package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.BibleListening
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.data.*
import com.holysteps.app.ui.VerseCard
import com.holysteps.app.ui.VerseImageDialog
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The Bible reader: pick a translation, book and chapter; set the text the way you like it; tap a verse to highlight
 * it, write a note, see its cross-references and Matthew Henry's commentary, make an image of it, compare or share it;
 * or listen from any verse.
 */
@Composable
fun BibleReaderScreen(viewModel: AppViewModel, state: AppState, startBook: String, startCh: Int, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tid = state.bibleTranslationId()
    val last = state.bibleLast.split("|")
    // Saved across turning the phone: a reader opened at a plan's or a link's chapter stays where the person went next.
    var book by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startBook.ifBlank { last.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "John" }) }
    var ch by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(if (startBook.isNotBlank()) startCh.coerceAtLeast(1) else last.getOrNull(1)?.toIntOrNull() ?: 1) }
    var text by remember { mutableStateOf<Bible.Text?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var translations by remember { mutableStateOf(Bible.KNOWN) }
    var picker by remember { mutableStateOf(false) }
    var langPicker by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var verseSel by remember { mutableStateOf<Int?>(null) }
    var compare by remember { mutableStateOf<Int?>(null) }
    var noteFor by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    var refsFor by remember { mutableStateOf<Int?>(null) }
    var commentaryFor by remember { mutableStateOf<Int?>(null) }
    var mapOpen by remember { mutableStateOf(false) }
    var imageCard by remember { mutableStateOf<VerseCard?>(null) }
    var scrollTo by remember { mutableStateOf<Int?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    val prefs by remember { ReaderPrefsStore.flow(context) }.collectAsState(initial = ReaderPrefs())
    val listening by BibleListening.state.collectAsState()
    // Hearing a chapter through to its last verse counts too.
    LaunchedEffect(listening.book, listening.ch, listening.verse, listening.verseCount) {
        val l = listening
        if (l.active && l.book.isNotBlank() && l.verseCount > 0 && l.verse >= l.verseCount) viewModel.chapterRead(l.book, l.ch)
    }

    LaunchedEffect(Unit) { translations = Bible.translations(context) }
    LaunchedEffect(tid, retry) {
        error = null; text = null
        try { text = Bible.load(context, tid) } catch (e: Exception) { error = e.message ?: "Couldn't open the Bible." }
    }
    val t = text
    val current = translations.firstOrNull { it.id == tid } ?: Bible.KNOWN.firstOrNull { it.id == tid }
    val lang = current?.lang ?: "en"
    // Douay-Rheims has extra books and some different names; fall back to the first chapter of a book it has.
    LaunchedEffect(t, book) { if (t != null && t.book(book) == null) { book = "John"; ch = 1 } }
    LaunchedEffect(book, ch) { viewModel.setBibleLast(book, ch); verseSel = null }
    val verses = t?.chapter(book, ch) ?: emptyList()
    val marks = remember(state.bibleHighlights, book, ch) { state.bibleHighlights.filter { it.book == book && it.ch == ch }.associateBy { it.v } }
    val listState = rememberLazyListState()
    // Reading a chapter to its end (and staying on it a little while) counts by itself: no "I read it" to tap.
    LaunchedEffect(book, ch, verses.size) {
        if (verses.isEmpty()) return@LaunchedEffect
        val opened = System.currentTimeMillis()
        androidx.compose.runtime.snapshotFlow {
            (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1) >= verses.size - 1
        }.first { it }
        val need = (verses.size * 2_000L).coerceIn(15_000L, 60_000L)
        val left = need - (System.currentTimeMillis() - opened)
        if (left > 0) kotlinx.coroutines.delay(left)
        viewModel.chapterRead(book, ch)
    }
    LaunchedEffect(book, ch) { if (scrollTo == null) listState.scrollToItem(0) }
    LaunchedEffect(verses, scrollTo) {
        val v = scrollTo ?: return@LaunchedEffect
        if (verses.isNotEmpty()) { listState.scrollToItem((v - 1).coerceIn(0, verses.size - 1)); verseSel = v; scrollTo = null }
    }
    // While this chapter is being read aloud, the verse being read stays in view.
    val readingHere = listening.active && listening.translation == tid && listening.book == book && listening.ch == ch
    LaunchedEffect(readingHere, listening.verse) {
        if (readingHere && listening.verse > 0 && verses.isNotEmpty()) {
            val idx = (listening.verse - 1).coerceIn(0, verses.size - 1)
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
            if (idx !in visible.drop(1).dropLast(1)) listState.animateScrollToItem(idx)
        }
    }
    // Follow the player when it moves on to the next chapter.
    LaunchedEffect(listening.book, listening.ch) {
        if (listening.active && listening.translation == tid && listening.book.isNotBlank() && (listening.book != book || listening.ch != ch) && listening.playing) {
            book = listening.book; ch = listening.ch
        }
    }
    val canListen = state.user.canUse(Feature.BIBLE_AUDIO)
    // Adding a highlight, a note or a verse image comes with the Faith plan. Marks already made stay, and can be removed.
    val canMark = state.user.canUse(Feature.BIBLE_NOTES)
    // Highlights and notes are free; verse images come with the Faith plan.
    val canImage = state.user.hasPaid(Feature.BIBLE_NOTES)
    fun listenFrom(v: Int) {
        // Listening is free for everyone, the narrators' recordings included.
        val narrator = state.narratorVoice()
        BibleListening.play(context, tid, lang, book, ch, v, narrator, canListen)
    }

    val pageBg = if (prefs.highContrast) Color(0xFF050507) else BgDark
    val verseColor = if (prefs.highContrast) Color.White else TextPrimary
    val family = if (prefs.font == ReaderFont.SERIF) FontFamily.Serif else FontFamily.SansSerif

    Column(Modifier.fillMaxSize().background(pageBg)) {
        Text("SCRIPTURE READER", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
            modifier = Modifier.padding(top = 44.dp, start = 20.dp, end = 20.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, start = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = TextMuted, fontSize = 22.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Text(
                "${t?.display(book) ?: if (book == "Psalms") "Psalm" else book} $ch ▾", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Choose a book and chapter") { picker = true }.padding(8.dp).semantics { heading() }
            )
            HeaderAction("🔍", "Search the Bible") { searchOpen = true }
            HeaderAction("🎧", "Listen to this chapter") { listenFrom(1) }
            HeaderAction("Aa", "Text size and style") { settingsOpen = true }
            HeaderAction("🖍", "Highlights and notes") { onNavigate("bible_highlights") }
            HeaderAction("🗺", "Places on this chapter's map") { mapOpen = true }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.10f))
                .clickable(onClickLabel = "Change Bible language") { langPicker = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("🌐 ${current?.language ?: "English"} ▾", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            translations.filter { it.lang == lang }.forEach { tr ->
                val on = tr.id == tid
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) HarmonyGoldButton else NeutralOverlay(0.06f))
                    .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.20f), RoundedCornerShape(14.dp))
                    .semantics { selected = on }.clickable(role = Role.RadioButton) { viewModel.setBibleTranslation(tr.id) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(tr.id + if (Bible.isDownloaded(context, tr) || on) "" else " ↓", color = if (on) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        current?.let { c ->
            Text(c.name + if (c.attribution.isNotBlank()) " · ${c.attribution}" else "", color = TextMuted, fontSize = 11.sp,
                maxLines = 1, modifier = Modifier.padding(horizontal = 20.dp))
        }
        Bible.psalmNote(tid, book)?.let { Text(it, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp)) }

        Box(Modifier.weight(1f)) {
            when {
                error != null -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = TextSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { retry++ }) { Text("Try again") }
                }
                t == null -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = PurpleLight)
                    Spacer(Modifier.height(10.dp))
                    Text("Opening the ${translations.firstOrNull { it.id == tid }?.name ?: "Bible"}… (one-time download)", color = TextMuted, fontSize = 13.sp)
                }
                else -> LazyColumn(state = listState, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 160.dp)) {
                    itemsIndexed(verses) { i, v ->
                        val n = i + 1
                        val mark = marks[n]
                        val reading = readingHere && listening.verse == n
                        val bg = when {
                            mark?.isHighlighted == true -> Color(mark.color.hex).copy(alpha = 0.22f)
                            verseSel == n -> NeutralOverlay(0.08f)
                            else -> Color.Transparent
                        }
                        Text(
                            buildAnnotatedString {
                                if (prefs.verseNumbers) withStyle(SpanStyle(color = PurpleText, fontSize = (prefs.textSize * 0.65f).sp, fontWeight = FontWeight.Bold)) { append("$n ") }
                                append(v)
                            },
                            color = verseColor, fontSize = prefs.textSize.sp, lineHeight = prefs.lineHeightSp.sp, fontFamily = family,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp)).background(bg)
                                .border(if (reading) 1.5.dp else 0.dp, if (reading) Gold else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable(onClickLabel = "Verse options") { verseSel = if (verseSel == n) null else n }.padding(horizontal = 6.dp, vertical = 2.dp)
                                .semantics { if (reading) contentDescription = com.holysteps.app.i18n.tr("Being read aloud: verse $n. $v") }
                        )
                        if (mark?.note?.isNotBlank() == true) Text("📝 ${mark.note}", color = TextMuted, fontSize = (prefs.textSize * 0.75f).sp, maxLines = 3,
                            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp).clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = "Edit note") { noteFor = n })
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            val idx = t.books.indexOfFirst { it.first == book }
                            TextButton(onClick = {
                                if (ch > 1) ch-- else if (idx > 0) { book = t.books[idx - 1].first; ch = t.books[idx - 1].second.size }
                            }, enabled = ch > 1 || idx > 0) { Text("‹ Previous") }
                            TextButton(onClick = {
                                if (ch < t.chapters(book)) ch++ else if (idx < t.books.size - 1) { book = t.books[idx + 1].first; ch = 1 }
                            }, enabled = ch < t.chapters(book) || idx < t.books.size - 1) { Text("Next ›") }
                        }
                    }
                }
            }
        }

        val sel = verseSel
        if (sel != null && t != null && sel <= verses.size) {
            val ref = "${t.display(book)} $ch:$sel"
            Column(Modifier.fillMaxWidth().background(BgSurface).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$ref · $tid", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("✕", color = TextMuted, fontSize = 16.sp, modifier = Modifier.clip(CircleShape).clickable(onClickLabel = "Close verse options") { verseSel = null }.padding(6.dp))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Bible.Color.values().forEach { c ->
                        val on = marks[sel]?.isHighlighted == true && marks[sel]?.color == c
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Color(c.hex))
                            .border(if (on) 3.dp else 0.dp, Color.White, CircleShape)
                            .semantics { selected = on }
                            .then(if (canMark || on) Modifier.clickable(role = Role.Checkbox, onClickLabel = "${c.label} highlight") {
                                viewModel.toggleHighlight(Bible.Highlight(book, ch, sel, c, verses[sel - 1], tid, System.currentTimeMillis()))
                            } else Modifier.lockedLook()))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VerseAction(if (canMark) "📝 Note" else "📝 Note 🔒", enabled = canMark) { noteFor = sel }
                    VerseAction(if (canImage) "🖼 Image" else "🖼 Image 🔒", enabled = canImage) {
                        imageCard = VerseCard(verses[sel - 1], ref, tid, current?.attribution ?: "")
                    }
                    if (!canMark) Text(com.holysteps.app.data.Feature.BIBLE_NOTES.lockLabel(), color = TextMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterVertically))
                    VerseAction("🎧 Listen from here") { listenFrom(sel) }
                    VerseAction("🔗 References") { refsFor = sel }
                    VerseAction("📚 Commentary") { commentaryFor = sel }
                    VerseAction("⇄ Compare") { compare = sel }
                    VerseAction("↗ Share text") {
                        runCatching {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr("\"${verses[sel - 1]}\" — $ref ($tid)") + "\n\n" + com.holysteps.app.i18n.tr("Shared from HolySteps. Get the app:") + " " + com.holysteps.app.data.AppLinks.shareUrl("verse")), com.holysteps.app.i18n.tr("Share verse")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
            }
        }

        if (listening.active || listening.previewEnded) ListeningBar(listening, onOpenPlans = { viewModel.showPaywall(PaywallReason.BIBLE_AUDIO) }, onGoTo = {
            if (listening.book.isNotBlank()) { book = listening.book; ch = listening.ch }
        })
    }

    if (picker && t != null) BookPicker(t, book, onPick = { b, c -> book = b; ch = c; picker = false }, onDismiss = { picker = false })
    if (langPicker) LanguagePicker(translations, lang, onPick = { l ->
        langPicker = false
        if (l != lang) viewModel.setBibleTranslation(Bible.defaultId(l, state.user.faithTradition == FaithTradition.CATHOLIC, translations))
    }, onDismiss = { langPicker = false })
    compare?.let { v -> CompareDialog(book, ch, v, translations, onDismiss = { compare = null }) }
    if (settingsOpen) ReaderSettingsDialog(prefs, onChange = { p -> scope.launch { ReaderPrefsStore.save(context, p) } }, onDismiss = { settingsOpen = false })
    noteFor?.let { v ->
        if (t != null && v <= verses.size) NoteDialog("${t.display(book)} $ch:$v", verses[v - 1], marks[v]?.note ?: "",
            onSave = { note -> viewModel.saveVerseNote(book, ch, v, verses[v - 1], tid, note); noteFor = null }, onDismiss = { noteFor = null })
    }
    refsFor?.let { v ->
        if (t != null) CrossRefsDialog(t, book, ch, v, onOpen = { r -> refsFor = null; book = r.book; ch = r.ch; scrollTo = r.v }, onDismiss = { refsFor = null })
    }
    if (mapOpen) BibleMapDialog(book, ch, onDismiss = { mapOpen = false })
    commentaryFor?.let { v ->
        if (t != null) CommentaryDialog(book, t.display(book), ch, v, onDismiss = { commentaryFor = null })
    }
    imageCard?.let { c -> VerseImageDialog(c, onDismiss = { imageCard = null }) }
    if (searchOpen && t != null) BibleSearchDialog(t, onGo = { b, c, v -> searchOpen = false; scrollTo = v; book = b; ch = c }, onDismiss = { searchOpen = false })
}

/** Search, as in YouVersion: a reference ("John 3:16", "ps 23") jumps straight there; words list every verse with them. */
@Composable
private fun BibleSearchDialog(t: Bible.Text, onGo: (String, Int, Int?) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Bible.Hit>?>(null) }
    val ref = remember(query, t) { Bible.parseRef(query, t) }
    LaunchedEffect(query, t) {
        hits = null
        if (query.trim().length < 2 || ref != null) return@LaunchedEffect
        kotlinx.coroutines.delay(300)   // wait for typing to pause before reading the whole Bible
        hits = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Bible.search(t, query) }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Search the Bible", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(80) }, singleLine = true,
                    placeholder = { Text("John 3:16, Psalm 23, or words like \"peace\"", color = TextMuted, fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                when {
                    ref != null -> Text(
                        "Go to ${t.display(ref.book)} ${ref.ch}" + (ref.v?.let { ":$it" } ?: "") + " →",
                        color = PurpleText, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onGo(ref.book, ref.ch, ref.v) }.padding(vertical = 10.dp)
                    )
                    query.trim().length < 2 -> Text("Type a reference to jump there, or words to find every verse that has them.", color = TextMuted, fontSize = 12.sp)
                    hits == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = PurpleLight, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp)); Text("Searching…", color = TextMuted, fontSize = 12.sp)
                    }
                    hits!!.isEmpty() -> Text("No verses found. Try fewer or different words.", color = TextMuted, fontSize = 12.sp)
                    else -> {
                        val list = hits!!
                        Text(if (list.size >= 200) "First 200 verses" else "${list.size} verses", color = TextMuted, fontSize = 11.sp)
                        LazyColumn(Modifier.heightIn(max = 380.dp)) {
                            items(list) { h ->
                                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onGo(h.book, h.ch, h.v) }.padding(vertical = 8.dp)) {
                                    Text("${t.display(h.book)} ${h.ch}:${h.v}", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(h.text, color = TextPrimary, fontSize = 13.sp, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private val Gold = Color(0xFFFCD34D)

@Composable
private fun HeaderAction(label: String, description: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = description, onClick = onClick).padding(horizontal = 9.dp, vertical = 8.dp)
        .semantics { contentDescription = description }) {
        Text(label, color = PurpleText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VerseAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.08f))
        .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.lockedLook()).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(label, color = TextPrimary, fontSize = 13.sp)
    }
}

/** The player while a chapter is being read: where it is, who is reading, and the controls. */
@Composable
internal fun ListeningBar(s: BibleListening.State, onOpenPlans: () -> Unit, onGoTo: () -> Unit) {
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(SolidSurface).padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (s.previewEnded) {
            Text("That was a preview", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Listen to any chapter of the Bible, with the best-loved read by Grace or Michael, with the Faith plan.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenPlans, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) { Text("See the Faith plan", color = HarmonyOnGold, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = { BibleListening.stop() }) { Text("Not now", color = TextMuted) }
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClickLabel = "Go to the chapter being read", onClick = onGoTo)) {
                Text("🎧 ${s.title}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                Text(
                    when {
                        s.error != null -> s.error ?: ""
                        s.loading -> "Getting the chapter ready…"
                        else -> "Verse ${s.verse} of ${s.verseCount} · ${s.reader}" + if (s.preview) " · preview" else ""
                    },
                    color = if (s.error != null) Color(0xFFFCA5A5) else TextMuted, fontSize = 12.sp, maxLines = 2
                )
            }
            PlayerButton("⏮", "Previous verse") { BibleListening.skip(-1) }
            PlayerButton(if (s.playing) "⏸" else "▶", if (s.playing) "Pause" else "Play") { BibleListening.toggle() }
            PlayerButton("⏭", "Next verse") { BibleListening.skip(1) }
            PlayerButton("✕", "Stop listening") { BibleListening.stop() }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                Chip("Speed ${BibleAudio.speedLabel(s.speed)}") { speedMenu = true }
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    BibleAudio.SPEEDS.forEach { sp ->
                        DropdownMenuItem(text = { Text(BibleAudio.speedLabel(sp) + if (sp == s.speed) "  ✓" else "") }, onClick = { BibleListening.setSpeed(sp); speedMenu = false })
                    }
                }
            }
            Box {
                val left = if (s.sleepEndsAt > 0) ((s.sleepEndsAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0) else -1
                Chip("Sleep: " + when { s.sleepMinutes == -1 -> "end of chapter"; left >= 0 -> "${left + 1} min"; else -> "off" }) { sleepMenu = true }
                DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                    BibleAudio.SLEEP_CHOICES.forEach { m ->
                        DropdownMenuItem(text = { Text(BibleAudio.sleepLabel(m) + if (m == s.sleepMinutes) "  ✓" else "") }, onClick = { BibleListening.setSleep(m); sleepMenu = false })
                    }
                }
            }
            Chip("Repeat: " + when (s.repeat) { 1 -> "verse"; 2 -> "chapter"; else -> "off" }) { BibleListening.setRepeat((s.repeat + 1) % 3) }
        }
    }
}

@Composable
private fun PlayerButton(label: String, description: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = description, onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Text(label, color = TextPrimary, fontSize = 18.sp)
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.08f)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(label, color = TextPrimary, fontSize = 12.sp)
    }
}

/** Text size, line spacing, typeface, high contrast and verse numbers, shown on a sample verse. */
@Composable
private fun ReaderSettingsDialog(p: ReaderPrefs, onChange: (ReaderPrefs) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Text", color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "In the beginning was the Word, and the Word was with God, and the Word was God.",
                    color = if (p.highContrast) Color.White else TextPrimary, fontSize = p.textSize.sp, lineHeight = p.lineHeightSp.sp,
                    fontFamily = if (p.font == ReaderFont.SERIF) FontFamily.Serif else FontFamily.SansSerif,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (p.highContrast) Color(0xFF050507) else NeutralOverlay(0.05f)).padding(12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("Size  ${p.textSize}", color = TextSecondary, fontSize = 13.sp)
                Slider(value = p.textSize.toFloat(), onValueChange = { onChange(p.copy(textSize = it.toInt())) },
                    valueRange = ReaderPrefs.SIZES.first.toFloat()..ReaderPrefs.SIZES.last.toFloat(), steps = ReaderPrefs.SIZES.last - ReaderPrefs.SIZES.first - 1)
                Text("Line spacing", color = TextSecondary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    ReaderPrefs.LINES.forEach { l ->
                        val on = l == p.lineSpacing
                        Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { onChange(p.copy(lineSpacing = l)) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("%.2f".format(Locale.US, l).trimEnd('0').trimEnd('.'), color = if (on) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
                Text("Typeface", color = TextSecondary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    ReaderFont.values().forEach { f ->
                        val on = f == p.font
                        Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { onChange(p.copy(font = f)) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(f.label, color = if (on) onAccent(PurplePrimary) else TextPrimary, fontSize = 13.sp,
                                fontFamily = if (f == ReaderFont.SERIF) FontFamily.Serif else FontFamily.SansSerif)
                        }
                    }
                }
                SettingSwitch("High contrast", "White text on a black page", p.highContrast) { onChange(p.copy(highContrast = it)) }
                SettingSwitch("Verse numbers", "Show the small number before each verse", p.verseNumbers) { onChange(p.copy(verseNumbers = it)) }
                TextButton(onClick = { onChange(ReaderPrefs()) }) { Text("Reset to default", color = TextMuted) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun NoteDialog(ref: String, verse: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    // A note being written (up to 2,000 characters) survives turning the phone.
    var note by androidx.compose.runtime.saveable.rememberSaveable(ref) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(ref, color = TextPrimary) },
        text = {
            Column {
                Text(verse, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 4)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(note, { note = it.take(Bible.MAX_NOTE) }, placeholder = { Text("What is God saying to you in this verse?") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
                Text("Kept on this phone. ${note.length}/${Bible.MAX_NOTE}", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(note) }) { Text(if (note.isBlank() && initial.isNotBlank()) "Delete note" else "Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** A verse's cross-references with their text in the translation being read; tap one to go there. */
@Composable
private fun CrossRefsDialog(t: Bible.Text, book: String, ch: Int, v: Int, onOpen: (CrossRefs.Ref) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var refs by remember { mutableStateOf<List<CrossRefs.Ref>?>(null) }
    LaunchedEffect(book, ch, v) { refs = CrossRefs.forVerse(context, book, ch, v) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("References for ${t.display(book)} $ch:$v", color = TextPrimary) },
        text = {
            val r = refs
            when {
                r == null -> CircularProgressIndicator(color = PurpleLight)
                r.isEmpty() -> Text("No cross-references for this verse.", color = TextSecondary, fontSize = 14.sp)
                else -> LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(r) { ref ->
                        val firstVerse = t.chapter(ref.book, ref.ch).getOrNull(ref.v - 1)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Open ${ref.label()}") { onOpen(ref) }.padding(vertical = 8.dp, horizontal = 4.dp)) {
                            Text(ref.label { t.display(it) }, color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (firstVerse != null) Text(firstVerse + if (ref.isRange) " …" else "", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 4)
                            else Text("Not in this translation", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                    item { Text(CrossRefs.ATTRIBUTION, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Matthew Henry on the chapter, opened at the section about the chosen verse. */
@Composable
private fun CommentaryDialog(book: String, bookTitle: String, ch: Int, v: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var chapter by remember { mutableStateOf<Commentary.Chapter?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }
    LaunchedEffect(book, ch, retry) {
        loading = true; error = null
        try { chapter = Commentary.chapter(context, book, ch); if (chapter == null) error = "There's no commentary on this chapter." }
        catch (e: Exception) { error = e.message ?: "Couldn't open the commentary." }
        loading = false
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("$bookTitle $ch · ${Commentary.NAME}", color = TextPrimary, fontSize = 18.sp) },
        text = {
            val c = chapter
            when {
                loading -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CircularProgressIndicator(color = PurpleLight)
                    if (!Commentary.isDownloaded(context, book)) Text("Downloading the commentary on $bookTitle (one time)…", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                error != null -> Column {
                    Text(error!!, color = TextSecondary, fontSize = 14.sp)
                    TextButton(onClick = { retry++ }) { Text("Try again") }
                }
                c != null -> {
                    val forVerse = c.forVerse(v)
                    val shown = if (showAll || forVerse.isEmpty()) c.sections else forVerse
                    LazyColumn(Modifier.heightIn(max = 480.dp)) {
                        if ((showAll || forVerse.isEmpty()) && c.intro.isNotBlank()) item {
                            Text(c.intro, color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 10.dp))
                        }
                        items(shown) { s ->
                            Text(if (s.fromVerse == s.toVerse) "Verse ${s.fromVerse}" else "Verses ${s.fromVerse}–${s.toVerse}", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp))
                            Text(s.text, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                        if (!showAll && forVerse.isNotEmpty() && c.sections.size > forVerse.size) item {
                            TextButton(onClick = { showAll = true }) { Text("Read the whole chapter's commentary") }
                        }
                        item { Text(Commentary.ATTRIBUTION, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp)) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun BookPicker(t: Bible.Text, current: String, onPick: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var book by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(book?.let { t.display(it, single = false) } ?: "Choose a book", color = TextPrimary) },
        text = {
            val b = book
            if (b == null) LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(t.books.map { it.first }) { name ->
                    Text(t.display(name, single = false), color = if (name == current) PurpleText else TextPrimary, fontSize = 15.sp,
                        modifier = Modifier.fillMaxWidth().clickable { if (t.chapters(name) == 1) onPick(name, 1) else book = name }.padding(vertical = 9.dp))
                }
            } else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items((1..t.chapters(b)).chunked(5)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 3.dp)) {
                        row.forEach { c ->
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.06f)).clickable(onClickLabel = "Chapter $c") { onPick(b, c) }, contentAlignment = Alignment.Center) {
                                Text("$c", color = TextPrimary, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (book != null) book = null else onDismiss() }) { Text(if (book != null) "Books" else "Close") } }
    )
}

/** Every language HolySteps has a Bible in, each in its own name. */
@Composable
private fun LanguagePicker(translations: List<Bible.Translation>, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val langs = Bible.languages(translations)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Bible language", color = TextPrimary) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                items(langs) { (code, name) ->
                    val n = translations.count { it.lang == code }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPick(code) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = if (code == current) PurpleText else TextPrimary, fontSize = 15.sp,
                            fontWeight = if (code == current) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                        Text("$n ${if (n == 1) "Bible" else "Bibles"}", color = TextMuted, fontSize = 12.sp)
                    }
                }
                item { Text("Each Bible downloads once (about 1–2 MB) and then works offline.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** The same verse in every translation already on the phone (others download when chosen). */
@Composable
private fun CompareDialog(book: String, ch: Int, v: Int, translations: List<Bible.Translation>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(book, ch, v) {
        rows = translations.filter { Bible.isDownloaded(context, it) }.mapNotNull { tr ->
            runCatching { Bible.load(context, tr.id) }.getOrNull()?.chapter(book, ch)?.getOrNull(v - 1)?.let { tr.id to it }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("${if (book == "Psalms") "Psalm" else book} $ch:$v", color = TextPrimary) },
        text = {
            val r = rows
            if (r == null) CircularProgressIndicator(color = PurpleLight)
            else LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(r) { (id, txt) ->
                    Text(id, color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    Text(txt, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                }
                item { Text("Choose another translation above to download it and see it here too.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/** Every highlighted verse and every note, newest first, with color and notes-only filters. */
@Composable
fun BibleHighlightsScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    var filter by remember { mutableStateOf<Bible.Color?>(null) }
    var notesOnly by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bible.Highlight?>(null) }
    var imageCard by remember { mutableStateOf<VerseCard?>(null) }
    val list = state.bibleHighlights
        .filter { if (notesOnly) it.note.isNotBlank() else filter == null || (it.isHighlighted && it.color == filter) }
        .sortedByDescending { it.atMs }
    val fmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.US) }
    val noteCount = state.bibleHighlights.count { it.note.isNotBlank() }
    val highlightCount = state.bibleHighlights.count { it.isHighlighted }
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(6.dp))
                Text("🖍 Highlights and notes", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Text("$highlightCount highlighted · $noteCount with notes", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val allOn = filter == null && !notesOnly
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (allOn) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                        .semantics { selected = allOn }.clickable(role = Role.RadioButton) { filter = null; notesOnly = false }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text("All", color = if (allOn) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp)
                    }
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (notesOnly) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                        .semantics { selected = notesOnly }.clickable(role = Role.RadioButton) { notesOnly = true; filter = null }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text("📝 Notes", color = if (notesOnly) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp)
                    }
                    Bible.Color.values().forEach { c ->
                        val on = filter == c && !notesOnly
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(c.hex)).border(if (on) 3.dp else 0.dp, Color.White, CircleShape)
                            .semantics { selected = on }.clickable(role = Role.RadioButton, onClickLabel = c.label) { filter = c; notesOnly = false })
                    }
                }
            }
        }
        if (list.isEmpty()) item {
            Text(if (notesOnly) "Tap any verse in the Bible reader and choose Note to write one." else "Tap any verse in the Bible reader and choose a color to save it here.",
                color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
        }
        items(list, key = { it.key }) { h ->
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .clickable { onNavigate("bible?book=${android.net.Uri.encode(h.book)}&ch=${h.ch}") }.padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (h.isHighlighted) Box(Modifier.size(10.dp).clip(CircleShape).background(Color(h.color.hex))) else Text("📝", fontSize = 11.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("${h.ref} · ${h.translation}", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(fmt.format(Date(h.atMs)), color = TextMuted, fontSize = 11.sp)
                }
                Text(h.text, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 4.dp))
                if (h.note.isNotBlank()) Text("📝 ${h.note}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(if (h.note.isBlank()) "Add a note" else "Edit note", color = TextMuted, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { editing = h }.padding(vertical = 2.dp))
                    Text("Make an image", color = TextMuted, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { imageCard = VerseCard(h.text, h.ref, h.translation, Bible.KNOWN.firstOrNull { it.id == h.translation }?.attribution ?: "") }.padding(vertical = 2.dp))
                }
            }
        }
    }
    editing?.let { h ->
        NoteDialog(h.ref, h.text, h.note, onSave = { note -> viewModel.setHighlightNote(h.key, note); editing = null }, onDismiss = { editing = null })
    }
    imageCard?.let { c -> VerseImageDialog(c, onDismiss = { imageCard = null }) }
}
