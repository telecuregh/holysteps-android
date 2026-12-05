package com.holysteps.app.data

/**
 * The weekly sermon: about fifteen minutes, spoken one-on-one in a calm, conversational voice, on a real part of life
 * (worry, grief, marriage, money, work, joy, doubt, sin, hope and more), comforted from Scripture with true stories
 * from the Bible, Church history and the lives of real people. Seventy sermons, one a week on the listener's chosen day. Each opens by naming
 * its passage ("Today's sermon is taken from ..."). Scripture is quoted from the World English Bible (public domain).
 */
object Sermons {
    /** Daily rotation (kept for older callers); the Faith tab uses [SermonWeek.current], which changes weekly. */
    fun today(epochDay: Int = todayEpochDay()): SanctuaryJourney = ALL[Math.floorMod(epochDay, ALL.size)]

    fun byId(id: String): SanctuaryJourney? = ALL.firstOrNull { it.id == id }?.let { resolve(it) }

    // ── Sermons the admins replaced from the console ─────────────────────────────
    // A content-library sermon with "replaces" set swaps in its recording (and its words, if given) for that built-in
    // sermon, everywhere it plays. Loaded from the last saved catalog at start, refreshed whenever the catalog is fetched.
    @Volatile private var overrides: Map<String, SanctuaryJourney> = emptyMap()
    @Volatile private var loaded = false

    /** The sermon as it plays now: the admins' recording when one replaces it, otherwise the built-in one. */
    fun resolve(sermon: SanctuaryJourney): SanctuaryJourney = overrides[sermon.id] ?: sermon

    /** Loads the replacements from the saved catalog once, so the first screen already plays the new recording. */
    fun ensureLoaded(context: android.content.Context) {
        if (loaded) return
        loaded = true
        applyLibrary(context, ContentLibrary.readCachedIndex(context.applicationContext, "sermon"))
    }

    fun applyLibrary(context: android.content.Context, items: List<ContentLibrary.Item>) {
        loaded = true
        overrides = items.filter { it.replaces.isNotBlank() }.mapNotNull { item ->
            val want = "sermon_${item.replaces}"
            val base = (ALL.asSequence() + FacingSermons.ALL + BibleSermons.BOOKS + BibleSermons.SEASONS)
                .firstOrNull { it.id == want || it.id == item.replaces } ?: return@mapNotNull null
            val url = ContentLibrary.cachedFile(context, item)?.let { android.net.Uri.fromFile(it).toString() } ?: item.url
            base.id to base.copy(
                title = item.title.ifBlank { base.title },
                script = item.script.ifBlank { base.script },
                premium = item.premium || base.premium,
                recordedUrl = url,
                recordedTakes = emptyList(),   // the admins' recording replaces every take
                narrator = null,
            )
        }.toMap()
    }

    private fun sermon(id: String, title: String, subtitle: String, scene: SceneKind, script: String) =
        SanctuaryJourney(id = "sermon_$id", title = title, subtitle = subtitle, moment = SanctuaryMoment.MORNING,
            script = script.trimIndent(), soundscape = Soundscape.NONE, scene = scene,
            narrator = com.holysteps.app.audio.VoicePacks.PREACHER)

    /** A sermon recorded as one audio file (Joel's voice): the script is shown as captions while it plays. */
    private fun recordedSermon(id: String, title: String, subtitle: String, scene: SceneKind, url: String, script: String, takes: List<String> = emptyList()) =
        SanctuaryJourney(id = "sermon_$id", title = title, subtitle = subtitle, moment = SanctuaryMoment.MORNING,
            script = script.trimIndent(), soundscape = Soundscape.NONE, scene = scene, recordedUrl = url, recordedTakes = takes)

    /** Seventy sermons, in the order the weeks play them. The last nine are each built around one real person's life
     *  (the last three without the person's name). */
    val ALL: List<SanctuaryJourney> by lazy { listOf(
        recordedSermon("joel_joseph_waiting", "When You're Tired of Waiting", "Waiting · Genesis 37–50 · Habakkuk 2", SceneKind.DAWN, "https://holysteps.org/sermon-audio/joel_joseph.979137e768af.mp3", """
You know what nobody tells you about waiting? It's not the big moments that wear you down. It's the regular Tuesday afternoons. It's checking your phone again, and there's nothing. It's lying in bed at night, doing the math on how long it's been... and wondering if it's ever actually going to change.

Maybe for you it's a job. You've sent out application after application, and you've stopped even getting the rejection emails. Maybe it's a relationship you've been praying about for years. Maybe it's your health, or a kid who won't call you back, or money that never stretches far enough. And people mean well. They say, "It'll happen when it's supposed to." And you nod, but inside you're thinking, okay, but when? Because I'm tired.

David felt that too. In Psalm thirteen, verse one, he prays, "How long wilt thou forget me, O Lord? for ever?" That's in the Bible. So if you've ever asked God, how long, you're in good company. Today I want to talk about the real side of waiting.

Open your Bible to Genesis, chapter thirty-seven. It's the story of Joseph. Verse two tells us he was seventeen years old. And verse three says, "Now Israel loved Joseph more than all his children... and he made him a coat of many colours." He's his dad's favorite, and honestly, he's a little full of himself. He has dreams that one day he'll be someone important. And his brothers can't stand it.

So one day, out in the middle of nowhere, they throw him into a pit. And verse twenty-eight says they sold him to traders "for twenty pieces of silver," and the traders carried him off to Egypt.

Seventeen years old. Sold by his own family. Hauled off to a country where he doesn't speak the language, doesn't know anybody, and doesn't even own himself anymore.

But look at Genesis thirty-nine, verse two. "And the Lord was with Joseph, and he was a prosperous man." Even as a slave, God was with him. He works so hard in Potiphar's house that he's put in charge of everything. Things are finally turning around. And then Potiphar's wife lies about him, and he's thrown into prison for something he didn't do.

Have you ever been there? You did it right. You were honest. You kept your word... and it still blew up in your face? That's a special kind of hurt. It makes you wonder if doing right even matters.

But verse twenty-one says, "But the Lord was with Joseph, and shewed him mercy." Even in prison. So Joseph keeps going, and he ends up running the place. Then two of Pharaoh's officials land in there with him. They both have strange dreams, and Joseph explains them. The cupbearer is going to get his job back. And in chapter forty, verse fourteen, Joseph says to him, "But think on me when it shall be well with thee... and make mention of me unto Pharaoh, and bring me out of this house."

Remember me. That's all he asks.

And verse twenty-three says, "Yet did not the chief butler remember Joseph, but forgat him."

Forgot him. And chapter forty-one, verse one, tells us how long. "At the end of two full years." Two years. Every day, Joseph's probably thinking, maybe today. Maybe today the door opens. And it doesn't.

I think a lot of us live right there, in that two years. You made the call. You sent the message. You said the prayer. And then... silence. And silence feels like being forgotten.

But here's what I want you to see. Genesis forty-one, verse forty-six, says, "And Joseph was thirty years old when he stood before Pharaoh." He was sold at seventeen. That's thirteen years of waiting. And when the day came, it came fast. Pharaoh has a dream nobody can explain, the cupbearer suddenly remembers, and in one afternoon, Joseph goes from a prison cell to second in command over all of Egypt.

Waiting isn't the same as nothing happening. God was working the whole time. Joseph was learning how to manage, how to lead, how to stay honest when nobody was watching. The pit and the prison weren't detours. They were the road.

And years later, when his brothers come to Egypt starving, Joseph's the one with the food. And he says to them, in Genesis fifty, verse twenty, "But as for you, ye thought evil against me; but God meant it unto good, to bring to pass, as it is this day, to save much people alive."

He didn't pretend it didn't hurt. He called it evil. But God turned it into something that saved a whole nation, including them. Romans eight, verse twenty-eight, says the same thing. "And we know that all things work together for good to them that love God."

And we see this in real life too. Take Harland Sanders. He spent years running a little roadside restaurant in Kentucky. Then a new highway bypassed his town, and the business dried up. He was in his sixties, living on a small check, and most people would've called it over. Instead he got in his car and drove around offering his chicken recipe to restaurants. That's how Kentucky Fried Chicken started. Late doesn't mean never.

Or think about someone you know who waited years for a child, or for a marriage to heal, or for a loved one to come home sober. Some of the best stories you've ever heard started with a long, quiet wait.

Lamentations three, verses twenty-five and twenty-six, says, "The Lord is good unto them that wait for him, to the soul that seeketh him. It is good that a man should both hope and quietly wait for the salvation of the Lord." Hope and quietly wait. Not panic. Not give up. Hope, and wait.

And I know that's hard. Because when you're waiting, your mind fills the silence with the worst story it can come up with. Nobody wants me. It's never going to happen. God forgot. But Joseph's story says the silence isn't the whole truth. While he sat in that prison, God was lining up a dream in Pharaoh's head, a cupbearer's memory, and a famine that hadn't even started yet. All of it was moving. He just couldn't see it from where he was sitting. And neither can you. But that doesn't mean it isn't moving.

Habakkuk two, verse three, says, "For the vision is yet for an appointed time... though it tarry, wait for it; because it will surely come." Though it tarry. Even if it's slow. God isn't promising quick. He's promising sure.

Let's pray.

Father, you see the person listening right now, and you know exactly what they're waiting for. You know how long it's been. Give them strength for today. Remind them they're not forgotten. And when the answer comes, let them see your hand in all of it. In Jesus' name, amen.

Before you go, let's pull out what we can actually take with us.

Here's the first takeaway. Silence isn't the same as being forgotten. Twice the Bible says, "the Lord was with Joseph," and both times Joseph was in chains. God never lost track of him.

Second, be faithful in the small things first. Joseph ran a household, then a prison, and only then a country. Whatever's in front of you this week, do it well. It's training for what's coming.

Third, the waiting shapes you for the answer. If Joseph had been rescued early, he might not have been ready to lead.

Now, some advice for this week. First, keep your integrity, even when nobody's rewarding it. Joseph lost his job for doing right, but his character is what carried him. Second, don't let bitterness move in while you wait. Joseph had every reason to hate his brothers, and he fed them anyway. Third, keep showing up. Psalm twenty-seven, verse fourteen, says, "Wait on the Lord: be of good courage, and he shall strengthen thine heart." Courage is part of waiting. And fourth, remember the people still waiting. When things turn around for you, don't be the cupbearer. Make the call. Send the message.

So here's your challenge. Write down one thing you're waiting on. Under it, write one way God has come through for you before. Read both every morning this week, and let the second one talk louder than the first.

Your door is going to open. Keep walking till it does. I'll talk to you soon.
"""),
        recordedSermon("joel_peter_replaying", "When You Can't Stop Replaying It", "Second chances · Luke 22 · John 21", SceneKind.DUSK, "https://holysteps.org/sermon-audio/joel_peter.1861d316aeb3.mp3", """
You ever have one of those moments you can't stop replaying? You're driving, or you're in the shower, or you're just trying to fall asleep... and there it is again. The thing you said. The thing you did. The thing you didn't do when you should have. And every time it comes back, you feel it all over again, right in your chest.

Maybe it was something you said to your kid when you were tired and angry. Maybe it was a promise you broke. Maybe you walked away from someone who needed you. Or maybe it's bigger than that, and you've never told anybody. And you've kind of decided, somewhere deep down, that this is just who you are now. That God might forgive other people... but you? You've gone too far.

I want to talk to you about that today. Because I think a lot of us are carrying something we were never meant to carry this long.

Let me tell you about Peter. Peter's one of my favorite people in the whole Bible, honestly, because he's so human. He's loud. He's impulsive. He talks before he thinks. He's the guy who jumps out of the boat to walk on water, and then panics halfway there. But he loves Jesus. He really does.

And the night before Jesus is crucified, they're sitting around a table, and Jesus tells them that they're all going to run. And Peter, being Peter, says, "Not me. Even if everybody else leaves, I won't. I'll go to prison with you. I'll die with you." And he means it. He absolutely means it.

And Jesus looks at him and says, "Peter, before the rooster crows tonight, you're going to say you don't even know me. Three times."

A few hours later, Jesus is arrested. And Peter follows, but from a distance. He ends up in a courtyard, warming his hands by a fire, trying to blend in. And a servant girl looks at him and says, "Hey, weren't you with him?" And Peter says, "No. I don't know what you're talking about."

Then somebody else says it. And he says no again. And then a third person says, "Come on, you're obviously one of them, your accent gives you away." And Peter starts cursing, and he says, "I don't know the man!"

And right then, the rooster crows.

And Luke tells us something that just breaks my heart every time I read it. He says that the Lord turned, and looked at Peter. Can you imagine that? Jesus, beaten, being dragged from one place to another... and across that courtyard, their eyes meet. And Peter remembers. And he goes outside, and he weeps. Not a little. The Bible says he wept bitterly.

Have you ever had a moment like that? Where you didn't just fail... you failed at the exact thing you swore you'd never fail at? That's a different kind of pain. Because it's not just that you messed up. It's that you found out you're not who you thought you were.

And here's the thing. A couple of days later, Jesus dies. And as far as Peter knows, that look in the courtyard was the last time he'd ever see him. The last thing between them was "I don't know the man." Think about carrying that.

But then... Sunday comes. The tomb is empty. And when the angel tells the women what happened, he says something really specific. He says, "Go, tell his disciples... and Peter." And Peter. Mark sixteen, verse seven. Out of everybody, Peter gets mentioned by name. Like God knew exactly who would think they didn't count anymore.

And it gets better. A little while later, Peter's gone back to fishing. I think he just didn't know what else to do with himself. He's out on the lake all night and catches nothing. And in the morning, there's someone on the shore, calling out to them. And it's Jesus. And he's cooking them breakfast.

Now, I want you to notice something. Jesus makes a fire. A charcoal fire. And the last time Peter stood by a charcoal fire, he was denying he ever knew him. I don't think that's an accident. I think Jesus brings him right back to the place where it all fell apart... not to shame him, but to heal him there.

And Jesus asks him, "Peter, do you love me?" And Peter says, "Yes, Lord, you know I love you." And Jesus says, "Feed my sheep." And then he asks again. And again. Three times. One for every time Peter said no.

He doesn't lecture him. He doesn't make him grovel. He doesn't say, "Well, you really let me down." He just gives Peter a chance to say yes as many times as he said no. And then he gives him a job. He trusts him again.

And that same Peter, a few weeks later, stands up in front of thousands of people in Jerusalem and tells them about Jesus. The guy who couldn't admit it to a servant girl by a fire. That's what grace does.

And honestly, I've seen that in regular life too. Think about the dad who missed most of his kids' childhood because of drinking, and finally gets sober in his fifties. He figures it's too late. And then one day his grown son calls and says, "Hey, you want to come watch the game?" It's not a big speech. It's just a seat on the couch. But it's everything. Or the woman who lost a friendship over something cruel she said years ago, and finally writes the letter. And the friend writes back, "I've been hoping you'd reach out." Sometimes the door you think is locked was never locked at all. You just never knocked.

That's the kind of God we're talking about. He's not standing at the door with his arms crossed. He's the one who's been waiting for you to knock.

So let me get real with you for a minute, because I don't want this to just be a nice story.

First, your failure isn't the end of your story. I know it feels like it. I know the voice in your head keeps saying you've ruined everything. But Peter's worst night wasn't his last chapter. And yours isn't either. There's a verse in Lamentations that says God's mercies are new every morning. Every morning. Not once a year. Not when you've earned it back. Every single morning.

Second, God already knows. That's actually good news. Jesus told Peter he would fail before he ever did it. He wasn't surprised. And he still chose him. Whatever you're hiding, God isn't going to find out and change his mind about you. He already knew, and he's still here.

Third, being forgiven isn't the same as pretending it didn't happen. Peter wept. He felt it. If you hurt somebody, it's okay to feel that. It's okay to apologize, and make it right where you can. But there's a difference between feeling sorry and living in punishment for the rest of your life. Jesus didn't come to the shore to remind Peter of the courtyard. He came to give him his future back.

And fourth... let yourself be loved again. That's the hard one, isn't it? Sometimes it's easier to believe God forgives you than to actually let it in. But First John says if we confess our sins, he is faithful and just to forgive us our sins, and to cleanse us from all unrighteousness. All of it. Not most of it. All.

So maybe today's your breakfast on the beach. Maybe this is where God's meeting you, right in the middle of the thing you can't stop replaying. And he's not asking you to explain yourself. He's just asking, "Do you love me?"

And you can say yes. Even if it's shaky. Even if you've said no before. Say yes anyway.

Because the same Jesus who looked at Peter across that courtyard is looking at you right now. And it's not a look of disgust. It never was. It's the look of someone who already knew, already forgave, and is already waiting on the shore with breakfast.

Take a breath. Put it down. You don't have to carry it anymore. Let's pray.

Father, you know the thing we keep replaying. You know the moment we wish we could take back. Thank you that you're not finished with us. Help us believe it's really forgiven, all of it. Meet us on the shore, the way you met Peter, and give us our future back. In Jesus' name, amen.

Before you go, I want to slow down for a minute and pull out what we can actually take with us. Because a story's only worth something if it changes how you live on Monday.

So here's the first takeaway. Your worst moment isn't your whole story. Peter's lowest night was followed by his biggest calling. So when that old moment starts replaying, say it out loud if you have to... that's not the end of me.

Second, God meets you where you fell. Jesus lit a fire right where Peter had failed. So don't run from the hard places in your life. That might be exactly where healing starts.

Third, forgiveness grows when you act on it. Peter didn't just feel forgiven. He got back up and fed the sheep. So this week, do one small thing. Make the call. Send the apology. Show up again.

Now, a few life lessons I hope you hold onto. Be careful about big promises made in the heat of the moment. Peter meant every word, but strength isn't something you announce. It's something you build, one honest day at a time.

Next, be quick to give people a second chance, because you've needed one too. Somebody in your life is waiting by their own fire, wondering if they still count. Be the one who tells them they do.

And last, guilt and grace don't sound the same. Guilt says you're finished. Grace says, let's start again. Learn to tell the difference, and only listen to one of them.

So this week, here's your challenge. Write down the one thing you keep replaying. Pray over it. Then tear it up. And every time it comes back, remember the shore, the fire, and the breakfast.

You're not finished. Not even close. I'll talk to you soon.
"""),
        recordedSermon("joel_after_the_loss", "After the Loss", "Grief · Ruth 1–4 · Psalm 34", SceneKind.MEADOW, "https://holysteps.org/sermon-audio/joel_loss.1e8fc5c73f2e.mp3", """
Have you ever lost something, and the world just kept going like nothing happened? The funeral's over. The casseroles stop coming. Everybody goes back to their lives. And you're standing in the kitchen at seven in the morning, and it hits you all over again. They're really gone.

Maybe it's a person. A parent, a spouse, a child, a friend. Maybe it's a marriage that ended, or a job you gave twenty years to, or the life you thought you'd have by now. Grief comes in a lot of shapes. And people want you to be better by now. Sometimes you want you to be better by now. But you're not. And that's okay.

Psalm thirty-four, verse eighteen, says, "The Lord is nigh unto them that are of a broken heart." Nigh means close. If your heart is broken today, God isn't far away. He's closer than you think. So let's talk about grief, and what God does on the other side of it.

Open your Bible to the book of Ruth, chapter one. It starts with a woman named Naomi. There's a famine in Israel, so she and her husband, Elimelech, and their two sons move to the country of Moab to survive. And then verse three says, "And Elimelech Naomi's husband died; and she was left, and her two sons."

Her sons marry two local women, Orpah and Ruth. And for about ten years, life goes on. And then verse five. "And Mahlon and Chilion died also both of them; and the woman was left of her two sons and her husband."

The woman was left. That's such a lonely phrase, isn't it? Naomi is a widow, in a foreign country, with no sons, no income, and no future that she can see. So she decides to go home to Bethlehem. And she tells her daughters-in-law, go back to your own mothers. Start over. There's nothing left for you with me.

Orpah cries, kisses her, and goes home. And honestly, that's not wrong. But Ruth won't leave. And she says one of the most beautiful things in the whole Bible. Chapter one, verse sixteen. "Intreat me not to leave thee, or to return from following after thee: for whither thou goest, I will go; and where thou lodgest, I will lodge: thy people shall be my people, and thy God my God."

Think about that. Ruth just lost her husband too. She's grieving. And instead of going back to what's comfortable, she chooses to stay with someone who's hurting.

So they walk all the way back to Bethlehem. And when they get there, the women of the town see Naomi and say, is that really Naomi? And listen to how she answers, in verses twenty and twenty-one. "Call me not Naomi, call me Mara: for the Almighty hath dealt very bitterly with me. I went out full, and the Lord hath brought me home again empty."

Naomi's name means pleasant. Mara means bitter. She's saying, don't call me pleasant anymore. Call me bitter. That's who I am now.

And I'm so glad the Bible lets her say that. She doesn't fake it. She tells God exactly how she feels. And God doesn't strike her down. He doesn't scold her for being angry. He just keeps working.

Because look at the very next verse. Verse twenty-two. "They came to Bethlehem in the beginning of barley harvest." Naomi thinks she came home empty. But she came home at harvest time. She just couldn't see it yet.

Ruth goes out to pick up leftover grain in the fields, so they'll have something to eat. And chapter two, verse three, says, "her hap was to light on a part of the field belonging unto Boaz." Her hap. Like it just happened. But Boaz turns out to be one of Naomi's relatives, a good and generous man. He notices Ruth. He protects her. He makes sure she gets extra grain. And he says to her, in verse twelve, "The Lord recompense thy work, and a full reward be given thee of the Lord God of Israel, under whose wings thou art come to trust."

When Ruth comes home with all that grain and tells Naomi whose field it was, something shifts in Naomi. For the first time in this whole story, she blesses God. Chapter two, verse twenty. "Blessed be he of the Lord, who hath not left off his kindness to the living and to the dead."

The bitter woman just praised God. That's what kindness can do to a grieving heart.

And you know how it ends. Boaz marries Ruth, and they have a son. And the women of the town come to Naomi and say, in chapter four, verses fourteen and fifteen, "Blessed be the Lord, which hath not left thee this day without a kinsman... And he shall be unto thee a restorer of thy life, and a nourisher of thine old age." And Naomi holds that baby in her arms.

And verse seventeen tells us the baby's name was Obed, "he is the father of Jesse, the father of David." King David. Which means Jesus came through that family line. Out of Naomi's worst years, God was building something that would bless the whole world.

We see that kind of thing in real life too. Back in eighteen seventy-three, a man named Horatio Spafford sent his wife and four daughters ahead of him on a ship to Europe. The ship sank in the Atlantic. All four of his girls died. His wife survived, and she sent him a telegram with two words. Saved alone. Spafford got on the next ship to go to her. And when they passed near the place where his daughters had died, he wrote a hymn that people still sing today. It's called, It Is Well with My Soul. He didn't write it because the pain was gone. He wrote it in the middle of it.

And maybe you know someone like that. The widow who started a grief group so nobody else would sit alone. The parents who lost a child and now spend their weekends helping other families. Pain doesn't get the last word. God can grow a harvest out of ground that looks dead.

Psalm thirty, verse five, says, "Weeping may endure for a night, but joy cometh in the morning." The night might be long. But morning is coming.

Let's pray.

Father, you see every person listening who's carrying a loss today. You know their names, and you know who they're missing. Be close to the brokenhearted, like you promised. Send them a Ruth, someone who won't leave. And when they can't see it yet, let them trust that harvest is coming. In Jesus' name, amen.

Before you go, let's pull out what we can actually take with us.

Here's the first takeaway. It's okay to be honest about your grief. Naomi said, call me bitter. God didn't reject her for it. You can bring Him your real feelings.

Second, empty is not the end. Naomi said she came home empty, but she came home at harvest. You may be closer to your next season than it feels.

Third, God works through people. He didn't drop food from the sky for Naomi. He sent Ruth, and then Boaz. Look for the people He's sending you.

Now, some advice for this week. First, don't rush your grief. There's no deadline. Jesus said in Matthew five, verse four, "Blessed are they that mourn: for they shall be comforted." Mourning isn't weakness. It's love with nowhere to go.

Second, let people in. When someone offers to sit with you, bring dinner, or take a walk, say yes. That might be your Ruth.

Third, if you know someone who's grieving, be a Ruth. Don't just say, let me know if you need anything. Show up. Romans twelve, verse fifteen, says, "weep with them that weep." Sometimes the best thing you can say is nothing. Just be there.

And fourth, if the sadness gets so heavy you can't function, or you can't see a way forward, talk to a doctor or a counselor. Getting help is not a lack of faith. It's part of how God heals.

So here's your challenge. If you're grieving, write down one memory you're thankful for, and one thing you'd like to tell God honestly. And if you're not grieving right now, think of one person who is, and reach out to them this week.

You're not empty forever. Harvest is coming. I'll talk to you soon.
"""),
        recordedSermon("joel_elijah_tired", "When You're Too Tired", "Rest · 1 Kings 19 · Matthew 11 · Isaiah 40", SceneKind.NIGHT, "https://holysteps.org/sermon-audio/joel_elijah.7666391092de.mp3", """
You know that kind of tired that sleep doesn't fix? I'm not talking about staying up too late watching something. I mean the tired where you wake up and you're already behind. Where your body's out of bed, but the rest of you is still lying there. Where somebody asks, "How are you?" and you say "Good," because the real answer would take an hour. If that's you right now, I want to sit with you for a few minutes. Because there's a man in the Bible who felt exactly like that. And the way God handled him might surprise you.

His name was Elijah. And honestly, if anybody should've been on top of the world, it was him. He'd just had the biggest win of his life. On Mount Carmel, he stood up against four hundred and fifty prophets of Baal. He prayed, and fire fell from heaven. The whole nation saw it. People fell on their faces and said the Lord is God. Then he prayed again, and the rain came back after three and a half years of drought.

But then one message shows up. Queen Jezebel sends word that she's going to kill him by this time tomorrow. And this man who just called down fire from heaven gets up and runs. The Bible says in First Kings, chapter nineteen, "He himself went a day's journey into the wilderness, and came and sat down under a juniper tree. Then he requested for himself that he might die, and said, 'It is enough. Now, O Lord, take away my life; for I am not better than my fathers.'"

Read that again slowly. "It is enough." That's a man who's done. Not a little discouraged. Done.

And here's what gets me. This happened right after his biggest victory. Not after a failure. After a win. And I think that's something we don't talk about enough. Sometimes the crash comes right after you've been strong for a long time. You held it together through the hospital visits. You kept the house running while your spouse was out of work. You pushed through the busy season at your job. You got everybody through the move, the funeral, the semester. And then, when it's finally over, you just fall apart. And you think, what's wrong with me? Everything's fine now. Why do I feel like this?

Nothing's wrong with you. You're human. Elijah was human too. James says it plainly in the New Testament. "Elijah was a man with a nature like ours." Same tiredness. Same fear. Same moment of, I can't do this anymore.

Picture a nurse who's been pulling doubles for months. She's good at her job. People count on her. She's the one who stays calm when everyone else is panicking. And then one night she gets home, sits in her car in the driveway, and can't make herself go inside. She just sits there. Engine off. Staring at nothing. That's the broom tree. That's the wilderness. And maybe you've had your own version of that driveway.

Or think about a dad who got laid off. He's sending out applications every day. He's smiling at dinner so the kids won't worry. He's telling his wife it'll work out. But inside, he's running on fumes. Every rejection email chips off a little more. Nobody sees it, because he's good at hiding it. That's Elijah too. Strong on the outside. Under the tree on the inside.

So what does God do with a man who's this low? This is the part I love. He doesn't lecture him. He doesn't say, "Elijah, I just sent fire from heaven, where's your faith?" He doesn't give him a pep talk. Look at what actually happens. The Bible says, "He lay down and slept under a juniper tree; and behold, an angel touched him, and said to him, 'Arise and eat!' He looked, and behold, there was at his head a cake baked on the coals, and a jar of water. He ate and drank, and lay down again."

God let him sleep. Then God fed him. And then God let him sleep again.

That's it. That was the first step of the healing. Not a sermon. A nap and a meal. And honestly, some of us need to hear that. Sometimes the most spiritual thing you can do is go to bed. We act like rest is weakness. But God built rest into the world from the very beginning. He rested on the seventh day, and He wasn't even tired.

Then the angel comes back a second time. And I love what he says. "Arise and eat, because the journey is too great for you." Did you catch that? God didn't say, "You should be able to handle this." He said, "This is too much for you." God admitted it. The road really was too long. Elijah wasn't being dramatic. He wasn't weak. The load was just too heavy for one person. And God's answer wasn't, try harder. It was, let Me strengthen you.

There's something freeing about that. You can stop pretending you've got it all handled. God already knows you don't. And He's not disappointed. He's bringing bread.

Now, after Elijah gets his strength back, he travels forty days to Mount Horeb. He goes into a cave. And God asks him a question. "What are you doing here, Elijah?" And Elijah pours it all out. He says, I've worked so hard for You. Everyone's turned away. They've killed the other prophets. And I'm the only one left. And now they're after me too.

Ever felt like that? Like you're the only one who cares? The only one holding everything together? The only one trying? That feeling is so heavy. And it's usually not true. But when you're exhausted, it sure feels true.

Then God tells him to go stand on the mountain, because the Lord is about to pass by. And here's what happens. "Behold, the Lord passed by, and a great and strong wind tore the mountains, and broke in pieces the rocks before the Lord; but the Lord was not in the wind. After the wind an earthquake; but the Lord was not in the earthquake. After the earthquake a fire passed; but the Lord was not in the fire. After the fire, there was a still small voice."

A still small voice. A gentle whisper.

Elijah was used to God in the fire. That's how God had shown up on Mount Carmel. Big, loud, unmistakable. But this time, when Elijah was broken, God didn't come in the big stuff. He came quietly. Softly. Close enough to whisper.

And I think that's how God often meets us when we're worn out. Not always with a dramatic answer. Sometimes it's quieter than that. A friend who texts at the exact right moment. A verse you read that suddenly feels like it was written just for you. A morning where the heaviness lifts a little, and you can breathe again. That's the whisper. And you can miss it if you're only looking for fire.

Then God does one more thing for Elijah. He gives him the truth he couldn't see. God says, "Yet I reserved seven thousand in Israel, all the knees which have not bowed to Baal." In other words, you're not alone. You never were. There are seven thousand others standing where you're standing. You just couldn't see them from inside that cave.

And God gives him a friend. He sends Elijah to find a young man named Elisha, who becomes his helper and walks with him for the rest of his ministry. God's answer to Elijah's loneliness was a person. Somebody to share the load.

Jesus said something that fits right here. In Matthew eleven He says, "Come to me, all you who labor and are heavily burdened, and I will give you rest." Notice He doesn't say, come to Me once you've got yourself together. He says come while you're heavy. Come tired. Come worn out. That's the invitation.

And David wrote in Psalm twenty-three, "He makes me lie down in green pastures. He leads me beside still waters. He restores my soul." He makes me lie down. Sometimes God has to make us rest, because we won't do it on our own.

So let me leave you with a few things to carry with you this week.

First, being tired doesn't mean you've failed. Elijah crashed right after his greatest moment. Exhaustion isn't a sign that your faith is weak. It's a sign you've been carrying a lot. Be as kind to yourself as God was to Elijah.

Second, take care of your body, and don't feel guilty about it. God's first answer was sleep, food, and water. So go to bed a little earlier this week. Eat an actual meal, sitting down. Drink some water. Take a walk outside. That's not selfish. That's how God made you.

Third, the journey really might be too much for you alone. That's okay. Stop trying to prove you can do it by yourself. Ask God for strength every morning, even if it's just one sentence. Something like, "Lord, today is too big for me, so please carry me through it."

Fourth, listen for the whisper. Don't only look for the big dramatic answer. Pay attention to the small things. The kind word. The verse that sticks with you. The moment of peace you didn't expect. God is often in the quiet.

And fifth, you're not as alone as you feel. There are people around you who care, even when you can't see them from inside your cave. So this week, tell one person the truth. When someone asks how you're doing, try saying, "Honestly, I'm tired." Call that friend you've been meaning to call. Let somebody help. God sent Elisha to Elijah. He may be sending someone to you right now.

And look, if you're somewhere really dark right now, like Elijah under that tree saying it's enough, please don't sit there alone. Talk to someone today. If you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live. Reaching out isn't weakness. It's exactly what Elijah's story shows us. God sends help, and it's okay to take it.

So rest a little. Eat something good. Breathe. And remember what Isaiah wrote. "But those who wait for the Lord will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint."

Your strength will come back. Maybe not all at once. Maybe a little bit at a time, like a meal under a tree, and then another. But it'll come back. The same God who fed Elijah in the wilderness sees you right where you are. And He's not done with you. Not even close.
"""),
        recordedSermon("joel_genesis_hiding", "When You Want to Hide", "Shame · Genesis 1–3 · Psalm 139 · 1 John 1", SceneKind.DAWN, "https://holysteps.org/sermon-audio/joel_genesis.d6f1a9dee200.mp3", takes = listOf("https://holysteps.org/sermon-audio/joel_genesis.d6f1a9dee200.mp3", "https://holysteps.org/sermon-audio/joel_genesis_a.0a4761bc8317.mp3", "https://holysteps.org/sermon-audio/joel_genesis_b.0a22d103756a.mp3"), script = """
You ever do something you're ashamed of, and then just... avoid people? You don't answer the text. You skip the family dinner. You stay busy so nobody gets close enough to ask how you're really doing. And it's not because you don't love them. It's because you're scared of what they'll see. I think most of us know that feeling better than we'd like to admit. And it turns out it's one of the oldest feelings in the world. It shows up in the third chapter of the Bible.

Let's go back to the very beginning. In Genesis, chapter one, God makes everything. Light, water, land, animals, and then people. And when He's done, the Bible says, "God saw everything that he had made, and, behold, it was very good." Very good. That's how the story starts. Not with shame. Not with failure. With God looking at what He made and smiling.

Then Adam and Eve eat the one fruit God told them not to eat. You know the story. And the first thing that happens isn't lightning from the sky. It's that they suddenly feel exposed. They grab fig leaves and try to cover up. And then this happens. The Bible says, "They heard the Lord God's voice walking in the garden in the cool of the day, and the man and his wife hid themselves from the presence of the Lord God among the trees of the garden."

They hid. From God. Behind trees. Which, honestly, is kind of funny when you think about it. You can't hide from the One who made the trees. But that's what shame does. It doesn't make sense. It just makes you want to disappear.

And here's the part I can't get over. God goes looking for them. The Bible says, "The Lord God called to the man, and said to him, 'Where are you?'"

Now think about that. God knew exactly where Adam was. He wasn't confused. He wasn't searching the bushes. That question wasn't for God's information. It was an invitation. It was God saying, come out. Talk to Me. Don't stay back there alone.

And Adam answers with the most honest sentence in the whole chapter. "I heard your voice in the garden, and I was afraid, because I was naked; and I hid myself." I was afraid, and I hid myself. That's it. That's what so many of us are doing right now. We're afraid, so we hide.

Maybe you're hiding from God because you think He's done with you. You messed up again. The same thing you promised you'd never do again. And now praying feels fake, so you just stopped. Or maybe you're hiding from people. You lost the job, and you haven't told your parents. You're behind on the bills, and you keep saying everything's fine. You relapsed, and you haven't told your sponsor. You said something cruel to your kid, and you can't bring yourself to apologize. So you stay behind the trees.

Picture a young guy who got kicked out of college. He doesn't tell his family. Every morning he leaves the house with his backpack like he's going to class. He sits in a coffee shop all day. Comes home at dinner and says classes were fine. Weeks go by. Then months. The lie gets heavier every single day. And the crazy thing is, when it finally comes out, his mom doesn't scream. She just cries and says, "Why didn't you tell me? I would've helped you." He spent all that time hiding from the one person who would've run toward him.

That's what God is like. He runs toward us. He walks into the garden calling our name.

Now, I want to be honest. There were consequences in that garden. God didn't pretend it didn't matter. Sin has real fallout, and Adam and Eve felt it. Life got harder. But look at what God does right before they leave the garden. The Bible says, "The Lord God made garments of animal skins for Adam and for his wife, and clothed them."

God made them clothes. With His own hands, so to speak. He took away their flimsy fig leaves and gave them something real. That's not a God who's disgusted with you. That's a God who covers your shame even while you're dealing with the mess you made.

And that whole story keeps going through the rest of the Bible. Thousands of years later, Jesus said it plainly. "For the Son of Man came to seek and to save that which was lost." To seek. He's still doing what He did in the garden. Still walking. Still calling. Still asking, where are you?

David wrote about this too. In Psalm one thirty-nine he says, "Where could I go from your Spirit? Or where could I flee from your presence?" And he's not saying that like it's scary. He's saying it like it's a relief. There's no place you can go where God stops caring about you. Not the bottom of a bottle. Not the worst thing you ever did. Not the secret nobody knows.

And here's the promise for anybody who's ready to come out from behind the trees. First John says, "If we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness." And Romans says, "There is therefore now no condemnation to those who are in Christ Jesus." No condemnation. None. Not a little. None.

So let me leave you with a few things to hold onto this week.

First, shame lies to you. It tells you that if anybody really saw you, they'd leave. But God already sees you. All of you. And He's still calling your name. He didn't wait for Adam to clean himself up. He came looking while Adam was still hiding.

Second, answer the question. When God asks, where are you, just tell Him the truth. You don't need fancy words. Adam's prayer was basically, I was scared, so I hid. You can pray that exact thing tonight. "God, I've been hiding. Here's why." That's a real prayer. Maybe the realest one you've prayed in a while.

Third, trade your fig leaves for what God gives. Fig leaves are all the ways we try to cover ourselves. Staying busy. Acting fine. Being funny so nobody gets serious. Working so hard nobody notices what's wrong. Those things don't last. Let God cover you instead. His forgiveness actually holds up.

Fourth, come out from behind the trees with at least one person. Pick somebody safe. A friend, your spouse, a counselor, a pastor you trust. Tell them the thing you've been hiding. You don't have to tell everybody. Just one. Hiding gets lighter the moment somebody else knows.

And fifth, remember how the story started. Very good. Before you ever messed up, God looked at what He made and called it very good. Your mistakes are real. But they're not the first word about you, and they're not the last one either.

So wherever you are right now, in a parked car, at the kitchen table, lying awake at two in the morning... God's asking the same question He asked in the garden. Where are you? Not because He's angry. Because He misses you. And He's already walking your way.
"""),
        sermon("when_god_feels_far", "When God Feels Far", "Faith not feelings · Hebrews 11 · Psalm 22", SceneKind.DUSK, """
You ever pray, and it feels like the words just hit the ceiling and fall back down? You say the same things you've always said. You sit in the same chair. And there's nothing. No peace. No sense that anybody's listening. Just quiet.

And the hard part is, you remember when it wasn't like that. You remember a season when God felt close. When you'd read a verse and it would jump right off the page. When you'd pray in the car and actually feel something. And now you're wondering what happened. Did I do something wrong? Did He move on? Was any of it even real?

Maybe you haven't told anybody, because everybody around you seems fine. They raise their hands. They talk about what God's doing in their lives. And you nod along, but inside you're thinking, I don't feel any of that. I just feel far away.

I want to talk to you about that today. Because I think a lot more people feel this than will ever say it out loud.

Let me start with a verse. Hebrews, chapter eleven, verse one. "Now faith is the substance of things hoped for, the evidence of things not seen." Notice what it doesn't say. It doesn't say faith is the feeling of things hoped for. It says substance. Evidence. Those aren't feeling words. Those are solid words. Faith isn't the warm feeling. Faith is the ground you stand on when the warm feeling is gone.

Now let me tell you about David. David is the guy the Bible calls a man after God's own heart. He wrote a lot of the Psalms. He killed a giant. He danced in the street when the ark came back to Jerusalem. If anybody should've felt close to God all the time, it's David.

And listen to how Psalm twenty-two starts. "My God, my God, why hast thou forsaken me? why art thou so far from helping me, and from the words of my roaring?"

Roaring. That's not a polite little prayer. That's a man yelling at the sky. And he keeps going. He says, I cry in the daytime, and you don't hear. I cry at night, and I can't rest. This is David. This is a man God loved deeply, and he felt completely abandoned.

And here's what gets me. That psalm made it into the Bible. God could've left it out. He could've given us only the happy psalms, the ones where everything's going well. But He didn't. He kept the one where David says, where are you? I think that's because God wanted you to know that feeling far from Him isn't the end of your faith. It's part of a lot of people's faith. Even the best of them.

And then there's the part that really stops me. Hundreds of years later, Jesus is hanging on the cross. And Matthew twenty-seven tells us that He cried out with a loud voice, "My God, my God, why hast thou forsaken me?" Those are David's words. Jesus prayed Psalm twenty-two. The Son of God knew what it felt like to feel far from His Father. So whatever you're feeling tonight, He's been there. You're not praying to someone who doesn't get it.

But don't stop reading at the first verse. Psalm twenty-two doesn't stay in the dark. Down in verse twenty-four, David says this. "For he hath not despised nor abhorred the affliction of the afflicted; neither hath he hid his face from him; but when he cried unto him, he heard."

He heard. That's the same man, in the same psalm, who started out saying God was far away. Nothing outside him had changed yet. But somewhere in the middle of that prayer, he remembered who God is. God hadn't moved. David's feelings had.

That's the difference I want you to hold onto today. God feeling far, and God being far, are two completely different things. Your feelings are real. I'm not going to tell you to ignore them. But they're not the whole truth. Hebrews thirteen, verse five, has God saying, "I will never leave thee, nor forsake thee." Never. Not when you feel it, and not only when you deserve it. Never.

And honestly, I've seen this in real life too. When Mother Teresa died, people found her private letters. And they were shocked. For close to fifty years, she wrote that she felt almost nothing of God's presence. She felt dry. Empty. Like her prayers went nowhere. And the whole time, she got up every morning and kept feeding the hungry, and holding the dying, and loving people nobody else would touch. She didn't feel close. But she stayed faithful. And millions of people saw God through her anyway.

And maybe you know someone like that. The widow who sits in the back row for a whole year after the funeral, not singing, not feeling much of anything, just showing up. And then one morning a song comes on, and she cries for the first time in months. Not because everything's fixed. Because she finally realizes God was sitting in that row with her the whole time.

So let me get practical for a minute, because I don't want to hand you a nice story and walk away.

First, keep talking to Him, even when it feels like nobody's there. Be honest about it. You can pray exactly what David prayed. God, you feel so far away right now. That's still a prayer. It still counts. He'd rather have your honest prayer than your polite one.

Second, go back to what's true, not just what you feel. Open the Psalms. Read them out loud if you have to. Some days you'll pray them because you feel them. Other days you'll pray them because you need them to be true. Both are okay.

Third, remember what He's already done. Write down the times you know God showed up. The bill that got paid. The night you thought you wouldn't make it, and you did. The person who called right when you needed it. When your feelings go quiet, your memory can still speak.

And fourth, don't go through this alone. Tell someone you trust. Let somebody pray for you when you can't find the words. Sometimes God feels far because we've pulled away from everybody who reminds us that He's near.

Hebrews eleven, verse thirteen, talks about all those heroes of faith, Abraham and Sarah and the rest, and it says, "These all died in faith, not having received the promises, but having seen them afar off, and were persuaded of them." They saw it from far off. They didn't always feel it up close. But they were persuaded. They kept walking toward it.

So wherever you are tonight, whether it feels like God's right beside you, or a thousand miles away, I want you to hear this. He hasn't left. He hasn't changed His mind about you. The quiet isn't the absence of God. Sometimes it's just the part of the road where you walk by faith instead of by feeling.

Take a breath. He's closer than you think. Let's pray.

Father, you know the person listening who feels like you're a million miles away. You know how long it's been since they felt you near. Meet them in the quiet. Remind them that you never left, and never will. And until they feel it again, give them the faith to keep walking. In Jesus' name, amen.

Before you go, let's pull out what we can actually take with us.

Here's the first takeaway. Feeling far isn't the same as being far. David felt forsaken, and in the same psalm, he said God heard him. Your feelings are real, but God's promises are more real.

Second, honest prayers are still prayers. You don't have to fake it with God. Tell Him exactly where you are. He can handle it.

Third, faith keeps walking without the feeling. Mother Teresa served for decades in the dry season. Faithfulness in the quiet still matters.

Now, a few life lessons I hope you hold onto. Don't make big decisions about God in your darkest week. Seasons change. Give it time.

Next, be gentle with yourself. A dry season doesn't mean you've failed. It might mean you're growing roots where nobody can see.

And last, look out for others who feel this way. If someone tells you God feels far, don't rush to fix it. Just sit with them. That might be how God shows up for them.

So here's your challenge for this week. Every morning, read one psalm, out loud. And at the end of each day, write down one small thing that might have been God, even if you didn't feel it at the time.

He's near. Even now. I'll talk to you soon.

"""),
        sermon("when_worry_wont_stop", "When Worry Won't Stop", "Anxiety · Philippians 4 · Matthew 6", SceneKind.DAWN, """
You know that feeling at two in the morning, when your body's exhausted but your mind won't shut off? You're lying there, and it starts. What if the test results come back bad? What if I lose my job? What if my kid makes the wrong choice? What if the money runs out before the month does? And one what if turns into ten, and before you know it, you've lived through a whole disaster that hasn't even happened.

And in the morning, people tell you, just don't worry about it. Like it's a switch you forgot to flip. And you want to say, believe me, if I could stop, I would. I don't want to feel like this.

I want to talk to you about that today. Because worry isn't just a bad habit. For a lot of us, it's a weight we carry every single day. And God has something to say about it.

Let me take you to a letter. The apostle Paul wrote a short letter to his friends in a city called Philippi. And here's what you need to know. When he wrote it, he wasn't sitting on a beach. He was under arrest. Chained to Roman guards. Waiting to find out if he'd be set free or put to death. If anybody had a reason to lie awake at two in the morning, it was Paul.

And in that letter, chapter four, verses six and seven, he writes this. "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God. And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus."

Be careful for nothing. That's old English for, don't be anxious about anything. And I know what you're thinking. Easy for him to say. But remember where he is. He's not writing from a place where everything worked out. He's writing from a chain. He's not saying, worry is silly because life is easy. He's saying, there's a way to hold the hard things without letting them crush you.

And notice he doesn't just say, stop worrying. He says, do something else with it. Take it to God. In every thing. Not just the big things. The bills, the doctor visit, the argument with your sister. Everything. With prayer. And with thanksgiving. Thanking God for what He's already done, even while you're asking Him for what you still need.

And then the promise. The peace of God, which passes all understanding, will keep your heart and mind. That word keep is a guard word. Like a soldier standing at the door. Paul's chained to a soldier, and he's telling them God's peace will stand guard over their minds.

Now Jesus talked about this too. In Matthew chapter six, He's on a hillside, talking to regular people. Farmers, fishermen, moms with kids on their hips. People who really did worry about whether there'd be food tomorrow. And He says, "Behold the fowls of the air: for they sow not, neither do they reap, nor gather into barns; yet your heavenly Father feedeth them. Are ye not much better than they?"

And then He asks this question. "Which of you by taking thought can add one cubit unto his stature?" In other words, has worrying ever actually added anything to your life? Has it ever made you one inch taller, or one hour longer? It takes a lot. It doesn't give much back.

And He finishes with this. Verse thirty-four. "Take therefore no thought for the morrow: for the morrow shall take thought for the things of itself. Sufficient unto the day is the evil thereof." Today has enough trouble of its own. Jesus isn't saying tomorrow won't have problems. He's saying, you only get strength for today. Don't try to carry tomorrow with today's strength.

There's a story I love from a woman named Corrie ten Boom. When she was a little girl in Holland, she got scared about death, about losing the people she loved. And her father sat on the edge of her bed and asked her, Corrie, when we take the train to Amsterdam, when do I give you your ticket? And she said, right before we get on the train. And he said, that's how God works. He doesn't give you the strength for tomorrow's hard things today. He gives it to you right when you need it.

Years later, during World War Two, her family hid Jewish people in their home. They were caught. Corrie was sent to a concentration camp, and her father and her sister both died. And she said that when the worst things came, the strength came too. Right on time. Just like the ticket.

And you've probably seen that in your own life. Think about the thing you were sure would destroy you five years ago. You got through it, didn't you? Maybe barely. Maybe with tears. But you got through. The strength showed up when the day showed up.

So let me get practical, because I don't want you to just feel better for five minutes.

First, name it and hand it over. When the worry starts, say it out loud to God. Lord, I'm scared about the test results. I'm handing this to you. First Peter five, verse seven, says, "Casting all your care upon him; for he careth for you." You can't cast something you won't name.

Second, add thanks. Paul said with thanksgiving. Gratitude and worry have a hard time living in the same room. When the what ifs start, push back with what's already true. Thank you for this roof. Thank you for the people who love me. Thank you that you got me through last time.

Third, shrink the day. When everything feels like too much, ask yourself, what do I actually need to do today? Not this year. Today. Do that. And let tomorrow be tomorrow.

And fourth, watch what you feed your mind. Paul goes on in verse eight to say, "whatsoever things are true... think on these things." Notice he starts with true. A lot of what we worry about isn't true. It's what if. Ask yourself, is this actually happening, or am I living in a future that hasn't come?

And one more thing. If the worry is so heavy that you can't sleep, can't eat, can't get through your day, please talk to a doctor or a counselor. Anxiety can be a real health issue, and getting help isn't a lack of faith. God uses doctors too.

So tonight, when your mind starts running, I want you to remember Paul in that chain, and Corrie on that train. God's peace can guard your mind even when life's not settled. And the strength you need for tomorrow will be there tomorrow.

Take a breath. You don't have to carry all of it tonight. Let's pray.

Father, you know every worry the person listening is carrying right now. The ones they've told people, and the ones they've never said out loud. Take them. Guard their heart and mind with your peace, the kind that doesn't make sense. Give them strength for today, and trust for tomorrow. In Jesus' name, amen.

Before you go, let's pull out what we can actually take with us.

Here's the first takeaway. Worry doesn't add anything. Jesus said it can't add an inch to your life. It takes a lot and gives nothing back.

Second, prayer with thanks is the trade. Paul didn't say just stop. He said hand it to God, and thank Him while you do. That's how peace starts to guard your mind.

Third, strength comes on time. Like Corrie's ticket, God gives you what you need when you need it. Not before.

Now, a few life lessons I hope you hold onto. Don't make decisions at two in the morning. Everything looks worse in the dark. Write it down and look at it again in daylight.

Next, talk to someone. Worry grows in secret and shrinks when it's said out loud to a friend.

And last, take care of your body. Sleep, a walk outside, less news before bed. Your mind and body are connected. Sometimes peace starts with a glass of water and a short walk.

So here's your challenge for this week. Every night before bed, write down one worry and one thank you. Pray over both. Then close the notebook and tell God, it's yours until morning.

You don't have to carry tomorrow tonight. I'll talk to you soon.

"""),
        sermon("when_the_dark_days_come", "When the Dark Days Come", "Depression · Psalm 42 · 1 Kings 19", SceneKind.RAIN, """
You ever wake up, and before your feet even touch the floor, you feel heavy? Not sad about anything in particular. Just heavy. Like a gray blanket got pulled over everything. The things you used to enjoy don't do much for you anymore. Your friends text, and you leave it on read. You're tired all the time, but sleep doesn't fix it.

And maybe you feel guilty about it, too. Because you know people who have it way worse. You've got a roof, you've got food, you've got people who love you. So why do you feel like this? And maybe somebody, meaning well, told you to just pray more, or have more faith. And now you feel heavy and like a failure.

I want to talk to you about that today. Because dark days are real. And the Bible doesn't pretend they're not.

Let me start with a song. Psalm forty-two was written by a man who was clearly struggling. Listen to verse three. "My tears have been my meat day and night, while they continually say unto me, Where is thy God?" Meat means food. He's saying, I've been living on tears. That's what I eat. And people keep asking him, so where's your God now?

And then verse five. He talks to himself. "Why art thou cast down, O my soul? and why art thou disquieted in me? hope thou in God: for I shall yet praise him for the help of his countenance."

I love that he talks to his own soul. He doesn't pretend he feels fine. He says, soul, why are you so low? Why are you so stirred up? And then he gives himself the next step. Hope in God. I shall yet praise Him. Yet. Not today, maybe. But yet. There's still a someday in there.

Now let me tell you about a man named Elijah. Elijah was a prophet, and he'd just had the biggest win of his life. On top of Mount Carmel, he stood against four hundred and fifty false prophets, and God sent fire from heaven. Everybody saw it. It was the mountaintop moment.

And the very next chapter, the queen, Jezebel, sends him a message. You're a dead man by this time tomorrow. And Elijah runs. He runs a whole day into the wilderness, sits down under a juniper tree, and First Kings nineteen, verse four, says he "requested for himself that he might die; and said, It is enough; now, O Lord, take away my life; for I am not better than my fathers."

Think about that. This is right after fire fell from heaven. Dark days don't always come when life is falling apart. Sometimes they hit right after the big win. Right when everybody expects you to be on top of the world.

And now look at what God does. He doesn't yell at Elijah. He doesn't say, after everything you just saw, how can you feel this way? The Bible says Elijah lay down and fell asleep. And an angel touched him and said, "Arise and eat." And there was bread baked on hot stones and a jar of water by his head. So he ate, and he slept again.

And the angel came back a second time and said, "Arise and eat; because the journey is too great for thee."

The journey is too great for thee. God looked at His exhausted, discouraged prophet, and the first thing He did was feed him and let him sleep. Twice. Before any big talk. Before any lesson. Food, water, rest.

I think that's so important. Sometimes the most spiritual thing you can do is eat a real meal and go to bed early.

And later, when Elijah's on a mountain, God passes by. There's a wind that breaks rocks apart, but God's not in the wind. There's an earthquake, but God's not in the earthquake. There's a fire, but God's not in the fire. And First Kings nineteen, verse twelve, says, "after the fire a still small voice." A whisper. God came to Elijah in a whisper. Not loud. Not dramatic. Gentle.

And He gave him two more things. He told him he wasn't alone, there were seven thousand others who were still faithful. And He gave him a friend, a young man named Elisha, to walk with him. Rest, a gentle word, and a friend. That's how God handled Elijah's darkest day.

You know, one of the greatest preachers who ever lived, Charles Spurgeon, preached to thousands of people every week in London back in the eighteen hundreds. And he struggled with deep depression most of his life. He talked about it openly. He said there were days he cried and didn't even know why. And still, God used him in ways that are still helping people more than a hundred years later. Dark days didn't disqualify him. They made him kinder to people who were hurting.

So let me get practical, because I want this to actually help you this week.

First, take care of your body. Like Elijah. Eat something real. Drink water. Sleep. Get outside for ten minutes of daylight if you can. That's not unspiritual. That's exactly what God did first.

Second, talk to yourself like the psalmist did. When your mind says, it's always going to be like this, answer back. Why are you cast down, my soul? Hope in God. I shall yet praise Him. Say it out loud if you have to.

Third, let people in. God gave Elijah a friend. Don't do this alone. Tell one person how you're really doing. Not the polite answer. The real one.

And fourth, please hear me on this. If the darkness lasts for weeks, or if you're having thoughts of not wanting to be alive, like Elijah did under that tree, that's a reason to get help right away. Talk to your doctor. See a counselor. And if you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live. Getting help is not a lack of faith. God uses doctors and counselors to heal people, the same way He used that angel with the bread.

Psalm thirty, verse five, says, "Weeping may endure for a night, but joy cometh in the morning." Some nights are long. Some last more than one night. But morning is still coming.

So if today's a gray day for you, I want you to know you're not a bad Christian, and you're not broken beyond repair. You're tired, and God sees it. He's not standing over you with a lecture. He's standing next to you with bread and water, saying, the journey's too great for you. Let me help.

Take a breath. You're going to be okay. Let's pray.

Father, you see the person listening who feels heavy today. You know how long the gray has lasted. Meet them the way you met Elijah, with rest, and food, and a gentle word. Send them a friend who won't leave. And when they can't feel hope, hold it for them until morning comes. In Jesus' name, amen.

Before you go, let's pull out what we can actually take with us.

Here's the first takeaway. Dark days happen to faithful people. Elijah had them right after his biggest victory. It doesn't mean you've failed.

Second, God starts with care, not correction. Food, water, and sleep came before any lesson. Your body matters to Him.

Third, God often speaks in a whisper. Don't wait for the earthquake. Look for the small, quiet things.

Now, a few life lessons I hope you hold onto. Be honest when someone asks how you are. You don't have to tell everybody, but tell somebody.

Next, don't compare your pain to other people's. Someone else having it worse doesn't make your heaviness less real.

And last, keep a short list of what helps. A walk, a certain song, a friend's voice, a psalm. On the dark days, you won't remember. Write it down on the good days.

So here's your challenge for this week. Do one Elijah thing every day. One real meal, one early night, or ten minutes outside. And reach out to one person and tell them how you're really doing.

Morning is coming. I'll talk to you soon.

"""),
        sermon("when_you_lose_someone", "When You Lose Someone You Love", "Grief · John 11 · Revelation 21", SceneKind.DUSK, """
Today's sermon is taken from John, chapter eleven.

There's a kind of quiet that comes after you lose someone. Maybe you know it. The house feels different. You pick up your phone to text them, and then you remember. You hear a song in the grocery store, and suddenly you're standing in the cereal aisle trying not to cry. Grief doesn't follow a schedule. It just shows up, sometimes when you least expect it.

If you've lost someone, whether it was recent, or years ago and it still hurts, I'm really sorry. I wish I could sit with you in person. But for the next few minutes, I'd like to just be here with you, and talk honestly about grief, and about where God is in it.

The first thing I want to say is this. Grief isn't a sign that your faith is weak. Grief is a sign that you loved. The deeper the love, the deeper the hurt when that person is gone. You don't grieve someone who didn't matter to you.

And I think sometimes Christians feel pressure to hurry through it. People mean well, but they say things like, well, they're in a better place now, and then they kind of expect you to be okay. And maybe you do believe that. I do. But it doesn't mean you don't miss them. It doesn't mean your heart isn't broken. Both things can be true at the same time.

There's a story in John, chapter eleven, that I think every grieving person should read slowly. Jesus had a close friend named Lazarus. Lazarus got sick, and his sisters, Mary and Martha, sent word to Jesus. And by the time Jesus got there, Lazarus had already died. He'd been in the tomb for four days.

Martha comes running out to meet him, and she says, Lord, if you would have been here, my brother wouldn't have died. Can you hear the hurt in that? It's almost like she's saying, where were you?

And then Mary comes out, and she falls at his feet, and she says the exact same thing. Lord, if you would have been here, my brother wouldn't have died. And she's crying, and the people with her are crying.

And then the Bible says something so simple, and so powerful. It's the shortest verse in the whole Bible. Jesus wept.

Jesus wept. Now, here's what gets me about that. Jesus knew what he was about to do. He knew that in just a few minutes, he was going to call Lazarus out of that tomb, alive. He knew the ending. And he still cried. He still stood there with his friends, and felt the weight of their loss, and wept with them.

So what does that tell us? It tells us that God doesn't stand at a distance from our grief. He doesn't look down and say, why are you so sad, don't you know how this ends? He comes close, and he cries with us.

So here's what I want to share with you today. First, it's okay to grieve, and God grieves with you. Second, grief isn't a straight line, and that's normal. And third, the hope that holds us, even in loss.

Let's start with the first one. It's okay to grieve.

The Bible actually has a whole book of laments. Lamentations. And so many of the psalms are just people crying out to God. How long, Lord? Why? Where are you? God put those in the Bible on purpose. He wanted us to know that we're allowed to bring our sorrow to him, and that he can handle it.

Even Paul, when he talked about death, didn't say Christians shouldn't grieve. In first Thessalonians, he said, we don't want you to grieve like the rest, who have no hope. He didn't say, don't grieve. He said, grieve with hope. There's a difference.

So you're allowed to cry. You're allowed to be angry for a while. You're allowed to miss them like crazy. You're allowed to look at their empty chair at the dinner table and feel your heart break all over again. That's not a lack of faith. That's love with nowhere to go.

Okay, the second thing. Grief isn't a straight line.

I wish it worked like a staircase, where you climb up one step at a time and eventually you're at the top and you're done. But it doesn't really work like that. It's more like the ocean. Some days the water's calm, and you think, okay, I'm doing better. And then out of nowhere, a wave hits you. Their birthday. A holiday. The smell of their perfume. A random Tuesday.

And when that happens, it doesn't mean you're going backwards. It just means you're human, and you loved someone. Over time, a lot of people find the waves come a little further apart, and they're not quite as crushing. But they still come. And that's okay.

There's a man named C. S. Lewis, who wrote the Narnia books. He married a woman named Joy later in life, and he loved her deeply. And just a few years after they married, she died of cancer. Lewis was devastated. He wrote a little book about it called A Grief Observed. And he was really honest in it. He talked about feeling like God had slammed a door in his face. He talked about how grief felt so much like fear.

But if you read the whole book, you can see him slowly, slowly working through it. He doesn't come out with neat answers. But he comes out still holding on to God. And he wrote that his grief wasn't a state, it was a process, like a long valley with a lot of winding turns. I've found that to be really true.

So if you're in that valley right now, you're not lost. You're just in the middle. And God walks through valleys. Psalm twenty-three says, even though I walk through the valley of the shadow of death, I will fear no evil, for you are with me.

Notice it says, through. You don't live in the valley forever. You walk through it. And he walks with you the whole way.

Now, the third thing. The hope that holds us.

Back to that story in John eleven. Right before Jesus called Lazarus out of the tomb, he said something to Martha that I think is one of the most important things he ever said. He said, I am the resurrection and the life. He who believes in me will still live, even if he dies.

And then he asked her a question. Do you believe this?

That's the question, isn't it? Not, do you understand everything. Not, are you over it yet. Just, do you believe that I'm the resurrection and the life?

For those of us who follow Jesus, death isn't the end of the story. It's real. It hurts. It's an enemy, and the Bible calls it that. But it doesn't get the last word. Jesus walked out of his own grave, and he promised that because he lives, we'll live too.

And at the very end of the Bible, in Revelation twenty-one, there's this beautiful picture of what's coming. It says God will wipe away every tear from their eyes. Death will be no more. Neither will there be mourning, nor crying, nor pain anymore.

Every tear. I think about that a lot. God's not going to hand us a tissue and say, okay, get over it. He's going to wipe the tears himself. Like a parent kneeling down in front of a crying child.

So we grieve. But we grieve with hope. We miss them, and we look forward to seeing them again. We hurt, and we know the hurt isn't forever.

There's another kind of grief I want to mention, because it often gets overlooked. Sometimes we grieve someone who's still alive. A parent with dementia who doesn't recognize you anymore. A marriage that ended. A child who's walked away. A friend who changed. It's a real loss, even though there's no funeral, and nobody brings casseroles. And sometimes that makes it lonelier.

If that's your grief, it counts too. God sees that loss just as clearly. You're allowed to mourn the relationship you hoped for, or the person they used to be. And you can bring that sorrow to him in exactly the same way.

And sometimes grief comes with regret. Things you wish you'd said. A visit you didn't make. An argument that never got resolved. If that's weighing on you, I want you to hear this. God's grace covers those places too. You can tell him about the regret, ask for his forgiveness if you need it, and then let him carry it. Some people even find it helps to write a letter to the person they lost, saying everything they wish they'd said. It doesn't have to be sent anywhere. It's just a way to let your heart speak.

I want to give you a few gentle things that might help in the days ahead.

First, let yourself feel it. Don't stuff it down. If you need to cry, cry. If you need to sit in their favorite chair and remember, do that. Grief that's buried tends to come out sideways later.

Second, talk about them. Say their name. Tell stories. A lot of grieving people say one of the hardest parts is that everyone else stops mentioning the person they lost. So if you have friends who knew them, ask them to share memories with you. It keeps the love alive.

Third, take care of your body. Grief is exhausting. It can mess with your sleep and your appetite. So try to rest, try to eat something, try to get outside a little. Be gentle with yourself.

Fourth, don't walk through it alone. Lean on your friends and family. A lot of churches and hospitals have grief support groups, and they can be really helpful, because you're with people who understand. And if the grief feels so heavy that you can't function for a long time, or you're having thoughts of not wanting to live, please talk to a counselor or a doctor. And if you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live.

And fifth, bring it all to God. Your questions. Your anger. Your sadness. Your memories. He can hold all of it. Remember, Jesus wept. He's not going to tell you to stop crying.

I think about a man who lost his wife after forty-two years of marriage. He told me that for the first few months, he'd sit on the porch every evening where they used to sit together, and he'd just talk to God. Some nights he'd cry the whole time. He said, I didn't get many answers out there. But I never once felt like I was alone on that porch.

That's what I hope for you. Maybe not all the answers. But the deep sense that you're not alone.

I want to share one more thing about the story of Lazarus, because there's a detail people often miss. When Jesus first heard that Lazarus was sick, the Bible says he loved Martha, and her sister, and Lazarus. And then it says, he stayed two more days where he was.

That delay must have been so hard for Mary and Martha. They'd sent for him, and he didn't come right away. And their brother died while they were waiting. That's why they both said, Lord, if you had been here.

And maybe you've felt that too. Lord, where were you? Why didn't you come sooner? Why didn't you heal them? And I don't have a neat answer for that. I don't think the Bible gives us one, either. What it gives us instead is a picture of Jesus standing at the tomb, crying. Not explaining. Not defending himself. Just weeping with the people he loved.

So whatever questions you have, you can bring them to him. He won't turn away from you for asking. Martha asked her question right to his face, and he answered her with the greatest promise ever spoken. I am the resurrection and the life. Sometimes, when we bring him our hardest questions, he doesn't give us an explanation. He gives us himself.

So here's one small thing for today. Take a few minutes and thank God for the person you lost. Name one or two things you loved about them. Maybe the way they laughed. The way they cooked. The way they always called on your birthday. And then tell God how much you miss them. It's okay to hold gratitude and grief in the same hand.

Before you go, I'd love to pray for you.

Lord, you know who I've lost, and you know how much it hurts. Thank you that you don't stand far away from my grief. Thank you that Jesus wept. Please be close to me in this valley. Comfort me on the hard days, and the holidays, and the quiet nights. Thank you for the gift of the person I loved, and for every memory I have of them. Hold my hope steady, and remind me that death doesn't get the last word. One day, wipe every tear from my eyes. Until then, walk with me. In Jesus' name, amen.

Be gentle with yourself today. Grief is love that's still looking for a home. And you're not walking this road alone.
"""),
        sermon("lonely_in_a_crowd", "Lonely in a Crowd", "Loneliness · Genesis 2 · Psalm 68", SceneKind.NIGHT, """
Today's sermon is taken from Genesis, chapter two.

You can be surrounded by people and still feel completely alone. Isn't that strange? You can sit at a crowded table, laugh at the right moments, scroll through a group chat with forty people in it, and still go home feeling like nobody really knows you. Not the real you. Not what's actually going on inside.

If that's how you've been feeling, I want you to know you're not weird, and you're definitely not the only one. A few years ago, the Surgeon General of the United States put out a whole report on loneliness. And it said that about half of American adults have dealt with it. Half. And some of the loneliest people weren't who you'd expect. A lot of them were young adults, people in their twenties and thirties, with phones full of contacts.

So let's talk about it for a bit. Honestly, and without any shame.

I want to start at the very beginning of the Bible, because I think it says something really important. In Genesis, chapter two, God has just made the world. And over and over, he looks at what he made, and he says, it's good. The light is good. The land is good. The plants and animals are good. And then he looks at Adam, the first man, and for the first time, God says something isn't good.

He says, it is not good for the man to be alone.

Now think about that for a second. This is before sin ever entered the world. Before anything was broken. Adam was in a perfect garden, walking with God. And God still said, this isn't good. He needs someone.

So loneliness isn't a sign that something's wrong with you. It's a sign of how you were made. You were made for connection. Loneliness is kind of like hunger. Hunger tells you your body needs food. Loneliness tells you your heart needs people. It's not a flaw. It's a signal.

So here's what I want to share with you today. First, God sees you, and Jesus knows what loneliness feels like. Second, God's usual answer to loneliness is people. And third, some real, small steps you can take this week.

Let's start with the first one.

There's a woman in the Bible named Hagar. Her story's in Genesis too, and honestly, it's a hard one. She was a servant, she'd been treated badly, and she ended up running away into the desert, alone and pregnant, with nowhere to go. She was about as alone as a person could be.

And out there in the desert, God showed up. He spoke to her, and he cared for her. And Hagar gave God a name. She called him, El Roi, which means, the God who sees me. She said, you are a God who sees.

I love that. The first person in the Bible to give God a name was a lonely, hurting servant girl in the middle of nowhere. And the name she picked was, the God who sees me.

So wherever you're sitting right now, he sees you. Not the polished version. The real one. The one who's tired of pretending to be fine.

And Jesus knows what loneliness feels like from the inside. On the night before he died, he went to a garden called Gethsemane to pray. He was in so much distress. And he asked his three closest friends to stay up with him. Just stay with me, he said. And they fell asleep. Three times. He came back and found them sleeping.

Then later that night, when he was arrested, the Bible says all his disciples left him and ran away. And on the cross, he cried out, my God, my God, why have you forsaken me?

So when you pray about feeling alone, you're not praying to someone who doesn't get it. You're praying to someone who's been abandoned by his friends. Who's felt that ache. He understands.

Okay, the second thing. God's usual answer to loneliness is people.

Go back to Genesis two. When God said it wasn't good for Adam to be alone, what did he do? He didn't just give Adam a feeling. He gave him a person. He made Eve.

And all through the Bible, that's how God works. Psalm sixty-eight says, God sets the lonely in families. Sometimes that means your actual family. But a lot of times, it means the family of faith. Other believers who become like brothers and sisters, mothers and fathers to you.

In Ecclesiastes, chapter four, it says, two are better than one, because if they fall, one will lift up his fellow. But woe to him who is alone when he falls, and doesn't have another to lift him up.

And you see this in Jesus's life too. He didn't do life alone. He had twelve disciples, and three close friends within that group, and that family in Bethany he loved to visit. Mary, Martha, and Lazarus. He'd go over to their house, eat dinner with them, and just rest. The Son of God had friends he liked to hang out with.

So God isn't going to fix your loneliness by making you need people less. He made you to need people. Usually, he answers it by bringing people into your life. And sometimes, honestly, by giving you the courage to go find them.

Now, here's the hard part. Connection usually costs a little bit of courage. Somebody has to go first. Somebody has to send the first text, or make the first invitation, or say, hey, do you want to grab coffee? And it feels risky, because what if they say no? What if it's awkward?

But here's what I've noticed. Most of the time, the other person is lonely too. They're just waiting for someone else to make the first move. So what if that someone was you?

There's a man I heard about who moved to a new city for work. He didn't know anyone. And after a few months of eating dinner alone, he decided to try something. Every Sunday after church, instead of slipping out the side door, he'd stay for ten minutes and talk to one person he didn't know. Just ten minutes. He said it felt so awkward at first. But within a year, he had a few real friends, a small group he went to every week, and an older couple who basically adopted him. He said, God answered my loneliness, but he needed me to stay for ten minutes.

I also want to say something about the kind of loneliness that happens in a marriage, or in a family. Because sometimes the loneliest place in the world is lying next to someone you love who feels a million miles away. Or sitting at a dinner table where nobody really talks.

If that's you, the same truths apply. God sees you there too. And often the first step back toward each other is small. A real question at dinner, like, what was the best part of your day? A walk together after the kids are in bed. Putting the phones in a basket for an hour. And sometimes, honestly, it means getting help together from a counselor, and that's a good, brave thing to do.

And there's one more kind of loneliness I want to name. The loneliness of being the only one. The only believer in your family. The only one at work who doesn't laugh at a certain joke. The only one in your friend group trying to follow Jesus. That can feel really isolating. But remember Elijah, who once told God, I'm the only one left. And God gently told him, actually, I've kept seven thousand others who haven't turned away. You're never really the only one. Sometimes you just haven't met them yet.

So that brings us to the third thing. Some small steps you can take this week.

The first one is, reach out to one person. Just one. Maybe an old friend you've lost touch with. Send them a text that says, hey, I was thinking about you. How are you really doing? You'd be surprised how much that means to people.

The second one is, show up somewhere regularly. Friendships usually grow from seeing the same people over and over. So find one place you can show up every week. A small group, a Bible study, a volunteer team, a gym class, a book club. Keep showing up, even when it feels awkward. Familiar faces slowly become friends.

The third one is, put the phone down when you're with people. I know, I know. But a lot of us are lonely in the same room as our families, because we're all staring at screens. So try it this week. When someone's talking to you, put the phone face down, and really listen. It's one of the kindest things you can do, and it makes connection possible.

The fourth one is, go deeper with someone you already know. Sometimes we have lots of people in our lives, but we're only skimming the surface with all of them. So pick one person, and let them in a little more. Share something real. Ask them a real question. Depth is a lot of what loneliness is missing.

And the fifth one is, talk to God about it. Tell him exactly how alone you feel. And then pray something simple. Lord, show me one person I can connect with this week. Or, Lord, bring me a friend. That's a prayer he loves to answer.

And one more thing I want to say gently. If your loneliness has turned into a deep sadness that won't lift, or you're not sleeping, or you've stopped caring about things you used to love, please talk to a doctor or a counselor. Loneliness and depression often travel together, and getting help is a really good, strong thing to do.

I want to come back to Hagar for a moment. After God met her in the desert, she went back. She wasn't fixed overnight. Her life was still hard. But she went back knowing something she didn't know before. That she was seen. That God hadn't forgotten her. And that changed how she walked through everything else.

That's what I want for you today. Maybe your circumstances won't change by tomorrow. But I hope you walk away knowing that you're seen. That the God of the universe knows your name, and he hasn't forgotten you. And that he wants to bring you into a family.

I want to tell you about one more friendship in the Bible, because I think it shows what God can do. David and Jonathan. Jonathan was the son of King Saul, and by all rights, he should've been the next king. And David was the young shepherd God had chosen to take the throne instead. In a lot of stories, those two would've been enemies.

But the Bible says the soul of Jonathan was knit with the soul of David, and Jonathan loved him as his own soul. Jonathan protected David when his father tried to kill him. He took off his own robe and his sword and gave them to David. And when David was running for his life and hiding in the wilderness, Jonathan went out to find him, and the Bible says he strengthened his hand in God.

He strengthened his hand in God. That's what a real friend does. They show up when you're hiding. They remind you of who God is when you've forgotten.

And here's the thing. You can pray for a friend like that. And you can also become a friend like that for someone else. Sometimes the fastest way through loneliness is to go looking for someone else who's lonely, and be the Jonathan they've been praying for.

So here's your one step for today. Reach out to one person. A call, a text, an invitation to lunch. Just one. And if nobody comes to mind, pray that simple prayer, Lord, show me one person.

Before you go, I'd love to pray for you.

Lord, you know how alone I've felt. Some days I'm surrounded by people and still feel invisible. Thank you that you're the God who sees me. Thank you that Jesus knows what it's like to feel abandoned, and that he understands me. Please set me in a family. Bring good friends into my life, and give me courage to reach out first. Open my eyes to other lonely people around me, so I can be a friend to them too. And on the quiet nights, be close to me. In Jesus' name, amen.

You're seen, and you're loved. Go reach out to someone today. They might be waiting for you.
"""),
        sermon("when_anger_takes_over", "When Anger Takes Over", "Anger · Ephesians 4 · James 1", SceneKind.DAY, """
Today's sermon is taken from Ephesians, chapter four.

Have you ever said something in anger, and then the second it left your mouth, you wished you could grab it back out of the air? Yeah. Me too. Maybe it was a text you fired off too fast. Maybe it was yelling at your kids over something small. Maybe it was the guy who cut you off on the highway, and for a few seconds, you didn't even recognize yourself.

Anger is one of those feelings we don't talk about much in church circles. We talk about sadness, and worry, and fear. But anger kind of gets swept under the rug, like good Christians aren't supposed to have it. And so a lot of people just carry it around quietly, feeling guilty, not knowing what to do with it.

So I want to talk about it with you today. Honestly. Because anger is real, and the Bible actually has a lot to say about it.

Here's the first thing that might surprise you. Anger by itself isn't always a sin. In Ephesians, chapter four, Paul writes, be angry, and don't sin. Don't let the sun go down on your wrath, and don't give place to the devil.

Did you catch that? Be angry, and don't sin. Which means there's a kind of anger that isn't sin. And there's a line you can cross where it becomes sin.

So here's what I want to share with you today. First, where anger comes from, and when it's actually right. Second, how anger turns destructive, and what it does to us. And third, some real, practical ways to handle it before it handles you.

Let's start with the first one.

Anger is usually a signal. It's a feeling that rises up when something seems wrong, or unfair, or when something you care about is threatened. Someone hurts your child, and you feel anger rise up in you. You see somebody being treated unjustly, and it makes your blood boil. That's actually part of how God made you. You care about what's right.

And Jesus got angry. Remember when he walked into the temple and saw people selling animals and cheating people out of money, right there in the house of prayer? He made a whip out of cords, turned over the tables, and drove them out. He said, my house shall be called a house of prayer, but you have made it a den of robbers.

That was anger. But it wasn't selfish anger. It was anger about people being exploited, and God's house being misused. It was anger on behalf of others.

There's another time, in Mark three, where Jesus was about to heal a man with a withered hand on the Sabbath. And the religious leaders were watching, hoping to catch him doing something wrong. And the Bible says Jesus looked around at them with anger, being grieved at the hardening of their hearts.

I love that it says anger and grief together. His anger came from a broken heart. He was sad that they cared more about rules than about a hurting man.

So that's the kind of anger that isn't sin. It's anger about real injustice, mixed with love, and it moves you to do something good.

Okay, the second thing. How anger turns destructive.

Here's the honest truth. Most of my anger isn't the temple-cleansing kind. Most of my anger is about me. Somebody disrespected me. Somebody got in my way. Things didn't go how I wanted. I'm tired, I'm hungry, I'm stressed, and somebody gets the short end of my fuse.

James, chapter one, says, let every man be swift to hear, slow to speak, and slow to anger, for the anger of man doesn't produce the righteousness of God.

Slow to anger. That's the key word. Slow. Because anger that comes fast usually comes out wrong.

And anger that's left to sit turns into something worse. That's why Paul said, don't let the sun go down on your anger. When we hold on to anger, day after day, it turns into bitterness. And bitterness is like drinking poison and hoping the other person gets sick. It doesn't hurt them nearly as much as it hurts you.

There's a story in Genesis about two brothers, Cain and Abel. Cain got angry because God accepted his brother's offering and not his. And before Cain did anything, God came to him and said, why are you angry? If you do well, won't it be lifted up? And if you don't do well, sin crouches at the door. Its desire is for you, but you are to rule over it.

Sin crouches at the door. That's such a vivid picture. Like an animal waiting to pounce. God was warning Cain, your anger is opening a door, and something dangerous wants to come through it. And sadly, Cain didn't listen. He let the anger grow, and it ended in violence.

So anger left unchecked doesn't stay small. It grows. It hurts our families. It wrecks friendships. It can even damage our health. And so God, in his kindness, warns us about it.

Now, the third thing. Some practical ways to handle anger.

The first one is, slow down before you respond. James said swift to hear, slow to speak, slow to anger. So when you feel that heat rising, pause. Take a breath. Count to ten if you need to. Walk out of the room for a minute. Don't send the text yet. I've learned that almost nothing I say in the first thirty seconds of anger is something I'm proud of later.

The second one is, ask what's underneath it. Anger is often a secondary feeling. Underneath it there's usually something else. Hurt. Fear. Embarrassment. Exhaustion. Feeling unheard. So ask yourself, what's really going on here? Am I actually angry about the dishes, or do I feel like nobody in this house appreciates me? When you find the real thing, you can talk about the real thing.

The third one is, take it to God first. The psalms are full of people pouring out anger to God. They're honest. Sometimes they're really raw. And that's okay. It's much better to tell God exactly how angry you are than to take it out on the people around you. He can handle it. And somehow, when you pour it out to him, it loses some of its heat.

The fourth one is, deal with it before bedtime. Remember, don't let the sun go down on your anger. That doesn't mean every conflict has to be completely solved by nightfall. But it does mean, don't go to sleep holding on to it. Talk it through if you can. Or at least pray it through, and hand it to God. Bitterness grows in the dark.

The fifth one is, take care of your body. I know that sounds a little unspiritual, but it's true. When we're exhausted, hungry, or stressed out of our minds, our fuse gets really short. Sometimes the most loving thing you can do for your family is take a nap, eat a real meal, or go for a walk to blow off steam.

And the sixth one is, make it right when you blow it. Because we all will, sometimes. When you do, go back and apologize. Not a half apology, like, I'm sorry, but you made me mad. A real one. I was wrong to yell at you. I'm sorry. Will you forgive me? There's something healing about that, for everyone.

And I want to say something really carefully here. If your anger ever turns into hurting people, physically, or with threats, or if someone else's anger is putting you in danger, please get help. Talk to a pastor, a counselor, or a doctor. And if you're not safe, call your local emergency number now, or reach out to a domestic violence helpline where you live. God never wants anyone to live in fear in their own home.

There's also a kind of anger that's aimed at God himself. And a lot of people carry it secretly, because it feels like you're not allowed to say it out loud. Maybe you're angry about a prayer that wasn't answered the way you wanted. A death that didn't make sense. A diagnosis. A job loss. And you think, God, how could you let this happen?

Here's what I want you to know. God isn't scared of your anger. Job got angry. Jonah got angry. The psalm writers asked God some really hard questions. And God didn't strike them down. He met them. Sometimes he answered, and sometimes he just showed up. But he stayed in the conversation.

So if you're angry at God, tell him. Be honest. It's a lot better than pretending everything's fine and slowly drifting away from him. An honest, angry prayer is still a prayer. It means you're still talking to him. And in my experience, he can turn that conversation into something really healing over time.

Anger at other people works the same way. A lot of anger is really about hurt that never got dealt with. Someone wronged you years ago, and you never forgave them, and that anger has been simmering ever since. Sometimes the way out of anger isn't just calming down. It's forgiving. Not pretending it didn't matter, but choosing to hand the debt over to God, and let him be the judge.

I think about a dad I heard about who had a really short temper. He'd yell at his kids over the smallest things, and then feel awful about it later. And one night, his little girl said to him, Daddy, why are you always mad? And he said that question broke his heart. So he started working on it. He talked to a counselor. He started praying every morning, Lord, make me slow to anger today. And he made a habit of apologizing to his kids when he messed up. And he said, years later, his daughter told him, Dad, I remember when you changed. That was the best thing you ever did for us.

That's what God can do. He doesn't just tell us to stop being angry. He actually changes us from the inside, little by little, when we let him.

And here's the best news. The Bible says God himself is slow to anger, and abounding in love. Over and over it says that. The Lord is merciful and gracious, slow to anger, and abundant in loving kindness. He's patient with us, even when we blow it. And as we spend time with him, a little of that patience starts rubbing off on us.

I want to look at one more person in the Bible who struggled with anger, because his story is really honest. Jonah. God told Jonah to go to the city of Nineveh and warn them to turn from their evil. And Jonah ran the other way, because he hated the people of Nineveh. They were enemies of his nation, and they'd done terrible things.

Eventually, after the storm and the big fish, Jonah went. And the people actually listened. They turned to God, and God showed them mercy. And you'd think Jonah would be happy. But the Bible says it displeased Jonah exceedingly, and he was angry. He told God, I knew you were a gracious God, and merciful, slow to anger, and abundant in loving kindness. That's why I ran.

He was angry that God was kind to people he didn't like. And God asked him a simple question. Is it right for you to be angry?

And then God gave him a little lesson with a plant that grew up to shade him, and then withered. Jonah got angry about the plant too. And God said, you're upset about a plant you didn't even make. Shouldn't I care about a whole city full of people?

The book of Jonah actually ends with that question hanging in the air. We never hear Jonah's answer. Maybe because it's a question for us too. When we're angry, it's worth asking honestly, is this right? Is my anger about justice, or is it about me not getting my way?

So here's one small step for today. Think of one person you've been angry with lately. Maybe it's a family member, a coworker, or an old friend. Ask God what's underneath that anger. And then, if you need to, take one step toward making it right. A phone call. A text. An apology. Or just a prayer, handing it over to him.

Before you go, I'd love to pray for you.

Lord, you know how angry I've felt lately, and you know what's underneath it. Thank you that you're slow to anger and full of love, even toward me. Help me be slow to speak, and quick to listen. Show me the hurt and the fear underneath my anger, and heal those places. Give me courage to apologize when I've hurt someone. Don't let bitterness take root in my heart. And help me use my anger only for what's right, the way Jesus did. In Jesus' name, amen.

Take a slow breath. You don't have to be ruled by your anger. With God's help, you can rule over it. One day at a time.
"""),
        sermon("when_forgiving_feels_impossible", "When Forgiving Feels Impossible", "Forgiveness · Matthew 18 · Genesis 50", SceneKind.STREAM, """
Today's sermon is taken from Genesis, chapter fifty.

Turn with me. Genesis chapter fifty. We are at the end of the story of Joseph. And I need you to feel the weight of this moment.

Joseph is now the second most powerful man in Egypt. His father Jacob has just died. And his brothers — the same brothers who threw him in a pit — who sold him to slave traders — who went home and lied to their father and said a wild animal took him — those same brothers are now standing in front of Joseph. And they are trembling.

And they say to him — your father told us before he died, tell Joseph to forgive our wrongdoing. Joseph, please. Forgive us.

And the Bible says Joseph wept.

He wept. This man who had been in a pit. Who had been sold like property. Who had been lied about. Who had spent years in prison for something he never did — this man is weeping at the sight of his brothers begging for mercy.

And then he says something. Genesis fifty, verse nineteen and twenty. I need you to get this. He says — am I in the place of God?

Am I in the place of God? He is asking the most important question a person can ask when they have been deeply wronged. Who am I to hold this? Who am I to be the final judge of what this person deserves?

And then — verse twenty — you meant evil against me. You MEANT it. Joseph is not pretending the pit did not happen. He is not minimizing the years. He looks them in the eyes and says — you meant it for evil.

But God meant it for good.

Can you see it? The same event. The same pit. The same betrayal. His brothers see it one way — God sees it another. And Joseph — after all those years — has come to see it the way God sees it.

That is not human strength. That is a man who stayed close enough to God that he began to see through God's eyes.

Now let me go to Matthew eighteen. Because Jesus tells a story there that is uncomfortable. Very uncomfortable. A servant owes a king ten thousand talents. That is not money I can describe easily. That is an impossible debt. An entire lifetime could not repay it. The king forgives it — all of it — in one moment.

And then — watch this — that same servant goes out and finds a fellow servant who owes him a hundred denarii. A hundred. Something manageable. And he grabs him. He chokes him. He throws him in prison.

The king hears about it and he is furious. He says — did I not forgive you everything? Everything I forgave you — and you could not forgive him that?

Here is the question Jesus is asking you today. Do you understand what you have been forgiven?

Because if you truly, deeply understand the size of what God has forgiven you — the ten thousand talents — then the hundred denarii someone owes you looks very different.

Forgiveness is not saying what they did was okay. Joseph never said the pit was okay. Forgiveness is saying — I am releasing you from my judgment. I am handing this to God. I am no longer going to let what you did to me build a wall between me and my future.

And I will tell you something about unforgiveness. It is heavy. It is very, very heavy. And the person carrying it is you. Not them. You. The person who wronged you may have moved on completely. They may not think about it at all. But you — you are still carrying it. It is there when you wake up. It is there when you see their name. It is a chain on your ankle, and you put it there yourself.

Joseph took the chain off. He handed the judgment to God. And God used the very thing meant to destroy him as the path to his destiny.

Forgiveness is not weakness. It is the most powerful thing a human being can do. It says — I refuse to be defined by what was done to me. I refuse to give that event that much power over my life.

Is there someone you need to release today? Not for their sake. For yours. For the sake of what God wants to do next in your life.

Pray with me.

Lord, I know what they did. You know what they did. And I am choosing today to hand the judgment to you. I cannot hold this anymore. I do not want to hold this anymore. Release me from this weight, and let me walk forward into what you have for me. In Jesus' name, amen.

Release it today. It is too heavy to carry into your future.


"""),
        sermon("when_shame_follows_you", "When Shame Follows You", "Shame and grace · John 8 · Romans 8", SceneKind.DAWN, """
Today's sermon is taken from John, chapter eight.

There's a difference between guilt and shame, and I think it's really important. Guilt says, I did something bad. Shame says, I am bad. Guilt points at what you did. Shame points at who you are.

And a lot of people carry shame around like a backpack full of rocks. Something from your past. A choice you made in college. A relationship you're not proud of. An addiction. A secret nobody knows about. Or maybe it's not even something you did. Maybe it's something that was done to you, and somehow you came away feeling dirty, or broken, or less than.

And shame has this way of whispering to you. Especially in quiet moments. It says, if people really knew you, they'd leave. God could never really love someone like you. You're too far gone.

If you've heard that voice, I want to talk to you today. Because I think Jesus has something to say to it.

There's a story in John, chapter eight. Jesus was teaching in the temple early one morning, and a crowd was gathered around him. And all of a sudden, some religious leaders came pushing through the crowd, dragging a woman with them. And they set her right in the middle, in front of everybody.

And they said, Teacher, this woman was caught in the very act of adultery. Now, in the law, Moses commanded us to stone such women. What do you say about her?

Can you imagine how she felt? Dragged out, probably barely dressed, standing in front of a crowd of men, with her worst moment on display for everyone to see. That's shame in its rawest form. Every eye on her, and every eye judging.

And the leaders weren't really interested in her at all. They were trying to trap Jesus. If he said, let her go, they could say he didn't respect the law. If he said, stone her, he'd lose his reputation for mercy.

And Jesus did something strange. He bent down and started writing on the ground with his finger. We don't know what he wrote. People have guessed for centuries. But he just stayed down there, writing in the dust, while they kept pushing him for an answer.

And finally he stood up and said, he who is without sin among you, let him throw the first stone at her.

And he bent back down and kept writing.

And the Bible says, one by one, starting with the oldest, they walked away. Until it was just Jesus and the woman, standing there alone.

And then Jesus stood up, and he looked at her, and he said, woman, where are your accusers? Did no one condemn you?

And she said, no one, Lord.

And Jesus said, neither do I condemn you. Go your way. From now on, sin no more.

I love that so much. Neither do I condemn you. The only person there who actually had the right to throw a stone, because he was the only one without sin, was the one who refused to.

So here's what I want to share with you today. First, Jesus doesn't define you by your worst moment. Second, the difference between condemnation and conviction. And third, how to start walking free from shame.

Let's start with the first one.

Notice how Jesus treats this woman. The crowd saw her as the woman caught in adultery. That was her label. That was her whole identity in their eyes. But Jesus calls her, woman. Which in that culture was actually a respectful way to address someone. He's talking to her as a person, not as a sin.

And he didn't make her stand there while he lectured her about everything she'd done wrong. He sent her accusers away first. He protected her. And then he spoke to her directly, face to face.

That's how Jesus sees you. Not as your worst moment. Not as your addiction, or your divorce, or your past. As a person he loves enough to die for.

Romans, chapter eight, verse one, says, there is therefore now no condemnation for those who are in Christ Jesus. No condemnation. Not a little bit. Not, some condemnation for the really bad stuff. None.

That's not because what we did doesn't matter. It's because Jesus took the condemnation for us on the cross. The stone that should've hit us, hit him instead.

Okay, the second thing. The difference between condemnation and conviction.

I think this is really helpful, because a lot of people mix these up. When you do something wrong, there's a feeling that comes. And it can come from two different places.

Conviction comes from God. It says, what you did was wrong. Come back to me, and I'll help you change. It's specific. It points to a particular thing. And it always comes with an invitation and a way forward. It's like a loving parent saying, that wasn't okay, but I still love you, so let's fix it.

Condemnation is different. It's vague and heavy. It doesn't say, you did a bad thing. It says, you are a bad person. It doesn't invite you closer. It pushes you away. It says, God's done with you. Why would he want you back? And honestly, that voice doesn't come from God. The Bible actually calls the enemy the accuser.

So here's a simple test. When you feel bad about something, ask, is this pushing me toward God, or away from him? If it's pushing you toward him, toward confession and change and grace, that's probably conviction. Listen to it. If it's pushing you away, telling you you're worthless and beyond hope, that's condemnation. And you can tell it, there's no condemnation for me in Christ Jesus.

And notice that Jesus did both with this woman. He said, neither do I condemn you. That's grace. And then he said, go and sin no more. That's an invitation to a new life. He didn't excuse what she did. But he didn't crush her with it either. He freed her, and then he sent her into a different future.

Grace isn't permission to keep doing whatever we want. It's power to become someone new.

Okay, the third thing. How do you start walking free from shame?

The first step is, bring it into the light. Shame grows in secrecy. It loves darkness. That's why it tells you, never tell anyone. Because the moment you bring it into the light, it starts losing its power. So start by telling God everything. First John one nine says, if we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness. All of it. Then, consider telling one safe person. A pastor, a counselor, a trusted friend. James says confess your sins to one another, and pray for one another, that you may be healed. There's healing in being known and still loved.

The second step is, believe what God says over what you feel. Your feelings might still say, I'm dirty, I'm unworthy. But God says, you're forgiven, you're clean, you're my child. Feelings often take a while to catch up. So keep telling yourself the truth, over and over, until your heart starts to believe it.

The third step is, stop replaying the tape. A lot of us keep rewinding the worst moments of our lives and watching them again and again. But God says in Isaiah, I am he who blots out your transgressions for my own sake, and I will not remember your sins. If God chooses not to keep bringing it up, maybe we don't have to either.

The fourth step is, if the shame comes from something done to you, know that it isn't your fault. If someone abused you, or hurt you, the shame belongs to them, not you. You did nothing wrong by being hurt. And please, talk to a counselor who can help you heal from that. God cares deeply about what happened to you.

And the fifth step is, let your story help someone else. Some of the people God uses the most are the ones who've been forgiven the most. Peter denied Jesus three times, and then went on to lead the early church. Paul used to hunt down Christians, and then wrote much of the New Testament. God doesn't waste anything. Your story of being set free might be exactly what someone else needs to hear.

There's a man named John Newton who lived in the seventeen hundreds. For years, he worked on slave ships, and he was involved in the slave trade, which is one of the darkest things a person can do. He lived a rough, angry, godless life. And then during a terrible storm at sea, he cried out to God. And over time, his life completely changed. He became a pastor, and eventually he spoke out against the slave trade, and helped encourage the movement to end it in Britain.

And he wrote a hymn you probably know. Amazing grace, how sweet the sound, that saved a wretch like me. I once was lost, but now am found. Was blind, but now I see.

When Newton was an old man, losing his memory, he said something like, my memory is nearly gone, but I remember two things. That I am a great sinner, and that Christ is a great Savior.

That's the whole story right there. Not, I was never that bad. But, I was really lost, and he really found me.

There's one more story I want you to hear, because it shows how Jesus treats people that everyone else has written off. In Luke, chapter seven, Jesus was at dinner at the house of a religious leader named Simon. And a woman who was known in that town as a sinner came in. She'd heard Jesus was there. And she stood behind him, crying, and her tears fell on his feet. And she wiped them with her hair, and kissed his feet, and poured expensive perfume on them.

And Simon was thinking, if this man were really a prophet, he'd know what kind of woman is touching him.

And Jesus knew what he was thinking. And he told Simon a little story about two people who owed money, one a lot and one a little, and both had their debts canceled. Which one would love more? And Simon said, I suppose the one who was forgiven more.

And Jesus turned toward the woman, and said to Simon, do you see this woman? Her sins, which are many, are forgiven, for she loved much. And then he said to her, your faith has saved you. Go in peace.

Do you see this woman? I love that question. Simon saw a sinner. Jesus saw a woman who loved him. And he wants Simon to see her the way he sees her. That's how Jesus sees you, too. Not as what you've done, but as someone he loves, and someone who can love him back.

So here's what I'd like to leave you with. Whatever's in your backpack of rocks, Jesus isn't standing in the crowd holding a stone. He's the one who sent the accusers away. He's the one kneeling in the dust next to you, saying, neither do I condemn you. Go, and live a new life.

And here's one small step for today. Take whatever you're ashamed of, and tell God about it, specifically. Then read Romans eight one out loud. There is therefore now no condemnation for those who are in Christ Jesus. And if you can, put your own name in it. There is now no condemnation for me.

Before you go, I'd love to pray for you.

Lord, you know the things I'm ashamed of. The things I did, and the things that were done to me. I bring them into the light with you now. Thank you that Jesus took my condemnation on the cross. Thank you that you don't define me by my worst moments. Help me hear your voice instead of the accuser's. Wash me clean, and give me the courage to live a new life. And use my story, someday, to help someone else find freedom. In Jesus' name, amen.

You're not your past. You're forgiven, and you're loved. Go and walk in that today.
"""),
        sermon("when_temptation_pulls", "When Temptation Pulls Hard", "Temptation · Matthew 4 · 1 Corinthians 10", SceneKind.NIGHT, """
Today's sermon is taken from Matthew, chapter four.

Temptation is a funny thing. It almost never shows up looking dangerous. It shows up looking like a good idea. Like something that'll make you feel better, just for a minute. Just one more drink. Just one more look. Just one little lie to get out of trouble. Just this once.

And the hardest part is that it usually comes when you're at your weakest. When you're tired, or lonely, or stressed, or bored, or angry. It knows when to knock.

If you've been struggling with something lately, something that keeps pulling at you, I want you to know you're in good company. Everybody who's ever followed God has dealt with temptation. Every single person. Even Jesus. And that's actually where I want to start today.

In Matthew, chapter four, right after Jesus was baptized, the Bible says he was led by the Spirit into the wilderness to be tempted by the devil. And he fasted forty days and forty nights. And afterward, it says, he was hungry.

I love how honest that is. Forty days without food, and the Bible just says, he was hungry. Yeah, I bet he was.

And that's exactly when the tempter showed up. Not on day one, when Jesus was strong. On day forty, when he was weak and starving.

And the first temptation was, if you are the Son of God, command that these stones become bread.

Now, think about that. There's nothing wrong with bread. Jesus was going to eat again. And he definitely had the power to turn stones into bread. So what was the temptation, really?

I think it was this. Take care of yourself. Don't wait on God. Use your power to meet your own needs, your own way, right now. Satisfy the hunger, and skip the trust.

And Jesus answered, it is written, man shall not live by bread alone, but by every word that proceeds out of the mouth of God.

Then the devil took him up to the highest point of the temple and said, if you are the Son of God, throw yourself down, because it's written that God will send angels to catch you.

And Jesus answered, again it is written, you shall not test the Lord your God.

And then the devil took him up on a very high mountain and showed him all the kingdoms of the world and their glory. And he said, I'll give you all of this, if you'll fall down and worship me.

And Jesus said, get behind me, Satan. For it is written, you shall worship the Lord your God, and you shall serve him only.

And the devil left him, and angels came and took care of him.

So here's what I want to share with you today. First, how temptation works. Second, how Jesus fought it, and how we can too. And third, what to do when you fall.

Let's start with the first one. How does temptation work?

James, chapter one, actually describes it really clearly. He says, each one is tempted when he is drawn away by his own lust, and enticed. Then the lust, when it has conceived, bears sin. And the sin, when it is full grown, produces death.

So it starts with a desire. Then the desire gets entertained. We start thinking about it, imagining it, letting it grow. And then it turns into action. And then the action has consequences, sometimes really painful ones.

The key thing I notice is, there's a gap between the desire and the action. A space where we still have a choice. Temptation isn't sin. Jesus was tempted, and he never sinned. The thought popping into your head isn't the problem. It's what we do with it in that gap.

There's an old saying, you can't stop birds from flying over your head, but you can stop them from building a nest in your hair. The first thought isn't the sin. Inviting it to stay is where things start to go wrong.

And notice when the tempter came to Jesus. When he was hungry. Temptation loves to hit us when we're depleted. There's a simple little word some counselors use. HALT. It stands for hungry, angry, lonely, and tired. When you're any of those, you're more vulnerable. So pay attention to those moments.

Okay, the second thing. How did Jesus fight it?

Every single time, he answered with Scripture. It is written. It is written. It is written. He didn't argue with the tempter. He didn't try to reason it out. He just stood on what God had already said.

And I don't think that was just for show. I think he was showing us how to do it. God's Word is like a sword. Ephesians calls it the sword of the Spirit. When temptation comes, you don't fight it with willpower alone. You fight it with truth.

So one really practical thing is to know a few verses that speak to whatever you struggle with. If you're tempted to worry, have a verse about God's care ready. If you're tempted to lust, have a verse about purity. If you're tempted to lie, have a verse about truth. Write them down. Memorize them. Have them ready before the moment comes, because in the moment, it's really hard to go looking.

And there's a promise in first Corinthians ten that I think everyone needs to hear. It says, no temptation has taken you except what is common to man. God is faithful, who will not allow you to be tempted above what you are able, but will with the temptation also make the way of escape, that you may be able to endure it.

There are two amazing things in that verse. First, you're not alone. What you're going through is common. Other people have faced the exact same thing. Second, God always provides a way out. Always. There's always an exit door. It might be a phone call. It might be leaving the room. It might be turning off the screen. But it's there.

The trick is, you usually have to take the exit early. The longer you stay in the room with temptation, the harder it gets to leave.

There's a story in Genesis about Joseph. When he was a young man working in Egypt, his master's wife kept trying to seduce him, day after day. And he kept saying no. And one day, she grabbed his coat and said, lie with me. And the Bible says Joseph left his coat in her hand, and ran out of the house.

He ran. He didn't stand there and debate it. He didn't try to see how close he could get without crossing the line. He ran so fast, he left his coat behind.

Sometimes the most spiritual thing you can do with temptation is run. Second Timothy says, flee youthful lusts. Flee. Get out of there.

Some other practical things that help. Get rid of the easy access. If you struggle with something online, put filters on your devices, or keep your phone out of the bedroom at night. If you struggle with alcohol, don't keep it in the house. Make it harder to give in. That's not weakness. That's wisdom.

And don't fight alone. Tell a trusted friend what you're struggling with, and ask them to check in on you. There's so much strength in having someone in your corner who knows. Temptation loves secrecy. It gets weaker in the light.

And if what you're dealing with has turned into an addiction, something you can't stop on your own no matter how hard you try, please reach out for help. Talk to a doctor or a counselor, or look into a recovery group. Many churches have them. God often brings freedom through other people.

Okay, the third thing. What do you do when you fall?

Because if we're honest, we all do sometimes. And when you fall, the enemy switches tactics. Before you sin, he says, it's no big deal. After you sin, he says, you're hopeless. God's done with you. You might as well give up.

Don't listen to that. First John one nine says, if we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness. So when you fall, run to God, not away from him. Confess it honestly. Receive his forgiveness. And get back up.

Proverbs twenty-four says, a righteous man falls seven times, and rises up again. Notice that. The righteous person isn't the one who never falls. It's the one who keeps getting back up.

And Hebrews four tells us something really comforting. It says we don't have a high priest who can't sympathize with our weaknesses, but one who has been in all points tempted like we are, yet without sin. Let us therefore draw near with boldness to the throne of grace, that we may receive mercy, and may find grace for help in time of need.

Jesus knows what it's like to be tempted. He gets it. He's not disgusted with you. He's ready to help. And he invites you to come close, boldly, especially when you need help the most.

I think about a man who struggled with drinking for years. He told me he'd tried to stop on his own so many times, and every time, he'd end up back where he started. And finally, he told his pastor, and he joined a recovery group, and he got a sponsor he could call any time, day or night. And he said, the first time I called my sponsor instead of going to the liquor store, it felt like God had opened the exit door, and I finally walked through it. He's been sober for years now. And he said, I didn't get free by trying harder. I got free by not being alone.

I want to add one more thing about temptation that I think gets missed. A lot of the time, we try to beat temptation by just saying no to the bad thing. And that's important. But Jesus also said something about what fills the empty space.

He told a story about an unclean spirit that leaves a person, and wanders around, and then comes back and finds the house swept clean and put in order, but empty. And it goes and brings seven other spirits worse than itself, and they move in, and the last state of that person is worse than the first.

The point is, an empty house is dangerous. If you just remove the bad habit and don't put anything good in its place, the old habit tends to come back, sometimes stronger. So the question isn't only, what am I saying no to? It's also, what am I saying yes to?

If you're cutting back on late-night scrolling, what will you do with that time instead? Read? Call a friend? Go to bed earlier? If you're quitting drinking, what will you do on Friday nights now? Paul said in Galatians, walk by the Spirit, and you won't fulfill the lust of the flesh. It's not just about resisting. It's about filling your life with something better. Something that actually satisfies.

So here's what I'd like to leave you with. Temptation is real, but so is God's way of escape. You're not alone in your struggle. Jesus has been there. He fought with truth, and he wins. And when you fall, his grace is bigger than your failure.

Here's one small step for today. Think about the one temptation that pulls at you the most. Find one verse that speaks to it, and write it somewhere you'll see it. And then tell one trusted person about your struggle, and ask them to pray for you.

Before you go, I'd love to pray for you.

Lord, you know what pulls at me, and you know the moments when I'm weakest. Thank you that Jesus was tempted too, and that he understands. Give me your Word as my sword. Open my eyes to the way of escape, and give me the courage to take it early. Help me not to fight alone. And when I fall, help me run back to you instead of away. Thank you for your mercy, and your grace that helps me in time of need. In Jesus' name, amen.

You can do this, one choice at a time. And every time you choose him, you get a little stronger.
"""),
        sermon("when_your_marriage_is_hard", "When Your Marriage Is Hard", "Marriage · Ephesians 5 · 1 Corinthians 13", SceneKind.DUSK, """
Today's sermon is taken from Ephesians, chapter five.

Nobody really tells you how hard marriage can be, do they? You stand up there on your wedding day, all dressed up, full of hope, and you say all these beautiful promises. For better or for worse. In sickness and in health. And you mean every word. But you don't really know yet what worse is going to look like.

And then life happens. Bills, and jobs, and kids, and sickness, and stress, and all the little habits that used to be cute and now kind of drive you crazy. And maybe somewhere along the way, you stopped talking. Or you started fighting about the same things over and over. Or you just feel like roommates now, passing each other in the kitchen.

If your marriage is in a hard season right now, I want to talk with you today. Not to lecture you, or hand you a list of rules. Just to be honest about it, and to look at what God says, and maybe find a little hope.

Before anything else, I want to say one thing clearly. If you're in a marriage where you're being abused, physically, sexually, emotionally, or you're afraid for your safety or your kids' safety, that's not just a hard season. That's dangerous, and God doesn't want you to stay in harm's way. Please reach out for help. If you're in danger, call your local emergency number now, or reach out to a domestic violence helpline where you live. Getting safe isn't a failure of faith.

Okay. For everyone else who's just in a hard place, let's talk.

There's a passage people read at a lot of weddings. First Corinthians, chapter thirteen. Love is patient and is kind. Love doesn't envy. Love doesn't brag, isn't proud, doesn't behave itself inappropriately, doesn't seek its own way, isn't provoked, takes no account of evil. It bears all things, believes all things, hopes all things, endures all things. Love never fails.

And it's beautiful at a wedding. But honestly, it was never written for weddings. Paul wrote it to a church that was full of conflict. People were fighting, comparing, getting jealous, and treating each other badly. And he said, here's what real love looks like. And it's not a feeling. It's a choice, day after day.

Love is patient. Love takes no account of evil. That means it doesn't keep a scorecard. And let's be honest. In a lot of struggling marriages, there's a scorecard. I did the dishes three times this week, and you did them once. I remember what you said in twenty nineteen. You never help with the kids. You always do this.

So here's what I want to share with you today. First, why marriages drift, and why that's so normal. Second, what God's picture of marriage actually looks like. And third, some small, real ways to start turning toward each other again.

Let's start with the first one.

Most marriages don't fall apart in one big explosion. They drift. Little by little. A missed conversation here. A sharp word there. A hurt that never gets talked about. Being too busy to go on a date for six months. And one day you look up and realize you're a long way from where you started.

It's kind of like a boat that isn't tied to the dock. You don't have to push it away. It just drifts on its own, slowly, with the current. And staying close takes intention. You have to keep pulling the rope.

And a lot of the drift comes from stress outside the marriage. Money problems. A new baby. Sick parents. Job loss. Those things put so much pressure on a couple, and it's really easy to start seeing each other as the problem, instead of seeing the problem as the problem.

So if you're in a drift right now, please don't think your marriage is doomed. It's normal. Almost every couple goes through seasons like this. The question isn't, are we drifting? The question is, are we willing to start rowing back?

Okay, the second thing. God's picture of marriage.

In Ephesians, chapter five, Paul writes about marriage. And he says something kind of surprising. He says, husbands, love your wives, even as Christ also loved the church, and gave himself up for her. And he tells both husbands and wives to submit to one another out of reverence for Christ.

So God's picture of marriage isn't two people trying to get their needs met. It's two people trying to serve each other. Giving themselves up for each other. The way Jesus gave himself up for us.

And that's really countercultural. Most of the world says, marriage is about making me happy. And when it stops making me happy, I'm done. But God's way is, marriage is about loving another person sacrificially, and in that, finding a deeper joy than you'd find by chasing your own happiness.

Paul also said something interesting after all of that. He said, this mystery is great, but I speak concerning Christ and the church. In other words, marriage is a picture of something bigger. It's meant to show the world what God's love is like. A love that doesn't give up. That forgives. That keeps showing up, even on the hard days.

And here's the good news. You don't have to create that kind of love on your own. God's the source of it. First John says, we love because he first loved us. So when your own love runs dry, and it will sometimes, you can go back to the source and ask him to fill you up again.

Okay, the third thing. Some small ways to start turning back toward each other.

The first one is, start with yourself. I know it's tempting to wait for your spouse to change first. But you can't control them. You can only control you. Jesus said, first take the log out of your own eye, and then you'll see clearly to take the speck out of your brother's eye. So ask God, where am I part of the problem? What's one thing I could do differently this week?

The second one is, turn toward each other in small moments. Some marriage researchers have found that happy couples are really good at what they call turning toward. When one spouse says something small, like, hey, look at that bird outside, the other one responds. They look. They engage. And those little moments add up. So this week, pay attention to those small bids for connection, and turn toward your spouse when they reach out, even in tiny ways.

The third one is, talk about the hard stuff kindly. A lot of couples either avoid conflict completely, or they fight in really hurtful ways. But there's a better way. Talk about the issue, not the person. Instead of, you never help, try, I'm feeling really overwhelmed with the kids, can we figure out a plan together? Speak the truth in love, like Ephesians says.

The fourth one is, keep short accounts. Remember, love takes no account of evil. Don't let hurts pile up. When you hurt each other, and you will, apologize quickly and forgive quickly. Don't go to bed with a list of grievances. Say sorry. Mean it. And let it go.

The fifth one is, make time for each other. When was the last time you two went on a date? Even a walk around the block after dinner, or coffee on the back porch after the kids are asleep. Put the phones away and just talk, not about schedules and bills, but about each other. What are you dreaming about? What's been hard for you lately?

The sixth one is, pray together, even for a minute. A lot of couples find this really awkward at first. But even just holding hands before bed and saying a short prayer for each other can change the atmosphere in your home. It's really hard to stay angry at someone you're praying for.

And the seventh one is, get help if you need it. Seeing a marriage counselor isn't a sign that your marriage has failed. It's a sign that you care enough to fight for it. A lot of couples wait way too long, until there's a lot of damage. If you're stuck, get help early. Many churches can recommend good Christian counselors.

I think about a couple who'd been married almost thirty years, and they told me that about fifteen years in, they nearly divorced. They'd stopped talking. They were living separate lives. And one night, the wife said, I'm done. And the husband, for the first time in years, got really honest. He said, I don't want to lose you. I don't know how to fix this, but I want to try.

And they started seeing a counselor. They started going on walks every evening. They started praying together, even though it felt so awkward at first. And she said, it didn't fix everything overnight. But slowly, we found each other again. And now, she said, our marriage is better than it was on our wedding day. Not because it was easy. Because we fought for it.

That's what I want for you. Maybe your marriage feels cold right now. Maybe you're tired. But God is in the business of bringing dead things back to life. He did it with a tomb. He can do it with a marriage, when two people are willing.

I want to talk for a moment about one couple in the Bible, because they're not perfect, and that's exactly why I like them. Abraham and Sarah. They were married for a really long time. And their marriage had a lot of hard seasons. They moved over and over. They dealt with infertility for decades, which put so much strain on them. Abraham made some really bad choices that hurt Sarah. And Sarah made a choice out of desperation that brought a lot of pain into their home.

And yet, they stayed together. And God kept his promise to them. In their old age, they finally had a son, Isaac. And Sarah laughed, and said, God has made me laugh. Everyone who hears will laugh with me.

Peter actually mentions Sarah in the New Testament as an example of hope in God. Not because her marriage was easy, but because she kept hoping in God through all of it.

I think that's the encouragement for a lot of us. Your marriage doesn't have to be perfect to be a place where God does something beautiful. Abraham and Sarah's story is messy, and it's also one of the greatest love-and-faithfulness stories in the Bible. God is patient with couples. He's patient with you. And he can bring laughter back into a home that's forgotten how to laugh.

And one more thing, for anyone whose spouse doesn't share their faith, or has drifted away from God. That can be one of the loneliest places to be in a marriage. Peter actually wrote to wives in that situation, and he said their husbands might be won over without a word, by seeing their gentle, respectful lives. Paul said something similar in first Corinthians. Your quiet faithfulness matters. Your love matters. Keep praying, keep loving, and leave the rest to God.

So here's one small step for today. Do one kind thing for your spouse, without being asked, and without keeping score. Make their coffee. Leave them a note. Take something off their plate. Tell them one thing you appreciate about them. Just one small act of love.

Before you go, I'd love to pray for you.

Lord, you know my marriage. You know where we're hurting, and where we've drifted. Thank you for your love that never gives up on me. Fill me with that love when mine runs dry. Show me where I need to change, and give me the humility to apologize and the grace to forgive. Help us turn toward each other again. Heal what's broken between us. Protect our home. And make our marriage a picture of your faithful love. In Jesus' name, amen.

Don't give up on love. Take one small step toward each other today. God can do a lot with small steps.
"""),
        sermon("when_youre_waiting_alone", "When You're Single and Waiting", "Singleness · Psalm 37 · 1 Corinthians 7", SceneKind.MEADOW, """
Today's sermon is taken from Psalm thirty-seven.

Let's talk about something that a lot of people feel, but don't always say out loud. Being single when you don't want to be.

Maybe you're at another wedding this summer. Smiling for the photos, dancing with your friends, and then driving home alone, wondering, when is it going to be my turn? Maybe your family keeps asking, so, are you seeing anyone? And you laugh it off, but it stings. Maybe you've been praying for a husband or a wife for years, and it feels like God's just... not answering.

Or maybe you're single again. After a divorce, or after losing a spouse. And you never thought you'd be here at this point in your life.

If any of that is you, I want to sit with you for a bit today. Because I think the church hasn't always done a great job with this. Sometimes we've made single people feel like they're in a waiting room, like real life starts once you're married. And that's just not true.

So let's look at what God actually says.

Here's something that surprises a lot of people. Jesus was single. The most complete, whole, fully alive human being who ever lived never got married. And Paul was single too, at least during his ministry. And he wrote in first Corinthians seven that singleness can actually be a gift. He said, I wish that all men were like me. However, each man has his own gift from God, one of this kind, and another of that kind.

Now, I want to be careful. Paul's not saying marriage is bad. He talks about marriage being good too. And if you want to be married, that's a good desire. God made it. But Paul is saying, singleness isn't a lesser life. It's not a holding pattern. It can be a full, rich, meaningful season, with its own gifts and its own freedom.

So here's what I want to share with you today. First, your worth isn't tied to your relationship status. Second, how to wait well, without just putting life on hold. And third, how to handle the loneliness and the longing honestly.

Let's start with the first one.

A lot of single people carry this quiet feeling that something's wrong with them. Like if they were prettier, or thinner, or more successful, or more spiritual, they'd have found someone by now. And that thought can really eat at you.

But your value doesn't come from whether someone has chosen you. It comes from the fact that God already has. Ephesians one says he chose us in him before the foundation of the world, to be holy and without defect before him in love. Before the world even existed, he chose you. You are already deeply loved, and deeply wanted.

And honestly, marriage doesn't fix the deepest loneliness inside us. A lot of married people will tell you they still feel lonely sometimes. Because there's a kind of longing in every human heart that only God can fill. A spouse can be a wonderful gift, but they can't be God for you. Nobody can.

There's an old prayer from Augustine, who lived about sixteen hundred years ago. He wrote, you have made us for yourself, and our heart is restless until it rests in you. That restlessness, that longing, isn't ultimately for a person. It's for God.

Okay, the second thing. How do you wait well?

Psalm thirty-seven says, delight yourself also in the Lord, and he will give you the desires of your heart. Commit your way to the Lord. Trust also in him, and he will do this.

Now, people sometimes read that and think, if I just delight in God enough, he'll give me a spouse. Kind of like a deal. But I think it means something deeper. When you delight in God, your desires start to line up with his. And he gives you what's truly best. Sometimes that's exactly what you're hoping for. Sometimes it's something different, that turns out to be even better.

And waiting well doesn't mean sitting around doing nothing. It means living fully right now. So many single people put their lives on hold. They won't buy the house, or take the trip, or start the ministry, or learn the instrument, because they're waiting for someone to do it with. But don't wait to start living.

Use this season. Paul said that single people often have more freedom to serve God without distraction. You might have more time, more flexibility, more ability to say yes to things. That's a real gift. Invest in friendships. Serve in your community. Grow in your faith. Chase the dreams God's put on your heart.

There's a woman named Lottie Moon, who was a missionary to China in the eighteen hundreds. She was engaged at one point, but she ended the engagement, partly because she felt so strongly called to the work in China. She spent almost forty years there, teaching, loving people, sharing the gospel, and sending letters home that inspired generations of people to give to missions. Her single life was anything but empty. It was full of purpose.

I'm not saying you have to stay single forever, or move to another country. I'm saying, this season isn't wasted. God can do beautiful things through you right now.

Okay, the third thing. How do you handle the loneliness and the longing?

First, be honest with God about it. You don't have to pretend you're fine with being single if you're not. The psalms are full of people pouring out their longings to God. Hannah, in first Samuel, was so desperate for a child that she prayed with such deep emotion that the priest thought she was drunk. God didn't scold her for wanting it so badly. He heard her.

So tell him. Lord, I really want to be married. I'm tired of being alone. I don't understand why this hasn't happened yet. He can handle your honesty.

Second, build a real community. You need people. Not just a spouse someday, but friends now. People who know you, who you can call when something good happens, or something hard. People you eat dinner with. Married friends, single friends, older friends, younger friends. God sets the lonely in families, and often that family is his people.

Third, guard your heart. When you're lonely, it's really easy to settle. To get into a relationship with someone who doesn't share your faith or your values, just so you're not alone anymore. But being in the wrong relationship is so much lonelier than being single. It's worth waiting for someone who loves God and loves you well.

Fourth, keep your eyes open, and be wise. If you want to be married, it's okay to take some steps. Go places where you'll meet people. Let friends introduce you to someone. Try a dating app if you want to, carefully and wisely. Trusting God doesn't mean you can't do anything. It just means you hold it all with open hands.

And fifth, find your contentment in God. Paul said in Philippians, I have learned in whatever state I am, to be content. Notice he said learned. Contentment isn't something you just have. It's something you learn, slowly, over time. And it doesn't mean you stop wanting things. It means you're at peace with God, even while you're waiting.

I think about a woman I heard about who was single until her early forties. She said her twenties were really hard. Every friend's wedding felt like a punch in the gut. But somewhere in her thirties, she said something shifted. She started saying yes to God in this season, instead of just waiting for the next one. She started a mentoring program for teenage girls, traveled to places she'd always wanted to see, and built friendships she still treasures. And she said, when I did get married, I came into it so much healthier, because I wasn't looking for my husband to complete me. God had already done that.

And I also want to say, for some people, marriage doesn't happen. And their lives are still full and beautiful, and they matter deeply to God. Your story isn't any less meaningful because it looks different from someone else's.

I want to say a word to people who are single again. Maybe after a divorce you never wanted. Maybe after losing a husband or wife you thought you'd grow old with. That's a different kind of singleness, and it carries its own grief.

There's a woman in the Bible named Ruth. Her husband died young, and so did her father-in-law and her brother-in-law. And she ended up as a widow, far from her own country, caring for her mother-in-law Naomi, who was also a widow. They had nothing. No money, no land, no protection. Ruth went out to the fields every day to pick up leftover grain, just so they could eat.

And God was working the whole time, quietly, through ordinary days. He led Ruth to a field owned by a kind man named Boaz, who protected her and eventually married her. And their great-grandson was King David. Which means Ruth became part of the family line of Jesus.

I'm not telling you that story to promise you'll get remarried. I'm telling it because it shows how God works in the lives of people who've lost everything. Quietly. Faithfully. Through ordinary days of showing up. Naomi thought her life was over. She even told people to call her Mara, which means bitter. But God wasn't finished with her story, and he isn't finished with yours.

Let me say something to the person who's tired of hearing, God's preparing you for someone, or, it'll happen when you stop looking. People mean well when they say those things, but they can really sting. Because it can make it sound like your singleness is a test you haven't passed yet. Like if you just got more spiritual, God would finally reward you with a spouse.

That's not how God works. Marriage isn't a prize for good behavior. Plenty of wonderful, godly people stay single for a long time, and some forever. And plenty of people who aren't walking with God at all get married young. Your relationship status isn't a grade on your faith.

What God offers you isn't a formula. It's himself. Psalm sixteen says, in your presence is fullness of joy. In your right hand there are pleasures forever more. Fullness of joy. Not partial joy until you get married, and then full joy afterward. Full joy, in his presence, right now.

And Jesus promised something to people who'd given up family for his sake. He said they'd receive a hundred times as much, now in this time, houses, and brothers, and sisters, and mothers, and children. He was talking about the family of God. People who become your people. Sisters who show up when you're sick. Brothers who help you move. Kids in your church who call you aunt or uncle. That's a real family, and it's part of God's plan for your life too.

So here's what I'd like to leave you with. You're not in a waiting room. You're in your life, right now, and it matters. You're already chosen, already loved, already wanted by God. Bring him your longing honestly, build real friendships, and live fully in this season, while you trust him with the next one.

And here's one small step for today. Think of one thing you've been putting off until you're married. Something you'd love to do, or learn, or try, or start. And take one step toward it this week.

Before you go, I'd love to pray for you.

Lord, you know my heart, and you know how much I long for someone to share my life with. Thank you that I'm already chosen and loved by you. Help me find my deepest rest in you. Give me real friends and a real community. Guard my heart from settling for less than your best. Use this season to grow me, and to bless others through me. And I trust you with my future, whatever it holds. In Jesus' name, amen.

Your life isn't on hold. It's happening right now. Go live it fully, with him.
"""),
        sermon("when_your_heart_is_broken", "When Your Heart Is Broken", "Heartbreak · Psalm 34 · Isaiah 61", SceneKind.RAIN, """
Today's sermon is taken from Psalm thirty-four.

Heartbreak is a strange kind of pain, isn't it? Nothing's wrong with your body, and yet it can actually feel physical. Like there's a weight sitting right in the middle of your chest. You can't eat. You can't sleep. You keep checking your phone, hoping they'll text. You replay every conversation, wondering what you could've done differently.

Maybe a relationship just ended. Maybe someone you trusted walked away. Maybe it was an engagement that got called off, or a dating relationship you really thought was going somewhere. Or maybe it's been a while, but you still feel it.

If your heart's broken right now, I'm really sorry. And I want you to know, this isn't silly, or something you should just get over. A broken heart is real, and God takes it seriously.

There's a verse I'd like you to hold on to today. It's Psalm thirty-four, verse eighteen. The Lord is near to those who have a broken heart, and saves those who have a crushed spirit.

Notice it doesn't say, the Lord is near to people who've got it all together. It says he's near to the brokenhearted. In a way, when your heart is broken, you're right where God draws closest.

So here's what I want to share with you today. First, it's okay to grieve this. Second, the lies heartbreak tells us, and the truth God speaks back. And third, some gentle ways to start healing.

Let's start with the first one. It's okay to grieve.

When a relationship ends, it's a real loss. You're not just losing a person. You're losing the future you'd pictured with them. The trips you were going to take. The inside jokes. The way they made you feel. The plans you'd made. That's a lot to lose all at once.

And a lot of people try to rush past it. They jump right into another relationship, or they bury themselves in work, or they tell themselves it doesn't matter. But grief that's skipped tends to come back later. So give yourself permission to feel it. To cry. To be sad for a while.

Jesus himself said, blessed are those who mourn, for they shall be comforted. He didn't say, blessed are those who never get hurt. He said there's a blessing waiting for those who mourn. Because when you mourn, you open yourself up to his comfort.

Okay, the second thing. The lies heartbreak tells.

When your heart gets broken, it's really easy to start believing some things that aren't true. And I want to name a few of them, because naming a lie helps take its power away.

The first lie is, I'm not good enough. When someone leaves, it can feel like proof that you're not lovable. Not attractive enough, not interesting enough, not something enough. But the truth is, someone's choice to leave doesn't define your worth. Sometimes relationships just aren't right. Sometimes people have their own struggles. And none of that changes the fact that God made you, and calls you his beloved. Psalm one thirty-nine says you're fearfully and wonderfully made. That was true before this relationship, and it's still true now.

The second lie is, I'll never find love again. Heartbreak has this way of making you feel like your future is ruined. But that's the pain talking. God isn't done writing your story. And whether or not your next chapter includes a new relationship, it can include joy, and love, and purpose.

The third lie is, it's all my fault. Maybe you did make mistakes. Most of us do in relationships. And it's good to learn from them. But it's rarely all one person's fault. So be honest about your part, ask God for forgiveness if you need to, and then let him lift the weight of blame.

The fourth lie is, God must not care, or he wouldn't have let this happen. I understand that feeling. But sometimes, the doors that close are God protecting us from something we couldn't see. And even when we don't understand why, we can trust that he hasn't left us. Remember, he's near to the brokenhearted.

There's a beautiful passage in Isaiah sixty-one. It's actually the passage Jesus read in the synagogue at the start of his ministry. It says, he has sent me to bind up the broken hearted, to proclaim liberty to the captives. To comfort all who mourn, to give them a garment of praise for the spirit of heaviness.

To bind up the brokenhearted. That's like a doctor wrapping a bandage around a wound, gently, carefully, so it can heal. That's what Jesus came to do. He's not going to rip the bandage off, or tell you to stop bleeding. He's going to bind up your heart, tenderly, and help it heal.

Okay, the third thing. Some gentle ways to start healing.

The first one is, give yourself some space. If you can, take a break from checking their social media, or looking at old photos and messages. I know it's tempting. But every time you look, it reopens the wound. Sometimes healing means stepping away for a while, so your heart can start to mend.

The second one is, let your friends love you. Call the people who care about you. Let them take you to dinner, or come over and watch a movie, or just sit with you while you cry. Ecclesiastes says a threefold cord is not quickly broken. You weren't meant to carry this alone.

The third one is, take care of your body. Heartbreak can really affect your sleep and your appetite. So try to rest. Try to eat something real. Go for walks. Get some fresh air and sunlight. Your body and your heart heal together.

The fourth one is, pour it out to God. Write him a letter, or a journal entry. Tell him exactly how you feel. The anger, the sadness, the confusion, the questions. David did this all the time in the psalms. Something happens when you put your pain into words before God. It doesn't disappear, but it starts to feel less tangled.

The fifth one is, forgive when you're ready. If the other person hurt you, holding on to bitterness will keep you tied to them. Forgiveness doesn't mean getting back together, or saying what they did was okay. It just means you're releasing them to God, so you can be free. It might take time, and that's fine.

The sixth one is, be careful about rushing into something new. When you're hurting, it's really tempting to fill the empty space with someone else right away. But a rebound relationship usually just covers the wound without healing it. Give God time to heal your heart first.

And if the sadness lasts a long time, or turns into something darker, where you can't function, or you're having thoughts of hurting yourself, please talk to a counselor or a doctor. And if you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live. You matter so much.

I think about a young man who went through a really painful breakup. He'd been with his girlfriend for three years, and he was planning to propose. And then she ended it. He said he spent weeks just lying on his bed, staring at the ceiling. And one night, his roommate sat down on the floor next to him and said, I'm not going to try to fix this. I'm just going to stay here with you. And they sat there, mostly in silence, for an hour.

He said, that night was when I started healing. Not because anything was fixed, but because I realized I wasn't alone. And he said, looking back, I can see God was in that room, sitting on the floor too.

There's a woman in the Bible who knew heartbreak in a really specific way. Leah. Her father tricked Jacob into marrying her, when Jacob actually loved her younger sister, Rachel. So from the very beginning, Leah was in a marriage where her husband loved someone else more. Can you imagine that kind of hurt?

And every time she had a baby, she gave it a name that showed what was going on in her heart. Her first son, she named Reuben, and said, surely now my husband will love me. Her second son, she said, because the Lord has heard that I am unloved. Her third son, she said, now this time will my husband be joined to me. You can hear her longing for love, over and over.

But then something changed. When her fourth son was born, she said, this time I will praise the Lord. And she named him Judah, which means praise.

Somewhere along the way, Leah stopped looking for her worth in Jacob's eyes, and started finding it in God's. Her situation didn't change much. But her heart did. And here's the amazing part. Jesus came from the line of Judah. The son of the unloved wife. God saw Leah. And God sees you, too, especially when you feel unloved.

I want to say a word about hope, because heartbreak can make hope feel really dangerous. When you've been hurt, it's tempting to put a wall around your heart and decide you'll never let anyone get close enough to hurt you again. And I understand that. It feels like protection.

But C. S. Lewis once wrote that to love at all is to be vulnerable. Love anything, and your heart will be wrung and possibly broken. And if you want to make sure it stays safe, you have to give it to no one, and wrap it up carefully, and lock it away. And then, he said, it won't break. It'll become unbreakable, and hard, and cold.

That's not the life God wants for you. He wants your heart to heal, not harden. And the way to do that isn't to stop loving. It's to let him hold your heart while it heals, so that someday, when you're ready, you can love again, maybe even more wisely than before.

Ezekiel has a beautiful promise in it. God says, I will give you a new heart, and put a new spirit within you. I will take away the stony heart out of your flesh, and give you a heart of flesh. A heart of flesh is a heart that can feel. That can be hurt, yes. But that can also love, and laugh, and hope. That's the heart he wants to give you.

So here's what I'd like to leave you with. Your heart is broken, but it's not beyond repair. God is near to you right now, closer than you might feel. He came to bind up broken hearts like yours. And one day, maybe not soon, but one day, you'll look back on this season and see how he carried you through it.

And here's one small step for today. Write out Psalm thirty-four eighteen, and put it somewhere you'll see it. The Lord is near to those who have a broken heart. And every time you see it, let it remind you that you're not alone.

Before you go, I'd love to pray for you.

Lord, my heart hurts. You know how much I loved, and how much I've lost. Thank you that you're near to the brokenhearted. Please bind up my heart, gently. Help me grieve honestly, and heal fully. Silence the lies that tell me I'm not enough, and remind me that I'm your beloved. Surround me with friends who love me. Help me forgive when I'm ready. And give me hope for the future you have for me. In Jesus' name, amen.

Be gentle with your heart today. It's healing, even when it doesn't feel like it. And he's right there with you.
"""),
        sermon("when_parenting_wears_you_out", "When Parenting Wears You Out", "Parenting · Isaiah 40 · Deuteronomy 6", SceneKind.DAWN, """
Today's sermon is taken from Isaiah, chapter forty.

Can we just be honest for a minute? Parenting is exhausting. I mean, it's beautiful, and it's a gift, and you'd do anything for your kids. But some days, it just wears you down to the bone.

Maybe you've got little ones, and you haven't slept through the night in what feels like years. The house is a mess, there's a pile of laundry that never seems to shrink, and somebody's always crying. Sometimes it's you.

Maybe you've got teenagers, and the struggles are different. The door slamming. The eye rolling. The worry about who they're with and what they're doing. The feeling that the kid you used to tuck in at night has become a stranger.

Or maybe you're a single parent, trying to do the work of two people with the energy of half of one.

If you're tired, I want you to know something right away. Being tired doesn't mean you're a bad parent. It usually means you're a parent who cares a lot, and you're giving everything you've got.

So let's sit with this for a few minutes. Because God has a lot to say to worn-out parents.

There's a passage in Isaiah, chapter forty, that I think every parent needs. It says, he gives power to the weak. He increases the strength of him who has no might. Even the youths faint and get weary, and the young men utterly fall. But those who wait for the Lord will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint.

And right before that, in the same chapter, there's a verse I love. It says God will feed his flock like a shepherd. He will gather the lambs in his arm, and carry them in his bosom. He will gently lead those who have their young.

He will gently lead those who have their young. Isn't that beautiful? God has a special tenderness for parents. He knows what it's like to carry little ones. And he promises to lead you gently, not drive you hard.

So here's what I want to share with you today. First, God doesn't expect you to be a perfect parent. Second, what really matters most in raising kids. And third, how to find strength when you're running on empty.

Let's start with the first one.

We live in a world of perfect parenting. You scroll through social media and see moms making homemade organic lunches shaped like animals, and dads building treehouses on the weekend, and families smiling on beautiful vacations. And then you look at your own life, where dinner was cereal and somebody had a meltdown in the grocery store, and you think, I'm failing.

But here's the truth. Nobody's a perfect parent. Not one. Even in the Bible, the parents are a mess. Adam and Eve had a son who killed his brother. Abraham played favorites. Isaac and Rebekah each had a favorite kid, and it tore the family apart. Jacob did the same thing with Joseph. David's family had some of the most painful drama in the whole Bible.

And God still loved them. He still worked through them. He still kept his promises to their families, generation after generation.

So the goal isn't to be a perfect parent. It's to be a faithful one. A parent who keeps showing up, keeps loving, keeps apologizing when you blow it, and keeps pointing your kids to the God who loves them even more than you do.

And here's something really freeing. Your kids don't need a perfect parent. They need a real one. They need to see you make mistakes and say sorry. They need to see you struggle and turn to God. That teaches them more than perfection ever could.

Okay, the second thing. What matters most in raising kids?

In Deuteronomy, chapter six, God gave his people some instructions about raising their children. He said, you shall love the Lord your God with all your heart, with all your soul, and with all your might. These words, which I command you today, shall be on your heart. You shall teach them diligently to your children, and shall talk of them when you sit in your house, and when you walk by the way, and when you lie down, and when you rise up.

Notice how ordinary that is. When you sit in your house. When you walk. When you lie down. When you get up. God isn't asking you to run a Bible study every night with perfect lesson plans. He's saying, let your faith come out naturally in everyday life. At the dinner table. In the car. At bedtime.

And notice where it starts. These words shall be on your heart. Before you teach your kids, God wants to be real in your own life. Kids can tell the difference between faith that's real and faith that's just for show. The biggest thing you can give them isn't a perfect lecture. It's a parent who really loves God, and lets them see it.

So what does that look like? It might be praying with your kids before school, even a short prayer in the car. It might be telling them about a time God helped you. It might be saying, I'm sorry I yelled earlier, I was wrong, will you forgive me? It might be letting them see you read your Bible in the morning, coffee in hand.

There's a woman named Susanna Wesley who lived in England in the seventeen hundreds. She had nineteen children, though sadly many of them didn't survive infancy. Her life was incredibly hard. Her husband was often away, money was tight, and their house even burned down once. And she found a way to spend one hour each week alone with each of her children, talking with them about their lives and their faith. And she was known for taking a little time each day to pray, sometimes by pulling her apron up over her head, so the kids knew mom was praying and to leave her alone for a minute.

Two of her sons, John and Charles Wesley, grew up to have a huge impact on the world. John preached across England for more than fifty years, and Charles wrote thousands of hymns. And they both said their mother's faith was a big part of what shaped them.

Now, I'm not saying you need to pull your apron over your head. But I love that picture. A tired, busy mom who found little ways to meet with God in the middle of chaos, and found time for each of her kids. That's what faithful parenting looks like.

Okay, the third thing. How do you find strength when you're running on empty?

The first one is, ask for help. You weren't meant to do this alone. In Bible times, kids were raised by a whole community. Grandparents, aunts and uncles, neighbors. So don't be afraid to ask. Let a friend watch the kids for an afternoon. Swap babysitting with another family. Ask your church for help. Asking for help isn't weakness. It's wisdom.

The second one is, take care of yourself. I know that can feel selfish. But you can't pour from an empty cup. So try to get a little rest when you can. Take a walk by yourself. Call a friend. Read a few verses in the quiet. Even ten minutes can make a difference. Jesus himself often went away to quiet places to pray and rest. If he needed that, we definitely do.

The third one is, pray for your kids, and with your kids. When you're worried about them, tell God. When you don't know what to do, ask him for wisdom. James one five says, if any of you lacks wisdom, let him ask of God, who gives to all liberally. He'll give you wisdom for that tantrum, that hard conversation, that teenager's decision.

The fourth one is, lower the bar on the little stuff. The house doesn't have to be spotless. Dinner doesn't have to be fancy. It's okay if they watch a movie so you can take a breath. Focus on what really matters, which is love, and faith, and being present, and let some of the rest go.

The fifth one is, remember they're God's kids first. You love your children so much. But God loves them even more. He made them. He knows them. He has a plan for their lives. And you don't have to carry the whole weight of how they turn out. Your job is to love them and point them to him. The rest is in his hands.

And if you're so exhausted that you feel hopeless, or you're having scary thoughts, or you're feeling really down after having a baby, please talk to a doctor. Postpartum depression and parental burnout are real, and they're treatable. You deserve care too.

I think about a dad I heard about whose teenage son was going through a really rough time. They argued constantly, and the dad felt like everything he said made it worse. So he decided to try something different. Every Saturday morning, he'd invite his son to get breakfast, just the two of them. No lectures. No agenda. Just pancakes and conversation, or sometimes no conversation at all.

He said for the first few months, his son barely talked. But he kept showing up every Saturday. And slowly, his son started opening up. Years later, when his son was grown, he told his dad, those Saturday breakfasts saved me. I knew you were never going to give up on me.

That's what God does with us. He never gives up. He keeps showing up. And as parents, we get to show our kids a little picture of that kind of love.

I want to talk to the parents who feel like they've already blown it. Maybe your kids are older now, and you look back and wish you'd done things differently. Wish you'd been home more. Yelled less. Listened more. Maybe there's distance between you and your grown kids now, and it breaks your heart.

Here's what I want you to know. It's never too late to start loving well. Some of the most powerful moments in a family happen when a parent says, I'm sorry. I see now where I hurt you. Will you forgive me? You'd be amazed how many grown kids have been waiting years to hear that.

And God is the God of second chances, in families too. The prophet Malachi wrote that God would turn the hearts of the fathers to the children, and the hearts of the children to their fathers. That's something he loves to do. Bring families back together.

So if you've got regrets, bring them to God first. Let him forgive you. And then, if it's wise and safe, take one step toward your kids. A call. A letter. A meal together. You don't have to fix everything at once. Just open the door.

So here's what I'd like to leave you with. You're tired, and that's okay. God sees you. He gently leads those who have young. He gives strength to the weary. You don't have to be perfect. Just keep showing up, keep loving, and keep pointing them to him.

And here's one small step for today. Take one moment with your child, just one, where you put everything else down and really pay attention to them. Look them in the eyes. Listen. Tell them you love them. And then, take one moment for yourself, and tell God you're tired, and ask him to carry you.

Before you go, I'd love to pray for you.

Lord, you know how tired I am. You know how much I love my kids, and how often I feel like I'm falling short. Thank you that you gently lead those who have young. Renew my strength when I'm running on empty. Give me wisdom for the hard moments, patience for the long days, and joy in the small ones. Help me show my kids what you're really like. Protect them, and draw their hearts close to you. And remind me that they're yours first, and you love them even more than I do. In Jesus' name, amen.

You're doing better than you think. Rest when you can today. And remember, you're not raising them alone.
"""),
        sermon("when_your_child_walks_away", "When Your Child Walks Away", "Prodigals · Luke 15 · Lamentations 3", SceneKind.NIGHT, """
Today's sermon is taken from Luke, chapter fifteen.

There's a particular kind of ache that only parents know. It's the ache of watching a child you love walk away. Maybe they've walked away from God. Maybe they've walked away from you. Maybe they're making choices that are hurting them, and you can't stop them, no matter how much you pray or plead or try.

Maybe you lie awake at night, wondering where they are. Maybe you check your phone every few minutes, hoping for a text that doesn't come. Maybe you replay their childhood in your mind, wondering what you did wrong. Wondering if it's your fault.

If that's you, I'm really sorry. I can't imagine a heavier weight to carry. And I want to spend some time with you today, because Jesus told a story that I think was written for parents just like you.

It's in Luke, chapter fifteen. Jesus said there was a man who had two sons. And the younger son came to his father and said, give me my share of the inheritance.

Now, in that culture, that was a huge insult. An inheritance was something you got when your father died. So asking for it early was basically saying, I wish you were dead. I want your money, not you.

And the father, amazingly, gave it to him. And the son packed up everything and went to a far country, and wasted it all on wild living.

Then a famine hit, and he ran out of money, and he got so desperate that he took a job feeding pigs. For a Jewish young man, that was about as low as you could go. And he was so hungry that he wanted to eat the pig food.

And the Bible says, he came to himself. He woke up. And he thought, my father's servants have more than enough food, and I'm out here starving. I'll go back and say, father, I've sinned against heaven and against you. I'm not worthy to be called your son. Make me like one of your hired servants.

So he started the long walk home.

And then comes the part I want you to really hear. Jesus says, while he was still far off, his father saw him, and was moved with compassion, and ran, and fell on his neck, and kissed him.

While he was still far off, his father saw him. Which means the father had been watching. Day after day. Looking down that road, hoping. Maybe every evening he'd walk out to the edge of his property and stare at the horizon.

And when he finally saw his son, he ran. In that culture, older men didn't run. It was considered undignified. You'd have to hike up your robes and show your legs. But this father didn't care. He ran to his son.

And the son started his speech. Father, I've sinned against heaven and in your sight. I'm no longer worthy to be called your son. And the father didn't even let him finish. He said to his servants, bring out the best robe, and put it on him. Put a ring on his hand, and shoes on his feet. Let's eat and celebrate. For this, my son, was dead, and is alive again. He was lost, and is found.

So here's what I want to share with you today. First, this story is really about God's heart, and it tells us how he sees your child. Second, what you can do while you're waiting. And third, how to take care of your own heart in the meantime.

Let's start with the first one.

Jesus told this story to show us what God is like. The father in this story is a picture of God. And I want you to notice some things about him.

He let his son go. He didn't lock him in his room. He didn't force him to stay. Love doesn't control. God gives us freedom, even the freedom to walk away. And sometimes, as parents, we have to do the same thing, especially with grown children. We can't force them to love God, or to come home. We have to let them choose.

But he never stopped watching the road. He never gave up hope. And he never stopped loving his son, even when his son was at his worst.

And when his son came home, there was no lecture. No, I told you so. No probation period. Just grace. Robe, ring, sandals, party.

So here's what that means for you. However far your child has gone, God hasn't given up on them. He loves them even more than you do. And his arms are wide open, waiting for them to come home. Your child is not beyond the reach of his love.

Okay, the second thing. What can you do while you're waiting?

The first thing, and maybe the most important, is pray. Keep praying. Don't stop. Pray for them by name, every day. Pray that God would pursue them. Pray that he'd bring people into their lives who will point them toward him. Pray that they'd come to themselves, like that son did.

There's a story about a woman named Monica, who lived about sixteen hundred years ago, in North Africa. Her son was brilliant, but he was living a wild, reckless life, far from God. He had a child outside of marriage. He got into philosophies that led him away from faith. And Monica prayed for him, with tears, for years. Something like seventeen years.

At one point, she went to a bishop and begged him to talk to her son. And the bishop told her something like, it isn't possible that the son of so many tears should perish.

And eventually, her son came to faith. His name was Augustine, and he became one of the most important Christian thinkers in history. His writings still shape the church today. And he wrote about how his mother's prayers had followed him everywhere.

So keep praying. Your prayers matter more than you know.

The second thing is, keep the porch light on. What I mean is, make sure your child knows the door is always open. You don't have to approve of their choices. You can have boundaries. But let them know, over and over, that you love them, and that they can always come home. Send the birthday text. Invite them to dinner, even if they never come. Keep the relationship open as much as you can.

The third thing is, love them right where they are. A lot of times, parents of prodigals feel like they need to keep reminding their kids of everything they're doing wrong. But usually, they already know. What they need from you is love. Romans two says it's the kindness of God that leads us to repentance. Sometimes your kindness will do more than any lecture.

The fourth thing is, set healthy boundaries. Loving your child doesn't mean enabling them. If they're struggling with addiction, for example, giving them money might feed the problem. It's okay to say no. It's okay to protect yourself and the rest of your family. Love and boundaries can go together. And if you're dealing with addiction in your family, groups like Al-Anon can be a real lifeline.

Okay, the third thing. How do you take care of your own heart?

The first one is, let go of the guilt that isn't yours. A lot of parents of prodigals carry so much guilt. If only I'd done this. If only I hadn't done that. And it's okay to look back and see where you made mistakes. We all do. Ask God's forgiveness for those, and if it's appropriate, apologize to your child. But please hear this. You're not responsible for every choice your adult child makes. Remember, the father in the story was a picture of God, and his son still walked away. Even perfect love doesn't guarantee our kids will choose right.

The second one is, don't carry it alone. Find a few people who can pray with you and support you. Maybe other parents who've walked this road. A pastor. A counselor. It's really hard to carry this kind of grief by yourself.

The third one is, keep living. It's easy to put your whole life on hold while you wait for your child to come back. But God still has things for you to do, and people for you to love, right now. Your other kids, your spouse, your friends, your community. Don't let the waiting steal everything else.

And the fourth one is, hold on to hope. Lamentations three says, this I recall to my mind, therefore I have hope. It is because of the Lord's loving kindnesses that we are not consumed, because his compassion doesn't fail. They are new every morning. Great is your faithfulness.

His compassion is new every morning. Including tomorrow morning. And the morning after that. He's not running out of patience with your child. And he's not running out of grace for you.

I think about a mom who told me her son was gone for almost ten years. Drugs, jail, living on the streets. She said she'd pray for him every single night, and some nights all she could manage was, Lord, keep him alive. And she said, one Christmas Eve, there was a knock at the door. And there he was. Thin, tired, but sober for the first time in years. And he said, Mom, I'm ready to come home.

She said, I didn't say a word. I just ran to him. Just like that father in the story.

Not every story ends like that. I want to be honest. Some prodigals take a really long time. Some are still out there. But I've seen enough stories like that one to know that God really does bring people home. And I've seen that he holds the parents who are waiting, too.

I also want to say a word to the brothers and sisters of prodigals, because in Jesus' story, there's an older brother too. When the younger son came home and the party started, the older brother was out in the field. And when he heard the music and found out what was happening, he got angry and wouldn't go in.

He said to his father, look, all these years I've served you, and I never disobeyed you, and you never even gave me a young goat so I could celebrate with my friends. But when this son of yours came back, after wasting your money, you killed the fattened calf for him.

And the father went out to him too. He didn't just leave him outside. He said, son, you're always with me, and all that is mine is yours. But it was right to celebrate, because your brother was dead, and is alive again.

If you're the one who stayed, and watched your parents pour their hearts out over a sibling who left, your feelings matter too. It's okay to admit that it's been hard on you. And God comes out to the field for you, just like that father did. He hasn't forgotten you. Everything he has is yours.

So here's what I'd like to leave you with. You can't control your child's choices. But you can keep praying, keep loving, and keep the porch light on. And you can trust that God loves them even more than you do, and he's watching the road too.

And here's one small step for today. Write a short prayer for your child, and say it out loud. Something like, Lord, pursue my child. Bring them home to you. And if you can, send them a simple message today. Just, I love you. Thinking of you. No strings attached.

Before you go, I'd love to pray for you.

Lord, you know my child, and you know where they are right now, even when I don't. Thank you that you love them even more than I do. Please pursue them. Bring people into their lives who will point them to you. Help them come to themselves, and turn toward home. And while I wait, hold my heart. Lift the guilt that isn't mine. Give me wisdom about how to love them well. And give me hope, new every morning. In Jesus' name, amen.

Keep the porch light on. And keep watching the road. He's watching it with you.
"""),
        sermon("when_your_marriage_ends", "When Your Marriage Ends", "Divorce · Psalm 147 · Isaiah 43", SceneKind.RAIN, """
Today's sermon is taken from Psalm one hundred forty-seven.

I don't know anyone who walks down the aisle planning to get divorced. You stand up there on your wedding day with so much hope. And then somewhere along the way, things fell apart. Maybe it happened slowly, over years. Maybe it happened all at once, with a discovery that shattered everything. Maybe you fought hard to save it, and the other person walked away anyway. Or maybe you were the one who finally had to leave, because staying wasn't safe.

However it happened, if you've been through a divorce, or you're in the middle of one right now, I want you to know something first. God hasn't left you. He's not standing over you with his arms crossed. He's right here, in the wreckage, with you.

I know a lot of divorced Christians feel like second-class citizens in the church. Like they're wearing a scarlet letter. Like people whisper about them, or look at them differently. And that can make an already painful season so much lonelier.

So I want to talk honestly with you today about divorce, and about where God is in it.

There's a verse in Psalm one forty-seven that I want you to hold on to. He heals the broken in heart, and binds up their wounds. And then the very next verse says, he counts the number of the stars. He calls them all by their names.

Think about that. The same God who knows every single star by name, all billions of them, is the God who bends down to bandage a broken heart. Your heart. He's big enough to run the universe, and close enough to care about your pain.

So here's what I want to share with you today. First, it's okay to grieve the end of your marriage. Second, how God sees you, as a divorced person. And third, some steps toward healing and a new beginning.

Let's start with the first one. It's okay to grieve.

Divorce is one of the most painful losses a person can go through. Some people say it's like a death, but in some ways it can be even more complicated, because the person is still alive. You might still see them. You might have to share your kids with them, sit across from them at birthday parties, coordinate schedules. There's no funeral. There's no clear ending. And people don't always bring meals or send cards.

And you're not just losing a spouse. You might be losing a home. Friends who took sides. In-laws you loved. The family traditions. The future you pictured. Financial security. Sometimes even your church community. That's a lot of loss, all piled on top of each other.

So give yourself permission to grieve. To cry. To be angry. To be confused. To feel relieved and sad at the same time, if that's how it is. All of those feelings are normal.

And if your divorce came because someone betrayed you, or abused you, I want you to hear this. What happened to you was wrong. And God is angry about it too. Malachi two says God hates the violence that's done to a spouse, the covering of one's garment with violence. He sees what was done to you, and he cares.

Okay, the second thing. How does God see you?

I think a lot of divorced believers wonder, am I damaged goods now? Can God still use me? Does he still love me the same way?

Let me tell you about a woman Jesus met at a well. Her story's in John, chapter four. She came to draw water at noon, in the heat of the day, probably because she didn't want to run into the other women in town, who came in the cool of the morning. And Jesus was sitting there, and he asked her for a drink.

And as they talked, Jesus told her something about her own life. He said, you've had five husbands, and the one you have now isn't your husband.

We don't know her whole story. Maybe some of her husbands died. Maybe some divorced her, which in that culture a man could do pretty easily. Maybe some of it was her own choices. The Bible doesn't say. But we know she'd been through a lot of broken relationships, and she was probably carrying a lot of shame.

And here's what amazes me. Jesus didn't avoid her. He sought her out. He had a real conversation with her, the longest private conversation with any single person recorded in the Gospels. And he told her about living water, and about worshiping God in spirit and truth. And he told her plainly who he was. She was one of the first people he revealed himself to as the Messiah.

And she ran back to her town, the same town she'd been avoiding, and said, come, see a man who told me everything I ever did. And because of her, many people in that town believed in Jesus.

So God didn't see a woman with five failed marriages. He saw someone he wanted to know, and someone he wanted to use. And that's how he sees you. Not as your divorce. As his child.

And I want to say something else, gently. Whatever your part was in the marriage ending, whether it was a little or a lot, God's grace covers it. If you need to confess anything, confess it to him, and receive his forgiveness. First John one nine says he's faithful to forgive. He doesn't hold it over your head. He washes it clean.

Okay, the third thing. Some steps toward healing.

The first step is, take care of yourself. The stress of divorce is enormous. It can affect your sleep, your appetite, your health, your ability to focus. So be gentle with yourself. Rest when you can. Eat real food. Get outside. Lower your expectations for a while. This is a season to survive and heal, not to perform.

The second step is, find support. You need people around you right now. Friends who'll listen without taking sides. A support group for people going through divorce. Many churches have them, and they can be really healing, because you're with people who get it. And a good counselor can help you sort through everything, especially if there's trauma or a lot of anger.

The third step is, protect your kids, if you have them. Kids going through their parents' divorce need so much love and stability. Try hard not to put them in the middle, or speak badly about the other parent in front of them. Let them know, over and over, that it's not their fault, and that both of you love them. And get them support too, if they need it.

The fourth step is, work toward forgiveness over time. This might be the hardest part. If your ex hurt you deeply, forgiveness can feel impossible right now. And that's okay. It doesn't have to happen today. But over time, ask God to help you release the bitterness. Not because what they did was okay, but because carrying that anger will keep hurting you. And remember, forgiveness doesn't mean you have to trust them again, or be friends. It just means you're handing the debt over to God.

The fifth step is, don't rush into a new relationship. When you're hurting and lonely, it's really tempting to fill that space quickly with someone new. But give yourself time to heal first. Let God rebuild your heart. A lot of people find that the season right after divorce is a time when God draws really close, and does deep work in them. Don't miss that by rushing.

And the sixth step is, let God write a new chapter. Isaiah forty-three says, don't remember the former things, and don't consider the things of old. Behold, I will do a new thing. It springs forth now. Don't you know it? I will even make a way in the wilderness, and rivers in the desert.

A way in the wilderness. Rivers in the desert. That's what God does. He brings life to places that look dead. Your life isn't over. Your story isn't finished. This chapter hurts, but it's not the last one.

There's a woman I heard about whose husband left her after twenty-two years for someone else. She said for the first year, she could barely function. She felt humiliated, abandoned, and terrified about the future. And she said, the thing that got me through was a small group of women at my church. Every week they'd show up at my house with dinner, and we'd sit around my kitchen table, and sometimes we'd pray, and sometimes we'd just cry, and sometimes we'd even laugh.

And she said, slowly, God rebuilt my life. I went back to school. I made new friends. I found a joy I didn't know was possible. And she said, I wouldn't wish divorce on anyone. But God took the worst thing that ever happened to me and planted something beautiful in it. She actually started leading a divorce recovery group at her church, helping other people walk through what she'd walked through.

That's what God can do. He doesn't waste our pain. He redeems it.

I want to add one more thought from the story of Hagar, who we talked about before. When she was abandoned in the desert with her son, and they were about to die of thirst, she sat down and cried. And the Bible says God heard the voice of the boy, and the angel said to her, don't be afraid. God has heard. And God opened her eyes, and she saw a well of water.

Sometimes in the desert of divorce, we can't see the well. It's right there, but our eyes are full of tears. And God, in his kindness, opens our eyes. To a friend we didn't know we had. To a strength we didn't know was in us. To a future we couldn't imagine. Ask him to open your eyes.

Let me also say something to anyone who feels like they failed God by getting divorced. Maybe you grew up hearing that divorce was the one thing you should never do. And now you've done it, or it's been done to you, and you feel like you've disappointed God beyond repair.

I want you to think about the people God chose to use in the Bible. Moses killed a man before God called him to lead Israel. David committed adultery and arranged a murder, and he was still called a man after God's own heart, because he repented and came back. Rahab had a past, and she ended up in the family line of Jesus. Peter denied knowing Jesus, and Jesus made him a leader in the church.

God has never been looking for perfect people. He's looking for people who'll come to him honestly, with their broken pieces in their hands. And he's really, really good at putting broken things back together.

There's an old Japanese art called kintsugi, where broken pottery gets repaired with gold. Instead of hiding the cracks, they fill them with gold, so the bowl ends up even more beautiful than it was before. And I think God does something like that with us. He doesn't throw us away when we're broken. He fills the cracks with his grace, and somehow, the places where we were broken become the places where his glory shines through the brightest.

So here's what I'd like to leave you with. Your marriage may have ended, but God's love for you hasn't. He heals the brokenhearted. He binds up wounds. He sought out the woman at the well, and he's seeking you out too. And he's making a way in your wilderness, even if you can't see it yet.

And here's one small step for today. Reach out to one person you trust, and tell them how you're really doing. And then, read Isaiah forty-three nineteen, and ask God, what new thing do you want to do in my life?

Before you go, I'd love to pray for you.

Lord, you know how broken I feel. You know what happened in my marriage, and you know the parts I'm still trying to understand. Thank you that you heal the brokenhearted and bind up their wounds. Thank you that you don't see me as damaged goods, but as your child. Forgive me where I've fallen short, and heal me where I've been hurt. Protect my children, if I have them. Surround me with people who love me. Help me forgive over time. And make a way in my wilderness, and rivers in my desert. Write a new chapter in my life. In Jesus' name, amen.

You're not defined by what ended. You're defined by the One who holds your future. And he's not finished with you.
"""),
        sermon("when_family_hurts", "When Family Hurts", "Family conflict · Genesis 33 · Romans 12", SceneKind.DUSK, """
Today's sermon is taken from Genesis, chapter thirty-three.

Family can be the source of our greatest joy, and some of our deepest pain. Isn't that true? The people who know us best can also hurt us the most. They know exactly which buttons to push. They remember everything we ever did wrong. And sometimes, the holidays that are supposed to be warm and happy turn into a minefield of old wounds, passive-aggressive comments, and tension so thick you could cut it with the turkey knife.

Maybe you're not speaking to a sibling right now. Maybe there's a parent who's always critical, no matter what you do. Maybe there's an in-law who makes you feel like an outsider. Maybe there's a family feud that started years ago, and nobody even remembers exactly how it began, but it's still going.

If your family is a source of pain right now, I want you to know, you're definitely not alone. And the Bible is honest about this, maybe more honest than we expect. Because if you read it carefully, the families in the Bible are a mess.

The very first family had a brother who killed his brother. Abraham's family had a painful split between two of his sons. Isaac and Rebekah played favorites with their twins. Jacob's sons sold their own brother into slavery. David's kids turned against each other, and one of them even tried to overthrow him.

So if your family has drama, you're in good company. And here's the encouraging part. God still worked through all of those families. He still kept his promises. And sometimes, he even brought healing in ways nobody expected.

So here's what I want to share with you today. First, a story of a family that found its way back. Second, what God asks of us in family conflict, and what he doesn't. And third, some practical ways to move toward peace.

Let's start with the first one. Jacob and Esau.

Jacob and Esau were twins, and they fought from the very beginning. The Bible says they even struggled in their mother's womb. And as they grew up, things got worse. Their dad, Isaac, favored Esau. Their mom, Rebekah, favored Jacob. And Jacob, with his mother's help, tricked his father into giving him the blessing that was supposed to go to Esau.

When Esau found out, he was furious. He said, I'm going to kill my brother. And Jacob had to run for his life. He fled to another country, and the twins didn't see each other for about twenty years.

Twenty years. Think about that. Twenty years of silence between two brothers. Twenty years of carrying anger on one side and guilt and fear on the other.

And eventually, God told Jacob to go home. And Jacob was terrified. He sent messengers ahead to tell Esau he was coming, and the messengers came back and said, Esau's coming to meet you, and he has four hundred men with him.

Four hundred men. Jacob thought, this is it. He's coming to kill me. He split up his family so that if Esau attacked one group, the other could escape. He sent ahead gifts of goats and sheep and camels, hoping to calm his brother down. And the night before they met, he wrestled with God, and he wouldn't let go until God blessed him.

And then the next morning, he saw Esau coming. And Jacob bowed to the ground seven times as he approached his brother.

And here's what happened. The Bible says, Esau ran to meet him, embraced him, fell on his neck, kissed him, and they wept.

Twenty years of anger and fear, and it ended in a hug and tears. Esau had changed. God had done something in his heart during those twenty years. And Jacob had changed too. He'd become humble.

And Jacob said something to Esau that I love. He said, seeing your face is like seeing the face of God, since you've received me favorably.

That's what reconciliation can feel like. Like seeing the face of God.

Now, I want to be honest. Not every family story ends like that. But it shows us that God can soften hearts that seem completely hard. Even after twenty years.

Okay, the second thing. What does God ask of us in family conflict?

Romans twelve says, if it is possible, as much as it is up to you, be at peace with all men.

I love that this verse is so realistic. If it is possible. As much as it is up to you. Paul knew that sometimes peace isn't possible. Sometimes the other person won't come to the table. Sometimes it's not safe to be around them. And God doesn't hold you responsible for their choices. He just asks you to do your part.

So what's your part? I think it looks like this. Being willing to forgive. Being willing to apologize for what you did wrong. Being willing to have a hard conversation. Being willing to be kind, even when they're not. And then leaving the rest to God.

And here's what God doesn't ask of you. He doesn't ask you to pretend everything's fine when it's not. He doesn't ask you to keep letting someone abuse you or mistreat you. He doesn't ask you to give up healthy boundaries. Honoring your father and mother, which is one of the Ten Commandments, doesn't mean letting them control you as an adult, or tolerating cruelty. You can honor someone and still say, I won't let you speak to me that way.

Jesus himself set boundaries with his family. In Mark three, his family came to take him home, because they thought he'd lost his mind. And Jesus didn't go with them. He said, whoever does the will of God is my brother, my sister, and mother. He loved his family, but he didn't let them pull him away from what God had called him to do.

And by the way, his family did come around. After the resurrection, his brother James became a leader in the early church, and wrote a book of the Bible. His mother was there with the disciples, praying, after he went back to heaven. Families can change.

Okay, the third thing. Some practical ways to move toward peace.

The first one is, pray for your family. I know it sounds simple, but it changes things. It changes your heart toward them. When you pray for someone regularly, it's really hard to stay bitter. Pray for their needs, for their hearts, and for healing between you.

The second one is, take the first step, if it's safe. Someone has to go first. Jacob went first. He came home, he sent gifts, he bowed down. Maybe for you, it's sending a text that says, I miss you. Or, I'm sorry for my part in what happened. You can't control how they'll respond. But you can open the door.

The third one is, own your part. In almost every family conflict, both sides have contributed something. Even if their part is bigger, ask God to show you your part. And then apologize for it, without adding a but. Not, I'm sorry, but you started it. Just, I'm sorry I said that. I was wrong.

The fourth one is, go into family gatherings prepared. If the holidays are hard, plan ahead. Pray before you go. Decide ahead of time what topics you won't get pulled into. Have an exit plan if things get heated, like going for a walk or leaving early. Take a friend or spouse who can support you. You don't have to walk in defenseless.

The fifth one is, set boundaries with love. If someone keeps hurting you, it's okay to limit your time with them, or change how you interact. You can say things like, I love you, but I'm not going to discuss my parenting with you. Or, if you start yelling, I'm going to leave. Boundaries aren't walls. They're more like fences with gates. They protect the relationship as much as they protect you.

The sixth one is, find your family in God's family too. If your own family is really broken, or you've had to keep distance for your safety, God still has a family for you. Psalm twenty-seven says, when my father and my mother forsake me, then the Lord will take me up. And he often does that through other believers who become like parents, siblings, and grandparents to you.

And if family conflict involves abuse, or you feel unsafe, please reach out for help. Talk to a counselor or a pastor, or reach out to a domestic violence helpline where you live. And if you're in danger, call your local emergency number. Protecting yourself is not a lack of love.

There's a story of a woman who hadn't spoken to her sister in eleven years. It started over something about their mother's care before she died, and words were said that neither could take back. And one day, this woman heard a sermon about Jacob and Esau, and she went home and cried. And she wrote her sister a letter. Not defending herself. Just saying, I'm sorry for my part. I miss you. I'd love to see you, if you're willing.

Three weeks later, her sister called. And they met for coffee, and they both cried for the first twenty minutes before either of them could say a word. She said, we lost eleven years, but we're not going to lose any more.

I want to talk for a minute about one more family in the Bible, because their story shows that healing can take a really long time, and that's okay. Joseph and his brothers. We've talked about how they sold him into slavery. But what I didn't mention is how long it took for the family to really heal.

Even after Joseph forgave his brothers and brought the whole family to Egypt, and took care of them for seventeen years, the brothers still weren't sure. When their father Jacob died, they got scared again. They thought, maybe Joseph was only being nice because of Dad. Now that Dad's gone, he's going to get back at us.

So they sent a message to Joseph, asking him to forgive them. And the Bible says Joseph wept when they spoke to him. And he said to them, don't be afraid. Am I in the place of God? You meant evil against me, but God meant it for good. Now don't be afraid. I will nourish you and your little ones. And he comforted them, and spoke kindly to them.

Seventeen years after the reunion, and they still needed reassurance. Because trust takes time to rebuild, especially in families. Sometimes forgiveness has to be spoken more than once. Sometimes old fears come back. And that doesn't mean the healing failed. It just means it's still happening.

So if your family is slowly healing, be patient. With them, and with yourself. Keep speaking kindly. Keep reassuring. Keep showing up. God does some of his best work slowly.

So here's what I'd like to leave you with. Family hurts can run really deep. But God is a God of reconciliation. He reconciled us to himself through Jesus, and he loves to reconcile families too. Do your part, as much as it's up to you. Pray. Take the first step if it's safe. Own your part. Set healthy boundaries. And trust him with the rest.

And here's one small step for today. Think of one family member you have tension with. Pray for them by name. And then ask God, is there one small step I can take toward peace? Maybe a text, a note, or just a change in how I talk about them.

Before you go, I'd love to pray for you.

Lord, you know my family. You know the wounds, the history, and the tension. Thank you that you're a God who reconciles. Soften hearts, starting with mine. Show me my part, and give me the humility to apologize. Give me courage to take the first step where it's wise, and wisdom to set boundaries where I need them. Heal what's been broken in my family. And where my family has failed me, be my Father, and surround me with your family. In Jesus' name, amen.

Peace is possible, even after many years. Take one small step toward it today, and let God do the rest.
"""),
        sermon("when_a_friend_betrays_you", "When a Friend Betrays You", "Betrayal · Psalm 55 · John 13", SceneKind.NIGHT, """
Today's sermon is taken from Psalm fifty-five.

There's a special kind of pain that comes when a friend betrays you. It's different from being hurt by a stranger, or even by someone you never really trusted. When it's a friend, someone you shared your secrets with, someone you laughed with, someone you thought had your back, it cuts so much deeper.

Maybe a friend shared something you told them in confidence. Maybe they talked about you behind your back. Maybe they took credit for your work, or turned other people against you, or just disappeared when you needed them most. Maybe it was a business partner who cheated you, or a church friend who spread gossip about you.

And now you're left trying to make sense of it. How could they? I thought we were close. Was any of it real?

If you're carrying that kind of hurt right now, I want to spend some time with you today. Because the Bible knows this pain well. And Jesus knew it personally.

Let's start in Psalm fifty-five. David wrote this, and you can hear the hurt in every line. He says, for it was not an enemy who insulted me, then I could have endured it. Nor was it he who hated me who raised himself up against me, then I would have hid myself from him. But it was you, a man like me, my companion, and my familiar friend. We took sweet fellowship together. We walked in God's house with company.

You can almost hear him saying, if it had been an enemy, I could've handled it. But it was you. My friend. We went to church together. We prayed together.

Many people think David was writing about his friend and advisor, Ahithophel, who betrayed him and joined his son Absalom's rebellion against him. Someone David had trusted with the most important decisions of his kingdom.

And later in that same psalm, David says, cast your burden on the Lord, and he will sustain you. He will never allow the righteous to be moved.

So here's what I want to share with you today. First, Jesus knows exactly what betrayal feels like. Second, how to handle the hurt in a healthy way. And third, how to trust again without being foolish.

Let's start with the first one.

On the night before he died, Jesus sat down for dinner with his twelve disciples. These were his closest friends. He'd spent three years with them, walking dusty roads, sleeping under the stars, sharing meals, teaching them, loving them.

And during that meal, Jesus said, most certainly I tell you that one of you will betray me.

And the disciples were shocked. They looked at each other and said, Lord, is it me?

And Jesus said it would be the one he gave a piece of bread to after dipping it. And he dipped the bread and gave it to Judas.

Now, here's something I think we miss. In that culture, giving someone a piece of bread dipped in the dish was a sign of friendship and honor. It was like saying, you're special to me. So even as Jesus knew Judas was about to betray him, he was still offering him friendship. Still reaching out in love.

And earlier that same night, Jesus washed the disciples' feet. All of them. Including Judas. He knelt down and washed the feet of the man who was about to sell him for thirty pieces of silver.

And then later that night, in the garden, Judas came with a crowd of soldiers. And he walked up to Jesus and kissed him on the cheek. That was the signal. The kiss of a friend, used as a weapon.

And Jesus said to him, friend, why are you here?

Friend. Even then, he called him friend.

And it wasn't just Judas. That same night, Peter, one of his three closest friends, denied even knowing him. Three times. And the rest of the disciples ran away.

So when you're hurting from a friend's betrayal, you're not praying to someone who doesn't understand. Jesus was betrayed by a close friend with a kiss, denied by another, and abandoned by the rest, all in one night. He knows exactly how this feels.

Hebrews says we have a high priest who can sympathize with our weaknesses. He gets it. He's been there.

Okay, the second thing. How do you handle the hurt in a healthy way?

The first step is to be honest about it. Don't pretend it didn't hurt. David didn't. He poured out his heart in Psalm fifty-five. He talked about his heart being in anguish, and fear and trembling coming on him. He even said, oh that I had wings like a dove, then I would fly away and be at rest. He wanted to run away from the pain. That's honest.

So tell God how much it hurts. Write it down. Talk to someone you trust. Don't bottle it up.

The second step is to resist the urge to get even. When we're betrayed, everything in us wants to fight back. To tell everyone what they did. To expose them. To hurt them like they hurt us. But Romans twelve says, never take revenge, but leave room for God's wrath. And first Peter says Jesus, when he was insulted, didn't insult back. When he suffered, he didn't threaten, but committed himself to him who judges righteously.

That doesn't mean what they did doesn't matter. It means you're trusting God to deal with it, instead of trying to handle it yourself.

The third step is to be careful about bitterness. Hebrews twelve warns about a root of bitterness springing up and causing trouble, and many being defiled by it. Bitterness is like a weed. If you let it grow, it'll spread into every part of your life. Your other friendships. Your marriage. Your relationship with God. So deal with it early. Bring it to God, again and again if you need to.

The fourth step is to work toward forgiveness. And I want to say it again, because it matters. Forgiving someone doesn't mean saying what they did was okay. It doesn't mean you have to be friends again. It doesn't mean you have to trust them. It just means you're releasing them from the debt they owe you, and handing them over to God. And that sets you free.

Okay, the third thing. How do you trust again?

Because one of the hardest things about betrayal is that it can make you want to never trust anyone again. You build walls around your heart. You keep everyone at arm's length. You think, I'm never letting anyone get that close again.

And I understand that. But living behind walls is lonely. And it's not the life God wants for you.

Here's what I think wisdom looks like. Trust has to be earned, and it can be given in stages. You don't have to trust everyone completely right away. You can start small. Share a little, and see how they handle it. If they're faithful with small things, you can share more. Proverbs says, a gossip betrays a confidence, but a trustworthy person keeps a secret. Watch for the people who keep secrets.

And look for people whose lives show good fruit. Jesus said you'll know them by their fruits. Are they kind? Honest? Do they talk about other people behind their backs? Because if they gossip to you, they'll probably gossip about you.

And remember that even though people will sometimes fail you, God never will. Hebrews thirteen says, I will in no way leave you, neither will I in any way forsake you. He's the one friend who will never betray you. And when your deepest trust is in him, it's easier to take a risk on people, because even if they let you down, you won't be completely shattered.

There's a story about Peter that I think gives a lot of hope. After Peter denied Jesus three times, he must've felt like the worst friend in the world. And then, after Jesus rose from the dead, he met Peter on a beach. And he cooked him breakfast. And he asked him three times, Peter, do you love me? And each time, Peter said yes, and Jesus said, feed my sheep.

Three denials, and three chances to say, I love you. Jesus didn't just forgive Peter. He restored him. He gave him a job, and trusted him again. And Peter went on to become one of the boldest leaders of the early church.

Now, not every betrayal ends with restoration. Judas never came back. Some friends won't either. But some do. Sometimes people who hurt us come to their senses, and apologize, and change. And when that happens, God can rebuild what was broken. Sometimes even stronger than before.

I think about a man who told me his business partner, who'd also been his best friend for fifteen years, had been secretly stealing money from their company. When he found out, he said, it felt like someone had punched me in the stomach. I didn't just lose money. I lost my best friend.

He said for the first year, he was consumed with anger. He couldn't stop thinking about it. He'd lie awake at night, planning what he'd say if he ever saw him again. And he said, finally, my wife said to me, he took our money. Don't let him take your peace too.

And that's when he started working on forgiving. It took a long time. He never became friends with that man again. But he said, the day I finally let it go, I felt like I could breathe again.

I also want to say something to anyone listening who's on the other side of this. Maybe you're the one who betrayed a friend. Maybe you shared something you shouldn't have, or you walked away when they needed you, or you said things about them that weren't fair. And now you feel terrible about it, and you don't know how to fix it.

Here's what I'd say. Don't be Judas, and be Peter. What I mean is, both Judas and Peter failed Jesus that night. Both of them felt awful afterward. The Bible says Judas was filled with remorse, and Peter went out and wept bitterly. But Judas gave up. He couldn't believe there was any way back. And Peter, as broken as he was, stayed close enough to the other disciples that when Jesus rose, Peter was there to be found.

So if you've hurt a friend, don't run and hide. Bring it to God first, and receive his forgiveness. Then, if you can, go to your friend. Own what you did, without excuses. Say, I was wrong. I'm so sorry. I understand if you need time, but I wanted you to know. They might not be ready to forgive you right away. That's their choice. But you'll have done your part, and you'll be walking in the light instead of hiding.

And whatever happens with that friendship, remember the beach. Jesus is in the business of restoring people who've failed. Including you.

So here's what I'd like to leave you with. Betrayal hurts deeply, and Jesus knows that pain from the inside. Be honest about it. Don't try to get even. Watch out for bitterness. Work toward forgiveness, even if it takes a long time. And don't let one person's betrayal make you give up on all friendship. God still has faithful friends for you, and he's the most faithful friend of all.

And here's one small step for today. Take the name of the person who hurt you, and bring it to God. Tell him exactly how it felt. And then pray, Lord, I hand this over to you. Help me not to carry bitterness. And if you have a faithful friend in your life, someone who's always been there for you, send them a message today to say thank you.

Before you go, I'd love to pray for you.

Lord, you know who hurt me, and how much it hurts. Thank you that Jesus understands betrayal, and that he was faithful even to the friends who failed him. I cast this burden on you. Sustain me. Keep me from bitterness and revenge. Help me forgive, in your time. Give me wisdom about who to trust, and courage not to close my heart completely. Thank you for being the friend who will never leave me or forsake me. In Jesus' name, amen.

You were betrayed, but you're not abandoned. He's still right here. And he's not going anywhere.
"""),
        sermon("when_you_lose_your_job", "When You Lose Your Job", "Provision · Matthew 6 · Genesis 39", SceneKind.DAY, """
Today's sermon is taken from Matthew, chapter six.

Losing a job can shake you right down to the ground. One day you've got a routine, a paycheck, coworkers you see every morning, and a sense of where your life is going. And then you get called into a meeting, or you get an email, and just like that, it's gone.

Maybe it was a layoff that had nothing to do with you. Maybe the company closed. Maybe you got fired, and it stung even more because it felt personal. Or maybe you've been out of work for a while now, sending out applications, going to interviews, and hearing nothing back. And every week that goes by makes it harder to stay hopeful.

If that's where you are, I want to talk with you today. Because losing a job isn't just about money, though the money matters a lot. It hits your identity. Your confidence. Your sense of purpose. And sometimes your faith too.

So let's be honest about all of that, and look at what God says.

When Jesus taught people about worry in Matthew six, a lot of what he talked about was actually about provision. Food, clothes, the basic stuff of life. He said, don't be anxious for your life, what you will eat, or what you will drink, or about your body, what you will wear. Isn't life more than food, and the body more than clothing?

And then he said, your heavenly Father knows that you need all these things. But seek first God's kingdom and his righteousness, and all these things will be given to you as well.

Your heavenly Father knows that you need all these things. I want you to hear that today. God knows about the rent. He knows about the car payment. He knows about the groceries, and the kids' school supplies, and the health insurance. He's not unaware of what you need. He's not too busy to notice.

So here's what I want to share with you today. First, your worth isn't your job. Second, God's faithfulness in seasons of waiting. And third, some practical ways to walk through this season with faith.

Let's start with the first one. Your worth isn't your job.

In our culture, one of the first things people ask when they meet you is, so, what do you do? And so we start to believe that what we do is who we are. And when the job goes away, it can feel like part of us went with it.

But your worth was never about your job title. It was settled long before you ever had a job. God made you in his image. He knit you together in your mother's womb. He loved you so much that he sent his Son to die for you. None of that changed when you lost your job.

And I think about how God works in the Bible. He often uses seasons of loss and waiting to prepare people for what's next. Moses spent forty years taking care of sheep in the wilderness before God called him to lead Israel. David was anointed king as a teenager, and then spent years running for his life before he actually took the throne. Paul spent years in relative quiet after he became a believer, before his big ministry began.

To everyone watching, those seasons might have looked like wasted time. But God was working the whole time.

Okay, the second thing. God's faithfulness in seasons of waiting.

Let's talk about Joseph again, because his story is really helpful here. Joseph was sold into slavery and ended up working in the house of an Egyptian official named Potiphar. And the Bible says the Lord was with Joseph, and he prospered. He worked so hard and so well that Potiphar put him in charge of everything in his house.

Then Joseph got falsely accused, and lost everything, and ended up in prison. Talk about losing your job. He went from running a household to sitting in a dungeon, for something he didn't do.

And even there, the Bible says, the Lord was with Joseph, and showed kindness to him, and gave him favor. And the prison warden put him in charge of all the other prisoners.

And then, years later, Joseph interpreted a dream for Pharaoh, and Pharaoh made him the second most powerful man in all of Egypt. And because of that, Joseph was able to save countless people, including his own family, during a terrible famine.

Here's what I want you to notice. Over and over, it says, the Lord was with Joseph. In the good job. In the prison. In the palace. God never left him. And he used every single season, even the unfair ones, to prepare Joseph for what came next.

There's a verse in Lamentations that I love. It says, the Lord is good to those who wait for him, to the soul who seeks him. It is good that a man should hope and quietly wait for the salvation of the Lord.

Waiting is hard. But God is good to those who wait for him.

There's a story about a man named George Müller, who lived in England in the eighteen hundreds. He ran orphanages that cared for thousands of children over his lifetime, and he never asked anyone for money. He just prayed. And there's a well-known story that one morning, there was no food for the children's breakfast. The tables were set, the kids were sitting there, and there was nothing to eat. And Müller prayed and thanked God for the food they were about to receive.

And there was a knock at the door. It was a baker, who said he couldn't sleep the night before, and felt like he should bake bread for the orphanage. And then a milkman's cart broke down right outside, and he gave them his milk so it wouldn't spoil.

Now, I'm not saying God always provides in such dramatic ways, or always right on time by our standards. But Müller kept detailed records of answered prayers over many decades, and he said again and again that God had been faithful.

Okay, the third thing. Some practical ways to walk through this season.

The first one is, grieve the loss. It's okay to be sad, or angry, or scared. Losing a job is a real loss, and it's okay to feel it. Tell God how you feel.

The second one is, take care of your basics. Look into what help is available. Unemployment benefits, community resources, local food pantries. Many churches have benevolence funds for people going through hard times. There's no shame in accepting help. That's part of how God provides. In the early church, the believers shared what they had so that nobody among them was in need.

The third one is, make a simple plan. Look at your budget, and figure out what you need to cut for now. Make a list of jobs to apply for. Set a schedule for your days, so you don't just drift. Treat job hunting a little bit like a job. Get up at the same time, get dressed, and work on it for a set number of hours each day.

The fourth one is, reach out to people. A lot of jobs come through people we know. So let your friends, family, and church know you're looking. Reconnect with old coworkers. Ask people if they know of anything. It can feel humbling to ask, but most people really want to help.

The fifth one is, use the time well. If you can, learn a new skill. Take a free online course. Volunteer somewhere, which can also open doors. Spend more time with your family. Get some exercise. Read the Bible more. This season doesn't have to be wasted, even though it's hard.

The sixth one is, guard your heart and your mind. Job loss can lead to discouragement, and even depression. So watch for that. Stay connected to people. Keep a gratitude list, even a short one. And if the discouragement gets really heavy, or you're struggling to get out of bed, please talk to a doctor or counselor.

The seventh one is, keep praying. Pray for open doors. Pray for wisdom about which jobs to pursue. Pray for favor in interviews. And pray for peace while you wait. Philippians four says, my God will supply every need of yours according to his riches in glory in Christ Jesus.

I want to say something else too. Sometimes losing a job is God redirecting you. Maybe you've been in a job that was slowly crushing your spirit. Maybe there's something else he's been calling you toward, and you've been too comfortable to make a change. I'm not saying that's always the case. Sometimes a layoff is just a layoff. But it's worth asking God, is there something new you want me to see?

I think about a woman who was laid off after nineteen years at the same company. She said she was devastated. She'd given that company her best years. And for months, she couldn't find anything. She applied for dozens of jobs, and nothing came through.

During that time, she started volunteering at a local after-school program, just to have something to do. And she found she loved it. She loved working with the kids. And after a few months, the director asked if she'd ever thought about running a program like that. And she said, I never would've thought of it. But now she runs that program, and she said it's the most meaningful work she's ever done. She makes less money than she used to, but she said, I wake up every morning glad to go to work.

Not every story turns out that way, and I want to be honest about that. Sometimes the waiting is long, and the next job is just a job. But God is with you in the waiting. And he knows what you need.

I want to speak for a moment to the person who got fired, not laid off. Because that comes with its own kind of sting. Maybe it was fair, and you know you messed up. Maybe it wasn't fair at all, and someone had it out for you. Either way, there can be a lot of shame and anger wrapped up in it.

If you made mistakes, be honest with yourself and with God about them. Learn what you can. Ask for forgiveness where you need to. But don't let that one chapter become your whole story. Peter got, in a sense, fired from his calling when he denied Jesus. And Jesus rehired him on the beach.

And if it wasn't fair, I'm sorry. Bring that injustice to God. He sees it. Joseph was thrown into prison for something he didn't do, and God never forgot him. Proverbs says, in his heart a man plans his course, but the Lord directs his steps. Even when people make unfair choices about your life, God is still directing your steps.

One more thing. Watch how you talk about your old job and your old boss, especially in interviews and online. It's okay to be honest with close friends. But speaking with grace, even about people who treated you badly, protects your reputation and your heart. It shows the kind of person you are, and future employers notice that.

So here's what I'd like to leave you with. Your worth isn't your job. God knows exactly what you need, and he's with you in this season, just like he was with Joseph in every place he landed. Take practical steps, lean on your community, and keep seeking him first.

And here's one small step for today. Make a short list of three things you can do this week to move forward. Maybe reach out to one person, apply for one job, and spend some time in prayer. And then pray, Lord, you know what I need. I trust you to provide.

Before you go, I'd love to pray for you.

Lord, you know I've lost my job, and you know how scared and discouraged I feel. Thank you that my worth isn't my work, and that I'm still your child. Thank you that you know everything I need. Please provide for me and my family. Open the right doors, and close the wrong ones. Give me favor with the people I meet. Give me wisdom and energy for each day. And help me trust you, like Joseph did, in every season. Use this time for good in my life. In Jesus' name, amen.

You're not forgotten. Your Father knows what you need. Take one faithful step today, and leave the rest with him.
"""),
        sermon("when_youre_burned_out", "When You're Burned Out", "Rest · Matthew 11 · Mark 6", SceneKind.FOREST, """
Today's sermon is taken from Matthew, chapter eleven.

Have you ever been so tired that sleep doesn't fix it? You get eight hours, and you still wake up exhausted. You drag yourself through the day, and everything feels like too much. Emails pile up. Your patience is gone. Things that used to excite you now just feel like more weight. And somewhere in the back of your mind, there's this quiet voice saying, I can't keep doing this.

That's burnout. And a lot of people are living with it. Nurses, teachers, parents, pastors, people working two jobs, caregivers, small business owners, people in every kind of work. Many surveys in recent years have found that a large share of American workers say they feel burned out at least some of the time.

If you're running on fumes right now, I want to talk with you today. Not to give you another list of things to do. You've got enough of those. I just want to remind you of something Jesus said, and maybe help you find a little bit of rest.

In Matthew, chapter eleven, Jesus said this. Come to me, all you who labor and are heavily burdened, and I will give you rest. Take my yoke upon you, and learn from me, for I am gentle and lowly in heart, and you will find rest for your souls. For my yoke is easy, and my burden is light.

Come to me, all you who are weary. Not, come to me once you've got everything figured out. Not, come to me after you've finished your to-do list. Just, come. As you are. Tired, worn out, burdened. Come.

And notice how he describes himself. Gentle and lowly in heart. Of all the things Jesus could have said about himself, he chose those words. Gentle. Lowly. He's not a harsh boss demanding more. He's gentle with tired people.

So here's what I want to share with you today. First, why burnout happens. Second, how Jesus modeled rest. And third, some ways to start finding rest again.

Let's start with the first one. Why does burnout happen?

I think a big part of it is that we're trying to carry things we were never meant to carry. Or at least, not alone. We take on more and more, because we don't want to let anyone down. We say yes to everything. We feel like if we don't do it, nobody will. And slowly, the weight builds up until we collapse under it.

There's a story in Exodus about Moses that I think shows this really clearly. Moses was leading the people of Israel through the wilderness. And every day, from morning until evening, people would line up to bring him their problems and disputes. And Moses would sit there all day long, trying to judge every single case himself.

And his father-in-law, Jethro, came to visit. And he watched Moses do this all day. And he said to him, what you're doing isn't good. You'll surely wear yourself out, both you and these people who are with you, for the thing is too heavy for you. You aren't able to perform it yourself alone.

Then Jethro gave him some really practical advice. He said, pick capable people, and let them handle the smaller cases. Only bring the hardest cases to you. That way, the burden will be lighter, because they'll share it with you.

I love that God put that story in the Bible. Even Moses, one of the greatest leaders who ever lived, was burning himself out. And God used a wise father-in-law to help him see it.

Sometimes burnout happens because we're carrying too much alone. Sometimes it happens because we're doing work that drains us without any time to refill. Sometimes it's because we're in a really toxic environment. And sometimes, honestly, it's because we've started believing that our worth comes from how much we produce.

Okay, the second thing. How Jesus modeled rest.

Jesus had the most important job in the history of the world. He was saving humanity. And yet, over and over in the Gospels, we see him stepping away to rest.

In Mark six, the disciples came back from a busy mission trip, telling Jesus everything they'd done. And so many people were coming and going that they didn't even have time to eat. And Jesus said to them, come away into a deserted place, and rest a while.

Come away, and rest a while. Jesus invited his disciples to rest, right in the middle of a really busy ministry season. There were still people who needed help. There was still work to do. And Jesus still said, let's go rest.

And in Luke five, it says that crowds were coming to hear Jesus and be healed, and he would often slip away to lonely places and pray. Often. Not once in a while. Often.

And of course, God built rest into the rhythm of creation itself. After six days of creating, God rested on the seventh day. And he made the Sabbath, a day of rest, for his people. Jesus said the Sabbath was made for people, not people for the Sabbath. It's a gift. It's God saying, you need to stop. You're not a machine. Rest is holy.

And when Elijah collapsed in exhaustion under that broom tree, God didn't give him a pep talk. He gave him sleep and food. Rest is part of how God cares for us.

Okay, the third thing. How do you start finding rest again?

The first one is, come to Jesus honestly. Tell him how tired you are. Tell him what's too heavy. He said come to me, all who are weary. So come. Even if all you can pray is, Lord, I'm so tired. That's enough.

The second one is, look at what you're carrying. Take some time and actually list out everything you're responsible for. Then ask God, which of these are mine to carry, and which ones am I carrying that I shouldn't be? Sometimes there are things we need to let go of, or hand off to someone else, like Moses did.

The third one is, learn to say no. This is really hard for a lot of people, especially people who love helping. But every yes to one thing is a no to something else. And if you keep saying yes to everyone, you'll eventually have nothing left for the people who matter most, or for God, or for yourself. It's okay to say, I'd love to help, but I can't take that on right now.

The fourth one is, build in real rest. Not just collapsing on the couch scrolling your phone, which often leaves us more drained. Real rest. Time in nature. A walk. A nap. Time with people who fill you up. Reading something you love. Worship. Hobbies that bring you joy. Try to have at least one day a week that feels different from the others, a day where you stop working and do things that refresh your soul.

The fifth one is, take care of your body. Burnout isn't just mental. It's physical. So try to sleep. Move your body. Eat real food. Drink water. Take breaks during the day, even five minutes to breathe and stretch.

The sixth one is, reconnect with why. Sometimes burnout happens because we've lost touch with the purpose behind our work. So ask yourself, why did I start doing this? Who am I serving? Colossians three says, whatever you do, work heartily, as for the Lord, and not for men. When you remember you're working for God, and not just for a boss or a paycheck, it can bring back some meaning.

And the seventh one is, get help if you need it. Sometimes burnout is a sign that something really needs to change. A job. A schedule. A situation. Talk to someone you trust about it. And if burnout has turned into depression or anxiety that won't lift, please see a doctor or counselor. Burnout can affect your health in serious ways, and you deserve care.

I want to come back to Jesus's words about his yoke, because I think there's something there we miss. A yoke was a wooden bar that went across the necks of two oxen, so they could pull a load together. Usually, a farmer would pair a young ox with an older, stronger one. And the older ox would do most of the pulling, and set the pace, and the young ox would learn from it.

So when Jesus says, take my yoke upon you, and learn from me, he's inviting you to be yoked to him. To walk side by side with him. And he's the stronger one. He sets the pace, and he carries most of the load. That's why he says, my yoke is easy, and my burden is light. Not because there's no work to do, but because you're not doing it alone, and he's not driving you too hard.

There's a nurse I heard about who worked through the hardest years of the pandemic. She said she worked double shifts, watched so many people die, and came home every night completely empty. And one day she just sat in her car in the hospital parking lot and couldn't make herself go in. She said, I just sat there and cried, and prayed, God, I can't do this anymore.

She ended up talking to her manager and taking some time off. She saw a counselor. She started going on walks every morning and praying. And she said, I realized I'd been trying to carry every patient on my own shoulders. And God gently reminded me that they were his patients first. I was just there to help. And she said, that changed everything. She went back to work, but she worked differently. She learned to rest, to take breaks, to leave work at work, and to trust God with what she couldn't control.

I want to say something to the people who feel guilty about resting. Because I know you're out there. You sit down for ten minutes, and immediately you start thinking about everything you should be doing. You feel lazy. You feel like you're letting people down. Rest feels like something you have to earn, and you never quite earn it.

Here's something that's helped me. In the creation story in Genesis, God created people on the sixth day. Which means the very first full day Adam and Eve ever lived was the seventh day, the day of rest. Before they'd worked a single day, God invited them to rest with him. They didn't earn that rest. It was a gift, right from the start.

That's the order God built into the world. We don't work our way to rest. We start from rest. From being loved, being cared for, being enough in God's eyes. And then we go to work from that place, instead of working desperately to get there.

So when you rest, you're not being lazy. You're trusting God. You're saying, the world doesn't depend on me. God's holding it together, and he can handle it for an hour while I take a breath. That's actually an act of faith. Psalm one twenty-seven says, it is vain for you to rise up early, to stay up late, eating the bread of toil, for he gives sleep to his loved ones. He gives sleep to his loved ones. Rest is one of the ways God shows you he loves you.

So here's what I'd like to leave you with. If you're burned out, Jesus isn't disappointed in you. He's inviting you to come to him and rest. He's gentle and lowly in heart. He wants to take some of the weight off your shoulders, and walk beside you at a pace you can actually keep.

And here's one small step for today. Schedule one hour of real rest this week. Put it on your calendar like an appointment. And during that hour, do something that refreshes your soul. And before you start, pray, Jesus, I'm coming to you. Give me rest.

Before you go, I'd love to pray for you.

Lord, I'm so tired. You know everything I'm carrying, and how heavy it's become. Thank you that you invite the weary to come to you. I'm coming. Please give me rest for my soul. Show me what I need to let go of, and give me courage to say no when I need to. Help me rest the way Jesus rested. Restore my strength, my joy, and my sense of purpose. Yoke me to you, so we can carry this together, at your pace. In Jesus' name, amen.

You don't have to carry it all. Come to him, and rest a while. He's gentle with tired people.
"""),
        sermon("when_work_is_hard", "When Work Is Hard", "Work · Colossians 3 · Daniel 6", SceneKind.DAY, """
Today's sermon is taken from Colossians, chapter three.

Let's talk about work. Not the dream job you see in movies, where everybody loves what they do and the boss is your best friend. I mean real work. The kind where you have a boss who micromanages you, or ignores you, or takes credit for your ideas. The kind where your coworkers gossip, or slack off and leave you to pick up the pieces. The kind where you drive home some days thinking, why am I even doing this?

Most of us spend a huge part of our lives at work. Some estimates say the average person spends something like ninety thousand hours working over a lifetime. That's a lot of hours. And if work is hard, that's a lot of hard hours.

So if you're in a tough work situation right now, I want to talk with you today. Because God cares about your work. He cares about your Monday mornings, your difficult meetings, your frustrating boss, and your aching feet at the end of a long shift. Your work isn't separate from your faith. It's one of the main places you live it out.

There's a verse in Colossians three that I think changes the way we see work. Paul writes, whatever you do, work heartily, as for the Lord, and not for men, knowing that from the Lord you will receive the reward of the inheritance, for you serve the Lord Christ.

And here's the part that's really surprising. Paul was writing that to slaves. People who had no choice about their work, no rights, and often terrible masters. And he told them, even in that situation, you're ultimately working for the Lord. He sees your work. And he'll reward you.

Now, I want to be really clear. The Bible isn't saying slavery was okay. It wasn't, and many Christians through history fought to end it. But Paul was helping people in a terrible situation find dignity and meaning in it. And if he could say that to slaves, then surely it means something for us in our jobs too.

So here's what I want to share with you today. First, your work matters to God. Second, how to handle a hard boss or a hard workplace. And third, knowing when it might be time to make a change.

Let's start with the first one. Your work matters to God.

Before sin ever entered the world, God gave Adam work to do. He put him in the garden of Eden to tend it and keep it. Work isn't a punishment. It was part of God's good design from the beginning. Sin made work harder, with thorns and sweat and frustration. But work itself is good.

And Jesus himself was a worker. Before he started his public ministry, he spent years as a carpenter, or a builder. He worked with his hands. He probably had difficult customers. He probably got splinters. He knew what it was like to put in a hard day's work.

So whether you're a nurse, a teacher, a truck driver, a cashier, a stay-at-home parent, an accountant, a construction worker, or anything else, your work matters to God. You're reflecting him when you do your work well, when you serve people, when you create something, when you solve problems. Martin Luther supposedly said something like, the Christian shoemaker does his duty not by putting little crosses on the shoes, but by making good shoes.

Okay, the second thing. How do you handle a hard boss or a hard workplace?

Let's look at Daniel. Daniel was taken from his home in Jerusalem as a young man and brought to Babylon, which was a pagan empire. And he ended up working for the king. Actually several kings over the years. Some of them were pretty difficult people.

And the Bible says Daniel distinguished himself above the other leaders, because an excellent spirit was in him. He did his work so well that the king planned to set him over the whole kingdom.

And the other officials got jealous. So they tried to find something to accuse him of. But the Bible says they couldn't find any charge or fault, because he was faithful, and there wasn't any error or fault found in him.

So they came up with a plan. They got the king to make a law that for thirty days, nobody could pray to anyone except the king. And anyone who broke that law would be thrown into the lions' den. They knew Daniel prayed to God three times a day.

And Daniel, when he heard about the law, went home, opened his windows toward Jerusalem, and prayed, just like he always did. He didn't hide it. He didn't make a big show of it. He just kept being faithful.

And you probably know the rest. He got thrown into the lions' den, and God shut the lions' mouths, and Daniel came out without a scratch.

So what can we learn from Daniel about hard workplaces?

First, do excellent work. Daniel's work was so good that even his enemies couldn't find anything wrong with it. That's a powerful witness. When you work hard and do your job well, even in a frustrating place, people notice.

Second, be faithful, even when it costs you. Daniel didn't compromise his faith to keep his job. And sometimes we'll face situations at work where doing the right thing might cost us something. Being honest when others are cutting corners. Refusing to join in the gossip. Not lying to a customer. Those choices take courage. But God honors faithfulness.

Third, keep praying. Daniel's secret was his prayer life. Three times a day, he stopped and talked to God. When work is hard, we need that connection even more. Maybe for you that's praying in your car before you walk into work. Or taking a few minutes at lunch. Or whispering a prayer before a hard meeting.

Now, let's talk about the boss specifically. First Peter two says, servants, be in subjection to your masters with all respect, not only to the good and gentle, but also to the wicked. That's hard. It's easy to respect a good boss. It's a lot harder to respect a difficult one.

But respecting someone's position doesn't mean you have to agree with everything they do. It means you treat them with dignity, do your work well, and speak about them with honesty and grace. And it definitely doesn't mean you have to accept abuse, harassment, or being asked to do something wrong. If your boss is crossing those lines, it's right to report it, or get help, or leave if you need to.

There are some practical things that can help with a hard boss. Try to understand what they need, and what pressure they're under. Communicate clearly, and in writing if necessary. Pray for them. I know, that one's tough. But praying for a difficult boss can soften your heart, and sometimes theirs too. And try not to take everything personally. Sometimes a boss is short with you because they're overwhelmed, not because of anything you did.

And with difficult coworkers, the same principles apply. Be kind. Stay out of gossip. Don't keep score. Help where you can. Set boundaries where you need to. And be the person in the office who people can trust.

Okay, the third thing. When is it time to make a change?

Sometimes, God wants you to stay and be faithful in a hard place. Like Daniel. He might be shaping your character, or he might have you there to be a light for someone else.

But sometimes, it's okay to leave. If your job is destroying your health, or your marriage, or your relationship with God. If you're being abused or harassed. If you're being asked to do things that are wrong. If there's a better opportunity and you feel God leading you toward it. Leaving isn't always a failure of faith. Sometimes it's wisdom.

So how do you know? Pray about it, honestly. Talk to people you trust, like your spouse, a mentor, or a pastor. Look at the fruit in your life. Is this job making you more like Jesus, or less? And remember that you don't have to decide everything at once. You can start looking for something new while you keep doing excellent work where you are.

There's a woman I heard about who worked for a really harsh manager for years. He yelled, he criticized, he never said thank you. She said she dreaded going in every day. And she started praying for him every morning in her car before she went in. She said at first she prayed through gritted teeth. But over time, she started to see him differently. She noticed how stressed he was. She found out his wife was really sick. And one day, she left a card on his desk that said, I'm praying for you and your wife.

She said he came to her desk later that day, and for the first time, he looked her in the eye and said, thank you. That means more than you know. And she said, he didn't completely change. But something softened between us. And I changed a lot.

I want to say a word to people whose work feels small, or invisible. Maybe you clean offices at night. Maybe you stock shelves, or drive deliveries, or care for an elderly parent all day at home, and nobody ever thanks you. Maybe you feel like your work doesn't really matter in the big scheme of things.

Here's what I want you to know. God doesn't measure work the way the world does. Jesus said that even giving someone a cup of cold water in his name won't go unrewarded. A cup of water. That's how small a thing he notices.

There's an old story about a monk named Brother Lawrence, who lived in France in the sixteen hundreds. He worked in the kitchen of a monastery for many years, washing dishes, cooking, doing the most ordinary work you can imagine. And he wrote that he learned to practice the presence of God right there, among the pots and pans. He said the time of business didn't feel any different to him than the time of prayer. In the noise and clatter of his kitchen, with several people calling for different things at the same time, he felt as peaceful with God as if he were on his knees at church.

He even said he'd turn the little omelet in the pan for the love of God. People came from all over to talk with this humble kitchen worker, because his peace and his closeness with God were so obvious.

So whatever your work is, it can be holy. Not because it's impressive, but because you do it with him and for him. The sink, the cash register, the truck, the hospital floor, the kitchen table covered in homework. God is there too.

So here's what I'd like to leave you with. Your work matters to God. Whatever you do, do it as for the Lord. Do excellent work, stay faithful, keep praying, and treat people with grace, even the hard ones. And trust God to show you if and when it's time to move on.

And here's one small step for today. Before you start work tomorrow, take one minute and pray, Lord, I'm working for you today. Help me do excellent work, and help me be a light. And if there's a difficult person at work, pray for them by name.

Before you go, I'd love to pray for you.

Lord, you know my job, and you know how hard it is right now. Thank you that my work matters to you, and that you see what I do, even when nobody else notices. Help me work with excellence, like Daniel. Give me patience with difficult people, and courage to do what's right. Bless my boss and my coworkers. Give me wisdom about whether to stay or go. And help me be a light in my workplace. In Jesus' name, amen.

You're working for the Lord. He sees you, and he's with you, every shift, every meeting, every hard day.
"""),
        sermon("when_money_is_tight", "When Money Is Tight", "Debt and provision · Philippians 4 · 2 Kings 4", SceneKind.DAWN, """
Today's sermon is taken from Philippians, chapter four.

Money stress has a way of following you everywhere, doesn't it? You lie awake at night doing math in your head. You feel a little sick when you check your bank account. You dread opening the mail. You avoid answering calls from numbers you don't recognize, because you're pretty sure you know who it is. And when someone asks if you want to go out to dinner, you make up an excuse, because you just can't afford it right now.

If money is tight for you right now, you're far from alone. Year after year, surveys from groups like the American Psychological Association have found that money is one of the top sources of stress for adults in this country. Lots of people are living paycheck to paycheck. Lots of people are carrying credit card debt, medical bills, student loans. Lots of people are one car repair away from a crisis.

So if that's you, there's no shame in it. And I want to talk with you today, honestly, about money, and about God's care for you in the middle of financial pressure.

There's a story in second Kings, chapter four, about a widow who was in a really desperate financial situation. Her husband had died, and he'd left behind debts. And in those days, if you couldn't pay your debts, the creditor could take your children as slaves to work it off. And the creditor was coming to take her two sons.

So she went to the prophet Elisha, and she cried out for help. And Elisha asked her, what do you have in your house?

And she said, I have nothing in the house, except a little jar of oil.

And Elisha told her to go borrow empty jars from all her neighbors. Not just a few, he said. As many as you can. Then go inside, shut the door, and start pouring your little bit of oil into those jars.

So she did. She and her sons gathered jars from all over the neighborhood. And she started pouring. And the oil kept flowing. She filled one jar, then another, then another. Until she said, bring me another jar, and her son said, there isn't another one. And then the oil stopped.

And Elisha told her, go sell the oil, and pay your debt, and you and your sons can live on the rest.

So here's what I want to share with you today. First, God cares about your financial needs. Second, some biblical wisdom about money. And third, practical steps for when money is tight.

Let's start with the first one. God cares about your needs.

I love that this story is in the Bible. A widow with debts and creditors knocking on her door. That's such a real, everyday problem. And God cared about it. He didn't tell her that money doesn't matter, or that she should just be more spiritual. He met her right in her financial crisis.

And notice what Elisha asked her first. What do you have in your house? God often starts with what we already have. It might feel like nothing. Just a little jar of oil. But God can do a lot with a little, when we put it in his hands.

Jesus did the same thing when he fed five thousand people. He asked, what do you have? And they found a boy with five loaves and two fish. And Jesus took that little lunch, gave thanks, and fed thousands of people, with twelve baskets of leftovers.

Philippians four nineteen says, my God will supply every need of yours according to his riches in glory in Christ Jesus. Every need. That doesn't mean every want, or that you'll always be comfortable. But it does mean God sees your needs, and he's committed to taking care of you.

And I want to say something about shame. A lot of people feel embarrassed about money problems. They feel like it means they're irresponsible, or failures. And sometimes our choices have contributed, and it's good to be honest about that. But often, financial struggle comes from things outside our control. A job loss. A medical emergency. A divorce. Rising prices. Caring for family members. God doesn't look at you with shame. He looks at you with compassion.

Okay, the second thing. Some biblical wisdom about money.

The Bible actually talks about money a lot. Jesus talked about money and possessions more than almost any other topic. Because he knew how much power money can have over our hearts.

Here are a few principles I think really help.

First, contentment. Paul wrote in Philippians, I have learned in whatever state I am, to be content. I know how to be humbled, and I know how to abound. In everything and in all things I have learned the secret both to be filled and to be hungry, both to abound and to be in need. I can do all things through Christ, who strengthens me.

That famous verse, I can do all things through Christ, is actually about contentment with money. Whether he had a lot or a little, Paul learned to be content, because his strength came from Christ, not from his bank account.

Second, wisdom with debt. Proverbs twenty-two says, the borrower is servant to the lender. Debt can feel like a weight that controls your life. The Bible doesn't say all debt is sin. But it warns us that debt can make us like servants. So it's wise to avoid it where we can, and work to get out of it when we're in it.

Third, planning ahead. Proverbs talks about the ant, who stores up food in the summer for the winter. And it says the plans of the diligent lead to profit, but everyone who is hasty comes to poverty. Making a budget, saving a little when we can, and thinking ahead are all wise.

Fourth, generosity, even when it's hard. This one might sound strange when money is tight. But all through the Bible, God invites his people to be generous, and promises to take care of them. The widow who gave two small coins at the temple gave more than all the rich people, Jesus said, because she gave out of her poverty. Generosity breaks the grip money has on our hearts, and reminds us that God is our provider. You don't have to give a lot. Even a small gift, given with trust, matters to God.

Okay, the third thing. Practical steps for when money is tight.

The first step is, face it honestly. I know it's tempting to avoid looking at the numbers. But fear grows in the dark. So sit down, and write out everything. What comes in. What goes out. What you owe. It might be scary at first, but it's the first step toward a plan. And bring it to God. Lay it all out before him, just like that widow did with Elisha.

The second step is, make a simple budget. Tell your money where to go, instead of wondering where it went. There are lots of free tools and apps that can help. And if you're married, do this together. Money is one of the biggest sources of conflict in marriages, and working on it as a team can bring you closer.

The third step is, cut back where you can. Look for expenses you can reduce or eliminate for now. Subscriptions you don't use. Eating out. Things that seemed small but add up. It's not forever. It's a season.

The fourth step is, tackle debt one step at a time. A lot of people find it helpful to list their debts from smallest to largest, and pay off the smallest one first while making minimum payments on the rest. Then roll that payment into the next one. Those little wins can build momentum and hope. And if you're overwhelmed, a nonprofit credit counseling service can help you make a plan. Be careful of anyone promising quick fixes, though.

The fifth step is, ask for help. That widow didn't try to solve it alone. She went to Elisha. And she borrowed jars from her neighbors. God used her community. So don't be afraid to let people know you're struggling. Many churches have funds to help people in crisis. There are community resources, food pantries, and assistance programs. Accepting help is not a failure. It's part of how God takes care of his people.

The sixth step is, look for ways to increase income, if you can. Maybe there are extra hours available. Maybe you have a skill you could use on the side. Maybe there's something you could sell. Proverbs thirty-one describes a woman who was always looking for creative ways to provide for her family. Hard work and creativity are good gifts from God.

And the seventh step is, guard your heart. Money stress can make us anxious, irritable, and hopeless. So keep bringing it to God. Remind yourself of his promises. Keep a list of the ways he's provided in the past. And if the stress is affecting your mental health, please talk to someone.

I think about a young couple I heard about who had almost forty thousand dollars of debt. Credit cards, a car loan, medical bills from their son's birth. They said they were constantly fighting about money, and they felt like they'd never get out. And one night, they sat down at the kitchen table, prayed together, and made a plan. They cut their expenses way down. He picked up extra shifts. She started a small business from home. They paid off one debt at a time.

It took them almost four years. But they said, the day we paid off the last bill, we went out for ice cream and cried in the car. And they said, the best part wasn't being debt-free. It was how close we grew to each other and to God along the way. We learned to trust him every month.

I want to add one more thing that I think matters a lot when money is tight. Watch out for comparison. It's really hard to be content when you're scrolling through pictures of other people's vacations, new cars, and kitchen remodels. And a lot of financial stress actually comes from trying to keep up with what other people seem to have.

But you don't know their whole story. Some of those people are deep in debt behind the scenes. Some of them are just as stressed as you are. And even if they're doing great financially, their life isn't your life. Hebrews thirteen says, be free from the love of money, content with such things as you have, for he has said, I will in no way leave you, neither will I in any way forsake you.

Notice why we can be content. Not because we have enough stuff. Because he'll never leave us. Our security isn't really in our savings account. It's in him.

And there's one more story I love. When the people of Israel were wandering in the wilderness, God fed them every day with manna, this bread-like food that appeared on the ground every morning. And he told them, gather just enough for today. Don't store it up. And when some people tried to save extra, it spoiled overnight.

God was teaching them to trust him one day at a time. Jesus taught us to pray the same way. Give us this day our daily bread. Not this year's bread, or this month's. Today's. Sometimes, when money is tight, the best prayer you can pray is, Lord, give me what I need for today. And then watch him do it.

So here's what I'd like to leave you with. God sees your financial needs, and he cares. He can do a lot with a little. Bring it to him honestly, use the wisdom he gives, take practical steps, lean on your community, and trust him as your provider.

And here's one small step for today. Write down three ways God has provided for you in the past. Maybe a time a bill got paid unexpectedly, or someone helped you, or you somehow made it through a hard month. And then thank him for each one, and ask him to provide again.

Before you go, I'd love to pray for you.

Lord, you know my financial situation. You know the bills, the debts, and the fears that keep me up at night. Thank you that you see my needs, and that you care. Like you did for that widow, take what I have, even if it feels small, and multiply it. Give me wisdom to make good choices. Help me get out of debt. Provide for my family. Teach me contentment and generosity. And help me trust you as my provider, one day at a time. In Jesus' name, amen.

You're not alone in this. He knows what you need. Take one faithful step today, and trust him with tomorrow.
"""),
        sermon("when_you_have_plenty", "When You Have Plenty", "Wealth and contentment · 1 Timothy 6 · Luke 12", SceneKind.MEADOW, """
Today's sermon is taken from First Timothy, chapter six.

We usually talk about money when people don't have enough of it. And that makes sense, because that's such a real struggle. But today I want to talk to a different group of people. The ones who have plenty.

Maybe you've worked hard and done well. Maybe your business took off, or you got a big promotion, or you inherited some money. Maybe you're not rich by the world's standards, but honestly, you have more than you need. A nice house. Reliable cars. Retirement savings. The ability to go out to dinner without checking your bank account first.

And here's the thing. That's a good gift. The Bible doesn't say that having money is sinful. Abraham was wealthy. Job was wealthy. Joseph of Arimathea, who gave his own tomb for Jesus, was a rich man. Lydia, a businesswoman who sold expensive purple cloth, used her home to host one of the first churches in Europe. God gives some people the ability to make money, and that can be a real blessing.

But Jesus also warned about the dangers of wealth more than almost anything else. And I think if we're honest, those of us who have more than enough need to hear those warnings, maybe more than anyone.

So let's talk about it for a bit.

In first Timothy, chapter six, Paul writes this. But godliness with contentment is great gain. For we brought nothing into the world, and we certainly can't carry anything out. But having food and clothing, we will be content with that. But those who are determined to be rich fall into a temptation and a snare, and many foolish and harmful lusts, such as drown men in ruin and destruction. For the love of money is a root of all kinds of evil.

Notice that it doesn't say money is the root of all evil. People misquote that a lot. It says the love of money is a root of all kinds of evil. The problem isn't having money. It's when money starts to have you.

And then a little later, Paul gives specific instructions to wealthy believers. He says, charge those who are rich in this present world that they not be arrogant, nor have their hope set on the uncertainty of riches, but on the living God, who richly provides us with everything to enjoy. That they do good, that they be rich in good works, that they be ready to distribute, willing to share. Laying up in store for themselves a good foundation against the time to come, that they may lay hold of eternal life.

So here's what I want to share with you today. First, the hidden dangers of having plenty. Second, what God wants us to do with what he's given. And third, how to hold wealth with open hands.

Let's start with the first one. The hidden dangers.

Jesus told a story in Luke twelve about a rich man. His land produced a huge harvest, so much that he didn't have room to store it all. So he thought to himself, I know what I'll do. I'll tear down my barns and build bigger ones, and I'll store all my grain and goods there. And then I'll say to my soul, soul, you have many goods laid up for many years. Take your ease, eat, drink, be merry.

And God said to him, you foolish one, tonight your soul is required of you. The things which you have prepared, whose will they be?

And Jesus said, so is he who lays up treasure for himself, and is not rich toward God.

Now, notice that the man didn't do anything illegal. He didn't steal. He just had a great harvest, and planned for his future. What was wrong?

I think it was this. He only thought about himself. Listen to how many times he says I and my. My crops. My barns. My grain. My goods. My soul. He never once thought about God, or about anyone else who might need what he had. And he thought his wealth made him secure. But it couldn't protect him from death.

That's one of the hidden dangers of wealth. It can make us feel self-sufficient. Like we don't really need God. When you've got plenty in the bank, it's easy to stop praying, give us this day our daily bread, because you've already got bread for years.

Another danger is that wealth can make us blind to other people's needs. When you're comfortable, it's easy to forget what it feels like to struggle. And we can start to live in a bubble, surrounded by people just like us.

And another danger is that wealth can become our identity. We start to define ourselves by what we own, what we've achieved, what we can afford. And our joy starts to depend on keeping it, and getting more.

Jesus said in Matthew six, where your treasure is, there your heart will be also. Our hearts follow our money. Whatever we invest in, we start to care about.

And there's another story. A rich young man came to Jesus and asked, what must I do to inherit eternal life? And after they talked, Jesus looked at him and loved him. The Bible actually says that. Jesus loved him. And he said, go, sell whatever you have, and give to the poor, and you'll have treasure in heaven, and come, follow me.

And the man went away sad, because he had great possessions.

Jesus doesn't ask everyone to sell everything. But he saw that this man's possessions had a grip on his heart. And Jesus wanted his heart more than anything.

Okay, the second thing. What does God want us to do with what he's given?

Paul told Timothy to tell wealthy believers four things. Don't be arrogant. Don't put your hope in riches. Do good and be rich in good works. And be generous and willing to share.

I love that he also says God richly provides us with everything to enjoy. God isn't against enjoyment. It's okay to enjoy a good meal, a beautiful home, a vacation with your family. Those are gifts. But they're meant to be enjoyed with gratitude, and held loosely, and shared generously.

The Bible teaches that everything we have actually belongs to God. Psalm twenty-four says, the earth is the Lord's, and all its fullness. We're not owners. We're managers. Stewards. God has entrusted us with resources, and he wants us to use them well, for his purposes.

So what does that look like?

It looks like generosity. Not just giving leftovers, but giving first, giving joyfully, giving sacrificially. Second Corinthians nine says, God loves a cheerful giver.

There's a man named John Wesley, a preacher who lived in the seventeen hundreds. He had a famous principle about money. Earn all you can, save all you can, give all you can. And he lived it. As his income grew from his books and preaching, he kept his own living expenses about the same, and gave the rest away. It's been said that in some years he gave away the vast majority of his income. He said that if he died with more than a small amount of money in his possession, people could call him a robber.

Now, I'm not saying everyone has to live exactly like that. But I love the idea of capping your lifestyle, and letting your generosity grow as your income grows.

It also looks like using your resources to bless people. Opening your home for hospitality. Helping a family member through a hard time. Supporting a missionary. Paying for a single mom's groceries. Funding a scholarship. Investing in your community. There are so many ways.

Okay, the third thing. How do you hold wealth with open hands?

The first one is, practice gratitude. Thank God regularly for what he's given you. Remember that it all comes from him. Deuteronomy eight warns God's people that when they become prosperous, they shouldn't say, my power and the might of my hand has gotten me this wealth. But remember the Lord your God, for it is he who gives you power to get wealth.

The second one is, give regularly and intentionally. Decide ahead of time how much you'll give, and make it a priority. A lot of people start with giving a tenth, which is the biblical tithe, and then grow from there. Make giving one of the first things you do with your money, not the last.

The third one is, stay connected to people who are struggling. Volunteer. Serve. Get to know people whose lives look different from yours. Let your heart be broken by what breaks God's heart.

The fourth one is, ask hard questions. Where is my security really? Could I be just as content with less? Is my money serving God, or am I serving my money? Am I teaching my kids to be generous, or entitled?

And the fifth one is, remember eternity. Jesus said, don't lay up treasures for yourselves on the earth, where moth and rust consume, and where thieves break through and steal. But lay up for yourselves treasures in heaven. Everything we own here is temporary. But what we invest in God's kingdom lasts forever.

I think about a businessman I heard about who built a really successful company. He said for years, he thought the goal was just to make as much money as possible. And then a friend asked him, how much is enough? And he said, I'd never thought about it. So he and his wife sat down and decided on a number. An amount they'd live on, and everything above that, they'd give away. And he said, it was the most freeing decision we ever made. Now every year when the business does well, we get excited, not because we get richer, but because we get to give more.

I want to mention one more person in the Bible, because his story shows what happens when wealth meets Jesus. His name was Zacchaeus. He was a chief tax collector in Jericho, and he was rich. And in that culture, tax collectors were known for cheating people, taking more than they were supposed to, and keeping the extra for themselves. So Zacchaeus probably got a lot of his money by taking it from others.

When Jesus came through Jericho, Zacchaeus wanted to see him. But he was short, and the crowd was in the way. So he ran ahead and climbed a sycamore tree. And when Jesus got to that spot, he looked up and said, Zacchaeus, hurry and come down, for today I must stay at your house.

Everybody grumbled. He's going to be the guest of a sinner. But Zacchaeus came down and welcomed him joyfully. And somewhere in that visit, his heart changed. He stood up and said, Lord, half of my goods I give to the poor. If I have taken anything from anyone wrongfully, I restore four times as much.

Nobody told him to do that. Jesus didn't give him a lecture about money. He just came to his house. And when Zacchaeus met Jesus, his grip on his money just let go. He became generous almost overnight.

And Jesus said, today, salvation has come to this house. I love that. When salvation came, generosity came with it. That's often how it works. The closer we get to Jesus, the looser our grip on our stuff becomes, because we've found a treasure that's worth so much more.

So here's what I'd like to leave you with. If you have plenty, that's a gift from God. Enjoy it with gratitude. But don't let it have your heart. Be rich toward God. Be generous. Use what he's given you to bless others. And keep your hope in him, not in your bank account.

And here's one small step for today. Ask God, what's one way I can use what you've given me to bless someone this week? And then do it. Maybe it's a gift, an anonymous act of kindness, or an invitation to dinner. Something that costs you a little, and blesses someone else a lot.

Before you go, I'd love to pray for you.

Lord, thank you for everything you've given me. I know it all comes from you. Forgive me for the times I've trusted my money more than you, or been blind to people in need. Keep my heart from loving wealth. Help me be rich in good works, generous, and ready to share. Teach me to hold what I have with open hands. And let my treasure be in heaven, so my heart will be there too. In Jesus' name, amen.

You're blessed to be a blessing. Go and be generous today. It's one of the most joyful things you'll ever do.
"""),
        sermon("when_you_have_almost_nothing", "When You Have Almost Nothing", "Poverty and dignity · Luke 4 · Psalm 113", SceneKind.DUSK, """
Today's sermon is taken from Luke, chapter four.

There's a kind of tired that comes from never having enough. It's not just about money. It's about always calculating. Always choosing between the electric bill and groceries. Always counting coins at the checkout and putting things back. Always wondering if the car will start, or if you'll make rent this month, or what you'll do if one of the kids gets sick.

And there's a quiet shame that can come with it too. The looks you get when you pay with food assistance. The way people sometimes talk about poor people like they're lazy or irresponsible. The feeling of being invisible, or looked down on.

If that's your life right now, I want to talk with you today. Not as someone who has all the answers. Just as someone who wants you to know how God sees you. Because I think it might be really different from how the world sees you.

When Jesus started his public ministry, he went to the synagogue in his hometown of Nazareth. And they handed him the scroll of the prophet Isaiah. And he unrolled it, and found the place where it was written, the Spirit of the Lord is on me, because he has anointed me to preach good news to the poor. He has sent me to heal the brokenhearted, to proclaim release to the captives, recovering of sight to the blind, to deliver those who are crushed.

And then he rolled up the scroll, handed it back, and sat down. And everybody was staring at him. And he said, today, this Scripture has been fulfilled in your hearing.

Good news to the poor. That was the very first thing Jesus said his mission was about. Not good news to the rich, or the successful, or the people who have it all together. Good news to the poor.

So here's what I want to share with you today. First, how God sees people who are poor. Second, how God provides, often in unexpected ways. And third, some encouragement for the road you're walking.

Let's start with the first one. How does God see you?

All through the Bible, God shows a special care for poor people. Psalm one thirteen says, who is like the Lord our God, who has his seat on high, who stoops down to see in heaven and in the earth? He raises up the poor out of the dust. Lifts up the needy from the ash heap, that he may set him with princes.

Think about that picture. God stoops down. The God of the universe bends low to lift someone up out of the dust and seat them with princes. That's how he sees you. Not as less than. As someone he wants to lift up and honor.

And Jesus himself was born into poverty. When Mary and Joseph brought him to the temple as a baby, they offered two birds as a sacrifice. That was the offering the law allowed for families who couldn't afford a lamb. So Jesus grew up in a poor family. He was born in a stable, and laid in a feeding trough. As an adult, he said, the foxes have holes, and the birds have nests, but the Son of Man has nowhere to lay his head.

So Jesus knows what it's like to have very little. He's not looking down at you from a mansion. He's walked in your shoes.

And James, the brother of Jesus, wrote some really strong words to the church about how they treated poor people. He said, if a man with a gold ring and fine clothing comes into your meeting, and a poor man in filthy clothing also comes in, and you pay special attention to the rich man and say, sit here in a good place, and you tell the poor man, stand there, haven't you shown partiality? And then he said, listen, my beloved brothers. Didn't God choose those who are poor in this world to be rich in faith, and heirs of the kingdom?

Rich in faith. Some of the most faithful people I've ever met had very little money. They'd learned to depend on God in ways that people with plenty often never do.

So please hear this. Your value has nothing to do with your bank account. You're not a burden. You're not less important. You're a child of God, deeply loved, and worthy of dignity and respect.

And I also want to say that poverty isn't always caused by bad choices. Sometimes it is, and God's grace covers that too. But often it comes from things completely out of a person's control. Being born into it. A medical crisis. A disability. Losing a job. A divorce. Discrimination. Living somewhere without good jobs. The Bible never treats poor people as automatically guilty. It treats them as people God cares about deeply.

Okay, the second thing. How does God provide?

Let me tell you about a widow in first Kings seventeen. There was a terrible drought and famine in the land. And God told the prophet Elijah to go to a town called Zarephath, where a widow would feed him.

And when Elijah got there, he found the widow gathering sticks at the town gate. And he asked her for some water, and a little bread.

And she said, as the Lord your God lives, I don't have any bread. Just a handful of flour in a jar, and a little oil in a jug. I'm gathering a couple of sticks so I can go home and make a last meal for me and my son, so we can eat it, and die.

That's how desperate she was. She was preparing her last meal.

And Elijah said, don't be afraid. Go and do as you said, but make me a little cake first, and bring it to me, and then make some for yourself and your son. For the Lord says, the jar of flour won't run out, and the jug of oil won't fail, until the day the Lord sends rain on the earth.

And she did it. And the Bible says, she, and he, and her household ate many days. The jar of flour didn't run out, and the jug of oil didn't fail.

Notice that God didn't give her a warehouse full of flour. He gave her enough for each day. Every morning, there was just enough. Day after day after day. That's often how God provides. Not all at once, but faithfully, one day at a time.

And God often provides through people. He sent Elijah to the widow, and in a way, he also sent the widow to Elijah. All through the Bible, God commanded his people to take care of the poor. To leave the edges of their fields unharvested so the poor could gather food. To lend without charging interest. To open their hands wide to their brothers in need.

So when someone helps you, a food pantry, a church, a neighbor, a friend, that's not charity in a shameful sense. That's God's people doing exactly what God told them to do. That's God's provision coming through his family. You don't have to feel ashamed to receive it.

Okay, the third thing. Some encouragement for the road.

First, keep bringing your needs to God. Jesus taught us to pray, give us this day our daily bread. He wants you to ask. Tell him exactly what you need. Rent. Food. A job. A car. Medicine. He's not bothered by your requests.

Second, don't be afraid to ask for help. Look into the resources in your community. Food banks, assistance programs, churches with benevolence funds, nonprofits that help with utilities or rent. You can call two one one in most parts of the United States to get connected to local help. Asking for help is wise, not weak.

Third, hold on to your dignity. Don't let anyone make you feel like you're worth less because you have less. You're made in God's image. You carry his likeness. That's true no matter what your income is.

Fourth, look for small joys. Poverty can make life feel really heavy. But God still gives good gifts in the middle of it. A sunrise. A laugh with your kids. A meal shared with friends. A good song. Notice them, and thank God for them. Gratitude doesn't erase hardship, but it can help you see God's fingerprints in your life.

Fifth, know that your faith matters. The poor widow who put two small coins into the temple offering got more praise from Jesus than all the rich people who gave big gifts. He said, she gave more than all of them, because she gave out of her poverty, everything she had to live on. God sees your faithfulness, even when it seems small. Your prayers, your kindness, your trust. It all matters to him.

And sixth, remember that this isn't the end of the story. In God's kingdom, the last will be first. Jesus said, blessed are you who are poor, for God's kingdom is yours. One day, there will be no more hunger, no more poverty, no more counting coins. Revelation says they'll never be hungry or thirsty again. God's going to set everything right.

I think about a woman I heard about who raised four kids on her own, working two jobs, and still barely making ends meet. She said there were nights she'd go to bed hungry so her kids could eat. And she said, I used to feel so ashamed. But one day at church, an older woman pulled me aside and said, honey, I see you. I see how hard you work and how much you love those babies. You're one of the strongest people I know.

She said that one sentence changed something in her. And that older woman started dropping off groceries every week, and helping with the kids so she could rest. And she said, God provided for us that year through that woman. And now, years later, she's doing the same thing for other struggling moms.

I want to share one more story from the Bible, because it shows how God brings dignity to poor people in a really beautiful way. Remember Ruth? When she and her mother-in-law Naomi came back to Israel, they had nothing. So Ruth went out to the fields during the harvest to glean. That means she walked behind the workers, picking up the leftover grain they'd dropped. It was hard, hot, humbling work. It was what the poorest people did to survive.

And she ended up in the field of a man named Boaz. And when Boaz noticed her, he did something really kind. He told his workers, let her glean even among the sheaves, and don't embarrass her. And pull out some stalks from the bundles on purpose and leave them for her to pick up.

Did you catch that? He made sure she got extra, but he did it in a way that protected her dignity. He didn't make her feel like a charity case. He let her keep working, and quietly made sure she had more than enough. And he invited her to eat with his workers at mealtime, and he handed her roasted grain himself, so much that she had leftovers to take home.

I think that's a picture of how God treats people in need. He doesn't humiliate you. He makes room for you at the table. He quietly leaves extra in your path. And he protects your dignity, even while he's providing for you.

And if you're someone who has enough, and you're listening to this, maybe the question is, how can I be a Boaz for someone? How can I help in a way that honors people, instead of shaming them?

So here's what I'd like to leave you with. God sees you. He stoops down to lift you up. Jesus came with good news for the poor, and he knows what it's like to have very little. He'll provide for you, often one day at a time, often through his people. Hold on to your dignity, ask for what you need, and remember that you're rich in ways that money can't measure.

And here's one small step for today. Tell God one specific need you have. Then, if you can, reach out to one resource for help. A church, a food bank, or two one one. And thank God for one small joy he's given you today.

Before you go, I'd love to pray for you.

Lord, you know how little I have, and how hard it's been. Thank you that you see me, and that you stoop down to lift up the poor. Thank you that Jesus knows what it's like to have nothing. Please provide what I need today, and tomorrow, and the next day. Send help through your people. Give me dignity when others look down on me. Fill me with your peace and hope. And make me rich in faith. In Jesus' name, amen.

You're seen, you're valued, and you're not forgotten. He's providing, one day at a time.
"""),
        sermon("the_joy_of_giving", "The Joy of Giving", "Generosity · 2 Corinthians 9 · Acts 20", SceneKind.DAY, """
Today's sermon is taken from Second Corinthians, chapter nine.

There's a strange thing that happens when you give something away. You'd think it would leave you with less. And technically, it does. Your bank account is a little lighter. Your schedule is a little fuller. But somehow, your heart ends up feeling fuller too.

Have you ever experienced that? Maybe you paid for someone's coffee in line behind you, and you couldn't stop smiling the rest of the day. Maybe you helped a neighbor move, and you went home tired but happy. Maybe you gave money to someone who really needed it, and you felt this deep sense of joy you couldn't quite explain.

That's not an accident. That's how God made us. And today I want to talk with you about generosity, not as a duty or an obligation, but as one of the most joyful things you'll ever do.

Jesus said something that Paul quoted in Acts twenty. He said, it is more blessed to give than to receive. Now, think about how countercultural that is. Our whole world runs on the idea that getting is what makes you happy. Get more stuff. Get a bigger house. Get the latest phone. But Jesus said, actually, the real blessing is in giving.

And Paul wrote in second Corinthians nine, let each man give according as he has determined in his heart, not grudgingly, or under compulsion, for God loves a cheerful giver.

That word cheerful in the original Greek is actually where we get our word hilarious. God loves a hilarious giver. Someone who gives with so much joy, it's almost like they're laughing.

So here's what I want to share with you today. First, why generosity matters to God. Second, what generosity actually looks like. And third, how to start growing in generosity, whatever your situation.

Let's start with the first one. Why does generosity matter so much to God?

The simplest answer is, because God is generous. The most famous verse in the Bible, John three sixteen, is about giving. For God so loved the world that he gave his one and only Son. God is a giver. From the very beginning, he's been giving. He gave us life. He gave us this beautiful world. He gives us breath every moment. And he gave us his Son, the greatest gift of all.

So when we give, we're reflecting God. We're showing what he's like. We were made in the image of a generous God, and we're most fully ourselves when we're generous too.

Generosity also matters because it breaks the power money has over our hearts. Jesus said you can't serve both God and money. Money wants to be our master. It wants us to trust it, love it, chase it, and hold on to it tightly. And one of the best ways to break that grip is to give it away. Every time you give, you're saying, money, you're not my god. I trust the Lord, not you.

And generosity matters because it meets real needs. All around us, there are people who are hungry, lonely, sick, grieving, struggling. And God's plan for meeting those needs is mostly his people. When we give, we become God's hands and feet in the world.

Okay, the second thing. What does generosity actually look like?

A lot of people think generosity is just about money. And money is a big part of it. But it's bigger than that.

Generosity with money. The Bible talks about giving a tenth, which is called a tithe, and also about giving freely beyond that. In the early church, believers sold possessions and shared everything so that nobody among them was in need. Paul collected money from churches all over to help poor believers in Jerusalem.

Generosity with time. This one might be even harder for some of us than money. Time is precious. But some of the most generous people I know give their time. They visit the sick. They mentor kids. They volunteer at shelters. They sit with grieving friends.

Generosity with hospitality. Opening your home. Inviting people over for dinner. Making room at your table for the lonely, the new person, the one who doesn't have anywhere to go for the holidays. Romans twelve says, practice hospitality.

Generosity with words. Encouragement. Telling people what you appreciate about them. Speaking life into someone who's discouraged. Proverbs says, pleasant words are a honeycomb, sweet to the soul, and health to the bones.

Generosity with forgiveness. Giving people grace when they don't deserve it. That's one of the most generous things we can ever do, because it's exactly what God did for us.

There's a story in Mark twelve that I love. Jesus was sitting near the temple treasury, watching people put their offerings in. And lots of rich people came by and put in big amounts. Then a poor widow came, and she put in two small copper coins, worth less than a penny.

And Jesus called his disciples over and said, most certainly I tell you, this poor widow gave more than all those who are giving into the treasury. For they all gave out of their abundance, but she, out of her poverty, gave all that she had to live on.

So generosity isn't really measured by the amount. It's measured by the heart, and by the sacrifice. Two coins from someone who has almost nothing can be more generous than a million dollars from someone who'll never miss it.

There's a well-known story about a man named R. G. LeTourneau, who invented and manufactured heavy earthmoving equipment in the twentieth century. He became very wealthy. And as his business grew, he started giving more and more, until eventually he was giving around ninety percent of his income to God's work, and living on the other ten. He used to say something like, I shovel out the money, and God shovels it back, and God has a bigger shovel.

Now, I don't think the point is that if you give, you'll get rich. That's not a promise the Bible makes. But I love the joy and freedom in his attitude. He wasn't giving grudgingly. He was having fun with it.

Okay, the third thing. How do you start growing in generosity?

The first step is, start where you are. You don't have to give ninety percent. You don't have to sell everything. Just start somewhere. If you've never given regularly, maybe start with a small amount each month. If you already give, maybe grow it a little. Paul said, let each man give according as he has determined in his heart. Decide what's right for you, and start.

The second step is, give first. A lot of us give whatever's left over at the end of the month, and often there isn't much. But Proverbs three says, honor the Lord with your substance, with the first fruits of all your increase. When you give first, it becomes a priority, not an afterthought.

The third step is, look for needs around you. Ask God to open your eyes. You'll start noticing them everywhere. The coworker going through a hard time. The family at church with a sick child. The elderly neighbor who needs help with yard work. The single mom who could use a night off. Ask God, who can I bless today?

The fourth step is, give in secret sometimes. Jesus said, when you give, don't let your left hand know what your right hand is doing, so that your giving may be in secret, and your Father who sees in secret will reward you. There's something special about giving anonymously. No credit, no recognition. Just between you and God.

The fifth step is, involve your family. If you have kids, let them see you give. Let them help decide where to give. Let them experience the joy of it. Generosity is contagious, and kids learn it best by watching.

The sixth step is, trust God with the outcome. Sometimes giving feels scary, especially if money is tight. But Paul wrote in second Corinthians nine, God is able to make all grace abound to you, that you, always having all sufficiency in everything, may abound to every good work. He's the one who provides. We're just passing it along.

And the seventh step is, notice the joy. Pay attention to how it feels when you give. Let yourself enjoy it. That joy is a gift from God, and it's one of his ways of drawing you deeper into his generous heart.

I think about a family I heard about who decided one Christmas to skip most of their own gifts, and instead, use that money to help a family in their neighborhood who'd lost their dad that year. They bought groceries, paid a few bills, and got presents for the kids. And they delivered it all anonymously, leaving it on the porch, ringing the doorbell, and running back to their car.

The mom said her own kids were laughing so hard in the car, watching from down the street as the family opened the door and found everything. And she said, that was the best Christmas we ever had. My kids still talk about it. And they asked if we could do it again the next year. And we have, every year since.

I want to tell you about one of the most generous moments in the Bible, because it happened at a really unexpected time. It's in second Corinthians, chapter eight. Paul was collecting money to help the believers in Jerusalem, who were going through a famine and a lot of hardship. And he wrote about the churches in Macedonia, a region in northern Greece.

And here's what he said about them. In a severe ordeal of affliction, their abundant joy and their extreme poverty overflowed in a wealth of generosity. For I testify that they gave according to their means, and beyond their means, of their own accord, begging us with much urgency for the favor of taking part in the relief of the saints.

Read that again slowly. They were in severe affliction. They were in extreme poverty. And yet, they were begging Paul for the chance to give. Begging. They saw giving as a privilege, not a burden. And their joy overflowed into generosity, even when they had very little.

And then Paul tells us their secret. He says, they first gave themselves to the Lord. That's where it started. They didn't start by giving money. They started by giving themselves to God. And once their whole hearts belonged to him, giving their money was the natural next step.

I think that's the real key to generosity. It's not about guilt, or rules, or pressure. It starts with giving your heart to God. When you realize everything you have is his anyway, and when you've experienced how generous he's been to you, generosity starts to flow out of you almost naturally.

And Paul pointed them to Jesus. He said, you know the grace of our Lord Jesus Christ, that though he was rich, yet for your sakes he became poor, that you through his poverty might become rich. That's the ultimate gift. Jesus gave up the riches of heaven to come to earth, to make us rich in ways money never could. Every time we give, we're echoing what he did for us.

So here's what I'd like to leave you with. God is a generous God, and he made you to be generous too. It's more blessed to give than to receive. Not because you lose something, but because you gain something so much better. Joy. Freedom. A heart that looks more like his.

And here's one small step for today. Do one generous thing for someone, without being asked, and if you can, without anyone knowing. Pay for someone's meal. Send an encouraging note. Give to someone in need. And then notice the joy.

Before you go, I'd love to pray for you.

Lord, thank you for your incredible generosity to me. Thank you for every breath, every blessing, and most of all, for Jesus. Make me more like you. Loosen the grip money and possessions have on my heart. Open my eyes to the needs around me. Make me a cheerful giver, with my money, my time, my home, my words, and my forgiveness. And fill me with the joy that comes from giving. In Jesus' name, amen.

Go and give something away today. You might be surprised how much it gives back to you.
"""),
        sermon("when_waiting_feels_endless", "When Waiting Feels Endless", "Patience · Psalm 27 · Genesis 21", SceneKind.DAWN, """
Today's sermon is taken from Psalm twenty-seven.

Nobody likes waiting. We get impatient in traffic. We sigh when the line at the grocery store doesn't move. We refresh our email over and over, waiting for a reply. And those are just the small waits.

But then there are the big waits. The ones that go on for months or years. Waiting for a diagnosis. Waiting for a job offer. Waiting for a prodigal child to come home. Waiting to get pregnant. Waiting for the right person to marry. Waiting for a marriage to heal. Waiting for depression to lift. Waiting for a prayer to be answered that you've been praying for so long, you've almost forgotten when you started.

If you're in a season of waiting right now, I want to talk with you today. Because waiting is one of the hardest parts of faith. And yet, it's also one of the places where God does some of his deepest work.

There's a verse at the end of Psalm twenty-seven that I want you to hold on to. Wait for the Lord. Be strong, and let your heart take courage. Yes, wait for the Lord.

Notice it says wait twice. Wait for the Lord. And then, just in case you missed it, yes, wait for the Lord. Like David knew we'd need to hear it more than once. Because waiting is hard, and we forget.

And notice what's in the middle. Be strong, and let your heart take courage. Waiting takes courage. It's not passive. It's not just sitting around doing nothing. It takes strength to keep trusting when you can't see anything happening.

So here's what I want to share with you today. First, the Bible is full of people who waited a long time. Second, what God is doing while we wait. And third, how to wait well.

Let's start with the first one.

Abraham and Sarah waited for a child for about twenty-five years after God first promised them one. Twenty-five years. Abraham was seventy-five when God made the promise, and a hundred when Isaac was born. Sarah was ninety. Twenty-five years of waking up every morning and wondering, is today the day? And watching month after month go by with no baby.

And they didn't always wait well. At one point, they got so impatient that they tried to make it happen on their own, through Sarah's servant Hagar. And that caused a lot of pain for everyone. But God was still faithful. And when Isaac was finally born, Sarah said, God has made me laugh. Everyone who hears will laugh with me.

Joseph waited. He was seventeen when his brothers sold him into slavery, and thirty when he finally stood before Pharaoh. Thirteen years of slavery and prison, before God raised him up.

David was anointed king as a young man, probably a teenager. And then he waited years and years, running for his life from King Saul, hiding in caves, before he actually became king.

The people of Israel waited four hundred years in Egypt before God sent Moses to deliver them. And then they waited centuries more for the Messiah. Generation after generation, waiting for God to keep his promise.

And there's a man in Luke two named Simeon. The Bible says he was righteous and devout, waiting for the consolation of Israel. And God had promised him that he wouldn't die until he'd seen the Messiah. And so he waited. We don't know how long, but it seems like he was an old man. And one day, Mary and Joseph brought baby Jesus to the temple. And Simeon took him in his arms and said, now you are releasing your servant, Master, according to your word, in peace. For my eyes have seen your salvation.

Can you imagine that moment? All those years of waiting, and then, finally, holding the promise in his arms.

So if you're waiting, you're in good company. Some of the most faithful people in history spent long seasons waiting on God.

Okay, the second thing. What is God doing while we wait?

I think this is really important. Because when we're waiting, it often feels like nothing is happening. Like God has forgotten us, or put us on hold. But that's almost never true. God is often doing his most important work in the waiting.

He's working in us. Waiting builds things in us that nothing else can. Patience. Trust. Humility. Dependence on God. James one says, count it all joy when you fall into various temptations, knowing that the testing of your faith produces endurance. Let endurance have its perfect work, that you may be perfect and complete, lacking in nothing. The waiting is shaping you.

He's working behind the scenes. While Joseph was in prison, God was setting things up. He was arranging for Pharaoh to have dreams. He was putting the cupbearer in that prison cell with Joseph, so that years later, the cupbearer would remember him. Joseph couldn't see any of that. He just saw prison walls. But God was moving pieces into place.

He's working on timing. God's timing is often different from ours. We want things now. But God sees the whole picture. Second Peter three says, one day is with the Lord as a thousand years, and a thousand years as one day. The Lord is not slow concerning his promise, as some count slowness. He's not late. He's just working on a different timeline than we are.

There's an old saying, God's delays are not God's denials. Sometimes the answer isn't no. It's not yet.

And sometimes, he's working on a different answer. Sometimes we wait for one thing, and God gives us something different. Something we didn't expect, but that turns out to be exactly what we needed. That can be hard. But Isaiah fifty-five says, my thoughts are not your thoughts, and your ways are not my ways. For as the heavens are higher than the earth, so are my ways higher than your ways.

Okay, the third thing. How do you wait well?

The first one is, keep bringing it to God. Don't stop praying, even if it feels like nothing's happening. Jesus told a story about a widow who kept going to an unjust judge, asking for justice, over and over, until he finally gave it to her. And Jesus said he told that story so that people would always pray, and not give up. So keep praying. Keep asking.

The second one is, be honest about how hard it is. The psalms are full of people saying, how long, O Lord? How long will you forget me? It's okay to tell God the waiting is hard. It's okay to cry about it. He'd rather have your honest frustration than your fake patience.

The third one is, remember what God has done before. When the waiting gets long, look back. Write down the times God came through in your life. The prayers he's answered. The ways he's provided. The times he showed up just when you needed him. Remembering his faithfulness in the past helps you trust him for the future.

The fourth one is, don't try to force it. Remember Abraham and Sarah with Hagar? When we get impatient, it's tempting to take matters into our own hands, and make something happen on our timeline. But that often leads to more pain. There's a difference between taking wise steps and trying to force God's hand.

The fifth one is, live fully in the meantime. Don't put your whole life on hold. While you're waiting, there are still people to love, work to do, and joy to find. Jeremiah told the exiles in Babylon, who were waiting to go home, build houses, plant gardens, get married, have kids, seek the peace of the city where you are. Don't just wait. Live.

The sixth one is, wait with others. Waiting alone is so much harder. Share what you're waiting for with a few trusted friends. Let them pray with you. Let them check in on you. And maybe you can encourage someone else who's waiting too.

And the seventh one is, keep your eyes on him, not just the answer. Sometimes we get so focused on what we're waiting for that we forget who we're waiting on. The psalm says, wait for the Lord. Not just wait for the job, or the healing, or the baby. Wait for him. Because he's the best part of the answer anyway.

There's a woman I heard about who waited eleven years for her husband to come to faith. She prayed for him every single day. Some days with hope, some days just out of habit, some days with tears. And she said there were times she wanted to give up. And then one Sunday, out of nowhere, he said, I think I'll come to church with you today. And a few months later, he gave his life to Jesus. And she said, I used to think those eleven years were wasted. Now I see that God was working on both of us that whole time.

I want to share one more picture of waiting from the Bible that I think is really comforting. It's from Isaiah forty, the same chapter that talks about God giving strength to the weary. It says, those who wait for the Lord will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint.

Have you ever watched an eagle fly? Eagles don't flap their wings all the time like smaller birds do. They wait for the wind. They find the rising currents of warm air, called thermals, and they spread their wings and let those currents carry them higher and higher. They can soar for long stretches with hardly a flap of their wings.

That's what waiting on God can look like. Not frantically flapping, trying to make everything happen by our own strength. But spreading our wings and letting him lift us. Trusting that his strength will carry us when ours runs out.

And notice the order in that verse. First, they mount up like eagles. Then they run and don't get weary. And then they walk and don't faint. I used to think that order was backwards. Shouldn't walking come first, then running, then flying? But I've come to think it's exactly right for real life.

Some days, waiting feels like soaring. You feel God close, and you're full of faith. Other days it feels like running, just pushing through. But a lot of days, honestly, waiting just feels like walking. One foot in front of the other. Nothing dramatic. Just showing up, and not giving up. And God promises strength for those days too. Walking and not fainting might be the most faithful thing you ever do.

There's one more thing I want to say about Simeon. The Bible says the Holy Spirit was on him, and the Spirit led him into the temple on the very day Mary and Joseph brought Jesus. He didn't miss it. All those years of waiting, and God made sure he was in exactly the right place at exactly the right time. God knows how to bring the promise and the person together. You won't miss what he has for you.

So here's what I'd like to leave you with. If you're waiting, you're not forgotten. God is working, in you and behind the scenes, even when you can't see it. Wait for the Lord. Be strong. Let your heart take courage. And keep trusting him, one day at a time.

And here's one small step for today. Write down what you're waiting for. And then underneath it, write down three times God has been faithful to you in the past. And when the waiting gets hard, read that list again.

Before you go, I'd love to pray for you.

Lord, you know what I'm waiting for, and you know how long it's been. Sometimes I get so tired of waiting. Thank you that you're never late, and that you're working even when I can't see it. Give me strength and courage while I wait. Shape me in this season. Help me trust your timing and your ways. Keep me from trying to force things. Help me live fully right now. And above everything else, let me wait for you. In Jesus' name, amen.

Hold on. Be strong. Let your heart take courage. And wait for the Lord. He's coming through.
"""),
        sermon("when_prayer_seems_unanswered", "When Prayer Seems Unanswered", "Unanswered prayer · 2 Corinthians 12 · Luke 22", SceneKind.NIGHT, """
Today's sermon is taken from Second Corinthians, chapter twelve.

Have you ever prayed for something with your whole heart, and then nothing happened? Or worse, the exact opposite of what you prayed for happened?

Maybe you prayed for someone to be healed, and they died. Maybe you prayed for your marriage to be saved, and it ended anyway. Maybe you prayed for a job, and didn't get it. Maybe you've been praying for the same thing for years, and it feels like your prayers are just bouncing off the ceiling.

And it's confusing, isn't it? Because the Bible says, ask, and it will be given to you. And you did ask. You asked over and over. And it wasn't given. So what does that mean? Did you not have enough faith? Did you pray wrong? Does God not care? Is he even listening?

If you've wrestled with those questions, I want you to know, you're not alone, and you're not a bad Christian for asking them. Some of the most faithful people in the Bible wrestled with unanswered prayer. And I want to spend some time with you today looking at what the Bible actually says about it.

Let's start with Paul. Paul was probably the greatest missionary who ever lived. He planted churches all over the Roman world. He wrote a big part of the New Testament. He saw miracles. He was a man of incredible faith.

And in second Corinthians twelve, he talks about something he calls a thorn in the flesh. We don't know exactly what it was. Maybe a physical illness, maybe an eye problem, maybe something else. But it caused him a lot of pain. And he says, concerning this thing, I begged the Lord three times that it might depart from me.

Three times he begged God to take it away. And God didn't.

Instead, God said something to him. He said, my grace is sufficient for you, for my power is made perfect in weakness.

And Paul's response is amazing. He said, most gladly therefore I will rather glory in my weaknesses, that the power of Christ may rest on me. For when I am weak, then I am strong.

So God didn't give Paul what he asked for. But he gave him something else. Grace. Strength in his weakness. And his own presence.

So here's what I want to share with you today. First, God always answers, but not always the way we want. Second, some reasons prayers might seem unanswered. And third, how to keep praying when it's hard.

Let's start with the first one.

People sometimes say God answers prayer in one of three ways. Yes, no, or wait. And I think that's a helpful way to think about it. Sometimes God says yes, and we see it right away. Sometimes he says wait, and the answer comes later than we wanted. And sometimes he says no, or at least, not in the way you asked.

And when God says no, it's not because he doesn't love us. It's often because he loves us. Think about a parent with a small child. If a toddler asks for a sharp knife, a loving parent says no. Not because they don't care, but because they do. The child might cry and think the parent is mean. But the parent can see something the child can't.

Jesus said in Matthew seven, what man is there among you, who, if his son asks him for bread, will give him a stone? Or if he asks for a fish, who will give him a serpent? If you then, being evil, know how to give good gifts to your children, how much more will your Father who is in heaven give good things to those who ask him?

So God is a good Father. He gives good things. And sometimes the good thing isn't the thing we asked for.

But I want to be really careful here. Because when someone you love dies after you prayed for their healing, it's not helpful to say, well, God just said no. That can feel really cold. And I don't think that's the whole story.

Let's look at Jesus. On the night before he died, in the garden of Gethsemane, Jesus prayed. And he was in so much anguish that his sweat was like great drops of blood. And he prayed, Father, if you're willing, remove this cup from me. Nevertheless, not my will, but yours, be done.

Jesus asked his Father to take away the suffering of the cross. And the Father didn't. Jesus still went to the cross.

So even Jesus had a prayer that wasn't answered the way he asked. And yet, through that unanswered prayer, God brought about the salvation of the world. The greatest good in history came through the most painful no.

That doesn't make every unanswered prayer easy to understand. But it tells us something. God's no isn't the end of the story. He can bring something good out of it, even when we can't see how.

Okay, the second thing. Some reasons prayers might seem unanswered.

I want to be careful not to give simple answers to a really complex question. But the Bible does give us a few things to think about.

Sometimes it's about timing. Like we talked about with waiting, God's timing is often different from ours. Abraham and Sarah waited twenty-five years. The answer wasn't no. It was not yet.

Sometimes God has something better in mind. Something we can't see yet. Romans eight twenty-eight says, we know that all things work together for good for those who love God, for those who are called according to his purpose. That doesn't mean all things are good. A lot of things are really, really bad. But God can work through them for good.

Sometimes we're asking for things that wouldn't actually be good for us. James four says, you ask, and don't receive, because you ask with wrong motives, so that you may spend it for your pleasures. Sometimes our prayers are more about what we want than what God wants. And it's good to examine our hearts.

Sometimes it involves other people's choices. God gives people free will. So if you're praying for someone to change, or to come back to God, God won't force them. He'll pursue them, but they still get to choose.

And sometimes, honestly, we just don't know. We live in a broken world, where sickness and death and pain are real. And there are some things we won't understand on this side of heaven. Deuteronomy twenty-nine says, the secret things belong to the Lord our God, but the things that are revealed belong to us. There are some secrets God keeps. And part of faith is trusting him even when we don't understand.

There's a woman named Joni Eareckson Tada. When she was seventeen, she dove into shallow water and broke her neck, and she's been a quadriplegic ever since, for more than fifty years. In the early years, she and many others prayed for her healing. She even went to healing services. And she wasn't healed.

She's been very open about how much she struggled with that. She was angry, and depressed, and even wanted to die at times. But over the years, she came to a deep faith. She's written many books, become an artist who paints holding a brush in her mouth, and started a ministry that has given wheelchairs to people with disabilities all over the world. And she's said that she's come to see her wheelchair as something God has used to draw her close to him. She's also said she looks forward to the day in heaven when she'll stand and dance.

I'm not saying that to make unanswered prayer sound neat or easy. It's not. Her journey was really painful. But it shows that God can do something beautiful even with a prayer that wasn't answered the way we hoped.

Okay, the third thing. How do you keep praying when it's hard?

The first one is, keep being honest with God. Tell him you're disappointed. Tell him you're confused. Tell him you're angry, if you are. The psalms are full of people asking God, why? He'd rather have your honest prayers than no prayers at all.

The second one is, keep praying anyway. Jesus told a story about a persistent widow, so that people would always pray and not give up. Even when it feels like nothing's happening, keep talking to him. Prayer isn't just about getting answers. It's about relationship. And relationships need conversation, even in the hard seasons.

The third one is, pray like Jesus prayed. Not my will, but yours be done. That's not a weak prayer. It's one of the strongest prayers you can pray. It's saying, God, I want this, and I'm asking for it. But I trust you more than I trust my own desires.

The fourth one is, look for the ways God is answering. Sometimes we're so focused on the answer we want that we miss the answers he's giving. Maybe he didn't take away the problem, but he's given you strength to get through it. Maybe he didn't heal the person, but he gave them peace at the end. Maybe he didn't fix the situation, but he sent people to walk through it with you. Look for his grace.

And the fifth one is, remember that one day, every tear will be wiped away. Not every prayer will be answered the way we want in this life. But Revelation twenty-one promises that God will make all things new. There will be no more death, no more pain, no more crying. Every broken thing will be fixed. Every unanswered question will be answered, or maybe it just won't matter anymore, because we'll be with him.

There's one more story I want to tell you, because it shows that God sometimes answers our prayers in ways we never would've guessed. In the book of Acts, chapter twelve, King Herod arrested the apostle James and had him killed. And then he arrested Peter too, and put him in prison, planning to execute him after the Passover.

And the Bible says the church was praying earnestly to God for him. All night long, they gathered in a house and prayed for Peter.

And that night, an angel came into the prison, woke Peter up, and the chains fell off his hands. And the angel led him right past the guards, and the iron gate of the city opened by itself. And Peter walked out free.

So he went to the house where everyone was praying for him, and he knocked on the door. And a servant girl named Rhoda came to answer it. And when she recognized Peter's voice, she was so excited that she forgot to open the door. She ran back inside and told everyone, Peter's at the door!

And you know what they said? You're crazy. It can't be him. They were praying for Peter to be released, and when he showed up, they didn't believe it. Meanwhile, Peter's still standing outside, knocking. And when they finally opened the door, they were amazed.

I love that story because it's so human. Sometimes we pray for something, and when God answers, we're as surprised as anyone. It shows that God's answers don't depend on how perfect our faith is. They were praying, and doubting at the same time, and God still answered.

But I also can't forget that the same chapter begins with James being killed. The church surely prayed for James too. And James wasn't rescued. Two apostles, two very different outcomes. And the Bible doesn't explain why. It just tells us both stories honestly.

I think that's because God wants us to know that he's at work in both. In the miracle and in the loss. In the yes and in the no. James went home to be with Jesus. Peter stayed and kept preaching. And God was good, and faithful, in both of their stories.

So here's what I'd like to leave you with. If you're carrying an unanswered prayer, you're not alone, and you're not forgotten. God always hears. He always answers, even when it's not the answer you wanted. His grace is sufficient for you. His power is made perfect in your weakness. And one day, you'll see the whole picture.

And here's one small step for today. Take that unanswered prayer to God again. Tell him honestly how you feel about it. And then pray, like Jesus did, not my will, but yours be done. And ask him to show you his grace in the middle of it.

Before you go, I'd love to pray for you.

Lord, you know the prayers I've prayed that haven't been answered the way I hoped. You know how much it hurts, and how confused I feel. Thank you that you always hear me. Thank you that Jesus knows what it's like to pray and still have to walk through suffering. Give me grace that's sufficient for today. Show me your power in my weakness. Help me trust your heart, even when I don't understand your ways. And help me keep praying, and not give up. Not my will, but yours be done. In Jesus' name, amen.

He hears you. He hasn't forgotten you. And his grace is enough for today.
"""),
        sermon("when_youre_sick", "When You're Sick and Scared", "Illness · Psalm 41 · Mark 5", SceneKind.RAIN, """
Today's sermon is taken from Psalm forty-one.

There's a moment that changes everything. Maybe you've had it. You're sitting in a doctor's office, and they look at the test results, and then they look at you, and their face changes a little. And they say something like, we need to talk about what we found.

And suddenly, the whole world shrinks down to that one room. Everything else that seemed so important a few minutes ago just fades away. And all you can think about is, what does this mean? Am I going to be okay? What about my family?

If you're facing an illness right now, whether it's a scary diagnosis, a long recovery, a surgery coming up, or just waiting for test results, I want to spend some time with you today. Because being sick isn't just hard on your body. It's hard on your mind, your emotions, and sometimes your faith too.

And I want you to know first, God is right here with you, in the waiting room, in the hospital bed, in the long nights when you can't sleep.

Psalm forty-one, verse three, says this. The Lord will sustain him on his sickbed, and restore him from his bed of illness.

The Lord will sustain you on your sickbed. That word sustain means to hold up, to support, to strengthen. It's the picture of someone holding you up when you can't hold yourself up. That's what God does when we're sick.

So here's what I want to share with you today. First, how Jesus treated sick people. Second, what to do with your fear. And third, how to walk through illness with faith.

Let's start with the first one.

If you read through the Gospels, one of the things that jumps out is how much time Jesus spent with sick people. Everywhere he went, people brought him the sick, the hurting, the disabled. And over and over, the Bible says he had compassion on them, and he healed them.

There's a story in Mark five about a woman who'd been sick for twelve years. She had some kind of bleeding that wouldn't stop. And the Bible says she had suffered many things by many physicians, and had spent all that she had, and was no better, but rather grew worse.

Can you imagine? Twelve years. All her money gone on doctors. And she just kept getting worse. And on top of the physical suffering, in that culture, her condition made her ceremonially unclean. That meant she couldn't go to the temple. People wouldn't touch her. She was isolated, and probably really lonely.

And she heard about Jesus. And she thought, if I just touch his clothes, I'll be healed. So she pushed through the crowd, came up behind him, and touched the edge of his cloak. And immediately, the bleeding stopped. She could feel in her body that she was healed.

And Jesus stopped and said, who touched my clothes? And his disciples were like, what are you talking about? There's a huge crowd pressing in on you, and you're asking who touched you? But Jesus kept looking around.

And the woman, trembling with fear, came and fell down in front of him and told him the whole truth.

And Jesus said to her, daughter, your faith has made you well. Go in peace, and be cured of your disease.

Daughter. After twelve years of being isolated and untouchable, Jesus called her daughter. He didn't just heal her body. He restored her dignity, her place in the community. He made sure everyone knew she was clean, and loved, and part of the family.

That's how Jesus cares about sick people. Not just their bodies, but their whole lives. Their fears. Their loneliness. Their dignity.

Okay, the second thing. What do you do with your fear?

Being sick is scary. And it's okay to be scared. Even people with strong faith feel fear when they're facing illness. That's normal. That's human.

But here's what I've learned. Fear is a lot like a loud voice in your head that keeps talking about the worst-case scenario. What if it's cancer? What if the treatment doesn't work? What if I can't work anymore? What if I die? And the more you listen to it, the louder it gets.

So one thing that helps is to talk back to the fear with truth. Isaiah forty-one ten says, don't you be afraid, for I am with you. Don't be dismayed, for I am your God. I will strengthen you. Yes, I will help you. Yes, I will uphold you with the right hand of my righteousness.

I will strengthen you. I will help you. I will uphold you. Notice that God doesn't promise that everything will be easy. But he promises to be with you, to strengthen you, and to hold you up.

Another thing that helps is to stay in today. Jesus said, don't worry about tomorrow, for tomorrow will worry about itself. When you're sick, it's really easy to spiral into fears about the future. But you only have to get through today. Today's treatment. Today's pain. Today's appointment. And God gives you strength for today.

And it really helps to tell someone. Don't carry your fears alone. Share them with your spouse, a close friend, a pastor. Let people pray for you. James five says, is anyone among you sick? Let him call for the elders of the church, and let them pray over him. There's power in having people pray with you and for you.

Okay, the third thing. How do you walk through illness with faith?

The first one is, pray for healing. Absolutely. God still heals. Sometimes through miracles, and often through doctors, medicine, and the amazing way he designed our bodies to heal. So ask him. Ask boldly. And ask other people to pray too.

The second one is, take care of yourself, and follow your doctor's advice. Getting medical treatment isn't a lack of faith. Luke, who wrote one of the Gospels, was a doctor. Paul told Timothy to take a little wine for his stomach problems, which was a common medical remedy back then. God works through medicine and doctors. So go to your appointments, take your medicine, ask questions, and get second opinions when you need them.

The third one is, let people help you. A lot of us are much better at helping others than being helped. But when you're sick, you need people. Let them bring meals. Let them drive you to appointments. Let them sit with you. It's a gift to them too. It gives them a way to show their love.

The fourth one is, be honest with God about how you feel. You might feel angry. Why me? Why now? You might feel scared, or sad, or frustrated. Tell him. Job did. David did. Jesus himself cried out in the garden. God can handle your honest feelings.

The fifth one is, look for God's presence in small things. When you're sick, life gets really small. But even in a hospital room, God shows up. A kind nurse. A friend's text at just the right time. A verse that suddenly feels true. A moment of peace in the middle of the fear. Notice those things, and thank him for them.

And the sixth one is, hold on to hope. For people who follow Jesus, sickness and death don't get the final word. Second Corinthians four says, therefore we don't faint, but though our outward man is decaying, yet our inward man is renewed day by day. Our bodies may get weaker, but God is renewing us on the inside, every single day. And one day, he'll give us new bodies that never get sick again.

There's a man I heard about who was diagnosed with a serious cancer in his fifties. He said when he first heard the news, he went home and sat in his truck in the driveway for an hour, too scared to go inside and tell his wife. He said, I'd always thought I had strong faith. But that day, I felt like I had none.

And over the next year of treatment, he said, God met me in ways I never expected. People from his church brought meals for months. His grown kids came home to help. He started reading the Psalms every morning in the infusion chair. And he said, I learned to pray in a way I never had before. Not just asking for healing, but just talking to God, all day long.

He's in remission now. But he said, even if the cancer had won, I would've been okay. Because I found out that God was really with me. And he said, that year was the hardest year of my life, but in some ways, it was also the closest I've ever been to God.

I want to talk for a moment to the people who love someone who's sick. Maybe you're a caregiver. Maybe your wife, your dad, your child, or your best friend is the one in the hospital bed, and you're the one sitting next to it. That's its own kind of hard. You feel helpless. You'd trade places with them if you could. And you're exhausted from appointments and phone calls and worry.

There's a story in Mark two about four friends who carried a paralyzed man to Jesus. Jesus was teaching in a house, and it was so packed that they couldn't get in the door. So they climbed up on the roof, dug a hole through it, and lowered their friend down on his mat, right in front of Jesus.

And the Bible says, Jesus, seeing their faith, said to the paralyzed man, son, your sins are forgiven you. And then he healed him, and the man got up, picked up his mat, and walked out in front of everyone.

Notice that it says, seeing their faith. The friends' faith. The man couldn't get there on his own. His friends carried him.

That's what you're doing for the person you love. You're carrying them to Jesus. Every prayer you pray for them, every appointment you drive them to, every night you sit by their bed, you're carrying them. And Jesus sees your faith.

But please don't forget to take care of yourself too. You can't carry someone if you collapse. Let other people take a turn. Sleep when you can. Eat. Cry if you need to. And bring your own heart to Jesus, because he cares about the caregiver just as much as the patient.

And one more thing for everyone listening. If you know someone who's sick right now, maybe today's the day to be one of those friends on the roof. Send a meal. Offer a ride. Sit with them. Pray for them by name. You never know how much it might mean.

So here's what I'd like to leave you with. If you're sick, you're not alone. Jesus has compassion on the sick. He sees you, and he cares about your whole life, your body, your fears, your loneliness. He'll sustain you on your sickbed. Pray for healing, take care of yourself, let people help you, and hold on to hope.

And here's one small step for today. Write down Isaiah forty-one ten, and keep it next to your bed, or on your phone. Don't be afraid, for I am with you. I will strengthen you. I will help you. And read it every time the fear gets loud.

Before you go, I'd love to pray for you.

Lord, you know my body, and you know what I'm facing. You know how scared I am. Thank you that Jesus has compassion on the sick, and that you're with me right now. Please heal me, Lord. Give wisdom to my doctors and nurses. Help the treatments work. Sustain me on my sickbed. Calm my fears, and give me peace for today. Surround me with people who love me. And renew me on the inside, day by day. In Jesus' name, amen.

You're held. You're not alone. Take today one step at a time, and let him hold you up.
"""),
        sermon("when_you_care_for_aging_parents", "When You Care for Aging Parents", "Caregiving · Ruth 1 · John 19", SceneKind.DUSK, """
Today's sermon is taken from Ruth, chapter one.

There's a moment a lot of people go through, usually somewhere in their forties or fifties or sixties, when the roles start to flip. The parents who once took care of you now need you to take care of them. Maybe it happens slowly. Dad starts forgetting things. Mom can't drive anymore. And then one day you realize, I'm the one making the decisions now.

Or maybe it happens all at once. A fall. A stroke. A diagnosis. And suddenly you're juggling doctor's appointments, medications, insurance forms, and hard conversations about where they should live, all while trying to keep up with your own job, your own kids, and your own life.

If you're caring for an aging parent right now, I want to talk with you today. Because this is one of the most loving things a person can do. And it's also one of the most exhausting, heartbreaking, and isolating.

Millions of Americans are caring for an older family member, many of them while also working and raising kids. Some people call them the sandwich generation, because they're squeezed between caring for their kids and caring for their parents. And a lot of them are running on empty.

So if that's you, I see you. And more importantly, God sees you.

There's a beautiful moment at the cross that I think speaks to this. In John nineteen, Jesus was hanging on the cross, in unimaginable pain, dying for the sins of the world. And he looked down and saw his mother, Mary, standing there. And he saw his close friend John standing next to her.

And Jesus said to his mother, woman, behold your son. And then he said to John, behold your mother. And the Bible says, from that hour, that disciple took her to his own home.

Think about that. In the middle of saving the world, while he was dying, Jesus made sure his mother would be cared for. That's how much it matters to God that we take care of our parents.

So here's what I want to share with you today. First, caring for parents is close to God's heart. Second, the real challenges caregivers face. And third, how to care for them without losing yourself.

Let's start with the first one.

One of the Ten Commandments is, honor your father and your mother. And it's the first commandment that comes with a promise. In Exodus it says, that your days may be long in the land which the Lord your God gives you.

Honoring our parents doesn't stop when we grow up. In fact, in some ways it becomes even more important when they get older and need us. Paul wrote in first Timothy five that if anyone doesn't provide for his own, and especially his own household, he has denied the faith. He was talking specifically about taking care of widows in the family. Caring for our aging parents is a way of living out our faith.

There's a story in the book of Ruth that I think is one of the most beautiful pictures of caring for an aging parent in the whole Bible. Naomi was an older woman whose husband and both sons had died. She was left with her two daughters-in-law, Orpah and Ruth. And Naomi decided to go back to her homeland, and she told the young women to go back to their own families, where they'd have a better chance at a future.

Orpah kissed her goodbye and left. But Ruth wouldn't leave. And she said some of the most beautiful words in the Bible. Don't urge me to leave you, and to return from following you, for where you go, I will go. And where you stay, I will stay. Your people will be my people, and your God my God. Where you die, I will die, and there I will be buried.

Ruth chose to take care of Naomi, an older woman who had nothing to offer her. No money, no land, no future. Just love and need. And Ruth went out every day and worked in the fields to provide for her.

And God blessed Ruth for it. Boaz, the man who became her husband, said to her, may the Lord repay your work, and a full reward be given to you from the Lord. And Ruth ended up in the family line of King David, and of Jesus himself.

God sees the sacrifices you make for your parents. He sees every trip to the pharmacy, every sleepless night, every hard conversation. None of it is wasted.

Okay, the second thing. The real challenges.

I don't want to make this sound easy or romantic, because it's not. Caring for aging parents can be really, really hard.

There's the physical exhaustion. Helping someone bathe, get dressed, go to the bathroom, get in and out of bed. Driving to appointments. Managing medications. It can be a full-time job on top of your full-time job.

There's the emotional weight. Watching someone you love decline is painful. Especially with dementia, when they might not remember you, or might say hurtful things they don't mean. You're grieving them while they're still alive.

There's the role reversal. It can feel strange and uncomfortable to be the one in charge. To tell your dad he can't drive anymore. To make decisions your mom doesn't agree with. Sometimes they push back, and it causes conflict.

There's family tension. Often one sibling ends up doing most of the work, while the others live far away or don't help much. And that can cause a lot of resentment.

And there's the guilt. You feel guilty when you lose your patience. Guilty when you need a break. Guilty if you have to move them into assisted living or a nursing home. Guilty that you can't do more.

If you're feeling any of that, it's normal. You're not a bad person. You're a tired person who loves your parents.

Okay, the third thing. How do you care for them without losing yourself?

The first one is, ask for help. You weren't meant to do this alone. Talk to your siblings honestly about sharing the load, even if they live far away. They might be able to help with money, or research, or phone calls. Reach out to your church. Look into community resources, like adult day programs, in-home care, meal delivery, or respite care, which gives caregivers a break. Your local Area Agency on Aging can help you find what's available.

The second one is, take care of yourself. I know you probably feel like you don't have time. But if you burn out, you won't be able to care for anyone. So try to sleep. Eat real food. Get outside. See your own doctor. Find even small moments to rest. Jesus himself took time away to rest and pray. If he needed it, you do too.

The third one is, let go of guilt. You're doing your best. You'll lose your patience sometimes. You'll make decisions that are hard. Sometimes the most loving decision is to move a parent into a place where they can get the care they need, which you can't give at home. That's not abandoning them. That's loving them. Keep visiting, keep loving, keep advocating for them.

The fourth one is, cherish the moments. In the middle of all the hard stuff, there are still precious moments. A laugh you share. A story they tell you about their childhood. A song they still remember. Holding their hand. Ask them about their life. Record their stories if you can. These moments are gifts.

The fifth one is, find support. Caregiver support groups can be a lifeline. Being with people who understand what you're going through can make you feel so much less alone. And if you're really struggling with depression or anxiety, please talk to a counselor or a doctor.

And the sixth one is, bring it all to God. Tell him when you're exhausted. Tell him when you're frustrated. Tell him when your heart is breaking. Ask him for patience, strength, and wisdom. And ask him to care for your parent in the ways you can't.

I think about a woman I heard about who cared for her mother with Alzheimer's for six years. She said there were days her mom didn't know who she was. Days her mom yelled at her, or cried, or tried to leave the house in the middle of the night. And she said, there were times I wanted to give up.

But one evening, she was sitting with her mom, who hadn't said much of anything coherent in weeks. And she started singing an old hymn, Amazing Grace. And her mom, who couldn't remember her own daughter's name, started singing along. Every word. Every verse.

She said, I sat there and cried. Because I realized that even though the disease was taking so much of my mom, it couldn't take her faith. God was still with her, deep inside, in places the disease couldn't reach.

I want to say something about the hard conversations, because they're often one of the most stressful parts of caregiving. Talking with your parent about giving up the car keys. About moving out of the house they've lived in for forty years. About money, or their will, or what kind of care they want at the end of life. These conversations can feel so awkward and painful that a lot of families just avoid them, until a crisis forces a decision in a hospital hallway.

Here's what I've learned. It helps to have them early, and gently, and more than once. Start by asking questions instead of making announcements. What are you most worried about? What matters most to you as you get older? What would you want if you couldn't make decisions for yourself? Let them talk. Let them feel heard. A lot of older people resist change because they're afraid of losing their independence and their dignity. And that's understandable.

And remember that honoring your parents includes respecting them as adults, even when they need help. As much as you can, include them in decisions. Give them choices. Let them do what they still can, even if it takes longer. That's a way of protecting their dignity.

There's a verse in Leviticus that says, you shall rise up before the gray head, and honor the face of the elderly. Rising up was a sign of respect, like standing when someone important enters the room. God wanted his people to treat older people with honor, not as burdens. Even when your parent can't remember your name, they're still someone made in God's image, who deserves to be treated with honor.

And if you have siblings, try to have these conversations together, as a family. Pray before you meet. Assume the best about each other. Focus on what your parent needs, not on old family wounds. And if it gets stuck, a counselor, a pastor, or a professional care manager can help you sort it out.

So here's what I'd like to leave you with. Caring for your aging parents is a sacred calling. It's close to God's heart. Jesus, even on the cross, made sure his mother was cared for. God sees every sacrifice you make. But you don't have to do it alone, and you don't have to do it perfectly. Ask for help, take care of yourself, let go of guilt, and cherish the moments.

And here's one small step for today. Ask your parent a question about their life you've never asked before. What was your favorite thing about being a kid? How did you and Dad meet? What's a time God was really real to you? And then just listen. And then do one kind thing for yourself, too.

Before you go, I'd love to pray for you.

Lord, you know how hard it is to watch my parent get older and need more help. You know how tired I am, and how much I love them. Thank you that you care about my parents even more than I do. Give me patience, strength, and wisdom. Help me honor them well. Bring people to help share the load. Take away the guilt that isn't mine. Help me cherish the moments we still have. And comfort my parent in the places I can't reach. In Jesus' name, amen.

What you're doing matters so much. God sees you. Take a breath today, and let him carry you while you carry them.
"""),
        sermon("when_the_future_scares_you", "When the Future Scares You", "Fear · Jeremiah 29 · Joshua 1", SceneKind.MOUNTAIN, """
Today's sermon is taken from Jeremiah, chapter twenty-nine.

Turn with me to Jeremiah twenty-nine, verse eleven. And I want to read you a verse that many people know — but I want to show you today what is happening around it, because the context changes everything.

For I know the plans I have for you, declares the Lord. Plans to prosper you and not to harm you, plans to give you hope and a future.

Now here is what I need you to see. When was this written? Who was it written to? Because Jeremiah is not writing this to people who are comfortable and stable and doing well. He is writing to the people of Judah — who have just been taken captive to Babylon. They have been uprooted from their homes, their city has been torn down, the temple has been destroyed, and they are now living as exiles in a foreign land.

They do not know how long this will last. They do not know if they will ever go home. The future they thought they had — it has been completely dismantled.

And into that — God says, I know the plans. Not I had plans before this happened. Not I am working on a new one now that the old fell apart. Present tense. Active. Right now. In the middle of the exile, in the middle of the rubble — the plans are good.

Can you see it?

Now turn with me to Joshua chapter one. Moses has died. Joshua is now the leader of Israel. And they are standing at the edge of the Promised Land — but they still have to go in and take it. And I want you to feel the weight of Joshua's position. His mentor is dead. The people are looking to him. And a whole land of fortified cities is on the other side of the Jordan River.

And God says to him — verse nine — have I not commanded you? Be strong and courageous. Do not be afraid; do not be discouraged, for the Lord your God will be with you wherever you go.

That is not a prediction about how things will turn out. That is a statement about who is going with you.

Joshua does not need to know every detail of what is ahead. He needs to know that God is ahead with him. And that changes everything.

Now let me speak to you today. Because maybe you are looking at your future and you are afraid. Maybe a decision is in front of you and you do not know which way to go. Maybe a door closed that you thought was going to stay open. Maybe you are in an exile of your own — in a place you never expected to be, wondering how you got here and when it ends.

And here is the word I bring you from Jeremiah. God knew. Before you got here, he knew. He was not surprised by your exile. He was not caught off guard by the door that closed, or the plan that changed, or the year that turned out nothing like you thought it would.

And his plans — his real plans, the ones that go deeper than your plans — those plans have not been disrupted. They are still active. They are still good. They are plans for hope and a future.

But I want you to notice what God also says in Jeremiah twenty-nine. Before he gives them that promise, he tells them something else. Verse five and six — build houses and settle down. Plant gardens and eat what they produce. And then — verse seven — seek the peace and prosperity of the city where I have carried you into exile.

He says — be present where you are. Seek the good of the place you are in. Do not spend the exile just waiting for the exile to end. Live where you are. Plant things. Build things. Seek the peace of the place.

Because God is not only in the destination. He is in the journey. He is in the exile. He is in the wilderness. He is in the season that does not look like what you prayed for.

And Joshua needed to hear this too. The plan was not — figure it all out and then step in. The plan was — step in, and I will be with you.

The future is not yours to know completely. It is God's to hold. Your part is not to have the whole map — your part is to trust the guide.

Pray with me.

Lord, I am afraid of what I cannot see. I do not know how this turns out. But you do. You said you know the plans — and they are good. I am choosing today to trust you with what I cannot control. Help me to live faithfully in the season I am in, not just waiting for the next one. And wherever I go — go with me. In Jesus' name, amen.

The future belongs to God. Take the next step, and trust the one who holds what comes after it.


"""),
        sermon("when_you_fail", "When You Fail", "Failure · Micah 7 · John 21", SceneKind.DAWN, """
Today's sermon is taken from Micah, chapter seven.

Failure has a way of sticking with you, doesn't it? You can have a hundred good days, but one big failure can replay in your mind for years. The business that went under. The exam you didn't pass. The marriage that ended. The promise you broke. The time you lost your temper and said something you can never take back. The habit you swore you'd quit, and didn't.

And failure doesn't just feel bad. It whispers things to you. It says, you're a failure. Not, you failed at something. But, you are a failure. And that voice can be really convincing.

If you're living under the weight of failure right now, big or small, recent or long ago, I want to sit with you for a while today. Because the Bible is full of people who failed, sometimes spectacularly. And God didn't give up on any of them.

There's a verse in Micah seven that I want you to hold on to. Don't rejoice against me, my enemy. When I fall, I will arise. When I sit in darkness, the Lord will be a light to me.

When I fall, I will arise. Not if I fall. When. Because we all fall. But falling isn't the end of the story. Getting back up is.

So here's what I want to share with you today. First, the failures of people God used. Second, what God does with our failures. And third, how to get back up.

Let's start with the first one.

If you read the Bible honestly, it's kind of amazing how many of its heroes were big failures.

Noah got drunk and embarrassed himself in front of his sons.

Abraham lied about his wife, twice, because he was scared.

Moses killed a man, and then ran away and hid in the wilderness for forty years. Later, he lost his temper and disobeyed God, and wasn't allowed to enter the promised land.

David committed adultery with Bathsheba, and then arranged for her husband to be killed in battle to cover it up.

Elijah, right after a huge victory, got so discouraged he asked God to let him die.

Jonah ran away from God's call, and then got angry when God showed mercy.

Peter, one of Jesus's closest friends, promised he'd never leave him, and then denied even knowing him three times on the very same night.

And Paul, before he became a Christian, hunted down believers and had them thrown in prison.

That's quite a list, isn't it? And yet, these are some of the people God used most powerfully. Not because they never failed, but because when they failed, they turned back to God, and he picked them back up.

I think God put all those failures in the Bible on purpose. So that we'd know, he doesn't only use perfect people. He uses people who fail. Which is good news, because that's the only kind of people there are.

Okay, the second thing. What does God do with our failures?

Let's look at Peter. On the night Jesus was arrested, Peter followed at a distance, and ended up in the courtyard of the high priest, warming himself by a fire. And a servant girl looked at him and said, you were with Jesus. And Peter said, I don't know what you're talking about.

And then someone else said it, and Peter denied it again. And then a third person said it, and Peter started cursing and swearing, I don't know the man.

And right then, a rooster crowed. And the Bible says, the Lord turned, and looked at Peter. And Peter remembered how Jesus had told him, before the rooster crows, you'll deny me three times. And Peter went out and wept bitterly.

Can you imagine that look? Jesus, being led away to be beaten and crucified, turned and looked right at Peter. I don't think it was a look of anger. I think it was a look of sorrow, and love. But it broke Peter's heart.

And then Jesus died. And Peter must have thought, that's it. My last words about him were, I don't know the man. I've failed him completely. There's no fixing this.

But then Jesus rose from the dead. And in John twenty-one, Peter and some of the other disciples went back to fishing. Back to their old life. Maybe Peter thought, I'm not cut out for this anymore. I'll just go back to what I know.

And they fished all night and caught nothing. And in the morning, a man stood on the shore and called out, have you caught anything? And they said, no. And he said, throw your net on the right side of the boat. And they did, and the net was so full of fish they couldn't even pull it in.

And John said, it's the Lord! And Peter, as soon as he heard that, jumped into the water and swam to shore.

And when they got there, Jesus had a fire going. A charcoal fire, with fish cooking on it, and bread. He'd made them breakfast.

And I don't think it's an accident that it was a charcoal fire. The last time Peter stood next to a charcoal fire, he denied Jesus. And now, here's Jesus, at another charcoal fire, about to give him a fresh start.

After breakfast, Jesus asked Peter, do you love me? And Peter said, yes, Lord, you know I love you. And Jesus said, feed my lambs. And he asked again, and again. Three times. One for each denial.

And each time Peter said yes, Jesus gave him a job. Feed my lambs. Take care of my sheep. Feed my sheep.

Jesus didn't just forgive Peter. He restored him. He gave him back his calling. And a few weeks later, on the day of Pentecost, Peter stood up in front of thousands of people and preached, and three thousand people believed.

The man who failed so badly became one of the boldest leaders in the history of the church.

That's what God does with our failures. He doesn't just forgive them. He redeems them. He uses them to make us humbler, wiser, more compassionate, more dependent on him. Some of the best ministry Peter ever did came out of his own experience of failure and grace.

Okay, the third thing. How do you get back up?

The first one is, be honest about what happened. Don't make excuses, and don't blame everyone else. If it was your fault, own it. Peter didn't pretend. He wept bitterly. Being honest about your failure is the first step toward healing.

The second one is, bring it to God. Confess it, if it involved sin. First John one nine says, if we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness. God isn't waiting to punish you. He's waiting to forgive you, and pick you back up.

The third one is, separate what you did from who you are. You failed at something. That doesn't make you a failure. Your identity isn't defined by your worst moment. It's defined by who God says you are. And he says you're his beloved child.

The fourth one is, learn from it. Failure can be a great teacher, if we let it. Ask, what can I learn from this? What would I do differently next time? What did this show me about myself? Some of the wisest people you'll ever meet learned their wisdom through failure.

The fifth one is, make things right where you can. If your failure hurt someone, apologize. Make amends. Zacchaeus, when he met Jesus, paid back the people he'd cheated, four times over. Making things right doesn't earn God's forgiveness, but it's part of how we heal relationships.

The sixth one is, try again. Don't let failure make you quit. Proverbs twenty-four sixteen says, for a righteous man falls seven times, and rises up again. The difference between people who succeed and people who don't is often just that the successful ones kept getting back up.

There's a story often told about Thomas Edison. When he was working on inventing a practical light bulb, he tried hundreds, maybe thousands, of materials before he found one that worked. And the story goes that someone asked him how it felt to fail so many times. And he supposedly said something like, I didn't fail. I just found many ways that won't work. Whether or not he said it exactly that way, I love the attitude. Every failure can be a step toward something that works.

I want to spend a little more time with David, because his failure was about as serious as it gets, and I think his story has a lot to teach us about coming back.

After David committed adultery with Bathsheba and arranged for her husband Uriah to die in battle, he tried to act like nothing happened. He married Bathsheba, and life went on. For about a year, he kept it hidden. But inside, it was eating him alive. In Psalm thirty-two, he wrote about that time. He said, when I kept silence, my bones wasted away through my groaning all day long. For day and night your hand was heavy on me. My strength was sapped in the heat of summer.

Hidden failure does that. It drains you. It weighs on you night and day.

And then God sent a prophet named Nathan to confront him. Nathan told David a story about a rich man who stole a poor man's only lamb. And David got furious and said, that man deserves to die! And Nathan looked at him and said, you are the man.

And David broke. He didn't make excuses. He didn't blame Bathsheba or anyone else. He just said, I have sinned against the Lord.

And then he wrote Psalm fifty-one, which is one of the most honest prayers of repentance ever written. He said, have mercy on me, God, according to your loving kindness. According to the multitude of your tender mercies, blot out my transgressions. Wash me thoroughly from my iniquity. Cleanse me from my sin. Create in me a clean heart, O God. Renew a right spirit within me. Restore to me the joy of your salvation.

Restore to me the joy. David didn't just want to be forgiven. He wanted his joy back. And God gave it to him. There were still painful consequences from what he did. Failure often has consequences, and God doesn't always remove them. But David was restored to God. And God still called him a man after his own heart.

And then in Psalm thirty-two, after he'd confessed, David wrote this. Blessed is he whose disobedience is forgiven, whose sin is covered. I acknowledged my sin to you. I didn't hide my iniquity. I said, I will confess my transgressions to the Lord, and you forgave the iniquity of my sin.

So if you're carrying a failure you've been hiding, I want to gently encourage you. Bring it into the light. Confess it to God, and maybe to a trusted person. The weight you've been carrying can finally be lifted. And the joy can come back.

So here's what I'd like to leave you with. Everybody fails. Some of the greatest people in the Bible failed in huge ways. But God didn't give up on them, and he won't give up on you. When you fall, you can rise. He forgives, he restores, and he can even use your failures for good.

And here's one small step for today. Think of a failure that's been weighing on you. Bring it to God, honestly. Then read Micah seven eight out loud. When I fall, I will arise. When I sit in darkness, the Lord will be a light to me. And then ask him, what's one step I can take to get back up?

Before you go, I'd love to pray for you.

Lord, you know my failures. The big ones and the small ones. The ones everyone knows about, and the ones only you know. Thank you that you don't give up on people who fail. Thank you for how you restored Peter. Forgive me where I've sinned. Help me learn what you want to teach me. Help me make things right where I can. And give me the courage to get back up and try again. Remind me that I'm not a failure. I'm your child. In Jesus' name, amen.

You fell, but you're not finished. Get back up today. He's standing on the shore, and he's made you breakfast.
"""),
        sermon("when_you_compare_yourself", "When You Compare Yourself to Others", "Comparison · John 21 · Galatians 6", SceneKind.MEADOW, """
Today's sermon is taken from John, chapter twenty-one.

It usually starts with a scroll. You pick up your phone just to check something quickly, and twenty minutes later, you've seen your college roommate's beautiful new house, your coworker's amazing vacation, your cousin's perfect family photo, and someone you went to high school with who just got promoted again. And somewhere along the way, without even noticing, you started feeling a little worse about your own life.

Your house feels smaller. Your job feels more boring. Your body feels less attractive. Your kids seem less impressive. Your life just seems less. Less exciting, less successful, less put together.

That's the power of comparison. And it's not new. People have been comparing themselves to each other since the beginning of time. But I think social media has made it so much easier, and so much more constant. We're comparing our everyday, behind-the-scenes lives to everyone else's highlight reels.

Theodore Roosevelt is often credited with saying, comparison is the thief of joy. And I think that's exactly right. Comparison steals your joy, your peace, your gratitude, and your ability to see what God is doing in your own life.

So if you've been caught in the comparison trap, I want to talk with you today.

There's a moment at the very end of the Gospel of John that I think is one of the most helpful passages in the Bible on comparison. It's right after Jesus restored Peter on the beach, after asking him three times, do you love me? And then Jesus told Peter something pretty heavy. He hinted at how Peter would eventually die. He said, when you're old, you'll stretch out your hands, and someone else will dress you, and carry you where you don't want to go. And the Bible says he said this to show by what kind of death Peter would glorify God.

And then Jesus said to him, follow me.

And Peter turned around and saw John walking behind them. And Peter said, Lord, what about this man?

Isn't that so human? Jesus just told Peter something really significant about his own life and his own future. And Peter's first reaction was to look over at someone else and say, okay, but what about him? What's his story going to be?

And Jesus said, if I desire that he stay until I come, what is that to you? You follow me.

What is that to you? You follow me.

So here's what I want to share with you today. First, why comparison is so dangerous. Second, why your story is different from everyone else's, on purpose. And third, how to break free from comparison.

Let's start with the first one. Why is comparison so dangerous?

The first reason is, it's never accurate. When you compare yourself to someone else, you're comparing what you know about your life, all the struggles and messiness and doubts, to what you can see of their life, which is usually just the good parts. You don't see their fights, their debt, their insecurities, their sleepless nights. So it's an unfair comparison every single time.

The second reason is, it leads to either pride or despair. When you compare yourself to someone who seems to be doing worse than you, you can start feeling superior. And when you compare yourself to someone who seems to be doing better, you can start feeling worthless. Neither of those is healthy. Neither one is how God wants us to see ourselves or other people.

The third reason is, it steals gratitude. When you're constantly looking at what other people have, it's really hard to be thankful for what you have. And gratitude is one of the keys to joy.

The fourth reason is, it damages relationships. Comparison often leads to envy, and envy can poison friendships. It's hard to celebrate with someone when you're secretly jealous of them. Proverbs fourteen says, envy rots the bones.

And the fifth reason is, it pulls our eyes off Jesus. That's what happened with Peter. Jesus said, follow me, and Peter immediately looked away to see what John was doing. Comparison always pulls our attention sideways, instead of keeping it on him.

Okay, the second thing. Your story is different, on purpose.

Here's something that really helps me. God never intended for your life to look like anyone else's. You're not supposed to have their story. You're supposed to have yours.

Psalm one thirty-nine says, for you formed my inmost being. You knit me together in my mother's womb. I will give thanks to you, for I am fearfully and wonderfully made. Your works are wonderful. My soul knows that very well.

You were knit together. Personally. Specifically. By God himself. Your personality, your gifts, your face, your story. None of it was an accident. You're not a worse version of someone else. You're the only version of you there will ever be.

And Paul wrote in first Corinthians twelve about the church being like a body, with lots of different parts. He said, if the foot would say, because I'm not the hand, I'm not part of the body, it's not therefore not part of the body. And if the ear would say, because I'm not the eye, I'm not part of the body, it's not therefore not part of the body. If the whole body were an eye, where would the hearing be?

In other words, we're all different on purpose. The body needs different parts. If everyone were the same, it wouldn't work. You have a role to play that nobody else can play.

So when you're tempted to look at someone else and wish you had their life, remember, God didn't call you to their life. He called you to yours. And it matters.

Galatians six says, let each man test his own work, and then he will take pride in himself and not in his neighbor. For each man will bear his own burden.

Test your own work. Not someone else's. Pay attention to what God has given you to do, and do it well.

Okay, the third thing. How do you break free from comparison?

The first one is, notice when you're doing it. A lot of comparison happens almost automatically. So start paying attention. When you feel that little sting of envy, or that sinking feeling of not being enough, stop and ask, am I comparing right now? Just noticing it can take away some of its power.

The second one is, limit what triggers it. If social media makes you feel worse about your life, it's okay to take a break. Unfollow accounts that make you feel inadequate. Set time limits on your apps. Your peace is more important than staying up to date on everyone's highlight reels.

The third one is, practice gratitude. Every day, write down a few things you're thankful for. Your own life, your own blessings. Gratitude is one of the best antidotes to comparison. It's really hard to envy someone else while you're thanking God for what he's given you.

The fourth one is, celebrate others. This sounds backwards, but it really works. When someone else succeeds, celebrate with them. Send them a message. Tell them you're happy for them. Romans twelve says, rejoice with those who rejoice. When you choose to celebrate instead of compare, it changes your heart.

The fifth one is, focus on your own path. What has God called you to? What gifts has he given you? What's the next step in your life? Put your energy there, instead of watching everyone else's journey.

And the sixth one is, keep your eyes on Jesus. Hebrews twelve says, let us run with patience the race that is set before us, looking to Jesus. The race that's set before you. Not someone else's race. Yours. And when you keep your eyes on Jesus, you stop looking sideways at everyone else.

I think about a woman I heard about who said she spent most of her thirties feeling like a failure, because all her friends seemed to be further ahead. They had bigger houses, better jobs, kids who were star athletes. And she said she'd scroll through social media every night and go to bed feeling terrible.

And one day, a friend who seemed to have it all together confided in her that her marriage was falling apart, and she was struggling with depression. And this woman said, I was shocked. I'd been jealous of her life for years. And all that time, she'd been hurting. And she said, that was the day I realized I'd been comparing my insides to everybody else's outsides. And she deleted her social media apps for a few months, started a gratitude journal, and started really paying attention to her own life. And she said, I found so much joy that had been there all along, that I'd just been too distracted to see.

I want to look at one more story about comparison in the Bible, because it shows how deep this goes, even with God's people. It's a parable Jesus told in Matthew twenty, about workers in a vineyard.

A landowner went out early in the morning to hire workers for his vineyard. And he agreed to pay them a denarius for the day, which was a normal day's wage. Then a few hours later, he went out and found more people standing around with no work, and he hired them too. And he did the same thing at noon, and in the afternoon, and even an hour before the end of the day.

And when evening came, he told his manager, call the workers and pay them, starting with the last ones hired. And the ones who'd only worked one hour got a full denarius. A whole day's pay.

So when the ones who'd worked all day came up, they thought, we're going to get more. But they got a denarius too. Exactly what they'd agreed to.

And they grumbled. They said, these last ones worked one hour, and you made them equal to us, who've carried the burden of the day and the scorching heat.

And the landowner said, friend, I'm doing you no wrong. Didn't you agree with me for a denarius? Take what's yours, and go your way. It's my desire to give to this last one the same as to you. Isn't it lawful for me to do what I want with what I own? Or is your eye evil, because I'm good?

Is your eye evil because I'm good. That's such a powerful question. The workers who'd worked all day weren't cheated. They got exactly what was fair. But they were miserable, because they were comparing. And their comparison turned the landowner's generosity into something they resented.

I think that happens to us too. God is generous to someone else, and instead of being happy for them, we feel cheated. Even though God has been good to us too. Comparison can make us blind to our own blessings, and bitter about other people's.

The landowner said, take what's yours, and go your way. I think that's good advice for all of us. Take what God has given you, with gratitude, and go your way. Run your own race. And let God be as generous as he wants to be with everyone else. His goodness to them doesn't take anything away from you.

So here's what I'd like to leave you with. Comparison is the thief of joy. It's never accurate, and it always pulls your eyes off Jesus. Your life isn't supposed to look like anyone else's. You were knit together by God, on purpose, for a purpose. What is that to you? You follow him.

And here's one small step for today. Write down five things about your own life that you're thankful for. Things you'd miss if they were gone. And then, think of one person you've been comparing yourself to, and send them a genuine word of encouragement.

Before you go, I'd love to pray for you.

Lord, forgive me for the times I've compared my life to others, and felt either proud or worthless. Thank you that you knit me together, and that I'm fearfully and wonderfully made. Help me see my own life with gratitude. Help me celebrate others, instead of envying them. Keep my eyes on you, and on the path you've set before me. And give me joy in being exactly who you made me to be. In Jesus' name, amen.

Your life is not a lesser version of someone else's. It's yours, and it's a gift. Follow him today, and enjoy the view from your own path.
"""),
        sermon("when_you_dont_feel_enough", "When You Don't Feel Like Enough", "Identity · Psalm 139 · Ephesians 2", SceneKind.DAWN, """
Today's sermon is taken from Psalm one hundred and thirty-nine.

Turn with me. Psalm one hundred and thirty-nine. And I want to read it slowly, because I think many people have heard it without actually hearing it.

Verse thirteen. For you created my inmost being. You knit me together in my mother's womb. I praise you because I am fearfully and wonderfully made.

You knit me together. That is not a casual word. Knitting is deliberate. Knitting is careful. Knitting is intentional work where you choose every thread. God did not accidentally assemble you. He sat down and he made you — carefully — on purpose.

But there is more. Look at verse sixteen. Your eyes saw my unformed body. All the days ordained for me were written in your book before one of them came to be.

Before one of them came to be. Before you were born, God had already written something down about you. Before you made a single decision. Before you succeeded or failed at anything. Before anyone told you that you were enough or that you were not — God had already looked at you and said, this one matters.

Can you see it?

Now turn with me to Ephesians chapter two. Because Paul says something here that I want to put next to Psalm one hundred and thirty-nine. Verse ten. For we are God's handiwork, created in Christ Jesus to do good works, which God prepared in advance for us to do.

We are God's handiwork. That word in the Greek is poiema. We get the English word poem from it. You are God's poem. You are what God writes when he decides to express something that could not be said any other way. He wrote you because nothing else in creation says what you say.

Now let me ask you something. What is making you feel like you are not enough today?

Is it what someone said to you? A parent who compared you to someone else. A person who left. A job that passed you over. A mirror that tells you something you do not want to hear.

Because here is what I need you to understand. The measuring stick you are using — it is the wrong one. You are measuring yourself by standards that were never yours to meet. You are holding yourself up against someone else's story, someone else's timeline, someone else's strengths — and wondering why you do not add up.

But God did not make you to add up to someone else. He made you to be you. Completely. Fully. With everything you have and everything you lack. And he called that work good.

There is a moment in Genesis that I think we miss. After God creates human beings, the Bible says he looks at everything he has made and says it is very good. Very good. Not good enough. Not adequate. Very good.

And that declaration has not changed about you. Not because of what you have done or failed to do. Because of who made you and why he made you.

David writes one more thing in Psalm one hundred and thirty-nine. Verse seventeen and eighteen. How precious to me are your thoughts, God. How vast is the sum of them. Were I to count them, they would outnumber the grains of sand.

God is thinking about you. Right now. As many thoughts as there are grains of sand on every beach and every desert on this earth — that is how many thoughts God has toward you. And he says they are precious.

That is not the way you think about something you regret making. That is not the way you think about something you are disappointed in. That is the way you think about something you love.

You are enough — not because you have proven yourself — but because the one who made you has already declared it. And his word outweighs every voice that has ever told you otherwise.

Pray with me.

Lord, I have believed the wrong voices for too long. Today I choose to believe yours. You made me on purpose. You wrote me with intention. You think about me more than I can count. Help me to see myself the way you see me — not through what I have done, but through who you say I am. In Jesus' name, amen.

Today, believe what God says about you over what anyone else has said. His word is the final word.


"""),
        sermon("when_good_news_comes", "When Good News Comes", "Celebration · Psalm 126 · Luke 15", SceneKind.DAY, """
Today's sermon is taken from Psalm one hundred twenty-six.

We spend a lot of time talking about the hard seasons. And that makes sense, because hard seasons are real, and we need God in them. But today, I want to talk about something different. I want to talk about the good days.

The day you get the job offer you've been praying for. The day the doctor says, it's benign. The day you find out you're pregnant, or the adoption finally goes through. The day you get engaged. The day your kid graduates, or calls to say they're coming home. The day you pay off the last debt. The day your prodigal walks back through the front door.

Those days matter too. And honestly, I think a lot of Christians don't know what to do with good news. Some of us feel guilty about celebrating, like it's not spiritual enough. Some of us are scared to enjoy it, because we're waiting for the other shoe to drop. And some of us just move on to the next thing so fast that we never really stop and soak it in.

So if something good has happened in your life lately, or if you're hoping it will soon, I want to talk with you today about joy, celebration, and how to handle the good seasons with gratitude.

There's a beautiful psalm about this. Psalm one twenty-six. It was written about the people of Israel coming home from exile in Babylon. After seventy years far from home, God brought them back. And the psalm says, when the Lord brought back those who returned to Zion, we were like those who dream. Then our mouth was filled with laughter, and our tongue with singing. Then they said among the nations, the Lord has done great things for them. The Lord has done great things for us, and we are glad.

We were like those who dream. Have you ever had good news that felt like that? Like it couldn't possibly be real? Like you had to pinch yourself?

And then their mouths were filled with laughter, and their tongues with singing. They didn't hold back. They celebrated. And they gave God the credit. The Lord has done great things for us, and we are glad.

So here's what I want to share with you today. First, God loves to celebrate. Second, how to celebrate in a way that honors him. And third, how to hold good seasons with open hands.

Let's start with the first one. God loves to celebrate.

I think some people imagine God as someone who's always serious, always frowning, always disappointed. But that's not the God of the Bible.

In Luke fifteen, Jesus told three stories in a row. A shepherd who lost one sheep, and left the ninety-nine to go find it. And when he found it, he put it on his shoulders, rejoicing, and called his friends and neighbors together and said, rejoice with me, for I have found my sheep which was lost.

A woman who lost one of her ten silver coins, and swept the whole house until she found it. And when she found it, she called her friends and neighbors and said, rejoice with me, for I have found the coin which I had lost.

And a father whose son had run away and wasted everything, and when the son came home, the father threw a party. He said, bring the fattened calf, kill it, and let us eat and celebrate. For this, my son, was dead, and is alive again. He was lost, and is found. And they began to celebrate.

And Jesus said, there is joy in the presence of the angels of God over one sinner repenting.

Three stories, and every one of them ends with a party. That tells us something about God's heart. He loves to celebrate. Heaven throws a party when someone comes home.

And all through the Old Testament, God commanded his people to have feasts. Big celebrations, multiple times a year, where they'd gather, eat amazing food, and rejoice in what God had done. In Deuteronomy, God even told them to spend their money on whatever they wanted, oxen, sheep, wine, and to eat it in his presence and rejoice, them and their families.

Jesus's very first miracle was at a wedding. They'd run out of wine, which would have been really embarrassing for the family. And Jesus turned water into wine, really good wine, so the celebration could keep going.

So God isn't against joy. He's the source of it. He invented celebration.

Nehemiah eight ten says, the joy of the Lord is your strength. And Psalm sixteen says, in your presence is fullness of joy. In your right hand there are pleasures forever more.

So when something good happens, it's okay to celebrate. In fact, it's good to celebrate. It's one of the ways we honor God.

Okay, the second thing. How do you celebrate in a way that honors him?

The first way is, give him thanks. Psalm one twenty-six says, the Lord has done great things for us. Before anything else, thank him. James one seventeen says, every good gift and every perfect gift is from above, coming down from the Father of lights. So when good things happen, turn your heart toward the one who gave them.

There's a story in Luke seventeen about ten men with leprosy who cried out to Jesus for healing. And Jesus told them to go show themselves to the priests. And as they went, they were healed. Can you imagine? All ten of them, healed of this terrible disease.

But only one of them came back. He saw that he was healed, and he turned back, glorifying God with a loud voice, and fell at Jesus's feet, giving him thanks. And Jesus said, weren't the ten cleansed? But where are the nine?

Where are the nine? It's so easy to receive God's good gifts and just move on. But God wants us to come back and say thank you.

The second way is, share it with others. In all three of those stories in Luke fifteen, the person called their friends and neighbors and said, rejoice with me. Joy is meant to be shared. So tell people. Throw a party. Invite people to celebrate with you. And tell them what God did.

The third way is, let it build your faith. Write down what God did. Remember it. In the Old Testament, when God did something amazing, people would often set up a pile of stones as a memorial, so they'd never forget. Like when Israel crossed the Jordan River, they took twelve stones from the riverbed and set them up, so that when their kids asked, what do these stones mean, they could tell them the story. Your good news is a stone of remembrance. When hard times come later, you can look back and remember, God came through then. He'll come through again.

The fourth way is, be generous. When God blesses you, look for ways to bless others. If you got a raise, maybe give some of it away. If you've had a breakthrough, maybe encourage someone who's still waiting for theirs. Good news has a way of spreading when we're generous with it.

Okay, the third thing. How to hold good seasons with open hands.

Here's the thing about good seasons. They don't last forever. And neither do the hard ones. Ecclesiastes three says there's a time for everything. A time to weep, and a time to laugh. A time to mourn, and a time to dance.

So when you're in a time to laugh, laugh. When you're in a time to dance, dance. Don't spend the good season worrying about the next hard one. Jesus said, don't worry about tomorrow. That applies to good days too. Enjoy them fully, while they're here.

But also, hold them with open hands. Don't make the good gift more important than the giver. Job said, the Lord gave, and the Lord has taken away. Blessed be the name of the Lord. He said that in a really hard moment. But I think the attitude is good for good moments too. Everything we have is a gift from God, on loan to us. When we remember that, we can enjoy it more freely, without being afraid of losing it.

And make sure your joy is rooted in God, not just in your circumstances. Paul said, rejoice in the Lord always. Again I will say, rejoice. In the Lord. Our deepest joy isn't in the job, or the healing, or the baby, or the engagement, as wonderful as those are. It's in him. And that joy can stay, even when circumstances change.

I think about a couple I heard about who'd tried to have a baby for seven years. Seven years of doctor's appointments, failed treatments, and heartbreak. And then, finally, they got pregnant. And when their daughter was born, they named her Joy.

And the mom said, every time I say her name, I remember. I remember all those years of crying, and I remember how God answered. And she said, we threw the biggest party when she was born. We invited everyone who'd prayed for us. And we told the whole story, the hard parts and the good part. And she said, it was like the whole room was saying, the Lord has done great things for us, and we are glad.

I want to tell you about a celebration in the Bible that I think is one of the most joyful moments in the whole Old Testament. It's in second Samuel six. King David was bringing the ark of the covenant, which represented God's presence, into Jerusalem. This was a huge moment for the whole nation. It meant God was dwelling with his people in their capital city.

And the Bible says David danced before the Lord with all his might. He was wearing a simple linen garment, and he was leaping and spinning, with shouting and the sound of trumpets. The king of Israel, dancing in the street like nobody was watching.

And his wife, Michal, looked out the window and saw him leaping and dancing, and she despised him in her heart. When he came home, she said, how glorious the king of Israel was today, uncovering himself in front of the servants' maids, like some vulgar fellow.

She was embarrassed. She thought a king should be dignified and proper. Not jumping around in the street.

And David said, it was before the Lord. I will celebrate before the Lord. And I'll be even more undignified than this.

I love that. David didn't care what people thought. He was so full of joy over what God had done that he couldn't hold it in.

I'm not saying you have to go dance in the street. But I wonder if sometimes we're a little too much like Michal. Too worried about looking proper. Too reserved to really celebrate. Too afraid of what people will think if we get excited about God.

And there's something else in that story I don't want you to miss. Before David danced, there had been a lot of fear and grief. The first time they tried to move the ark, it went badly, and a man died. David was afraid, and he left the ark at someone else's house for three months. So this celebration came after a season of fear and waiting. And I think that's part of why David's joy was so big. When God brings you through something hard, and then gives you good news, it's okay to let yourself feel that joy all the way.

So when God does something good in your life, let yourself celebrate. Laugh. Sing. Throw a party. Tell everyone. Let your joy be a little undignified, if you need to. God isn't embarrassed by your joy. He's delighted by it.

So here's what I'd like to leave you with. When good news comes, celebrate. God loves to celebrate, and he invented joy. Give him thanks, share it with others, let it build your faith, and be generous. Enjoy the good seasons fully, and hold them with open hands. And let your deepest joy be in him.

And here's one small step for today. Think of something good God has done in your life recently, big or small. Stop and thank him for it, out loud. And then tell one person about it, and let them rejoice with you.

Before you go, I'd love to pray for you.

Lord, thank you for the good things you've done in my life. Thank you for every answered prayer, every blessing, and every moment of joy. You have done great things for me, and I am glad. Help me not to rush past the good seasons, but to stop and thank you. Help me share my joy with others, and be generous with what you've given me. And let my deepest joy always be in you, the giver of every good gift. In Jesus' name, amen.

Go celebrate something today. He loves to see you happy. And he's the reason for every good thing.
"""),
        sermon("the_power_of_thank_you", "The Power of Thank You", "Gratitude · 1 Thessalonians 5 · Psalm 103", SceneKind.DAWN, """
Today's sermon is taken from First Thessalonians, chapter five.

Can I ask you a question? When was the last time you really stopped and said thank you to God? Not a quick, thanks for the food, before dinner. I mean really stopped, and thought about the good things in your life, and let yourself feel grateful.

For a lot of us, it's been a while. Life gets busy. We're focused on problems that need solving, bills that need paying, things that went wrong. And gratitude kind of gets pushed to the back. We notice what's missing a lot more than we notice what's there.

But I want to talk with you today about gratitude. Because I think it's one of the most powerful, life-changing things a person can practice. It changes your mood, your relationships, your health, and your faith. And it's something anyone can do, no matter what's going on in your life.

There's a verse in first Thessalonians five that's really short, but really challenging. In everything give thanks, for this is the will of God in Christ Jesus toward you.

In everything give thanks. Not for everything. In everything. There's a difference. You don't have to be thankful for cancer, or a divorce, or a job loss. But in the middle of those things, you can still find things to be thankful for. And the Bible says that's God's will for you.

And notice who wrote that. Paul. A man who'd been beaten, shipwrecked, thrown in prison, betrayed by friends, and nearly killed more than once. If anyone had a reason not to be thankful, it was Paul. And yet he wrote, in everything give thanks.

So here's what I want to share with you today. First, why gratitude matters so much. Second, what gets in the way of gratitude. And third, how to build a habit of thankfulness.

Let's start with the first one. Why does gratitude matter?

It matters because it's true. When we're grateful, we're seeing reality more accurately. The truth is, every breath you take is a gift. Every meal. Every person who loves you. Every sunrise. James one seventeen says, every good gift and every perfect gift is from above. When we're not grateful, it's not because there's nothing to be grateful for. It's because we're not seeing clearly.

It matters because it changes us. Researchers who study gratitude have found that people who practice it regularly tend to report being happier, sleeping better, having stronger relationships, and dealing with stress more effectively. It turns out God designed our minds and bodies to work better when we're thankful.

It matters because it fights worry. Remember Philippians four? In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God. Thanksgiving is right there in the middle of the cure for anxiety. When we thank God for what he's already done, it builds our trust that he'll take care of what's ahead.

And it matters because it honors God. Psalm fifty says, whoever offers the sacrifice of thanksgiving glorifies me. When we thank God, we're telling the truth about him. We're saying, you're good, and you've been good to me.

Okay, the second thing. What gets in the way of gratitude?

One big thing is entitlement. When we start to feel like we deserve good things, we stop being grateful for them. They just become expected. And then when we don't get what we think we deserve, we get angry or bitter.

The people of Israel had this problem in the wilderness. God rescued them from slavery in Egypt with incredible miracles. He split the Red Sea. He fed them with manna from heaven every single day. He gave them water from a rock. And yet, over and over, they complained. They said, we're tired of this manna. We remember the fish we ate in Egypt, and the cucumbers, and the melons, and the onions, and the garlic.

Think about that. They'd been slaves in Egypt. They were beaten and oppressed. And now they were remembering it fondly, because they missed the vegetables. And they were complaining about miracle bread that fell from the sky every morning.

It's so easy to look at them and shake our heads. But honestly, I do the same thing. God gives me so many good gifts, and I complain about the one thing I don't have.

Another thing that gets in the way is comparison. When we're always looking at what other people have, it's hard to be thankful for what we have.

Another is busyness. We're moving so fast that we don't stop long enough to notice the good things.

And another is pain. When we're hurting, it's really hard to be grateful. And I want to be gentle here. If you're in a really dark season, gratitude might feel impossible. And that's okay. God isn't standing over you saying, why aren't you more thankful? He's sitting with you in the pain. But even in the darkest seasons, sometimes a small bit of gratitude can be like a crack of light. A glimmer of hope.

There's a woman named Corrie ten Boom, who I've mentioned before, who was in a Nazi concentration camp with her sister Betsie. And the barracks they were in were terrible. Overcrowded, dirty, and infested with fleas.

And Betsie said, let's thank God for everything in these barracks. And Corrie said, even the fleas? And Betsie said, yes, even the fleas.

Corrie thought that was crazy. But they did it. And later, they found out that the guards wouldn't come into their barracks, because of the fleas. Which meant the women could hold Bible studies and prayer meetings without being caught. The fleas had been protecting them.

Now, I'm not saying everything bad has a hidden good purpose we'll always discover. But I love Betsie's attitude. She chose to give thanks in everything, even in a concentration camp. And it changed the atmosphere around her.

Okay, the third thing. How do you build a habit of gratitude?

The first one is, start a gratitude list. Every day, write down three things you're thankful for. They can be big or small. A good cup of coffee. A text from a friend. A warm bed. Your kid's laugh. The more you do it, the more you'll start to notice good things throughout the day.

The second one is, thank God first thing in the morning. Before you check your phone, before you start worrying about the day, say thank you. Thank you for this new day. Thank you for breath. Thank you for your love. Lamentations three says his mercies are new every morning. Start the day by noticing them.

The third one is, remember what God has done. Psalm one oh three says, praise the Lord, my soul, and don't forget all his benefits. Who forgives all your sins. Who heals all your diseases. Who redeems your life from destruction. Who crowns you with loving kindness and tender mercies. Who satisfies your desire with good things.

Don't forget all his benefits. We forget so easily. So take time to remember. Look back over your life, and think about all the times God came through. Write them down. Tell your kids about them.

The fourth one is, say thank you to people. Gratitude isn't just between you and God. It's also about the people in your life. Tell your spouse what you appreciate about them. Write a note to a teacher who made a difference. Thank the cashier, the waiter, the nurse. Gratitude spreads.

The fifth one is, turn complaints into thanks. When you catch yourself complaining, try to flip it. Instead of, I have so much laundry to do, try, thank you that I have clothes to wear and a family to take care of. Instead of, I have to go to work, try, thank you that I have a job. It doesn't make the hard things disappear. But it changes how you see them.

And the sixth one is, give thanks in hard times too. In everything give thanks. When you're going through something difficult, look for anything you can be thankful for. A friend who's been there. Strength for today. God's presence. It might be small. But even small gratitude can carry you a long way.

I think about an old man I heard about who lived in a nursing home. He was nearly blind, could barely walk, and most of his friends had died. And yet, every time someone visited him, he was full of gratitude. He'd say, thank you for coming. Thank God for this sunshine. Thank God for these good nurses. Thank God I can still hear the birds.

And someone asked him once, how can you be so thankful, with everything you've lost? And he said, I decided a long time ago that I'd rather count my blessings than my troubles. Because my blessings outnumber my troubles. I just have to remember to count them.

I want to share one more story about gratitude from the Bible, because it happened in one of the darkest places imaginable. In Acts sixteen, Paul and his friend Silas were in a city called Philippi. And they'd been preaching, and they freed a young slave girl from a spirit that was controlling her. Her owners had been making money off of her, and when they realized they couldn't anymore, they were furious.

So they dragged Paul and Silas to the authorities. And a crowd joined in. And the officials had Paul and Silas stripped and beaten with rods. The Bible says they laid many stripes on them. And then they threw them into the inner prison, and fastened their feet in the stocks.

Think about that. Their backs were torn open and bleeding. Their feet were locked in wooden stocks. They were in the deepest, darkest part of the prison. It was the middle of the night.

And the Bible says, at midnight Paul and Silas were praying and singing hymns to God, and the prisoners were listening to them.

At midnight. In chains. Bleeding. And they were singing.

I don't think they were singing because they felt great. I think they were singing because they knew God was still good, even when their situation wasn't. And their gratitude and praise filled that dark prison.

And then suddenly, there was a great earthquake, and the foundations of the prison were shaken, and all the doors flew open, and everyone's chains came loose. And the jailer, who thought the prisoners had escaped, was about to kill himself. But Paul shouted, don't harm yourself, for we're all here.

And the jailer came trembling and fell down before them and asked, sirs, what must I do to be saved? And that night, the jailer and his whole family came to faith in Jesus.

Now, I'm not saying that if you sing in a hard place, an earthquake will open your prison doors. But I am saying that praise and gratitude in dark places is powerful. It changes the atmosphere. It changes us. And sometimes, it changes the people listening.

And notice that the other prisoners were listening. When you choose gratitude in a hard season, people notice. Your kids notice. Your coworkers notice. Your friends notice. It might be the thing that points someone else to God.

So here's what I'd like to leave you with. Gratitude is powerful. It helps you see clearly, it changes you, it fights worry, and it honors God. In everything give thanks. Not because everything is good, but because God is good, and he's given you more than you realize.

And here's one small step for today. Before you go to sleep tonight, write down five things you're thankful for from today. Just five. And then thank God for each one.

Before you go, I'd love to pray for you.

Lord, thank you. Thank you for every good gift in my life, the big ones and the small ones. Thank you for breath, and food, and the people who love me. Thank you for forgiving my sins, and for loving me so faithfully. Forgive me for the times I've complained instead of giving thanks. Open my eyes to see your goodness all around me. Help me give thanks in everything, even in the hard seasons. And let my life be full of gratitude. In Jesus' name, amen.

Count your blessings today. You might be surprised how many there are. And every one of them comes from him.
"""),
        sermon("happiness_and_joy", "Happiness, and Something Deeper", "Joy · John 15 · Philippians 4", SceneKind.MEADOW, """
Today's sermon is taken from John, chapter fifteen.

Everybody wants to be happy. Right? If you ask most people what they want out of life, a lot of them will say something like, I just want to be happy. I want my kids to be happy. I want to find something that makes me happy.

And there's nothing wrong with that. Happiness is a good thing. God made us to enjoy life. A warm summer day, a great meal with friends, a funny movie, a vacation at the beach. Those things make us happy, and that's a gift.

But here's what I've noticed. Happiness is kind of fragile. It depends a lot on what's happening around us. When things are going well, we're happy. When things go wrong, the happiness disappears. A great day can be ruined by one bad phone call. And a lot of people spend their whole lives chasing happiness, moving from one thing to the next, and never quite catching it.

So today, I want to talk with you about something deeper than happiness. Something the Bible calls joy. Because I think joy is what we're actually looking for, even when we think we're looking for happiness.

On the night before he died, Jesus spent a long time talking with his disciples. And in John fifteen, he said this. I am the vine. You are the branches. He who remains in me, and I in him, bears much fruit, for apart from me you can do nothing. And then a little later, he said, I have spoken these things to you, that my joy may remain in you, and that your joy may be made full.

That my joy may remain in you, and that your joy may be full. Jesus wanted his disciples to have his joy. Full joy. Not a little bit. Full.

And remember when he said that. The night before he was crucified. He knew what was coming. And he was talking about joy.

So here's what I want to share with you today. First, the difference between happiness and joy. Second, where real joy comes from. And third, how to grow in joy, even in hard times.

Let's start with the first one. What's the difference?

I think the simplest way to put it is this. Happiness depends on what's happening. Joy depends on who's with you.

Happiness is about circumstances. If the circumstances are good, you're happy. If they're bad, you're not. And that's normal. It's how emotions work.

Joy is deeper. It's a settled confidence that God is good, that he loves you, and that he's in control, no matter what's happening around you. Joy can exist even when happiness doesn't.

Think about it like the ocean. On the surface, the waves can be crashing. There can be storms and wind and huge swells. But if you go down deep enough, the water is calm. The storm doesn't reach down there.

Happiness is like the surface of the ocean. It goes up and down with the weather. Joy is like the deep water. It stays calm, even when the surface is wild.

Paul wrote his letter to the Philippians from prison. He was chained up, not knowing if he'd be released or executed. And yet, that letter is sometimes called the epistle of joy, because he talks about joy and rejoicing so many times. He said, rejoice in the Lord always. Again I will say, rejoice.

He wasn't happy about being in prison. But he had joy. Because his joy wasn't based on his circumstances. It was based on Jesus.

Okay, the second thing. Where does real joy come from?

Jesus said it comes from remaining in him. Like a branch connected to a vine. A branch doesn't have to try really hard to produce grapes. It just stays connected to the vine, and the life of the vine flows through it, and the fruit comes naturally.

Galatians five says, the fruit of the Spirit is love, joy, peace, patience, kindness, goodness, faith, gentleness, and self-control. Joy is a fruit of the Spirit. It's something God grows in us, as we stay connected to him.

So joy isn't something you can manufacture by trying really hard to be positive. It comes from relationship with God. From knowing him, trusting him, spending time with him.

Psalm sixteen says, in your presence is fullness of joy. Not in getting everything we want. In his presence.

There's a man named C. S. Lewis, who wrote the Chronicles of Narnia. Before he became a Christian, he'd spent years searching for something he called joy. A deep longing that he'd experience in moments, like when he read a beautiful story, or saw a beautiful landscape. But it would always slip away.

And when he finally came to faith in Christ, he wrote a book about his journey called Surprised by Joy. And he realized that all those moments of longing had been pointing him to God. The joy he'd been chasing was really a longing for God himself.

I think that's true for a lot of us. We chase happiness in relationships, in success, in possessions, in experiences. And those things can be good. But they can't fill the deepest longing in our hearts. Only God can.

Augustine said it this way, sixteen hundred years ago. You have made us for yourself, O Lord, and our heart is restless until it rests in you.

Okay, the third thing. How do you grow in joy, even in hard times?

The first one is, stay connected to the vine. Spend time with God every day. Read his Word. Pray. Worship. Not as a duty, but as a way of staying connected to the source of joy. Jesus said, remain in me. The more you remain in him, the more his joy will flow through you.

The second one is, practice gratitude. Gratitude and joy are close friends. When you take time to notice and thank God for his gifts, it opens your heart to joy. First Thessalonians five says, rejoice always, pray without ceasing, in everything give thanks. Those three go together.

The third one is, remember the big picture. When things are hard, it's easy to lose perspective. But for those who follow Jesus, the end of the story is good. Hebrews twelve says that Jesus, for the joy that was set before him, endured the cross. He looked past the suffering to the joy on the other side. And we can too. Our present troubles aren't the end of the story.

The fourth one is, serve others. One of the surprising things about joy is that it often comes when we stop focusing on ourselves. When you help someone else, love someone else, serve someone else, joy has a way of showing up. Jesus said it's more blessed to give than to receive.

The fifth one is, spend time with joyful people. Joy is contagious. If you spend all your time with negative, complaining people, it'll rub off on you. But if you spend time with people who have deep joy, that'll rub off on you too.

And the sixth one is, don't fake it. Joy isn't pretending everything's fine. You can have joy and still cry. You can have joy and still grieve. Jesus wept at his friend's tomb, and he was full of joy. The two can exist together. Joy isn't the absence of sadness. It's the presence of God, even in sadness.

I think about a woman I heard about who'd been through a lot of hard things. She lost her husband young, raised three kids on her own, and battled cancer twice. And everyone who knew her said she was one of the most joyful people they'd ever met. She was always laughing, always encouraging other people.

And someone asked her once, how do you have so much joy after everything you've been through? And she said, honey, I've had plenty of unhappy days. But I've never had a day without joy. Because I've never had a day without Jesus.

I want to spend a little more time on something Jesus said, because I think it shows us the difference between chasing happiness and finding joy. In Matthew thirteen, he told two very short stories. He said, the kingdom of heaven is like a treasure hidden in a field, which a man found, and hid. In his joy, he goes and sells all that he has, and buys that field.

And then he said, the kingdom of heaven is like a man who is a merchant seeking fine pearls, who having found one pearl of great price, he went and sold all that he had, and bought it.

Notice the phrase, in his joy. The man sold everything he had. Everything. And he did it with joy. Because he'd found something worth more than everything else combined.

I think a lot of people imagine following Jesus as giving up things that make you happy, and settling for a life that's kind of boring and restrictive. But Jesus describes it the opposite way. It's like finding a treasure so valuable that you'd gladly give up everything else to have it. Not out of duty. Out of joy.

The man didn't feel like he was losing anything. He felt like he'd won the lottery.

That's what knowing God is like, when we really see him for who he is. The happiness we chase in other things is like loose change. Good, but small. Knowing God is the treasure in the field. And when we find it, the other things don't matter quite as much anymore. We can enjoy them, but we don't need them to be okay.

There's also a really honest verse in Psalm thirty that I think about a lot. Weeping may stay for the night, but joy comes in the morning. Notice it doesn't say weeping won't come. It will. There will be nights of crying. But the psalm writer is saying, the night isn't the end. Morning always comes. And with it, joy.

Some nights are really long. Some seasons of weeping last a lot longer than one night. But the promise stands. For people who belong to God, joy is always on the way. It might not come by tomorrow, but it's coming. And in the meantime, even in the dark, the deep water stays calm, because he's there.

Habakkuk was a prophet who lived through really hard times. And he wrote something at the end of his book that I think is one of the most beautiful statements of joy in the Bible. He said, though the fig tree doesn't flourish, nor fruit be in the vines, the labor of the olive fails, the fields yield no food, the flocks are cut off from the fold, and there is no herd in the stalls, yet I will rejoice in the Lord. I will be joyful in the God of my salvation.

He's basically saying, even if everything falls apart, the crops fail, the animals die, and I lose everything, I'll still have joy. Because my joy is in God, and he's still here.

So here's what I'd like to leave you with. Happiness is a good gift, but it comes and goes with your circumstances. Joy is deeper. It comes from God's presence, and it can stay with you, even in the storm. Stay connected to the vine, practice gratitude, remember the big picture, serve others, and let his joy fill you up.

And here's one small step for today. Take ten minutes, and just spend time with God. No agenda. No list of requests. Just tell him you love him, and thank him for being with you. And see if a little bit of joy doesn't show up.

Before you go, I'd love to pray for you.

Lord, thank you for the good gift of happiness. But thank you even more for the deeper gift of joy. Help me stay connected to you, like a branch to the vine. Let your joy remain in me, and let my joy be full. When circumstances are hard, help me remember that you're with me, and that the end of my story is good. Fill me with joy that doesn't depend on what's happening, but on who you are. In Jesus' name, amen.

Happiness is a visitor. Joy is a resident. Let him move in today.
"""),
        sermon("when_you_need_a_fresh_start", "When You Need a Fresh Start", "New beginnings · Isaiah 43 · 2 Corinthians 5", SceneKind.DAWN, """
Today's sermon is taken from Isaiah, chapter forty-three.

There's something about a new beginning that feels hopeful, isn't there? The first day of a new year. A new job. A new city. A clean notebook. A fresh start after a hard season. There's this sense that maybe, this time, things could be different.

But sometimes, a fresh start feels really far away. Maybe you've made a mess of things, and you don't know how to start over. Maybe you've been stuck in the same patterns for years, and you've almost given up on change. Maybe you've lost something important, and you don't know how to rebuild. Maybe you just feel tired of your life the way it is, and you're longing for something new, but you don't know what.

If you need a fresh start right now, I want to talk with you today. Because God is the God of new beginnings. It's one of the things he loves to do most.

In Isaiah forty-three, God spoke to his people when they were in exile, far from home, with everything they knew destroyed. And he said this. Don't remember the former things, and don't consider the things of old. Behold, I will do a new thing. It springs forth now. Don't you know it? I will even make a way in the wilderness, and rivers in the desert.

I will do a new thing. God wasn't just going to fix the old thing. He was going to do something new. A way where there was no way. Water in a dry desert.

And in second Corinthians five, Paul wrote, therefore if anyone is in Christ, he is a new creation. The old things have passed away. Behold, all things have become new.

All things have become new. That's the heart of the gospel. Not just a little improvement. A whole new creation.

So here's what I want to share with you today. First, God loves to give fresh starts. Second, what keeps us stuck. And third, how to step into a new beginning.

Let's start with the first one. God loves fresh starts.

The whole Bible is full of new beginnings. After the flood, God gave Noah and his family a fresh start, and put a rainbow in the sky as a promise. When Abraham was seventy-five, God called him to start a whole new life in a new land. When Moses had failed and fled to the wilderness, God met him in a burning bush and gave him a new purpose at eighty years old.

When Israel had been in slavery for four hundred years, God brought them out into freedom. When they'd been in exile for seventy years, God brought them home.

And in the New Testament, Jesus kept giving people fresh starts. A woman caught in adultery. A tax collector named Zacchaeus. A fisherman who'd denied him three times. A man who'd been persecuting Christians, named Saul, who became Paul.

And the ultimate fresh start, of course, is the resurrection. Jesus died, and three days later, he rose to a brand new life. And because he did, we can too.

There's a verse in Lamentations three that I love. It's in the middle of a book about grief and loss. And it says, it is because of the Lord's loving kindnesses that we are not consumed, because his compassions don't fail. They are new every morning. Great is your faithfulness.

New every morning. Every single day, God's mercy starts fresh. You don't have to wait for New Year's. You don't have to wait until you've cleaned up your act. Every morning is a new beginning with God.

Okay, the second thing. What keeps us stuck?

One thing is the past. We keep looking back at what we did, or what was done to us, or what we lost. And it keeps us from moving forward. That's why God said, don't remember the former things. Not that we should forget everything, or pretend it didn't happen. But we shouldn't let it define our future.

Paul said in Philippians three, one thing I do. Forgetting the things which are behind, and stretching forward to the things which are before, I press on toward the goal. Forgetting what's behind. Paul had a lot in his past he could've been stuck on. He'd persecuted Christians. He'd watched people be killed. But he chose to press forward.

Another thing is fear. Change is scary. Even when our current situation is bad, at least it's familiar. A new beginning means stepping into the unknown. And that can feel really risky.

Remember when the people of Israel were finally free from slavery in Egypt? They'd been crying out for deliverance for years. And then, as soon as they got into the wilderness, they started saying, let's go back to Egypt. At least there we had food. They were so scared of the unknown that they wanted to go back to slavery.

Another thing is lack of belief. Sometimes we just don't believe change is possible. We've tried before, and failed. We think, this is just how I am. This is just how my life is. Nothing's ever going to change.

But God says, I will do a new thing. Don't you see it? Sometimes the new thing is already starting, and we just haven't noticed yet.

Okay, the third thing. How do you step into a new beginning?

The first step is, bring your past to God. Whatever you're carrying, the mistakes, the regrets, the hurts, bring them to him. Confess what needs to be confessed. Grieve what needs to be grieved. Forgive what needs to be forgiven. And then let him take it. You can't start fresh while you're still holding on to everything from before.

The second step is, believe that God can make you new. If you're in Christ, you're a new creation. That's not a feeling. It's a fact. You might not feel new. But God says you are. And the more you believe it, the more you'll start to live like it.

The third step is, take one small step. A fresh start doesn't usually happen all at once. It happens one step at a time. Maybe it's making one phone call. Signing up for one class. Having one honest conversation. Going to one meeting. Throwing out one thing that's been holding you back. Don't try to change your whole life in one day. Just take the next step.

The fourth step is, get support. New beginnings are hard to do alone. Find people who will encourage you, pray for you, and hold you accountable. A friend, a mentor, a small group, a counselor. People who believe you can change, even when you don't.

The fifth step is, be patient with yourself. Change takes time. You might stumble. You might have days when you slip back into old patterns. That's okay. Remember, his mercies are new every morning. If you fall today, tomorrow is a new beginning. Get back up and keep going.

And the sixth step is, look for the new thing God is doing. Ask him, what new thing are you doing in my life? Where are you making a way in my wilderness? Sometimes the new beginning isn't what we expected. It might look different from what we planned. But if God is in it, it'll be good.

There's a man I heard about who spent most of his twenties in and out of jail. Drugs, theft, fights. He said he'd burned every bridge he had. His family didn't trust him. He couldn't keep a job. And he said, I really believed I was a lost cause.

And during one of his times in jail, a volunteer from a local church started visiting him. Every week, for months. And that volunteer kept telling him, God isn't done with you. You can have a new life. And eventually, he believed it. He gave his life to Jesus.

When he got out, he joined a recovery program. He got a job washing dishes. He started going to church every week. It was slow. It was hard. He said there were times he almost went back to his old life. But he kept taking one step at a time. And now, years later, he's married, he has kids, and he leads a ministry that visits people in jail.

He said, I used to think a fresh start was for other people. Now I know it's for anybody who'll take it.

I want to spend a few more minutes on Paul's story, because I think it's one of the most dramatic fresh starts in all of history.

Before he was Paul, he was Saul. And Saul was a very religious man. He'd studied under one of the most respected teachers of his day. He was zealous for God, or at least he thought he was. And when the followers of Jesus started spreading their message, Saul saw them as a dangerous threat. So he hunted them down. He went from house to house, dragging men and women off to prison. When a young believer named Stephen was stoned to death, Saul stood there and approved of it, holding the coats of the people throwing the stones.

And then he got permission to go to the city of Damascus and arrest any believers he found there. And on the road to Damascus, a light from heaven suddenly flashed around him. And he fell to the ground, and heard a voice saying, Saul, Saul, why are you persecuting me?

And Saul said, who are you, Lord? And the voice said, I am Jesus, whom you are persecuting.

Saul was blinded. He had to be led by the hand into the city. And for three days, he couldn't see, and he didn't eat or drink.

And here's the part I love. God spoke to a believer in Damascus named Ananias, and told him to go and pray for Saul. And Ananias was terrified. He said, Lord, I've heard about this man, how much evil he's done to your people. And God said, go, for he is my chosen vessel to bear my name before the nations.

So Ananias went. And he walked into the room where Saul was, the man who'd come to arrest people like him. And he laid his hands on him, and the first words he said were, brother Saul.

Brother Saul. Can you imagine how that must have sounded to Saul? The man he'd come to destroy was calling him brother. And immediately, something like scales fell from Saul's eyes, and he could see again. And he was baptized, and he started preaching that Jesus was the Son of God.

And this man, who'd been the church's worst enemy, became its greatest missionary. He traveled thousands of miles, planted churches all over the Roman world, and wrote much of the New Testament.

If God could give Saul a fresh start, he can give you one too. There's nothing you've done that puts you beyond his reach. And sometimes, God sends an Ananias into our lives. Someone brave enough to walk into our mess and say, brother, sister, God isn't finished with you. Maybe you need an Ananias right now. Or maybe God wants you to be one for someone else.

So here's what I'd like to leave you with. God is the God of new beginnings. His mercies are new every morning. If you're in Christ, you're a new creation. Bring your past to him, believe he can make you new, and take one small step forward. He's doing a new thing. Don't you see it?

And here's one small step for today. Write down one area of your life where you want a fresh start. And then write down one small step you can take this week toward that new beginning. And pray, Lord, do a new thing in me.

Before you go, I'd love to pray for you.

Lord, I need a fresh start. You know what I'm carrying from the past, and how stuck I feel. Thank you that your mercies are new every morning. Thank you that in Christ, I'm a new creation. I bring you my past, my regrets, and my fears. Take them. Make me new. Help me believe that change is possible. Give me courage to take the next step, and people to walk with me. And do a new thing in my life. Make a way in my wilderness. In Jesus' name, amen.

Today is a new day. His mercy is fresh this morning. Take one step into the new thing he's doing.
"""),
        sermon("when_you_face_a_big_decision", "When You Face a Big Decision", "Guidance · Proverbs 3 · James 1", SceneKind.MOUNTAIN, """
Today's sermon is taken from Proverbs, chapter three.

Some decisions are easy. What to eat for lunch. What to watch tonight. Which shirt to wear. But then there are the big ones. The ones that keep you up at night. The ones where you know your choice is going to change the direction of your life.

Should I take this job, or stay where I am? Should I move across the country? Should I marry this person? Should I go back to school? Should I put my mom in assisted living? Should I start this business? Should I end this relationship? Should we have another baby?

And with big decisions comes a lot of pressure. What if I choose wrong? What if I miss God's will for my life? What if I regret this forever?

If you're facing a big decision right now, I want to talk with you today. Because God cares about your decisions. He wants to guide you. And I think he's a lot more willing to help than we sometimes realize.

There's a passage in Proverbs three that a lot of people know. Trust in the Lord with all your heart, and don't lean on your own understanding. In all your ways acknowledge him, and he will make your paths straight.

Notice a few things in that verse. First, trust him with all your heart. Not part of it. All of it. Second, don't lean on your own understanding. That doesn't mean don't think. It means don't depend only on what you can figure out. Third, in all your ways acknowledge him. Bring him into every part of the decision. And then, the promise. He will make your paths straight.

And there's another verse in James one that I think is so encouraging. If any of you lacks wisdom, let him ask of God, who gives to all liberally and without reproach, and it will be given to him.

Without reproach. That means God won't scold you for asking. He won't say, why don't you know this already? He gives wisdom generously, to anyone who asks.

So here's what I want to share with you today. First, how God guides us. Second, some practical steps for making big decisions. And third, what to do if you're still not sure.

Let's start with the first one. How does God guide us?

I think sometimes we imagine that God's will is like a tightrope. One narrow path, and if we step even a little bit off it, we've ruined everything. And that makes decisions terrifying.

But I don't think that's usually how God works. I think his will is often more like a big field with fences around it. The fences are the things he's clearly told us not to do in his Word. And inside the fences, there's a lot of freedom. Lots of good choices we could make that would all honor him.

So the first way God guides us is through his Word. The Bible tells us so much about God's will. It tells us to love God and love people. To be honest. To be generous. To be faithful in marriage. To care for the poor. To work hard. To forgive. If a decision would require you to clearly disobey something God has said, you already have your answer.

The second way God guides us is through wisdom. God gave you a mind, and he wants you to use it. Think things through. Weigh the pros and cons. Look at the facts. Wisdom isn't the opposite of faith. It's a gift from God.

The third way God guides us is through other people. Proverbs fifteen says, where there is no counsel, plans fail. But in a multitude of counselors they are established. God often speaks through wise, godly people in our lives. A spouse, a parent, a pastor, a mentor, a trusted friend.

The fourth way God guides us is through circumstances. Sometimes God opens doors, and sometimes he closes them. In Acts sixteen, Paul tried to go into one region to preach, and the Holy Spirit stopped him. Then he tried another region, and again, the Spirit didn't allow it. And then Paul had a vision of a man from Macedonia saying, come over and help us. And so he went, and that's how the gospel came to Europe.

And the fifth way God guides us is through peace. Colossians three fifteen says, let the peace of God rule in your hearts. That word rule is like an umpire in a game, making the call. Sometimes, as you pray about a decision, you'll feel a deep sense of peace about one direction, and unease about another. That peace can be a way God guides you.

Okay, the second thing. Some practical steps for making big decisions.

The first step is, pray. Bring the decision to God. Ask him for wisdom, like James says. And not just once. Keep praying about it. Spend time listening, not just talking. Jesus himself, before he chose his twelve disciples, spent the whole night in prayer.

The second step is, check it against Scripture. Is there anything in the Bible that speaks to this decision? Would one choice require you to do something God clearly says not to do?

The third step is, gather information. Do your research. Ask questions. Visit the place. Talk to people who've made similar decisions. Get the facts. Proverbs eighteen says, the heart of the discerning gets knowledge. The ears of the wise seek knowledge.

The fourth step is, get wise counsel. Talk to a few people you trust, who love God and love you. Be honest about what you're considering. Listen to their perspective, especially if it's different from yours. Sometimes other people can see things we can't.

The fifth step is, examine your motives. Why do you want to make this choice? Is it out of fear? Pride? Greed? A desire to please people? Or is it out of love for God and others? Our motives matter. Proverbs sixteen says, all the ways of a man are clean in his own eyes, but the Lord weighs the motives.

The sixth step is, consider the long term. How will this decision affect you, your family, your faith, five or ten years from now? Sometimes the choice that looks best right now isn't the best in the long run.

And the seventh step is, make the decision and move forward in faith. At some point, after you've prayed and thought and asked for counsel, you have to decide. You'll probably never have perfect certainty. But you can trust that God is with you, and that he can guide you even after you've made the choice.

Okay, the third thing. What if you're still not sure?

Sometimes you do all of that, and you still don't have a clear answer. Both options seem good. Or both seem hard. And you just don't know.

Here's what I'd say. First, it's okay to wait, if you can. Sometimes clarity comes with time. Psalm twenty-seven says, wait for the Lord.

But second, if you have to decide and you've done your best to seek God, it's okay to just choose. Remember the field with fences. If both options are inside the fences, God can work through either one. Romans eight twenty-eight says, all things work together for good for those who love God. He's not going to abandon you because you picked door number two instead of door number one.

And third, remember that God's main concern isn't always the specific choice you make. It's who you're becoming as you make it. Are you trusting him? Are you seeking him? Are you growing in love? Romans twelve says the will of God is that we'd be transformed by the renewing of our minds. That's his will for every decision. That you'd become more like Jesus.

I think about a young couple I heard about who were trying to decide whether to move across the country for a job opportunity. It meant leaving their families, their church, everything familiar. They prayed for weeks. They talked to their pastor and their parents. They made lists. And they still felt torn.

And finally, the husband said, I don't think God's going to write the answer in the sky. I think we've done what we can. Both options seem good. Let's make a choice, and trust him with it. So they moved.

And they said the first year was really hard. They were lonely, and they missed home. But over time, they found a great church, made new friends, and both of them grew in their faith in ways they never would have if they'd stayed. And they said, looking back, we can see God's hand in it. But even if we'd stayed, we believe he would've been faithful there too.

I want to tell you about one more decision in the Bible, because I think it shows how God can guide someone who's genuinely trying to follow him, even when they're scared. It's the story of Esther.

Esther was a young Jewish woman who became queen of Persia. And nobody in the palace knew she was Jewish. And then a powerful official named Haman convinced the king to sign a law that would wipe out all the Jewish people in the empire on a certain day.

Esther's cousin Mordecai, who'd raised her, sent her a message. He said, you have to go to the king and beg for your people.

But there was a problem. In Persia, anyone who went to the king without being called could be put to death, unless the king held out his golden scepter to them. And Esther hadn't been called to see the king in thirty days. So going to him could cost her her life.

So she had a huge decision to make. Stay safe and silent, or risk everything.

And Mordecai sent her another message. He said, don't think that you'll escape in the king's house any more than all the Jews. For if you remain silent now, then relief and deliverance will come to the Jews from another place, but you and your father's house will perish. Who knows if you haven't come to the kingdom for such a time as this?

For such a time as this. Mordecai was saying, maybe God put you in this exact place, at this exact moment, for this exact decision.

And here's what Esther did. She didn't rush. She said, go, gather all the Jews in the city, and fast for me. Don't eat or drink for three days, night or day. I and my maidens will also fast. And then I'll go to the king, which is against the law. And if I perish, I perish.

So she prayed and fasted, and she asked her community to pray and fast with her. And then she made her decision, and she stepped out in faith. And the king held out his scepter to her. And through a series of events, God used Esther to save her people.

I see in Esther a really good pattern for big decisions. She took it seriously. She sought God through prayer and fasting. She asked other people to pray with her. And then, when the time came, she acted with courage, and trusted God with the outcome. If I perish, I perish.

Maybe the decision you're facing is one of those for such a time as this moments. Maybe God has put you exactly where you are for a reason. Seek him. Ask others to pray with you. And then step out, and trust him with whatever comes.

So here's what I'd like to leave you with. When you face a big decision, you don't have to be afraid. God wants to guide you, and he gives wisdom generously to anyone who asks. Pray, check it against his Word, gather information, get counsel, examine your motives, and then step out in faith. Trust him with all your heart, and he'll make your paths straight.

And here's one small step for today. Write down the decision you're facing. Then pray James one five over it. Lord, I lack wisdom, and I'm asking you for it. And then pick one person you trust, and ask them to talk through it with you this week.

Before you go, I'd love to pray for you.

Lord, you know the decision I'm facing, and how heavy it feels. Thank you that you care about my choices, and that you give wisdom generously, without scolding me for asking. I'm asking now. Give me wisdom. Guide me through your Word, through wise people, through circumstances, and through your peace. Show me my motives. Help me trust you with all my heart, and not lean on my own understanding. And whatever I choose, make my paths straight. In Jesus' name, amen.

You don't have to see the whole road. Just trust the one who's walking it with you. He'll make your path straight.
"""),
        sermon("when_you_have_doubts", "When You Have Doubts", "Doubt · John 20 · Mark 9", SceneKind.NIGHT, """
Today's sermon is taken from John, chapter twenty.

Turn with me to John twenty. After the resurrection. The disciples are in a locked room. They are frightened. And Jesus appears to them — right there in that room. He shows them his hands. He shows them his side. And the Bible says the disciples were glad when they saw the Lord.

But Thomas was not there.

Thomas was not there that day. And when the other disciples found him and said — we have seen the Lord — Thomas said, unless I see the nail marks in his hands, and put my finger in those marks, and put my hand in his side — I will not believe.

Now I want to ask you something. Are you hard on Thomas? Are you sitting there shaking your head at him? Do not be too quick.

Because Thomas had watched. He had been there for the arrest. He had seen the trial. He had watched what they did to Jesus on that cross. The man he gave up everything to follow — the man he believed was the Messiah — was now dead and in a tomb. Three days.

His heart was shattered. And so when the others said, he is risen — Thomas said, that is too good to be true. I need to see it myself.

That is not weakness. That is a man who had been hurt so deeply that his mind could not let his heart hope again. Because hope — when it has been crushed once — is terrifying to pick back up.

Can you see it?

And then — eight days later — the disciples are together again. And Thomas is there this time. And Jesus appears. And he looks directly at Thomas. Directly at him. And he says — put your finger here. See my hands. Reach out your hand and put it into my side.

He knew. Jesus knew exactly what Thomas had said. The nail marks. The side. And Jesus shows up — not to scold Thomas — but to meet him exactly where he was.

He says — stop doubting, and believe.

And Thomas says — my Lord and my God.

My Lord and my God. That is the highest declaration of faith in the entire Gospel of John. The man with the most doubts — made the highest declaration.

Do not ever let anyone tell you that your questions disqualify you from faith. The road through doubt — walked honestly, walked toward Jesus — that road leads to the deepest faith of all.

Now turn with me to Mark chapter nine. A father brings his son to Jesus. The boy has been suffering since childhood. This father has been carrying this for years. And he says to Jesus — if you can do anything, take pity on us and help us.

If you can.

And Jesus answers him — if you can? Everything is possible for one who believes.

And then — this is the verse I want you to hold — the father cries out. And he says, I do believe! Help me overcome my unbelief!

He believes. And he does not believe. Both things are true in the same sentence. And he brings both of them to Jesus.

That is the most honest prayer in the Bible. And Jesus heals his son.

Faith does not require the absence of doubt. Faith requires bringing your doubt to Jesus. Faith is saying — Lord, here is what I believe, and here is what I struggle to believe, and I am bringing all of it to you.

The disciples who were locked in that room — they had doubts. They were frightened. But when they had encountered the risen Christ themselves — when they saw him, touched him, ate breakfast with him on the beach — their doubt did not destroy their faith. It deepened it. Because they had seen him on the other side of the question.

What question are you carrying today? Bring it to him. Not around him. To him. Directly. Tell him what you believe and what you are struggling to believe. He will meet you in that exact place. He met Thomas there. He met that father there. He will meet you there.

Pray with me.

Lord, I believe. Help my unbelief. Here is what I know, and here is what I am struggling with. I am not running from you with my questions — I am running to you. Meet me here, the way you met Thomas. Show me what I need to see. In Jesus' name, amen.

Bring your questions to him today. That is not doubt. That is faith reaching for something real.


"""),
        sermon("when_trials_keep_coming", "When Trials Keep Coming", "Trials · James 1 · Romans 5", SceneKind.MOUNTAIN, """
Today's sermon is taken from James, chapter one.

Turn with me. James chapter one, verse two. And I want you to hear this carefully. James writes — consider it pure joy, my brothers and sisters, whenever you face trials of many kinds.

Count it all joy.

Now I need to ask you something. Have you ever read that verse and wanted to argue with it? Count it joy when trials come? Really? Have you read this correctly, James?

Yes. He read it correctly. And he meant it. But I want to show you that James is not being dismissive of your pain. He is not saying smile through the suffering. He is saying something much deeper than that. He is saying — there is something being built in you in this moment that cannot be built any other way.

Look at verse three. Because the testing of your faith produces perseverance. And then verse four. Let perseverance finish its work so that you may be mature and complete, not lacking anything.

Mature. Complete. Not lacking anything.

James is saying that the trial is not the destination — the destination is the person you become on the other side of it. The trial is the furnace. And the furnace does not destroy the gold. It purifies it.

Can you see it?

Now turn with me to Romans chapter five. Paul says something that lines up exactly with what James is saying. Verse three and four. We also glory in our sufferings, because we know that suffering produces perseverance; perseverance produces character; and character produces hope.

Suffering. Perseverance. Character. Hope.

That is a chain. Each one produces the next. And it all starts with the thing you least want. The thing you have been praying to get out of.

But here is the question Paul is asking. Do you trust the chain?

Because if you do — then the suffering looks different. Not easier. Different. You stop asking only, when does this end, and you also start asking, what is being built in me right now?

Let me give you a picture of this. Abraham waited for a son. Twenty-five years. Twenty-five years between the promise and the birth. Can you imagine that? Every year that passed, every gray hair, every friend who had grandchildren already — twenty-five years.

And the Bible does not say Abraham never struggled with that wait. Romans four tells us he faced the fact that his body was as good as dead and Sarah's womb was dead. He faced it. He did not pretend the trial was not real. But the Bible says he did not waver through unbelief. He was strengthened in his faith and gave glory to God.

He stayed in the furnace. And God kept his promise.

Now I want to say something to the person who has been in a trial for a long time. Not days. Not weeks. Years. And you have prayed, and you have held on, and it has not let up. You are exhausted. You are starting to wonder if you misunderstood God, or if he forgot you, or if something is wrong with your faith.

Nothing is wrong with your faith. Abraham waited twenty-five years. Joseph waited years in a pit and a prison. The disciples waited in that upper room not knowing what was coming next.

The wait is not the absence of God's work. The wait is often the deepest part of God's work.

James says in verse twelve — blessed is the one who perseveres under trial, because having stood the test, that person will receive the crown of life that the Lord has promised to those who love him.

The crown of life. That is waiting at the end of this. Not a participation ribbon. A crown. For those who stood the test.

You are still standing. That is not nothing. That is everything.

Pray with me.

Lord, I will not pretend this trial is easy. I am tired. But I believe you have a purpose in this, and I believe you are with me in it. Build in me what can only be built here. Let perseverance do its work. And when this is over, let me be someone who can point back and say — God was faithful in that furnace. In Jesus' name, amen.

Stay in it. What God is building in you right now cannot be built anywhere else.


"""),
        sermon("when_pride_gets_in_the_way", "When Pride Gets in the Way", "Humility · Philippians 2 · Luke 18", SceneKind.DAY, """
Today's sermon is taken from Philippians, chapter two.

Pride is a funny thing. It's really easy to spot in other people, and really hard to see in ourselves. We notice right away when someone else is arrogant, or bragging, or acting like they're better than everyone. But our own pride? That usually hides pretty well.

And pride doesn't always look like arrogance. Sometimes it looks like never being able to admit you're wrong. Sometimes it looks like refusing to ask for help. Sometimes it looks like getting defensive every time someone gives you feedback. Sometimes it looks like needing to be right in every argument. Sometimes it looks like secretly thinking you're a little better than the people around you. And sometimes, surprisingly, it even looks like constantly putting yourself down, because you're still focused on yourself.

I want to talk about pride today, not to make anyone feel bad, but because I think pride quietly damages a lot of lives. It hurts marriages, friendships, families, and our relationship with God. And humility, the opposite of pride, is one of the most freeing things we can learn.

The Bible takes pride really seriously. Proverbs sixteen eighteen says, pride goes before destruction, and an arrogant spirit before a fall. And James four six says, God resists the proud, but gives grace to the humble.

God resists the proud. That's a strong statement. Not just, God doesn't like pride. He actively resists it. He pushes against it. But he gives grace to the humble. When we humble ourselves, his grace flows toward us.

So here's what I want to share with you today. First, what pride really is, and why it's so dangerous. Second, what true humility looks like, especially in Jesus. And third, how to grow in humility.

Let's start with the first one.

At its core, I think pride is putting myself at the center. Making life about me. My way, my opinions, my reputation, my comfort, my glory. It's the opposite of what Jesus said were the two greatest commandments, to love God and love others. Pride loves self first.

And it's really old. In Genesis three, the serpent tempted Eve by saying, you will be like God. That was the original temptation. Pride. The desire to be our own god, to decide for ourselves what's right and wrong, without needing God.

Jesus told a story in Luke eighteen about two men who went to the temple to pray. One was a Pharisee, a very religious man. The other was a tax collector, someone everybody considered a sinner.

And the Pharisee stood up and prayed about himself. He said, God, I thank you that I'm not like the rest of men, extortioners, unrighteous, adulterers, or even like this tax collector. I fast twice a week. I give tithes of all that I get.

Notice who he's really talking to. He says God, but the whole prayer is about himself. And he's comparing himself to everyone else, and coming out on top.

But the tax collector, standing far away, wouldn't even lift up his eyes to heaven. He beat his chest and said, God, be merciful to me, a sinner.

And Jesus said, I tell you, this man went down to his house justified rather than the other, for everyone who exalts himself will be humbled, but he who humbles himself will be exalted.

The religious man, who did everything right on the outside, went home without God's approval. The sinner, who knew he needed mercy, went home forgiven.

That's how dangerous pride is. It can sit right in the middle of religious activity. It can make us feel close to God when we're actually far from him. And it keeps us from receiving his grace, because we don't think we need it.

Pride is also dangerous because it damages relationships. It makes us defensive, stubborn, and unwilling to apologize. Proverbs thirteen ten says, pride only breeds quarrels. A lot of fights in marriages and families come down to two people who are both too proud to back down.

And pride sets us up for a fall. When we think we've got it all together, we stop being careful. First Corinthians ten twelve says, let him who thinks he stands be careful that he doesn't fall.

Okay, the second thing. What does true humility look like?

I think the best picture of humility is Jesus. Philippians two says, have this in your mind, which was also in Christ Jesus, who, existing in the form of God, didn't consider equality with God a thing to be grasped, but emptied himself, taking the form of a servant, being made in the likeness of men. And being found in human form, he humbled himself, becoming obedient to death, yes, the death of the cross.

Think about that. Jesus was God. He had every right to be honored and worshiped. And yet, he set that aside, became a human being, was born in a stable, lived as a servant, and died a criminal's death on a cross. That's humility.

And on the night before he died, Jesus did something that shocked his disciples. They were having dinner, and nobody had washed their feet. In that culture, people walked everywhere on dusty roads in sandals, so their feet were filthy. Washing feet was a job for the lowest servant.

And Jesus got up from the table, took off his outer robe, wrapped a towel around his waist, poured water into a basin, and started washing his disciples' feet. The Son of God, on his knees, scrubbing the dirt off their feet.

And when he was done, he said, if I then, the Lord and the Teacher, have washed your feet, you also ought to wash one another's feet. For I have given you an example, that you also should do as I have done to you.

So humility isn't thinking badly of yourself. It's thinking of yourself less. It's being secure enough in God's love that you don't need to prove yourself. It's being willing to serve, to take the lowest place, to put others first. Jesus wasn't insecure. He knew exactly who he was. And that's why he could kneel down and wash feet.

C. S. Lewis is often quoted as saying that humility isn't thinking less of yourself, it's thinking of yourself less. Whether or not he said it in exactly those words, it's a really helpful way to understand it.

Okay, the third thing. How do we grow in humility?

The first one is, ask God to show you your pride. Psalm one thirty-nine says, search me, God, and know my heart. Try me, and know my thoughts. See if there is any wicked way in me. Pride hides really well, so we need God's help to see it.

The second one is, practice admitting you're wrong. When you make a mistake, say so. I was wrong. I'm sorry. Will you forgive me? Those words can be really hard for proud hearts to say. But every time you say them, pride loses a little of its grip.

The third one is, ask for help. Proud people hate asking for help, because it means admitting they can't do everything on their own. But humility says, I need other people, and I need God.

The fourth one is, serve in hidden ways. Do things for other people that nobody will see or thank you for. Wash someone's feet, figuratively speaking. Jesus said when you give, or pray, or fast, do it in secret, and your Father who sees in secret will reward you.

The fifth one is, listen more than you talk. Proud people often dominate conversations. Humble people are curious about others. James one says, be swift to hear, slow to speak.

The sixth one is, celebrate other people's success. Pride gets jealous when others do well. Humility is genuinely happy for them. Romans twelve says, rejoice with those who rejoice.

And the seventh one is, remember grace. Everything good in your life is a gift from God. Your talents, your opportunities, your achievements, even your next breath. First Corinthians four says, what do you have that you didn't receive? But if you did receive it, why do you boast as if you had not received it? When you remember that everything is grace, it's really hard to stay proud.

There's a story about a famous preacher who was greeted after a service by someone who said, that was the best sermon I've ever heard. And the preacher supposedly said, the devil already told me that before I stepped off the platform. He knew that praise could quickly turn into pride, and he wanted to guard his heart against it.

I want to tell you about two kings in the Bible, because their stories show what pride can do, and what humility can do.

The first one is Nebuchadnezzar, the king of Babylon. He was the most powerful ruler in the world at that time. And in Daniel four, he was walking on the roof of his royal palace, looking out over the great city of Babylon. And he said, isn't this great Babylon, which I have built for the royal dwelling place, by the might of my power and for the glory of my majesty?

I have built. My power. My majesty. You can hear the pride in every word.

And while the words were still in his mouth, a voice came from heaven and said, the kingdom has departed from you. And for seven years, Nebuchadnezzar lost his mind. He lived like an animal in the fields, eating grass like an ox, until his hair grew long like eagles' feathers and his nails like birds' claws.

But here's the amazing part. At the end of that time, Nebuchadnezzar lifted his eyes to heaven, and his understanding returned. And he praised God. He said, now I, Nebuchadnezzar, praise and extol and honor the King of heaven, for all his works are truth, and his ways justice, and those who walk in pride he is able to humble.

Those who walk in pride he is able to humble. Nebuchadnezzar learned that the hard way. But God, in his mercy, restored him.

The second king is Hezekiah, a king of Judah. He was a good king, who trusted God and led the people back to worship. And when he got really sick and was about to die, he prayed, and God healed him and gave him fifteen more years.

But afterward, some messengers came from Babylon to visit him. And Hezekiah, kind of puffed up, showed them everything in his treasure house. All his silver, his gold, his spices, his armory. There was nothing in his house or his kingdom that he didn't show them. He wanted to impress them.

And the prophet Isaiah came and told him, the day is coming when everything in your house will be carried off to Babylon. Hezekiah's pride, wanting to show off, opened the door to something really harmful down the road.

Two kings. One was humbled and came back to God. The other, even though he was a good man, let pride slip in at a weak moment. Both stories remind me that pride isn't just a problem for bad people. It can creep into anyone's heart, even after God has done amazing things for us. Maybe especially then.

That's why Paul said, let him who thinks he stands be careful that he doesn't fall. And it's why the humility of Jesus is such good news. He's not just our example. He's our Savior. He covers our pride with his grace, and he slowly makes us humble like him.

So here's what I'd like to leave you with. Pride is sneaky, and it's dangerous. It puts us at the center, damages our relationships, and keeps us from God's grace. But God gives grace to the humble. Look at Jesus, who emptied himself and washed his disciples' feet. Ask God to show you your pride, practice saying I was wrong, ask for help, serve in hidden ways, and remember that everything is grace.

And here's one small step for today. Think of one person you need to apologize to, and do it. And then do one act of service for someone this week that nobody will know about except you and God.

Before you go, I'd love to pray for you.

Lord, search my heart, and show me where pride is hiding. Forgive me for putting myself at the center, for being defensive, for needing to be right, and for looking down on others. Thank you for Jesus, who humbled himself all the way to the cross. Make me more like him. Teach me to serve, to listen, to admit when I'm wrong, and to celebrate others. Help me remember that everything I have is a gift from you. In Jesus' name, amen.

Humility isn't weakness. It's strength under control. Go wash someone's feet today, in whatever way that looks like for you.
"""),
        sermon("when_jealousy_creeps_in", "When Jealousy Creeps In", "Envy · 1 Samuel 18 · Psalm 73", SceneKind.DUSK, """
Today's sermon is taken from First Samuel, chapter eighteen.

Jealousy is one of those feelings nobody likes to admit to. It's a little embarrassing, isn't it? You see a friend get engaged, and part of you is happy for her, and part of you feels a little sting. Your coworker gets the promotion you wanted, and you smile and congratulate him, but inside you're thinking, why him and not me? Your sister's kids seem so well-behaved. Your neighbor just got a new car. Someone at church seems to have a perfect marriage. And there it is again. That little twist in your stomach.

If you've felt that, you're definitely not alone. Jealousy is one of the most common human feelings. It shows up in kids fighting over toys, and in adults who should know better. And left unchecked, it can do a lot of damage.

So I want to talk with you about it today. Honestly, and with a lot of grace.

There's a story in first Samuel that shows exactly how destructive jealousy can be. It's the story of King Saul and a young man named David.

David was a shepherd boy who'd just killed the giant Goliath. And after that, King Saul brought David into his service. And David did really well. Everything Saul sent him to do, he succeeded at. And the people loved him.

And then one day, as the army was coming home from a battle, the women came out of the towns singing and dancing. And they sang, Saul has slain his thousands, and David his ten thousands.

And the Bible says Saul was very angry, and this saying displeased him. He said, they've credited David with ten thousands, and me with only thousands. What more can he have but the kingdom?

And then it says, Saul watched David from that day and forward.

From that day forward. One song. One comparison. And Saul's heart was poisoned. He became so consumed with jealousy that he tried to kill David, again and again. He threw a spear at him. He sent him into dangerous battles, hoping he'd die. He chased him through the wilderness for years. And it destroyed Saul. He lost his peace, his relationship with God, and eventually his kingdom.

And here's the thing. David wasn't trying to take anything from Saul. He was loyal to him. He served him. He even had chances to kill Saul, and refused. But jealousy doesn't care about the truth. It just sees someone else getting what we want, and it burns.

So here's what I want to share with you today. First, what jealousy does to us. Second, what's usually underneath it. And third, how to overcome it.

Let's start with the first one. What does jealousy do?

Proverbs fourteen thirty says, a peaceful heart is the life of the body, but envy rots the bones. Envy rots the bones. That's a vivid picture. It's like a slow decay from the inside. Jealousy steals your peace, your joy, and your ability to enjoy what you have.

It also damages relationships. It's really hard to be close to someone you're jealous of. You might start avoiding them, or criticizing them, or secretly hoping they fail. James three says, where jealousy and selfish ambition are, there is confusion and every evil deed.

And it can even damage your relationship with God. Because at its root, jealousy is often a complaint against God. It says, God, you gave them something you should have given me. You're not being fair.

Okay, the second thing. What's usually underneath jealousy?

I think a lot of the time, jealousy comes from insecurity. When we don't feel secure in who we are, and in God's love for us, other people's success feels like a threat. Like there's only so much good stuff to go around, and if they get it, there's less for me.

It also comes from comparison. We look at other people's lives, and measure ourselves against them. And there's always someone who seems to have more.

And sometimes it comes from real pain. Maybe you've been longing for something for a long time. A spouse. A child. A job. Healing. And when someone else gets it, it reminds you of what you don't have. That's not just shallow envy. That's grief. And God is really gentle with that kind of pain.

There's a psalm that I think is so honest about this. Psalm seventy-three. The writer, a man named Asaph, says, as for me, my feet were almost gone. My steps had nearly slipped. For I was envious of the arrogant, when I saw the prosperity of the wicked.

He's saying, I almost lost my faith, because I was so jealous of people who seemed to have everything, even though they didn't care about God. And he goes on for a while, describing how good their lives seemed. They're healthy. They're rich. They don't have troubles like other people.

And then he says, when I tried to understand this, it was too painful for me, until I entered God's sanctuary.

Until I entered God's sanctuary. When he went into God's presence, everything changed. He started to see things from God's perspective. And at the end of the psalm, he says some of the most beautiful words in the Bible. Whom do I have in heaven but you? There is no one on earth whom I desire besides you. My flesh and my heart fails, but God is the strength of my heart and my portion forever.

He realized that what he really needed wasn't what those other people had. He needed God. And God was enough.

Okay, the third thing. How do you overcome jealousy?

The first step is, admit it. Be honest with God about it. Don't pretend you're not jealous. Say, Lord, I'm jealous of this person, and I don't like it. Help me. Bringing it into the light takes away some of its power.

The second step is, look underneath it. Ask yourself, what am I really longing for? Is there pain here that needs healing? Is there insecurity that needs to be addressed? Sometimes jealousy is pointing to something deeper that God wants to work on.

The third step is, go into God's presence. Like Asaph did. Spend time with God. Worship him. Remind yourself of who he is and how much he loves you. The closer you are to God, the less other people's stuff matters.

The fourth step is, practice gratitude. It's really hard to be jealous and grateful at the same time. So when you feel jealousy rising up, start thanking God for what he's given you. Make a list if you need to.

The fifth step is, pray for the person you're jealous of. This one is really hard. But it's really powerful. Pray for God to bless them even more. It changes your heart. You can't keep resenting someone you're sincerely praying blessings over.

The sixth step is, celebrate them. Romans twelve says, rejoice with those who rejoice. When someone succeeds, go out of your way to congratulate them. Tell them you're happy for them. Even if you don't fully feel it yet, choosing to celebrate can help your feelings catch up.

And the seventh step is, trust God's plan for your life. He has a unique path for you. What he's doing in someone else's life is about them. What he's doing in yours is about you. Remember what Jesus told Peter when Peter asked about John? What is that to you? You follow me.

There's a beautiful contrast in the story of David and Saul. Saul was jealous of David. But Saul's son, Jonathan, had every reason to be even more jealous. Jonathan was the king's son. He should have been the next king. And David was going to take that from him.

But instead of being jealous, Jonathan loved David. He made a covenant of friendship with him. He protected him from his father. He gave him his own robe and sword. And he said to David, you will be king over Israel, and I will be next to you.

Same situation. Two completely different responses. Saul's jealousy destroyed him. Jonathan's love made him one of the most admired people in the Bible.

I want to look at one more example of jealousy in the Bible, because it's really close to home. It happened between two sisters. Rachel and Leah.

We talked about Leah before, the older sister who was unloved by her husband, Jacob, because he loved Rachel. But what's interesting is that Rachel was jealous too. Leah kept having children, one son after another. And Rachel couldn't get pregnant.

And the Bible says, when Rachel saw that she bore Jacob no children, Rachel envied her sister. And she said to Jacob, give me children, or else I will die.

So here were two sisters, each jealous of the other. Leah had the children, but not the love. Rachel had the love, but not the children. Each one wanted what the other had. And it created years of competition and pain in their family. They even named their children based on their rivalry with each other. Rachel named one son Naphtali, which means wrestling, and said, I have wrestled with my sister, and have prevailed.

I think that's such a sad picture. Two sisters who should've been close, who could've supported each other, spending years competing instead. And their jealousy passed down to their kids. Jacob's sons grew up in that atmosphere, and eventually, some of them got so jealous of their brother Joseph that they sold him into slavery.

Jealousy has a way of spreading through families and generations if we don't deal with it. But it also shows us that both sisters were hurting. Leah longed for love. Rachel longed for a child. Under their jealousy was real pain.

And God saw both of them. Genesis says the Lord saw that Leah was unloved, and gave her children. And later it says God remembered Rachel, and listened to her, and opened her womb. God cared about both sisters' pain.

So if you're jealous of someone, ask yourself, what is the pain underneath this? And bring that pain to God. He sees you, just like he saw Leah and Rachel. And maybe, just maybe, the person you're jealous of is hurting too, in ways you can't see. Sometimes the best way out of jealousy is realizing that we're both just people longing for something, and we both need God.

So here's what I'd like to leave you with. Jealousy is common, and it's dangerous. It rots the bones and poisons relationships. But it often points to something deeper, insecurity, comparison, or pain, that God wants to heal. Be honest about it, go into God's presence, practice gratitude, pray for the person, celebrate them, and trust his plan for you. And be a Jonathan, not a Saul.

And here's one small step for today. Think of one person you've been jealous of. Pray a sincere blessing over them. And if you can, send them a message congratulating them on something good in their life.

Before you go, I'd love to pray for you.

Lord, I confess that I've been jealous. You know who I've been comparing myself to, and how it's been eating at me. Forgive me. Heal the insecurity and the pain underneath it. Help me find my security in your love, and my satisfaction in you. Teach me to rejoice with those who rejoice. Bless the people I've been jealous of. And help me trust your unique plan for my life. You are my portion forever. In Jesus' name, amen.

What God has for you is for you. Celebrate others today, and trust him with your story.
"""),
        sermon("the_power_of_your_words", "The Power of Your Words", "Words · James 3 · Proverbs 18", SceneKind.DAY, """
Today's sermon is taken from James, chapter three.

Do you remember something someone said to you years ago that still stings? Maybe a parent said, you'll never amount to anything. Maybe a teacher said, you're just not smart enough. Maybe a kid on the playground called you a name. Maybe a spouse said something in a fight that you've never quite been able to forget.

And on the other hand, do you remember something someone said that changed your life for the better? A coach who said, I believe in you. A grandparent who said, you're going to do great things. A friend who said, I'm proud of you, at just the right moment.

Words are powerful. Way more powerful than we usually realize. They can build people up, or tear them down. They can heal, or they can wound. And the things we say can stay with people for the rest of their lives.

So I want to talk with you today about the power of words. Because I think most of us could use some help here. I know I could.

Proverbs eighteen twenty-one says, death and life are in the power of the tongue. Those who love it will eat its fruit.

Death and life. That's how serious our words are. With the same tongue, we can bring life to someone, or bring death.

And James, the brother of Jesus, wrote a whole chapter about this. In James three, he says the tongue is a little member, and boasts great things. See how a small fire can spread to a large forest! And the tongue is a fire.

He also says, out of the same mouth comes blessing and cursing. My brothers, these things ought not to be so.

So here's what I want to share with you today. First, the damage words can do. Second, the good words can do. And third, how to grow in speaking life.

Let's start with the first one. The damage.

James compared the tongue to a fire. Think about how forest fires start. Sometimes it's just one little spark. A cigarette tossed out a window. A campfire that wasn't completely put out. And from that one tiny spark, thousands of acres can burn.

Words can do the same thing. One careless comment can start a fire that spreads through a family, a friendship, a workplace, or a church. And once words are out, you can't take them back.

There's an old story about a man who spread a rumor about his neighbor. Later, he felt bad about it, and went to a wise teacher to ask how he could make it right. And the teacher told him, take a feather pillow, go to the top of a hill, cut it open, and let the feathers fly. Then come back.

So the man did it. The wind carried the feathers everywhere. And he came back and said, okay, I did it. Now am I forgiven?

And the teacher said, now go and gather up all the feathers.

And the man said, that's impossible. They've blown all over the place.

And the teacher said, that's what happens with your words. Once they're out, you can never fully gather them back.

Gossip is one of the most common ways we do damage with our words. Proverbs sixteen twenty-eight says, a whisperer separates close friends. Gossip can feel harmless. It can even feel like a way to bond with people. Did you hear about so-and-so? But it destroys trust, damages reputations, and hurts people who aren't there to defend themselves.

Harsh words do damage too. Yelling at our kids. Criticizing our spouse. Snapping at a coworker. Sarcasm that cuts. Words spoken in anger can leave wounds that take years to heal.

And complaining does damage. When we constantly complain, it poisons the atmosphere around us, and it pulls our own hearts away from gratitude. Philippians two says, do all things without complaining and arguing.

Okay, the second thing. The good words can do.

The same tongue that can destroy can also bring life. Proverbs sixteen twenty-four says, pleasant words are a honeycomb, sweet to the soul, and health to the bones. And Proverbs twelve twenty-five says, anxiety in a man's heart weighs it down, but a kind word makes it glad.

A kind word makes it glad. Think about how a few kind words can change your whole day. When someone notices your hard work and thanks you. When someone tells you they're praying for you. When someone says, you're doing a great job with your kids. Those words are like water to a thirsty plant.

Words can encourage. First Thessalonians five eleven says, encourage one another, and build each other up. The word encourage literally means to put courage into someone. Your words can give someone the courage to keep going.

Words can heal. When someone is hurting, the right words, spoken with love, can bring comfort. Even just, I'm so sorry. I'm here for you.

Words can bring reconciliation. I was wrong. I'm sorry. Will you forgive me? Those words have saved countless marriages and friendships.

And words can point people to God. Colossians four six says, let your speech always be with grace, seasoned with salt, that you may know how you ought to answer each one. Our words can be a way of sharing God's love with people who need it.

There's a story about a woman who had a really hard childhood. Her parents were harsh and critical, and she grew up believing she was worthless. And in high school, she had an English teacher who wrote a note at the bottom of one of her essays. It said, you have a real gift for writing. Don't ever stop.

She said that one sentence changed her life. It was the first time anyone had told her she was good at something. She kept writing. She became a journalist, and later an author. And years later, she found that teacher and thanked her. The teacher didn't even remember writing the note. But that one sentence had shaped someone's entire future.

You never know which of your words someone will carry for the rest of their life.

Okay, the third thing. How do you grow in speaking life?

The first one is, think before you speak. James says be swift to hear, slow to speak, slow to anger. Before you say something, ask yourself a few questions. Is it true? Is it kind? Is it necessary? Is it helpful? If the answer to any of those is no, maybe it's better not to say it.

The second one is, guard your heart. Jesus said, out of the abundance of the heart, the mouth speaks. Our words come from what's inside us. If our hearts are full of bitterness, criticism, or anger, it's going to come out in our words. So the best way to change our words is to let God change our hearts.

The third one is, refuse to gossip. When someone starts sharing gossip with you, you can gently change the subject, or say something like, I'd feel better if we talked to them directly. Proverbs twenty-six says, for lack of wood a fire goes out. Without gossip, a quarrel dies down. You can be the person who doesn't add wood to the fire.

The fourth one is, apologize quickly when you blow it. We all say things we regret. When you do, go back and make it right. Don't let hurtful words sit there.

The fifth one is, make encouragement a habit. Look for chances to speak life into people. Every day, try to encourage at least one person. Tell your spouse something you appreciate. Thank a coworker. Write a note to a friend. Praise your kids for their character, not just their achievements.

And the sixth one is, pray about your words. Psalm one forty-one says, set a watch, Lord, before my mouth. Keep the door of my lips. Ask God to guard your mouth, and to give you words that bring life.

I want to look at how Jesus used his words, because I think he's the best example we have.

Jesus could be really direct. He spoke truth boldly, even when it made people uncomfortable. He confronted religious hypocrisy. He told hard truths. But even his hardest words came from love. And with hurting people, his words were incredibly gentle.

When a woman who'd been bleeding for twelve years touched his cloak, he called her daughter. When a woman was caught in adultery, he said, neither do I condemn you. When Peter had denied him, he asked three times, do you love me, giving Peter a chance to undo every denial with a word of love. When a thief hanging on a cross next to him asked to be remembered, Jesus said, today you will be with me in paradise.

And even on the cross, in unimaginable pain, Jesus's words brought life. He said, Father, forgive them, for they don't know what they are doing. He spoke words of forgiveness to the very people who were killing him.

Jesus also knew when not to speak. When he was on trial before the high priest and before Pilate, and people were making false accusations against him, the Bible says he gave no answer. Isaiah had prophesied that like a lamb led to the slaughter, he wouldn't open his mouth. Sometimes the strongest thing we can do is stay quiet, instead of defending ourselves or firing back.

And I love that John calls Jesus the Word. In the beginning was the Word, and the Word was with God, and the Word was God. And the Word became flesh, and lived among us. Jesus isn't just someone who spoke good words. He is God's Word to us. Everything God wanted to say to humanity, he said through Jesus. And what he said was, I love you. I came for you. I forgive you. Come home.

So when we're learning to use our words well, we're really learning to be more like Jesus. Speaking truth, but always in love. Being gentle with hurting people. Offering forgiveness. Knowing when to be quiet. And pointing people to the God who loves them.

There's one more practice that's helped me a lot. Before I walk into a hard conversation, I pray something like, Lord, give me your words. Help me say what you'd say, the way you'd say it. And help me not say anything you wouldn't. It doesn't make me perfect. But it reminds me that my words belong to him.

So here's what I'd like to leave you with. Your words are powerful. They carry death and life. They can start fires, or they can be a honeycomb, sweet to the soul. Think before you speak, guard your heart, refuse to gossip, apologize quickly, and make encouragement a habit. And ask God to set a guard over your mouth.

And here's one small step for today. Think of one person who needs encouragement. Send them a message, or tell them in person, something specific you appreciate about them. And then, for the rest of the day, try to say nothing about anyone who isn't there to hear it, unless it's something kind.

Before you go, I'd love to pray for you.

Lord, forgive me for the times I've used my words to hurt people. For gossip, for harsh words, for criticism, and for complaining. Thank you that your words always bring life. Change my heart, so that what comes out of my mouth is full of grace. Set a guard over my lips. Help me think before I speak. And give me opportunities every day to encourage the people around me. Let my words be a honeycomb, sweet to the soul. In Jesus' name, amen.

Your words matter more than you know. Use them today to give someone life.
"""),
        sermon("when_you_cant_sleep", "When You Can't Sleep", "Rest at night · Psalm 4 · Psalm 121", SceneKind.NIGHT, """
Today's sermon is taken from Psalm four.

It's late. Everyone else in the house is asleep. And you're lying there, wide awake, staring at the ceiling. You've tried rolling over. You've tried counting backward. You've checked the clock, and it's later than it was the last time you checked, and now you're stressed about how tired you're going to be tomorrow, which makes it even harder to fall asleep.

If you're listening to this in the middle of the night, because you can't sleep, I'm really glad you're here. And I want to keep you company for a while. Let's just talk, quietly, and maybe by the end of this, your mind will feel a little calmer.

Sleepless nights are really common. Health experts say that a lot of adults don't get enough sleep, and many people deal with insomnia at some point in their lives. Sometimes it's stress. Sometimes it's worry. Sometimes it's grief, or pain, or a new baby, or just a mind that won't slow down. And sometimes there's no clear reason at all.

So whatever's keeping you up tonight, I want you to know, you're not alone. And God is awake with you.

There's a beautiful verse in Psalm one twenty-one. I lift up my eyes to the hills. Where does my help come from? My help comes from the Lord, who made heaven and earth. He will not allow your foot to be moved. He who keeps you will not slumber. Behold, he who keeps Israel will neither slumber nor sleep.

He will neither slumber nor sleep. Isn't that comforting? You're awake right now. And so is God. He never sleeps. He never takes a break. He's watching over you, right now, in the dark.

And Psalm four, verse eight, says, in peace I will both lay myself down and sleep, for you, Lord alone, make me live in safety.

So here's what I want to share with you tonight. First, why we lie awake. Second, what God says to us in the night. And third, a few gentle things that might help you rest.

Let's start with the first one.

A lot of times, we can't sleep because our minds are busy. During the day, we're distracted. We've got work, and errands, and people talking to us, and phones buzzing. But at night, when everything gets quiet, all the thoughts we've been pushing away come rushing in. The worries. The regrets. The to-do lists. The conversations we wish had gone differently.

And the darkness can make things feel bigger than they are. Problems that seem manageable in the daylight can feel overwhelming at three in the morning. That's normal. A lot of people experience that.

Sometimes we can't sleep because of grief, or loneliness. The night can be the loneliest time, especially if you've lost someone, or if you're going through something hard by yourself.

And sometimes it's physical. Pain, or hormones, or medications, or caffeine, or just your body's rhythm being off.

Okay, the second thing. What does God say to us in the night?

The Bible actually has a lot of night moments in it. David, who wrote many of the psalms, often talked about lying awake at night. In Psalm sixty-three he said, when I remember you on my bed, and think about you in the night watches. For you have been my help. I will rejoice in the shadow of your wings.

The night watches. In ancient times, the night was divided into watches, like shifts for the guards. And David said, during those long hours of the night, I think about you. I remember how you've helped me. I rest in the shadow of your wings.

That's such a peaceful picture. Like a baby bird, tucked safely under its mother's wing, protected from the cold and the dark.

And Jesus himself spent nights awake. He often went off alone to pray at night. And on the night before he died, in the garden of Gethsemane, he stayed awake in anguish, praying. So he knows what long nights feel like.

And here's what God says to you tonight. You're not alone. I'm here. I'm watching over you. You can rest, because I'm not resting. I've got this.

Psalm one twenty-seven says, it is vain for you to rise up early, to stay up late, eating the bread of toil, for he gives sleep to his loved ones. He gives sleep to his loved ones. Sleep is a gift from God. And you're his loved one.

Okay, the third thing. A few gentle things that might help.

The first one is, slow your breathing. When we're anxious, our breathing gets shallow and fast. So let's try something together. Breathe in slowly through your nose, for about four seconds. Hold it, gently, for a few seconds. And then breathe out slowly through your mouth, even slower than you breathed in.

Let's do that again. In, slowly. Hold. And out, slowly.

You can pray while you do it. Breathe in, the Lord is my shepherd. Breathe out, I have everything I need. Breathe in, be still. Breathe out, and know that I am God.

The second one is, hand your thoughts to God, one at a time. If your mind is racing, try this. Picture each worry like a small stone in your hand. And one at a time, picture yourself placing it into God's hands. Lord, here's the bill I'm worried about. Here's the conversation with my boss. Here's my son. Here's my health. You can hold these tonight. I'll pick them back up tomorrow if I need to.

The third one is, keep a notepad by your bed. Sometimes we can't sleep because we're afraid we'll forget something important. So write it down. Get it out of your head and onto paper. Then you can let it go for the night.

The fourth one is, try not to fight it. Sometimes the harder we try to fall asleep, the harder it gets. So instead of lying there frustrated, just rest. Even if you don't fall asleep, resting quietly is still good for your body. Let yourself relax, without pressure.

The fifth one is, think about good things. Philippians four says, whatever things are true, whatever things are honorable, whatever things are just, whatever things are pure, whatever things are lovely, whatever things are of good report, think about these things. Think about a beautiful place you've been. A happy memory. The people you love. The ways God has been good to you. Let your mind settle on something peaceful.

The sixth one is, take care of your sleep during the day too. A lot of sleep problems can be helped by small changes. Try going to bed and waking up at the same time each day. Get some sunlight in the morning. Cut back on caffeine in the afternoon. Put your phone away for a while before bed. And if you have trouble sleeping for weeks or months, please talk to a doctor. Sleep is really important to your health, and there's help available.

I want to share something with you about a little boy I heard about. He was afraid of the dark, and he couldn't sleep. And every night, he'd call out for his dad. And his dad would come in, sit on the edge of the bed, and say, I'm right here. I'm not going anywhere.

And the dad started doing something. He'd leave the door open a crack, so a little light came in from the hallway. And he'd say, if you get scared, just look at the light, and remember I'm right outside. And the boy said, that little crack of light was enough. Just knowing his dad was close.

I think that's what God does for us at night. He leaves the door open a crack. He says, I'm right here. I'm not going anywhere. And sometimes, just knowing he's close is enough for us to finally rest.

While you're lying there, I want to walk you slowly through Psalm twenty-three. You don't have to do anything. Just listen, and let the words settle over you like a warm blanket.

The Lord is my shepherd. I shall lack nothing.

A shepherd stays with his sheep all night. In Bible times, shepherds would often sleep right across the opening of the sheep pen, so that nothing could get in without going through them first. That's who's watching over you tonight. A shepherd lying across the doorway.

He makes me lie down in green pastures.

Sheep won't lie down unless they feel safe. They have to be free from fear, free from hunger, free from conflict with the other sheep. So when it says he makes me lie down, it means he creates the kind of safety where rest is possible. He wants to do that for you tonight.

He leads me beside still waters.

Not rushing rivers. Still water. Quiet water. The kind you can drink from without being afraid of getting swept away. Picture a calm lake at dusk, with no wind, and the surface like glass.

He restores my soul.

Restores. Like an old piece of furniture being carefully brought back to life. Like a tired body being refreshed by sleep. Whatever's been worn down in you today, he's restoring it.

He guides me in the paths of righteousness for his name's sake.

You don't have to figure out tomorrow tonight. He'll guide you. One path at a time.

Even though I walk through the valley of the shadow of death, I will fear no evil, for you are with me. Your rod and your staff, they comfort me.

Notice that the psalm stops talking about God and starts talking to him. For you are with me. In the darkest valley, he's not just someone you think about. He's someone right next to you, close enough to talk to.

You prepare a table before me in the presence of my enemies. You anoint my head with oil. My cup runs over.

Even with all the worries pressing in, the things that feel like enemies tonight, he's setting a table for you. Taking care of you. Filling your cup until it overflows.

Surely goodness and loving kindness shall follow me all the days of my life, and I will dwell in the Lord's house forever.

Surely goodness will follow you. Not maybe. Surely. All the days of your life. Including tomorrow. And forever, you'll be at home with him.

You can say those words to yourself as many times as you need to tonight. The Lord is my shepherd. I shall lack nothing. He makes me lie down. He restores my soul. You are with me.

So here's what I'd like to leave you with tonight. You're not alone in the dark. God is awake, watching over you. He neither slumbers nor sleeps. He gives sleep to his loved ones, and you're his loved one. So breathe slowly. Hand him your worries, one at a time. And rest in the shadow of his wings.

And here's one small thing for right now. Take one more slow breath. And as you breathe out, say quietly, Lord, I trust you with tonight.

Before you go, I'd love to pray for you.

Lord, it's late, and I can't sleep. You know what's keeping me awake. The worries, the thoughts, the feelings I can't quite put into words. Thank you that you never sleep, and that you're watching over me right now. I hand you everything I'm carrying tonight. Hold it for me. Quiet my mind. Relax my body. Let me rest in the shadow of your wings. And give me the gift of sleep, because I'm your loved one. In Jesus' name, amen.

Rest now. You're safe. He's keeping watch, all night long.
"""),
        sermon("when_youre_getting_older", "When You're Getting Older", "Aging · Psalm 92 · Isaiah 46", SceneKind.DUSK, """
Today's sermon is taken from Psalm ninety-two.

There's a moment when you look in the mirror and think, when did that happen? The gray hair. The wrinkles. The way your knees ache when you get up off the floor. You walk into a room and forget why you came in. You find yourself saying things your parents used to say.

Getting older is a strange thing. Part of it is wonderful. More wisdom. More perspective. Grandchildren, maybe. Not caring so much what other people think. But part of it is really hard. Your body doesn't work the way it used to. Friends start passing away. You might retire and feel a little lost about what to do with yourself. You might feel invisible in a culture that worships youth. And you might start thinking about your own mortality more than you used to.

If you're getting older, whether you're fifty, seventy, or ninety, I want to talk with you today. Because God has a lot to say about aging. And I think it's a lot more hopeful than our culture's view.

There's a promise in Isaiah forty-six that I think every older person should hear. God says, even to old age I am he, and even to gray hairs I will carry you. I have made, and I will bear. Yes, I will carry, and will deliver.

Even to gray hairs I will carry you. God carried you when you were a baby. He's carried you through every season of your life. And he'll keep carrying you, all the way to the end. He's not going to put you down now.

And in Psalm ninety-two, there's this beautiful picture. The righteous shall flourish like the palm tree. He will grow like a cedar in Lebanon. They are planted in the Lord's house. They will flourish in our God's courts. They will still produce fruit in old age. They will be full of sap and green.

They will still produce fruit in old age. Full of sap and green. That's not a picture of someone fading away. It's a picture of someone still alive, still growing, still useful, still bearing fruit.

So here's what I want to share with you today. First, how God sees older people. Second, the real challenges of aging. And third, how to live fully in your later years.

Let's start with the first one.

Our culture often treats older people like they're less valuable. Like their best years are behind them. Like they're a burden. But that's not how God sees it.

In the Bible, old age is often a sign of honor. Proverbs sixteen thirty-one says, gray hair is a crown of glory. It is attained by a life of righteousness. And Proverbs twenty twenty-nine says, the glory of young men is their strength. The splendor of old men is their gray hair.

And God used people in their old age in amazing ways. Abraham was seventy-five when God called him to leave his home, and a hundred when his son Isaac was born. Moses was eighty when God called him to lead Israel out of Egypt. Caleb was eighty-five when he asked for a mountain to conquer, and said, I'm still as strong today as I was the day Moses sent me.

Anna was a prophetess who was eighty-four years old, and she spent her days in the temple, worshiping and praying. And she was one of the first people to recognize baby Jesus as the Messiah. And Simeon, an old man who'd been waiting his whole life, held Jesus in his arms and praised God.

So God doesn't put people on the shelf when they get older. Some of the most important things in the Bible happened through people with gray hair.

Okay, the second thing. The real challenges of aging.

I don't want to pretend getting older is easy. There are real losses.

There's the loss of physical strength. Your body slows down. Things hurt that never used to. You might deal with chronic health problems, or need more help than you used to.

There's the loss of people. Friends and family members pass away. Sometimes you might feel like the last one left from your generation.

There's the loss of roles. You might retire from a job that gave you purpose and identity. Your kids are grown and don't need you the way they used to. You might move out of the home you've lived in for decades.

And there's the fear of what's ahead. Fear of getting sick. Fear of losing your independence. Fear of being a burden. Fear of death.

Paul was honest about this. He wrote in second Corinthians four, therefore we don't faint, but though our outward man is decaying, yet our inward man is renewed day by day.

Our outward man is decaying. Paul didn't pretend. Our bodies get older. They wear out. But, he said, our inward man is being renewed day by day. While our bodies are getting weaker, God can be making our spirits stronger.

Okay, the third thing. How do you live fully in your later years?

The first one is, keep growing spiritually. It's never too late to grow closer to God. Some of the deepest prayer lives I've ever seen belong to older people. Spend time in the Word. Pray. Worship. Your relationship with God can keep growing until your very last breath.

The second one is, invest in younger people. Titus two talks about older men and older women teaching and encouraging younger people. You have so much wisdom and experience to share. Mentor someone. Spend time with your grandkids. Encourage a young couple. Tell younger people your stories, especially stories of God's faithfulness. Psalm seventy-one says, yes, even when I am old and gray-haired, God, don't forsake me, until I have declared your strength to the next generation.

The third one is, stay connected. Loneliness is a real danger as we get older. So stay involved in your church, your community, your family. Call friends. Join a group. Volunteer. Don't let yourself become isolated.

The fourth one is, find new purpose. If you've retired, or your kids are grown, ask God, what do you want me to do in this season? Maybe it's serving at church, volunteering in your community, praying for others, or learning something new. You still have so much to offer.

The fifth one is, take care of your body. Move as much as you can. Eat well. Get rest. See your doctor. Your body is still a temple of the Holy Spirit, even when it's older.

The sixth one is, prepare well. Make sure your affairs are in order. Have a will. Talk to your family about your wishes. It's not morbid. It's a gift to the people you love, so they won't have to guess.

And the seventh one is, hold on to hope. For people who follow Jesus, getting older isn't the end of the story. It's moving closer to the best part. Paul said, for to me to live is Christ, and to die is gain. One day, our bodies will be made new. No more aches, no more pain, no more getting tired. We'll be with Jesus forever.

There's a woman I heard about who was ninety-three years old, and still went to her church's prayer meeting every Wednesday. Her body was frail, and she had to use a walker. But her mind was sharp, and her faith was strong. And every week, she'd pray for every person in the church by name. Young families, teenagers, missionaries, people who were sick.

And someone asked her once, don't you get tired? And she said, honey, I can't do much anymore. But I can still pray. And I figure God kept me around this long for a reason. And when she passed away at ninety-six, the church was packed. And person after person stood up and said, she prayed for me. She prayed me through my divorce. She prayed for my son when he was in the hospital. She prayed for me every week for twenty years.

She bore fruit in old age, full of sap and green.

I want to spend a little more time with Caleb, because I think his story is one of the most inspiring pictures of aging in the whole Bible.

When Caleb was forty years old, Moses sent him and eleven other men to scout out the promised land. And ten of the scouts came back terrified. They said, the people there are giants. Their cities are huge and walled. We look like grasshoppers next to them. We can't possibly take this land.

But Caleb and his friend Joshua said, the land is good, and if the Lord delights in us, he'll bring us in. Don't be afraid of the people. The Lord is with us.

The people listened to the ten scared scouts instead. And because of their unbelief, that whole generation wandered in the wilderness for forty years. But God said Caleb would enter the land, because he had a different spirit, and followed God fully.

Forty-five years later, Caleb was eighty-five years old. And the Israelites had finally entered the promised land. And Caleb came to Joshua and said this. I am still strong today, as I was in the day that Moses sent me. As my strength was then, even so is my strength now for war, to go out and to come in. Now therefore give me this hill country, which the Lord spoke of in that day.

Give me this mountain. At eighty-five! And the hill country he was asking for was where the giants lived. The very giants that had scared everyone else forty-five years earlier.

Caleb wasn't asking for an easy retirement. He wasn't asking for a comfortable spot by the river. He was asking for the hardest assignment. Because he still trusted God, just as much as he did when he was forty.

And Joshua blessed him, and gave him the land. And Caleb drove out the giants and took it.

Now, I'm not saying every eighty-five year old should go fight giants. Most of us won't be as physically strong as Caleb was. But I love his spirit. He didn't see old age as the end of his usefulness. He saw it as another chance to trust God with something big.

What mountain might God have for you in this season? It might not be a physical challenge. It might be praying for a family member who's far from God. It might be mentoring a young person. It might be finally writing down your life story for your grandkids. It might be reconciling with someone you've been estranged from for years. It might be learning something new.

Whatever it is, the same God who was with Caleb at forty and at eighty-five is with you now. And he's not done with you yet.

So here's what I'd like to leave you with. If you're getting older, God hasn't forgotten you. Even to gray hairs, he'll carry you. You can still bear fruit. Your outward self might be wearing out, but your inward self can be renewed every day. Keep growing, invest in others, stay connected, find new purpose, and hold on to hope. The best is yet to come.

And here's one small step for today. Think of one younger person you could encourage. A grandchild, a neighbor, someone at church. Reach out to them this week, and share one story of how God has been faithful in your life.

Before you go, I'd love to pray for you.

Lord, thank you for carrying me through every season of my life. You've been faithful from the very beginning. As I get older, carry me still. Renew my spirit day by day, even as my body grows weaker. Help me keep growing in you. Show me how to bear fruit in this season. Use me to encourage the next generation. Keep me from loneliness and fear. And fill me with hope, knowing that the best is yet to come. In Jesus' name, amen.

Gray hair is a crown of glory. Wear yours with joy. He's still carrying you, and he's not letting go.
"""),
        sermon("when_you_think_about_death", "When You Think About Death", "Heaven · John 14 · 1 Corinthians 15", SceneKind.DUSK, """
Today's sermon is taken from John, chapter fourteen.

Most of us don't like to think about death. We avoid it. We change the subject when it comes up. We say things like, if something happens to me, instead of, when I die. And honestly, that makes sense. Death is scary. It's the one thing none of us can avoid, and none of us fully understand.

But sometimes, death forces its way into our thoughts. When someone we love dies. When we get a scary diagnosis. When we turn a certain age. When we have a close call. And suddenly we find ourselves lying awake, wondering, what happens when I die? Will it hurt? What will it be like? Is there really something on the other side?

If you've been thinking about death lately, for whatever reason, I want to talk with you today. Gently. Honestly. Because the Bible has a lot to say about death. And for those who follow Jesus, what it says is full of hope.

On the night before he died, Jesus knew his disciples were scared. He'd told them he was going away, and they didn't understand. And in John fourteen, he said this. Don't let your heart be troubled. Believe in God. Believe also in me. In my Father's house are many homes. If it weren't so, I would have told you. I am going to prepare a place for you. If I go and prepare a place for you, I will come again, and will receive you to myself, that where I am, you may be there also.

I love that so much. Jesus is preparing a place for you. A home in his Father's house. And he promises to come and bring you there himself, so you can be with him.

And then Thomas asked, Lord, we don't know where you are going. How can we know the way? And Jesus said, I am the way, the truth, and the life. No one comes to the Father, except through me.

So here's what I want to share with you today. First, it's okay to be afraid of death. Second, what Jesus did to death. And third, what the Bible tells us about what's waiting on the other side.

Let's start with the first one.

Death is real, and it's not good. Sometimes Christians talk about death like it's no big deal. Like we should just be happy about it. But the Bible doesn't talk about it that way. First Corinthians fifteen calls death an enemy. The last enemy that will be abolished is death.

Death wasn't part of God's original design. He created us to live. Death came into the world because of sin. And it's painful, and sad, and frightening. When Jesus stood at the tomb of his friend Lazarus, he wept. He was deeply moved. He didn't say, oh well, he's in a better place. He grieved, because death is a real loss.

And even Jesus felt the weight of his own death. In the garden of Gethsemane, he said, my soul is exceedingly sorrowful, even to death. And he prayed, if it's possible, let this cup pass from me.

So if you're afraid of death, you're not lacking faith. You're human. And Jesus understands.

Okay, the second thing. What did Jesus do to death?

Here's the heart of the Christian hope. Jesus died. Really died. His heart stopped. His body was wrapped in burial cloths and laid in a tomb, and a huge stone was rolled in front of the entrance.

And three days later, he rose. Not as a ghost, or a vision, but in a real body. He walked and talked with his friends. He ate fish with them. He let Thomas touch the scars in his hands and side. He appeared to hundreds of people over forty days.

And by rising from the dead, Jesus defeated death. He broke its power. Hebrews two says that through death, he might bring to nothing him who had the power of death, that is, the devil, and might deliver all of them who through fear of death were all their lifetime subject to bondage.

Through fear of death, all their lifetime subject to bondage. Fear of death can hold us captive our whole lives. But Jesus came to set us free from that fear.

And Paul wrote in first Corinthians fifteen, death is swallowed up in victory. Death, where is your sting? Hades, where is your victory? The sting of death is sin, and the power of sin is the law. But thanks be to God, who gives us the victory through our Lord Jesus Christ.

Death, where is your sting? It's like a bee that's lost its stinger. It might still buzz around and scare us. But it can't hurt us the way it used to. Because Jesus took the sting for us.

Jesus said to Martha, at her brother's tomb, I am the resurrection and the life. He who believes in me will still live, even if he dies. And whoever lives and believes in me will never die. Do you believe this?

That's the question for all of us. Do you believe this?

Okay, the third thing. What's waiting on the other side?

The Bible doesn't tell us everything about heaven. But it tells us enough to give us real hope.

It tells us we'll be with Jesus. Paul said in Philippians one, to depart and be with Christ, which is far better. And to the thief on the cross, Jesus said, today you will be with me in paradise. Today. With me. The best part of heaven isn't the streets of gold. It's being with Jesus.

It tells us there'll be no more pain. Revelation twenty-one says, he will wipe away every tear from their eyes. Death will be no more. Neither will there be mourning, nor crying, nor pain anymore. The first things have passed away. Every hurt, every disease, every tear, gone forever.

It tells us we'll get new bodies. First Corinthians fifteen says our bodies are sown in weakness, and raised in power. Sown perishable, raised imperishable. If you've struggled with pain, or illness, or disability, one day your body will be made completely new. Strong. Healthy. Whole.

It tells us we'll be reunited with those who've gone before us in faith. First Thessalonians four says we don't grieve like people who have no hope. And it talks about the dead in Christ rising, and all of us being together with the Lord. So the goodbye we say at a funeral isn't forever. It's see you later.

And it tells us it'll be more wonderful than we can imagine. First Corinthians two says, things which an eye didn't see, and an ear didn't hear, which didn't enter into the heart of man, these God has prepared for those who love him. Whatever you picture, it's going to be better.

There's a story about a dying woman who asked to be buried with a fork in her hand. Her pastor was confused, so she explained. She said, when I was a little girl, at church dinners, when they were clearing the dishes after the main course, someone would always say, keep your fork. And I knew that meant the best was coming. Dessert. Pie, or cake. So when people see me in my casket with a fork, and they ask why, I want you to tell them, keep your fork. The best is yet to come.

I want to share how some believers have faced death, because I think their stories show what this hope looks like in real life.

In the book of Acts, a young man named Stephen was one of the first leaders in the early church. He was full of faith and the Holy Spirit, and he did great wonders among the people. And some religious leaders got so angry at his preaching that they dragged him out of the city to stone him.

And as the stones were hitting him, Stephen looked up, and the Bible says he saw the glory of God, and Jesus standing at the right hand of God. And he said, behold, I see the heavens opened, and the Son of Man standing at the right hand of God.

Usually the Bible describes Jesus as seated at God's right hand. But here, he's standing. Many people believe it's as if Jesus stood up to welcome Stephen home.

And Stephen prayed, Lord Jesus, receive my spirit. And then he knelt down and cried out, Lord, don't hold this sin against them. And then, the Bible says, he fell asleep.

He fell asleep. That's how the Bible often describes the death of believers. Not as a terrifying end, but as falling asleep, and waking up in the presence of Jesus.

And the apostle Paul, near the end of his life, was in a Roman prison, knowing he'd probably be executed soon. And he wrote to his young friend Timothy. He said, for I am already being offered, and the time of my departure has come. I have fought the good fight. I have finished the course. I have kept the faith. From now on, there is stored up for me the crown of righteousness, which the Lord, the righteous judge, will give to me on that day, and not to me only, but also to all those who have loved his appearing.

The time of my departure. Paul talked about his death like a ship leaving the harbor. Like a traveler setting out on a journey. He wasn't afraid. He was ready. And he said that same crown is waiting for all of us who love Jesus.

I think about something Dwight L. Moody, a famous American preacher in the eighteen hundreds, is reported to have said. Someday you'll read in the papers that D. L. Moody is dead. Don't you believe a word of it. At that moment, I'll be more alive than I am now.

More alive than I am now. That's the Christian hope. Death isn't the end of life. For those who belong to Jesus, it's the beginning of real life. Life without sickness, without sorrow, without sin, in the presence of the one who loves us most.

So whether you're facing death soon, or just thinking about it, you can face it the way Stephen and Paul did. Not with denial, and not with despair, but with honest hope. Lord Jesus, receive my spirit. I've kept the faith. I'm going home.

So here's what I'd like to leave you with. It's okay to be afraid of death. It's a real enemy, and Jesus wept over it too. But Jesus has defeated it. He rose from the dead, and he's preparing a place for you. For those who trust him, death isn't the end. It's the doorway home. No more pain, no more tears, new bodies, reunion with loved ones, and best of all, being with Jesus forever.

And if you've never trusted Jesus with your life, today could be the day. He said, I am the way, the truth, and the life. You can come to him right now, just as you are, and ask him to forgive you and give you eternal life. It's a free gift.

And here's one small step for today. Read John fourteen, the first six verses, slowly. And let Jesus's words settle in your heart. Don't let your heart be troubled. I'm preparing a place for you.

Before you go, I'd love to pray for you.

Lord, you know my fears about death. Thank you that Jesus understands, because he faced death too. Thank you that he rose again, and defeated death forever. Take away the sting of my fear. Help me trust that you're preparing a place for me, and that you'll come and bring me home. Comfort me about the people I love who have gone before me. And help me live today with hope, knowing the best is yet to come. In Jesus' name, amen.

Don't let your heart be troubled. He's preparing a place for you. And one day, he'll bring you home.
"""),
        sermon("when_the_baby_doesnt_come", "When the Baby Doesn't Come", "Infertility and loss · 1 Samuel 1 · Psalm 56", SceneKind.RAIN, """
Today's sermon is taken from First Samuel, chapter one.

There's a kind of grief that a lot of people carry quietly. It's the grief of wanting a baby, and not being able to have one. Or the grief of being pregnant, and then losing that baby.

Maybe you've been trying for years. Month after month, the hope builds up, and then it comes crashing down again. Maybe you've been through fertility treatments, with all the shots and appointments and costs and waiting. Maybe you've had a miscarriage, or more than one, and you're grieving a child you never got to hold. Maybe you've lost a baby later in pregnancy, or right after birth. And maybe you feel like nobody really understands how deep the pain goes.

If that's you, I'm so sorry. I want you to know that your grief is real, and it matters. And I want to spend some time with you today, gently, looking at what God says to people who are hurting the way you are.

And I want to say, if you're listening and this isn't your story, please hear this anyway. Because chances are, someone you love is carrying this, maybe silently. It's very common, and it often goes unspoken.

There's a woman in the Bible named Hannah, and her story is in first Samuel, chapter one. She was married to a man named Elkanah, who loved her very much. But Hannah couldn't have children. And Elkanah's other wife, Peninnah, had several kids. And Peninnah would taunt Hannah about it, year after year, to make her miserable.

And every year, when the family went to the temple to worship, Hannah would cry, and she wouldn't eat. And Elkanah, trying to comfort her, said, Hannah, why are you weeping? Why don't you eat? Why is your heart grieved? Am I not better to you than ten sons?

I think he meant well. But I don't think he really understood. Sometimes the people who love us most still can't fully understand this particular kind of pain.

And one year, Hannah went to the temple, and the Bible says she was in bitterness of soul, and prayed to the Lord, and wept bitterly. She poured out her heart to God. She prayed so hard, moving her lips without making any sound, that the priest, Eli, thought she was drunk.

And Hannah said, no, my lord, I am a woman of a sorrowful spirit. I have not been drinking. I poured out my soul before the Lord. I've been speaking out of the abundance of my complaint and my provocation.

I poured out my soul. That's what grief does. It pours out.

And Eli said to her, go in peace, and may the God of Israel grant your petition. And the Bible says Hannah went her way, and ate, and her face was no longer sad.

Later, God did give Hannah a son. She named him Samuel, and he became one of the greatest prophets in Israel's history.

Now, I want to be really careful here. Because not every story ends the way Hannah's did. And I don't want anyone to hear this and think, if I just pray hard enough, God will give me a baby. That's not a promise the Bible makes to every person. Some people pray and pray, and the baby never comes. Some people lose pregnancy after pregnancy. And it's not because they didn't have enough faith.

So I want to focus on something else in Hannah's story. Before she ever got the answer, she found peace. She poured out her soul, and she left the temple, and her face was no longer sad. Something happened when she brought her raw, honest grief to God.

So here's what I want to share with you today. First, your grief is real and valid. Second, God sees every tear. And third, some gentle ways to walk through this season.

Let's start with the first one.

Infertility and pregnancy loss are real losses. You're grieving the children you dreamed of. The nursery you pictured. The first steps, the first words, the birthdays. You're grieving a future you imagined.

And with miscarriage especially, there's often no funeral, no ceremony, nothing to mark the loss. People might not even know you were pregnant. Or they might say things that hurt, even if they don't mean to. At least it was early. At least you can try again. Everything happens for a reason. And those words can make you feel like your grief doesn't count.

But it does count. That was your baby. Psalm one thirty-nine says God knit us together in our mother's womb, and saw our unformed bodies. Your child was known by God, even before you knew them. And it's right to grieve.

And infertility is a loss you grieve over and over, every month. It's a grief that keeps reopening. It can affect your marriage, your friendships, your faith, and your sense of who you are.

So be gentle with yourself. You're not overreacting. You're grieving.

Okay, the second thing. God sees every tear.

Psalm fifty-six eight says, you count my wanderings. You put my tears into your bottle. Aren't they in your book?

You put my tears into your bottle. In the ancient world, there was a tradition of collecting tears in a small bottle, as a way of remembering grief. And the psalm says God does that. He collects every tear you cry. Not one is forgotten. Not one is wasted. He writes them in his book.

So every month you cried in the bathroom, he saw. Every time you drove home from the doctor's office in silence, he saw. Every baby shower you smiled through while your heart was breaking, he saw. Every tear is in his bottle.

And Psalm thirty-four eighteen says, the Lord is near to those who have a broken heart, and saves those who have a crushed spirit. He's near to you right now, in this grief.

Okay, the third thing. Some gentle ways to walk through this.

The first one is, pour out your heart to God, like Hannah did. Tell him exactly how you feel. The anger, the sadness, the jealousy, the confusion. He can handle all of it. You don't have to pray polite prayers. You can pray raw, honest ones.

The second one is, give yourself permission to grieve. If you've had a miscarriage, it might help to name your baby, or do something to remember them. Plant a tree. Write a letter. Light a candle. Some families find that marking the loss helps them heal.

The third one is, protect your heart when you need to. It's okay to skip a baby shower if it's too painful. It's okay to mute social media accounts that hurt to see. It's okay to say no to things for a season. That's not selfish. That's taking care of yourself while you grieve.

The fourth one is, talk to your spouse, and give each other grace. Men and women often grieve differently. One of you might want to talk about it all the time, and the other might go quiet. Be patient with each other. Turn toward each other, not away.

The fifth one is, find people who understand. There are support groups for infertility and pregnancy loss, and many churches have them. Being with people who've walked the same road can make you feel so much less alone. And if the grief is leading to deep depression, please talk to a counselor or doctor.

And the sixth one is, hold on to hope, in whatever form it takes. For some people, the hope is that a baby will still come, through pregnancy or adoption. For others, the hope is that God will bring purpose and joy into their lives in different ways. And for all of us who follow Jesus, there's a final hope. That one day, there'll be no more tears, no more loss, and we'll see God make everything right.

And for those who've lost a baby, many believers find comfort in King David's words when his infant son died. He said, I will go to him, but he will not return to me. David believed he'd see his child again.

I think about a couple I heard about who tried for eight years to have a baby. They went through three rounds of IVF, and two miscarriages. And they said there were times their faith felt like it was hanging by a thread. And eventually, they decided to stop trying. They grieved that. Deeply.

And a couple of years later, they started fostering. And they eventually adopted two kids, a brother and sister who'd been through a lot. And the wife said, it's not the story I would have written. I still grieve the babies I lost, and the ones I never had. But God has filled our home with love in a way I never imagined. And she said, I don't understand all of it. But I know he never left us, not for one moment of those eight years.

I want to mention one more woman in the Bible, because her story is a little different from Hannah's, and I think it speaks to people who've waited a really long time. Her name was Elizabeth.

Luke one says that Elizabeth and her husband Zechariah were both righteous before God, walking blamelessly in all the commandments and ordinances of the Lord. But they had no child, because Elizabeth was barren, and they were both well advanced in years.

I love that Luke says they were righteous first. Because in that culture, people often assumed that if you couldn't have children, God must be punishing you for something. And Luke goes out of his way to say, no. These were good, faithful people. Their infertility wasn't a punishment. It was just a deep sorrow they carried.

And they'd carried it for decades. They were old. They'd probably stopped hoping a long time ago.

And then one day, Zechariah was serving in the temple, and an angel appeared and said, your prayer has been heard. Your wife Elizabeth will bear you a son.

Your prayer has been heard. Think about that. They'd probably prayed that prayer when they were young, and then for years and years after. And maybe they'd stopped praying it altogether. But God hadn't forgotten a single one of those prayers.

And Elizabeth became pregnant with John the Baptist. And she said, thus has the Lord done to me in the days in which he looked at me, to take away my reproach among men.

I'm not sharing her story to promise you a miracle baby. I know many people who prayed just as faithfully as Elizabeth and never had a child. But I share it because it shows that God sees the long, quiet sorrow of people who wait. He doesn't think less of them. He doesn't forget their prayers. And he calls them righteous, even in the middle of their sorrow.

And there's something else. When Mary, Elizabeth's young cousin, found out she was pregnant with Jesus, the first place she went was Elizabeth's house. And Elizabeth welcomed her with so much joy. The older woman who'd waited so long became a place of comfort and wisdom for the younger one.

Sometimes, the people who've known the deepest sorrow become the ones others run to. If you've walked through infertility or loss, you might be exactly the person God uses to comfort someone else on that same road someday.

So here's what I'd like to leave you with. If you're grieving infertility or the loss of a baby, your grief is real, and it matters. God sees every tear, and he puts them in his bottle. He's near to the brokenhearted. Pour out your heart to him, like Hannah did. Be gentle with yourself. Lean on people who understand. And hold on to hope, whatever form it takes.

And here's one small step for today. If you're grieving, tell God exactly how you feel, honestly, without holding back. And if you know someone who's walking this road, reach out to them this week. Just say, I'm thinking of you. You don't have to say anything wise. Just let them know they're not alone.

Before you go, I'd love to pray for you.

Lord, you know my longing, and you know my loss. You've seen every tear I've cried, and you've put them in your bottle. Thank you that you're near to the brokenhearted. I pour out my soul to you, like Hannah did. Comfort me. Strengthen my marriage. Surround me with people who understand. Give me hope, and peace, even when I don't have answers. And hold the little ones I've lost in your arms, until I see them again. In Jesus' name, amen.

Your grief matters, and so do you. He's holding you, and every tear you've cried.
"""),
        sermon("when_life_changes_everything", "When Life Changes Everything", "Change · Genesis 12 · Hebrews 13", SceneKind.STREAM, """
Today's sermon is taken from Genesis, chapter twelve.

Change is hard. Even good change. Moving to a new city. Starting a new job. Getting married. Having a baby. Sending your kids off to college. Retiring. And then there's the change you didn't choose. A layoff. A diagnosis. A divorce. A death. A move you had to make because of circumstances outside your control.

And whether the change is good or bad, chosen or forced, it can leave you feeling unsettled. Like the ground under your feet has shifted, and you're not quite sure where to stand anymore. Everything familiar is gone, or different. You don't know the new routines yet. You miss the old ones. And you might feel lonely, or anxious, or just plain tired from all the adjusting.

If you're going through a big change right now, I want to talk with you today. Because God knows a lot about change. And he's the one thing that never changes.

Hebrews thirteen eight says, Jesus Christ is the same yesterday, today, and forever.

The same yesterday, today, and forever. When everything else in your life is changing, he's not. When you move, he goes with you. When you lose your job, he's still your provider. When the people around you change, his love for you doesn't. He's the anchor that holds when everything else is moving.

So here's what I want to share with you today. First, why change is so hard. Second, how God walks with us through change. And third, some ways to find your footing in a new season.

Let's start with the first one.

Change is hard because it involves loss. Even good change usually means giving something up. When you move, you leave behind friends, a church, a neighborhood, maybe family. When you get married, you give up some of your independence. When your kids leave home, the house gets quiet. When you retire, you lose the structure and identity that work gave you.

And that loss is real, even if the change is good. It's okay to grieve it. You can be excited about a new job and still miss your old coworkers. You can be happy about a new baby and still grieve the freedom you used to have.

Change is also hard because it brings uncertainty. When things are familiar, we know what to expect. But in a new season, we don't know the rules yet. We don't know who our friends will be. We don't know if we'll succeed. And that uncertainty can make us anxious.

And change is hard because it takes energy. Learning new routines, meeting new people, figuring out where everything is, all of that takes effort. It's exhausting. So if you're feeling tired in a season of change, that's normal.

Okay, the second thing. How does God walk with us through change?

Let's look at Abraham again. In Genesis twelve, God told Abraham, leave your country, your relatives, and your father's house, and go to the land that I will show you.

That's a huge change. Abraham was seventy-five years old. He'd lived in one place most of his life. And God told him to pack up everything and move to a place he'd never seen. And Abraham went.

And here's what God promised him. I will make of you a great nation. I will bless you and make your name great. You will be a blessing.

God didn't just tell Abraham to go. He promised to go with him, and to bless him in the new place.

And we see that pattern over and over in the Bible. When Jacob was running away from home, scared and alone, God appeared to him in a dream, and said, behold, I am with you, and will keep you, wherever you go, and will bring you again into this land. And Jacob woke up and said, surely the Lord is in this place, and I didn't know it.

Surely the Lord is in this place, and I didn't know it. Sometimes in a season of change, we feel like we've left God behind with everything else. But he's already in the new place, waiting for us.

When Joshua was about to lead the people into the promised land, a huge change after forty years in the wilderness, God said, be strong and courageous. Don't be afraid, for the Lord your God is with you wherever you go.

And when Ruth left her homeland to follow Naomi to Israel, a land where she'd be a foreigner and an outsider, God provided for her, and gave her a new family and a new home.

God goes with us into every change. He's already there. He's preparing the way.

Okay, the third thing. How do you find your footing in a new season?

The first one is, acknowledge the loss. Take time to grieve what you're leaving behind. Talk about it. Cry about it if you need to. Ecclesiastes three says there's a time to weep, and a time to laugh. A time to mourn, and a time to dance. Let yourself mourn before you try to dance.

The second one is, hold on to what doesn't change. Your relationship with God. His promises. His character. Make your time with him a priority, even when everything else is unsettled. That can be your anchor.

The third one is, build new routines. Routines give us a sense of stability. So start creating new ones. A morning walk. A regular coffee shop. A weekly dinner with someone. A time each day for prayer. Little by little, the new place will start to feel like home.

The fourth one is, find community. If you've moved, find a church right away. Join a small group. Introduce yourself to your neighbors. It takes time to build new friendships, but it's worth it. Don't wait for people to come to you. Take the first step.

The fifth one is, be patient with yourself. It takes time to adjust to big changes. Some experts say it can take a year or more to really feel settled after a big move. So don't expect to feel at home right away. Give yourself grace.

The sixth one is, look for what God is doing. Ask him, what do you want to do in me through this change? What new opportunities are here? Who do you want me to meet? Sometimes the changes we didn't want turn out to be the very places where God does something beautiful.

And the seventh one is, remember that this is temporary too. Our whole life on earth is kind of a season of change. Hebrews eleven says that the people of faith were strangers and pilgrims on the earth, looking for a better country, a heavenly one. Every place we live here is temporary. Our true home is with God. And that's the one place that will never change.

I think about a family I heard about who moved across the country for the dad's job. The kids were in middle school and high school, and they were really upset about leaving their friends. The first few months were hard. The kids were lonely. The mom cried a lot. They didn't know anyone.

And the mom said, one Sunday, we visited a church, and an older couple came up and introduced themselves, and invited us over for dinner that same afternoon. We almost said no. But we went. And that couple became like grandparents to my kids. They checked on us every week. They helped us find a doctor, a dentist, a good mechanic. And slowly, other friendships came too.

And she said, three years later, my daughter told me, Mom, I'm so glad we moved. I would never have met my best friend. And the mom said, I couldn't see it then, but God was already there, waiting for us.

I want to tell you about a change in the Bible that nobody wanted. It happened to the disciples.

For three years, they'd followed Jesus everywhere. They ate with him, traveled with him, watched him heal people, listened to him teach. Their whole lives revolved around being with him. And then, on the night before he died, Jesus told them something that must have turned their world upside down.

He said, I'm going away.

And they were devastated. Peter said, Lord, where are you going? Why can't I follow you now? Thomas said, we don't even know where you're going. How can we know the way? They didn't want things to change. They wanted Jesus to stay exactly where he was, with them, the way it had always been.

And Jesus said something that I think must have been really hard for them to believe. He said, nevertheless I tell you the truth. It is to your advantage that I go away, for if I don't go away, the Counselor won't come to you. But if I go, I will send him to you.

It is to your advantage that I go away. Can you imagine hearing that? The best thing that's ever happened to you is leaving, and he's telling you it's actually better this way?

But he was right. After Jesus rose and went back to the Father, he sent the Holy Spirit. And the Spirit didn't just walk beside them, like Jesus had. He came to live inside them. Every one of them, wherever they went. And those frightened, confused disciples became bold, powerful witnesses who changed the world.

The change they dreaded most turned out to be the best thing that could have happened.

Now, I'm not saying every change in your life will turn out to be wonderful. Some changes are just painful. But I am saying that God is able to bring good out of changes we never wanted. And sometimes, the very thing we're grieving is making room for something we can't even imagine yet.

Jesus also told them, I will not leave you orphans. I will come to you. Even in the biggest change of their lives, he promised he wouldn't leave them alone. And he makes that same promise to you.

So if you're in the middle of a change you didn't want, tell him how you feel, just like the disciples did. Ask him your questions. And then hold on to his promise. I will not leave you orphans. I will come to you.

So here's what I'd like to leave you with. Change is hard, even when it's good. It involves loss, uncertainty, and a lot of energy. But Jesus is the same yesterday, today, and forever. He goes with you into every new season. He's already there, preparing the way. Grieve what you need to grieve, hold on to him, build new routines, find community, and be patient with yourself.

And here's one small step for today. If you're in a season of change, write down one thing you miss about the old season, and one thing you're thankful for in the new one. And then pray, Lord, surely you are in this place. Help me see you here.

Before you go, I'd love to pray for you.

Lord, you know the changes happening in my life right now. You know what I'm leaving behind, and how unsettled I feel. Thank you that you're the same yesterday, today, and forever. Thank you that you go with me wherever I go. Help me grieve what I've lost, and open my eyes to what you're doing in this new season. Help me build new routines and find new friends. Be my anchor when everything else is moving. And help me trust that you're already here, preparing the way. In Jesus' name, amen.

Everything else may be changing. But he's not. Hold on to him today. He's already in your new place.
"""),
        sermon("when_everything_is_too_much", "When Everything Is Too Much", "Overwhelm · Psalm 61 · Exodus 14", SceneKind.RAIN, """
Today's sermon is taken from Psalm sixty-one.

Have you ever had one of those days, or weeks, or months, when everything just feels like too much? Too many responsibilities. Too many people needing something from you. Too many emails, too many bills, too many appointments. Too much noise. Too much pressure. And you feel like you're barely keeping your head above water.

Maybe you're a parent juggling kids and a job and a household. Maybe you're a student with deadlines piling up. Maybe you're caring for a sick family member while trying to keep everything else together. Maybe you're dealing with several hard things all at once. Or maybe there's no single big thing, just a hundred little things that have added up until you feel like you're drowning.

If that's you, I want to slow down with you for a few minutes today. Take a breath with me. Because I think God has something to say to people who feel overwhelmed.

There's a short prayer in Psalm sixty-one that I come back to a lot when I'm overwhelmed. David wrote, hear my cry, God. Listen to my prayer. From the end of the earth, I will call to you, when my heart is overwhelmed. Lead me to the rock that is higher than I.

When my heart is overwhelmed, lead me to the rock that is higher than I.

I love that picture. When you're overwhelmed, it's like being caught in a flood. The water is rising, and you can't find your footing. And David's prayer is, God, lead me to higher ground. Lead me to a rock that's taller than me, where I can stand above the flood.

So here's what I want to share with you today. First, why we get so overwhelmed. Second, what God does for overwhelmed people. And third, some practical ways to find your way to higher ground.

Let's start with the first one.

Sometimes we get overwhelmed because we're carrying more than we were meant to carry. We say yes to everything. We try to do it all ourselves. We feel responsible for everyone and everything.

Sometimes we get overwhelmed because life just hits hard, all at once. A health crisis, a job loss, a family emergency, all in the same season. And there's no way to plan for that.

Sometimes we get overwhelmed because we're not taking care of ourselves. We're not sleeping, not eating well, not resting. And when our bodies are depleted, everything feels harder.

And sometimes we get overwhelmed because we're trying to handle tomorrow's problems today. Our minds race ahead to everything that could go wrong next week, next month, next year. And it all piles up.

Okay, the second thing. What does God do for overwhelmed people?

Let's look at the people of Israel, right after they left Egypt. They'd been slaves for four hundred years. And God had just rescued them with incredible miracles. And they were walking out into freedom.

And then they looked back, and saw Pharaoh's army chasing them. Hundreds of chariots, soldiers, horses, all thundering toward them. And in front of them was the Red Sea. No way forward. No way back. Trapped.

Talk about overwhelmed. They were terrified. They cried out to Moses, were there no graves in Egypt, that you've taken us away to die in the wilderness?

And Moses said something that I think is so powerful. In Exodus fourteen, he said, don't be afraid. Stand still, and see the salvation of the Lord, which he will work for you today. The Lord will fight for you, and you shall be still.

The Lord will fight for you, and you shall be still.

And then God told Moses to lift his staff over the sea. And the waters split, and the people walked through on dry ground, with walls of water on either side. And when the Egyptian army tried to follow, the waters came crashing back down.

Sometimes, when we're overwhelmed, the most important thing we can do is be still, and let God fight for us. Not because we don't do anything. But because we stop trying to carry it all in our own strength.

And Jesus said in Matthew eleven, come to me, all you who labor and are heavily burdened, and I will give you rest. Take my yoke upon you, and learn from me, for I am gentle and lowly in heart, and you will find rest for your souls.

Heavily burdened. That's what overwhelmed feels like. Carrying a heavy load. And Jesus says, come to me. I'll give you rest. I'll help you carry it.

Okay, the third thing. Practical ways to find higher ground.

The first one is, stop and breathe. When you're overwhelmed, your body goes into stress mode. Your heart races. Your breathing gets shallow. So take a minute. Close your eyes. Breathe in slowly. Hold it. Breathe out slowly. Do that a few times. It sounds simple, but it really helps your body calm down, so you can think more clearly.

The second one is, pray David's prayer. Lord, my heart is overwhelmed. Lead me to the rock that is higher than I. Say it out loud if you need to. Bring it all to God. You don't have to sort it out first. Just bring the whole messy pile.

The third one is, write it all down. When everything is swirling in your head, it feels even bigger. So get a piece of paper, and write down everything that's overwhelming you. Every task, every worry, every responsibility. Seeing it on paper can make it feel a little more manageable.

The fourth one is, pick one thing. Look at your list, and pick one thing you can do right now. Just one. Do it. Then pick the next one. You don't have to tackle everything at once. One step at a time.

The fifth one is, let some things go. Look at your list again. Is there anything you can delegate, postpone, or just let go of completely? Not everything on your list is equally important. Some things can wait. Some things don't need to be done at all. It's okay to lower the bar on the less important stuff.

The sixth one is, ask for help. You don't have to do it all yourself. Who could help you? A spouse, a friend, a family member, a coworker, your church? People often want to help, but they don't know what you need. So tell them. Galatians six says, bear one another's burdens.

The seventh one is, take care of your body. Sleep, even if it means some things don't get done. Eat something nourishing. Drink water. Take a walk. Your body is not a machine, and when it's taken care of, you'll handle everything else better.

And the eighth one is, stay in today. Jesus said, don't be anxious for tomorrow. Tomorrow will be anxious for itself. Each day's own trouble is enough. You only have to get through today. Not this week, not this month. Today.

I think about a young mom I heard about who had three kids under five, a husband who traveled for work, and a part-time job. She said one night, after the kids were finally asleep, she sat down on the kitchen floor and just cried. The house was a mess, the laundry was piled up, she had work due the next day, and she felt like she was failing at everything.

And she said, I just prayed, God, I can't do this. It's too much. And she said, I didn't hear a voice or anything. But I felt this quiet sense of, you don't have to do it all tonight. And so she got up, put one load of laundry in, went to bed, and let the rest wait.

And the next day, she called a friend and asked for help. And the friend came over and played with the kids for two hours so she could get her work done. And she said, I learned that night that being overwhelmed isn't a sign of failure. It's a sign that I need help. And God usually sends it, if I'll ask.

I want to share one more story about being overwhelmed, because it's about Jesus's own friends, and it happened right in the middle of a normal day. It's in Luke ten.

Jesus was traveling with his disciples, and he came to a village where a woman named Martha welcomed him into her home. Now, think about that. Jesus probably didn't show up alone. He likely had at least twelve disciples with him, maybe more. So Martha suddenly had a house full of hungry guests, and she wanted everything to be just right for Jesus.

And Martha had a sister named Mary. And while Martha was rushing around the kitchen, Mary was sitting at Jesus's feet, listening to him teach.

And the Bible says Martha was distracted with much serving. And she finally came to Jesus and said, Lord, don't you care that my sister left me to serve alone? Ask her then to help me.

I relate to Martha so much. She was trying to do everything. She was overwhelmed. And she was frustrated that nobody was helping her. And honestly, she was a little resentful.

And Jesus said, Martha, Martha, you are anxious and troubled about many things, but one thing is needed. Mary has chosen the good part, which will not be taken away from her.

Notice how gently he said it. Martha, Martha. He said her name twice, like you'd say the name of someone you love who's getting worked up. He didn't scold her for serving. Serving is good. But he saw that she was anxious and troubled about many things. And he pointed her to the one thing that mattered most. Being with him.

I think a lot of us live like Martha. We're anxious and troubled about many things. The house, the job, the kids, the to-do list. And there's nothing wrong with any of those things. But when we're overwhelmed, Jesus gently says our name, and invites us to come sit with him for a while.

Here's what I've noticed. When I take time to sit at his feet, even for a few minutes, everything else gets put back in perspective. The to-do list doesn't disappear. But it stops feeling like the most important thing in the world. And somehow, I have more peace to handle it.

So if you're feeling like Martha today, rushing around, frustrated, overwhelmed, I want you to hear Jesus saying your name. Gently. And inviting you to sit with him. Just for a little while. The rest can wait.

So here's what I'd like to leave you with. If everything feels like too much right now, you're not alone, and you're not failing. Stop and breathe. Pray, lead me to the rock that is higher than I. Write it down, pick one thing, let some things go, and ask for help. The Lord will fight for you. You can be still.

And here's one small step for today. Take five minutes, right now if you can, and write down everything that's overwhelming you. Then circle just one thing you can do today. And hand the rest to God.

Before you go, I'd love to pray for you.

Lord, my heart is overwhelmed. You know everything I'm carrying, and how heavy it feels. Lead me to the rock that is higher than I. Fight for me, and help me be still. Give me wisdom to know what matters most, and what I can let go. Send people to help me carry the load. Give me rest for my soul. And help me take just one step at a time, trusting you with the rest. In Jesus' name, amen.

You don't have to carry it all today. Just take the next step, and let him carry the rest.
"""),
        sermon("the_difference_kindness_makes", "The Difference Kindness Makes", "Kindness · Luke 10 · Ephesians 4", SceneKind.DAY, """
Today's sermon is taken from Luke, chapter ten.

Think about the last time a stranger was kind to you. Maybe someone held the door when your hands were full. Maybe someone let you go ahead of them in line. Maybe a nurse sat with you a little longer than they had to. Maybe someone paid for your coffee, or helped you change a tire, or just smiled at you on a really bad day.

It's funny how much those small moments can mean, isn't it? Sometimes a single act of kindness can turn your whole day around. And sometimes, people remember a kindness for years.

We live in a world that can feel pretty harsh. People are stressed, angry, and in a hurry. Online, people say things to each other they'd never say face to face. And kindness can start to feel rare.

But kindness matters to God. A lot. And today I want to talk with you about why kindness is so powerful, and how we can grow in it.

Ephesians four thirty-two says, and be kind to one another, tenderhearted, forgiving each other, just as God also in Christ forgave you.

Notice that Paul ties our kindness to God's kindness. We're kind to others, because God has been so kind to us. Titus three says, but when the kindness of God our Savior and his love toward mankind appeared, not by works of righteousness which we did ourselves, but according to his mercy, he saved us.

God's kindness appeared. In Jesus. And it saved us. So kindness isn't just being nice. It's a reflection of the very heart of God.

So here's what I want to share with you today. First, the story Jesus told about kindness. Second, why kindness is so powerful. And third, how to practice kindness every day.

Let's start with the first one.

In Luke ten, a lawyer asked Jesus, what must I do to inherit eternal life? And Jesus asked him what the law said. And the man answered, love the Lord your God with all your heart, soul, strength, and mind, and love your neighbor as yourself. And Jesus said, you've answered correctly. Do this, and you will live.

But the man wanted to justify himself, so he asked, and who is my neighbor?

And Jesus told a story. A man was going down from Jerusalem to Jericho. That was a steep, winding road, known for being dangerous. And robbers attacked him, stripped him, beat him, and left him half dead on the side of the road.

And by chance, a priest was going down that road. And when he saw the man, he passed by on the other side.

And then a Levite, someone who served in the temple, came by too. And he saw the man, and he also passed by on the other side.

Two religious leaders. Two people who knew God's law. And they both walked right past a dying man.

And then a Samaritan came by. Now, you have to understand, Jews and Samaritans hated each other. There was centuries of bitterness between them. The people listening to Jesus's story would have expected the Samaritan to be the villain.

But the Bible says, when the Samaritan saw the man, he was moved with compassion. He came to him, bandaged his wounds, poured oil and wine on them, set him on his own animal, brought him to an inn, and took care of him. And the next day, he gave the innkeeper money and said, take care of him. Whatever you spend beyond that, I'll repay you when I return.

And Jesus asked the lawyer, which of these three do you think seemed to be a neighbor to him who fell among the robbers?

And the lawyer said, the one who showed mercy on him.

And Jesus said, go and do likewise.

So who is my neighbor? Jesus's answer was, anyone who needs your kindness. Even someone you'd normally consider an enemy. And being a neighbor means seeing their need, being moved with compassion, and doing something about it, even when it costs you.

Okay, the second thing. Why is kindness so powerful?

Kindness reflects God. When we're kind, we show people a glimpse of what God is like. Many people's first impression of God comes from how Christians treat them. When we're kind, we make God's love visible.

Kindness opens hearts. Romans two four says that God's kindness leads us to repentance. It wasn't God's anger that drew us to him. It was his kindness. And when we're kind to people, it can soften hearts that are hard, and open doors that were closed.

Kindness heals. People are carrying so much pain. Loneliness, grief, stress, shame. And a kind word, a kind gesture, can be like medicine. Proverbs sixteen twenty-four says, pleasant words are a honeycomb, sweet to the soul, and health to the bones.

And kindness changes us. When we practice kindness, we become more compassionate, less self-focused, more joyful. Proverbs eleven seventeen says, the merciful man does good to his own soul. Being kind is actually good for you too.

There's a story about a young man in high school who was walking home one day, carrying a huge stack of books. And another student noticed him and thought, why is he carrying all his books home on a Friday? And then the kid tripped, and everything went flying. So the other student stopped and helped him pick everything up, and walked with him the rest of the way, and they talked. And they became friends.

Years later, at their graduation, the young man who'd dropped the books gave a speech. And he said, the day we met, I was carrying all my books home because I'd cleaned out my locker. I didn't want to leave a mess for my mom. I'd planned to end my life that weekend. But then someone stopped to help me, and talked to me, and I realized I didn't want to die.

Now, I don't know if that story happened exactly like that. It's been told many times in different ways. But I believe the truth inside it. You never know what someone is going through. And you never know how much your kindness might mean.

Okay, the third thing. How do you practice kindness every day?

The first one is, slow down and notice. The priest and the Levite were probably in a hurry. They had places to be. A lot of times, we miss chances to be kind because we're rushing. So slow down. Look up from your phone. Notice the people around you. The cashier, the coworker, the neighbor, the person sitting alone.

The second one is, start at home. It's often easier to be kind to strangers than to the people we live with. But kindness should start with our families. Be kind to your spouse, your kids, your parents, your roommates. Say please and thank you. Speak gently. Notice what they need.

The third one is, do small things. Kindness doesn't have to be big or expensive. Hold a door. Let someone merge. Send a text to someone who's struggling. Bring a coworker a coffee. Write a thank-you note. Compliment someone. Small kindnesses add up.

The fourth one is, be kind to people who are different from you. The Good Samaritan helped someone from a group that despised his people. Jesus calls us to be kind to everyone, including people who don't look like us, think like us, or vote like us.

The fifth one is, be kind to people who are unkind to you. This is the hardest one. But Jesus said, love your enemies, do good to those who hate you, bless those who curse you. And Proverbs fifteen says, a gentle answer turns away wrath.

And the sixth one is, let kindness cost you something. The Samaritan gave his time, his oil and wine, his donkey, and his money. Real kindness often costs us something. Time, money, convenience, comfort. But that's what makes it powerful.

And if you're listening today and you feel like that young man with the books, like you're carrying too much and you don't want to go on, please reach out right now. Call your local emergency number, or reach out to a crisis line where you live, any time. You matter, and there are people who want to help you.

I want to tell you about one more act of kindness in the Bible, because it shows how kindness can echo across generations. It's the story of King David and a man named Mephibosheth.

Mephibosheth was the grandson of King Saul, the king who'd spent years trying to kill David. And he was the son of Jonathan, David's best friend. When Mephibosheth was five years old, news came that Saul and Jonathan had been killed in battle. And his nurse picked him up and ran, afraid that whoever took the throne would kill the old king's family. And in her hurry, she dropped him, and both of his feet were injured. He was disabled for the rest of his life.

Years later, after David became king, he asked a question. Is there anyone left of the house of Saul, that I may show him kindness for Jonathan's sake?

And his servants found Mephibosheth, living in a place called Lo-debar, which means something like, no pasture. A barren, forgotten place. And David sent for him.

Mephibosheth must have been terrified. In those days, new kings often wiped out the family of the old king, so nobody could challenge their throne. When he came before David, he fell on his face and called himself a dead dog.

And David said, don't be afraid, for I will surely show you kindness for Jonathan your father's sake, and will restore to you all the land of Saul your father. You will eat bread at my table continually.

And from that day on, Mephibosheth ate at the king's table, like one of the king's own sons.

Think about that. A disabled man from a forgotten place, from the family of David's enemy, who expected to be killed. And instead, he got a seat at the king's table, every day, for the rest of his life. Not because of anything he'd done. Because of a promise David had made to his friend.

That's a picture of what God has done for us. We were far away, in a barren place, broken and afraid. And God sought us out, not because we deserved it, but because of his love, and because of Jesus. And he gave us a seat at his table. Forever.

And David's kindness reminds me that kindness often means going looking for people. David asked, is there anyone I can show kindness to? He didn't wait for Mephibosheth to show up. He went searching. Maybe we can ask God that same question today. Lord, is there anyone I can show kindness to? And then go find them.

So here's what I'd like to leave you with. Kindness matters to God, because God is kind. His kindness appeared in Jesus, and it saved us. And now he calls us to be kind to one another, tenderhearted, forgiving. Kindness reflects God, opens hearts, heals wounds, and changes us. So slow down, notice, start at home, and do small things with great love. Go and do likewise.

And here's one small step for today. Do three intentional acts of kindness before the day is over. One for someone in your family, one for a stranger, and one for someone who's been hard to love.

Before you go, I'd love to pray for you.

Lord, thank you for your kindness to me. Thank you that your kindness appeared in Jesus, and saved me. Make me more like you. Slow me down so I can notice the people around me. Open my eyes to their needs. Give me a tender heart. Help me be kind at home, to strangers, and even to people who are unkind to me. And let my kindness point people to you. In Jesus' name, amen.

Somebody out there needs your kindness today. Go and do likewise. You never know how much it might mean.
"""),
        sermon("when_hope_feels_far", "When Hope Feels Far Away", "Hope · Romans 15 · Lamentations 3", SceneKind.DAWN, """
Today's sermon is taken from Romans, chapter fifteen.

Hope is a funny thing. When you have it, you barely notice it. It's just there, quietly carrying you through the day. But when you lose it, you feel it everywhere. Everything feels heavier. The future looks gray. It's hard to get out of bed, hard to make plans, hard to imagine things ever getting better.

Maybe you've been hoping for something for a long time, and it hasn't happened, and you're starting to give up. Maybe something happened that knocked the hope right out of you. A loss, a betrayal, a diagnosis, a failure. Maybe you've been fighting the same battle for so long that you're just tired of hoping, because hoping and being disappointed hurts too much.

If hope feels far away for you right now, I want to sit with you today. Not to give you cheap encouragement, or tell you to just look on the bright side. But to talk about a kind of hope that's deeper than optimism. A hope that can hold, even when everything else falls apart.

Paul wrote this in Romans fifteen thirteen. Now may the God of hope fill you with all joy and peace in believing, that you may abound in hope, in the power of the Holy Spirit.

The God of hope. That's one of the names Paul gives God. Hope isn't just something God gives. It's who he is. He's the God of hope. And he wants to fill you with it, so much that you overflow.

So here's what I want to share with you today. First, the difference between wishful thinking and real hope. Second, where hope comes from when you've lost it. And third, how to hold on to hope in hard times.

Let's start with the first one.

In everyday language, when we say we hope something will happen, we usually mean we wish it would. I hope it doesn't rain. I hope I get the job. I hope my team wins. It's uncertain. It might happen, or it might not.

But biblical hope is different. It's not wishful thinking. It's confident expectation, based on who God is and what he's promised. Hebrews six calls it an anchor of the soul, a hope both sure and steadfast.

An anchor. Think about what an anchor does. When a storm hits, the waves get rough, the wind blows, and the boat gets tossed around. But if it's anchored, it doesn't drift away. It stays connected to something solid, deep below the surface.

That's what real hope does. It doesn't stop the storm. But it keeps you from drifting away. It keeps you connected to something solid, even when everything on the surface is chaos.

And our hope is anchored in God. Not in our circumstances. Not in our own strength. Not in other people. In God, who never changes and never fails.

Okay, the second thing. Where does hope come from when you've lost it?

There's a book in the Bible called Lamentations. It was written after Jerusalem was destroyed by the Babylonians. The city was burned. The temple was gone. People had starved. Families had been torn apart. It's one of the saddest books in the whole Bible. Chapter after chapter of grief.

And in chapter three, the writer is in the depths. He says, he has made my teeth grind on gravel. He has covered me with ashes. My soul is far removed from peace. I forgot prosperity. I said, my strength has perished, and my expectation from the Lord.

My expectation from the Lord has perished. In other words, I've lost all hope.

But then, right in the middle of that despair, he says this. This I recall to my mind. Therefore I have hope. It is because of the Lord's loving kindnesses that we are not consumed, because his compassion doesn't fail. They are new every morning. Great is your faithfulness. The Lord is my portion, says my soul. Therefore I will hope in him.

Notice what happened. Nothing changed in his circumstances. The city was still destroyed. But he remembered something. He called something to mind. And that's where hope came back.

He remembered God's loving kindness. His compassion that doesn't fail. His mercies that are new every morning. His great faithfulness.

So when hope feels far away, one of the most important things you can do is remember. Remember who God is. Remember what he's done. Remember his promises. Hope often comes back, not because our situation changes, but because we remember who's with us in it.

And Romans fifteen four says, for whatever things were written before were written for our learning, that through perseverance and through encouragement of the Scriptures we might have hope. God gave us the Bible partly so that we'd have hope. All those stories of God's faithfulness, to Abraham, to Joseph, to Ruth, to David, to Peter, they're there to remind us that he'll be faithful to us too.

And the ultimate source of hope is the resurrection. First Peter one says, blessed be the God and Father of our Lord Jesus Christ, who according to his great mercy caused us to be born again to a living hope through the resurrection of Jesus Christ from the dead.

A living hope. Not a dead hope, that fades and disappears. A living one. Because Jesus is alive. If God could raise Jesus from the dead, there's no situation too dead for him to bring back to life.

Okay, the third thing. How do you hold on to hope?

The first one is, be honest about your despair. The writer of Lamentations didn't pretend. He poured out his pain. He said, I've lost all hope. And then he found it again. Hope doesn't require you to pretend things are fine. It starts by being honest.

The second one is, remember. Like the writer said, this I recall to my mind. Write down the ways God has been faithful in your life. Read the stories of his faithfulness in the Bible. Remember the times he came through before.

The third one is, focus on today. His mercies are new every morning. You don't need hope for the next twenty years right now. You just need enough for today. And he gives you fresh mercy every single morning.

The fourth one is, borrow hope from others. When you can't find hope on your own, lean on people who have it. Spend time with friends who believe for you, when you can't believe for yourself. Let them pray for you. Let them remind you of the truth.

The fifth one is, take care of yourself. Sometimes hopelessness is connected to exhaustion, or depression. And if you've been feeling hopeless for a long time, please talk to a doctor or a counselor. That's not a lack of faith. And if you ever feel like giving up on life, please call your local emergency number right away, or reach out to a crisis line where you live. There are people who want to help you hold on.

And the sixth one is, look forward. Our ultimate hope isn't just that things will get better in this life, though often they do. It's that one day, God will make everything new. Revelation twenty-one says, he will wipe away every tear from their eyes. That's coming. And no matter how dark things get now, that day is coming.

There's an old story about a man named Edward Mote, who wrote the hymn, My Hope Is Built on Nothing Less. The first verse goes, my hope is built on nothing less than Jesus' blood and righteousness. And the chorus says, on Christ, the solid rock, I stand. All other ground is sinking sand.

All other ground is sinking sand. When we put our hope in anything else, our job, our health, our relationships, our money, it can shift and sink. But when our hope is built on Jesus, it's built on solid rock. And it holds.

I want to tell you about two people in the Bible who'd completely lost hope, and how Jesus found them. It's in Luke twenty-four.

It was the Sunday after Jesus was crucified. And two of his followers were walking from Jerusalem to a village called Emmaus, about seven miles away. And they were talking about everything that had happened. The arrest, the trial, the crucifixion. Their hearts were crushed.

And as they were walking, Jesus himself came up and started walking with them. But they didn't recognize him. And he asked, what are you talking about as you walk, and why are you sad?

And one of them, named Cleopas, said, are you the only stranger in Jerusalem who doesn't know what's happened there these days? And they told him about Jesus. They said, he was a prophet, mighty in deed and word before God and all the people. And the chief priests and our rulers delivered him up to be condemned to death, and crucified him.

And then they said something that I think is one of the saddest sentences in the Bible. They said, but we were hoping that it was he who would redeem Israel.

We were hoping. Past tense. They'd had hope. They'd believed Jesus was the one. And now he was dead, and their hope had died with him.

And here's what I love. Jesus was walking right next to them while they said it. The very thing they'd lost hope in was standing right there, alive. They just couldn't see it yet.

And Jesus began explaining the Scriptures to them, starting with Moses and all the prophets, showing them how everything that had happened was part of God's plan. And when they got to the village, they invited him to stay for dinner. And when he took the bread, gave thanks, broke it, and gave it to them, their eyes were opened, and they recognized him. And then he vanished from their sight.

And they said to each other, weren't our hearts burning within us, while he spoke to us along the way? And they got up that very hour, and walked all seven miles back to Jerusalem in the dark, to tell the others, the Lord is risen indeed!

I think about that walk a lot. Two people, walking away from Jerusalem, away from their dreams, with their hope dead. And Jesus joining them on the road, even before they knew it was him.

Maybe that's you today. Walking away from something you'd hoped for. Saying, I was hoping, but now I'm not sure. And I want you to know, Jesus might be walking right next to you, even if you can't see him yet. He hasn't left you on the road. And he has a way of opening our eyes, in his time, so that hope comes back to life.

So here's what I'd like to leave you with. If hope feels far away right now, the God of hope is near. Real hope isn't wishful thinking. It's an anchor for your soul, grounded in who God is. When you've lost it, remember his loving kindness, his compassion, his faithfulness, and the resurrection of Jesus. And let him fill you with hope again, one morning at a time.

And here's one small step for today. Read Lamentations three, verses twenty-one through twenty-four, out loud. This I recall to my mind, therefore I have hope. And then write down one way God has been faithful to you before.

Before you go, I'd love to pray for you.

God of hope, you know how far away hope feels for me right now. You know how tired I am of being disappointed. Fill me with joy and peace as I trust in you. Help me remember your loving kindness, and your mercies that are new every morning. Anchor my soul in you. Surround me with people who'll hope for me when I can't. And remind me that because Jesus is alive, no situation is beyond your power. Let me overflow with hope, by the power of your Spirit. In Jesus' name, amen.

His mercies are new this morning. And there's hope for you today, because he's the God of hope.
"""),
        sermon("when_you_need_courage", "When You Need Courage", "Courage · Joshua 1 · 2 Timothy 1", SceneKind.MOUNTAIN, """
Today's sermon is taken from Joshua, chapter one.

Courage isn't the absence of fear. I think a lot of people get that wrong. We picture brave people as people who just aren't scared. Firefighters running into burning buildings. Soldiers charging into battle. Someone standing up to a bully. And we think, they must not feel afraid like I do.

But most brave people will tell you, they were terrified. Courage isn't not being afraid. Courage is being afraid and doing the right thing anyway.

And you might need courage right now. Maybe you need courage to have a hard conversation you've been avoiding. Courage to leave an unhealthy situation. Courage to ask for help. Courage to face a medical treatment. Courage to apply for a new job, or start a business, or go back to school. Courage to tell someone about your faith. Courage to admit you were wrong. Courage just to get out of bed and face another day.

If you need courage today, I want to talk with you. Because God has a lot to say to people who are afraid. And he doesn't just tell us to be brave. He gives us a reason to be.

We've talked about Joshua before, but I want to come back to him, because his story is all about courage. Moses had just died. And now God was asking Joshua to lead millions of people into a land full of enemies, fortified cities, and giants.

And God said to him, in Joshua one, have I not commanded you? Be strong and courageous. Don't be afraid. Don't be dismayed, for the Lord your God is with you wherever you go.

Notice why Joshua could be courageous. Not because he was strong enough on his own. Not because the enemies weren't real. But because God was with him. Wherever he went.

And Paul wrote to his young friend Timothy, who was apparently a bit timid, in second Timothy one, for God didn't give us a spirit of fear, but of power, love, and self-control.

A spirit of power, love, and self-control. That's what God puts in us. Not fear. Power to do what's right. Love that motivates us. And self-control to stay steady under pressure.

So here's what I want to share with you today. First, what real courage looks like in the Bible. Second, where courage comes from. And third, how to take a courageous step today.

Let's start with the first one.

The Bible is full of courageous people, and most of them were scared.

Moses was afraid to go back to Egypt and confront Pharaoh. He made excuse after excuse. I'm not eloquent. Send someone else. But he went.

Gideon was hiding in a winepress when God called him a mighty man of valor. He was afraid. But he went.

Esther was terrified to go before the king without being called, because she could be killed. But she said, if I perish, I perish. And she went.

Daniel knew he'd be thrown into the lions' den if he kept praying to God. But he opened his window and prayed, just like he always did.

Shadrach, Meshach, and Abednego refused to bow down to a golden statue, even when the king threatened to throw them into a blazing furnace. And they said, our God whom we serve is able to deliver us from the burning fiery furnace. But if not, be it known to you, O king, that we will not serve your gods.

But if not. I love that. They believed God could save them. But even if he didn't, they were still going to do what was right. That's courage.

And Peter, who once was so afraid that he denied knowing Jesus, later stood before the same religious leaders who'd had Jesus crucified, and said, we must obey God rather than men.

So courage in the Bible isn't about being fearless. It's about trusting God enough to do the right thing, even when you're scared.

Okay, the second thing. Where does courage come from?

It comes from knowing God is with you. Over and over, when God tells people to be courageous, he gives the same reason. I am with you. Isaiah forty-one ten says, don't you be afraid, for I am with you. Don't be dismayed, for I am your God. I will strengthen you. Yes, I will help you.

It comes from remembering what God has done. When David faced Goliath, he didn't rely on his own strength. He remembered how God had helped him before. He said, the Lord who delivered me out of the paw of the lion, and out of the paw of the bear, will deliver me out of the hand of this Philistine. Remembering past victories gave him courage for the new one.

It comes from love. First John four says, there is no fear in love, but perfect love casts out fear. When we know how much God loves us, it drives out fear. And when we love other people, it gives us courage to stand up for them, protect them, and serve them.

It comes from the Holy Spirit. In Acts four, after Peter and John were threatened and told to stop preaching about Jesus, the believers gathered and prayed. And they asked God for boldness. And the Bible says, the place was shaken where they were gathered together. They were all filled with the Holy Spirit, and they spoke the word of God with boldness.

They prayed for boldness, and God gave it to them. You can pray for courage too.

And it comes from perspective. When we remember that this life isn't all there is, and that our future with God is secure, it frees us to take risks for what's right. Jesus said, don't be afraid of those who kill the body, but are not able to kill the soul. When our ultimate security is in God, the threats of this world lose some of their power.

Okay, the third thing. How do you take a courageous step today?

The first one is, name your fear. What are you afraid of? Write it down. Be specific. Sometimes fear is like a shadow on the wall. It looks huge until you turn on the light and see what it really is.

The second one is, pray for courage. Ask God, like those early believers did, for boldness. Lord, I'm scared. Give me courage. Be with me. And then trust that he hears you.

The third one is, take the first small step. Courage usually doesn't happen all at once. It happens one step at a time. If you need to have a hard conversation, maybe the first step is just texting the person to set up a time. If you need to leave a bad situation, maybe the first step is calling someone for help. Do the first thing. Then the next thing.

The fourth one is, get support. You don't have to be brave alone. Tell a friend what you're facing, and ask them to pray for you and check in on you. When Moses was afraid to speak, God gave him Aaron to go with him.

The fifth one is, remember past courage. Think about a time you were scared, and did the hard thing anyway, and survived. Maybe even thrived. Let that remind you that you can do it again.

And the sixth one is, accept that you might still feel afraid. That's okay. Courage doesn't wait for the fear to go away. It moves forward with the fear. And often, the fear starts to shrink once you take the first step.

There's a woman I heard about who'd been in an abusive marriage for years. She said she was terrified to leave. Terrified of being alone, of not having enough money, of what her husband would do. And one day, she finally told a friend at church what was going on. And that friend helped her make a plan, connected her with a domestic violence advocate, and helped her find a safe place to go.

She said, the day I left, I was shaking so hard I could barely drive. But I kept praying, Lord, be with me. Be with me. And she said, I felt him with me. Every mile. And now, years later, she's safe, healed, and helping other women find the courage to get out too.

And if you're in a situation like that, please reach out. If you're in danger, call your local emergency number, or reach out to a domestic violence helpline where you live. You don't have to do this alone.

I want to spend a little more time with David and Goliath, because I think we often miss what it really teaches about courage.

The army of Israel was camped on one side of a valley, and the Philistine army was camped on the other. And every morning and every evening, for forty days, a giant named Goliath would come out and shout across the valley. He was huge. The Bible says he was over nine feet tall, wearing bronze armor that weighed more than a hundred pounds. And he'd say, choose a man, and let him come down to me. If he can fight with me and kill me, we'll be your servants. But if I win, you'll be our servants.

And every time he shouted, the Bible says King Saul and all Israel were dismayed and greatly afraid. Forty days of fear. Forty days of nobody stepping up.

And then David showed up. He was just a teenager, a shepherd boy, sent by his father to bring food to his older brothers in the army. And he heard Goliath shouting. And he said, who is this uncircumcised Philistine, that he should defy the armies of the living God?

David saw the situation completely differently than everyone else. Everyone else was looking at how big Goliath was. David was looking at how big God was.

And when David volunteered to fight, Saul tried to put his own armor on him. But David said, I can't go with these, because I haven't tested them. And he took them off. Instead, he took his shepherd's staff, chose five smooth stones from the brook, and his sling, and went out to face the giant.

And Goliath laughed at him. He said, am I a dog, that you come to me with sticks? And David said, you come to me with a sword, with a spear, and with a javelin. But I come to you in the name of the Lord of Armies, the God of the armies of Israel, whom you have defied. And he ran toward the giant, slung one stone, and it struck Goliath in the forehead, and he fell.

I see three things in David's courage that can help us. First, he focused on God, not on the giant. When all you can see is the problem, fear grows. When you look at God, courage grows.

Second, he used what God had already given him. Not Saul's armor. His own sling, his own skills, the things he'd practiced for years out in the fields with his sheep. God often gives us courage to use exactly what we already have.

And third, he ran toward the battle. He didn't just wait. Once he'd decided, he moved. Sometimes courage means running toward the hard thing, instead of waiting for it to go away.

Whatever giant you're facing today, remember that God is bigger. And he can use exactly what's already in your hands.

So here's what I'd like to leave you with. Courage isn't the absence of fear. It's trusting God enough to do the right thing anyway. And God doesn't just tell you to be courageous. He gives you a reason. He's with you, wherever you go. He's given you a spirit of power, love, and self-control. So name your fear, pray for courage, get support, and take the first step.

And here's one small step for today. Think of one thing you've been avoiding because you're afraid. Write it down. Pray for courage. And then take the very first small step toward it today.

Before you go, I'd love to pray for you.

Lord, you know what I'm afraid of. You know the step I need to take, and how scared I am to take it. Thank you that you're with me wherever I go. Thank you that you didn't give me a spirit of fear, but of power, love, and self-control. Give me courage. Give me boldness. Help me remember how you've helped me before. Surround me with people who'll stand with me. And help me take the first step, trusting you with the rest. In Jesus' name, amen.

Be strong and courageous. Don't be afraid. The Lord your God is with you, wherever you go today.
"""),
        sermon("when_you_cant_control_it", "When You Can't Control It", "Trust · Proverbs 16 · Matthew 8", SceneKind.OCEAN, """
Today's sermon is taken from Proverbs, chapter sixteen.

Most of us like to be in control. We like to plan. We like to know what's coming. We like things to go the way we expect. And when they don't, we get anxious, frustrated, or even angry.

But here's the hard truth. We control a lot less than we think we do. We can't control the economy. We can't control other people's choices. We can't control our health, not completely. We can't control the weather, or traffic, or what happens to our kids when they walk out the door. And sometimes, the harder we try to hold on to control, the more anxious we become.

If you've been struggling with something you can't control lately, I want to talk with you today. Because I think learning to let go of control, and trust God instead, is one of the most freeing things a person can do.

Proverbs sixteen nine says, a man's heart plans his course, but the Lord directs his steps.

I love that verse, because it doesn't say planning is bad. We can plan. We should plan. But in the end, God directs our steps. He's the one who's really in control.

And Proverbs nineteen twenty-one says, there are many plans in a man's heart, but the Lord's counsel will prevail.

The Lord's counsel will prevail. That can sound scary, if you don't trust him. But if you know how good he is, it's actually incredibly comforting. It means that no matter what happens, his good plans will win in the end.

So here's what I want to share with you today. First, why we try so hard to control everything. Second, who's really in control. And third, how to let go and trust.

Let's start with the first one.

I think we try to control things because we're afraid. Afraid of getting hurt. Afraid of failure. Afraid of losing something or someone. Afraid of the unknown. And control feels like safety. If I can just manage everything, nothing bad will happen.

But that's an illusion. And deep down, we know it. Which is why trying to control everything is so exhausting. We're constantly holding on, constantly worrying, constantly trying to manage things that are bigger than us.

Sometimes control also comes from pride. We think we know best. We think if we just do things our way, everything will work out. And we don't really trust God to handle it.

And sometimes, honestly, control comes from past pain. If you grew up in chaos, or you've been hurt badly, control can feel like the only way to protect yourself. And I want to be gentle with that. It makes sense. But God wants to heal those places, so you don't have to hold on so tightly.

Okay, the second thing. Who's really in control?

There's a story in Matthew eight. Jesus got into a boat with his disciples, to cross the Sea of Galilee. And a huge storm came up. The Bible says the boat was covered with the waves. These were experienced fishermen, and they were terrified. They thought they were going to die.

And Jesus was asleep.

Can you imagine? The storm is raging, the boat is filling with water, and Jesus is sleeping on a cushion in the back.

And they woke him up and said, save us, Lord! We are dying!

And Jesus said, why are you fearful, you of little faith? And then he got up, and rebuked the wind and the sea, and there was a great calm.

And the men marveled, saying, what kind of man is this, that even the wind and the sea obey him?

That's who's in control. The one who can speak to a storm and make it stop. The one who was so at peace that he could sleep through it.

Colossians one says that in him, all things were created, in the heavens and on the earth, things visible and things invisible. All things have been created through him, and for him. He is before all things, and in him all things are held together.

In him, all things hold together. Right now, Jesus is holding everything together. The universe. Your life. Every situation you're worried about. He hasn't let go.

And Romans eight twenty-eight says, we know that all things work together for good for those who love God. All things. Not just the good things. Even the things we can't control, even the things that hurt, God is working through them for good.

There's a story about a man whose house burned down. He lost everything. And he was devastated. But when a friend came to see him, the man said, I'm not going to worry about it. God allowed it, and God will provide. And the friend said, how can you be so calm? And he said, because I've learned that God is in control, and I'm not. And that's the best news I've ever heard.

Okay, the third thing. How do you let go and trust?

The first one is, figure out what you can and can't control. There's a famous prayer, often called the Serenity Prayer, that says, God, grant me the serenity to accept the things I cannot change, courage to change the things I can, and wisdom to know the difference. Take some time to sort it out. What's actually in your control? Your attitude, your effort, your choices, your words. What isn't? Other people, outcomes, the past, the future. Focus your energy on what you can control, and hand the rest to God.

The second one is, pray about it. Philippians four says, in nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God. When you feel the urge to control something you can't, turn it into a prayer. Lord, I can't control this. But you can. I'm giving it to you.

The third one is, practice open hands. Some people find it helpful to actually hold their hands open when they pray. Like you're releasing something. It's a physical way of saying, I'm letting go. I trust you with this.

The fourth one is, remember God's character. It's a lot easier to trust someone when you know they're good. So remind yourself of who God is. He's loving. He's wise. He's faithful. He's powerful. He's never once failed you. Psalm thirty-four eight says, taste and see that the Lord is good.

The fifth one is, accept that you'll need to do it again and again. Letting go isn't a one-time thing. You'll probably find yourself grabbing for control again tomorrow, and the next day. That's okay. Every time you notice it, just open your hands again.

And the sixth one is, look back. Think about times in your life when things didn't go the way you planned, and God still worked them out. Maybe even better than you planned. Remembering his faithfulness helps you trust him with what's ahead.

I think about a mom I heard about whose teenage daughter got her driver's license. And she said, I was terrified every time she left the house. I'd track her location on my phone. I'd text her constantly. I couldn't sleep until she got home. And one night, I realized I was making myself sick with worry.

And she said, I finally sat down and prayed, Lord, she's your daughter before she's mine. I can't protect her every second. But you can. I'm giving her to you. And she said, I still pray for her every time she leaves. But I don't hold on so tight anymore. And I sleep a lot better.

I want to tell you about someone in the Bible who learned to let go of control in a really painful way. His name was Jacob.

Jacob was a planner and a schemer. From the very beginning, he tried to control his own life. He tricked his brother Esau out of his birthright. He deceived his father to get the blessing. He worked out clever deals with his uncle Laban to build up his flocks. Jacob was always working an angle, always trying to make things go his way.

And then, after twenty years away, he had to go back home and face Esau, the brother he'd cheated. And he was terrified. So he did what he always did. He made a plan. He divided his family into groups. He sent gifts ahead to calm Esau down. He tried to manage every possible outcome.

But the night before he met Esau, Jacob was alone by a river. And a man came and wrestled with him all night long. And as the sun was coming up, the man touched Jacob's hip, and it was knocked out of joint. And Jacob, even with his injured hip, held on and said, I won't let you go unless you bless me.

And the man asked, what is your name? And he said, Jacob. And the name Jacob means something like, heel-grabber, or deceiver. It was a name that described how he'd lived his whole life.

And the man said, your name will no longer be called Jacob, but Israel, for you have fought with God and with men, and have prevailed. And Jacob realized he'd been wrestling with God himself.

And from that day on, Jacob walked with a limp.

I think that limp was a gift. Every step for the rest of his life, Jacob would be reminded that he wasn't in control. He couldn't outrun or outsmart everything anymore. He had to lean on God.

And the next morning, when he finally met Esau, all his careful plans turned out to be unnecessary. Esau ran to him and hugged him, and they both wept. God had already been working on Esau's heart, long before Jacob's plans could do anything.

Sometimes God lets us wrestle with things we can't control, not to hurt us, but to bring us to the place where we finally let go and cling to him. And sometimes we walk away with a limp. A reminder that we're not in charge. But we also walk away with a blessing, and a new name.

If you're wrestling right now with something you can't control, maybe the best prayer is Jacob's prayer. I won't let you go unless you bless me. Hold on to God, not to control. And trust him to work in ways your plans never could.

So here's what I'd like to leave you with. You can't control everything. And that's actually good news. Because God can. He directs your steps. His good plans will prevail. He holds all things together, and he's working all things for good. Focus on what you can control, pray about what you can't, practice open hands, and trust his good heart.

And here's one small step for today. Write down one thing you've been trying to control that's not really in your control. Then hold your hands open, and pray, Lord, I can't control this. But you can. I'm giving it to you.

Before you go, I'd love to pray for you.

Lord, you know how hard I've been holding on. You know the things I've been trying to control, and how anxious it's made me. Thank you that you're in control, and I'm not. Thank you that you hold all things together, and that your good plans will prevail. I open my hands, and I give these things to you. Give me serenity to accept what I can't change, courage to change what I can, and wisdom to know the difference. Help me trust your good heart. In Jesus' name, amen.

You don't have to hold it all together. He already is. Open your hands today, and rest.
"""),
        sermon("when_people_are_hard_to_love", "When People Are Hard to Love", "Difficult people · Luke 6 · Romans 12", SceneKind.DAY, """
Today's sermon is taken from Luke, chapter six.

We all have them. The people who are just hard to love. Maybe it's a coworker who's always negative. A neighbor who complains about everything. A relative who criticizes you every time you see them. A boss who's never satisfied. A friend who only calls when they need something. Someone at church who rubs you the wrong way.

And sometimes it's more than just annoying. Sometimes it's someone who's really hurt you. Who's lied about you, or betrayed you, or treated you badly. And the idea of loving them feels impossible.

If you've got someone like that in your life right now, I want to talk with you today. Because Jesus actually had a lot to say about loving difficult people. And honestly, it's some of the hardest stuff he ever taught.

In Luke six, Jesus said this. But I tell you who hear, love your enemies. Do good to those who hate you. Bless those who curse you, and pray for those who mistreat you.

And then he said, if you love those who love you, what credit is that to you? For even sinners love those who love them. If you do good to those who do good to you, what credit is that to you? For even sinners do the same.

In other words, loving people who are easy to love isn't anything special. Anybody can do that. But loving people who are hard to love, that's where we really start to look like God.

And Jesus said, be merciful, even as your Father is also merciful.

So here's what I want to share with you today. First, why some people are so hard to love. Second, what Jesus did with difficult people. And third, some practical ways to love the hard-to-love people in your life.

Let's start with the first one.

Some people are hard to love because they're hurting. There's an old saying that hurt people hurt people. A lot of difficult behavior comes from pain. The coworker who's always critical might have grown up with a parent who was never satisfied. The neighbor who's always angry might be lonely. The relative who's always negative might be dealing with depression or fear. That doesn't excuse their behavior. But it can help us have some compassion.

Some people are hard to love because they're different from us. They have different personalities, different opinions, different ways of doing things. And sometimes we judge them just because they're not like us.

Some people are hard to love because of our own stuff. Sometimes the things that bother us most in other people are the things we struggle with ourselves. Or they remind us of someone who hurt us in the past. It's worth asking, is it really them, or is something in me reacting?

And some people are hard to love because they really are treating us badly. They're unkind, or dishonest, or manipulative. And that's real.

Okay, the second thing. What did Jesus do with difficult people?

Jesus was surrounded by difficult people. His disciples argued about who was the greatest. They didn't understand what he was teaching. Peter denied him. Judas betrayed him. The religious leaders constantly tried to trap him and eventually had him killed. The crowds wanted miracles but didn't really want him.

And yet, Jesus loved them all.

He washed Judas's feet, knowing Judas would betray him. He kept teaching his disciples, patiently, even when they didn't get it. He restored Peter after Peter denied him. He ate with tax collectors and sinners, people that everyone else looked down on.

And on the cross, as he was dying, he looked at the people who'd crucified him, the soldiers who'd mocked him, and the crowds who'd jeered, and he prayed, Father, forgive them, for they don't know what they are doing.

That's how Jesus loved difficult people. Not because they deserved it. But because that's who he is.

And Romans five says, God commends his own love toward us, in that while we were yet sinners, Christ died for us. We were the difficult people. We were God's enemies. And he loved us anyway.

When we remember that, it changes how we see the difficult people in our lives. We're not better than them. We've just been loved by God, while we were difficult too.

Okay, the third thing. Practical ways to love difficult people.

The first one is, pray for them. Jesus said, pray for those who mistreat you. It's really hard to stay bitter toward someone you're praying for. And prayer doesn't just change them. It changes you. So pray for their needs, their hearts, their struggles.

The second one is, try to understand them. Ask yourself, what might they be going through? What pain might be behind their behavior? You might not know the answer. But just asking the question can soften your heart.

The third one is, don't take everything personally. A lot of times, when people are difficult, it has more to do with them than with you. Their bad mood, their stress, their past. You don't have to absorb every negative thing they throw at you.

The fourth one is, respond with kindness, not revenge. Romans twelve says, repay no one evil for evil. If your enemy is hungry, feed him. If he is thirsty, give him a drink. Don't be overcome by evil, but overcome evil with good. Kindness is powerful. It can disarm people. And even if it doesn't change them, it keeps you from becoming bitter.

The fifth one is, set healthy boundaries. Loving someone doesn't mean letting them walk all over you. Jesus loved people, but he also said no sometimes. He walked away from people who wanted to throw him off a cliff. He didn't let people control him. You can love someone and still limit your time with them, or refuse to let them treat you badly.

The sixth one is, focus on what you can control. You can't make a difficult person change. But you can control how you respond. Romans twelve eighteen says, if it is possible, as much as it is up to you, be at peace with all men. Do your part. Leave the rest to God.

And the seventh one is, ask God for his love. Honestly, some people are so hard to love that we can't do it in our own strength. And that's okay. Ask God to love them through you. First John four says, we love, because he first loved us. His love can flow through us, even when ours runs out.

There's a story about a woman who had a coworker who was really unkind to her. She was rude, critical, and gossiped about her. And this woman was so frustrated that she started dreading going to work.

And one day, she decided to try something. She started praying for her coworker every morning. And she made a point of doing one kind thing for her each week. Bringing her a coffee. Complimenting her work. Asking about her weekend.

And she said, for weeks, nothing changed. The coworker was still difficult. But then one day, the coworker broke down crying in the break room, and told her that her marriage was falling apart, and she was barely holding it together. And she said, I don't know why I'm telling you this. You're the only one here who's been nice to me.

And the woman said, I realized all that rudeness had been coming from pain. And because I'd been praying for her, I was ready to love her when she needed it.

I want to tell you about one of the hardest-to-love people in the Bible, and how God loved him anyway. It was a man named Saul, the first king of Israel. And the person who had to love him was David.

We've talked about how Saul became jealous of David and tried to kill him. But I want to look at what David did during those years, because I think it's an amazing example of loving a difficult person.

Saul chased David through the wilderness for years, with thousands of soldiers, trying to hunt him down. And one day, Saul went into a cave to relieve himself. And he had no idea that David and his men were hiding deep inside that very cave.

David's men whispered to him, this is the day the Lord told you about. God has delivered your enemy into your hand. Do whatever you want to him.

And David crept up and cut off a corner of Saul's robe, without Saul noticing. But then, the Bible says, David's heart struck him. He felt guilty even for that. And he told his men, the Lord forbid that I should do this thing to my lord, the Lord's anointed. And he wouldn't let them hurt Saul.

And after Saul left the cave, David came out and called after him. My lord the king! And when Saul looked back, David bowed down to the ground. And he held up the piece of the robe and said, see, I could have killed you today, but I didn't. I haven't sinned against you, even though you're hunting me to take my life. May the Lord judge between me and you, and may the Lord avenge me on you, but my hand will not be on you.

And Saul wept. He said, you are more righteous than I, for you have done good to me, while I have done evil to you.

Later, it happened again. David snuck into Saul's camp at night while everyone was asleep, and he could have killed Saul with his own spear. And again, he refused.

David didn't pretend Saul was a good guy. He didn't trust him or go back to live in his palace. He kept a safe distance. That's a healthy boundary. But he refused to take revenge. He left judgment to God. And he kept treating Saul with honor, even when Saul didn't deserve it.

And when Saul eventually died in battle, David didn't celebrate. He grieved. He wrote a song of lament for Saul and Jonathan, and he had it taught to the people. That's a heart that had truly refused to be overcome by bitterness.

I think David's story shows us that loving a difficult person doesn't mean being a doormat. It doesn't mean trusting someone who's dangerous. But it does mean refusing to repay evil with evil, leaving revenge in God's hands, and keeping your own heart free from hatred. And that's something only God can really do in us.

So here's what I'd like to leave you with. Some people are really hard to love. But Jesus calls us to love them anyway, because that's how he loved us. Pray for them. Try to understand them. Don't take everything personally. Respond with kindness. Set healthy boundaries. And ask God to love them through you.

And here's one small step for today. Think of the person in your life who's hardest to love. Pray for them by name. And then do one small, kind thing for them this week, even if they don't deserve it.

Before you go, I'd love to pray for you.

Lord, you know the people in my life who are hard to love. You know how they've frustrated me, or hurt me. Thank you that you loved me when I was difficult too. Help me see them the way you see them. Give me compassion for the pain behind their behavior. Help me respond with kindness, not revenge. Give me wisdom about boundaries. And when my love runs out, love them through me. In Jesus' name, amen.

Loving the easy people is easy. Loving the hard ones is where we start to look like him. Go love someone hard today.
"""),
        sermon("when_you_keep_falling", "When You Keep Falling Into the Same Sin", "Sin and grace · Romans 7 · 1 John 1", SceneKind.DAWN, """
Today's sermon is taken from Romans, chapter seven.

Turn with me. Romans chapter seven. And I want to read you one of the most honest things ever written in the New Testament. Paul says this. I do not understand what I do. For what I want to do I do not do, but what I hate I do.

What I want to do, I do not do. What I hate, I do.

Who wrote that? Not a new believer. Not someone still figuring things out. This is Paul. The apostle Paul. The man who wrote more of the New Testament than anyone else. The man who planted churches across the Roman world. The man who said, for me to live is Christ and to die is gain.

And this same man is saying — I keep doing the thing I hate.

Can you see it? You are not alone in this.

And then Paul writes one of the most powerful declarations in all of scripture. Verse twenty-four. What a wretched man I am! Who will rescue me from this body that is subject to death?

Who will rescue me?

And then immediately — verse twenty-five — Thanks be to God, who delivers me through Jesus Christ our Lord!

That answer comes fast. It does not wait. Who will rescue me? God will. Through Jesus Christ. That is the answer. And it is the only answer.

Now turn with me to First John, chapter one. Because John says something that is so important for anyone who keeps falling. Verse nine. If we confess our sins, he is faithful and just and will forgive us our sins and purify us from all unrighteousness.

He is faithful — not we are faithful.

Your side of this verse is one word — confess. His side is faithful and just, forgive, and purify. The work is not equal. And it was never meant to be.

Here is what I want to say to the person who has fallen again today. The same thing they fell into last week, or last month, or last year. And they are sitting there right now under a pile of shame, telling themselves — this proves I am not really saved. This proves I am hopeless. This proves God is done with me.

That is a lie. And I need you to hear me say it plainly. That. Is. A lie.

Romans eight, verse one. There is therefore now no condemnation for those who are in Christ Jesus.

No condemnation. Not reduced condemnation. Not condemnation with exceptions. None. The blood of Jesus covers every fall — including this one, including the ones you have not committed yet. That is what the cross means.

But I want to also say this clearly. Grace is not permission. The fact that God forgives completely does not mean the pattern of falling is acceptable to live with. Paul's question was — who will rescue me? He wanted to be free. Not just forgiven. Free.

And that freedom is real and it is available. But it comes through what Paul says in Romans eight, verse five. Those who live according to the flesh have their minds set on what the flesh desires; but those who live in accordance with the Spirit have their minds set on what the Spirit desires.

The mind. The battle for your behavior starts in your mind. It starts in what you dwell on, what you consume, what you let stay close. You cannot keep walking toward the same thing and expect to stop falling into it. At some point you have to change the direction.

That means community. People who know what you are fighting. People who can pray with you, check on you, stand with you. It means accountability. And it means being honest with God every single day — not just when you fall, but before you fall.

You are not too far gone. You are not beyond rescue. Paul was not beyond rescue. And neither are you.

Confess it today. All of it. And then receive what First John says is yours — forgiveness. And purification. God is not done with you. He is still working.

Pray with me.

Lord, I have fallen again. And I am not going to dress it up or make excuses. I confess it to you now. I know you are faithful — even when I am not. Forgive me. And then do more than forgive me — free me. Set a new pattern in me. Change what my mind runs to. Put people around me who can help me stand. I want to be free, not just forgiven. In Jesus' name, amen.

Confess it, receive it, and then take one step toward freedom today. He is faithful. He will help you.


"""),
        sermon("god_cares_about_little_things", "God Cares About the Little Things", "God's care · Matthew 10 · 1 Peter 5", SceneKind.MEADOW, """
Today's sermon is taken from Matthew, chapter ten.

Sometimes I think we believe God cares about the big things in our lives, but not the little things. We'll pray about cancer, or a job loss, or a broken marriage. But we don't think to pray about a headache, or a lost set of keys, or a bad day at work, or the fact that we're feeling a little lonely. We figure God's too busy for that. He's running the universe. Why would he care about my little stuff?

But here's what I want you to know today. God cares about the little things. All of them. He's not too busy. He's not too big. He cares about every detail of your life, because he cares about you.

Jesus said something in Matthew ten that I think is one of the most comforting things he ever said. Aren't two sparrows sold for a penny? Not one of them falls on the ground apart from your Father's will. But the very hairs of your head are all numbered. Therefore don't be afraid. You are of more value than many sparrows.

Think about that. Sparrows were some of the cheapest things you could buy in the market. Two of them for a penny. Almost worthless. And yet, God notices every single one. Not one of them falls without him knowing.

And then Jesus says, the very hairs of your head are all numbered. God knows exactly how many hairs are on your head. That's how closely he pays attention to you. And if he knows that, don't you think he knows about your headache, your worry, your lonely afternoon?

And first Peter five seven says, casting all your worries on him, because he cares for you.

All your worries. Not just the big ones. All of them. Because he cares for you.

So here's what I want to share with you today. First, the God who notices. Second, why we think God doesn't care about little things. And third, how to bring the little things to him.

Let's start with the first one.

All through the Bible, we see a God who pays attention to details.

When Hagar was alone in the desert, crying, God saw her. She called him, the God who sees me.

When Elijah was exhausted under a tree, God sent an angel with warm bread and water. He didn't just give Elijah a spiritual message. He made sure he had something to eat.

When Jesus was at a wedding, and they ran out of wine, he cared enough about the family's embarrassment to perform a miracle. It wasn't a life-or-death situation. It was a party. And he cared.

When Jesus fed five thousand people, he told his disciples to gather up the leftovers, so that nothing would be wasted.

When a woman touched the edge of his cloak in a huge crowd, he stopped everything to find her and speak to her.

When Jesus rose from the dead, and met his disciples on the beach, he had a fire going and breakfast cooking. He knew they'd been fishing all night, and they'd be hungry.

That's the kind of God we have. A God who notices the little things. Who cares about hunger, embarrassment, loneliness, and tired disciples who need breakfast.

And Psalm one thirty-nine says, you know my sitting down and my rising up. You perceive my thoughts from afar. You search out my path and my lying down, and are acquainted with all my ways. For there is not a word on my tongue, but behold, Lord, you know it altogether.

He knows when you sit down and when you get up. He knows your thoughts. He knows every word before you say it. He's acquainted with all your ways. That's not a distant God. That's a God who's intimately involved in every detail of your life.

Okay, the second thing. Why do we think God doesn't care about little things?

I think sometimes we imagine God like a busy executive. He's got important things to do, and we don't want to bother him with small stuff. We save our prayers for the big emergencies.

But God isn't like a busy executive. He's like a loving father. And a loving father cares about everything in his kid's life. When a little kid comes running with a scraped knee, a good dad doesn't say, that's too small for me to deal with. He picks them up, looks at the scrape, and puts a bandage on it.

Sometimes we also feel like we're not important enough for God to care about the little things. Like he cares about the world in general, but not about me specifically. But Jesus said, you are of more value than many sparrows. You're not just one of billions. You're known, and loved, by name.

And sometimes we've just never thought about it. We've been taught to pray about big things, and we've never realized that we can talk to God about anything.

Okay, the third thing. How do you bring the little things to him?

The first one is, talk to him throughout the day. Prayer doesn't have to be formal, or long, or only in the morning or before meals. First Thessalonians five says, pray without ceasing. That means you can talk to God all day long, about anything. Lord, help me find a parking spot. Lord, give me patience with this traffic. Lord, thank you for this good cup of coffee. Lord, I'm feeling a little sad right now.

The second one is, notice his care. Start paying attention to the little ways God takes care of you. The text from a friend at just the right moment. The parking spot that opened up. The song that came on the radio when you needed it. The sunset on your drive home. Those aren't accidents. They're little love notes from a Father who cares.

The third one is, give thanks for small things. When you notice his care, thank him. Thank you for this sunny day. Thank you for this meal. Thank you for my dog. Gratitude for small things helps you see how much God is doing in your life.

The fourth one is, don't be embarrassed to ask. If it matters to you, it matters to him. You can pray about your kid's spelling test, your sore back, your pet that's sick, your lost wallet. Philippians four says, in everything, by prayer and petition with thanksgiving, let your requests be made known to God. In everything.

And the fifth one is, trust him with the outcome. He might not always answer the little prayers the way we want, just like the big ones. But when we bring them to him, we're building a relationship of trust. And we're reminding ourselves that he's involved in every part of our lives.

There's a story about a missionary doctor named Helen Roseveare, who served in Africa in the twentieth century. One night, a mother died in childbirth at her hospital, leaving behind a tiny premature baby and a two-year-old daughter. They had no incubator, and the baby needed to be kept warm. They had a hot water bottle, but when they went to fill it, it burst. It was the last one they had.

The next day, Helen told the orphan children she cared for about the baby, and asked them to pray. And a ten-year-old girl named Ruth prayed, please, God, send us a hot water bottle today. It'll be no good tomorrow, because the baby will be dead. And then she added, and while you're at it, would you please send a dolly for the little girl, so she'll know you really love her?

Helen said she wasn't sure God could answer that. The only way a hot water bottle could get there was in a package from home, and she hadn't gotten a package in almost four years.

That afternoon, a large package arrived. And inside, among clothes and bandages, was a brand new rubber hot water bottle. And when Ruth saw it, she said, if God sent the bottle, he must have sent the dolly too. And she dug to the bottom of the box, and pulled out a small, beautifully dressed doll.

That package had been sent five months earlier, by a group of women back home who'd felt led to pack a hot water bottle, even though it was going to the equator. And one little girl had added a doll.

God had answered that little girl's prayer, before she even prayed it.

I want to share one more little detail from the life of Jesus, because I think it tells us so much about how much he cares. It's in Mark five, right after he healed the woman who touched his cloak.

While Jesus was still talking to her, some people came from the house of a man named Jairus, a synagogue leader whose twelve-year-old daughter was dying. And they said, your daughter is dead. Why bother the Teacher any more?

But Jesus said to Jairus, don't be afraid. Only believe.

And he went to the house, and took the girl's parents and three of his disciples into the room where she was lying. And he took her by the hand, and said to her, talitha cumi, which means, little girl, I say to you, get up. And immediately, the girl stood up and walked.

And everyone was amazed. And then Jesus said something that I just love. He told them to give her something to eat.

Think about that. He'd just raised a little girl from the dead. Everyone was stunned. Her parents were overwhelmed with joy and shock. And in the middle of all that, Jesus thought about something so simple. She's probably hungry. Somebody get her a snack.

That's the kind of Savior we have. He can raise the dead, and he also notices when a little girl needs lunch.

And I love that Mark kept the actual words Jesus said in his own language. Talitha cumi. It's like the people who were there never forgot the tender way he spoke to her. Little girl, get up. Not a booming command. A gentle word, like a parent waking a child up in the morning.

I think Jesus speaks to us that way too. Not just in the big, dramatic moments, but in the ordinary ones. When we're tired. When we're sad. When we're hungry, or lonely, or worried about something small. He's there, noticing, caring, taking us gently by the hand.

So the next time you think something is too small to bring to him, remember the little girl, and the snack. He cares about the big miracles, and he cares about the little things too. Both matter to him, because you matter to him.

So here's what I'd like to leave you with. God cares about the little things. He notices every sparrow. He's numbered every hair on your head. He cares about your hunger, your loneliness, your bad day, and your lost keys. So talk to him throughout the day, notice his care, give thanks for small things, and don't be embarrassed to ask. If it matters to you, it matters to him.

And here's one small step for today. Throughout the day, every time something little happens, good or bad, say a short prayer about it. Just a sentence. And at the end of the day, look back and notice how many times God showed up in the little things.

Before you go, I'd love to pray for you.

Lord, thank you that you care about every detail of my life. Thank you that you notice every sparrow, and you've numbered every hair on my head. Forgive me for thinking some things are too small for you. Help me talk to you about everything. Open my eyes to see your care in the little things. And remind me, every day, that I matter to you. In Jesus' name, amen.

No detail of your life is too small for him. Talk to him about the little things today. He's listening.
"""),
        sermon("when_youre_fighting_addiction", "When You're Fighting Addiction", "Freedom · John 8 · Galatians 5", SceneKind.STREAM, """
Today's sermon is taken from John, chapter eight.

Addiction is one of the loneliest battles a person can fight. It often starts small. A drink to take the edge off after a hard day. A pill to manage the pain. A little gambling just for fun. A few minutes online that turns into hours. And slowly, without even realizing it, the thing you used to control starts controlling you.

And then you're trapped. You want to stop. You've tried to stop. You've made promises to yourself, your family, and God. And you keep going back. And with every relapse, the shame gets heavier, and the hope gets smaller.

If you're fighting an addiction right now, whether it's alcohol, drugs, pornography, gambling, food, shopping, or something else, I want you to know first, you're not a bad person. You're a person who's hurting, and caught in something really powerful. And there's hope.

And before we go any further, I want to make sure you know where to find help. A doctor or a counselor can help you find treatment near you, and many recovery groups meet online, for free. And if you're ever in danger of overdose, or having thoughts of ending your life, please call your local emergency number right away, or reach out to a crisis line where you live.

Okay. Let's talk.

Jesus said something in John eight that I think speaks right to the heart of addiction. He said, most certainly I tell you, everyone who commits sin is the bondservant of sin. And then he said, if therefore the Son makes you free, you will be free indeed.

Free indeed. Not partly free. Not a little bit free. Free indeed.

And Galatians five one says, stand firm therefore in the liberty by which Christ has made us free, and don't be entangled again with a yoke of bondage.

So here's what I want to share with you today. First, understanding addiction. Second, what God offers people who are trapped. And third, the path toward freedom.

Let's start with the first one.

Addiction is complicated. It's not just a matter of willpower. Doctors and scientists now understand that addiction changes the brain. Substances and certain behaviors can hijack the brain's reward system, so that it starts to crave them more and more, and the person needs more to get the same effect. That's why it's so hard to just stop.

And addiction is often connected to pain. A lot of people who struggle with addiction are trying to numb something. Trauma, grief, anxiety, depression, loneliness, shame. The addiction becomes a way of coping, of escaping, of feeling okay for a little while.

That doesn't mean addiction isn't also a spiritual issue. The Bible talks about being slaves to sin, and addiction is a powerful picture of what that looks like. But it means that healing usually involves the whole person. Body, mind, and spirit.

Okay, the second thing. What does God offer?

He offers freedom. Jesus said, if the Son makes you free, you will be free indeed. And when he began his ministry, he read from Isaiah and said, he has sent me to proclaim release to the captives, and to set free those who are oppressed. Jesus came specifically for people who are trapped.

He offers forgiveness. No matter how many times you've relapsed. No matter what you've done to feed your addiction. No matter who you've hurt. First John one nine says, if we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness.

He offers power. You can't beat this on your own. But you don't have to. Philippians four thirteen says, I can do all things through Christ, who strengthens me. And Ephesians three says God is able to do exceedingly abundantly above all that we ask or think, according to the power that works in us. The same power that raised Jesus from the dead is available to you.

He offers a new identity. You're not your addiction. Second Corinthians five seventeen says, if anyone is in Christ, he is a new creation. The old things have passed away. Behold, all things have become new. Your addiction doesn't define you. Christ does.

And he offers community. God doesn't expect you to fight this alone. He gives us his church, and other people who can walk with us.

There's a man named Bill Wilson, who co-founded Alcoholics Anonymous in the nineteen thirties. He'd been a severe alcoholic, and had tried everything to stop, and failed. Doctors told his wife he'd probably either die or end up in an institution. And then, through a friend, he had a spiritual awakening, and found the strength to stop drinking. And he realized that one of the keys to staying sober was helping other alcoholics, and having them help him.

The program he helped start, with its twelve steps, has helped millions of people around the world. And at its heart are some really biblical ideas. Admitting you're powerless. Turning to a higher power for help. Confessing your wrongs. Making amends. Helping others. Not doing it alone.

Okay, the third thing. The path toward freedom.

The first step is, admit you need help. This is often the hardest step. A lot of people stay stuck for years because they won't admit how bad things have gotten. But freedom starts with honesty. Say it out loud. To God. To yourself. To someone you trust. I have a problem, and I need help.

The second step is, tell someone. Addiction thrives in secrecy and shame. James five sixteen says, confess your sins to one another, and pray for one another, that you may be healed. Find a trusted person, a pastor, a counselor, a friend, a family member, and tell them what's going on. You'll be amazed at how much lighter you feel.

The third step is, get professional help. Depending on what you're struggling with, you might need medical help, especially if you're dealing with alcohol or drugs, because withdrawal can be dangerous. Talk to a doctor. Look into treatment programs. See a counselor who specializes in addiction. This is not a lack of faith. God often brings healing through doctors and counselors.

The fourth step is, join a recovery group. Celebrate Recovery is a Christian recovery program that meets in many churches across the country. There are also groups like Alcoholics Anonymous, Narcotics Anonymous, and others. Being with people who understand what you're going through, and who are fighting the same battle, is incredibly powerful.

The fifth step is, deal with the pain underneath. As you get sober, the feelings you've been numbing will start to come up. That's hard, but it's also an opportunity for healing. Work through them with a counselor. Bring them to God. Let him heal the wounds that the addiction was covering.

The sixth step is, build new habits. Replace the addiction with healthy things. Exercise. Time with God. Healthy friendships. Serving others. New hobbies. Fill the space that the addiction used to fill.

And the seventh step is, take it one day at a time. Recovery is a journey, not a single event. There might be setbacks. If you relapse, don't give up. Get back up, reach out for help, and keep going. Every day of freedom is a victory.

I think about a woman I heard about who struggled with alcohol for fifteen years. She'd lost her marriage, her job, and nearly lost custody of her kids. And she said, I hated myself. I'd wake up every morning and promise I wouldn't drink, and by noon I'd be drinking. I didn't think I could ever change.

And one day, she walked into a Celebrate Recovery meeting at a church near her house. And she said, I sat in the back, and I cried the whole time. And afterward, a woman came up and hugged me and said, I was where you are. You're going to be okay.

She said, that was the first time I believed it might be possible. She got a sponsor. She went to meetings every week. She saw a counselor. And she said, it was the hardest thing I've ever done. But now, years later, she's sober, she has her kids back, and she leads a group for women who are just starting their recovery.

She said, I couldn't do it on my own. I needed God, and I needed people. And they were both there for me.

I want to share a story from the Gospels about a man who'd been trapped for a really long time, because I think it speaks to anyone who's been stuck in addiction for years.

In John five, there was a pool in Jerusalem called Bethesda. And around that pool, there were five covered porches, and they were full of sick people. Blind, lame, paralyzed. They were there because people believed that every so often, the water would be stirred, and the first person into the water would be healed.

And one man there had been sick for thirty-eight years. Thirty-eight years. That's a long time to be stuck.

And Jesus saw him lying there, and knew he'd been there a long time. And he asked him a question that might sound strange. He said, do you want to be made well?

Now, you'd think the answer would be obvious. Of course he wanted to be well. But I think Jesus asked for a reason. Sometimes, after being stuck for a long time, we get used to it. It becomes our identity. It becomes familiar. And even though we hate it, change feels scary. Being well would mean a whole new life, with new responsibilities, and no more excuses.

And the man didn't really answer the question. He said, sir, I have no one to put me into the pool when the water is stirred. While I'm coming, another steps down before me.

I have no one. I think that's one of the saddest lines in the Bible. Thirty-eight years, and nobody to help him. He felt completely alone, and completely stuck.

And Jesus said to him, arise, take up your mat, and walk. And immediately, the man was made well, and took up his mat, and walked.

I love this story for people fighting addiction. Because it shows that Jesus sees people who've been stuck for a really long time. He doesn't pass them by. And it shows that freedom often starts with an honest answer to his question. Do you want to be made well?

And notice what the man said. I have no one. Part of his problem was isolation. And part of the solution, for us, is not being alone. Jesus can heal instantly, and sometimes he does. But often, he brings healing through people. Through a sponsor who answers the phone at two in the morning. Through a recovery group. Through a friend who drives you to treatment. Through a counselor who helps you understand your pain.

So if you've been stuck for a long time, I want you to hear Jesus asking you, gently, do you want to be made well? And if the answer is yes, even a shaky yes, tell him. And then let him bring you the people and the help you need. You don't have to say, I have no one, anymore.

So here's what I'd like to leave you with. If you're fighting addiction, you're not hopeless. Jesus came to set captives free. He offers forgiveness, power, a new identity, and community. Admit you need help, tell someone, get professional help, join a recovery group, deal with the pain underneath, build new habits, and take it one day at a time. If the Son makes you free, you will be free indeed.

And here's one small step for today. Tell one person the truth about what you're struggling with. And then look up a recovery group near you, or talk to your doctor.

Before you go, I'd love to pray for you.

Lord, you know what I'm fighting. You know how trapped I feel, and how many times I've tried and failed. Thank you that you came to set captives free. Forgive me, and cleanse me. Give me the courage to tell someone, and to get the help I need. Heal the pain I've been trying to numb. Give me strength for today, just today. Surround me with people who'll walk with me. And set me free, Lord. Free indeed. In Jesus' name, amen.

Freedom is possible. It starts with one honest step. Take it today. You don't have to fight alone.
"""),
        sermon("when_the_pain_doesnt_go_away", "When the Pain Doesn't Go Away", "Chronic pain · 2 Corinthians 4 · Romans 8", SceneKind.RAIN, """
Today's sermon is taken from Second Corinthians, chapter four.

Some pain comes and goes. You sprain an ankle, it hurts for a few weeks, and then it heals. You get the flu, you feel awful for a few days, and then you're back to normal. But some pain doesn't go away.

If you live with chronic pain or chronic illness, you know exactly what I mean. Back pain that never really stops. Migraines that steal days from your life. Arthritis, fibromyalgia, autoimmune diseases, nerve pain, the effects of an old injury. Pain that wakes you up at night, and greets you in the morning. Pain that makes you cancel plans, miss work, and wonder if you'll ever feel normal again.

And chronic pain isn't just physical. It's exhausting emotionally. It can make you feel isolated, because people don't understand. They might say, but you look fine. Or they get tired of hearing about it. It can make you feel like a burden. It can lead to depression and anxiety. And it can shake your faith, especially if you've prayed for healing over and over, and the pain is still there.

If that's your life, I want to sit with you today. I can't take your pain away. But I want to share some things from God's Word that I hope can bring you some comfort, and some strength for the road.

Paul wrote this in second Corinthians four. We are pressed on every side, yet not crushed. Perplexed, yet not to despair. Pursued, yet not forsaken. Struck down, yet not destroyed.

And then a little later, he says, therefore we don't faint, but though our outward man is decaying, yet our inward man is renewed day by day. For our light affliction, which is for the moment, works for us more and more exceedingly an eternal weight of glory, while we don't look at the things which are seen, but at the things which are not seen.

Pressed, but not crushed. Struck down, but not destroyed. Paul knew suffering. He'd been beaten, shipwrecked, stoned, and imprisoned. He had his thorn in the flesh that God didn't take away. And yet he found a way to keep going, and even to find hope.

So here's what I want to share with you today. First, God sees your pain. Second, how to keep faith when the pain doesn't leave. And third, some practical encouragement for living with chronic pain.

Let's start with the first one.

God sees your pain. Every bit of it. Psalm fifty-six eight says, you count my wanderings. You put my tears into your bottle. Aren't they in your book? He sees every tear, every sleepless night, every time you grit your teeth to get through the day.

And Jesus knows what pain feels like. He was beaten, whipped, crowned with thorns, and nailed to a cross. Isaiah fifty-three calls him a man of suffering, and acquainted with grief. He's not a distant God who doesn't understand. He's been there. He's felt it.

And Hebrews four says, we don't have a high priest who can't be touched with the feeling of our infirmities. That word infirmities means weaknesses, sicknesses. Jesus is touched by your pain. He feels it with you.

Okay, the second thing. How do you keep faith when the pain doesn't leave?

This is really hard. And I don't want to give easy answers. But here are a few things that I hope help.

First, it's okay to keep asking for healing. God still heals. Sometimes miraculously, sometimes through medicine, sometimes gradually. And you can keep asking. Paul asked three times. Jesus told stories about persistent prayer. So keep bringing it to him.

Second, it's okay to be honest about your frustration. The psalms are full of people asking God, how long? How long will you forget me? How long will I have this sorrow in my heart? You can say that too. God can handle your honest feelings.

Third, remember that God's grace is enough. When Paul asked God to take away his thorn, God said, my grace is sufficient for you, for my power is made perfect in weakness. That doesn't mean the pain doesn't matter. It means God promises to give you enough grace for each day. Not tomorrow's grace. Today's grace. And when you're weak, his power shows up in a special way.

Fourth, remember that this is temporary. Paul called his suffering light affliction, for the moment. It might not feel light. It might not feel momentary. But compared to eternity, it is. Romans eight eighteen says, for I consider that the sufferings of this present time are not worthy to be compared with the glory which will be revealed toward us. One day, the pain will end. Forever.

And fifth, look for God in the middle of it. Many people with chronic pain say that over time, they've found God in ways they never would have otherwise. Not because the pain is good, but because God meets us in it. He's especially close to people who are suffering.

There's a woman I mentioned before, Joni Eareckson Tada, who's lived as a quadriplegic for more than fifty years, and has also dealt with chronic pain and cancer. She's said that she'd rather be in a wheelchair knowing God than on her feet without him. And she's said that she's learned to see her pain as something that pushes her closer to Jesus, every single day.

I'm not saying you have to feel that way right now. That's a perspective she came to over many years. But I share it because it shows that faith can survive, and even grow, in the middle of pain that doesn't go away.

Okay, the third thing. Some practical encouragement.

The first one is, take care of yourself, and work with good doctors. Find doctors who listen and take your pain seriously. Explore different treatments. Physical therapy, medication, lifestyle changes, pain management specialists. Don't give up on finding things that help, even if they don't fix everything.

The second one is, pace yourself. On good days, it's tempting to do everything, and then pay for it for days afterward. Learn your limits. Rest before you're exhausted. Be gentle with yourself. Psalm one oh three says, he knows how we are made. He remembers that we are dust. God knows your limits, and he's not frustrated by them.

The third one is, find people who understand. Look for a support group for people with your condition, or chronic pain in general. Being with people who get it can make you feel so much less alone. And let your friends and family know what you need. A lot of times they want to help, but they don't know how.

The fourth one is, guard your mental health. Chronic pain and depression often go together. If you're feeling hopeless, or you've lost interest in things, or you're having dark thoughts, please talk to a doctor or a counselor. And if you're ever thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live.

The fifth one is, find small joys. Pain can make life feel really small. But look for things that still bring you joy. A good book. Music. Time with a pet. A beautiful view. A phone call with a friend. Gratitude for small things can be a lifeline.

And the sixth one is, remember your worth isn't in what you can do. Our culture often values people for their productivity. And if pain keeps you from doing the things you used to do, you might feel worthless. But your value to God has nothing to do with how much you can accomplish. You're his beloved child, whether you're running a marathon or lying in bed. And even from a bed, you can pray, and love, and encourage people. That matters.

I want to talk about a promise in Romans eight that I think is especially meaningful for people living with chronic pain. Paul wrote, in the same way, the Spirit also helps our weaknesses, for we don't know how to pray as we ought. But the Spirit himself makes intercession for us with groanings which can't be uttered.

Groanings which can't be uttered. Have you ever been in so much pain that you couldn't even form words to pray? You just lie there, and all you can do is groan. And maybe you feel guilty that you can't pray properly.

Paul says, that's okay. The Holy Spirit prays for you in those moments. When you don't have words, he takes your groans and turns them into prayers before the Father. Your wordless pain isn't wasted. It's heard.

And a little earlier in that same chapter, Paul says that the whole creation groans. He says, for we know that the whole creation groans and travails in pain together until now. And not only so, but ourselves also, who have the first fruits of the Spirit, even we ourselves groan within ourselves, waiting for adoption, the redemption of our body.

The redemption of our body. That's what we're waiting for. One day, God is going to redeem our bodies. Make them new. Free them from every disease, every injury, every ache. Paul compares it to labor pains, the pain a mother feels right before new life comes into the world. The groaning we feel now is real. But it's pointing toward something new being born.

There's also a story I love from the life of Jesus, about a man who'd been blind from birth. In John nine, Jesus's disciples saw him and asked, Rabbi, who sinned, this man or his parents, that he was born blind?

They assumed somebody must have done something wrong to deserve this. And people still do that, don't they? People with chronic illness sometimes hear things like, maybe you don't have enough faith, or, maybe there's sin in your life. And those words can be so painful.

But Jesus said, neither did this man sin, nor his parents, but that the works of God might be revealed in him.

Jesus completely rejected the idea that this man's suffering was a punishment. And then he healed him. And the man became a bold witness for Jesus, even when the religious leaders threatened him.

So if anyone has ever told you that your pain is your fault, or a sign of weak faith, I want you to hear Jesus say, that's not true. Your suffering isn't a punishment. And God can reveal his works in your life, even in the middle of pain. Sometimes through healing. Sometimes through the strength he gives you to keep going. And sometimes through the way your faith shines in the dark, encouraging everyone who knows you.

So here's what I'd like to leave you with. If you live with pain that doesn't go away, God sees you. Jesus knows what pain feels like, and he's touched by yours. Keep asking for healing, be honest with him, and trust that his grace is enough for today. This pain is temporary, even though it doesn't feel like it. And one day, it'll be gone forever.

And here's one small step for today. Write down Second Corinthians twelve nine. My grace is sufficient for you, for my power is made perfect in weakness. And every time the pain flares up today, read it, and ask God for today's grace.

Before you go, I'd love to pray for you.

Lord, you know my pain. You know how long I've carried it, and how tired I am. Thank you that you see every tear, and that Jesus understands suffering. I ask again for healing, Lord. And if the pain stays, give me grace that's sufficient for today. Show your power in my weakness. Give my doctors wisdom. Surround me with people who understand. Protect my heart from despair. And fill me with hope, knowing that one day, there will be no more pain. In Jesus' name, amen.

You're pressed, but not crushed. Struck down, but not destroyed. He's holding you, one day at a time.
"""),
        sermon("when_you_wonder_why_youre_here", "When You Wonder Why You're Here", "Purpose · Ephesians 2 · Jeremiah 1", SceneKind.MOUNTAIN, """
Today's sermon is taken from Ephesians, chapter two.

Turn with me. Ephesians chapter two, verse ten. For we are God's handiwork, created in Christ Jesus to do good works, which God prepared in advance for us to do.

Prepared in advance.

Now hold that. Because I want to put something next to it. Turn to Jeremiah chapter one. The first chapter. And look at what God says to Jeremiah. Verse five. Before I formed you in the womb I knew you. Before you were born I set you apart.

Before I formed you — I knew you.

Before you were born — I set you apart.

Can you see what God is saying? The plans for your life did not begin when you were born. They did not begin when you became a believer. They did not begin when you figured yourself out. Before the first cell of your body was formed — God already knew your name, your assignment, and your purpose.

You were not an accident looking for a reason. You were an assignment looking for the right moment.

Now I want to talk to the person today who is wondering what their life is for. Maybe you are at a crossroads. Maybe a chapter closed and you do not know what comes next. Maybe you have been doing the same thing for years and something inside you is saying — there has to be more to this.

Good. That feeling is not restlessness. That is a compass pointing somewhere. Because God did not put you here to exist — he put you here to do something specific that only you can do.

And the works in Ephesians two are not vague. They are described as good works which God prepared in advance — already written, already on the calendar. The question is not whether they exist. The question is whether you will walk into them.

But here is what I see people do. They spend so long asking the question — what is my purpose — that they never actually start moving. They are waiting for a burning bush, waiting for a voice from the sky, waiting for absolute certainty before they take a single step.

Moses did not get certainty before the bush. He turned aside to look at something unusual. That is all. He turned aside. And God spoke.

Jeremiah did not get certainty before his calling. He pushed back — verse six — Sovereign Lord, I do not know how to speak. I am too young. And God said, do not say you are too young. Because I am going with you. Because I will give you the words.

The calling came before the confidence. The assignment came before the ability. That is how God works. He does not wait until you are ready. He calls you, and then he builds you in the process of going.

So what do you have in your hands right now? What has God placed around you? What doors are sitting half-open in front of you? Because the path to purpose is almost never a dramatic revelation. It is usually the next faithful step in the direction that lines up with who God made you to be.

And Ephesians says these works were prepared in advance for you to do. For you. Not someone who is more qualified. Not someone with more experience, more confidence, more resources. For you. The way you are. Right now.

You are not waiting to become the person God can use. You are already that person. And the works are already waiting.

Pray with me.

Lord, I do not always understand why I am here. But you do. Before I was born you knew my name and you had a plan for my steps. I am asking you today — show me the next step. Not the whole road. Just the next step. And when I see it, give me the courage to take it. I am available. Use me. In Jesus' name, amen.

The next step is in front of you. Take it. The works are already waiting.


"""),
        sermon("coming_home_to_god", "Coming Home to God", "Returning · Luke 15 · Joel 2", SceneKind.DAWN, """
Today's sermon is taken from Luke, chapter fifteen.

Turn with me to Luke fifteen. And I want to read you one of the most remarkable stories Jesus ever told. Because this is not a parable about behavior. This is a parable about the heart of God.

A man has two sons. The younger one comes to the father and says — give me my share of the estate. Give it to me now. Before you die. I want it now.

Can you feel the weight of that request? In the culture of that day, what this son is saying is essentially — I wish you were dead. I want what I am going to get from you when you die, and I want it now, so I can leave.

And the father — gives it to him.

He gives him the inheritance. He lets him go. He does not chase him down. He does not send someone after him. He opens his hands and lets him walk out the door.

And the son goes. He goes to a distant country. And he wastes it. All of it. Wild living, the Bible says. All of it, gone.

And then a severe famine hits. And the son has nothing. He goes to work feeding pigs. He is so hungry he is looking at the food the pigs are eating and wishing he could eat it. And nobody gives him anything.

And the Bible says — verse seventeen — when he came to his senses. That is the moment. Right there. That is the turning point of this whole story. Not when he had money. Not when things were going well. But when he was sitting in the mud with the pigs, with nothing, with no one — that is when he came to his senses.

And what does he come to? He says — how many of my father's hired servants have food to spare, and here I am starving to death. I will set out and go back to my father.

He decides to go home.

Now here is the part I need you to hear. Verse twenty. So he got up and went to his father. But while he was still a long way off, his father saw him.

How did the father see him from a long way off? Because the father had been looking. Every day. Watching that road. Waiting for the shape of his son to appear on the horizon.

And then — his father ran. In the culture of that day, a man of dignity did not run. Running was for children and servants. But this father — the moment he saw his son, he ran.

And he threw his arms around him. He kissed him. And the son begins his rehearsed speech — father, I have sinned against heaven and against you. I am no longer worthy to be called your son. Make me like one of your hired servants.

But the father does not let him finish. He calls for the best robe. He calls for a ring for his finger. He calls for sandals for his feet. He calls for the fattened calf. He says — this son of mine was dead and is alive again. He was lost and is found.

Dead and alive. Lost and found.

Can you see it? This is not a story about a son making good. This is a story about a father who runs. This is a story about a God who does not wait at the door with his arms crossed and his conditions ready. He sees you while you are still a long way off. He runs. He throws his arms around you before you can finish the apology.

That is who God is toward you today.

And listen to what Joel says in chapter two. Return to me with all your heart. And your God — verse thirteen — your God is gracious and compassionate, slow to anger and abounding in love. And he relents from sending calamity.

Gracious. Compassionate. Slow to anger. Abounding in love. That is the God who is waiting for you to come home.

Maybe you walked away from God a long time ago. Maybe it was not dramatic — it was just drift. Slow and quiet. And now you are sitting somewhere in a distant country, and something is saying — you need to go back.

Go back. Get up and go. While you are still a long way off, he is already looking for you. He is already running.

There is a robe and a ring and a celebration with your name on it. Not because you have earned it. Because you are his, and you came home.

Pray with me.

Father, I have been in the far country. Some of it was running. Some of it was just drift. But I am coming back now. I know I am not worthy to be called your son, your daughter. But I am coming back. Meet me. Run to me. And let me hear you say — welcome home. In Jesus' name, amen.

Get up. Go home. He is already running toward you.


"""),
        sermon("peace_in_the_storm", "Peace in the Middle of the Storm", "Peace · John 14 · Isaiah 26", SceneKind.OCEAN, """
Today's sermon is taken from John, chapter fourteen.

Turn with me to John fourteen, verse twenty-seven. Jesus says this. Peace I leave with you. My peace I give you. I do not give to you as the world gives. Do not let your hearts be troubled and do not be afraid.

My peace. Not peace in general — my peace. The peace of Jesus himself. The peace of a man who could sleep in a boat during a storm. The peace of a man who stood before Pilate and was not undone by it. The peace of a man who, on the night he was betrayed, got down on his knees and washed his disciples' feet.

That is the peace he is offering you. Not the absence of storms — his presence in the middle of one.

Now let me take you somewhere in the Gospels that I want you to see very clearly. Matthew chapter eight. The disciples are in a boat on the Sea of Galilee with Jesus. And a furious storm comes up. The waves are breaking over the boat. The water is coming in. These are fishermen — men who have spent their lives on this sea — and they are terrified.

And Jesus is asleep.

He is asleep. In the back of the boat. On a cushion.

And they wake him up and say — Lord, save us! We are going to drown! And Jesus looks at them and says — why are you so afraid, you of little faith?

Why are you so afraid?

Now I do not want to rush past that question. Because he did not say — there is nothing to be afraid of. He did not say — the storm is not real. He said — why are you so afraid?

Because the question is not about the storm. The question is about who is in the boat.

And then he got up and rebuked the winds and the waves — and there was a great calm.

The disciples looked at each other and said — what kind of man is this? Even the winds and the waves obey him.

Can you see it? This whole time, the answer to the storm was already in the boat with them. They had panicked, they had scrambled, they had woken him up in fear — when the one who made the sea was sitting right there with them.

And look at Isaiah twenty-six, verse three. You will keep in perfect peace those whose minds are steadfast, because they trust in you.

Perfect peace. Not partial peace. Not occasional peace. Perfect peace — for those whose minds are steadfast. Fixed. Anchored. Set on him and not on the size of the waves.

The peace is not the calm. The peace is in knowing who is in the boat.

Now let me say something to the person in a storm right now. And I do not mean a little rain. I mean a real storm. Medical news that changed everything. A relationship that is falling apart. A financial situation that feels like water coming in. Something you did not see coming, something you did not choose.

The storm is real. I am not going to minimize it. The disciples' storm was real. The waves were real. The water in the boat was real.

But Jesus was also real. And he was in the boat the whole time.

You have not been left out there alone. The same Jesus who spoke to those waves and they obeyed him — that same Jesus is in your boat. And his peace is not waiting for the storm to end. His peace is available right now, in the middle of it.

John fourteen says — do not let your hearts be troubled. That is a command. Which means it is something you have a part in. You set your mind. You anchor your trust. You choose, in the middle of the noise and the fear, to look at who is in the boat instead of how big the waves are.

That is not denial. That is faith.

And what God says in Isaiah is true — perfect peace for the mind that is fixed on him. Not on the forecast. Not on what the doctors said. Not on what the numbers look like. On him.

Pray with me.

Lord, the storm is real and I am afraid. But I know you are in this boat with me. And I know you are not asleep — you see everything. I am choosing today to fix my mind on you, not on the waves. Speak to this storm, the way you spoke on that sea. And even if the storm does not stop today — give me your peace in the middle of it. The peace that the world cannot give and cannot take away. In Jesus' name, amen.

He is in your boat. Fix your mind on him, and let his peace guard your heart today.


"""),
        sermon("when_you_lose_everything", "When You Lose Everything", "Loss and trust · Job 1 · Habakkuk 3", SceneKind.OCEAN, """
Today's sermon is taken from the book of Job, chapter one.

Hey, friend. I want to talk with you today about the kind of loss that takes your breath away. Not a hard week. Not a setback. I mean the day the bottom falls out. The phone call. The diagnosis. The day the thing you built, or the person you loved, is just gone.

And I'm not going to hand you easy words today. I want to tell you a true story about a real man, and then I want to open the Bible with you and see how a person stands up after a day like that.

His name was Horatio Spafford. He lived in Chicago in the eighteen hundreds. He was a lawyer, and a successful one. He had a wife named Anna, and four daughters. He loved God, and he was generous with what he had. By any measure, his life was full.

Then, in eighteen seventy-one, the Great Chicago Fire burned through the city. Spafford had put a lot of his money into property along the lake, and the fire took most of it. Years of work, gone in a couple of days.

Two years later, the family planned a trip to Europe. They needed the rest. At the last minute, business kept Horatio in Chicago, so he sent Anna and the four girls ahead on a ship called the Ville du Havre. He planned to follow a few days later.

In the middle of the Atlantic, in the night, that ship was struck by another vessel. It sank in about twelve minutes.

All four of his daughters died. Annie. Maggie. Bessie. And little Tanetta.

Anna was pulled from the water, alive. When she finally reached land, she sent her husband a telegram. It had two words that have never been forgotten. Saved alone.

Stay with me for a second. Think about being that man, holding that piece of paper.

Spafford got on the next ship to go to his wife. And the story is told that when the ship passed near the place where his daughters had gone down, the captain called him to the deck and told him. He stood there for a while, looking at the water. Then he went back to his cabin, and he wrote the words of a hymn that people still sing in churches all over the world. It begins like this. When peace like a river attendeth my way, when sorrows like sea billows roll. Whatever my lot, thou hast taught me to say, it is well, it is well with my soul.

Now, I want to be careful here. Because some people hear that story and think, I could never do that. I'm not that strong. And I want to tell you, neither was he. He wasn't saying, I feel fine. He was not fine. He was saying something much deeper. So let's open the Bible and see what it was.

Job chapter one. Job was a good man. The Bible says he was blameless and upright, a man who feared God. And in a single day, he lost his livestock, his servants, and then all ten of his children. One messenger after another, each one walking in before the last one finished talking.

And look at what Job does. Verse twenty. Then Job arose, and tore his robe, and shaved his head, and fell down on the ground, and worshiped.

I want you to see both halves of that. He tore his robe. That's grief. That's a man coming apart. God did not edit that out of the Bible. And then he worshiped. Same man. Same moment. On the ground.

And he said, naked I came out of my mother's womb, and naked will I return there. The Lord gave, and the Lord has taken away. Blessed be the name of the Lord.

So here's the first thing I want you to hold on to today. Faith does not mean you don't grieve. Job tore his robe. Spafford wept. Jesus himself stood at a grave and cried. If you are heartbroken today, you have not failed at being a Christian. You're doing what godly people have always done. You're bringing a broken heart to the only one who can hold it.

Here's the second thing. There is a kind of peace that does not depend on how things turned out.

Listen to how Spafford put it. Whatever my lot. Not, when my lot is good. Whatever.

There's a prophet in the Old Testament named Habakkuk who said almost the same thing, thousands of years earlier. Turn to Habakkuk chapter three. He's looking at his whole country falling apart, and he writes this. For though the fig tree doesn't flourish, nor fruit be in the vines, the labor of the olive fails, the fields yield no food, the flocks are cut off from the fold, and there is no herd in the stalls. Yet I will rejoice in the Lord. I will be joyful in the God of my salvation.

Did you hear that little word? Yet.

No figs. No fruit. No food. No flocks. Yet.

That one word is the whole sermon. Everything I counted on is gone. Yet I will rejoice in the Lord. Not in my circumstances. In the Lord. Because he is the one thing in my life that a fire can't burn, and an ocean can't swallow.

That's what it is well with my soul means. It doesn't mean it is well with my bank account. It doesn't mean it is well with my family, or my health. Spafford's family was at the bottom of the sea. He meant, the deepest part of me is held. My soul belongs to somebody who is not going anywhere.

And did you ever notice the verse he wrote in the middle of that hymn? In the middle of all that grief, he started writing about the cross. My sin, not in part but the whole, is nailed to the cross, and I bear it no more. Why would a grieving father write about that? Because when everything else was stripped away, he found the one thing that could not be taken from him. He was forgiven. He was God's. And nothing that sank in that ocean could change it.

Now, the third thing. Loss is not the last chapter.

Job's story didn't end in chapter one. And Spafford's didn't end on that ship. He and Anna had more children. And years later, the two of them moved to Jerusalem, and they spent the rest of their lives there serving people. Feeding the hungry. Caring for the sick, and for children who had no one. People of every background. The work they began kept helping people for generations after they were gone.

I'm not telling you that to say, see, it all worked out. Those four girls were never replaced. You don't replace a child. I'm telling you because God took a man with every reason to shut the door on life, and he made his broken heart into a shelter for other people. He does that. He doesn't waste pain.

Paul says in Romans eight, I am persuaded that neither death, nor life, nor things present, nor things to come, nor height, nor depth, nor any other created thing, will be able to separate us from the love of God, which is in Christ Jesus our Lord.

Nor depth. Not even the depth of the Atlantic.

So what do you do today, if you're the one holding the telegram?

First, grieve honestly. Tell God exactly how much it hurts. He can take it.

Second, say the word yet. Even if it's a whisper. Even if you don't feel it. Lord, I've lost so much. Yet you are still my God.

And third, don't decide today how the story ends. You're in chapter one. He's still writing.

Pray with me.

Father, some of us have lost more than we thought we could survive. We're not going to pretend it doesn't hurt. But you are the one thing that cannot be taken from us. Hold the deepest part of us today. Teach us to say, whatever my lot, it is well with my soul. And take our broken hearts, and make something good grow there. In Jesus' name. Amen.

Whatever your lot is today, friend, your soul is held. Go in his peace.
"""),
        sermon("when_life_isnt_fair", "When Life Isn't Fair", "Disability and purpose · John 9 · 2 Corinthians 12", SceneKind.MEADOW, """
Today's sermon is taken from the Gospel of John, chapter nine.

Hey there. Can I ask you something? Is there a part of your life that just doesn't seem fair? Something you didn't choose and can't fix. Maybe it's your body. Maybe it's how you grew up, or something somebody did to you a long time ago that you've been living with ever since.

And maybe, if you're honest, you've asked God, why me?

I want to tell you about a real woman today, and then I want to show you a conversation Jesus had about that exact question.

Her name was Fanny Crosby. She was born in eighteen twenty, in a little village in New York. When she was about six weeks old, she got an infection in her eyes. The family doctor was away. So a man who claimed to be a doctor came, and he put hot poultices on that baby's eyes. And Fanny Crosby was blind for the rest of her life.

It gets harder. Before she turned one, her father died. Her mother had to go to work as a maid, and Fanny was mostly raised by her grandmother.

So picture that. A little girl. Blind because of somebody else's mistake. No father. No money. If anybody had a right to grow up bitter, it was her.

But her grandmother did something. She took that little girl outside, and she described the world to her. The colors of the sunset. The shape of the trees. The birds. And she read the Bible to her, over and over, until Fanny had huge parts of it memorized. Whole books of it.

And when Fanny was eight years old, she wrote a little poem. I'll give you the heart of it. She said, oh, what a happy soul I am, although I cannot see. I am resolved that in this world, contented I will be.

Eight years old.

Now let's open the Bible. John chapter nine. Jesus and his disciples are walking along, and they pass a man who has been blind from birth. And the disciples ask the question people have always asked. Rabbi, who sinned, this man or his parents, that he was born blind?

You hear what they're doing? They're looking for someone to blame. Something this bad has to be somebody's fault. Either he did something, or his parents did.

And maybe you've done that to yourself. What did I do to deserve this? Is God punishing me?

Look at how Jesus answers. Verse three. This man didn't sin, nor did his parents, but that the works of God might be revealed in him.

That's the first thing I want to give you today. Your hardship is not your punishment.

Jesus shuts that door. He doesn't say, here's whose fault it was. He changes the question. The disciples are asking, who caused this? And Jesus says, watch what God is going to do with this.

Now, I need to be honest with you. In John nine, Jesus heals that man. He makes mud, he puts it on his eyes, he tells him to go wash, and the man comes back seeing. That's a wonderful story.

But Fanny Crosby was never healed. She prayed. People prayed for her. And she stayed blind for ninety-four years.

So what do we do with that? Did the works of God not show up in her?

Turn with me to second Corinthians, chapter twelve. The apostle Paul had something he called a thorn in the flesh. We don't know exactly what it was. But it hurt, and it didn't go away. And he says, concerning this thing, I begged the Lord three times that it might depart from me. He has said to me, my grace is sufficient for you, for my power is made perfect in weakness.

That's the second thing. Sometimes God takes the thorn out. And sometimes he pours his power in right where the thorn is.

Both of those are God working. One isn't a yes and the other a no. One is a healing, and the other is a strength that people can't explain.

Here's what happened with Fanny. She went to a school for the blind in New York City, and later she taught there. She began writing poems, and then hymns. And she did not stop. In her lifetime she wrote more than eight thousand hymns. Eight thousand. She wrote so many that publishers asked her to use other names, so their hymnbooks wouldn't look like they were all written by one woman.

If you've ever been in a church and sung Blessed Assurance, Jesus is mine, that was her. To God Be the Glory. Pass Me Not, O Gentle Savior. Those came out of the mind of a blind woman, who would compose the whole hymn in her head and then say it out loud for someone else to write down.

And she didn't just write. For years she spent her days at rescue missions in the poorest parts of New York City, sitting with men who were homeless and drinking themselves to death, talking to them one at a time about the love of God.

Now listen to this, because this is the part I can't get over. A minister once said to her, it's a great pity that God, who gave you so many gifts, did not give you sight. And she answered him right away. She said, if I could have made one request at my birth, it would have been that I was born blind. He asked her why. And she said, because when I get to heaven, the first face that will ever gladden my sight will be that of my Savior.

Friend, that is not a woman pretending. That is somebody who looked at the hardest fact of her life for so long, in the presence of God, that she found a gift inside it.

She even said she didn't hold a grudge against the man who took her sight. She said that if she could meet him, she would thank him. Because she believed God had used even that.

Which brings me to the third thing. What's unfair in your life does not get to decide what your life is for.

It's real. I'm not going to tell you it isn't. It may have cost you things you'll never get back. But it is not the author of your story. God is.

Paul goes on in that same passage. He says, most gladly therefore I will rather glory in my weaknesses, that the power of Christ may rest on me. For when I am weak, then am I strong.

When I am weak, then am I strong. That only makes sense if somebody else's strength is involved.

So here's what I'd ask you to do this week.

First, stop asking whose fault it is. If you've been carrying around the idea that God is punishing you, set that down today. Jesus said, neither this man nor his parents.

Second, change the question. Instead of, why did this happen to me? try asking, Lord, what do you want to show through me, right here, just as I am?

And third, use what you have. Fanny Crosby couldn't see. But she could remember, and she could speak, and she could love people. So she did those things, with everything she had, for ninety-four years. What do you have? Start there.

Pray with me.

Lord, there are things in our lives that aren't fair, and we've been tired and angry about them. You know every one. We ask you, if you're willing, take them away. And if you don't, then let your power rest right on the weak place. Let your works show in us. Give us eyes to see what you're doing, even here. In Jesus' name. Amen.

His grace is enough for you today. Go and let him show his strength in you.
"""),
        sermon("when_doing_right_takes_years", "When Doing Right Takes Years", "Perseverance · Galatians 6 · Luke 18", SceneKind.MOUNTAIN, """
Today's sermon is taken from Paul's letter to the Galatians, chapter six.

Hey, friend. I want to talk to the tired ones today. Not tired from doing wrong. Tired from doing right.

You've been praying for that person for years. You've been showing up, being faithful, doing the honest thing, raising that child, serving in that place, fighting for something good. And nothing seems to change. And a quiet voice has started to say, what's the point?

Listen to Galatians six, verse nine. Let's not be weary in doing good, for we will reap in due season, if we don't give up.

Now, Paul wouldn't have written that if doing good never wore anybody out. He knew it does. So today I want to tell you about a real man who had every reason to give up, and didn't. And I want you to see what kept him going.

His name was William Wilberforce. He was born in England in seventeen fifty-nine, into a wealthy family. He was small, and he was often sick. But he was brilliant and funny, and everybody liked him. He was elected to Parliament when he was just twenty-one years old.

A few years later, something happened to him. He started reading the Bible seriously, and he gave his life to Christ. And it turned him upside down. He actually thought he should leave politics altogether. He thought, how can I serve God in a place like that?

So he went, quietly, to see an old preacher in London. A man named John Newton. Newton had once been the captain of a slave ship. And then God had gotten hold of him, and he had become a pastor, and he wrote the hymn Amazing Grace. Wilberforce asked him, should I leave Parliament? And Newton told him, no. Stay. He said he believed God had raised him up for the good of the nation.

So Wilberforce stayed. And not long after, he wrote in his journal that God Almighty had set before him two great objects. One of them was ending the slave trade.

Now you need to understand what he was up against. In those days, British ships carried tens of thousands of African men, women and children across the ocean every year, in chains. And it made a great deal of money. Powerful people depended on it. Almost nobody in power wanted it to end.

In seventeen eighty-nine, Wilberforce stood up in Parliament and spoke for more than three hours about what was happening on those ships. And when it finally came to a vote, in seventeen ninety-one, he lost. Badly.

So he brought it back the next year. And he lost. And the next year. And he lost.

Year after year. People mocked him. His life was threatened. His health broke down, more than once. One year, the bill failed by just a handful of votes, and some of the men who'd promised to support him weren't even in the room.

Let me stop the story there for a minute, and open Luke chapter eighteen.

Jesus tells a story about a widow. In her town there's a judge who doesn't fear God and doesn't care about people. And this widow keeps coming to him, saying, give me justice. He ignores her. She comes back. He ignores her. She comes back. And finally the judge says, because this widow bothers me, I will give her justice, or else she will wear me out by her continual coming.

And Luke tells us exactly why Jesus told that story. Verse one. He spoke a parable to them that they must always pray, and not give up.

So here's the first thing I want you to hear today. God expects the road to be long. He told us ahead of time.

Jesus didn't say, if you're really in my will, things will happen fast. He told a story about a woman who had to keep coming back. If it's taking a long time, that doesn't mean you're doing it wrong. It may mean you're right in the middle of the story Jesus told.

Here's the second thing. You were never meant to carry it alone.

Wilberforce didn't do this by himself. He had a group of friends who lived near each other, prayed together, and worked together, year after year. There were former slaves like Olaudah Equiano, who wrote down what he'd lived through so the country couldn't look away. There were men like Thomas Clarkson, who rode thousands of miles collecting evidence. And there were ordinary people. Hundreds of thousands of them signed petitions. Many families stopped buying sugar, because it was grown by enslaved people.

And then there was a letter. In seventeen ninety-one, an old man named John Wesley was dying. He was eighty-seven. And one of the very last letters he ever wrote was to Wilberforce. He told him that unless God had raised him up for this very thing, he would be worn out by the opposition of men and devils. But, he said, if God is for you, who can be against you? And then he wrote, go on, in the name of God and in the power of his might.

Go on. Sometimes that's all the word you need. And sometimes you're the one who needs to write that letter to somebody else.

Ecclesiastes says, two are better than one. For if they fall, the one will lift up his fellow. But woe to him who is alone when he falls.

If you're worn out today, let me ask you gently. Who knows? Who's carrying it with you?

Now let me finish the story.

In eighteen hundred and seven, after about twenty years, Parliament finally voted to abolish the slave trade. And the vote wasn't even close. As the speeches went on, the members rose to their feet and cheered him. And Wilberforce sat in his seat with his head in his hands, and he wept.

But slavery itself was still legal. So he kept going. For another twenty-six years. Until he was too old and too sick to stay in Parliament, and younger people had to take it up.

And in July of eighteen thirty-three, as he lay dying, word was brought to him that the bill to end slavery across the British Empire was certain to pass. He said, thank God that I should have lived to witness this day.

Three days later, he died.

Now, here's the third thing, and it might be the most important. The harvest belongs to God, and so does the timing.

Look at the verse again. We will reap in due season. Not in my season. In due season. The right time. And God is the one who decides when that is.

Wilberforce gave nearly fifty years. He heard the news with three days to spare. And think about this. There are people who worked right beside him who died before they ever saw it. Were their lives wasted? No. Hebrews eleven talks about people like that. It says, these all died in faith, not having received the promises, but having seen them and embraced them from afar.

Your job and mine is not the harvest. Our job is the sowing. Paul says in first Corinthians fifteen, be steadfast, immovable, always abounding in the Lord's work, because you know that your labor is not in vain in the Lord.

Not in vain. Even when you can't see it. Even if you never see it on this side.

So here's what I want to leave with you.

One. Expect it to be long, and don't read the delay as God's absence.

Two. Don't do it alone. Tell somebody. Let them hold up your arms.

Three. Do today's part. You can't do twenty years today. You can do today.

Pray with me.

Lord, some of us are so tired of doing good. We've prayed, and worked, and waited, and we can't see what difference it's making. Give us strength for one more day. Send us people to walk beside us. And help us trust you with the harvest, and with the timing. Don't let us give up. In Jesus' name. Amen.

Go on, friend. In the name of God, and in the power of his might.
"""),
        sermon("when_obedience_costs_you", "When Obedience Costs You", "Conviction · Daniel 3 · 1 Samuel 2", SceneKind.DAY, """
Today's sermon is taken from the book of Daniel, chapter three.

Hey, friend. Have you ever been in a spot where doing what you believed God wanted was going to cost you something? A job. A friendship. A chance you worked years for. Where everybody around you was saying, come on, it's not that big a deal. Just this once.

That's what I want to talk about today. And I want to start with a true story about a runner.

His name was Eric Liddell. He was from Scotland, born to missionary parents in China. And he was fast. One of the fastest men in the world. In nineteen twenty-four, he was chosen to run for Great Britain at the Olympic Games in Paris. His best race was the one hundred meters. A lot of people thought he would win the gold medal.

Then the schedule came out. And the first heats for the one hundred meters were on a Sunday.

Now, Eric Liddell believed, deep down, that Sunday was the Lord's day. A day set apart for worship and rest. That was his conviction before God. So he said, quietly and plainly, I won't run on Sunday.

You can imagine what happened. People were stunned. Some newspapers called him a traitor to his country. Important men leaned on him to change his mind. This was the Olympics. He had trained for years. And it was one race.

He didn't argue. He didn't make speeches. He just didn't run. On the Sunday those heats were held, Eric Liddell was in a church in Paris.

Now let's open the Bible. Daniel chapter three.

King Nebuchadnezzar has built a gold statue, ninety feet tall. And the order goes out. When the music plays, everyone bows down. Whoever doesn't bow will be thrown into a burning fiery furnace.

The music plays. Thousands of people hit the ground. And three young men are still standing. Shadrach, Meshach, and Abednego.

The king is furious. But he gives them one more chance. He says, bow now, and all is well. But if you don't worship, you will be thrown the same hour into the furnace. And who is that god who will deliver you out of my hands?

And listen to their answer. This is one of the greatest statements of faith in the whole Bible. They said, our God whom we serve is able to deliver us from the burning fiery furnace, and he will deliver us out of your hand, O king. But if not, let it be known to you, O king, that we will not serve your gods or worship the golden image which you have set up.

But if not.

Did you catch that? They believed God could save them. They said so. But their obedience didn't depend on it. They were saying, God is able. And even if he doesn't, we're still not bowing.

That's the first thing I want to give you today. Real obedience doesn't wait for a guarantee.

It's one thing to obey God when you can see how it's going to work out. It's another thing to obey when all you can see is the furnace. They had no promise they'd live through it. Eric Liddell had no promise of a medal. All they had was, this is right, and God is God.

Now back to Paris.

Because he wouldn't run his best race, Liddell entered a different one. The four hundred meters. That's a completely different kind of race. It's four times as far. He wasn't the favorite. He wasn't expected to win.

The story is told that on the morning of the final, a man pressed a folded note into his hand. And written on it were words from first Samuel chapter two. Those who honor me, I will honor.

The gun went off. And Eric Liddell ran that whole lap like it was a sprint, with his head thrown back, the way he always ran. People thought he'd burn out before the end. He didn't. He won the gold medal. And he set a new world record doing it.

Now, I love that part of the story. But I have to be careful with you, because that's not where it ends. And if I stopped there, I'd be telling you something the Bible doesn't teach. I'd be telling you, obey God and you'll get the gold medal. And that's not always how it goes.

Here's what happened next. The very next year, at the height of his fame, Eric Liddell left it all. He got on a ship and went to China as a missionary, the same as his parents. He taught school. He served in poor villages. Somebody asked him if he regretted leaving the fame behind. He said it was natural to think about all that sometimes, but he was glad to be doing the work he was doing. He said, a fellow's life counts for far more at this than the other.

Then came the war. Japan invaded China. It got dangerous, and Liddell sent his pregnant wife and their two little girls away to Canada, to safety. He stayed, to keep serving. He never met his third daughter.

In nineteen forty-three, he was put into an internment camp, with about eighteen hundred other people, crowded together behind walls. And the people who survived that camp talked about him for the rest of their lives. They said he carried coal for the old people. He taught science to the children. He organized games so the teenagers would have something to hope for. He got up early every morning, by the light of a little lamp, to pray and read his Bible. They called him Uncle Eric.

And in February of nineteen forty-five, just a few months before the camp was set free, Eric Liddell died there, of a brain tumor. He was forty-three years old.

So what do we do with that? He honored God. Where was the honor?

Go back to the furnace. The three young men did get thrown in. Do you remember? God didn't keep them out of the fire. But the king looked in, and he jumped to his feet, and he said, didn't we throw three men, bound, into the middle of the fire? Look, I see four men, loose, walking in the middle of the fire, and they are unharmed. And the fourth looks like a son of the gods.

That's the second thing. God doesn't always keep you out of the fire. But he never leaves you alone in it.

They met him in the furnace. Not before it. In it. And I think the people in that camp in China would tell you they saw a fourth man walking around in there, too. They saw him in the way Eric Liddell lived.

And here's the third thing. The honor God gives is bigger than a medal.

Jesus said, whoever desires to save his life will lose it, and whoever will lose his life for my sake will find it. Liddell could have stayed home and been a hero. Instead, he poured out his life in a place where nobody was keeping score. And here we are, a hundred years after that race, still talking about him. Not really because he was fast. Because he was faithful.

That's how God honors people. Sometimes with a gold medal. And always, always with himself.

So let me ask you. What's your Sunday? What's the place where you already know what's right, and it's going to cost you?

I'm not telling you it'll be easy. I'm telling you the three things those young men knew. Our God is able. Even if he doesn't, we won't bow. And whatever happens, we won't be in there alone.

Pray with me.

Lord, give us that kind of faith. The kind that says, but if not. We want to honor you when it's easy and when it's costly. When we're standing at the edge of the fire, remind us that you're already in it, waiting for us. And let our lives count for something that lasts longer than a medal. In Jesus' name. Amen.

Honor him today, friend. He will not leave you alone in the fire.
"""),
        sermon("when_god_sends_you_back", "When God Sends You Back for Others", "Freedom and service · Exodus 3 · Galatians 5", SceneKind.NIGHT, """
Today's sermon is taken from the book of Exodus, chapter three.

Hey, friend. I want to talk with you today about what you do after God brings you through something. After you get free. After you get well. After the worst is finally behind you.

Because there's a question waiting on the other side of every rescue. And the question is, what about the ones who are still back there?

Let me tell you about a real woman, and then we'll open Exodus together.

She was born around eighteen twenty-two, in Maryland. She was born into slavery. The name her parents gave her was Araminta Ross. We know her as Harriet Tubman.

When she was just a little girl, five or six years old, she was hired out to work in other people's houses. She was beaten. She carried the scars on her neck for the rest of her life.

When she was a teenager, she was in a store when an overseer went after a man who was trying to get away. He picked up a heavy iron weight and threw it. It missed the man, and it hit Harriet in the head. It nearly killed her. For the rest of her life, she had terrible headaches, and she would suddenly fall asleep with no warning, sometimes right in the middle of a sentence.

Now here's something you should know about her. She never learned to read. But she knew the Bible, because she'd heard it and held on to it. And she prayed about everything. She talked to God, she said, like a man talks with his friend.

In eighteen forty-nine, she found out she was about to be sold, away from her family, farther south. So one night, she ran. She walked close to a hundred miles, mostly at night, following the North Star, helped by people along the way who risked themselves to hide her.

And she made it. She crossed the line into Pennsylvania, into freedom. And she said later that she looked at her hands to see if she was the same person. She said there was such a glory over everything. The sun came like gold through the trees, and she felt like she was in heaven.

She was free.

Now. Let's open the Bible. Exodus chapter three.

Moses is out in the wilderness, keeping sheep. He's been out there forty years. He got away from Egypt a long time ago. He has a wife, a family, a quiet life. He's out.

And one day he sees a bush that's on fire, and it's not burning up. And God speaks to him out of that bush. Listen to what God says. I have surely seen the affliction of my people who are in Egypt, and have heard their cry because of their taskmasters, for I know their sorrows. I have come down to deliver them.

Hold on to those words. I have seen. I have heard. I know. I have come down.

That's the first thing I want to give you today. God sees the ones who are still in chains.

Whatever's holding them. Addiction. Abuse. Poverty. Despair. Loneliness. God says, I have seen it. I have heard them crying. I know their sorrows. He is not far off. He is not looking the other way.

But keep reading. Because right after God says, I have come down to deliver them, he says this. Verse ten. Come now therefore, and I will send you.

Wait a minute. I've come down to deliver them. So I'm sending you.

That's the second thing. When God sets out to rescue people, he sends a person. And very often, he sends somebody who knows the way out.

Moses knew Egypt. He grew up there. That wasn't an accident.

So back to Harriet. She's free. She's safe in Philadelphia. She's got a job. She could have stayed right there for the rest of her life, and nobody would have blamed her.

But she said that when she got to freedom, she was a stranger in a strange land. Her family was still back in Maryland. And she said she made up her mind that if she was free, they should be free too.

So she went back.

Think about that. There was a law that said people who had escaped could be seized and dragged back. There were men hunting for her. She had a head injury that could put her to sleep on the road at any moment. And she went back.

And then she went back again. And again. About thirteen times, over ten years. She brought out her brothers. She brought out her elderly parents. She brought out about seventy people with her own hands, and she gave directions that helped many more find their own way.

She traveled in winter, when the nights were long. She would leave on a Saturday night, because the notices couldn't be printed until Monday. She used songs as signals. And she said, later in her life, I never ran my train off the track, and I never lost a passenger.

And do you know what people called her? They called her Moses.

Now, how did she do it? She would tell you herself. She said, it wasn't me, it was the Lord. She said, I always told him, I trust to you. I don't know where to go or what to do, but I expect you to lead me. And he always did.

That sounds a lot like Exodus three. Because when God said, I'm sending you, Moses did what we all do. He said, who am I, that I should go? And God didn't answer by telling Moses how gifted he was. He just said, certainly I will be with you.

That's the whole answer. Who am I? I will be with you.

Here's the third thing, and I'm going to say it gently. Your freedom isn't only for you.

Paul writes in Galatians five, for you, brothers, were called for freedom. Only don't use your freedom for gain to the flesh, but through love be servants to one another.

Called for freedom. And then, through love, serve.

And in second Corinthians, he says God comforts us in all our affliction, that we may be able to comfort those who are in any affliction, through the comfort with which we ourselves are comforted by God.

You see it? What God did for you becomes what you carry to somebody else.

So let me ask you. What has God brought you out of?

Maybe it was drinking. Maybe it was a marriage that nearly destroyed you. Maybe it was debt, or depression, or grief that almost took you under. Maybe it was a life without him at all.

There's somebody still back there. And you know the road. You know what the nights are like. You know what to say, and what not to say. That's not nothing. That may be exactly why you were brought through.

Now, I'm not telling you to go and do something reckless. Harriet Tubman was wise. She planned. She had people working with her. And if you're only barely out yourself, your first job is to get strong. Go with others. Go with prayer.

But don't forget them.

This week, pick one person. Just one. Somebody who's where you used to be. Call them. Sit with them. Tell them how you got out. Tell them who got you out.

Pray with me.

Lord, thank you for everything you've brought us through. We remember what it was like, and we know it was you. Now show us who's still back there. Give us courage to go back for them, and wisdom to do it well. And when we say, who am I? let us hear you say, I will be with you. In Jesus' name. Amen.

You know the way out, friend. Go and bring somebody with you.
"""),
        sermon("when_god_doesnt_explain", "When God Doesn't Explain", "Trusting without answers · Isaiah 55 · Proverbs 3", SceneKind.FOREST, """
Today's sermon is taken from the book of Isaiah, chapter fifty-five.

Hey, friend. I want to talk with you today about the question that doesn't get answered.

You did what you believed God asked you to do. You prayed. You stepped out. And it ended in a way that makes no sense. And you've gone back over it a hundred times, and you still can't find the reason. And heaven has been quiet about it.

I'm not going to pretend I have the reason. But I want to tell you about a real woman who lived inside that question, and what she found there.

Her name was Elisabeth Elliot. In the nineteen fifties, she and her husband, Jim, were young missionaries in the country of Ecuador. They'd been married a little more than two years. They had a baby girl named Valerie, ten months old.

Jim and four of his friends had a burden for a people who lived deep in the rain forest, a tribe that had no contact with the outside world and was known for killing anyone who came near. Those five young men believed God wanted those people to hear about his love. They prayed about it for a long time. They spent months dropping gifts from a small airplane to show they came in peace. And finally they landed on a strip of sand by a river, and they set up camp, and they waited.

Their wives waited too, back at the mission station, by the radio. And one afternoon in January of nineteen fifty-six, the radio call that was supposed to come, didn't come.

A few days later, the searchers found them. All five men had been killed with spears, there by the river.

Elisabeth Elliot was twenty-nine years old. She was a widow, with a baby, in a foreign country.

Now think about the questions. They prayed. They believed God was leading them. They went in his name. Why didn't God protect them? What was it for?

Let's open the Bible. Isaiah fifty-five, verses eight and nine. God is speaking. For my thoughts are not your thoughts, and your ways are not my ways, says the Lord. For as the heavens are higher than the earth, so are my ways higher than your ways, and my thoughts than your thoughts.

Here's the first thing I want you to hear today. God is not obligated to explain himself, and that's not because he doesn't care.

That's a hard word. But it's an honest one. There's a whole book of the Bible about a man who asked God why. Job asked for chapter after chapter. And when God finally spoke, he never told Job the reason. Not one word about it. He showed Job who he was. And somehow, that was what Job needed.

Elisabeth Elliot said something like that later in her life. She said that God had never explained to her why Jim died. And she said she came to see that she didn't need an explanation as much as she needed him. And that's what faith is. It isn't having the answers. It's trusting the one who does.

Now turn to Proverbs chapter three, verses five and six. You may know these by heart. Trust in the Lord with all your heart, and don't lean on your own understanding. In all your ways acknowledge him, and he will make your paths straight.

Don't lean on your own understanding. You know what that tells me? It tells me there are going to be times when my understanding runs out. When I get to the end of what I can figure out, and there's still road in front of me.

And God doesn't say, in that moment, try harder to understand. He says, lean on me instead.

That's the second thing. When you can't understand, you can still obey.

Somebody asked Elisabeth how she got through those first days. And she talked about an old saying she held on to. Do the next thing. That's all. She had a baby who needed to be fed. So she fed the baby. There was work at the mission. So she did the work. She couldn't see a year ahead. She could see the next thing. So she did it, and then the one after that.

Friend, if you're in a fog right now, I want to give you that. You don't have to figure out your whole life today. You don't have to solve why. What is the next thing God has put in front of you? Do that.

And then came the part of the story that nobody would've written.

Elisabeth stayed in Ecuador. And through a woman from that very tribe, who had come out of the forest, she began to learn their language. And then, less than three years after her husband was killed, she was invited to come and live with them.

And she went.

She walked into that forest with her little girl, who was three years old by then, and with Rachel Saint, the sister of one of the other men who'd been killed. And they lived there, among the people who had speared Jim. They slept in a house with no walls. They ate what the people ate. And they told them about a God who gave his own Son, and whose Son forgave the men who killed him.

And many of those people believed. Some of the very men who'd taken part in the killing became followers of Jesus. Years later, two of the children of the men who died were baptized in that same river, and the men who baptized them were men who had been on that beach with spears.

Now. Does that explain it? Does that make it worth five lives?

I don't think Elisabeth Elliot would have said yes. She was too honest for that. She didn't believe you could add up a column of good things and make a husband's death come out even. She said the reasons were God's, and she would leave them with him.

But here's the third thing she'd tell you, and I'll tell you too. You may not know why. But you can know who.

You can know what he's like. And the place we find that out is the cross.

Think about it. On that Friday, nobody standing at the cross understood what God was doing. The disciples thought it was the end of everything. The best man who ever lived, killed, and heaven silent. If there was ever a day that made no sense, that was it.

And it turned out to be the day God was saving the world.

So when I can't understand what God is doing in my life, I go back there. Romans eight says, he who didn't spare his own Son, but delivered him up for us all, how would he not also with him freely give us all things? If he did that for me, then I can trust him with the thing I don't understand. I don't have the reason. But I know the heart behind it.

Jim Elliot wrote something in his journal years before he died, when he was just a college student. He wrote, he is no fool who gives what he cannot keep, to gain that which he cannot lose.

So here's what I'd leave with you.

First, bring him your why. Ask it out loud. He's not offended.

Second, when no answer comes, do the next thing.

And third, when you can't trace his hand, look at the cross, and trust his heart.

Pray with me.

Lord, there are things we don't understand, and you haven't explained them. We've been hurt and confused. We bring you our why today. And we ask, not so much for answers, but for you. Help us do the next thing. Help us trust your heart when we can't see your hand. And one day, when we see you face to face, we believe it will be enough. In Jesus' name. Amen.

You don't have to understand to be held, friend. Do the next thing, and trust him.
"""),
        sermon("when_the_past_wont_let_you_sleep", "When the Past Won't Let You Sleep", "Trauma and forgiveness · Romans 12 · Colossians 3", SceneKind.NIGHT, """
Today's sermon is taken from Paul's letter to the Romans, chapter twelve.

Hey, friend. I want to talk with you today about the thing that comes back at night.

Maybe it's something that was done to you. A long time ago, or not so long. And during the day you manage. You work, you talk, you get through. But at night, it's there again. The face. The voice. The room. And you wake up with your heart pounding, angry all over again.

I'm going to tell you a true story today. I'm not going to use the man's name, but every part of it happened.

He was a runner. As a young man he was fast enough to run in the Olympic Games. Then the Second World War came, and he joined the Air Corps. And one day in nineteen forty-three, his plane went down in the Pacific Ocean.

He and two other men climbed onto a little rubber raft. No food to speak of. Almost no water. Sharks circling underneath them. They drifted for forty-seven days. One of the men died out there. And somewhere in those weeks, this man, who was not a praying man, looked up at the sky and made God a promise. He said, if you get me through this, I will serve you for the rest of my life.

They were finally picked up. But it was the enemy who found them. And he spent the next two years and more in prison camps.

In those camps there was one guard who singled him out. I won't describe what that man did. I'll just say that he beat him, day after day, and seemed to take pleasure in it. And the prisoner made up his mind that he would not break. And he didn't.

Then the war ended, and he came home. There were parades. He got married. He should have been free.

But every single night, that guard came back. In his dreams. Every night, he was back in the camp. And he started drinking to make it stop. He drank more and more. He got into fights. He lost money. And he began to plan, seriously, to go back across the ocean, find that guard, and kill him. He thought that was the only thing that would ever give him peace.

One night he dreamed he had his hands around that guard's throat. And he woke up, and his hands were around the throat of his own wife.

She decided to leave him. And you can understand why.

Let me stop there and open the Bible, because I want you to see something.

Romans twelve, verse seventeen. Repay no one evil for evil. And verse nineteen. Don't seek revenge yourselves, beloved, but give place to God's wrath. For it is written, vengeance belongs to me. I will repay, says the Lord.

Now, I used to read that as God taking something away from me. As if God were saying, you don't get to be angry. That's not what it says. Look closely.

It doesn't say what happened to you didn't matter. It doesn't say there's no justice. It says the justice is God's to carry out. Vengeance belongs to me.

That's the first thing I want to give you today. God is not asking you to say it was okay. He's asking you to hand him the case.

There's a real difference. Forgiving someone isn't saying, it wasn't that bad. It was that bad. Forgiving is saying, I'm not going to be the judge and the jailer anymore. I'm giving this to the one who sees everything, and who judges rightly.

And here's why that matters so much. Look at what revenge was doing to that man. He was home. The camp was thousands of miles away. The guard had no power over him at all. And yet that guard was in his house every night. He was in his marriage. He was in the bottle. The man who had refused to break in the camp was being broken in his own bedroom, years later, by a memory.

That's the second thing. Hatred keeps you in the prison after the gates are open.

The person who hurt you may not think about you at all. And you're still serving the sentence.

Now back to the story. Around that time, a young preacher came to his city and set up a big tent. And his wife went. And she came home and told him two things. She said, I've given my life to Christ. And she said, I'm not going to divorce you. And then she asked him to come with her.

He didn't want to go. She kept asking. Finally he went, just to quiet her down. And when the preacher began to talk about sin, and about needing God, he got angry. He stood up, and he walked out.

She asked him to go back one more time. And he did. And that second night, he got up to walk out again. He was halfway to the exit.

And he remembered the raft.

He remembered lying on that raft, dying of thirst, and saying, God, if you get me through this, I'll serve you. And he realized God had kept his side. He'd brought him through the ocean. Through the camps. Home. And he had never once kept his.

He turned around. He walked to the front of that tent. And he got on his knees.

He told people for the rest of his life what happened next. He said that when he got up off his knees, he knew he was done drinking. And he said he knew something else. He knew he had forgiven his guards. Every one of them. Including the one.

He went home that night, and he poured every bottle down the drain.

And that night, for the first time in years, the guard didn't come. He slept. And he said that the nightmare never came back. Not once, for the rest of his life. And he lived to be a very old man.

Now turn to Colossians, chapter three, verse thirteen. Bearing with one another, and forgiving each other, if any man has a complaint against any. Even as Christ forgave you, so you also do.

Even as Christ forgave you. That's the order. It doesn't start with you forgiving. It starts with you being forgiven.

And that's the third thing. The power to forgive comes from being forgiven.

That man didn't forgive his guard by gritting his teeth. He'd tried gritting his teeth for years. It came when he knelt down and received mercy himself. When you finally see how much you've been forgiven, something in your grip lets go.

And listen to how the story ends. About a year later, he got on a plane and flew back to that country. He went to a prison where many of his old guards were now being held. And when they were brought out, he recognized them. And he walked toward them. And he put his arms around them. They couldn't understand it. And he told them about the Christ who had forgiven him.

The one guard, the worst one, was not there. Years later, the man tried again to meet him, and that guard refused. So he never got to say it to his face. But he'd already said it to God. And that was the part that set him free.

I want you to hear that. He never got an apology. He never got that meeting. And he was free anyway. Your freedom does not depend on the other person.

So let me ask you gently. Who comes back at night?

Now, I need to say something carefully. If you've been through real trauma, forgiveness is not a switch. For most people it's a road, and it's good and right to have help on it. A counselor. A doctor. A pastor. Getting help is not a lack of faith. And forgiving someone does not mean going back to a person who is still dangerous. You can forgive and still stay safe.

But you can start today. Just by saying to God, I can't carry this anymore. It's yours. You be the judge.

Pray with me.

Lord, you know what was done to us. You saw it. You know the faces that come back at night. We've carried this as long as we can. Today we hand you the case. You are the judge, and you judge rightly. Forgive us our own sins, and let that mercy loosen our grip. Give us sleep. Give us our lives back. In Jesus' name. Amen.

The gates are open, friend. You don't have to stay in there anymore.
"""),
        sermon("when_hatred_feels_justified", "When Hatred Feels Justified", "Loving your enemies · Matthew 5 · Luke 23", SceneKind.DAWN, """
Today's sermon is taken from the Gospel of Matthew, chapter five.

Hey, friend. I'm going to read you something Jesus said, and I want to be honest that it's one of the hardest things he ever said.

Matthew five, verse forty-three. You have heard that it was said, you shall love your neighbor and hate your enemy. But I tell you, love your enemies, bless those who curse you, do good to those who hate you, and pray for those who mistreat you and persecute you.

Love your enemies. Pray for those who persecute you.

Now, it's easy to nod at that when your enemy is somebody who cut you off in traffic. But what about when somebody has done you real, terrible harm? What about when hating them isn't petty at all? When it feels like the only reasonable response?

I want to tell you a true story. I'm not going to give the woman's name. But this happened, and she has told it herself many times.

In nineteen ninety-four, she was a university student, twenty-two years old, in the country of Rwanda, in Africa. She had come home for the Easter holiday to be with her parents and her brothers. They were a close family, and a praying family.

While she was home, the president's plane was shot down, and the country exploded. One group of people turned on another. Neighbors on neighbors. People who'd grown up together. In about a hundred days, something like eight hundred thousand people were killed, most of them with machetes.

Her family was in the group being hunted. And her father looked at her and said, you have to go. He put a set of prayer beads in her hand. And he sent her running to the house of a local pastor, a man from the other group, but a decent man.

That pastor hid her in a tiny bathroom. About three feet by four feet. And he hid seven other women in there with her. Eight women, in a space not much bigger than a closet. They couldn't talk. They couldn't flush the toilet unless someone else in the house flushed at the same time. They took turns standing and sitting.

They were in that bathroom for three months.

And the killers came to that house. More than once. They searched it room by room. She could hear them on the other side of the wall. At one point she'd asked the pastor to push a big wardrobe in front of the bathroom door, and that wardrobe is the only reason they weren't found. And she heard them calling her name. Men she knew. People from her own village. Saying they'd come to kill her.

And in that bathroom, she began to pray like she had never prayed. Hours a day, holding those beads her father gave her.

And here's where it gets honest. She has said that in those first days, she hated them. She said that if she'd been given the chance to kill one of those men, she thinks she would have done it. She imagined it. And who could blame her?

But she kept praying. And every time she prayed the Lord's Prayer, she got stuck on one line. Forgive us our sins, as we forgive those who sin against us.

She couldn't say it. She tried skipping it. She said she'd just leave that part out. But she knew you can't edit the prayer Jesus gave.

Let me show you why that line caught her. Right after Jesus teaches that prayer, in Matthew six, he adds this. For if you forgive men their trespasses, your heavenly Father will also forgive you. But if you don't forgive men their trespasses, neither will your Father forgive your trespasses.

That's the first thing I want you to see today. Jesus doesn't treat forgiveness as extra credit. He puts it right in the middle of how we pray.

Not because God is stingy with mercy. But because a heart that's clenched like a fist can't receive anything either. Hatred was filling her up, and she could feel it. She said it was like the killers were getting into that bathroom after all. Not with machetes. Through her own heart.

So she did the only thing she could do. She told God the truth. She said, I can't forgive them. I don't know how. You're going to have to do it in me.

And one day, as she prayed, she thought about Jesus on the cross. Turn to Luke twenty-three, verse thirty-four. They've nailed him up. The soldiers are gambling for his clothes. And Jesus says, Father, forgive them, for they don't know what they are doing.

They don't know what they are doing.

And she said it was like a light came on. She began to see those men differently. Not as monsters, but as people who had been swallowed up by something evil. Like children who had done something so terrible they couldn't even understand it. And she began, for the first time, to pray for them. To pray that God would pull them out of the darkness they were in.

That's the second thing. You don't work up forgiveness. You ask for it, and you look at the cross.

It didn't come from her trying harder. It came from her looking at what Jesus did with his own killers, and asking for his heart.

When the killing finally ended, she walked out of that bathroom so thin that people hardly knew her. And she found out what had happened. Her mother. Her father. Two of her brothers. All killed. Only one brother, who'd been studying in another country, was still alive.

Now, some time later, she went to a prison. Because the man who had led the gang that killed her mother and one of her brothers was being held there. A man she'd known growing up. His children had been her playmates.

The official in charge of the prison had lost family too. And he had the man dragged out and thrown down on the floor in front of her. He wanted her to have her moment. To scream at him. To spit on him.

She looked at him. He was filthy and starved. He couldn't lift his eyes to her face.

And she said she wept for him. She reached out, and she touched his hands. And she said, I forgive you.

The official was furious. He said, what was that? That man murdered your family. I brought him here for you to question, and you forgive him? How could you do that?

And she answered him with one sentence. She said, forgiveness is all I have to offer.

Now, I want to say a few things about that, so nobody misunderstands.

She was not saying it was all right. That man stayed in prison, and he should have. Forgiveness and justice are not enemies. She let the law do its work. What she let go of was the hatred.

And she's the first to say it didn't make the grief go away. She still missed them every day.

But here's the third thing. Forgiveness didn't just free the man on the floor. It freed her.

Jesus goes on in Matthew five. He says, love your enemies, that you may be children of your Father who is in heaven. For he makes his sun to rise on the evil and the good, and sends rain on the just and the unjust.

That you may be children of your Father. When you forgive, you start to look like him. And she walked out of that prison free in a way that the man who ran it was not. He still had the hatred. She'd set it down.

So what about you?

Your story may be nothing like hers. I hope it isn't. But maybe there's a name that tightens your chest. A person you've got every right to hate.

I'm not going to tell you to feel something you don't feel. I'm going to tell you what she did.

First, tell God the truth. Lord, I hate this person. I can't forgive them. He already knows.

Second, ask him to do it in you. You don't have it. He does.

Third, look at the cross, and pray one sentence for that person. Even through your teeth. Father, have mercy on them. And then pray it again tomorrow.

Pray with me.

Father, you know the names we're thinking of right now. You know what they did. We don't have forgiveness in us, and we're not going to pretend we do. But you forgave the men who nailed your Son to the cross. Do in us what we can't do. Take the hatred before it takes us. And make us look like you. In Jesus' name. Amen.

Forgiveness may be all you have to offer, friend. In his hands, it's enough.
"""),
        sermon("when_you_cant_see_a_reason", "When You Can't See a Reason to Go On", "Despair and purpose · Psalm 139 · John 9", SceneKind.DAWN, """
Today's sermon is taken from Psalm one hundred thirty-nine.

Hey, friend. I want to speak very gently today, because I'm going to talk about something heavy.

I want to talk to the person who has wondered whether their life is worth anything. Who's looked at themselves and thought, I'm a burden. People would be better off. There's no future here for someone like me.

If that's you today, I'm so glad you're listening. And before I say anything else, I want to say this. If you're thinking about ending your life, please don't stay alone with that. Call your local emergency number now, or reach out to a crisis line where you live, any hour, and someone will talk with you. Tell a person you trust. Today. That's not weakness. That's wisdom.

Now let me tell you a true story. I won't use his name, but he's a real man, and he's told this himself all over the world.

He was born in Australia, in nineteen eighty-two. His parents were Christians. His father was a pastor. They'd had the checkups, and nothing looked wrong. And when he was born, he had no arms, and no legs.

Nobody had warned them. There was no medical explanation. His mother was a nurse, and she'd done everything right. And when they first brought him to her, she couldn't hold him. She was so shaken. His parents asked the question anybody would ask. God, why? Why would you let this happen?

They did come to love him deeply, and they raised him to do everything he could do. He learned to get around. He learned to write, and to type, and to swim. He went to a regular school.

But school was hard. You can imagine. Kids stared. Kids said cruel things. And he looked around at everybody else, running and throwing a ball and holding hands, and he looked ahead at his life. And he thought, I'm never going to have a job. I'm never going to get married. I'll never be able to hold my own child. I'm going to be a burden on my parents for as long as I live.

He prayed. He asked God, over and over, to give him arms and legs. He told God, if you'll do this, I'll tell the whole world. And he'd wake up in the morning, and nothing had changed.

And when he was ten years old, he decided he didn't want to live anymore. And he tried to end his life.

What stopped him, he says, was a picture that came into his mind. His mother and father, and his brother, standing at his grave, crying. Blaming themselves. And he couldn't do that to them. He loved them too much.

Ten years old. I want you to hear how young that is. Pain like that is real, and it doesn't check your age.

Let's open the Bible together. Psalm one hundred thirty-nine. David is talking to God. Verse thirteen. For you formed my inmost being. You knit me together in my mother's womb. I will give thanks to you, for I am fearfully and wonderfully made. Your works are wonderful. My soul knows that very well.

You knit me together. That's a picture of somebody working with their hands, slowly, on purpose. Loop by loop.

And verse sixteen. Your eyes saw my body. In your book they were all written, the days that were ordained for me, when as yet there were none of them.

That's the first thing I want to give you today. You are not an accident, and you are not a mistake.

Now, that boy could not have believed that at ten. Fearfully and wonderfully made? He'd have said, look at me. And maybe you'd say the same, for your own reasons. Look at my body. Look at my mind. Look at what I've done.

But the psalm doesn't say, I am wonderfully made because everything about me works. It says, you made me. Your hands. Your eyes were on me before anybody else's were. My worth doesn't come from what I can do. It comes from who made me, and who wanted me here.

So what changed for him? He's told it this way. When he was about fifteen, he read a chapter in the Gospel of John. Chapter nine.

Jesus passes a man who was blind from birth. And his disciples ask, who sinned, this man or his parents, that he was born blind? And Jesus answers, this man didn't sin, nor did his parents, but that the works of God might be revealed in him.

And that boy read that, and something broke open. Because that was his question. His parents' question. Why was I born this way? Whose fault is it? And here was Jesus saying, it's nobody's fault. It's so that the works of God can be seen.

He said he realized that if God had a plan for that blind man, then God had a plan for him. He didn't know what it was. But for the first time, he believed there was one.

That's the second thing. You can't see the whole story from the middle of it.

At ten years old, he was certain he knew how his life would go. No job. No love. No purpose. He was sure. And he was wrong about every bit of it.

Listen to what actually happened. He started speaking. First to a small group. Then at schools. And people listened to him in a way they didn't listen to anybody else. Because when a man with no arms and no legs stands on a table and tells you that your life is worth living, you believe him.

He has now spoken to millions of people, in dozens of countries. Kids who were being bullied. People in prisons. People who were planning to end their own lives, and didn't, because of him.

And those other things he was so sure about? He met a woman who loved him, and they got married. And they have children. He can't hold them in his arms. But he's found other ways to hold them.

He never got the arms and legs. He still prays, and he says he keeps a pair of shoes in his closet, just in case. But he says something else, and I think it's one of the truest things I've ever heard. He says, if I don't get my miracle, I can be one for somebody else.

And that's the third thing. The very thing you think disqualifies you may be the thing God uses.

Paul says in Ephesians two, for we are his workmanship, created in Christ Jesus for good works, which God prepared before, that we would walk in them.

His workmanship. And works prepared ahead of time. With your name on them. Things that only somebody with your story can do. People that only you can reach, because of exactly what you've been through.

If that boy had succeeded at ten years old, nobody would ever have known what was coming. He wouldn't have known. All those people he was going to help would never have been helped. The wife he was going to love. The children who weren't born yet.

Friend, you don't know what's in the chapters you haven't read. You don't know who's in them. Please don't close the book.

So here's what I'd ask of you today.

First, tell somebody. Don't carry this in the dark. Call your local emergency number, or reach out to a crisis line where you live. Talk to your doctor. Tell a friend, or a pastor.

Second, borrow the faith if you can't find your own. If you can't believe today that your life has a purpose, let me believe it for you. Let that man believe it for you.

And third, do one thing. He decided to thank God for what he had, instead of raging about what he didn't. One small foot. A mind. A voice. What's one thing you still have? Start there.

Pray with me.

Father, you see the one who's listening right now and can hardly breathe under the weight of this. You made them with your own hands. You saw them before anyone did. Their days are written in your book, and there are good ones left that they can't see yet. Hold them today. Send them someone to talk to. Give them just enough hope for the next hour. And show them, in your time, what you made them for. In Jesus' name. Amen.

You are not a mistake, friend. Stay. There's more to your story.
"""),
        recordedSermon("anxiety_maya_jordan", "Anxiety: Your Body's Smoke Alarm", "Two voices · Philippians 4 · Mark 4", SceneKind.DAWN, "https://holysteps.org/sermon-audio/anxiety_maya_jordan.cfee37e3485c.mp3", takes = listOf("https://holysteps.org/sermon-audio/anxiety_maya_jordan.cfee37e3485c.mp3", "https://holysteps.org/sermon-audio/anxiety_maya_jordan_b.04c2f5c5d71f.mp3"), script = """
Welcome back. I'm Maya. And I'm Jordan. Today we're talking about something almost everyone has felt. Anxiety. Okay, real talk. Last week my heart was pounding before a simple phone call. A phone call, Jordan! You're not alone. Anxiety is your body's smoke alarm. It's trying to protect you. It's just going off when you're making toast, not when there's a fire. So how do I turn the alarm down? First move, breathe out longer than you breathe in. In through your nose for four, out through your mouth for six. It's the fastest way to tell your body you're safe.

Can we bring in faith for a second? Absolutely. Philippians chapter four, verse six says, "In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God." So prayer is part of the toolkit. It is. When the disciples were in that boat in a terrible storm, Jesus stood up and told the sea, peace, be still, and it went calm. When your mind feels like that storm, slow your breath and pray those same words. Peace, be still. So here's your challenge for today. Two minutes of slow breathing, and one small thing you've been avoiding.

You are stronger than your anxiety. Your alarm just needs some training, and you can do that. See you next time.
"""),
        recordedSermon("joel_greatest_story", "The Greatest Story Ever Told", "The whole Bible in one story · Genesis 2–3 · Matthew 24", SceneKind.DAWN, "https://holysteps.org/sermon-audio/joel_greatest_story.b8f5f2325770.mp3", takes = listOf("https://holysteps.org/sermon-audio/joel_greatest_story.b8f5f2325770.mp3", "https://holysteps.org/sermon-audio/joel_greatest_story_b.d1e4ee142309.mp3"), script = """
Hey. Come on in, and sit with me for a while. I want to tell you a story. The greatest story ever told. And by the end, I think you'll see... it's really a story about you. All the scriptures I'll read come from the King James Bible. Our story starts in a garden. Picture it. Rivers running clear. Trees heavy with fruit. And walking in that garden, a man and a woman named Adam and Eve. No shame. No fear. No death. And in the cool of the day, God Himself would come and walk with them. God gave them everything... with just one boundary.

Genesis two, verse seventeen: "But of the tree of the knowledge of good and evil, thou shalt not eat of it: for in the day that thou eatest thereof thou shalt surely die." Why put that tree there at all? Because love has to be a choice. God didn't want robots. He wanted children who would trust Him. Then one day, a serpent slid into the story. And he didn't start with a lie. He started with a question: "Yea, hath God said?" In other words... "Is God really good? Is He holding out on you?" Eve looked at the fruit. She took it.

She ate. And she gave it to Adam, and he ate too. And in that moment, everything changed. Their eyes were opened, and for the first time, they felt shame. They sewed fig leaves together. And when they heard God walking in the garden, they hid among the trees. And then came the saddest, most loving question in the whole Bible. Genesis three, verse nine: "And the LORD God called unto Adam, and said unto him, Where art thou?" God already knew where they were. He was asking them to come out. But sin had come into the world.

Romans five, twelve says, "by one man sin entered into the world, and death by sin; and so death passed upon all men, for that all have sinned." Yet even there, on the worst day in history, God made a promise. He told the serpent, in Genesis three, fifteen: "I will put enmity between thee and the woman, and between thy seed and her seed; it shall bruise thy head, and thou shalt bruise his heel." One day, a Son would come, and He would crush the serpent's head. And before they left the garden, God killed an animal and made them coats of skins.

Something had to die to cover their shame. And then... the long wait began. Thousands of years. Prophets came and went. Lambs were sacrificed on altars, year after year. And through it all, God kept saying, "He's coming." Then the time came. John three, sixteen: "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life." But kings don't arrive unannounced. So God sent a messenger first. Out in the wilderness by the Jordan River, there was a wild-looking man wearing camel's hair, eating locusts and wild honey.

His name was John the Baptist. Isaiah had written about him centuries before: "The voice of him that crieth in the wilderness, Prepare ye the way of the LORD." And John was shouting, "Repent ye: for the kingdom of heaven is at hand." Crowds came out from everywhere, confessing their sins, and John baptized them in the river. He chose a spot near Salim, John three, twenty-three says, "because there was much water there." And one day, John looked up and saw Jesus walking toward him. And John said the words that explain the whole story.

John one, twenty-nine: "Behold the Lamb of God, which taketh away the sin of the world." All those lambs on all those altars... they were pointing to Him. Then Jesus asked John to baptize Him. And John said, "I have need to be baptized of thee, and comest thou to me?" But Jesus answered, in Matthew three, fifteen: "Suffer it to be so now: for thus it becometh us to fulfil all righteousness." Jesus had no sin. He did it to show us the way. So John took Him down into the Jordan, and Jesus went under the water. And Matthew three, sixteen says, "Jesus, when he was baptized, went up straightway out of the water: and, lo, the heavens were opened unto him, and he saw the Spirit of God descending like a dove."

And a voice from heaven said, "This is my beloved Son, in whom I am well pleased." Notice: He went up... out of the water. You only come up out of the water if you went down into it. For three years, Jesus healed the sick, forgave sinners, and told people why He'd come. Luke nineteen, ten: "For the Son of man is come to seek and to save that which was lost." Near the end, He sat with His disciples on the Mount of Olives, and they asked Him, in Matthew twenty-four, verse three: "Tell us, when shall these things be? and what shall be the sign of thy coming, and of the end of the world?"

And Jesus told them: "ye shall hear of wars and rumours of wars: see that ye be not troubled... nation shall rise against nation, and kingdom against kingdom: and there shall be famines, and pestilences, and earthquakes." And, "this gospel of the kingdom shall be preached in all the world for a witness unto all nations; and then shall the end come." But when? Verse thirty-six: "of that day and hour knoweth no man, no, not the angels of heaven, but my Father only." Then came Passover night. For fifteen centuries, God's people had eaten that meal to remember Egypt, when the blood of a lamb on the doorposts saved them, because God had said, "when I see the blood, I will pass over you."

In an upper room, Jesus sat at the table with His disciples. And in the middle of the meal, He did something new. Luke twenty-two: "he took bread, and gave thanks, and brake it, and gave unto them, saying, This is my body which is given for you: this do in remembrance of me." Then He took the cup, and said, in Matthew twenty-six, twenty-eight, "For this is my blood of the new testament, which is shed for many for the remission of sins." They didn't understand it yet. But they would. By the next afternoon. That night, they arrested Him.

They beat Him. They mocked Him. And the next morning, they nailed Him to a cross. Isaiah had seen it coming, seven hundred years before: "But he was wounded for our transgressions, he was bruised for our iniquities: the chastisement of our peace was upon him; and with his stripes we are healed." Hebrews nine, twenty-two says, "without shedding of blood is no remission." And there, on that cross, the Lamb of God was giving His blood. His body broken. His blood poured out. In our place. And Jesus cried, "It is finished."

And He bowed His head and died. And at that very moment, the veil in the temple, the curtain that separated people from God's presence, "was rent in twain from the top to the bottom." Torn by God, from the top down. The way back to the garden... was open. They buried Him in a borrowed tomb and rolled a great stone over the door. But on the third day, early in the morning, some women came with spices. And the stone was rolled away. And an angel sat on it and said, Matthew twenty-eight: "Fear not ye: for I know that ye seek Jesus, which was crucified.

He is not here: for he is risen, as he said." Why did He have to rise? First Corinthians fifteen, seventeen: "if Christ be not raised, your faith is vain; ye are yet in your sins." But He did rise. And that means the payment was accepted. It means death doesn't get the last word. Jesus said, "I am the resurrection, and the life: he that believeth in me, though he were dead, yet shall he live." For forty days, He appeared to His followers. On a mountain in Galilee, He told them, "Go ye therefore, and teach all nations, baptizing them in the name of the Father, and of the Son, and of the Holy Ghost."

And later, on the Mount of Olives, as they watched, He was taken up into the clouds. And two angels appeared and said, in Acts one, eleven: "this same Jesus, which is taken up from you into heaven, shall so come in like manner as ye have seen him go into heaven." He's coming back. Same Jesus. Same way. Ten days later, it was Pentecost. The Holy Spirit came down, and Peter stood up in front of thousands in Jerusalem, and told them about the Jesus they had crucified... and how God raised Him up. And Acts two says they were "pricked in their heart," and they cried out, "Men and brethren, what shall we do?"

And Peter said, Acts two, thirty-eight: "Repent, and be baptized every one of you in the name of Jesus Christ for the remission of sins, and ye shall receive the gift of the Holy Ghost." And that same day, about three thousand people were baptized. And from then on, Acts two, forty-two says, "they continued stedfastly in the apostles' doctrine and fellowship, and in breaking of bread, and in prayers." And Acts twenty tells us that "upon the first day of the week," the day He rose, "the disciples came together to break bread."

They ate the bread and drank the cup together, just like He'd told them. And Paul later wrote, "as often as ye eat this bread, and drink this cup, ye do shew the Lord's death till he come." But, "let a man examine himself" first. Come with an honest heart. Some time after that, a deacon named Philip was walking down a desert road, and a chariot came by. Inside was an official from Ethiopia, reading the book of Isaiah. Philip ran up and asked, "Understandest thou what thou readest?" And the man said, "How can I, except some man should guide me?"

So Philip climbed in, and starting from that very scripture, he told him about Jesus. And as they rode, they came to some water. And the man said, Acts eight, thirty-six: "See, here is water; what doth hinder me to be baptized?" And verse thirty-eight says, "they went down both into the water, both Philip and the eunuch; and he baptized him." And then, "they were come up out of the water," and the man "went on his way rejoicing." That's why many Christians baptize by going all the way under. The word baptize comes from the Greek word baptizo, which can mean to dip, to immerse.

And Romans six, four tells us what it pictures: "we are buried with him by baptism into death: that like as Christ was raised up from the dead... even so we also should walk in newness of life." Under the water, your old life is buried. Up out of the water, you rise into a new one. Other sincere believers baptize by pouring or sprinkling, and this isn't about looking down on anyone. Whichever way your church does it, it points to the same picture God painted. And remember, the power isn't in the water. Ephesians two, eight says, "by grace are ye saved through faith; and that not of yourselves: it is the gift of God."

Baptism is how you answer Him. And that story... has kept going ever since. About seventeen hundred years later, in March of seventeen forty-eight, a young English sailor named John Newton was on a ship called the Greyhound in the North Atlantic. He was a hard, foul-mouthed man who worked in the slave trade. And a violent storm hit. The ship was breaking apart, and a man standing right where Newton had been moments before was swept overboard. And John Newton, who had mocked God for years, cried out to God for mercy.

Just like Psalm one hundred seven says: "Then they cry unto the LORD in their trouble, and he bringeth them out of their distresses. He maketh the storm a calm." Now, Newton was honest about this. He didn't change all at once. He even stayed in the slave trade for several more years. But God kept working on him. He left the sea, studied the Bible, and became a pastor in a little English town called Olney. And around Christmas of seventeen seventy-two, he wrote: "Amazing grace! How sweet the sound That saved a wretch like me!

I once was lost, but now am found, Was blind, but now I see." Like the father said of the prodigal son, in Luke fifteen: "he was lost, and is found." Later, Newton published a confession about the slave trade and the horrors he'd been part of, and called for it to end. He mentored a young politician named William Wilberforce, who led that fight. And in eighteen-oh-seven, just months before Newton died, Britain abolished the slave trade. Newton could say with Paul, "Christ Jesus came into the world to save sinners; of whom I am chief."

And now, the story comes to you. Because the same God who called out in the garden, "Where art thou?" is calling to you today. Romans ten, nine: "if thou shalt confess with thy mouth the Lord Jesus, and shalt believe in thine heart that God hath raised him from the dead, thou shalt be saved." So here are a few takeaways, friend to friend. First... God came looking for you. In the garden, He came walking. In Jesus, He came running. You don't have to hide anymore. Second... nobody is too far gone. If grace could reach a slave-ship sailor in a storm, it can reach you, and anyone you love.

Third... answer Him. Believe, confess, and follow Him down into the water, like the man from Ethiopia. If you haven't been baptized, talk to a pastor this week. Fourth... remember Him at His table. When you take the bread and the cup, slow down. Examine your heart. Remember the body broken and the blood shed for you. And fifth... stay ready, not scared. Nobody knows the day. So live every day loving God and loving people, so that whenever He comes, He finds you ready. Can I pray with you? Father, thank You for coming to find us in the garden, and for sending Jesus, the Lamb of God.

Thank You for His body broken, His blood shed, and His victory over the grave. For my friend listening right now, if they've never trusted You, let today be their day. Give them the courage to believe, to confess, and to follow You in baptism. And keep us all ready for the day Jesus comes back. In Jesus' name, Amen. Remember... "now is the accepted time; behold, now is the day of salvation." God bless you.
"""),
        recordedSermon("joel_peace_be_still", "Peace, Be Still", "Storms · Isaiah 43 · Psalm 46 · John 14 · Mark 4", SceneKind.NIGHT, "https://holysteps.org/sermon-audio/joel_peace_be_still.3ca470584578.mp3", takes = listOf("https://holysteps.org/sermon-audio/joel_peace_be_still.3ca470584578.mp3", "https://holysteps.org/sermon-audio/joel_peace_be_still_b.4b60020c2283.mp3"), script = """
Hey. I'm really glad you're here. Go ahead and get comfortable. Take a slow breath with me... in... and out. There's no rush today. I just want to sit with you for a little while and talk, the way you'd talk with a friend on the back porch when the sun's going down. Because I think some of you are carrying something heavy right now. Maybe it's grief. Maybe it's worry that won't turn off at night. Maybe it's that low, gray feeling that follows you from room to room, and you can't even explain it. Maybe life just hit you with one thing, and then another, and then another... and you're starting to wonder if it's ever going to stop.

If that's where you are, I want you to know something right at the start. God sees you. He hasn't lost track of you. And the storm you're in is not the end of your story. Let me read you something. This is from the King James Bible, Mark chapter four. Jesus had been teaching all day, and that evening He said to His disciples, "Let us pass over unto the other side." So they got into the boat. And then, verse thirty-seven: "And there arose a great storm of wind, and the waves beat into the ship, so that it was now full.

And he was in the hinder part of the ship, asleep on a pillow: and they awake him, and say unto him, Master, carest thou not that we perish?" Now, I love how honest that is. "Master, carest thou not that we perish?" In other words... "Jesus, don't You care? Don't You see what's happening to us?" Have you ever prayed a prayer like that? I have. When everything's falling apart, and heaven feels quiet, and you're thinking, "Lord, are You even paying attention?" But look at what happens next. Verse thirty-nine: "And he arose, and rebuked the wind, and said unto the sea, Peace, be still.

And the wind ceased, and there was a great calm." Peace, be still. Three words. And the same sea that was trying to swallow them... just lay down like a tired dog at His feet. And here's what I want you to notice. Jesus was in the boat the whole time. The storm didn't mean He'd left. He was right there with them, in the middle of the waves. And friend, whatever storm you're in right now... He's in the boat with you too. Now, I want to tell you a true story. This really happened, and you can look it up. There was a man named Horatio Spafford.

He lived in Chicago back in the eighteen hundreds. He was a successful lawyer, a man of faith, an elder in his church. He had a wife he loved named Anna, and four beautiful little girls. Annie, Maggie, Bessie, and Tanetta. Life was good. And then, in October of eighteen seventy-one, the Great Chicago Fire swept through the city. And Horatio had put a lot of his money into real estate there. Most of it went up in smoke. Just like that. But they kept going. They kept trusting God. And a couple of years later, in November of eighteen seventy-three, Horatio decided the family needed a rest.

So he planned a trip to Europe. At the last minute, some business came up, and he had to stay behind for a little while. So he sent Anna and the four girls ahead of him, on a big steamship called the Ville du Havre. He figured he'd catch up with them soon. Out in the middle of the Atlantic Ocean, in the dark, another ship crashed into theirs. And the Ville du Havre went down in about twelve minutes. Twelve minutes. All four of his daughters drowned. Anna was found floating, unconscious, and she was rescued. When she finally reached land in Wales, she sent her husband a telegram.

It's still kept today in the Library of Congress. And it said just two words to begin with: "Saved alone." Can you imagine opening that? Can you imagine being Horatio, standing there in Chicago, holding that little piece of paper? Some of you don't have to imagine. You've gotten that phone call. You've sat in that hospital hallway. You've heard the words that split your life into "before" and "after." And I'm not going to stand here and pretend that kind of pain is small. It's not. It's the deepest kind of pain there is.

So Horatio got on a ship, right away, to go bring his wife home. And somewhere out on the ocean, as the story has been told, the captain called him over and told him they were passing over the place where the ship went down. Right there. Over the very waters where his girls were lost. And Horatio went back to his cabin. And in that moment, of all moments, he picked up a pen, and he wrote these words: "When peace, like a river, attendeth my way, When sorrows like sea billows roll; Whatever my lot, Thou hast taught me to say, It is well, it is well with my soul."

It is well with my soul. Now listen to me, because this is important. He did not say, "It doesn't hurt." He didn't say, "I'm fine." He didn't say, "Everything happens for a reason, so I'm not going to cry." No. He wrote "when sorrows like sea billows roll." He was honest about the waves. But underneath the waves... down deep in his soul... there was something the ocean couldn't take from him. And that was God. And I want you to hear how the story ends, because it doesn't end in that cabin. Horatio and Anna didn't pretend the pain away.

It stayed with them. Years later, they even lost another little son to illness. That's real. I'm not going to hide that from you. But in eighteen eighty-one, they did something remarkable. They moved to Jerusalem with a small group of friends. And they started what became known as the American Colony. And they spent their lives serving people. Feeding the hungry. Caring for the sick. Taking in children who needed a home. Helping people of every faith and every background, especially in the hardest times. Their broken hearts became open hands.

And that hymn? Over a hundred and fifty years later, people are still singing it. At funerals. In hospital rooms. In churches all over the world. Somebody, somewhere, is singing it tonight, and finding the strength to take one more breath. God took the worst night of Horatio Spafford's life... and He turned it into comfort for millions of people he would never meet. That's what God does. He doesn't waste the storm. Let me read you a promise I want you to hold onto. Isaiah forty-three, verse two: "When thou passest through the waters, I will be with thee; and through the rivers, they shall not overflow thee: when thou walkest through the fire, thou shalt not be burned; neither shall the flame kindle upon thee."

Did you catch it? He doesn't say "if." He says "when." When you pass through the waters. When you walk through the fire. Horatio went through the fire in Chicago, and the waters in the Atlantic. And God didn't promise he'd never go through them. God promised He'd be with him in them. And that's His promise to you too. Think about Job for a minute. Job lost almost everything in one single day. His wealth, his servants, and all ten of his children. And in Job chapter one, verse twenty-one, with his heart torn wide open, he said, "the LORD gave, and the LORD hath taken away; blessed be the name of the LORD."

And then later, Job wrestled. He cried. He questioned. He told God exactly how he felt. And God didn't strike him down for being honest. In the end, God met him, and restored him. So it's okay to be honest with God. He can handle your questions. He can handle your tears. Psalm forty-six, verse one says, "God is our refuge and strength, a very present help in trouble." Not a distant help. A very present help. Right here. Right now. And Jesus said in John fourteen, verse twenty-seven, "Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you.

Let not your heart be troubled, neither let it be afraid." So let me leave you with a few things to carry with you. Just friend to friend. First... it's okay to feel the waves. Horatio wrote "when sorrows like sea billows roll." Jesus Himself wept at the grave of His friend Lazarus. Feeling deep sadness isn't a lack of faith. It's part of being human. Don't let anybody tell you that you have to smile through everything. Grieve honestly. God is close to you in it. Second... remember who's in the boat. When the disciples were panicking, Jesus was right there with them.

When it feels like God is asleep, He's not gone. Say it out loud when the fear rises up: "Jesus is in this boat with me." Psalm forty-six, verse ten says, "Be still, and know that I am God." Sometimes the bravest thing you can do is just get quiet, and remember who He is. Third... start each day with His mercy, not your worries. Lamentations chapter three, verses twenty-two and twenty-three: "It is of the LORD's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness."

Before you grab your phone in the morning, before the news, before the worries start talking... take one minute. Thank Him for one thing. Ask Him for strength for just today. Not the whole week. Just today. Fourth... let your pain open your hands. The Spaffords didn't heal by shutting themselves away. They healed, little by little, by loving people. When you're hurting, it's easy to pull back from everyone. But sometimes the turning point comes when you reach out. Call someone who's lonely. Help a neighbor. Volunteer somewhere.

Second Corinthians chapter one says God comforts us in all our trouble, so that we can comfort others with the same comfort we've received. Your pain can become somebody else's lifeline. And fifth... don't walk this road alone. Talk to somebody you trust. A pastor, a friend, a family member. And hear me clearly on this: if the sadness won't lift, if you can't sleep, if you can't eat, if you feel stuck in that dark place for weeks... please talk to a doctor or a counselor. That's not weakness, and it's not a lack of faith.

God uses people to help heal people. And if the pain ever gets so heavy that you think about ending your life, please reach out right now. Call your local emergency number, or reach out to a crisis line where you live, any time, day or night. Someone will answer. So here's a little practice for this week. When you feel the storm rising inside you, the racing heart, the heavy chest, the thoughts spinning... stop for a moment. Put your hand on your chest. Breathe in slowly, and say, "Peace..." Breathe out slowly, and say, "...be still."

Do that a few times. Let your body hear what Jesus said to the sea. And then, if you can, whisper the words Horatio wrote: "It is well with my soul." Even if it doesn't feel well yet. Say it as a prayer. Say it as faith. Feelings often follow faith. Can I pray for you before you go? Father, thank You that You're in the boat with us. For my friend who's listening right now, and going through the storm, the grief, the worry, the heaviness... I ask You to speak those same words over their heart: "Peace, be still." Calm the waves inside them.

Give them rest tonight. Bring the right people around them. And just like You did for Horatio and Anna, take what has broken them, and turn it into something that brings comfort and life to others. Let them know, deep down, that it can be well with their soul. In Jesus' name, Amen. Hey... the storm is real. But so is the One in your boat. And He still says, "Peace, be still." It is well. It is well with your soul. God bless you.
"""),
        recordedSermon("joel_cast_down", "When Your Soul Is Cast Down", "Heaviness · Psalm 42 · Psalm 34 · Matthew 11 · Isaiah 41", SceneKind.NIGHT, "https://holysteps.org/sermon-audio/joel_cast_down.b8dd905fb06d.mp3", takes = listOf("https://holysteps.org/sermon-audio/joel_cast_down.b8dd905fb06d.mp3", "https://holysteps.org/sermon-audio/joel_cast_down_b.0eb8b41bf1b2.mp3"), script = """
Hey. Come sit with me for a few minutes. I'm not going to rush you. I just want to talk with you... the way a friend talks over a cup of coffee. Because I have a feeling you're tired. Not just tired in your body... but tired in your soul. Maybe you've been smiling for everybody else, and then crying when you're alone in the car. Maybe you wake up, and before your feet even hit the floor, that heaviness is already there, waiting for you. If that's you... I want you to hear this first. You're not alone. You're not forgotten.

And you are not finished. You know, there's a verse I keep coming back to. It's Psalm forty-two, verse eleven. I'll read it to you from the King James Bible: "Why art thou cast down, O my soul? and why art thou disquieted within me? hope thou in God: for I shall yet praise him, who is the health of my countenance, and my God." I love that, because the man who wrote it isn't pretending. He's not saying, "I'm fine, everything's great." He's actually talking to his own soul. He's saying, "Soul... why are you so low right now?"

And I think there's something really holy about that kind of honesty. God never asked you to wear a mask with Him. He just asked you to come. Let me tell you about somebody in the Bible who hit rock bottom. His name was Elijah. Now, if anybody should've been strong, it was Elijah. He had just stood on Mount Carmel against four hundred and fifty prophets of Baal. He prayed, and fire came down from heaven. He prayed again, and the rain came back after three and a half years of drought. I mean, that was the mountaintop.

That was the best day of his life. And then... one message. One threat from Queen Jezebel. And this same man who called down fire... ran for his life. Listen to what he said. This is First Kings, chapter nineteen, verse four: "But he himself went a day's journey into the wilderness, and came and sat down under a juniper tree: and he requested for himself that he might die; and said, It is enough; now, O LORD, take away my life; for I am not better than my fathers." Can you picture that? A man of God, sitting under a tree, telling heaven, "It's enough.

I can't do this anymore." And maybe... you know that tree. Maybe you've sat under it. You didn't tell anybody. You still went to work. You still showed up for people. But on the inside, you were saying, "It's enough." Here's what gets me, though. Look at what God did next. He didn't scold him. He didn't say, "Elijah, where's your faith?" He didn't preach him a sermon. Verses five through seven: "And as he lay and slept under a juniper tree, behold, then an angel touched him, and said unto him, Arise and eat. And he looked, and, behold, there was a cake baken on the coals, and a cruse of water at his head.

And he did eat and drink, and laid him down again. And the angel of the LORD came again the second time, and touched him, and said, Arise and eat; because the journey is too great for thee." Do you see how gentle that is? The very first thing God gave a depressed prophet wasn't a lecture. It was sleep. It was bread. It was water. It was a kind touch on the shoulder. And then He said, "The journey is too great for thee." In other words... "I know. I know it's heavy. And I'm not angry at you for being tired." A lot of us think that if we were really spiritual, we'd never feel this low.

But honestly, the Bible is full of faithful people who walked through the valley. David cried so much his pillow was wet. Jeremiah was called the weeping prophet. And Jesus Himself, in the garden of Gethsemane, said, "My soul is exceeding sorrowful, even unto death." So if the Son of God knew sorrow... then your sorrow isn't proof that God has walked away from you. Now, I want to tell you a true story. This isn't a parable. This really happened. October nineteenth, eighteen fifty-six. London, England. There was a young preacher named Charles Spurgeon.

He was only twenty-two years old. And God was using him so much that no church building could hold the crowds anymore. So they rented the biggest hall in London, the Surrey Gardens Music Hall. That night, about twelve thousand people packed inside, and thousands more stood outside in the gardens, just hoping to hear something. The service started. Spurgeon was praying. And then, somewhere in that crowd, somebody yelled, "Fire!" There was no fire. It was a lie. But panic took over. People rushed for the stairs and the doors.

A railing gave way. People were crushed and trampled. And when it was all over... seven people were dead, and a lot more were badly hurt. They carried Spurgeon out of there. They took him to a friend's house, and for days, he sank into a deep, dark depression. The newspapers mocked him. They blamed him. He wrote later that he refused to be comforted, and that "tears were my meat by day, and dreams my terror by night." He said even looking at his Bible would bring a flood of tears. This young man, who had pointed thousands of people to Jesus, honestly thought he might never preach again.

Have you ever been there? Where the thing you loved most became the place that hurt you the most? Where you keep replaying one terrible night, over and over and over in your mind? Well... here's how God brought him out. One day, he was walking in his friend's garden, and a verse just came back to him. Philippians, chapter two, verses nine and ten: "Wherefore God also hath highly exalted him, and given him a name which is above every name: That at the name of Jesus every knee should bow." And Spurgeon said, right there, the burden lifted.

Because he realized something. His own name could be dragged through the mud. He could be weak, and broken, and misunderstood. But the name of Jesus? Still exalted. Christ was still on the throne. His whole life didn't rest on Charles Spurgeon. It rested on Jesus. And two weeks later, on November second, he walked back into the pulpit... and he preached from that exact verse. But I want to be honest with you about the rest of the story, because I think it matters. Spurgeon didn't get a perfect life after that. He fought depression, on and off, for the rest of his days.

He dealt with a lot of physical pain too. But he kept walking. His church went on to build the Metropolitan Tabernacle. He preached for more than thirty more years. And he wrote openly to young pastors about those seasons when your spirit just sinks, so they'd know they weren't crazy, and they weren't cursed. His pain became a ministry. His valley became a voice for other people. God didn't waste his tears. And I promise you... God isn't going to waste yours either. Let's go back to Elijah for a second, because his story doesn't end with the bread.

After he rested and ate, God brought him to Mount Horeb, and He taught him how to hear again. First Kings nineteen, verses eleven and twelve: "...but the LORD was not in the wind: and after the wind an earthquake; but the LORD was not in the earthquake: And after the earthquake a fire; but the LORD was not in the fire: and after the fire a still small voice." Maybe you've been waiting for God to show up in the earthquake. You want something big and dramatic. But a lot of times, God speaks in the quiet. In a verse that comes back to you while you're out on a walk.

In a friend who calls at exactly the right moment. In the stillness, when you finally turn off all the noise... and just breathe. And God did one more thing for Elijah. He told him, "You're not the only one left. I've got seven thousand others." And He gave him a friend, Elisha, to walk with him. See, God's answer to loneliness wasn't only His presence. It was people, too. Psalm thirty-four, verse eighteen says: "The LORD is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit." Nigh.

Close. When your heart is broken, God doesn't back away from you. He leans in. And Jesus says it so simply in Matthew eleven, verse twenty-eight: "Come unto me, all ye that labour and are heavy laden, and I will give you rest." So let me leave you with a few things to hold onto. Just some takeaways, friend to friend. First... your feelings are not your verdict. Elijah felt like a failure, but God still had a future for him. Spurgeon thought his ministry was over, and it had barely started. What you're feeling right now is real... but it's not the final word.

Psalm thirty, verse five says, "weeping may endure for a night, but joy cometh in the morning." Second... take care of your body. It's part of your healing. God gave Elijah sleep, and food, and water before He gave him anything else. So rest. Eat a real meal. Drink some water. Step outside and get a little sunlight. Put the phone down at night. Those aren't small things. Honestly, they're holy things. Third... talk to your soul with God's Word. Do what the psalmist did. Say it out loud: "Why art thou cast down, O my soul?

Hope thou in God." Pick one verse this week and keep it close. Write it on your mirror. Say it in the morning and again at night. Maybe let it be Isaiah forty-one, verse ten: "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee; yea, I will uphold thee with the right hand of my righteousness." Fourth... please don't carry this by yourself. Galatians six, verse two says, "Bear ye one another's burdens, and so fulfil the law of Christ." Tell somebody. A pastor, a friend, someone in your family.

And hear me on this: going to a doctor or a counselor is not a lack of faith. God works through prayer, and He also works through people He's trained and gifted to help. Elijah needed an angel and a friend. You might need a prayer partner and a professional. Both of those can come from God. And fifth... bring your worry to God in prayer. Philippians four, verses six and seven: "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God. And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus."

I love that word, keep. Like God's peace is standing guard at the door of your heart. So here's my advice for this week. When that heaviness comes, slow down, and breathe with me. Breathe in slowly... and say, "The LORD is my shepherd." Now breathe out slowly... "I shall not want." Do that again, until your heart starts to settle. And then just do one small, faithful thing. Make your bed. Take a short walk. Call one person. Read one psalm. You don't have to climb the whole mountain today. You just have to take the next step.

And listen... if the pain ever gets so heavy that you start thinking about ending your life, please don't sit under that juniper tree alone. Reach out to someone you trust, right now. Call your local emergency number, or reach out to a crisis line where you live, any time, day or night, and talk to someone who will listen. That's not weakness. That's you saying yes to the angel who says, "Arise." Can I pray with you before you go? Father, thank You that You're close to the brokenhearted. For my friend who's listening right now, tired, and cast down, and anxious... would You touch them the way You touched Elijah.

Give them rest. Give them strength for the journey. Send the right people into their life. Speak to them in that still small voice. And remind them, just like You reminded Charles Spurgeon, that the name of Jesus is still above every name, and that their story isn't over. Fill them with the peace that passes all understanding. In Jesus' name, Amen. Lift your head up, okay? Your soul might feel cast down today... but you shall yet praise Him. Joy is coming in the morning. I mean that. God bless you.
"""),
    ) }
}
