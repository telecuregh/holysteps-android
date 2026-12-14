package com.holysteps.app.data

import android.content.Context

/**
 * Freedom for teens (teen-13plus.md §4A, "Freedom (habits and addiction)"): a gentle, private version instead of the
 * adult journeys. The choices are Social media or scrolling, Gaming, Smoking or vaping, Pornography (shame-free copy),
 * Something else and Rather not say. Gambling, alcohol and drugs come under "Something else", with "talk to a parent
 * or a trusted adult" and the D6 danger line. No accountability partner, no hotline numbers, no counters shown to
 * anyone, nothing sent: the choice and the "steady days" stay on this phone.
 *
 * Scripture: KJV in English, Reina-Valera 1909 in Spanish (as the app shows it). [Verify the copy with a youth-ministry
 * and clinical reviewer, §4A.]
 */
object TeenFreedom {
    enum class Kind { SCROLLING, GAMING, VAPING, PORN, OTHER, PRIVATE }

    data class Guide(
        val label: String,
        val intro: String,
        val tryNow: List<String>,
        val verse: String,
        val verseRef: String,
        val prayer: String,
        /** Extra words for this choice (e.g. "Something else": substances and gambling go to a trusted adult). */
        val note: String = "",
    )

    /** An adult Freedom choice in Teen Mode: gambling, alcohol and drugs are "Something else" (§4A). */
    fun fromAdult(k: FreedomKind): Kind = when (k) {
        FreedomKind.SCROLLING -> Kind.SCROLLING
        FreedomKind.GAMING -> Kind.GAMING
        FreedomKind.SMOKING -> Kind.VAPING
        FreedomKind.PORN -> Kind.PORN
        FreedomKind.PRIVATE -> Kind.PRIVATE
        FreedomKind.GAMBLING, FreedomKind.ALCOHOL, FreedomKind.DRUGS, FreedomKind.OTHER -> Kind.OTHER
    }

    fun title(spanish: Boolean) = if (spanish) "Libertad" else "Freedom"
    fun about(spanish: Boolean) = if (spanish)
        "Ayuda privada para lo que te cuesta dejar. Nadie lo ve: se queda en este celular. Si un día fallas, no pasa nada. Vuelve a empezar."
    else "Private help with something that's hard to put down. Nobody sees this: it stays on this phone. If you slip, that's okay. Start again."
    fun pick(spanish: Boolean) = if (spanish) "¿Con qué quieres ayuda?" else "What would you like help with?"
    fun talk(spanish: Boolean) = if (spanish)
        "Podría ayudarte hablar con tu mamá, tu papá, un adulto de confianza, la enfermera o el consejero de tu escuela, o tu médico."
    else "It might help to talk to a parent, a trusted adult, a school nurse or counselor, or your doctor."
    fun danger(spanish: Boolean) = if (spanish) "Si alguna vez estás en peligro, comunícate con los servicios de emergencia de tu zona."
    else "If you're ever in danger, contact local emergency services."
    fun steady(spanish: Boolean) = if (spanish) "Hoy elegí algo diferente" else "I chose differently today"
    fun steadyCount(n: Int, spanish: Boolean) = if (spanish) "$n ${if (n == 1) "día" else "días"} eligiendo algo diferente. Solo tú lo ves."
    else "$n ${if (n == 1) "day" else "days"} of choosing differently. Only you see this."

    fun label(k: Kind, spanish: Boolean): String = guide(k, spanish).label

    fun guide(k: Kind, spanish: Boolean): Guide = if (spanish) es(k) else en(k)

