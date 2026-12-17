package com.holysteps.app.live

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/**
 * The Bible-study side of a live room: a shared passage, a chat, questions for the leader, prayer requests and
 * leader's notes. Everything travels over the room's data channel on its own topic, so the voice server is untouched.
 * Nothing is saved: it disappears when the room ends.
 */
sealed class StudySignal {
    data class Chat(val id: String, val text: String) : StudySignal()
    data class ChatDel(val id: String) : StudySignal()
    data class ChatOff(val off: Boolean) : StudySignal()
    data class Passage(val bi: Int, val book: String, val ch: Int, val from: Int, val to: Int, val hl: Int) : StudySignal()
    object PassageClear : StudySignal()
    data class Question(val id: String, val text: String) : StudySignal()
    data class Prayer(val id: String, val text: String) : StudySignal()
    data class Notes(val text: String) : StudySignal()
    /** What a newcomer needs to catch up, sent by the host only. */
    data class Snapshot(val passage: Passage?, val notes: String, val chatOff: Boolean) : StudySignal()

    fun encode(): ByteArray {
        val j = JSONObject()
        when (this) {
            is Chat -> j.put("t", "chat").put("i", id).put("x", text)
            is ChatDel -> j.put("t", "cdel").put("i", id)
            is ChatOff -> j.put("t", "coff").put("o", off)
            is Passage -> putPassage(j.put("t", "pass"), this)
            is PassageClear -> j.put("t", "pclr")
            is Question -> j.put("t", "q").put("i", id).put("x", text)
            is Prayer -> j.put("t", "pray").put("i", id).put("x", text)
            is Notes -> j.put("t", "notes").put("x", text)
            is Snapshot -> {
                j.put("t", "snap").put("n", notes).put("o", chatOff)
                passage?.let { j.put("p", putPassage(JSONObject(), it)) }
            }
        }
        return j.toString().toByteArray(Charsets.UTF_8)
    }

    companion object {
        const val TOPIC = "hs-study"
        const val MAX_TEXT = 300
        const val MAX_NOTES = 1500

        private fun putPassage(j: JSONObject, p: Passage): JSONObject =
            j.put("bi", p.bi).put("b", p.book).put("c", p.ch).put("f", p.from).put("e", p.to).put("h", p.hl)

        private fun passageOf(j: JSONObject): Passage? {
            val ch = j.optInt("c", 0); val from = j.optInt("f", 0); val to = j.optInt("e", 0)
            if (ch !in 1..200 || from !in 1..200 || to !in from..200) return null
            val book = j.optString("b").take(40)
            if (book.isBlank()) return null
            return Passage(j.optInt("bi", -1), book, ch, from, to, j.optInt("h", 0).takeIf { it in from..to } ?: 0)
        }

        private fun clean(s: String, max: Int) = s.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "").trim().take(max)

        /** Anything unexpected (a modified app, a newer version) is ignored. */
        fun decode(bytes: ByteArray): StudySignal? {
            if (bytes.size > 8192) return null
            return try {
                val j = JSONObject(String(bytes, Charsets.UTF_8))
                when (j.optString("t")) {
                    "chat" -> clean(j.optString("x"), MAX_TEXT).takeIf { it.isNotEmpty() && j.optString("i").length in 1..60 }?.let { Chat(j.optString("i"), it) }
                    "cdel" -> j.optString("i").takeIf { it.length in 1..60 }?.let { ChatDel(it) }
                    "coff" -> ChatOff(j.optBoolean("o", false))
                    "pass" -> passageOf(j)
                    "pclr" -> PassageClear
                    "q" -> clean(j.optString("x"), MAX_TEXT).takeIf { it.isNotEmpty() && j.optString("i").length in 1..60 }?.let { Question(j.optString("i"), it) }
                    "pray" -> clean(j.optString("x"), MAX_TEXT).takeIf { it.isNotEmpty() && j.optString("i").length in 1..60 }?.let { Prayer(j.optString("i"), it) }
                    "notes" -> Notes(clean(j.optString("x"), MAX_NOTES))
                    "snap" -> Snapshot(j.optJSONObject("p")?.let { passageOf(it) }, clean(j.optString("n"), MAX_NOTES), j.optBoolean("o", false))
                    else -> null
                }
            } catch (_: Exception) { null }
        }
    }
}

