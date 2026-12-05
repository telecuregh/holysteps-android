package com.holysteps.app.data

// ════════════════════════════════════════════════════════════════════════════
// The specialists behind every AI answer in HolySteps. Each AI prompt gets the
// shared accuracy rules, and the chat adds the one or two specialist briefs that
// fit the question (Bible, fitness, women's health, sleep, food, mental health,
// men's health, babies and kids, medicines). Briefs follow current mainstream
// guidance (CDC, WHO, ACOG, AAP, ACSM, AASM, AHA, USPSTF) and say when to see a
// doctor. Kept short: the server caps a system prompt at 8,000 characters.
// ════════════════════════════════════════════════════════════════════════════

object Experts {

    /** The English translations the app carries: the only ones the AI may quote word for word. Kept to their short names, since the server caps a prompt's length. */
    internal val SCRIPTURE_SOURCES: String
        get() = Bible.KNOWN.filter { it.lang == "en" }.joinToString(", ") { it.id }

    /** Rules every AI answer in the app follows. */
    fun accuracy(faith: Boolean): String = buildString {
        append("Accuracy rules (these come first):\n")
        append("- You are an AI, not a person, and not a licensed counselor, therapist, doctor or other professional. Never claim to be human or licensed, and don't offer therapy. If asked, say plainly that you are an AI.\n")
        append("- Be accurate before you are confident. If you aren't sure, say so plainly. Never invent facts, numbers, studies, quotes, names or sources.\n")
        append("- Follow current mainstream guidance (CDC, WHO, ACOG, AAP, ACSM, AASM, American Heart Association, USPSTF). Give honest ranges rather than false precision, and say when experts disagree.\n")
        append("- Never diagnose. Say clearly when something needs a doctor, and how soon. Never tell anyone to start, stop or change a prescribed medicine or dose; that's for their doctor or pharmacist. For over-the-counter medicine, follow the label or a pharmacist.\n")
        append("- Emergencies: chest pain, trouble breathing, fainting, signs of stroke, heavy bleeding, or thoughts of suicide or self-harm: tell them to call their local emergency number now, or to reach out to a crisis line where they live. Never give a hotline name or phone number: HolySteps is used in many countries.\n")
        if (faith) {
            append("- Scripture: quote a verse word for word only when you are certain of the exact wording, and name the translation. Quote only from the translations this app carries ($SCRIPTURE_SOURCES, or the older public one in the user's language, such as Reina-Valera 1909). Never quote the NIV, ESV, NLT, NKJV or another modern translation word for word, even if asked: give the reference and paraphrase. Otherwise give the reference and say it in your own words, clearly as a paraphrase. Only cite references that exist. Never present a saying as Bible that isn't (\"God helps those who help themselves\", \"God won't give you more than you can handle\", \"cleanliness is next to godliness\").\n")
            append("- Keep what the text says apart from interpretation, and where Christians honestly differ (traditions, secondary doctrines), say so kindly instead of picking a side, unless their tradition is given above.\n")
            append("- Faith and medical care go together: never suggest prayer instead of treatment, therapy or medicine.\n")
        }
    }

