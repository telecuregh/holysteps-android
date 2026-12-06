package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// "Pray about…": a guide for praying about a specific need, for yourself or for someone by name.
// Each topic: verses to pray (KJV, public domain), short prompts, and a written prayer in two forms. The
// "for someone" form uses {name} and avoids he/she, so it fits anyone. Generated from the KJV text the app
// downloads, so every verse is quoted exactly; the prayers are HolySteps' own.
// ═══════════════════════════════════════════════════════════════════════════════

object PrayerGuide {
    data class Verse(val book: String, val ch: Int, val from: Int, val to: Int, val text: String) {
        val ref: String get() = "${if (book == "Psalms") "Psalm" else book} $ch:$from${if (to > from) "–$to" else ""}"
    }

    data class Topic(
        val id: String, val emoji: String, val title: String, val keywords: String,
        val verses: List<Verse>, val prompts: List<String>,
        val forMe: String, val forOther: String
    ) {
        /** The prayer, worded for [name] when one is given, otherwise for the person praying. */
        fun prayer(name: String?): String = name?.trim()?.takeIf { it.isNotEmpty() }?.let { n -> com.holysteps.app.i18n.tr(forOther).replace("{name}", n) } ?: com.holysteps.app.i18n.tr(forMe)
    }

    /** The most a name can be (it's only ever shown and spoken on this phone, or in a message the person sends). */
    const val MAX_NAME = 40

    /** What Grace says in place of a typed name: names can't be recorded in advance. */
    const val STAND_IN = "the one I'm praying for"

    /** The lines Grace reads for [t], in order: each verse with its reference, then the prayer. [translate] is the app's translation. */
    fun spokenLines(t: Topic, forSomeone: Boolean, translate: (String) -> String = { it }, spanish: Boolean = false): List<String> =
        t.verses.map { v -> translate(v.text) + " " + v.ref.replace("–", if (spanish) " a " else " to ") + "." } +
            translate(if (forSomeone) t.forOther else t.forMe).replace("{name}", STAND_IN)

