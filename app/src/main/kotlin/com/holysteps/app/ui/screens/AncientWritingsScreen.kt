package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.BibleListening
import com.holysteps.app.data.AncientWritings
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/**
 * Other ancient writings (1 Enoch and the Apocrypha): a book list with a note on each, then a simple chapter reader.
 * Grace reads every chapter, the same way she reads the King James Bible; listening is free, like Bible listening.
 */
@Composable
fun AncientWritingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var books by remember { mutableStateOf<List<AncientWritings.Book>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var bookName by rememberSaveable { mutableStateOf<String?>(null) }
    var chapter by rememberSaveable { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) { runCatching { AncientWritings.load(context) }.onSuccess { books = it; error = null }.onFailure { error = it.message } }
    val listening by BibleListening.state.collectAsState()
    val readingAncient = listening.active && listening.translation == AncientWritings.ID
    // Follow the player when Grace moves on to the next chapter or book.
    LaunchedEffect(listening.book, listening.ch) {
        if (readingAncient && listening.playing && listening.book.isNotBlank()) { bookName = listening.book; chapter = listening.ch - 1 }
    }

    val book = books?.firstOrNull { it.name == bookName }
    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier { if (book != null) bookName = null else onBack() })
        }
        when {
            books == null && error != null -> Column(Modifier.padding(20.dp)) {
                Text(error ?: "", color = TextSecondary, fontSize = 14.sp)
                Text("Try again", color = PurpleText, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable { attempt++ })
            }
            books == null -> Text("Loading…", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
            book == null -> LazyColumn(contentPadding = PaddingValues(bottom = 60.dp)) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Text("Other ancient writings", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                        Text(AncientWritings.INTRO, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
                    }
                }
                items(books!!, key = { it.name }) { b ->
                    val note = AncientWritings.NOTES[b.name]
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                        .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).clickable { bookName = b.name; chapter = 0 }.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            Text("${b.chapters.size} ch", color = TextMuted, fontSize = 12.sp)
                        }
                        note?.let {
                            Text(it.about, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
                            Text(it.accepted, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
                item {
                    Text("1 Enoch: R.H. Charles, 1913. Deuterocanonical books: King James Version (1769 text, where they are called the Apocrypha). Both public domain.",
                        color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(20.dp))
                }
            }
            else -> {
                val b = book
                val ch = chapter.coerceIn(0, b.chapters.size - 1)
                val listState = rememberLazyListState()
                LaunchedEffect(b.name, ch) { listState.scrollToItem(0) }
                LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                    item {
                        Text("${b.name} ${b.firstChapter + ch}", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
                        AncientWritings.NOTES[b.name]?.let { Text(it.accepted, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp)) }
                        Text("🎧 Listen to this chapter", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp).clickable {
                                BibleListening.play(context, AncientWritings.ID, "en", b.name, ch + 1, 1, "af_heart", allowed = true)
                            })
                    }
                    itemsIndexed(b.chapters[ch]) { i, v ->
                        val now = readingAncient && listening.book == b.name && listening.ch == ch + 1 && listening.verse == i + 1
                        if (v.isNotBlank()) Row(Modifier.padding(vertical = 4.dp).clickable(onClickLabel = "Listen from this verse") {
                            BibleListening.play(context, AncientWritings.ID, "en", b.name, ch + 1, i + 1, "af_heart", allowed = true)
                        }) {
                            Text("${i + 1}", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(26.dp).padding(top = 3.dp))
                            Text(v, color = if (now) GoldText else TextPrimary, fontSize = 17.sp, lineHeight = 27.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(BgSurface).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (ch > 0) "‹ Chapter ${b.firstChapter + ch - 1}" else "", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).clickable(enabled = ch > 0) { chapter = ch - 1 })
                    Text(if (ch < b.chapters.size - 1) "Chapter ${b.firstChapter + ch + 1} ›" else "", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(enabled = ch < b.chapters.size - 1) { chapter = ch + 1 })
                }
                if (readingAncient) ListeningBar(listening, onOpenPlans = {}, onGoTo = { bookName = listening.book; chapter = listening.ch - 1 })
            }
        }
    }
}