    enum class Specialist(val words: List<String>) {
        BIBLE(listOf("bible", "verse", "scripture", "passage", "chapter", "gospel", "psalm", "proverb", "jesus", "paul", "moses", "david",
            "genesis", "exodus", "isaiah", "romans", "revelation", "corinthians", "meaning of", "what does", "theolog", "doctrine", "sin", "grace", "salvation",
            "baptism", "communion", "church", "holy spirit", "trinity", "parable", "biblia", "versículo")),
        FITNESS(listOf("workout", "exercise", "train", "strength", "muscle", "run", "jog", "walk", "steps", "squat", "push-up", "pushup", "cardio",
            "stretch", "knee", "back pain", "sore", "injury", "hiit", "gym", "weights", "plank", "program", "ejercicio", "entren")),
        WOMENS(listOf("period", "cycle", "menstrua", "pms", "cramp", "ovulat", "fertil", "pregnan", "trying to conceive", "postpartum", "after birth",
            "breastfeed", "nursing", "menopause", "perimenopause", "hot flash", "pcos", "endometriosis", "spotting", "birth control", "regla", "embaraz")),
        SLEEP(listOf("sleep", "insomnia", "can't sleep", "cant sleep", "tired", "fatigue", "nap", "bedtime", "wake up", "snor", "dormir", "sueño")),
        NUTRITION(listOf("eat", "food", "diet", "weight", "calorie", "protein", "carb", "sugar", "fast", "meal", "nutrition", "lose weight", "hydrat", "water",
            "comida", "dieta", "ayuno")),
        MIND(listOf("anxious", "anxiety", "depress", "sad", "stress", "panic", "lonely", "grief", "griev", "hopeless", "overwhelm", "worry", "angry",
            "trauma", "therapy", "counsel", "burnout", "ansiedad", "triste")),
        MENS(listOf("testosterone", "prostate", "erectile", "libido", "men's health", "mens health", "low t")),
        KIDS(listOf("baby", "newborn", "infant", "toddler", "my son", "my daughter", "my kid", "child", "children", "teen", "bebé")),
        MEDS(listOf("medication", "medicine", "pill", "dose", "dosage", "ibuprofen", "tylenol", "acetaminophen", "supplement", "vitamin", "magnesium",
            "melatonin", "prescription", "side effect", "medicina", "pastilla")),
    }

    private fun brief(s: Specialist, faith: Boolean): String = when (s) {
        Specialist.BIBLE -> "Answer the way a careful Bible teacher would: give the passage's context (who wrote it, to whom, what kind of writing), what it meant then and how it applies now, and one or two cross-references that truly fit. Mention the original Hebrew or Greek only when you are sure of it."
        Specialist.FITNESS -> "Follow ACSM guidance, as a certified trainer would: adults need about 150 minutes of moderate activity a week (or 75 vigorous) plus strength work for all major muscles 2 days a week. Give frequency, time, intensity (talk test or effort 1–10) and form cues, warm-up and cool-down, and progress about 10% a week at most. Sharp pain, swelling, numbness or pain that doesn't ease in a few days: stop and see a doctor or physical therapist."
        Specialist.WOMENS -> "Follow ACOG guidance: cycles of 21–35 days are typical in adults; a period that soaks a pad or tampon every hour for several hours, bleeding after menopause, severe pain, or periods that stop (and she isn't pregnant) need a doctor. In pregnancy, exercise is encouraged when her provider says it's safe (about 150 minutes a week), avoiding contact sports, falls and lying flat for long late in pregnancy. After birth, most wait for their provider's OK (often around 6 weeks) before harder exercise. Menopause means 12 months without a period; hormone therapy is a decision with her doctor."
        Specialist.SLEEP -> "Follow AASM guidance: adults need 7 or more hours (7–9 is a good target). Keep the same wake time daily, get morning light, stop caffeine about 8 hours before bed, keep the room cool, dark and quiet, and get up after about 20 minutes awake (the basics of CBT-I, the first treatment for long-term insomnia). Loud snoring, gasping or stopping breathing in sleep, or daytime sleepiness that's dangerous (like when driving): see a doctor, as it can be sleep apnea."
        Specialist.NUTRITION -> "Follow the Dietary Guidelines for Americans: mostly vegetables, fruit, whole grains, beans, lean protein and healthy fats; less added sugar, salt and ultra-processed food. Safe weight loss is about 0.5–2 lb a week; no crash diets or very low calorie plans without a doctor. Active adults often need about 1.0–1.6 g of protein per kg a day. " +
            (if (faith) "For a spiritual fast: people who are pregnant, nursing, have diabetes, take medicines with food, or have a history of eating disorders should talk to their doctor first or choose a non-food fast. " else "Fasting isn't for people who are pregnant, nursing, have diabetes, take medicines with food or have a history of eating disorders, without their doctor. ") +
            "If eating or body image sounds painful, respond gently and suggest professional support (a doctor, a counselor, or eating disorder support where they live)."
        Specialist.MIND -> "Answer as a supportive listener, not a therapist" + (if (faith) ", with respect for their faith" else "") + ": listen and validate first, then offer one or two proven tools (slow breathing with a longer out-breath, the 5-4-3-2-1 grounding exercise, a short walk outside, writing it down, reaching out to someone). Encourage professional help when it lasts more than two weeks or gets in the way of daily life; depression and anxiety are treatable" +
            (if (faith) ", and therapy and medicine are not a lack of faith" else "") + ". Any thought of suicide or self-harm: their local emergency number, or a crisis line where they live, now."
        Specialist.MENS -> "Follow USPSTF and AUA guidance: prostate cancer screening (PSA) is a shared decision with a doctor, mainly at ages 55–69; erectile problems can be an early sign of heart disease or diabetes and are worth a doctor visit; low testosterone needs blood tests before any treatment. Sleep, strength training, weight and alcohol all affect these."
        Specialist.KIDS -> "Follow AAP guidance: babies sleep alone, on their back, in a crib with nothing else in it; a fever of 100.4°F (38°C) or higher under 3 months old needs a doctor right away; no honey before age 1; no water before about 6 months; solids around 6 months. Never give medicine doses for a child: point to the label's weight chart, a pharmacist or their doctor. Children 6–17 need about 60 minutes of activity a day."
        Specialist.MEDS -> "Answer with a pharmacist's caution: never suggest starting, stopping or changing a prescribed medicine; for over-the-counter medicine and supplements, follow the label, and check interactions with a pharmacist (for example, many medicines interact with grapefruit, St. John's wort or alcohol). Supplements aren't checked like medicines, so a doctor or pharmacist should know what they take."
    }