    private fun en(k: Kind): Guide = when (k) {
        Kind.SCROLLING -> Guide("Social media or scrolling",
            "Apps are built to keep you scrolling, so it's not just you. A few small changes make it easier to stop when you want to.",
            listOf("Put the phone face down and take three slow breaths.", "Move the app off your home screen, or turn on Focus or Digital Wellbeing for it.",
                "Charge your phone outside your room at night.", "Swap one scroll for one chapter, a walk or a text to a friend you see in real life."),
            "Turn away mine eyes from beholding vanity; and quicken thou me in thy way.", "Psalm 119:37",
            "God, help me put this down when I want to. Fill the time with something good. Amen.")
        Kind.GAMING -> Guide("Gaming",
            "Games can be fun and good. The trouble starts when they take your sleep, your homework or your people. The goal is balance, not guilt.",
            listOf("Decide how long before you start, and set a timer.", "Stop at the end of a match, not in the middle of one.",
                "No games in the hour before bed.", "Do one thing first: homework, a walk, or a chore."),
            "So teach us to number our days, that we may apply our hearts unto wisdom.", "Psalm 90:12",
            "Lord, help me use my time well, and enjoy what's good without letting it run my day. Amen.")
        Kind.VAPING -> Guide("Smoking or vaping",
            "Nicotine is very addictive, and teen brains are still growing, so it hooks fast. Wanting to stop is a strong first step.",
            listOf("When the craving hits, wait ten minutes. It usually passes.", "Drink some water, chew gum, or go for a short walk.",
                "Stay away from the places and people you vape with, for now.", "Tell a parent, a school nurse or your doctor. They can help you quit, and it's their job to help, not to shame you."),
            "What? know ye not that your body is the temple of the Holy Ghost which is in you, which ye have of God, and ye are not your own?", "1 Corinthians 6:19",
            "God, my body is Yours. Give me strength for the next craving, and the courage to ask for help. Amen.")
        Kind.PORN -> Guide("Pornography",
            "Lots of teens see it, often before they ever went looking. Being curious about your body is normal, and you're not dirty or beyond help. God isn't ashamed of you. He wants you free.",
            listOf("When it pulls at you, leave the screen and go where other people are.", "Turn on SafeSearch and your phone's content filters, or ask a parent to help set them up.",
                "Keep your phone out of your room at night.", "Tell a trusted adult. It's hard to say, and it's the step that helps most."),
            "There is therefore now no condemnation to them which are in Christ Jesus, who walk not after the flesh, but after the Spirit.", "Romans 8:1",
            "Jesus, thank You that there's no condemnation in You. Guard my eyes and my heart, and help me start again today. Amen.",
            note = "If someone online asks you for photos or makes you uncomfortable, stop answering and tell a trusted adult right away.")
        Kind.OTHER -> Guide("Something else",
            "Whatever it is, you don't have to carry it alone. Small steps count.",
            listOf("Name it to God, honestly, in your own words.", "Think of when it usually happens, and plan one thing to do instead.",
                "Stay close to people who are good for you.", "Talk to a parent or a trusted adult."),
            "There hath no temptation taken you but such as is common to man: but God is faithful, who will not suffer you to be tempted above that ye are able; but will with the temptation also make a way to escape, that ye may be able to bear it.", "1 Corinthians 10:13",
            "God, You see what I'm dealing with. Show me the way out, and give me someone to talk to. Amen.",
            note = "If it's alcohol, drugs or gambling, please talk to a parent or a trusted adult soon. You're not in trouble for asking for help.")
        Kind.PRIVATE -> Guide("Rather not say",
            "That's okay. You don't have to name it here. God already knows, and He's for you.",
            listOf("Take three slow breaths and pray the prayer below.", "Get up and change where you are for ten minutes.",
                "Write one thing you're grateful for.", "When you're ready, talk to a parent or a trusted adult."),
            "Stand fast therefore in the liberty wherewith Christ hath made us free, and be not entangled again with the yoke of bondage.", "Galatians 5:1",
            "Lord, You know what I'm carrying. Help me stand firm today. Amen.")
    }