object LiveStudy {
    data class Msg(val id: String, val uid: String, val name: String, val text: String, val at: Long)
    data class State(
        val passage: StudySignal.Passage? = null,
        val notes: String = "",
        val chatOff: Boolean = false,
        val chat: List<Msg> = emptyList(),
        val questions: List<Msg> = emptyList(),
        val prayers: List<Msg> = emptyList(),
        /** Prayer requests this person has marked as prayed for (kept on this phone only). */
        val prayed: Set<String> = emptySet(),
        val unreadChat: Int = 0,
        val newQuestions: Int = 0,
        val newPrayers: Int = 0,
        val sheetOpen: Boolean = false
    )

    /**
     * What this object needs to know about the room right now, supplied by [LiveRoomManager]. [isHost] and [isLeader]
     * take a voice identity (or this phone's member id for itself): the host is the participant whose token carries
     * hs_role=host (LiveE2ee.HOST_ATTR); co-hosts are the identities the room's state lists (web hosts add theirs).
     */
    class Env(
        val me: String,
        val info: LiveRoomInfo?,
        val nameOf: (String) -> String,
        val isHost: (String) -> Boolean = { uid -> uid.isNotBlank() && uid == info?.hostUid },
        val isLeader: (String) -> Boolean = { uid -> info?.roleOf(uid).let { it == LiveRole.HOST || it == LiveRole.COHOST } },
    )

    var env: () -> Env = { Env("", null, { "Someone" }) }
    /** Sends bytes to everyone in the room, or only to [to]. Set by [LiveRoomManager]. */
    var publisher: (ByteArray, List<String>?) -> Unit = { _, _ -> }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private const val MAX_CHAT = 200
    private const val MAX_ITEMS = 50
    private var counter = 0L
    private val lastChatAt = mutableMapOf<String, Long>()
    private val chatGate = Throttle(700)
    private val questionGate = Throttle(4000)
    private val prayerGate = Throttle(4000)

    fun reset() {
        _state.value = State()
        lastChatAt.clear()
        counter = 0
    }

    private fun isLeader(uid: String, e: Env): Boolean = e.isHost(uid) || e.isLeader(uid)

    private fun newId(me: String): String = "${me.take(8)}${System.currentTimeMillis().toString(36)}${counter++}"

    fun setSheetOpen(open: Boolean) = _state.update {
        if (open) it.copy(sheetOpen = true, unreadChat = 0, newQuestions = 0, newPrayers = 0) else it.copy(sheetOpen = false)
    }

    /** Called when the person switches to a tab, so its badge clears. */
    fun seen(tab: Int) = _state.update {
        when (tab) { 1 -> it.copy(unreadChat = 0); 2 -> it.copy(newQuestions = 0); 3 -> it.copy(newPrayers = 0); else -> it }
    }

    // ── Sending ──

    /** Returns an error message to show, or null when sent. */
    fun sendChat(text: String): String? {
        val e = env(); val t = text.trim().take(StudySignal.MAX_TEXT)
        if (t.isEmpty()) return null
        if (_state.value.chatOff && !isLeader(e.me, e)) return "The leader turned chat off for now."
        if (!chatGate.allow()) return "Slow down a little."
        val id = newId(e.me)
        addChat(Msg(id, e.me, e.nameOf(e.me), t, System.currentTimeMillis()), mine = true)
        publisher(StudySignal.Chat(id, t).encode(), null)
        return null
    }

    fun deleteChat(id: String) {
        val e = env()
        if (!isLeader(e.me, e)) return
        _state.update { s -> s.copy(chat = s.chat.filter { it.id != id }) }
        publisher(StudySignal.ChatDel(id).encode(), null)
    }

    fun setChatOff(off: Boolean) {
        val e = env()
        if (!isLeader(e.me, e)) return
        _state.update { it.copy(chatOff = off) }
        publisher(StudySignal.ChatOff(off).encode(), null)
    }

    fun sendQuestion(text: String): String? {
        val e = env(); val t = text.trim().take(StudySignal.MAX_TEXT)
        if (t.isEmpty()) return null
        if (!questionGate.allow()) return "Wait a few seconds before the next question."
        val id = newId(e.me)
        addItem(isQuestion = true, Msg(id, e.me, e.nameOf(e.me), t, System.currentTimeMillis()), mine = true)
        publisher(StudySignal.Question(id, t).encode(), null)
        return null
    }