    val TOPICS: List<Topic> = listOf(
        Topic(
            "healing", "🩺", "Sickness and healing", "sick ill illness disease health cancer hospital diagnosis recovery healing pain fever covid",
            listOf(
            Verse("Jeremiah", 17, 14, 14, "Heal me, O Lord, and I shall be healed; save me, and I shall be saved: for thou art my praise."),
            Verse("Psalms", 41, 3, 3, "The Lord will strengthen him upon the bed of languishing: thou wilt make all his bed in his sickness."),
            Verse("James", 5, 15, 15, "And the prayer of faith shall save the sick, and the Lord shall raise him up; and if he have committed sins, they shall be forgiven him.")
            ),
            listOf("Tell God plainly what is wrong and what you are afraid of.", "Ask for healing, and for strength while you wait.", "Thank Him for the doctors, nurses and people who care."),
            "Lord Jesus, You are the healer, and nothing about my body is hidden from You. You know this sickness, the pain and the fear that comes with it. I ask You to heal me. Give wisdom to everyone caring for me and let the treatment work. While I wait, hold me steady and keep my heart from despair. Let me feel Your nearness in the long hours. I trust You with my body and my life. In Jesus' name, amen.",
            "Lord Jesus, You are the healer, and I bring {name} to You now. You know this sickness, the pain and the fear that comes with it. Please heal {name}. Give wisdom to every doctor and nurse, and let the treatment work. Strengthen {name} through each day and night, and comfort everyone who loves {name}. Let {name} feel Your nearness right now. We trust You with {name}'s life. In Jesus' name, amen."
        ),
        Topic(
            "surgery", "🏥", "Surgery or a hospital stay", "surgery operation hospital procedure doctors anesthesia icu",
            listOf(
            Verse("Isaiah", 41, 10, 10, "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee; yea, I will uphold thee with the right hand of my righteousness."),
            Verse("Psalms", 73, 26, 26, "My flesh and my heart faileth: but God is the strength of my heart, and my portion for ever."),
            Verse("2 Corinthians", 12, 9, 9, "And he said unto me, My grace is sufficient for thee: for my strength is made perfect in weakness. Most gladly therefore will I rather glory in my infirmities, that the power of Christ may rest upon me.")
            ),
            listOf("Name the day and the procedure.", "Pray for the surgeons, nurses and everyone in the room.", "Ask for peace before, and a good recovery after."),
            "Father, I place this surgery in Your hands. Guide the surgeons and every person caring for me, steady their hands and sharpen their minds. Take away my fear and give me Your peace as I go in. Protect me from complications and give my body a strong, quick recovery. When I am weak, let Your strength carry me. Thank You that You are with me in every room I enter. In Jesus' name, amen.",
            "Father, I place {name}'s surgery in Your hands. Guide the surgeons and every person caring for {name}; steady their hands and sharpen their minds. Take away fear and give {name} Your peace before it begins. Protect {name} from complications and bring a strong, quick recovery. Comfort the family as they wait. Thank You that You are with {name} in every room. In Jesus' name, amen."
        ),
        Topic(
            "grief", "🕊️", "Grief and loss", "grief loss death died funeral mourning grieving miscarriage bereavement widow sorrow",
            listOf(
            Verse("Psalms", 34, 18, 18, "The Lord is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit."),
            Verse("Matthew", 5, 4, 4, "Blessed are they that mourn: for they shall be comforted."),
            Verse("Revelation", 21, 4, 4, "And God shall wipe away all tears from their eyes; and there shall be no more death, neither sorrow, nor crying, neither shall there be any more pain: for the former things are passed away.")
            ),
            listOf("Say the name of the one you lost, and tell God what you miss.", "It's all right to bring God your questions and your tears.", "Ask for comfort for today, not all the answers."),
            "Lord, my heart is broken. You promised to be close to the brokenhearted, so please be close to me now. You know how much I loved them and how much I miss them. Hold me in the waves of sorrow, in the quiet moments and the hard days. Thank You for the gift of the life we shared. Give me comfort for today and hope for what is to come, when You will wipe away every tear. In Jesus' name, amen.",
            "Lord, {name}'s heart is broken. You promised to be close to the brokenhearted, so please be close to {name} now. You know the love and the loss {name} carries. Hold {name} in the waves of sorrow, in the quiet moments and the hard days. Surround {name} with people who care, and give comfort for today and hope for what is to come, when You will wipe away every tear. In Jesus' name, amen."
        ),
        Topic(
            "anxiety", "🌊", "Anxiety and worry", "anxiety anxious worry worried fear panic stress nervous overthinking",
            listOf(
            Verse("Philippians", 4, 6, 7, "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God. And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus."),
            Verse("1 Peter", 5, 7, 7, "Casting all your care upon him; for he careth for you."),
            Verse("Matthew", 6, 34, 34, "Take therefore no thought for the morrow: for the morrow shall take thought for the things of itself. Sufficient unto the day is the evil thereof.")
            ),
            listOf("Name each worry, one at a time, and hand it to God.", "Breathe slowly while you pray.", "Thank Him for one thing that is good today."),
            "Father, my mind is racing and my heart is heavy with worry. You told me to cast all my cares on You, so I give them to You now, one by one. Replace my anxious thoughts with Your peace, the peace that guards my heart and mind. Help me take today one step at a time and leave tomorrow with You. Thank You that You care for me more than I can know. In Jesus' name, amen.",
            "Father, {name} is carrying so much worry right now. You told us to cast our cares on You, so I bring {name}'s cares to You. Quiet {name}'s racing thoughts and fill {name} with Your peace, the peace that guards the heart and mind. Help {name} take today one step at a time. Let {name} know how deeply You care. In Jesus' name, amen."
        ),
        Topic(
            "depression", "🌧️", "Heaviness and depression", "depression depressed sad hopeless empty heavy dark tired numb low",
            listOf(
            Verse("Psalms", 42, 11, 11, "Why art thou cast down, O my soul? and why art thou disquieted within me? hope thou in God: for I shall yet praise him, who is the health of my countenance, and my God."),
            Verse("Psalms", 40, 1, 2, "To the chief Musician, A Psalm of David. I waited patiently for the Lord; and he inclined unto me, and heard my cry. He brought me up also out of an horrible pit, out of the miry clay, and set my feet upon a rock, and established my goings."),
            Verse("Matthew", 11, 28, 28, "Come unto me, all ye that labour and are heavy laden, and I will give you rest.")
            ),
            listOf("Tell God honestly how you feel, even if it's numb or angry.", "Ask Him for one small step you can take today.", "Think of one person you could reach out to."),
            "Lord, I feel heavy and worn out, and some days I can't find hope. You see me here. Lift me out of this pit like You lifted David, and set my feet on solid ground. Give me strength for one small step today, and bring people who can help me. Remind me that I am loved by You, even when I can't feel it. I put my hope in You again. In Jesus' name, amen.",
            "Lord, {name} feels heavy and worn out, and some days hope is hard to find. You see {name}. Lift {name} out of this pit and set {name}'s feet on solid ground. Give {name} strength for one small step today, and bring good help and good friends close. Remind {name} that You love {name}, even when it's hard to feel. In Jesus' name, amen."
        ),
        Topic(
            "finding_work", "💼", "Finding work", "job work unemployed interview career hiring application employment business",
            listOf(
            Verse("Proverbs", 16, 3, 3, "Commit thy works unto the Lord, and thy thoughts shall be established."),
            Verse("Psalms", 90, 17, 17, "And let the beauty of the Lord our God be upon us: and establish thou the work of our hands upon us; yea, the work of our hands establish thou it."),
            Verse("Philippians", 4, 19, 19, "But my God shall supply all your need according to his riches in glory by Christ Jesus.")
            ),
            listOf("Name the jobs or interviews in front of you.", "Ask for open doors and favor with the people deciding.", "Pray for provision while you wait."),
            "Father, I need work, and You know exactly what I need. I commit my plans to You. Open the right doors and close the wrong ones. Give me favor in every application and interview, and help me show what I can do with confidence. Provide for me and my family while I wait, and keep me from fear. Let the work of my hands be blessed by You. In Jesus' name, amen.",
            "Father, {name} needs work, and You know exactly what {name} needs. I commit {name}'s plans to You. Open the right doors and close the wrong ones. Give {name} favor in every application and interview, and confidence to shine. Provide for {name} and the family while they wait, and keep them from fear. In Jesus' name, amen."
        ),
        Topic(
            "work_stress", "🗂️", "Stress at work", "work stress boss coworker workplace burnout deadline overworked tired job pressure",
            listOf(
            Verse("Colossians", 3, 23, 23, "And whatsoever ye do, do it heartily, as to the Lord, and not unto men;"),
            Verse("Psalms", 55, 22, 22, "Cast thy burden upon the Lord, and he shall sustain thee: he shall never suffer the righteous to be moved."),
            Verse("Isaiah", 40, 31, 31, "But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.")
            ),
            listOf("Name what is weighing on you at work.", "Ask for wisdom for one conversation or task.", "Pray for the people you work with, even the hard ones."),
            "Lord, work feels heavy right now. I hand You the pressure, the deadlines and the hard conversations. Give me wisdom for each task and grace with the people around me. Help me work with honesty and care, as if for You. When I am tired, renew my strength. Show me where to set limits, and give me rest when the day is done. In Jesus' name, amen.",
            "Lord, work feels heavy for {name} right now. I hand You the pressure, the deadlines and the hard conversations {name} is facing. Give {name} wisdom for each task and grace with the people around. When {name} is tired, renew {name}'s strength, and give {name} real rest when the day is done. In Jesus' name, amen."
        ),
        Topic(
            "money", "💵", "Money worries", "money debt bills rent finances provision broke budget loan mortgage poverty",
            listOf(
            Verse("Matthew", 6, 33, 33, "But seek ye first the kingdom of God, and his righteousness; and all these things shall be added unto you."),
            Verse("Hebrews", 13, 5, 5, "Let your conversation be without covetousness; and be content with such things as ye have: for he hath said, I will never leave thee, nor forsake thee."),
            Verse("Psalms", 37, 25, 25, "I have been young, and now am old; yet have I not seen the righteous forsaken, nor his seed begging bread.")
            ),
            listOf("Tell God the exact bills and amounts that worry you.", "Ask for provision, and wisdom to manage what you have.", "Thank Him for what He has already provided."),
            "Father, I'm worried about money, and You know every bill in front of me. You promised never to leave me or forsake me, so I bring You my needs. Provide what my family needs today. Give me wisdom to manage what I have, open doors of income, and free me from the grip of fear and debt. Help me seek You first and trust You with the rest. In Jesus' name, amen.",
            "Father, {name} is worried about money, and You know every need in front of {name}. You promised never to leave us or forsake us. Provide what {name} needs today. Give {name} wisdom, open doors of income, and free {name} from the grip of fear and debt. Let {name} see Your faithfulness in a real way this week. In Jesus' name, amen."
        ),
        Topic(
            "marriage", "💍", "Marriage", "marriage husband wife spouse divorce conflict love relationship couple",
            listOf(
            Verse("Ecclesiastes", 4, 12, 12, "And if one prevail against him, two shall withstand him; and a threefold cord is not quickly broken."),
            Verse("Ephesians", 4, 2, 3, "With all lowliness and meekness, with longsuffering, forbearing one another in love; Endeavouring to keep the unity of the Spirit in the bond of peace."),
            Verse("1 Corinthians", 13, 7, 7, "Beareth all things, believeth all things, hopeth all things, endureth all things.")
            ),
            listOf("Thank God for something good in your spouse.", "Name the hard thing honestly.", "Ask what you can do, not only what they should do."),
            "Lord, I bring You my marriage. You know what is good between us and what is hurting. Be the third strand that holds us together. Give us patience, humility and kindness toward each other. Heal what is broken and help us forgive quickly. Show me how to love my spouse well today. Let our home be a place of peace. In Jesus' name, amen.",
            "Lord, I bring You {name}'s marriage. You know what is good and what is hurting. Be the third strand that holds them together. Give them patience, humility and kindness toward each other. Heal what is broken and help them forgive. Let their home be a place of peace. In Jesus' name, amen."
        ),
        Topic(
            "children", "👶", "Children", "children kids son daughter child parenting teenager baby family",
            listOf(
            Verse("Proverbs", 22, 6, 6, "Train up a child in the way he should go: and when he is old, he will not depart from it."),
            Verse("Isaiah", 54, 13, 13, "And all thy children shall be taught of the Lord; and great shall be the peace of thy children."),
            Verse("Numbers", 6, 24, 26, "The Lord bless thee, and keep thee: The Lord make his face shine upon thee, and be gracious unto thee: The Lord lift up his countenance upon thee, and give thee peace.")
            ),
            listOf("Name each child and one thing they need.", "Pray for their friends, school and safety.", "Ask for wisdom and patience as a parent."),
            "Father, thank You for my children. I place each of them in Your hands. Keep them safe, guide their hearts and draw them close to You. Give them good friends and a love for what is right. Give me wisdom, patience and joy as I raise them. Bless them and keep them, and make Your face shine on them. In Jesus' name, amen.",
            "Father, thank You for {name}. I place {name} in Your hands. Keep {name} safe, guide {name}'s heart and draw {name} close to You. Give {name} good friends and a love for what is right. Bless {name} and keep {name}, and make Your face shine on {name}. In Jesus' name, amen."
        ),
        Topic(
            "pregnancy", "🤰", "Pregnancy and waiting for a child", "pregnancy pregnant baby fertility trying to conceive ivf birth labor delivery waiting",
            listOf(
            Verse("Psalms", 139, 13, 14, "For thou hast possessed my reins: thou hast covered me in my mother’s womb. I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well."),
            Verse("1 Samuel", 1, 27, 27, "For this child I prayed; and the Lord hath given me my petition which I asked of him:"),
            Verse("Lamentations", 3, 25, 26, "The Lord is good unto them that wait for him, to the soul that seeketh him. It is good that a man should both hope and quietly wait for the salvation of the Lord.")
            ),
            listOf("Tell God the longing or the worry on your heart.", "Pray for health for mother and baby.", "Ask for peace in the waiting."),
            "Lord, You knit every life together, and You know the longing and the hopes in my heart. I bring You this season. Give health and strength, and protect every step. In the waiting, keep my heart from fear and fill me with Your peace. Whatever comes, hold me close and help me trust Your love. In Jesus' name, amen.",
            "Lord, You knit every life together, and You know the hopes in {name}'s heart. I bring You this season for {name}. Give health and strength, and protect every step of this journey. In the waiting, keep {name}'s heart from fear and fill {name} with Your peace. In Jesus' name, amen."
        ),
        Topic(
            "exams", "📚", "Exams and studies", "exam test school college university study studies grades finals school work student",
            listOf(
            Verse("James", 1, 5, 5, "If any of you lack wisdom, let him ask of God, that giveth to all men liberally, and upbraideth not; and it shall be given him."),
            Verse("Proverbs", 2, 6, 6, "For the Lord giveth wisdom: out of his mouth cometh knowledge and understanding."),
            Verse("Philippians", 4, 13, 13, "I can do all things through Christ which strengtheneth me.")
            ),
            listOf("Name the exam or assignment and the day it's due.", "Ask for focus, memory and calm.", "Pray to do your best, and to trust God with the result."),
            "Father, You give wisdom generously to anyone who asks, so I'm asking. Help me focus while I study and remember what I've learned. Calm my nerves before and during the exam, and help me think clearly. Help me work hard and do my best, and then leave the results with You. Thank You that my worth is in You, not in a grade. In Jesus' name, amen.",
            "Father, You give wisdom generously to anyone who asks, so I ask for {name}. Help {name} focus while studying and remember what was learned. Calm {name}'s nerves and help {name} think clearly in the exam. Let {name} do their best and rest in You for the results. In Jesus' name, amen."
        ),
        Topic(
            "travel", "✈️", "Travel and safety", "travel trip journey flight drive road safety vacation moving",
            listOf(
            Verse("Psalms", 121, 7, 8, "The Lord shall preserve thee from all evil: he shall preserve thy soul. The Lord shall preserve thy going out and thy coming in from this time forth, and even for evermore."),
            Verse("Joshua", 1, 9, 9, "Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the Lord thy God is with thee whithersoever thou goest."),
            Verse("Isaiah", 43, 2, 2, "When thou passest through the waters, I will be with thee; and through the rivers, they shall not overflow thee: when thou walkest through the fire, thou shalt not be burned; neither shall the flame kindle upon thee.")
            ),
            listOf("Name the trip: where, when and who is going.", "Pray for safety on the road, in the air or on the water.", "Ask God to watch over home while you're away."),
            "Lord, I'm setting out, and I ask You to go with me. Watch over my going out and my coming in. Keep me safe on every road and in every place I stay. Give me alertness, patience and good judgment, and protect the people traveling with me. Watch over my home and family while I'm away, and bring me back safely. In Jesus' name, amen.",
            "Lord, {name} is setting out, and I ask You to go with {name}. Watch over {name}'s going out and coming in. Keep {name} safe on every road and in every place {name} stays, and protect everyone traveling along. Bring {name} home safely. In Jesus' name, amen."
        ),
        Topic(
            "addiction", "⛓️", "Addiction and freedom", "addiction addicted alcohol drinking drugs porn gambling smoking recovery relapse sober habit",
            listOf(
            Verse("John", 8, 36, 36, "If the Son therefore shall make you free, ye shall be free indeed."),
            Verse("1 Corinthians", 10, 13, 13, "There hath no temptation taken you but such as is common to man: but God is faithful, who will not suffer you to be tempted above that ye are able; but will with the temptation also make a way to escape, that ye may be able to bear it."),
            Verse("2 Corinthians", 5, 17, 17, "Therefore if any man be in Christ, he is a new creature: old things are passed away; behold, all things are become new.")
            ),
            listOf("Be honest with God about the struggle and the triggers.", "Ask for strength for today only.", "Think of one person you can tell or call."),
            "Lord Jesus, You came to set the captives free, and I need Your freedom. You know this struggle and how often I've tried. I don't want to hide it from You. Break its hold on me. Give me strength for today, show me the way out when temptation comes, and bring people who can walk with me. Thank You that in You I am a new creation, and You are not done with me. In Jesus' name, amen.",
            "Lord Jesus, You came to set the captives free, and I ask for {name}'s freedom. Break the hold this addiction has on {name}. Give {name} strength for today and a way out when temptation comes. Surround {name} with people who will walk alongside. Help {name} believe that in You there is a new beginning. Give me patience and love as I stand with {name}. In Jesus' name, amen."
        ),
        Topic(
            "loved_ones_faith", "✝️", "A loved one's faith", "salvation saved faith unbeliever prodigal backslidden church god believe family friend",
            listOf(
            Verse("2 Peter", 3, 9, 9, "The Lord is not slack concerning his promise, as some men count slackness; but is longsuffering to us-ward, not willing that any should perish, but that all should come to repentance."),
            Verse("Acts", 16, 31, 31, "And they said, Believe on the Lord Jesus Christ, and thou shalt be saved, and thy house."),
            Verse("Ezekiel", 36, 26, 26, "A new heart also will I give you, and a new spirit will I put within you: and I will take away the stony heart out of your flesh, and I will give you an heart of flesh.")
            ),
            listOf("Name the person and what you long for them to know about God.", "Pray for open eyes and a soft heart.", "Ask God how you can love them well."),
            "Father, I bring You the people I love who don't know You yet. You are patient, not wanting anyone to perish. Open their eyes to Your love, soften their hearts and draw them to Jesus. Send people into their lives who will show them who You are. Help me love them well and live what I believe. In Jesus' name, amen.",
            "Father, I bring {name} to You. You are patient, not wanting anyone to perish. Open {name}'s eyes to Your love, soften {name}'s heart and draw {name} to Jesus. Send people into {name}'s life who will show who You are, and help me love {name} well. In Jesus' name, amen."
        ),
        Topic(
            "decision", "🧭", "A hard decision", "decision choice guidance direction wisdom confused crossroads move calling",
            listOf(
            Verse("Proverbs", 3, 5, 6, "Trust in the Lord with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths."),
            Verse("Psalms", 32, 8, 8, "I will instruct thee and teach thee in the way which thou shalt go: I will guide thee with mine eye."),
            Verse("Isaiah", 30, 21, 21, "And thine ears shall hear a word behind thee, saying, This is the way, walk ye in it, when ye turn to the right hand, and when ye turn to the left.")
            ),
            listOf("Lay out the choices in front of you.", "Ask God for wisdom, and listen for a while.", "Pray for peace about the right path."),
            "Lord, I'm at a crossroads and I don't know which way to go. I trust You more than my own understanding. Show me the path You have for me. Give me wisdom, wise counsel and Your peace about the right choice, and make me uneasy about the wrong one. Help me follow You, even when it's hard. In Jesus' name, amen.",
            "Lord, {name} is at a crossroads and needs Your guidance. Help {name} trust You more than human understanding. Show {name} the path You have, and give {name} wisdom, wise counsel and peace about the right choice. In Jesus' name, amen."
        ),
        Topic(
            "loneliness", "🤝", "Loneliness", "lonely loneliness alone isolated friendless friends single widowed new city",
            listOf(
            Verse("Psalms", 68, 6, 6, "God setteth the solitary in families: he bringeth out those which are bound with chains: but the rebellious dwell in a dry land."),
            Verse("Psalms", 27, 10, 10, "When my father and my mother forsake me, then the Lord will take me up."),
            Verse("Matthew", 28, 20, 20, "Teaching them to observe all things whatsoever I have commanded you: and, lo, I am with you alway, even unto the end of the world. Amen.")
            ),
            listOf("Tell God where you feel most alone.", "Thank Him that He is with you right now.", "Ask Him for one real friendship."),
            "Lord, I feel alone. You promised to be with me always, so help me feel Your presence right now. You set the lonely in families; please bring good people into my life, friends who will know me and care. Give me courage to reach out. Until then, be my closest friend. In Jesus' name, amen.",
            "Lord, {name} feels alone. You promised to be with us always, so let {name} feel Your presence right now. You set the lonely in families; bring good, caring people into {name}'s life. Show me how I can be a friend to {name}. In Jesus' name, amen."
        ),
        Topic(
            "forgiveness", "💛", "Forgiveness and a broken relationship", "forgive forgiveness hurt betrayal bitterness anger reconcile reconciliation family conflict friendship broken",
            listOf(
            Verse("Ephesians", 4, 32, 32, "And be ye kind one to another, tenderhearted, forgiving one another, even as God for Christ’s sake hath forgiven you."),
            Verse("Colossians", 3, 13, 13, "Forbearing one another, and forgiving one another, if any man have a quarrel against any: even as Christ forgave you, so also do ye."),
            Verse("Romans", 12, 18, 18, "If it be possible, as much as lieth in you, live peaceably with all men.")
            ),
            listOf("Name the hurt honestly.", "Ask God to help you release it, even a little.", "Pray for the other person by name."),
            "Father, I've been hurt and it's hard to let go. You have forgiven me so much. Help me forgive as You forgave me. Heal the wound and take away the bitterness. Where it's possible, bring peace and restore what's broken between us. Where it isn't, give me peace anyway. And show me where I need to ask forgiveness too. In Jesus' name, amen.",
            "Father, {name} has been hurt and it's hard to let go. Heal {name}'s heart and take away the bitterness. Where it's possible, bring peace and restore what's broken. Give {name} the grace to forgive, and surround {name} with Your love. In Jesus' name, amen."
        ),
        Topic(
            "protection", "🛡️", "Protection and fear", "protection safe safety danger fear afraid scared night attack violence",
            listOf(
            Verse("Psalms", 91, 1, 2, "He that dwelleth in the secret place of the most High shall abide under the shadow of the Almighty. I will say of the Lord, He is my refuge and my fortress: my God; in him will I trust."),
            Verse("2 Timothy", 1, 7, 7, "For God hath not given us the spirit of fear; but of power, and of love, and of a sound mind."),
            Verse("Psalms", 4, 8, 8, "I will both lay me down in peace, and sleep: for thou, Lord, only makest me dwell in safety.")
            ),
            listOf("Name what you're afraid of.", "Ask God to guard you and the people you love.", "Rest in His care."),
            "Lord, You are my refuge and my fortress. I'm afraid, and I bring that fear to You. Guard me and the people I love. Keep us from harm, at home and wherever we go. You have not given me a spirit of fear, but of power, love and a sound mind. Let me lie down in peace and sleep, because You keep me safe. In Jesus' name, amen.",
            "Lord, You are a refuge and a fortress. I ask You to guard {name}. Keep {name} from harm, at home and wherever {name} goes. Replace fear with Your power, love and a sound mind. Let {name} lie down in peace, safe in Your care. In Jesus' name, amen."
        ),
        Topic(
            "thanksgiving", "🙌", "Thanksgiving", "thanks thankful gratitude grateful praise answered prayer blessing celebrate",
            listOf(
            Verse("1 Thessalonians", 5, 18, 18, "In every thing give thanks: for this is the will of God in Christ Jesus concerning you."),
            Verse("Psalms", 100, 4, 4, "Enter into his gates with thanksgiving, and into his courts with praise: be thankful unto him, and bless his name."),
            Verse("Psalms", 107, 1, 1, "O give thanks unto the Lord, for he is good: for his mercy endureth for ever.")
            ),
            listOf("Name three things you're thankful for today.", "Remember a prayer God answered.", "Thank Him for who He is, not only what He does."),
            "Father, thank You. Thank You for life and breath, for the people I love, and for every good gift today. Thank You for the prayers You've answered and the ones You're still working on. Thank You most of all for Jesus. Fill my heart with gratitude, and let my life give You praise. In Jesus' name, amen.",
            "Father, thank You for {name}. Thank You for the gift {name} is to me and to others, and for all You have done in {name}'s life. Bless {name} today, and let {name} feel how loved {name} is, by You and by me. In Jesus' name, amen."
        )
    )

    fun byId(id: String?): Topic? = TOPICS.firstOrNull { it.id == id }

    /** Topics whose title, words people use for it, or verses match [query]; all of them for a blank query. */
    fun search(query: String): List<Topic> {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }
        if (words.isEmpty()) return TOPICS
        return TOPICS.map { t ->
            val hay = (t.title + " " + t.keywords + " " + t.verses.joinToString(" ") { it.ref }).lowercase()
            t to words.count { w -> hay.contains(w) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }

    /** A short message to send someone you prayed for: their name, that you prayed, and one verse. */
    fun messageFor(topic: Topic, name: String): String {
        val v = topic.verses.first()
        val who = name.trim().ifEmpty { "Hi" }
        return "$who, I prayed for you today. \u201c${v.text}\u201d (${v.ref}, KJV)"
    }

    /** Clean a typed name: trimmed, no line breaks, at most [MAX_NAME] characters. */
    fun cleanName(raw: String): String = raw.replace(Regex("\\s+"), " ").trim().take(MAX_NAME)
}
