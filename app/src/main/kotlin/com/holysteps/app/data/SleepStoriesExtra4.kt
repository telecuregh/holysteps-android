package com.holysteps.app.data

// Night prayers 12-37 (Faith) and wind-downs 11-37 (Wellness).
// Same shape as the rest of the sleep library.  Scripture from the World English Bible (public domain).
// Calm items contain no faith words.

private fun bed3(id: String, title: String, subtitle: String, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = SanctuaryMoment.SLEEP,
        script = storyPauses(script.trimIndent()), soundscape = sound, scene = scene, breath = BreathPattern.SLEEP)

internal val MORE4_NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(

    bed3("night_surrender", "Surrendering This Day", "Whatever you held onto tonight — lay it down. It was never yours to carry alone",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a prayer for letting go. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think of the heaviest thing you carried today. The responsibility, the outcome, the person you were watching over.

[PAUSE 10 SECONDS]

The Bible says, "Cast your burden on the Lord, and he will sustain you." That is not a suggestion. It is a promise.

[PAUSE 10 SECONDS]

So hold out your hands, and imagine setting it down. Not giving up — just giving it over.

[PAUSE 12 SECONDS]

Lord, what I carried today was too much for me and not too much for You. I hand it to You now. Keep it tonight. I'll receive what I need in the morning.

[PAUSE 10 SECONDS]

Amen. Let your hands relax. You are not on duty anymore.

[PAUSE 12 SECONDS]
"""),

    bed3("night_healing", "A Prayer for Healing", "Bring whatever hurts — body, heart or mind. The same hands that made you can mend you",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. If something in you is hurting tonight, this prayer is for you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Name what hurts. You don't have to describe it perfectly.

[PAUSE 10 SECONDS]

Scripture says, "He heals the broken in heart, and binds up their wounds." He is a healer by nature, not by exception.

[PAUSE 10 SECONDS]

You may not wake up healed. But you will wake up held by the same God who made every cell in your body. That matters.

[PAUSE 12 SECONDS]

Lord, You know what is broken in me. I bring it to You now and ask for Your touch — tonight, and in the days ahead. You are the God who heals.

[PAUSE 10 SECONDS]

Amen. Rest now. You are in good hands.

[PAUSE 12 SECONDS]
"""),

    bed3("night_protection", "A Shield While You Sleep", "He neither sleeps nor slumbers. His watch over you begins now",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a prayer of trust for the night.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There is a psalm that says, "He who keeps you will not slumber." While you sleep, God does not.

[PAUSE 10 SECONDS]

Whatever you are afraid might happen in the night — bring it here.

[PAUSE 10 SECONDS]

He watches the door. He watches those you love. He watches the morning and brings it on time.

[PAUSE 12 SECONDS]

Lord, I commit this house, this night, the people I love, to Your keeping. Guard what I cannot guard. Watch what I cannot see. I trust You with all of it.

[PAUSE 10 SECONDS]

Amen. You can close your eyes now. Someone is watching.

[PAUSE 12 SECONDS]
"""),

    bed3("night_family", "Praying for the Ones You Love", "Call them to mind, one by one. What you cannot do for them, God can",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we bring the people you love to God. Get settled.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think of one person you love. Picture their face.

[PAUSE 10 SECONDS]

You can't be everywhere they need you. But God can. The Bible says He is "a father to the fatherless" and watches over those who have no one.

[PAUSE 10 SECONDS]

One by one, name them to God. You can pray for more tomorrow.

[PAUSE 15 SECONDS]

Lord, the people I love are beyond my reach tonight. But they are not beyond Yours. Hold them in what I cannot see. Provide what I cannot give. Keep them until morning.

[PAUSE 10 SECONDS]

Amen. You have done the most powerful thing you can do for them.

[PAUSE 12 SECONDS]
"""),

    bed3("night_worry", "Releasing Worry Before Sleep", "Anxiety adds nothing to tomorrow. Leave it here, in hands that have already seen it through",
        Soundscape.RAIN, SceneKind.RAIN, """
Welcome. This prayer is for a mind that won't stop running.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Name the worry. The thing your mind keeps pulling you back to.

[PAUSE 10 SECONDS]

Jesus said, "Can any of you by worrying add a single hour to your life?" Worry is not preparation. It is debt on a bill that may never come.

[PAUSE 10 SECONDS]

The alternative He gave was not willpower. It was prayer. "In nothing be anxious, but in everything, by prayer and petition, make your requests known to God."

[PAUSE 12 SECONDS]

Lord, here is what I'm afraid of. I name it to You. I cannot solve it tonight. So I leave it with You — the only one who can. Guard my mind while I sleep.

[PAUSE 10 SECONDS]

Amen. Let your forehead soften. That is not your problem to solve right now.

[PAUSE 12 SECONDS]
"""),

    bed3("night_guidance", "Asking for Direction", "The path feels unclear. That's okay. Light for the next step is enough",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for a crossroads, a choice, or a fog.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

You don't know what to do. Or maybe you do, but you're afraid to do it. Either way, bring it here.

[PAUSE 10 SECONDS]

The psalm says, "Your word is a lamp to my feet, and a light to my path." A lamp lights the next step, not the whole road.

[PAUSE 10 SECONDS]

You may not wake up with a full plan. But you can wake up with one clear next step. That is usually enough.

[PAUSE 12 SECONDS]

Lord, I don't know the way ahead. I bring my confusion to You tonight and ask for a lamp — just enough light to take the next step in the morning. I trust You with the rest.

[PAUSE 10 SECONDS]

Amen. Sleep. The way will be clearer in the morning.

[PAUSE 12 SECONDS]
"""),

    bed3("night_provision", "Thanking God for Today's Provision", "You were fed, clothed and kept today. That was not an accident",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we count what God gave us today.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think of one thing you had today that you did not earn or buy. A moment of kindness, a meal, a person who showed up.

[PAUSE 10 SECONDS]

Jesus taught His friends to pray, "Give us today our daily bread." That prayer has been answered today. Something sustained you.

[PAUSE 10 SECONDS]

The word "daily" is important. It is not weekly or annually. It is today. God thinks in terms of today.

[PAUSE 12 SECONDS]

Lord, You provided for today. I didn't always notice — but looking back, You were there. Thank You. I trust You for tomorrow's daily bread as well.

[PAUSE 10 SECONDS]

Amen. You were cared for today. That is worth carrying to sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_strength", "A Prayer for Renewed Strength", "You are more tired than you should be. Here is where the exchange happens",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the deeply tired.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The prophet wrote, "They who wait for the Lord shall renew their strength. They shall mount up with wings like eagles."

[PAUSE 10 SECONDS]

Eagles don't flap to gain altitude. They wait for a thermal, a column of warm air rising. Then they spread their wings and ride it up.

[PAUSE 10 SECONDS]

Waiting on God is not passive. It is positioning yourself under a force that is stronger than your effort.

[PAUSE 12 SECONDS]

Lord, I am tired. My own strength is not enough. Tonight I wait on You, and I ask You to renew what is worn out in me. Let me rise tomorrow.

[PAUSE 10 SECONDS]

Amen. Rest now. The renewal is already beginning.

[PAUSE 12 SECONDS]
"""),

    bed3("night_joy", "Finding Joy Before Sleep", "Joy is not happiness. It runs deeper. Let it find you tonight",
        Soundscape.NIGHT, SceneKind.DAWN, """
Welcome. This is a prayer of joy — not the feeling, but the fact.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says, "Weeping may stay for the night, but joy comes in the morning." Joy is coming. It may not be here yet. But it is coming.

[PAUSE 10 SECONDS]

Joy in the Bible is different from happiness. Happiness depends on what happened today. Joy is rooted in something that cannot be taken.

[PAUSE 10 SECONDS]

You are loved by the God of the universe. That is not a small thing.

[PAUSE 12 SECONDS]

Lord, let me rest tonight in something that doesn't change with my circumstances. You are the same yesterday, today, and tomorrow. That is my joy.

[PAUSE 10 SECONDS]

Amen. Joy is on its way. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_wisdom", "Asking for Wisdom", "You don't need to have it all figured out. Ask the One who does",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. This is a prayer for wisdom.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

James wrote one of the most direct promises in the Bible. "If any of you lacks wisdom, let him ask God, who gives generously to all, without finding fault."

[PAUSE 10 SECONDS]

No conditions. No prerequisites. No finding fault. Just: ask.

[PAUSE 10 SECONDS]

There is a decision in front of you, or a situation you don't know how to handle. Bring it here.

[PAUSE 12 SECONDS]

Lord, I don't know how to handle what is in front of me. I need wisdom I don't have. You promised to give it generously to anyone who asks. I am asking now. Thank You that You are not stingy with wisdom.

[PAUSE 10 SECONDS]

Amen. Wisdom is on its way. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_trust", "Learning to Trust", "You cannot see tomorrow. He already has. Rest in what He knows",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for a trusting heart.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The familiar proverb: "Trust in the Lord with all your heart, and don't lean on your own understanding. In all your ways acknowledge him, and he will make straight your paths."

[PAUSE 10 SECONDS]

Your own understanding runs out. It has limited information. It cannot see what is coming.

[PAUSE 10 SECONDS]

Trust is not certainty. Trust is choosing to act as though God is reliable, even when you can't see the outcome.

[PAUSE 12 SECONDS]

Lord, I choose to trust You tonight — not because I understand, but because You have been faithful. Straighten my path in the morning. I will follow.

[PAUSE 10 SECONDS]

Amen. You don't need to understand. Just trust. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_renewal", "A Prayer for Spiritual Renewal", "Whatever has worn thin in you — bring it to the One who makes all things new",
        Soundscape.NIGHT, SceneKind.DAWN, """
Welcome. This is a prayer for spiritual tiredness.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There are seasons when the spiritual disciplines feel empty. Prayer feels like talking to a wall. Worship feels flat. This is normal. It is not the end.

[PAUSE 10 SECONDS]

The promise is there. "Create in me a clean heart, God. Renew a right spirit within me."

[PAUSE 10 SECONDS]

Renewal is not a reward for trying harder. It is a gift for showing up and asking.

[PAUSE 12 SECONDS]

Lord, whatever has grown thin or cold in me — renew it. I cannot manufacture this myself. I am here, in front of You, asking for a right spirit. Create it in me tonight.

[PAUSE 10 SECONDS]

Amen. Something has been planted. Watch for it in the morning.

[PAUSE 12 SECONDS]
"""),

    bed3("night_comfort", "God's Comfort in Hard Times", "Grief doesn't have to be hidden. He is the Father of all comfort",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. If tonight is hard, this prayer is for you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The letter Paul wrote says God is "the Father of mercies and God of all comfort, who comforts us in all our affliction." All affliction — not just the socially acceptable kinds.

[PAUSE 10 SECONDS]

Whatever your hard thing is tonight: it is seen. The Father of comfort does not look away.

[PAUSE 10 SECONDS]

You don't have to explain or justify why it hurts. He knows.

[PAUSE 12 SECONDS]

Lord, comfort me tonight. I am not okay, and I am not pretending otherwise. Come close in the way only You can. Let me feel that I am not alone.

[PAUSE 10 SECONDS]

Amen. You are not alone in this. Rest.

[PAUSE 12 SECONDS]
"""),

    bed3("night_praise", "Praise Before You Sleep", "Let the last sound of your day be worship. Everything else can wait",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. Tonight we end the day with praise.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says, "It is good to give thanks to the Lord, to sing praises to your name, O Most High — to declare your loving kindness in the morning and your faithfulness every night."

[PAUSE 10 SECONDS]

The day may not have been good. But He was good in it.

[PAUSE 10 SECONDS]

Think of one thing that is true about God regardless of what happened today. His love. His faithfulness. His presence.

[PAUSE 12 SECONDS]

Lord, whatever today was, You were still You. Faithful. Constant. Good. I praise You for that — not for the circumstances, but for who You are. You are worthy of praise in every kind of day.

[PAUSE 10 SECONDS]

Amen. Let that be your last word tonight.

[PAUSE 12 SECONDS]
"""),

    bed3("night_broken", "Bringing Brokenness to God", "You don't have to be whole to come. That's the whole point",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for anyone feeling broken tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says, "The Lord is near to the broken-hearted, and saves those who are crushed in spirit." Near to the broken — not far, not waiting for you to recover first.

[PAUSE 10 SECONDS]

Whatever piece of you feels broken tonight, bring it.

[PAUSE 12 SECONDS]

The same scripture that says "a bruised reed He will not break" means He handles the already-damaged with unusual care.

[PAUSE 10 SECONDS]

Lord, I am not whole tonight. I am bringing You the pieces and asking You to do what only You can with them. Be near to me in my brokenness. I trust You with what I cannot fix.

[PAUSE 10 SECONDS]

Amen. You are safe here. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_waiting", "A Prayer While You Wait", "Waiting is not wasted time. It is faith given a shape",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the season of waiting.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

You are waiting for something. A job, a relationship, a child, a diagnosis, a breakthrough. It has taken longer than you expected.

[PAUSE 10 SECONDS]

The psalm says, "Be still before the Lord and wait patiently for him." Still and patient — both hard.

[PAUSE 10 SECONDS]

But waiting is not nothing. It is an act of trust. It says: I believe You are working, even when I cannot see it.

[PAUSE 12 SECONDS]

Lord, I am still waiting. I will not pretend it's easy. But I choose to trust that You have not forgotten, that Your timing is better than mine, and that what You are building is worth the wait.

[PAUSE 10 SECONDS]

Amen. Wait well. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_children", "Praying for Your Children", "They are His first. That means you are not praying into silence",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for every parent who worries about their children at night.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Call your child to mind. Or someone you love like a child.

[PAUSE 10 SECONDS]

He said, "Let the little children come to me." He wanted them near. He still does.

[PAUSE 10 SECONDS]

You cannot follow your children everywhere. You cannot undo every mistake or stop every hardship. You were not designed to. But you were designed to pray.

[PAUSE 12 SECONDS]

Lord, I bring my children to You. Guard them tonight — in body, in spirit, in the choices they don't tell me about. You love them more than I do. I rest in that tonight.

[PAUSE 10 SECONDS]

Amen. They are watched over. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_work", "Consecrating Tomorrow's Work", "What you do tomorrow matters more than you know. Offer it before you begin",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the work that waits for you tomorrow.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Paul wrote, "Whatever you do, work heartily, as for the Lord and not for men." Your work tomorrow is not just for a paycheck or a boss. It is an offering.

[PAUSE 10 SECONDS]

Whatever your work is — dignified or overlooked, creative or repetitive — it can be done for God.

[PAUSE 10 SECONDS]

The smallest act done in love has weight in eternity.

[PAUSE 12 SECONDS]

Lord, I offer tomorrow's work to You before it begins. Use my hands and my mind for Your purposes. Where I fall short, fill the gap. Let my work tomorrow be an act of worship.

[PAUSE 10 SECONDS]

Amen. Now rest. Tomorrow's work will be better for it.

[PAUSE 12 SECONDS]
"""),

    bed3("night_anger", "A Prayer for Releasing Anger", "Don't let the sun go down on it. Let it go tonight",
        Soundscape.RAIN, SceneKind.RAIN, """
Welcome. If you are going to bed angry, this prayer is for you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The letter to the Ephesians says, "Be angry, and don't sin. Don't let the sun go down on your wrath." Anger itself is not the problem. What we do with it is.

[PAUSE 10 SECONDS]

Who or what is the anger toward? You don't have to say it's not real. Just bring it here.

[PAUSE 12 SECONDS]

Holding onto anger is like carrying a coal. It burns you more than it burns the other person.

[PAUSE 10 SECONDS]

Lord, I am still angry about something. I lay it down in front of You. I am not saying it was right. I am trusting You to be the judge. Take this from me tonight. Let me sleep free.

[PAUSE 10 SECONDS]

Amen. Set it down. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_grief", "A Prayer in Grief", "He is close to the brokenhearted. He has not moved away from yours",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for grief. All kinds — recent or long carried.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There is a verse that is the shortest in the Bible. When a friend died and people wept, it says simply, "Jesus wept." He did not give a speech. He stood at the grave and cried.

[PAUSE 10 SECONDS]

Your grief is not too much for Him. He walked into it then. He will walk into yours now.

[PAUSE 12 SECONDS]

Whatever you are grieving — a person, a dream, a version of your life that did not come to be — bring it here.

[PAUSE 12 SECONDS]

Lord, I am grieving. I do not fully know how to carry this. Be with me in it. Sit with me the way You sat with Mary and Martha — close, present, unafraid of my grief.

[PAUSE 10 SECONDS]

Amen. You are not alone. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_loneliness", "A Prayer for the Lonely Night", "You feel alone. But the same God who is everywhere is also here",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. If tonight feels lonely, this prayer is for you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The promise is not "you will always have people." The promise is "I will never leave you nor forsake you."

[PAUSE 10 SECONDS]

There is a difference between being alone and being abandoned. You may be one of those. You are not the other.

[PAUSE 10 SECONDS]

The psalm says, "Where shall I go from your Spirit? Or where shall I flee from your presence?" There is no place. Including here. Including tonight.

[PAUSE 12 SECONDS]

Lord, the room feels empty and I feel it. But You are here. The same presence that was with the disciples in the locked room is in this room now. Let me feel it.

[PAUSE 10 SECONDS]

Amen. You are not abandoned. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_doubt", "An Honest Prayer for the Doubter", "Doubt is not the opposite of faith. Pretending is. Be honest tonight",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. If faith is hard to find tonight, this prayer is for you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The father of the sick boy in the Gospel cried out what may be the most honest prayer ever prayed. "I believe — help my unbelief."

[PAUSE 10 SECONDS]

He did not clean it up. He said both things at once. And Jesus did not send him away.

[PAUSE 10 SECONDS]

Your questions are not too much for God. He wrote a whole book of them — it's called Psalms.

[PAUSE 12 SECONDS]

Lord, here is where I am tonight: I believe — and I also struggle to believe. I am bringing You the doubt along with the faith. I will not pretend. Meet me here, honestly, in both.

[PAUSE 10 SECONDS]

Amen. He welcomed the honest ones. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_enemies", "Praying for Those Who Hurt You", "This is the hardest prayer. It is also the most freeing",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer may be the most difficult one in the library.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Jesus said, "Love your enemies, and pray for those who persecute you." He did not say the person was right. He said to pray for them anyway.

[PAUSE 10 SECONDS]

Call the person to mind. The one who hurt you, betrayed you, wronged you.

[PAUSE 12 SECONDS]

You don't have to feel warmth. You just have to say the words. The feeling may come later.

[PAUSE 10 SECONDS]

Lord, I pray for the person who hurt me. I cannot do this on my own. I ask You to work in their life what only You can work. I leave the justice to You. Free me from carrying this tonight.

[PAUSE 10 SECONDS]

Amen. Something just changed. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_creation", "Wonder at the World He Made", "The same God who flung the stars made you. Take a moment to remember that",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we look up.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm opens with awe. "When I consider your heavens, the work of your fingers, the moon and the stars which you have ordained — what is man, that you think of him?"

[PAUSE 10 SECONDS]

There are more stars than grains of sand on every beach and desert on earth. And God calls them all by name.

[PAUSE 10 SECONDS]

He also knows your name. And cares more about you than any of them.

[PAUSE 12 SECONDS]

Lord, the world You made is extraordinary. And I am in it, known and loved by its maker. That is a staggering thing. Tonight I am simply grateful — to be alive, to be known, to be held in a universe You built.

[PAUSE 10 SECONDS]

Amen. You are small and deeply known. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_still", "Be Still and Know", "Before sleep takes you, just be still. That's the whole assignment",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we are simply being still.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says, "Be still and know that I am God." Not: be productive. Not: figure it out. Just — be still.

[PAUSE 10 SECONDS]

Stillness is a practice. The body learns it slowly. Start with your hands.

[PAUSE 10 SECONDS]

Let your shoulders drop. Let your face relax. Let the room be quiet.

[PAUSE 15 SECONDS]

In the stillness, He is there. You don't have to call for Him. He was here before you got still. You just couldn't hear Him.

[PAUSE 15 SECONDS]

Lord, I am still. I am not asking for anything right now. I am just here, in the quiet, knowing that You are God and I am not. That is enough.

[PAUSE 15 SECONDS]

Amen. Stay still. Sleep.

[PAUSE 15 SECONDS]
"""),

    bed3("night_shepherd", "The Lord Is My Shepherd", "You are one of His. He has counted, and everyone is here",
        Soundscape.STREAM, SceneKind.MEADOW, """
Welcome. Tonight we rest in the oldest shepherd's prayer.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

"The Lord is my shepherd. I shall lack nothing."

[PAUSE 10 SECONDS]

A shepherd knows every sheep by name. The good shepherd said, "I know my own, and my own know me."

[PAUSE 10 SECONDS]

You are known by name. Not by number. Not by category.

[PAUSE 12 SECONDS]

The shepherd checks the fold before sleeping. He knows who is there, who is tired, who is hurt. He sees you tonight exactly as you are.

[PAUSE 12 SECONDS]

Lord, You are my shepherd. I am not lost, even when I feel like I am. You know where I am. Lead me in the morning. Keep me tonight. Let me lack nothing that I truly need.

[PAUSE 10 SECONDS]

Amen. You are found. Sleep.

[PAUSE 12 SECONDS]
"""),

)

