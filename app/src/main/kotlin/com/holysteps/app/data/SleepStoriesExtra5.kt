package com.holysteps.app.data

// Night prayers 38-63 (Faith) and wind-downs 38-63 (Wellness).
// Calm items contain no faith words.

private fun bed3(id: String, title: String, subtitle: String, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = SanctuaryMoment.SLEEP,
        script = storyPauses(script.trimIndent()), soundscape = sound, scene = scene, breath = BreathPattern.SLEEP)

internal val MORE5_NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(

    bed3("night_light", "Walking in the Light", "Even in the dark, there is a lamp for your feet. Rest in that",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about light in the darkness.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

John wrote, "God is light, and in him there is no darkness at all." Light is not just what He gives. It is what He is.

[PAUSE 10 SECONDS]

Whatever darkness is in your life right now — carry it toward the light. Darkness cannot survive in the presence of light. It just becomes less dark.

[PAUSE 12 SECONDS]

You are not alone in the dark. The light is with you.

[PAUSE 10 SECONDS]

Lord, there are dark places in my life tonight — things I can't see the way through. I bring them to Your light. Not to have them explained, but to have them held. Light what I cannot see.

[PAUSE 10 SECONDS]

Amen. Walk in the light. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_anchor", "Anchored in Hope", "The storms of today could not move you because of what holds you underneath",
        Soundscape.NIGHT, SceneKind.OCEAN, """
Welcome. This is a prayer for days when you felt tossed around.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The letter to the Hebrews describes hope as "an anchor for the soul, firm and secure." An anchor doesn't stop the storm. It stops you from drifting during it.

[PAUSE 10 SECONDS]

Whatever tossed you today — whatever uncertainty, grief or change — your anchor held.

[PAUSE 10 SECONDS]

You are still here. The anchor held.

[PAUSE 12 SECONDS]

Lord, the waters of my life are not always still. But my hope is in You — not in circumstances, not in outcomes, but in You. That anchor is set deep. I rest in that tonight.

[PAUSE 10 SECONDS]

Amen. You are anchored. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_refuge", "God as Refuge", "When the world is too much, there is a place to run. You are already in it",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. This prayer is for a soul that needs shelter.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says, "God is our refuge and strength, a very present help in trouble." Present — not distant, not theoretical. Present.

[PAUSE 10 SECONDS]

A refuge is a place you run to when the open ground is too exposed. It has walls and a roof and a door.

[PAUSE 10 SECONDS]

You are inside the refuge now. The storms outside have no jurisdiction here.

[PAUSE 12 SECONDS]

Lord, the world outside this room is a lot. But You are my refuge tonight. I bring every hard and frightening thing and I place it outside the door. I rest inside Your presence.

[PAUSE 10 SECONDS]

Amen. You are sheltered. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_humble", "A Prayer of Humility", "You are not in control. That is not a threat. It is the most restful sentence in the Bible",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about laying down the need to control.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Peter wrote, "Humble yourselves under the mighty hand of God, so that at the right time he may exalt you, casting all your anxieties on him, because he cares for you."

[PAUSE 10 SECONDS]

Humility and peace are connected. The anxious mind is often the one that cannot stop trying to manage everything.

[PAUSE 10 SECONDS]

What if you don't have to manage everything? What if you were never supposed to?

[PAUSE 12 SECONDS]

Lord, I let go of the wheel tonight. I place myself under Your hand. The outcomes I have been trying to control are Yours. I trust Your timing, Your way, Your power. I am not responsible for what only You can do.

[PAUSE 10 SECONDS]

Amen. Set it down. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_repentance", "A Prayer of Honest Confession", "Bring what you are ashamed of. The burden is lighter on the other side",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for a conscience that needs clearing.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

John wrote, "If we confess our sins, he is faithful and just to forgive us our sins and to cleanse us from all unrighteousness." All. Not some — all.

[PAUSE 10 SECONDS]

There is something you did today, or this week, that you are carrying. You know what it is.

[PAUSE 12 SECONDS]

The promise is not conditional on how you feel about it. It is conditional on asking.

[PAUSE 10 SECONDS]

Lord, I bring to You what I am ashamed of. I don't want to hold it anymore. I accept Your forgiveness tonight — not because I deserve it, but because You offered it. Thank You for that.

[PAUSE 10 SECONDS]

Amen. It is forgiven. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_desert", "A Prayer in the Desert Season", "Nothing is growing right now. That is not the same as nothing is happening",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for a dry season.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There are seasons in the Bible when everything went quiet. Forty days. Forty years. Long silences between the promises and the fulfillment.

[PAUSE 10 SECONDS]

The desert is not evidence that you have been forgotten. Some of the deepest work happens below the surface, in the dry seasons.

[PAUSE 10 SECONDS]

Roots go deeper when water is scarce.

[PAUSE 12 SECONDS]

Lord, this season feels dry. The fire is low. But I am still here. I trust that this desert has a purpose — that You are building something in me that only the desert can build. Keep me here until the work is done.

[PAUSE 10 SECONDS]

Amen. Hold on. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_marriage", "Praying for Your Marriage", "You cannot do this alone — but you were never supposed to",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for anyone in a marriage, or hoping for one.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The two become one — the most intimate covenant human beings can make. And like all things worth having, it requires tending.

[PAUSE 10 SECONDS]

If you are in a marriage: bring it here. The good of it and the hard of it.

[PAUSE 10 SECONDS]

If you are hoping for one: bring that longing. It is not too small to pray about.

[PAUSE 12 SECONDS]

Lord, I bring my marriage — or my hope for one — to You tonight. Where it is good, let it deepen. Where it is strained, give wisdom and patience. Where it feels like a dream, sustain the hope. I trust this to You.

[PAUSE 10 SECONDS]

Amen. You are not alone in it. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_single", "A Prayer for the Single Season", "Being alone is not the same as being forgotten. This season has its own purpose",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the season of singleness.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Paul wrote honestly about singleness — not as a failure state, but as a season with particular freedoms and particular gifts. He called it a gift.

[PAUSE 10 SECONDS]

That doesn't make it easy. Longing is real. The nights especially.

[PAUSE 10 SECONDS]

But there is a companionship available here that is not dependent on another person's presence.

[PAUSE 12 SECONDS]

Lord, tonight I am single. Sometimes that is fine and sometimes it is hard. I bring both to You. Meet me in the loneliness. Use this season. Let me be whole here before I am whole with someone else.

[PAUSE 10 SECONDS]

Amen. You are whole. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_health", "A Prayer About Your Body", "Your body is a gift that is wearing out slowly. Pray for it tonight",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the body you live in.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The Bible calls the body a temple. That does not mean it is perfect. Temples require maintenance. They show wear. They need tending.

[PAUSE 10 SECONDS]

Whatever your body is dealing with right now — chronic pain, fatigue, illness, age — bring it here.

[PAUSE 10 SECONDS]

The One who made your body knows exactly what is happening in it.

[PAUSE 12 SECONDS]

Lord, I bring my body to You tonight. You know every cell of it. Where it is tired, give rest. Where it is in pain, be present in that. Where it needs healing, I ask. And where I simply have to live with something, give me the strength to do it with peace.

[PAUSE 10 SECONDS]

Amen. Rest your body. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_nation", "Praying for Your Country", "Nations are in His hands. That is better news than it sounds",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we pray for the country we live in.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Paul wrote to Timothy: "I urge that requests, prayers, intercession and thanksgiving be made for everyone — for kings and all those in authority, that we may live peaceful and quiet lives." This was written under Caesar.

[PAUSE 10 SECONDS]

If Paul could pray for Nero's government, we can pray for ours.

[PAUSE 10 SECONDS]

Whatever your country is going through — bring it in intercession.

[PAUSE 12 SECONDS]

Lord, I pray for my country tonight. For wisdom in leadership, for justice, for the flourishing of people who are struggling. You hold nations in Your hands. I trust You with ours. May Your will be done here.

[PAUSE 10 SECONDS]

Amen. The world is in His hands. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_church", "Praying for the Church", "She is imperfect, deeply loved, and still being built. Pray for her",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. This prayer is for the global family of believers.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Jesus prayed for the unity of the church before He went to the cross. It mattered to Him. It still matters.

[PAUSE 10 SECONDS]

The church is imperfect — made of people who are imperfect. But it is still His. He called it the bride He is coming back for.

[PAUSE 10 SECONDS]

Pray for the church as He prays for her — with love, not disgust.

[PAUSE 12 SECONDS]

Lord, I pray for Your church tonight — in my city and around the world. Where she is divided, bring unity. Where she is weak, bring strength. Where she has failed, bring repentance. And let her be known, as You said, by her love.

[PAUSE 10 SECONDS]

Amen. She is His. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_lost", "Praying for Those Who Don't Know You Yet", "They are not beyond reach. Pray for them tonight",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we pray for people who don't yet know the God we're praying to.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There is a parable about a shepherd who leaves ninety-nine sheep to find the one that is lost. He does not give up. He goes.

[PAUSE 10 SECONDS]

Call someone to mind who feels far from God — a family member, an old friend, a neighbor.

[PAUSE 12 SECONDS]

That person is not outside the reach of the shepherd.

[PAUSE 10 SECONDS]

Lord, I pray for the person I just thought of. I don't know what it will take. I don't know the timing. But I believe You are already pursuing them. I partner with that pursuit tonight — in prayer, and in the way I live around them.

[PAUSE 10 SECONDS]

Amen. The shepherd is still looking. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_covenant", "God's Covenant Cannot Be Broken", "Every promise He made still stands. Sleep on that",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about a God who keeps His promises.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

A covenant is not a contract. A contract is conditional — if you do this, I'll do that. A covenant is different. It says: regardless of what you do, I commit.

[PAUSE 10 SECONDS]

The God of the Bible is a covenant God. He made promises that cannot be undone — not by our failure, not by time, not by circumstance.

[PAUSE 12 SECONDS]

Whatever feels uncertain in your life tonight, the covenant is not uncertain.

[PAUSE 10 SECONDS]

Lord, I rest in what You have promised and cannot take back. Your love is everlasting. Your plans for me are good. You are with me. These are not hopes — they are facts. I sleep on those facts tonight.

[PAUSE 10 SECONDS]

Amen. The covenant holds. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_dawn", "Waiting for the Dawn", "The night is not forever. The light is coming. It always comes",
        Soundscape.NIGHT, SceneKind.DAWN, """
Welcome. This prayer is for a soul that is waiting for morning.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The psalm says the watchmen wait for morning more than the watchmen wait for morning. The repetition is intentional. It is a physical, aching longing.

[PAUSE 10 SECONDS]

If you are in a dark season, the dawn is coming. It has never failed to come.

[PAUSE 10 SECONDS]

The darker the night, the more certain the morning.

[PAUSE 12 SECONDS]

Lord, there are things in my life I am waiting for — changes, healings, resolutions, dawns. I believe they are coming. I will not give up in the night. Keep my eyes on the horizon. Keep me faithful until morning breaks.

[PAUSE 10 SECONDS]

Amen. The dawn is coming. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_peace", "Receiving Peace", "He said His peace is not like anything the world offers. Take it now",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about a peace that doesn't depend on circumstances.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Before Jesus was arrested, He said this: "Peace I leave with you. My peace I give to you. Not as the world gives, do I give to you." Not as the world gives — something different. Something available even when everything else is wrong.

[PAUSE 10 SECONDS]

The world's peace is the absence of problems. His peace coexists with problems.

[PAUSE 12 SECONDS]

The situation in your life may not change tonight. But you can receive a peace that transcends it.

[PAUSE 10 SECONDS]

Lord, I receive Your peace tonight. Not because everything is resolved, but because You are here and nothing that concerns me is outside Your knowledge or beyond Your reach. That is enough for tonight.

[PAUSE 10 SECONDS]

Amen. Receive it. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_spirit", "Praying in the Spirit", "Let words run out. Let breath itself become prayer",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. This prayer is for when you don't have words.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Paul wrote, "The Spirit helps us in our weakness. For we do not know what to pray for as we ought, but the Spirit himself intercedes for us with groanings too deep for words."

[PAUSE 10 SECONDS]

There is a prayer underneath language. It is in the breath itself, in the ache, in the wanting.

[PAUSE 10 SECONDS]

You don't have to be articulate to pray. You just have to show up.

[PAUSE 15 SECONDS]

Lord, I don't have words tonight. I have only my breath and my presence. I trust that the Spirit carries what I cannot form into sentences. I am here. That is my prayer.

[PAUSE 15 SECONDS]

Amen. Breathe. Sleep.

[PAUSE 15 SECONDS]
"""),

    bed3("night_cross", "The Cross as the Final Word", "Whatever accusation you carry — it was answered before you carried it",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about what the cross means tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Paul wrote, "There is therefore now no condemnation for those who are in Christ Jesus." No condemnation — not reduced condemnation, not conditional condemnation. None.

[PAUSE 10 SECONDS]

Whatever voice is accusing you tonight — your own or otherwise — it has nothing to say that the cross hasn't already answered.

[PAUSE 12 SECONDS]

The debt is paid. The case is dismissed.

[PAUSE 10 SECONDS]

Lord, I bring the condemnation I have been living under to Your cross tonight. I declare that it has no legal standing. I am not on trial. I am free. Let me sleep in that freedom tonight.

[PAUSE 10 SECONDS]

Amen. No condemnation. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_name", "Known by Name", "Before you were born, He knew your name. He still does",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about being personally known.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The prophet wrote, "Before I formed you in the womb I knew you." Not knew of you. Knew you. By name. By person.

[PAUSE 10 SECONDS]

In a world that often makes you feel like a number, that is an extraordinary thing to sit with.

[PAUSE 10 SECONDS]

The God who made everything knows your name. And calls you by it.

[PAUSE 12 SECONDS]

Lord, there are days I feel invisible — overlooked, unremarkable, lost in the crowd. But You knew me before I existed. You have called me by name. That is not something any crowd or circumstance can take. I rest in being known tonight.

[PAUSE 10 SECONDS]

Amen. You are known. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_enough", "You Are Enough", "Not because you performed well today. Because of whose you are",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer pushes back on the voice that says you are not enough.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There is a voice — sometimes internal, sometimes from outside — that keeps a running tally. It says you fell short. It reminds you of what you didn't do.

[PAUSE 10 SECONDS]

Here is a different word. You are a child of God. That is not earned by performance. It was decided before you did anything.

[PAUSE 10 SECONDS]

Your worth is not calculated at the end of each day.

[PAUSE 12 SECONDS]

Lord, I bring the scoreboard I've been keeping about myself and I lay it down. You don't need my performance to love me. You just love me. Let me sleep as someone who is enough — not because of what I did, but because of what You said.

[PAUSE 10 SECONDS]

Amen. You are enough. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_new_start", "Mercies New Every Morning", "Whatever happened today is not the last word. Tomorrow starts fresh",
        Soundscape.NIGHT, SceneKind.DAWN, """
Welcome. Tomorrow is a new morning.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Lamentations — one of the most honest books in the Bible about grief and ruin — contains this: "The steadfast love of the Lord never ceases; his mercies never come to an end. They are new every morning."

[PAUSE 10 SECONDS]

New every morning. Not recycled mercies. Fresh ones. Waiting when you wake up.

[PAUSE 10 SECONDS]

Whatever today was — it is finished. Tomorrow gets new mercies.

[PAUSE 12 SECONDS]

Lord, today is done. I leave it here and I look to tomorrow. When I wake up, there will be new mercies waiting — a fresh start, a new page. Thank You for that. I sleep in the gap between today's ending and tomorrow's beginning.

[PAUSE 10 SECONDS]

Amen. New mercies in the morning. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_breathe", "Breath as Prayer", "Every breath is an act of trust. Every breath says: I am alive. That is enough",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight the prayer is very simple.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The name of God in Hebrew — YHWH — sounds, some scholars say, like the sound of breath. Yah on the in-breath. Weh on the out.

[PAUSE 10 SECONDS]

If that is so, then every human who has ever breathed has been saying His name without knowing it.

[PAUSE 15 SECONDS]

Your breathing right now is a kind of prayer. Each breath says: I am still here. Still held. Still given air to breathe.

[PAUSE 15 SECONDS]

Lord, every breath tonight is Yours. I return them to You as thanks. I need nothing more than to breathe and be held tonight.

[PAUSE 15 SECONDS]

Amen. Just breathe. Sleep.

[PAUSE 15 SECONDS]
"""),

    bed3("night_stranger", "Caring for the Stranger", "The command to love the foreigner runs through every book of the Bible. Pray it tonight",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is about the people on the margins.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The law, the prophets and the teachings of Jesus all say something similar: care for the stranger, the widow, the orphan, the poor. It is one of the most repeated commands in all of Scripture.

[PAUSE 10 SECONDS]

There is someone in your life or in your community who is on the outside — a foreigner, someone isolated, someone overlooked.

[PAUSE 12 SECONDS]

That person is on the heart of God.

[PAUSE 10 SECONDS]

Lord, I pray tonight for the people on the margins — the ones nobody sees, the new arrivals, the lonely. And I ask You to show me one specific way to be Your hands for them this week. Use me.

[PAUSE 10 SECONDS]

Amen. Love the stranger. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_labor", "Honoring Your Work", "What you do with your hands is a form of worship. It was always meant to be",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the ones who work with their hands and their minds.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Work was not invented after the fall. The first humans were placed in a garden to tend it and keep it. The work was given before the hardship came.

[PAUSE 10 SECONDS]

Your work — whatever it is — has roots in something that was called good. Even when it is hard.

[PAUSE 10 SECONDS]

The sweat of honest labor is not cursed. It is a kind of offering.

[PAUSE 12 SECONDS]

Lord, I bring the work of today to You — what I accomplished and what I didn't. What was done in integrity and what fell short. I offer it all to You and I ask that tomorrow's work would be fruitful, honest, and done with the strength You provide.

[PAUSE 10 SECONDS]

Amen. Rest from your labor. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_sacrifice", "The Offering of Your Day", "Whatever cost you something today — lay it on the altar. It was not wasted",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This prayer is for the things today cost you.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There is a concept in Scripture of the whole burnt offering — the sacrifice that is consumed completely, leaving nothing behind. It was the offering of everything.

[PAUSE 10 SECONDS]

Some days feel like that. You gave everything and there is nothing left.

[PAUSE 10 SECONDS]

The whole offering was considered acceptable. What is consumed in service is not wasted.

[PAUSE 12 SECONDS]

Lord, today cost me something. Time, energy, comfort — maybe more. I lay it on the altar tonight as an offering. Let nothing given in love or in service be lost. Let it count for something beyond what I can see.

[PAUSE 10 SECONDS]

Amen. It was not wasted. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_wonder", "Recovering a Sense of Wonder", "The world is extraordinary. You have permission to notice tonight",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we practice wonder.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Children have no problem with wonder. They are arrested by beetles and clouds. Somewhere in growing up, we learned to rush past the astonishing.

[PAUSE 10 SECONDS]

The Bible is full of people stopped in their tracks. By a burning bush. A still small voice. A sky full of stars. A voice out of a whirlwind.

[PAUSE 10 SECONDS]

What stopped you today? Even something small.

[PAUSE 15 SECONDS]

Lord, let me not sleepwalk through the astonishing world You made. Restore my sense of wonder — the capacity to notice. Tomorrow there will be something worth stopping for. I don't want to miss it.

[PAUSE 10 SECONDS]

Amen. Notice more. Sleep.

[PAUSE 12 SECONDS]
"""),

    bed3("night_close", "Simply Being With God", "No agenda tonight. Just two persons, one conversation, the dark",
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. Tonight we're not asking for anything.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The deepest relationships need space that is not transactional. Time that is not about getting something — just being with someone.

[PAUSE 10 SECONDS]

God is a person. And persons can simply be with one another.

[PAUSE 15 SECONDS]

Nothing is required of you here. No correct words. No right feelings. Just presence.

[PAUSE 15 SECONDS]

If thoughts come, let them pass. Return to the quiet. Return to the awareness that you are not alone in the dark.

[PAUSE 20 SECONDS]

Lord, I am here. Just here. That's the whole prayer.

[PAUSE 20 SECONDS]

Amen. Rest. Sleep.

[PAUSE 15 SECONDS]
"""),

)

// ─────────────────────────────────────────────────────────────────────
// Wind-downs 38-63 (Wellness/Calm mode)
// No faith words.
// ─────────────────────────────────────────────────────────────────────

internal val MORE5_CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(

    bed3("cnight_kind_words", "A Kind Word for Yourself", "You spoke kindly to others today. Try the same for yourself before sleep",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This one is about how you speak to yourself.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think about how you've described yourself in your own head today. The inner voice. Was it kind?

[PAUSE 10 SECONDS]

Most people speak to themselves in ways they would never speak to a friend who was struggling.

[PAUSE 10 SECONDS]

If a friend had a hard day like yours, what would you say to them?

[PAUSE 12 SECONDS]

Say that to yourself now.

[PAUSE 15 SECONDS]

You worked today. You tried. That is enough.

[PAUSE 15 SECONDS]

Let that be the last voice you hear before sleep.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_enough_today", "You Did Enough Today", "It doesn't all have to be done. You did enough",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. The list is not done. That's okay.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There are always more items than daylight. This is the nature of the list, not evidence of your failure.

[PAUSE 10 SECONDS]

What did you do today? Name one thing — just one.

[PAUSE 12 SECONDS]

That happened. It is real. It was done by you, today.

[PAUSE 10 SECONDS]

The rest of the list will be there tomorrow. The daylight will come back. You will get to it.

[PAUSE 12 SECONDS]

Tonight you did enough. Everything not done has been given permission to wait.

[PAUSE 15 SECONDS]

Let your mind go soft on the rest.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_worry_jar", "The Worry Jar", "Write it down, seal it up. Tomorrow can open it if it has to",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to contain the worries tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a jar. Glass, with a lid. It's sitting on a table in your mind.

[PAUSE 8 SECONDS]

Every worry that surfaces tonight — write it on a slip of paper in your imagination and put it in the jar.

[PAUSE 10 SECONDS]

One worry. Put it in.

[PAUSE 10 SECONDS]

Another, if there is one. In the jar.

[PAUSE 10 SECONDS]

One more.

[PAUSE 10 SECONDS]

Now close the lid. Twist it shut.

[PAUSE 10 SECONDS]

The worries are not gone. They're in the jar. You can open it in the morning if you need to. Right now, the lid is on.

[PAUSE 15 SECONDS]

Set the jar down.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_dark_cozy", "The Cozy Dark", "The dark is not empty. It is full of soft and quiet things",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. The dark is a good thing tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We spend a lot of time pushing back the dark. Screens, lights, activity. Right now, we're going to let the dark be.

[PAUSE 10 SECONDS]

The dark is soft. It carries no information. It asks nothing of you.

[PAUSE 10 SECONDS]

Feel the darkness around the edges of your closed eyes. It's not threatening. It's like a held breath — quiet and full.

[PAUSE 12 SECONDS]

The room is dark. The world outside is dark. The whole night is dark, turning very slowly toward morning.

[PAUSE 15 SECONDS]

You are inside all that soft dark. And it is exactly where you should be.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_soft_belly", "Breathing Into the Belly", "Let your belly do the breathing. Your chest can rest",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to shift how you breathe tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Most people breathe high in the chest when they're tense. Belly breathing sends the signal: relax.

[PAUSE 5 SECONDS]

Place one hand on your belly. Breathe in and push the hand out — let the belly expand, not the chest.

[PAUSE 10 SECONDS]

Out — let the belly fall.

[PAUSE 10 SECONDS]

Again. In, belly out.

[PAUSE 8 SECONDS]

Out, belly in.

[PAUSE 10 SECONDS]

Your nervous system is slowing down.

[PAUSE 10 SECONDS]

One more. In, belly out.

[PAUSE 8 SECONDS]

Out. Let the hand rest.

[PAUSE 15 SECONDS]

Keep breathing like that, naturally, as you go to sleep.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_ear_to_pillow", "Ear to the Pillow", "The world is very close, and very quiet. Just listen",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to use the pillow tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Turn or settle so your ear is against the pillow. Feel the pressure of it.

[PAUSE 8 SECONDS]

You can hear your own breathing differently from here — slightly muffled, slightly lower. The pillow filters the room.

[PAUSE 10 SECONDS]

The world feels closer to the ground from here. The voices of the day are farther away.

[PAUSE 12 SECONDS]

Just listen to the quiet inside the pillow. The small sounds of the room, softened.

[PAUSE 15 SECONDS]

There is nothing that needs hearing right now. Just the low hum of a quiet night.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_noticing", "Just Noticing", "No judgment tonight. No commentary. Just noticing what is",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight we're practicing pure noticing.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

For the next few minutes, your only job is to notice things without judging them. Just observe.

[PAUSE 5 SECONDS]

Notice how your body feels right now. Not "good" or "bad" — just: heavy, light, warm, cool, tight, loose.

[PAUSE 10 SECONDS]

Notice a sound in the room. Not "annoying" or "nice." Just: there.

[PAUSE 10 SECONDS]

Notice your breathing. Not "right" or "wrong." Just: in, out.

[PAUSE 12 SECONDS]

Notice a thought that comes. Not "important" or "trivial." Just: there, passing.

[PAUSE 15 SECONDS]

This is enough. Just noticing.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_countdown", "Countdown to Sleep", "Ten to one. By zero, you are there",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're counting down to sleep tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

With each number I say, let yourself go ten percent deeper into rest.

[PAUSE 5 SECONDS]

Ten. Eyes closed. Body heavy.

[PAUSE 8 SECONDS]

Nine. A little heavier.

[PAUSE 10 SECONDS]

Eight. The room falling away.

[PAUSE 10 SECONDS]

Seven. Breathing slowing.

[PAUSE 12 SECONDS]

Six. Halfway there.

[PAUSE 12 SECONDS]

Five. Very comfortable.

[PAUSE 15 SECONDS]

Four. Almost asleep.

[PAUSE 15 SECONDS]

Three.

[PAUSE 15 SECONDS]

Two.

[PAUSE 15 SECONDS]

One.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_spine_long", "Lengthening the Spine", "Lie long. Imagine space between every vertebra. Let your spine exhale",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We'll start with the spine tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Imagine your spine as a chain of beads, from the base of your skull to your tailbone. Each bead is a vertebra.

[PAUSE 10 SECONDS]

As you breathe in, imagine very slight spaces opening between each bead.

[PAUSE 10 SECONDS]

Your spine is growing longer, vertebra by vertebra.

[PAUSE 12 SECONDS]

The base of your skull lifts very slightly, away from your neck.

[PAUSE 10 SECONDS]

Your lower back releases toward the bed.

[PAUSE 12 SECONDS]

The whole chain, loose and long, lying flat.

[PAUSE 15 SECONDS]

Your body is longer than when you started. And heavier.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_morning_self", "A Message to Tomorrow's You", "Before you sleep, leave tomorrow a note",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're sending a message forward tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think of the person you will be when you wake up tomorrow morning. Early light. First moments. What do you want that person to know?

[PAUSE 12 SECONDS]

One thing. Something true.

[PAUSE 12 SECONDS]

Maybe: you rested. Or: start slower tomorrow. Or simply: you are okay.

[PAUSE 12 SECONDS]

Whatever it is — say it now, to your morning self.

[PAUSE 15 SECONDS]

That message will be there when you wake up.

[PAUSE 15 SECONDS]

Go to sleep now. Tomorrow will find it.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_drift", "Drifting Off", "There is nothing holding you here. Let yourself drift",
        Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. This one is for letting yourself drift.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture yourself floating on very calm water. The water is warm. You are on your back, face to the sky.

[PAUSE 10 SECONDS]

The water holds you completely. You don't have to do anything to stay afloat.

[PAUSE 12 SECONDS]

A very gentle current is carrying you. Slowly, almost imperceptibly.

[PAUSE 12 SECONDS]

There is nowhere you need to go. The current carries you easily.

[PAUSE 15 SECONDS]

The sky overhead is darkening. The stars are appearing, one by one.

[PAUSE 15 SECONDS]

You are drifting. Softly. Completely held.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_unpack", "Unpacking the Day", "The backpack has been on long enough. Set it down. Take everything out",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're unpacking the day tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a backpack you've been wearing all day. Everything you carried — the stress, the tasks, the conversations, the unresolved things.

[PAUSE 10 SECONDS]

Slip the straps off your shoulders. Feel the weight come off.

[PAUSE 10 SECONDS]

Open the backpack. Take out the heaviest thing first. Set it on the floor.

[PAUSE 10 SECONDS]

Take out the next thing.

[PAUSE 10 SECONDS]

And the next.

[PAUSE 10 SECONDS]

The backpack is empty. You don't need to put anything back in. It can wait until morning.

[PAUSE 15 SECONDS]

Your shoulders are free.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_no_plans", "No Plans Needed Tonight", "For eight hours, nothing is required of you. Try believing that",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Nothing is required of you for the next several hours.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

No plan. No agenda. No performance review.

[PAUSE 10 SECONDS]

The only task between now and morning is to breathe and be still.

[PAUSE 10 SECONDS]

Your brain will try to give you plans anyway. It doesn't know how to stop. Just notice when it does, and remind it: nothing tonight.

[PAUSE 12 SECONDS]

No plans needed.

[PAUSE 12 SECONDS]

No decisions tonight.

[PAUSE 12 SECONDS]

No problems to solve.

[PAUSE 15 SECONDS]

Just this. Just now. Just stillness.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_journal_close", "Closing the Day's Journal", "One last entry before you sleep. Then close the book",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're closing the journal on today.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a journal open to today's date.

[PAUSE 8 SECONDS]

If today had a headline, what would it be? Just one line.

[PAUSE 12 SECONDS]

One thing you want to remember — something that happened, something you felt, something you learned.

[PAUSE 12 SECONDS]

One thing you're releasing — something that didn't go well, something you're letting go of.

[PAUSE 12 SECONDS]

The entry is complete.

[PAUSE 10 SECONDS]

Close the journal. Set it on the shelf.

[PAUSE 10 SECONDS]

Today is finished.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_stretch_release", "Stretch and Release", "One final stretch before sleep. Then everything goes soft",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. One last release before sleep.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll do one gentle stretch cycle to let the last tension go.

[PAUSE 5 SECONDS]

Inhale and reach your arms above your head — just a few inches off the bed. Hold.

[PAUSE 5 SECONDS]

Exhale and let them fall back down. Feel the release.

[PAUSE 10 SECONDS]

Curl your toes toward your knees, gently. Hold.

[PAUSE 5 SECONDS]

Release. Let them fall open.

[PAUSE 10 SECONDS]

Scrunch your face tightly. Hold.

[PAUSE 3 SECONDS]

Release completely.

[PAUSE 10 SECONDS]

One deep breath in.

[PAUSE 5 SECONDS]

Out — long and slow. Everything melting.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_just_this", "Just This Moment", "Not the past. Not tomorrow. Only right now. How is right now?",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to be very present tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

For a moment, set aside the past. Set aside tomorrow. Those are real, but they are not right now.

[PAUSE 10 SECONDS]

Right now: you are lying down. You are breathing. You are safe.

[PAUSE 10 SECONDS]

Right now: the room is quiet. The bed is soft. The night is here.

[PAUSE 12 SECONDS]

Right now: nothing is happening. Nothing needs to happen.

[PAUSE 15 SECONDS]

This moment is complete on its own.

[PAUSE 15 SECONDS]

Just this. Just now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_star_count", "Counting Stars", "Pick one star at a time. There is no end. That's the point",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going stargazing tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a clear night sky — no light pollution, the whole arc of the Milky Way visible.

[PAUSE 10 SECONDS]

Start at one edge of the sky and begin counting stars.

[PAUSE 10 SECONDS]

One. Two. Three.

[PAUSE 8 SECONDS]

Four. Five.

[PAUSE 10 SECONDS]

The numbers don't matter. The counting is the thing — something for the mind to do until it stops wanting to do anything.

[PAUSE 12 SECONDS]

Keep counting, as slowly as you like.

[PAUSE 15 SECONDS]

The sky goes on much further than the counting can follow.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_nothing_to_do", "Nothing To Do", "The rarest thing: nothing to do. It's yours right now",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Right now there is truly nothing you need to do.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Nothing to do.

[PAUSE 10 SECONDS]

No one is expecting anything from you right now.

[PAUSE 10 SECONDS]

The tasks that feel urgent are not, in fact, urgent at this hour.

[PAUSE 10 SECONDS]

There is nothing on tonight's agenda except this: be still.

[PAUSE 12 SECONDS]

Notice what it feels like to have nothing to do. If it feels uncomfortable, that's okay. Just notice.

[PAUSE 15 SECONDS]

Nothing to do. Nowhere to be.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_soft_sounds", "Listening to Soft Sounds", "The building, the street, the night. It's all sound without demand",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to listen tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Without trying to identify or explain them, notice the sounds around you.

[PAUSE 8 SECONDS]

There may be the sound of a building settling. Or a distant vehicle. Or your own breathing.

[PAUSE 10 SECONDS]

None of these sounds need anything from you. They are just happening.

[PAUSE 12 SECONDS]

Notice the quietest sound you can find. The sound underneath the sounds.

[PAUSE 12 SECONDS]

The night has a texture to it, made of all these small sounds layered together.

[PAUSE 15 SECONDS]

Just listening. No response needed.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_temperature", "Noticing Temperature", "Cool air, warm skin, the meeting point. That's all there is",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're noticing temperature tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Notice the temperature of the air on the parts of your skin that are uncovered.

[PAUSE 10 SECONDS]

Your hands. Your face. The cool-warm edge of the air meeting your skin.

[PAUSE 10 SECONDS]

Now notice the warmth under the covers. The heat your body has made.

[PAUSE 12 SECONDS]

There is a boundary — the edge where the cool meets the warm. Notice where it is.

[PAUSE 12 SECONDS]

Your body is making heat. Constant and quiet.

[PAUSE 15 SECONDS]

Just warmth and cool. Nothing else needed.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_gratitude_scan", "Gratitude Scan", "Three things. That's all you need",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're ending today with three things.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Three things you are thankful for from today. They don't have to be large.

[PAUSE 5 SECONDS]

Think of the first one. Something specific — a moment, a person, a thing that happened.

[PAUSE 12 SECONDS]

The second. Take your time.

[PAUSE 12 SECONDS]

The third.

[PAUSE 12 SECONDS]

Three things happened today that were worth something.

[PAUSE 10 SECONDS]

The day also had hard things. We're not erasing them. We're just making sure they don't have the last word.

[PAUSE 15 SECONDS]

Three good things.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_slow_scan", "Very Slow Body Scan", "Head to toe, unhurried. As slow as you need",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going slowly tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll move through the body very slowly. No rushing.

[PAUSE 5 SECONDS]

The very top of your head. Notice whatever is there.

[PAUSE 15 SECONDS]

Moving down slowly. Your temples. Your forehead.

[PAUSE 15 SECONDS]

Your eyes. Your jaw.

[PAUSE 15 SECONDS]

Your neck and throat.

[PAUSE 15 SECONDS]

Your shoulders. No hurry.

[PAUSE 15 SECONDS]

Your arms, all the way to your fingertips.

[PAUSE 15 SECONDS]

Your chest and belly.

[PAUSE 15 SECONDS]

Your legs.

[PAUSE 15 SECONDS]

Your feet.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_one_color", "Resting on One Color", "Pick a color. Fill the whole room with it. Sink into it",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. We're going to use color tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Choose a color. Any color — whatever comes to mind first.

[PAUSE 8 SECONDS]

Picture the room filling slowly with that color. Like a soft light, all one shade.

[PAUSE 10 SECONDS]

The floor, the walls, the ceiling — all gently lit with your color.

[PAUSE 10 SECONDS]

Your body, in the bed, surrounded by it.

[PAUSE 12 SECONDS]

The color is warm and even. It doesn't flicker. It just holds the room.

[PAUSE 15 SECONDS]

Stay inside your color. Nothing outside of it matters right now.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_already_done", "It Is Already Done", "Tomorrow's list exists. Tonight's job is rest. Those are two different things",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a simple reminder.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Today's work is done. Whatever happened — it happened. It's behind you.

[PAUSE 10 SECONDS]

Tomorrow's work has not started yet. It will come when it comes.

[PAUSE 10 SECONDS]

Right now, in the space between today and tomorrow, there is nothing. Just the night.

[PAUSE 12 SECONDS]

The night is not for working. It is for restoring the person who will work tomorrow.

[PAUSE 12 SECONDS]

Rest is not laziness. It is preparation.

[PAUSE 15 SECONDS]

It is already done for today. Tomorrow can have tomorrow.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_deep_earth", "Grounded in the Earth", "Feel the weight of the whole planet holding you up. You cannot fall",
        Soundscape.NIGHT, SceneKind.MEADOW, """
Welcome. We're going deep tonight.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Feel the bed under you. Solid and real.

[PAUSE 8 SECONDS]

Under the bed is the floor. Under the floor is the building. Under the building is the earth.

[PAUSE 10 SECONDS]

The whole mass of the planet is underneath you, holding you up.

[PAUSE 12 SECONDS]

You cannot fall. The earth will not let you go.

[PAUSE 12 SECONDS]

Feel that solidity moving through the floor, through the mattress, into your body.

[PAUSE 15 SECONDS]

You are grounded. The largest thing in your life is holding you, and it never lets go.

[PAUSE 20 SECONDS]

Goodnight.
"""),

    bed3("cnight_last_breath", "The Last Breath of the Day", "One final deep breath. Then put the day away",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is the last moment of your day.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We're going to take one final, deliberate breath to close the day.

[PAUSE 5 SECONDS]

Take the longest, slowest breath in you can manage. Fill all the way.

[PAUSE 8 SECONDS]

Hold it. Feel it.

[PAUSE 5 SECONDS]

And out — the longest, slowest exhale. All the way empty.

[PAUSE 8 SECONDS]

That was the day, going out.

[PAUSE 10 SECONDS]

Now breathe normally. Softly. Without effort.

[PAUSE 15 SECONDS]

The day is behind that breath. The night is ahead.

[PAUSE 15 SECONDS]

There is nothing left to do.

[PAUSE 20 SECONDS]

Goodnight.
"""),

)
