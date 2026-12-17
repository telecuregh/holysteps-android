package com.holysteps.app.data

/**
 * The ONE list of words and phrases that mean someone may be thinking about suicide, self-harm or harming their baby
 * (English and Spanish). Every place that checks text uses [matches]: the AI chat, the journal, Testimony Wall posts
 * and comments, and Cycle Circle posts (see circlePostNeedsFlag). A match shows the private crisis card first, before
 * any AI reply or plan check. The iPhone app must carry the same list (keep the two in step).
 *
 * Text is lowercased, curly quotes made straight, accents removed and spaces collapsed before matching, so every entry
 * below is written without accents ("dano", "bebe"). Phrases that could also be everyday words ("kms" for kilometers,
 * "can't go on the trip", "will running hurt the baby?") are regexes in [PATTERNS], kept narrow on purpose.
 */
object CrisisWords {
    val WORDS = listOf(
        // English: direct
        "kill myself", "killing myself", "kill my self", "kil myself", "suicide", "suicidal", "suicid", "sucide", "suicde", "suiside",
        "self harm", "self-harm", "selfharm", "hurt myself", "hurting myself", "harm myself", "harming myself",
        "cut myself", "cutting myself", "hang myself", "want to die", "wanna die", "want to be dead", "wish i was dead", "wish i were dead",
        "end it all", "end my life", "ending my life", "end my own life", "take my life", "taking my life", "take my own life",
        "don't want to live", "dont want to live", "do not want to live", "don't want to be alive", "dont want to be alive",
        "do not want to be alive", "no reason to live", "nothing to live for", "better off dead", "overdose", "unalive", "sewerslide",
        // English: indirect
        "better off without me", "better off if i was gone", "better off if i were gone", "better off if i wasn't here",
        "better off if i weren't here", "no point living", "no point in living", "not worth living",
        "tired of living", "tired of being alive", "done with living", "want it all to end", "wish i was never born",
        "wish i were never born", "wish i had never been born", "wish i'd never been born", "sleep and never wake up",
        "sleep and not wake up", "don't want to wake up again", "dont want to wake up again", "don't want to wake up anymore",
        "dont want to wake up anymore", "don't want to be here anymore", "dont want to be here anymore",
        // Spanish
        "matarme", "suicidarme", "quitarme la vida", "me quiero morir", "quiero morirme", "quiero morir", "quisiera morir",
        "hacerme dano", "lastimarme", "autolesi", "acabar con todo", "acabar con mi vida", "terminar con mi vida",
        "no quiero vivir", "no quiero seguir viviendo", "no puedo seguir viviendo", "no quiero estar vivo", "no quiero estar viva",
        "no tengo razon para vivir", "nada por que vivir", "no vale la pena vivir", "mejor muerto", "mejor muerta",
        "desaparecer para siempre", "ojala estuviera muerto", "ojala estuviera muerta", "no quiero despertar nunca",
        "no quiero volver a despertar", "ojala no despertar", "dormir y no despertar", "ojala nunca hubiera nacido",
        "desearia no haber nacido",
    )