// ─────────────────────────────────────────────────────────────────────
// Wind-downs 11-37 (Wellness/Calm mode)
// No faith words: god, lord, jesus, pray*, psalm, amen, spirit, bless*,
// heaven, faith, faithful, sin, grace, praise, verse, david, peter, paul, moses, etc.
// ─────────────────────────────────────────────────────────────────────

internal val MORE4_CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(

    bed3("cnight_breath_count", "Counting Breaths", "No thoughts needed. Just count — and let counting do the work",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. All you need tonight is to count your breaths.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll count your out-breaths from ten down to one. When you lose count, that's fine. Start again from ten.

[PAUSE 5 SECONDS]

Let your eyes close. Breathe naturally now — just notice each exhale.

[PAUSE 8 SECONDS]

Ten.

[PAUSE 8 SECONDS]

Nine.

[PAUSE 8 SECONDS]

Eight.

[PAUSE 10 SECONDS]

Seven.

[PAUSE 10 SECONDS]

Six.

[PAUSE 12 SECONDS]

Five.

[PAUSE 12 SECONDS]

Four.

[PAUSE 15 SECONDS]

Three.

[PAUSE 15 SECONDS]

Two.

[PAUSE 15 SECONDS]

One.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_body_scan", "Full Body Scan", "Head to toe, one part at a time. Notice and release",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We'll move slowly through your whole body tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Start at the top of your head. Notice any tension there, and let it soften.

[PAUSE 10 SECONDS]

Your forehead. The space between your eyebrows. Let them smooth out.

[PAUSE 10 SECONDS]

Your jaw. Many people hold the whole day here. Let it drop very slightly.

[PAUSE 10 SECONDS]

Your neck and shoulders. No need to lift them — just let them sink toward the bed.

[PAUSE 12 SECONDS]

Your hands and arms. Open your fingers a little. Let the weight of your arms rest completely.

[PAUSE 12 SECONDS]

Your belly. Let it rise and fall without trying to control it.

[PAUSE 12 SECONDS]

Your legs. Heavy, warm, sinking.

[PAUSE 15 SECONDS]

Your feet. Even your toes. Let go.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_heavy_blanket", "The Heavy Blanket", "Imagine a weight that settles and holds you. You are going nowhere",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we'll use a simple image to help your body let go.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Imagine the heaviest, softest blanket you've ever felt. It's being laid over you now, from your feet up to your chin.

[PAUSE 10 SECONDS]

Feel the weight across your legs. Not uncomfortable — reassuring. Telling your legs they can stop now.

[PAUSE 12 SECONDS]

The weight moves up over your stomach and chest. Your breathing stays easy, but everything underneath grows still.

[PAUSE 12 SECONDS]

Your arms, heavy under the blanket. Your shoulders, pressed gently down. The bed rising up to meet you.

[PAUSE 15 SECONDS]

There is nowhere to go. The blanket is holding you.

[PAUSE 15 SECONDS]

Your eyelids, heavy. The whole weight of the day, settling.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_forest_path", "Walking the Forest Path", "A path through tall trees, all the way to quiet",
        Soundscape.STREAM, SceneKind.FOREST, """
Welcome. We're going for a slow walk tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a path in a forest. The trees are tall enough that their canopies meet overhead, letting in bars of soft light.

[PAUSE 10 SECONDS]

The ground is soft underfoot — a mix of fallen leaves and moss. Each step is quiet.

[PAUSE 12 SECONDS]

The air here is cooler than outside, and smells of earth and green things.

[PAUSE 12 SECONDS]

You walk slowly. There is no destination. Just the path, turning gently ahead of you.

[PAUSE 15 SECONDS]

A small stream runs alongside the path. You can hear it — steady, unhurried.

[PAUSE 15 SECONDS]

The light is low now. The trees are going quiet for the night. And so are you.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_wave_breath", "Wave Breathing", "Breathe with the ocean. In slow, out slow, again and again",
        Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. Tonight your breath will move like the sea.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a wide beach. The tide is in, coming gently toward the shore and pulling back.

[PAUSE 10 SECONDS]

As the wave rolls in, breathe in. Let it fill you slowly.

[PAUSE 8 SECONDS]

As it pulls back, breathe out. Long and smooth.

[PAUSE 8 SECONDS]

Again. Wave in — breathe in.

[PAUSE 8 SECONDS]

Wave out — breathe out.

[PAUSE 10 SECONDS]

The ocean doesn't rush. It has been doing this for thousands of years.

[PAUSE 10 SECONDS]

Your breath and the tide. Rising and falling together.

[PAUSE 15 SECONDS]

There is no end to the ocean. And there is no hurry in you.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_warm_cup", "Holding Something Warm", "Cup your hands around warmth, and let it move through you",
        Soundscape.NONE, SceneKind.NIGHT, """
Welcome. We'll use a simple, warm image tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Imagine you are holding a warm cup in both hands. It doesn't matter what's in it — just the warmth.

[PAUSE 10 SECONDS]

Feel the heat moving from the cup into your palms. Into your fingers. Up through your wrists.

[PAUSE 12 SECONDS]

The warmth moves slowly up your arms, into your shoulders. Everything it touches softens.

[PAUSE 12 SECONDS]

It reaches your chest and spreads outward. A quiet, even warmth.

[PAUSE 15 SECONDS]

You can set the cup down now. The warmth stays with you.

[PAUSE 15 SECONDS]

There is nothing else to hold onto tonight. Set it all down, one thing at a time.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_rain_window", "Rain on a Window", "Watch the rain without going out in it. Let it carry your thoughts away",
        Soundscape.RAIN, SceneKind.RAIN, """
Welcome. Tonight we'll listen to rain.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture yourself in a dry, warm room. Outside, it is raining. You can hear it on the roof and the window.

[PAUSE 10 SECONDS]

The rain is not on you. You are inside, safe and dry, watching it.

[PAUSE 12 SECONDS]

A drop hits the glass and runs sideways. Then another. The pattern keeps changing.

[PAUSE 12 SECONDS]

If a thought comes, give it to the rain. Let it slide down the glass and go.

[PAUSE 15 SECONDS]

The sound continues — steady and low. Outside is busy with rain. Inside, everything is still.

[PAUSE 15 SECONDS]

Just the rain. Just the dark. Just your breath.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_muscle_melt", "Muscle Melt", "Tighten and release, one group at a time. Your body knows how to let go",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to help your muscles release tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll go slowly through each part of the body. Tighten for five, then release.

[PAUSE 5 SECONDS]

Curl your toes tightly. Hold. One, two, three, four, five.

[PAUSE 2 SECONDS]

Release. Feel the difference.

[PAUSE 8 SECONDS]

Squeeze your calves and thighs. Hold. One, two, three, four, five.

[PAUSE 2 SECONDS]

Release. Let them go soft and heavy.

[PAUSE 10 SECONDS]

Squeeze your stomach. Hold. One, two, three, four, five.

[PAUSE 2 SECONDS]

Release.

[PAUSE 10 SECONDS]

Pull your shoulders up toward your ears. Hold. One, two, three, four, five.

[PAUSE 2 SECONDS]

Release. Let them drop completely.

[PAUSE 12 SECONDS]

Clench your jaw, your hands, your eyes. Hold. One, two, three, four, five.

[PAUSE 2 SECONDS]

Release. Everything.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_still_lake", "The Still Lake", "No wind tonight. The water is perfectly flat. And so are you",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we're going somewhere very quiet.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a lake at night, far from any town. The air is completely still.

[PAUSE 10 SECONDS]

The surface of the water is flat as glass. It reflects the stars so perfectly you can barely tell where the water ends and the sky begins.

[PAUSE 12 SECONDS]

You are sitting at the edge, on a smooth rock. The air smells clean.

[PAUSE 12 SECONDS]

Nothing is moving. The trees are still. The water is still.

[PAUSE 15 SECONDS]

Your thoughts are ripples. You watch them form, and then — without chasing them — you watch them settle.

[PAUSE 15 SECONDS]

The lake goes flat again.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_one_thought", "Letting Thoughts Pass", "Don't chase them. Just watch them go by, like clouds",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we practice letting thoughts go.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a quiet road. You are sitting beside it in a chair. Thoughts come and go like cars passing.

[PAUSE 10 SECONDS]

You don't have to get in any car. You don't have to follow any thought. You just watch it arrive, and then watch it go.

[PAUSE 12 SECONDS]

A thought comes. Notice it. And now it passes.

[PAUSE 12 SECONDS]

Another. Notice it. Let it go.

[PAUSE 15 SECONDS]

You are not in the road. You are on the side. Things can pass without taking you with them.

[PAUSE 15 SECONDS]

The road is emptying now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_soft_landing", "A Soft Landing", "The day is over. This is you, touching down gently",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is the moment when the day is officially over.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think of your day like a flight. It had a takeoff this morning. It had turbulence, altitude, and noise.

[PAUSE 10 SECONDS]

Right now, the wheels have touched down. The engines are slowing. You are taxiing to the gate.

[PAUSE 12 SECONDS]

There is nothing more to navigate tonight. The landing is complete.

[PAUSE 12 SECONDS]

Passengers who don't fly again until tomorrow are asked to remain seated and relax.

[PAUSE 15 SECONDS]

Unbuckle. Let your body sink into the seat. The ground is solid underneath you.

[PAUSE 15 SECONDS]

You have landed. You are safe. You can stop flying now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_tension_map", "Mapping Your Tension", "Find it, name it, and let it go. Your body has been trying to tell you something",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to find the tension your body is holding tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Don't try to relax yet. First just notice. Where is the tension in your body right now?

[PAUSE 10 SECONDS]

Neck? Jaw? Behind the eyes? In your chest or your stomach?

[PAUSE 10 SECONDS]

Just name it, the way you'd name a place on a map.

[PAUSE 10 SECONDS]

Now breathe toward that spot. As if the breath could reach it and loosen it.

[PAUSE 12 SECONDS]

It doesn't have to disappear completely. Just a little less than it was.

[PAUSE 12 SECONDS]

One more breath toward it.

[PAUSE 15 SECONDS]

The map is known. The tension is acknowledged. You can set it down now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_cool_air", "Noticing Cool Air", "There is cool air here. Let it be the only thing for a moment",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to use something very simple tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Notice the air as it enters your nose. It is slightly cooler than your body temperature.

[PAUSE 8 SECONDS]

Breathe in again. Feel that cool air at the edges of your nostrils.

[PAUSE 10 SECONDS]

As it moves deeper, it warms. By the time you breathe out, it carries the warmth of you.

[PAUSE 10 SECONDS]

Cool in. Warm out. Cool in. Warm out.

[PAUSE 12 SECONDS]

You don't need to control it. Just follow it, as an observer.

[PAUSE 12 SECONDS]

The cool air is arriving without being asked. The warmth is leaving. The cycle continues on its own.

[PAUSE 15 SECONDS]

You have nothing to do but notice.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_slow_exhale", "The Long Exhale", "A longer out-breath slows everything down. Try it",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we'll work with the most calming part of your breath.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

A long exhale activates the part of your nervous system that says rest. We're going to lean into that.

[PAUSE 5 SECONDS]

Breathe in for a count of four.

[PAUSE 5 SECONDS]

Breathe out for a count of eight. Twice as long. Slow and even.

[PAUSE 10 SECONDS]

Again. In for four.

[PAUSE 5 SECONDS]

Out for eight.

[PAUSE 12 SECONDS]

Again. In for four.

[PAUSE 5 SECONDS]

Out for eight. Imagine you're fogging a cold mirror.

[PAUSE 12 SECONDS]

One more. In for four.

[PAUSE 5 SECONDS]

Out for eight. Let your body sink with it.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_cloud_watch", "Watching Clouds", "Lie back in the grass and watch them pass. All you have to do is look up",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we're lying in a field and looking up.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a wide open meadow. The grass is dry and warm under you. The sky above is enormous.

[PAUSE 10 SECONDS]

There are clouds moving across it. High and slow. They have no urgency.

[PAUSE 12 SECONDS]

One drifts across. Take any thought that's there, place it on that cloud, and watch it move.

[PAUSE 12 SECONDS]

Another cloud comes. Another thought, if there is one.

[PAUSE 15 SECONDS]

They move without effort. The sky handles them.

[PAUSE 15 SECONDS]

The clouds grow thinner toward the horizon, and the sky behind them deepens.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_one_good", "One Good Thing", "Before you sleep, name just one thing that was good today",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We only need one thing tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think back over your day. You don't have to list everything. Just find one thing that was good.

[PAUSE 12 SECONDS]

It doesn't have to be significant. A cup of coffee that was exactly right. A moment of quiet. A message from someone you like.

[PAUSE 12 SECONDS]

Hold that one thing. Let it get a little bigger in your mind.

[PAUSE 12 SECONDS]

The day also had hard things. We know. But just for now, we're giving the last space to the one good thing.

[PAUSE 15 SECONDS]

That thing happened today. It was real.

[PAUSE 15 SECONDS]

That is enough to carry to sleep.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_name_the_room", "Naming What You Notice", "Look around, feel around. Name five things. That's all",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we're using your senses to arrive in the room.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Without opening your eyes, notice what you can sense in this room right now.

[PAUSE 8 SECONDS]

What can you feel against your skin? The sheets, a pillow, the air.

[PAUSE 10 SECONDS]

What can you hear? The quiet of the building. Perhaps a distant sound outside.

[PAUSE 10 SECONDS]

What do you notice in your body? Weight against the bed. The rise and fall of your chest.

[PAUSE 12 SECONDS]

You are here. In this room. In this bed. The day is outside the door.

[PAUSE 12 SECONDS]

Name one more thing you notice. And let it anchor you here.

[PAUSE 15 SECONDS]

This is where you are. This is enough.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_weight_release", "Weight Melting Down", "Imagine the weight of everything — melting down through the bed and into the earth",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to let gravity do the work tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Feel the weight of your body against the bed. The whole mass of you, being held.

[PAUSE 10 SECONDS]

Now imagine that weight becoming liquid — slowly melting downward.

[PAUSE 12 SECONDS]

Your legs go first. Heavier, then heavier still. Then as if melting through the mattress.

[PAUSE 12 SECONDS]

Your back, your hips. The same melting. The earth is pulling gently and you are letting go.

[PAUSE 15 SECONDS]

Your arms, your chest.

[PAUSE 12 SECONDS]

The weight of the day, the tension you've been holding — it all flows downward, out of you, into the ground.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_five_senses", "Five Senses Grounding", "One sense at a time. All the way into the present",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We'll use all five senses to bring you fully into this moment.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll go slowly through each sense. No need to look — just notice what's already there.

[PAUSE 5 SECONDS]

What do you feel against your skin right now? Name it in your mind.

[PAUSE 10 SECONDS]

What do you hear? The quietest sound in the room.

[PAUSE 10 SECONDS]

What can you smell? The sheets, the air, the room.

[PAUSE 10 SECONDS]

What taste is in your mouth right now?

[PAUSE 10 SECONDS]

If you open your eyes just slightly: what do you see? Then close them again.

[PAUSE 10 SECONDS]

You are fully here. In this room. In this moment.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_shelf_it", "Shelving Tomorrow's List", "Every item goes on the shelf. Tomorrow can retrieve them",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're putting tomorrow away tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a shelf — a solid, reliable shelf. Tomorrow's tasks are sitting in your head right now. We're going to move them.

[PAUSE 10 SECONDS]

Take the first thing you're thinking about for tomorrow. Hold it in your mind. And place it on the shelf.

[PAUSE 10 SECONDS]

Take the next one. Place it.

[PAUSE 10 SECONDS]

One more.

[PAUSE 10 SECONDS]

The shelf holds them. They haven't disappeared. They'll be there in the morning, exactly where you put them.

[PAUSE 12 SECONDS]

The shelf is closed for the night. And so is the planning part of your mind.

[PAUSE 15 SECONDS]

Nothing is lost. Everything is waiting.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_permission", "Permission to Rest", "You are allowed to stop. Consider this your official permission slip",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This one is short, because you don't need much.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

You are allowed to stop now.

[PAUSE 10 SECONDS]

The list is not done. It never is. That is not a reason to stay awake.

[PAUSE 10 SECONDS]

You were productive enough today. Even if it doesn't feel that way.

[PAUSE 10 SECONDS]

Your body has been asking for this for hours. You can say yes now.

[PAUSE 12 SECONDS]

Rest is not a reward for finishing. Rest is part of how finishing gets done tomorrow.

[PAUSE 12 SECONDS]

You have permission.

[PAUSE 15 SECONDS]

Take it.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_safe_room", "Feeling Safe in the Room", "You are in a safe place. Let your body take that in slowly",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a simple practice of feeling safe.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Notice the room around you. The walls. The ceiling. The floor.

[PAUSE 10 SECONDS]

The walls are solid. The door is closed. The room is holding you.

[PAUSE 10 SECONDS]

Your nervous system sometimes forgets that you are safe right now — not in the past, not in the future. Right now.

[PAUSE 12 SECONDS]

There is nothing threatening you in this room, in this moment.

[PAUSE 12 SECONDS]

Let that move through your body slowly. Down from your shoulders. Through your stomach. Into your legs.

[PAUSE 15 SECONDS]

Safe. Here. Now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_palms_open", "Open Palms", "Turn your hands face-up. Something changes when you stop gripping",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to use a small gesture tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your arms rest alongside your body, and gently turn your palms to face upward.

[PAUSE 8 SECONDS]

There is something different about an open hand versus a closed one. Notice it now.

[PAUSE 10 SECONDS]

A closed fist holds. An open hand receives.

[PAUSE 10 SECONDS]

Whatever you have been gripping today — a worry, an outcome, a conversation — let your open hands say: I am not holding this anymore.

[PAUSE 12 SECONDS]

Your hands are open. Your shoulders are following.

[PAUSE 12 SECONDS]

You have handed it over. You don't have to carry it in your sleep.

[PAUSE 15 SECONDS]

Palms open. Everything else, soft.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_slow_river", "The Slow River", "Find the river. Lie beside it. Let it carry what you don't need",
        Soundscape.STREAM, SceneKind.STREAM, """
Welcome. We're going to a river tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a wide, slow river. The water is clear and moving gently — not fast, just steady.

[PAUSE 10 SECONDS]

You are on the bank, lying in long grass. The ground is warm beneath you.

[PAUSE 12 SECONDS]

If a thought comes, picture it as a leaf. Set it on the water and watch it float away downstream.

[PAUSE 12 SECONDS]

Another leaf, another thought. Set it down. Watch it go.

[PAUSE 15 SECONDS]

The river handles them without effort.

[PAUSE 15 SECONDS]

The sound of the water continues. Constant and low.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_meadow_night", "The Night Meadow", "Open sky, tall grass, stars. No one needs anything from you here",
        Soundscape.NIGHT, SceneKind.MEADOW, """
Welcome. We're going somewhere open tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a meadow at night. The grass reaches your waist. The air is cool and still.

[PAUSE 10 SECONDS]

You are lying down in the middle of it. The ground is firm and dry. The stars are above you.

[PAUSE 12 SECONDS]

Nothing is demanding anything of you here. The meadow doesn't need you to do anything.

[PAUSE 12 SECONDS]

The stars are moving almost imperceptibly overhead — following the arc of the night.

[PAUSE 15 SECONDS]

Your breath is slowing. The grass rustles very slightly, once.

[PAUSE 15 SECONDS]

There is nothing to do here. Only to be.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_dim_the_day", "Dimming the Day", "The volume of everything that happened — turn it down, slowly",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we're going to turn down the volume on the day.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a dial. The day is loud in your head right now. That dial controls the volume.

[PAUSE 8 SECONDS]

Turn it down slowly. The events of today, the conversations, the unfinished things — all of them, slightly quieter.

[PAUSE 10 SECONDS]

A little more.

[PAUSE 10 SECONDS]

The day is not erased. It's just quieter. It can stay in the background where it belongs.

[PAUSE 12 SECONDS]

The room is filling the space instead. The soft dark. The quiet.

[PAUSE 12 SECONDS]

One more turn. Almost silent now.

[PAUSE 15 SECONDS]

Nothing but your breathing.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_anchor_breath", "The Anchor Breath", "Every time your mind drifts, one breath brings you back",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we practice coming back.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Your breath is an anchor. When thoughts pull you out to sea, the breath brings you back to shore.

[PAUSE 8 SECONDS]

Notice your next breath. The air coming in. The slight rise of your chest. The air going out.

[PAUSE 10 SECONDS]

If a thought comes and carries you away, don't fight it. Just notice you've drifted, and return.

[PAUSE 10 SECONDS]

One breath. In.

[PAUSE 8 SECONDS]

Out.

[PAUSE 10 SECONDS]

Just this breath. And this one.

[PAUSE 15 SECONDS]

The anchor holds. You don't have to swim anywhere.

[PAUSE 20 SECONDS]

Goodnight.
"""),

)