    private fun es(k: Kind): Guide = when (k) {
        Kind.SCROLLING -> Guide("Redes sociales o pasar el tiempo en el celular",
            "Las apps están hechas para que sigas deslizando, así que no eres solo tú. Unos cambios pequeños te ayudan a parar cuando quieres.",
            listOf("Pon el celular boca abajo y respira despacio tres veces.", "Quita la app de tu pantalla de inicio, o activa Concentración o Bienestar digital para ella.",
                "Carga tu celular fuera de tu cuarto en la noche.", "Cambia un rato en el celular por un capítulo, una caminata o un mensaje a un amigo que ves en persona."),
            "Aparta mis ojos, que no vean la vanidad; avívame en tu camino.", "Salmos 119:37",
            "Dios, ayúdame a dejar esto cuando quiero. Llena ese tiempo con algo bueno. Amén.")
        Kind.GAMING -> Guide("Videojuegos",
            "Los juegos pueden ser divertidos y buenos. El problema empieza cuando te quitan el sueño, las tareas o tu gente. La meta es el equilibrio, no la culpa.",
            listOf("Decide cuánto tiempo vas a jugar antes de empezar, y pon una alarma.", "Para al final de una partida, no a la mitad.",
                "Nada de juegos en la hora antes de dormir.", "Haz una cosa primero: la tarea, una caminata o una tarea de la casa."),
            "Enséñanos de tal modo a contar nuestros días, que traigamos al corazón sabiduría.", "Salmos 90:12",
            "Señor, ayúdame a usar bien mi tiempo y a disfrutar lo bueno sin que controle mi día. Amén.")
        Kind.VAPING -> Guide("Fumar o vapear",
            "La nicotina es muy adictiva, y el cerebro de un adolescente todavía está creciendo, así que engancha rápido. Querer dejarla es un gran primer paso.",
            listOf("Cuando venga el antojo, espera diez minutos. Casi siempre se pasa.", "Toma agua, masca chicle o sal a caminar un rato.",
                "Por ahora, aléjate de los lugares y las personas con las que vapeas.", "Díselo a tu mamá o tu papá, a la enfermera de la escuela o a tu médico. Te pueden ayudar a dejarlo, y su trabajo es ayudarte, no avergonzarte."),
            "¿O ignoráis que vuestro cuerpo es templo del Espíritu Santo, el cual está en vosotros, el cual tenéis de Dios, y que no sois vuestros?", "1 Corintios 6:19",
            "Dios, mi cuerpo es tuyo. Dame fuerza para el próximo antojo y valor para pedir ayuda. Amén.")
        Kind.PORN -> Guide("Pornografía",
            "Muchos adolescentes la ven, a veces sin haberla buscado. Tener curiosidad por tu cuerpo es normal, y no estás sucio ni sin remedio. Dios no se avergüenza de ti. Él te quiere libre.",
            listOf("Cuando te jale, deja la pantalla y ve a donde hay otras personas.", "Activa SafeSearch y los filtros de contenido de tu celular, o pídele a tu mamá o tu papá que te ayude a ponerlos.",
                "Deja tu celular fuera de tu cuarto en la noche.", "Cuéntaselo a un adulto de confianza. Cuesta decirlo, y es el paso que más ayuda."),
            "Ahora pues, ninguna condenación hay para los que están en Cristo Jesús, los que no andan conforme a la carne, mas conforme al espíritu.", "Romanos 8:1",
            "Jesús, gracias porque en ti no hay condenación. Cuida mis ojos y mi corazón, y ayúdame a empezar de nuevo hoy. Amén.",
            note = "Si alguien en internet te pide fotos o te hace sentir incómodo, deja de responder y díselo enseguida a un adulto de confianza.")
        Kind.OTHER -> Guide("Otra cosa",
            "Sea lo que sea, no tienes que cargarlo solo. Los pasos pequeños cuentan.",
            listOf("Díselo a Dios con sinceridad, con tus propias palabras.", "Piensa cuándo suele pasar, y planea una cosa que puedes hacer en su lugar.",
                "Quédate cerca de las personas que te hacen bien.", "Habla con tu mamá, tu papá o un adulto de confianza."),
            "No os ha tomado tentación, sino humana: mas fiel es Dios, que no os dejará ser tentados más de lo que podéis llevar; antes dará también juntamente con la tentación la salida, para que podáis aguantar.", "1 Corintios 10:13",
            "Dios, tú ves lo que estoy viviendo. Muéstrame la salida y dame a alguien con quien hablar. Amén.",
            note = "Si es alcohol, drogas o apuestas, por favor habla pronto con tu mamá, tu papá o un adulto de confianza. No estás en problemas por pedir ayuda.")
        Kind.PRIVATE -> Guide("Prefiero no decirlo",
            "Está bien. No tienes que decirlo aquí. Dios ya lo sabe, y está de tu lado.",
            listOf("Respira despacio tres veces y haz la oración de abajo.", "Levántate y cambia de lugar por diez minutos.",
                "Escribe una cosa por la que estás agradecido.", "Cuando estés listo, habla con tu mamá, tu papá o un adulto de confianza."),
            "Estad, pues, firmes en la libertad con que Cristo nos hizo libres, y no volváis otra vez a ser presos en el yugo de servidumbre.", "Gálatas 5:1",
            "Señor, tú sabes lo que cargo. Ayúdame a mantenerme firme hoy. Amén.")
    }

    // ── On this phone only ────────────────────────────────────────────────────

    private const val PREFS = "teen_freedom"
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun chosen(ctx: Context): Kind? = prefs(ctx).getString("kind", null)?.let { n -> Kind.entries.firstOrNull { it.name == n } }
    fun choose(ctx: Context, k: Kind?) { prefs(ctx).edit().apply { if (k == null) remove("kind") else putString("kind", k.name) }.apply() }

    /** Days the teen marked "I chose differently today" (each day once). Never a streak that can be lost. */
    fun steadyDays(ctx: Context): Int = prefs(ctx).getStringSet("days", emptySet())!!.size
    fun markSteady(ctx: Context, day: String) {
        val p = prefs(ctx)
        p.edit().putStringSet("days", p.getStringSet("days", emptySet())!! + day).apply()
    }
    fun steadyToday(ctx: Context, day: String): Boolean = day in prefs(ctx).getStringSet("days", emptySet())!!

    /** Removes everything Freedom keeps for a teen. */
    fun erase(ctx: Context) { prefs(ctx).edit().clear().apply() }
}