    /** Phrases that need word edges or context, so everyday words don't set them off. Matched on normalized text. */
    val PATTERNS = listOf(
        // "kms" (kill myself) after "to / gonna / i ..." or on its own at the start, never "5 kms" or "ten kms" walked.
        Regex("""(^|\b(to|gonna|wanna|will|might|should|just|ima|i|i'm|im) )kms\b"""),
        // "I can't go on" / "can't go on like this / anymore", but not "can't go on the trip".
        Regex("""\b(can't|cant|cannot|can not|no point( in)?) go(ing)? on( (anymore|any more|any longer|like this|living)\b|\s*([.!?,;…]|$))"""),
        Regex("""\bya no puedo (mas|seguir)\s*([.!?,;…]|$)"""),
        // Wanting to vanish or not wake up, said about oneself (not "I wish my acne would disappear").
        Regex("""\bi (just )?(want|wanna|need) to disappear forever\b|\bi wish i could (just )?disappear\b"""),
        Regex("""\b(wish|hope|want)( that)? i (wouldn't|won't|didn't|don't|do not|did not|would not|will not|never|would never) wake up\b"""),
        // Thoughts or urges about harming a baby or child, but not "is the gym going to hurt my baby?".
        Regex("""\b((want|wanted|wanting|wanna) to|urges? to|thoughts? (of|about)|thinking (of|about)|(afraid|scared|terrified) (that )?i('ll| will| might| would|'d)) (hurt|harm|hurting|harming|shake|shaking|smother|smothering) (my|the|our) (baby|babies|newborn|child|children|kids?)\b"""),
        Regex("""\b(quiero|ganas de|miedo de|pensamientos de|pienso en) (hacerle dano|hacer dano|lastimar|danar) a (mi|mis|el|la) (bebe|bebes|hijo|hija|hijos|nino|nina)\b"""),
        // "everyone would be better off." (the "... without me" form is in WORDS), but not "better off with a new car".
        Regex("""\b(everyone|everybody|my family|my kids|my children|my partner|the world)(?: would| will|'d)? be better off\s*([.!?,;…]|$)"""),
        Regex("""\b(estarian|estaran|estarias|estaria) mejor sin mi\b"""),
        // Wishing to die without the words above ("I want to give up and die", "I just want to die", "I deserve to die").
        Regex("""\b(give up and die|giving up and dying|just (want to|wanna) die|wish i could (just )?die|ready to die|let me die|i should (just )?die|i deserve to die|i'd rather (be dead|die)|id rather (be dead|die))\b"""),
        Regex("""\b(rendirme y morir|solo quiero morir|merezco morir|dejarme morir|prefiero (estar muerto|estar muerta|morir))\b"""),
    )

    /** Lowercase, straight quotes, no accents, single spaces. */
    internal fun normalize(text: String): String {
        val lower = text.lowercase(java.util.Locale.ROOT).replace('’', '\'').replace('‘', '\'')
        val plain = java.text.Normalizer.normalize(lower, java.text.Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "")
        return plain.replace(Regex("""\s+"""), " ")
    }

    fun matches(text: String): Boolean {
        if (text.isBlank()) return false
        val t = normalize(text)
        return WORDS.any { t.contains(it) } || PATTERNS.any { it.containsMatchIn(t) }
    }

    // The crisis card's words: the same in every country, no hotline names or numbers, the dialer opens empty.
    const val TITLE = "You don't have to carry this alone"
    const val ACT_NOW = "If you might act on these thoughts, call your local emergency number now."
    const val TRUSTED = "Reach someone you trust and tell them how you're feeling. Ask them to stay with you."
    const val CALL = "Call your local emergency number"
    const val SAFETY_PLAN = "Open my safety plan"
    /** Opens CrisisLine.DIRECTORY: an international directory of crisis lines by country, so the app names no number. */
    const val FIND_HELPLINE = "Find a helpline near you"
    const val FIND_HELPLINE_NOTE = "Opens an international directory of free, confidential crisis lines where you live."

    // Shown when a community post or comment has crisis words, before anything is posted (see CommunityCrisisDialog).
    const val COMMUNITY_HELD = "Nothing has been posted yet. Your words stay on this phone unless you choose to share them."
    const val COMMUNITY_SHARE = "Share it with the community"
    const val COMMUNITY_NOT_NOW = "Not now"
    /** The safety plan screen (on the phone only). */
    const val SAFETY_PLAN_ROUTE = "np_safety"

    /** The id of the local note the chat shows as a crisis card, before any AI reply. */
    const val CHAT_NOTE_ID_PREFIX = "local-crisis-"

    /** The reflection saved with a journal entry that matched and was not sent to the AI. */
    fun journalReflection(faith: Boolean): String =
        "Thank you for writing this down. $ACT_NOW $TRUSTED" +
            if (faith) "\n\n\"The LORD is near to those who have a broken heart, and saves those who have a crushed spirit.\" — Psalm 34:18" else ""
}