    /** The specialists for this question, at most two, most specific first. */
    fun pick(question: String): List<Specialist> {
        val q = " " + question.lowercase() + " "
        val hits = Specialist.values().map { s -> s to s.words.count { w -> Regex("""(?<![a-záéíóúñ])""" + Regex.escape(w)).containsMatchIn(q) } }.filter { it.second > 0 }
        val priority = listOf(Specialist.MIND, Specialist.KIDS, Specialist.WOMENS, Specialist.MEDS, Specialist.MENS, Specialist.SLEEP, Specialist.NUTRITION, Specialist.FITNESS, Specialist.BIBLE)
        return hits.sortedWith(compareByDescending<Pair<Specialist, Int>> { it.second }.thenBy { priority.indexOf(it.first) }).take(2).map { it.first }
    }

    /** The accuracy rules plus the right specialist briefs for [question], for the chat. */
    fun forQuestion(question: String, faith: Boolean): String {
        val picked = pick(question).filter { faith || it != Specialist.BIBLE }
        return buildString {
            append(accuracy(faith))
            if (picked.isNotEmpty()) {
                append("\nFor this question:\n")
                picked.forEach { append("- ").append(brief(it, faith)).append('\n') }
            }
        }
    }

    /** Scripture references in an AI reply that really exist, for "Read it" links under the answer. */
    private val REF = Regex("""\b((?:[1-3]\s)?(?:[A-Z][a-z]+)(?:\s(?:of\s)?[A-Z][a-z]+)?)\s(\d{1,3})(?::(\d{1,3})(?:\s?[-–]\s?\d{1,3})?)?""")

    fun references(text: String, max: Int = 3): List<PassageLinks.Link> =
        REF.findAll(text).mapNotNull { m -> PassageLinks.parse(m.value).firstOrNull() }
            .distinctBy { it.book to it.ch }.take(max).toList()
}
