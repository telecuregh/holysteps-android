package com.holysteps.app.data

import org.json.JSONObject

/**
 * What a report is about. The ids are the ones firestore.rules (contentReports) and the admin's moderation queue use.
 * An AI report points at nothing stored (the conversation stays on the phone), so it carries the words themselves.
 */
enum class ReportKind(val id: String) {
    AI("ai"),
    TESTIMONY("testimony"),
    COMMENT("testimonyComment"),
    READING_NOTE("readingNote"),
    SERMON("sermon"),
    CIRCLE_POST("circlePost"),
    /** A post, note or check-in in a sealed group: the reporter sends the words they read (the team can't read the group). */
    SG_ITEM("sgItem"),
    /** A player's name on a Scripture Duel challenge: the reporter sends the name they read (it is sealed on the server). */
    DC_NAME("dcName")
}

enum class ReportReason(val id: String, val label: String) {
    HATE("hate", "Hateful or offensive"),
    HARASSMENT("harassment", "Bullying or harassment"),
    SEXUAL("sexual", "Sexual content"),
    VIOLENCE("violence", "Violence or threats"),
    SELF_HARM("selfharm", "Self-harm or suicide"),
    HARMFUL_ADVICE("advice", "Harmful or false health advice"),
    SPAM("spam", "Spam or a scam"),
    OTHER("other", "Something else")
}

/** One report, as written to Firestore's contentReports: create-only, and only the server reads it. */
object ContentReports {
    const val MAX_EXCERPT = 2000
    const val MAX_DETAILS = 500
    const val MAX_PATH = 300

    // The same shapes firestore.rules accepts: a wall post, one of its comments, a reading-group note, a sermon.
    private val PATH = Regex("^(testimonies/[^/]{1,128}(/comments/[^/]{1,128})?|readingGroups/[^/]{1,128}/notes/[^/]{1,128}|churches/[^/]{1,128}/sermons/[^/]{1,128}|cycleCircles/[^/]{1,128}/posts/[^/]{1,128}|sg/[A-Za-z0-9]{20}/items/[A-Za-z0-9_-]{1,64}|dc/[0-9a-f]{20}/results/[0-9a-f]{24})$")
    private val CONTROL = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

    /** AI reports point at nothing; every other kind points at the one document it's about. */
    fun validPath(kind: ReportKind, path: String): Boolean =
        if (kind == ReportKind.AI) path.isEmpty() else path.length <= MAX_PATH && PATH.matches(path)

    /** Cut to [max] characters (Firestore counts UTF-8 bytes up to 4 per character, so the rules allow 4×). */
    fun clean(s: String, max: Int): String = s.replace(CONTROL, "").trim().take(max)

    /**
     * The report's fields, without createdAt (the repository adds the server's time), or null when it can't be sent:
     * not signed in, a path the rules would refuse, or a report about yourself.
     */
    fun fields(
        reporterUid: String, kind: ReportKind, reason: ReportReason,
        refPath: String, authorUid: String, excerpt: String, details: String
    ): Map<String, Any>? {
        if (reporterUid.isBlank() || !validPath(kind, refPath)) return null
        val author = authorUid.trim().take(128)
        if (author.isNotEmpty() && author == reporterUid) return null
        // Subpoena-free (1.4.392): a report never names the author's account; the team sees only what was reported.
        return mapOf(
            "reporterUid" to reporterUid,
            "kind" to kind.id,
            "reason" to reason.id,
            "refPath" to refPath,
            "authorUid" to "",
            "excerpt" to clean(excerpt, MAX_EXCERPT),
            "details" to clean(details, MAX_DETAILS),
            "status" to "open"
        )
    }

    /** What an AI report carries: the question (when there was one) and the reply, nothing else. */
    fun aiExcerpt(reply: String, question: String = ""): String {
        val q = question.trim()
        val head = if (q.isEmpty()) "" else "Asked: ${q.take(600)}\n\n"
        return clean(head + "Reply: " + reply.trim(), MAX_EXCERPT)
    }
}

/**
 * People whose posts, comments and reading notes this person chose not to see. Kept on this phone only, as uid → the
 * name they showed when they were hidden (so the list in Profile can say who). Hiding is quiet: nobody is told.
 */
object HiddenPeople {
    const val MAX = 500
    const val MAX_NAME = 60

    fun parse(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(json)
            val out = LinkedHashMap<String, String>()
            o.keys().forEach { k -> if (k.isNotBlank() && out.size < MAX) out[k] = o.optString(k).take(MAX_NAME) }
            out
        } catch (_: Exception) { emptyMap() }
    }

    fun serialize(people: Map<String, String>): String {
        val o = JSONObject()
        people.forEach { (k, v) -> o.put(k, v.take(MAX_NAME)) }
        return o.toString()
    }

    /** Adds (or renames) one person; past [MAX] the ones hidden longest ago drop off first. */
    fun add(people: Map<String, String>, uid: String, name: String): Map<String, String> {
        if (uid.isBlank()) return people
        val out = LinkedHashMap(people)
        out.remove(uid)
        out[uid] = name.trim().ifBlank { "Someone" }.take(MAX_NAME)
        while (out.size > MAX) out.remove(out.keys.first())
        return out
    }

    fun remove(people: Map<String, String>, uid: String): Map<String, String> = people.filterKeys { it != uid }
}