    fun sendPrayer(text: String): String? {
        val e = env(); val t = text.trim().take(StudySignal.MAX_TEXT)
        if (t.isEmpty()) return null
        if (!prayerGate.allow()) return "Wait a few seconds before the next request."
        val id = newId(e.me)
        addItem(isQuestion = false, Msg(id, e.me, e.nameOf(e.me), t, System.currentTimeMillis()), mine = true)
        publisher(StudySignal.Prayer(id, t).encode(), null)
        return null
    }

    fun dismissQuestion(id: String) = _state.update { s -> s.copy(questions = s.questions.filter { it.id != id }) }

    fun togglePrayed(id: String) = _state.update { s -> s.copy(prayed = if (id in s.prayed) s.prayed - id else s.prayed + id) }

    fun setPassage(p: StudySignal.Passage) {
        val e = env()
        if (!isLeader(e.me, e)) return
        _state.update { it.copy(passage = p) }
        publisher(p.encode(), null)
    }

    fun clearPassage() {
        val e = env()
        if (!isLeader(e.me, e)) return
        _state.update { it.copy(passage = null) }
        publisher(StudySignal.PassageClear.encode(), null)
    }

    fun shareNotes(text: String) {
        val e = env()
        if (!isLeader(e.me, e)) return
        val t = text.trim().take(StudySignal.MAX_NOTES)
        _state.update { it.copy(notes = t) }
        publisher(StudySignal.Notes(t).encode(), null)
    }

    /** The host brings a newcomer up to date with the passage, notes and chat setting. */
    fun sendSnapshotTo(uid: String) {
        val e = env()
        if (!e.isHost(e.me)) return
        val s = _state.value
        if (s.passage == null && s.notes.isEmpty() && !s.chatOff) return
        publisher(StudySignal.Snapshot(s.passage, s.notes, s.chatOff).encode(), listOf(uid))
    }

    // ── Receiving ──

    fun onData(from: String, bytes: ByteArray) {
        val e = env()
        if (from == e.me) return
        val sig = StudySignal.decode(bytes) ?: return
        val leader = isLeader(from, e)
        when (sig) {
            is StudySignal.Chat -> {
                if (_state.value.chatOff && !leader) return
                // One message per person per 500 ms, so a modified app can't flood the room.
                val now = System.currentTimeMillis()
                if (now - (lastChatAt[from] ?: 0L) < 500) return
                lastChatAt[from] = now
                addChat(Msg(sig.id, from, e.nameOf(from), sig.text, now), mine = false)
            }
            is StudySignal.ChatDel -> if (leader) _state.update { s -> s.copy(chat = s.chat.filter { it.id != sig.id }) }
            is StudySignal.ChatOff -> if (leader) _state.update { it.copy(chatOff = sig.off) }
            is StudySignal.Passage -> if (leader) _state.update { it.copy(passage = sig) }
            is StudySignal.PassageClear -> if (leader) _state.update { it.copy(passage = null) }
            is StudySignal.Notes -> if (leader) _state.update { it.copy(notes = sig.text) }
            is StudySignal.Snapshot -> if (e.isHost(from)) _state.update { it.copy(passage = sig.passage, notes = sig.notes, chatOff = sig.chatOff) }
            is StudySignal.Question -> addItem(true, Msg(sig.id, from, e.nameOf(from), sig.text, System.currentTimeMillis()), mine = false)
            is StudySignal.Prayer -> addItem(false, Msg(sig.id, from, e.nameOf(from), sig.text, System.currentTimeMillis()), mine = false)
        }
    }

    private fun addChat(m: Msg, mine: Boolean) = _state.update { s ->
        if (s.chat.any { it.id == m.id }) s
        else s.copy(chat = (s.chat + m).takeLast(MAX_CHAT), unreadChat = if (mine || s.sheetOpen) s.unreadChat else s.unreadChat + 1)
    }

    private fun addItem(isQuestion: Boolean, m: Msg, mine: Boolean) = _state.update { s ->
        if (isQuestion) {
            // Everyone sees the questions people ask; only a leader can dismiss them.
            if (s.questions.any { it.id == m.id }) s
            else s.copy(questions = (s.questions + m).takeLast(MAX_ITEMS), newQuestions = if (mine || s.sheetOpen) s.newQuestions else s.newQuestions + 1)
        } else {
            if (s.prayers.any { it.id == m.id }) s
            else s.copy(prayers = (s.prayers + m).takeLast(MAX_ITEMS), newPrayers = if (mine || s.sheetOpen) s.newPrayers else s.newPrayers + 1)
        }
    }
}
