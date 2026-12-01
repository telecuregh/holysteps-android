package com.holysteps.app.data

/**
 * "Sermons for what you're facing": one recorded sermon (Joel) for each struggle on the topics screen. Each was
 * recorded twice; the player plays the two takes in turn, one per listen (SanctuaryEngine). Shame and guilt uses the
 * Genesis sermon in [Sermons]. Audio is protected and saved encrypted on the phone (SermonAudio).
 */
object FacingSermons {
    private fun rec(n: String, title: String, topic: String, scene: SceneKind, takes: List<String>, script: String) =
        SanctuaryJourney(id = "sermon_facing_$n", title = title, subtitle = topic, moment = SanctuaryMoment.MORNING,
            script = script.trimIndent(), soundscape = Soundscape.NONE, scene = scene, recordedUrl = takes.first(), recordedTakes = takes)

    val ALL: List<SanctuaryJourney> by lazy { listOf(
        rec("01", "When Worry Won't Stop", "Anxiety and worry", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/facing_01a.d4c7afffcea6.mp3", "https://holysteps.org/sermon-audio/facing_01b.e26bbcd61e71.mp3"), """
Is your mind ever just... loud? You're trying to make dinner, and your brain's running through a list. The bills. The appointment. That thing your boss said. What your kid's doing right now. What might happen next month. And it doesn't stop. Even when you lie down. Even when nothing's actually wrong right this second. If worry has been running your life lately, I want to sit with you for a few minutes. Because Jesus once talked to a woman who had that exact kind of mind.

Her name was Martha. She and her sister Mary were close friends of Jesus. And one day Jesus came to their house. And Martha did what a lot of us would do. She went into overdrive. Food to cook. Guests to serve. Everything had to be right.

And Mary? Mary sat at Jesus' feet and listened to Him.

And Martha got frustrated. She came to Jesus and said, Lord, don't You care that my sister has left me to do all the work by myself? Tell her to help me.

And Jesus answered her so gently. "Martha, Martha, you are anxious and troubled about many things, but one thing is needed. Mary has chosen the good part, which will not be taken away from her." That's Luke chapter ten, verses forty-one and forty-two.

Martha, Martha. He said her name twice. Like you'd say it to a friend you love. He wasn't scolding her. He was seeing her. You're anxious and troubled about many things.

Many things. That's what worry feels like, isn't it? Not one thing. A hundred things, all at once, all shouting.

And Jesus says, one thing is needed. Him. Not because the other stuff doesn't matter. But because when you start with Him, everything else falls into its place.

Jesus also talked about worry in the Sermon on the Mount. He said, "See the birds of the sky, that they don't sow, neither do they reap, nor gather into barns. Your heavenly Father feeds them. Aren't you of much more value than they?" That's Matthew chapter six, verse twenty-six.

And then He asked a question that's almost funny. "Which of you, by being anxious, can add one moment to his lifespan?" That's Matthew chapter six, verse twenty-seven.

Worry feels like it's doing something. Like if you just think hard enough, you'll protect yourself. But it doesn't add a single minute. It just takes your peace.

Picture a woman who worries about everything. Her kids' safety. Her husband's health. Money. Her job. She's always three steps ahead in her mind, imagining what could go wrong. And she's exhausted. Her doctor finally asks her, how often do you feel this way? And she says, honestly, every day. And her doctor tells her that worry that's constant and hard to control can be an anxiety disorder, and it's very treatable. She starts seeing a counselor. She learns tools. And she adds something of her own. Every morning, she sits for five minutes, like Mary, before the day starts. Just her and God. She says it didn't make the worries vanish. But it changed who was in charge.

So let me leave you with a few things to hold onto this week.

First, Jesus says your name gently. Martha, Martha. Hear Him saying yours. He's not disappointed in your worry. He sees you.

Second, choose the one thing first. Before the phone, before the news, before the to-do list, sit with Jesus for five minutes. Read a verse. Pray one sentence.

Third, write the worries down. Get them out of your head and onto paper. Then pray over the list and hand it to God. Peter says, "Casting all your worries on him, because he cares for you." That's First Peter chapter five, verse seven.

Fourth, set a worry time. Some counselors suggest giving worry a set fifteen minutes a day. When it shows up at other times, tell it, not now, later. It sounds strange. It really helps.

And fifth, get help if it won't stop. If worry is most days, for weeks, and it's hard to control, talk to your doctor or a counselor. Anxiety is real and very treatable. Getting help is wise, not weak.

You're anxious and troubled about many things. Jesus knows. And He's inviting you to sit down at His feet. Just for a few minutes. That's the good part. And nobody can take it away from you.
"""),
        rec("02", "When the Dark Days Come", "Depression", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/facing_02a.b8927b2389cc.mp3", "https://holysteps.org/sermon-audio/facing_02b.ec6f862e08ec.mp3"), """
Some days, the dark just shows up. You wake up and it's already there. Everything feels heavy. Things you used to love don't feel like anything. You're tired even after sleeping. And you can't explain it to anyone, because nothing terrible happened. It's just... gray. Everywhere. If that's where you are, I want you to know something before anything else. You're not weak. You're not failing God. And you're not alone in this.

If you're having any thoughts of ending your life, please stop and call or text nine eight eight right now. Then come back to this.

There's a prayer in the Bible that sounds like it was written on a dark day. It's Psalm thirteen. David wrote it. And it starts like this. "How long, Lord? Will you forget me forever? How long will you hide your face from me? How long shall I take counsel in my soul, having sorrow in my heart every day?" That's Psalm thirteen, verses one and two.

Sorrow in my heart every day.

That's depression, isn't it? Not one bad afternoon. Every day. And the feeling that God is far away. That He's hidden His face.

And here's what I want you to notice. David didn't pretend. He asked God four times, how long? And God let that prayer stay in the Bible. Which means it's okay to pray like that. Your heaviest, most honest prayers are welcome.

Then David says something that doesn't erase the darkness, but stands up inside it. "But I trust in your loving kindness. My heart rejoices in your salvation." That's Psalm thirteen, verse five.

He didn't feel better yet. He chose to remember that God's love was still there, even when he couldn't feel it.

And there's a verse in Isaiah about Jesus that I hold onto on hard days. "He won't break a bruised reed. He won't quench a dimly burning wick." That's Isaiah chapter forty-two, verse three.

A bruised reed. A wick that's barely glowing. That's what depression can make you feel like. Barely holding up. Barely lit. And Jesus doesn't snap you or snuff you out. He's gentle with what's fragile.

Now let me say something clearly. Depression is a real health condition. It's not a lack of faith. It involves your brain, your body, your sleep, your energy. And it's very treatable. Counseling helps. For many people, medicine helps. Often both together work best. If you've felt this way most days for more than two weeks, please talk to your doctor or a counselor. That's not giving up on God. It might be exactly how He's helping you.

Picture a man who'd been going through the motions for months. Going to work. Coming home. Lying on the couch. Not enjoying anything. He kept praying for it to lift, and it didn't. And he started believing God had left. Finally his wife sat with him and said, I think you're depressed, and I think you need help. Let's call together. He went to his doctor. Started treatment. Started seeing a counselor. It took a couple of months, but slowly color came back into his life. And he says now, God didn't leave me. He was in the doctor's office too.

So here's what I'd love for you to hold onto.

First, pray the how long prayer. Tell God exactly how dark it is. David did. You can too.

Second, remember the bruised reed. Jesus is gentle with you. He isn't disappointed. He's holding you carefully.

Third, do one small thing each day. A shower. A short walk outside. Eating a real meal. Texting one friend. Small things count on dark days.

Fourth, tell someone. A friend, a family member, a pastor. Don't carry this alone.

And fifth, get help. If it's lasted more than two weeks, talk to your doctor or a counselor. And if you ever think about ending your life, call or text nine eight eight right away.

The dark days are real. But they're not the whole story. Like David, you can say, but I trust in Your loving kindness. Even if all you can do today is say it.
"""),
        rec("03", "When Hope Feels Far Away", "Hopelessness", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/facing_03a.7fa7a6d74ae0.mp3", "https://holysteps.org/sermon-audio/facing_03b.e81736310cb6.mp3"), """
Have you ever said the words, I used to hope? I used to hope my marriage would get better. I used to hope I'd get well. I used to hope my son would come home. I used to hope things would change. And now the hope feels gone. And you're just walking. Going through the days. If that's where you are, please hear this first. If you're thinking about ending your life, call or text nine eight eight right now. Someone will answer.

There's a story at the end of Luke that I think was written for people who've lost hope.

It's the Sunday after Jesus was crucified. Two of His followers are walking from Jerusalem to a village called Emmaus, about seven miles. And they're crushed. They'd given everything to follow Jesus. They believed He was the one. And then they watched Him die.

And as they're walking and talking, a stranger comes up and starts walking with them. The Bible says, "Jesus himself came near, and went with them." That's Luke chapter twenty-four, verse fifteen. But they didn't recognize Him.

And He asks them, what are you talking about? And they stop. And the Bible says they looked sad. And one of them says, are you the only one who hasn't heard what happened? And they tell Him about Jesus. And then they say one of the saddest sentences in the Bible.

"But we were hoping that it was he who would redeem Israel." That's Luke chapter twenty-four, verse twenty-one.

We were hoping. Past tense. Hope that used to be there. Now gone.

And here's the amazing part. The answer to their hopelessness was walking right next to them. They just couldn't see Him yet.

Jesus walks with them the whole seven miles. He explains the Scriptures. And when they get to the village, they beg Him to stay. And at dinner, when He breaks the bread, their eyes are opened. They recognize Him. And then He's gone.

And they say to each other, "Weren't our hearts burning within us, while he spoke to us along the way?" That's Luke chapter twenty-four, verse thirty-two.

He was with them the whole time. Even while they were saying, we were hoping.

I want you to know that hopelessness is a feeling. A heavy, real, painful feeling. But it isn't a fact about your future. Depression and exhaustion and grief can make the future look completely closed. They lie. People who have felt exactly this hopeless have found their way back, over and over. Often with help.

And sometimes, when you can't hold hope yourself, you need to let someone else hold it for you for a while. Like those two disciples needed someone to walk with them.

Picture a woman whose husband left, whose job ended, and whose health started failing all in the same year. She stopped making plans. Stopped believing anything good could happen. Her sister noticed and started calling every night. Just to talk. Then she drove her to see a counselor. The counselor helped her take one small step, then another. A year later, she said, I didn't have hope for a long time. My sister carried it for me. And now I've got some of my own again.

So here's what I'd love for you to hold onto.

First, Jesus walks with the hopeless. He came near to the two on the road. He's near you right now, even if you can't see Him.

Second, let someone hold hope for you. Tell a friend, a family member, or a pastor how hopeless you feel. Let them walk with you.

Third, take the next small step. You don't have to see the whole road. Just the next seven miles. Or the next hour.

Fourth, get help. If hopelessness has lasted weeks, talk to your doctor or a counselor. Hopelessness is often part of depression, and depression is treatable.

And fifth, if you're thinking about ending your life, call or text nine eight eight right now. Please. You matter.

We were hoping. Maybe that's your sentence right now. But the story didn't end there. And yours doesn't have to either.
"""),
        rec("04", "When You Lose Someone You Love", "Grief", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/facing_04a.8472f140158a.mp3", "https://holysteps.org/sermon-audio/facing_04b.66e5fd38b6d4.mp3"), """
There's nothing that prepares you for it. The phone call. The hospital room. The last breath. And then the days after. The empty chair. Their voice on your voicemail. The moment you go to text them and remember. Grief doesn't come in neat stages. It comes in waves. Some days you're okay. Some days you can't get out of bed. If you're grieving someone right now, I'm so sorry. I want to show you how Jesus handled grief.

His friend Lazarus got sick. Lazarus and his sisters, Mary and Martha, were some of Jesus' closest friends. They sent word to Jesus. And by the time Jesus got there, Lazarus had been dead for four days.

Martha ran out to meet Him and said, "Lord, if you would have been here, my brother wouldn't have died." That's John chapter eleven, verse twenty-one.

If only. Grief is full of if onlys. If only I'd called. If only we'd caught it sooner. If only I'd been there.

And Jesus told her something that's been carried to gravesides for two thousand years. "I am the resurrection and the life. He who believes in me will still live, even if he dies." That's John chapter eleven, verse twenty-five.

But then Mary came out, weeping. And the people with her were weeping. And Jesus saw them. And the Bible says He was deeply moved and troubled. And then comes the shortest verse in the Bible.

"Jesus wept." That's John chapter eleven, verse thirty-five.

Jesus wept. And think about this. He knew He was about to raise Lazarus from the dead. In just a few minutes, this whole scene would turn to joy. And He still cried.

He didn't rush them past their grief. He didn't say, don't cry, he's in a better place. He stood at the tomb and cried with them.

And the people watching said, "See how much affection he had for him!" That's John chapter eleven, verse thirty-six.

Your tears show how much you loved them. Grief is love with nowhere to go.

Jesus also said, "Blessed are those who mourn, for they shall be comforted." That's Matthew chapter five, verse four. Not, blessed are those who get over it quickly. Blessed are those who mourn. Comfort comes to the mourners.

Picture a man whose wife of thirty-five years died last spring. For months, he kept her coffee mug in the cabinet. He couldn't sleep on her side of the bed. People told him it was time to move on. And he felt like something was wrong with him. Then he joined a grief support group at a local hospice. And he met other people who still cried in the grocery store. Who still talked to their spouses out loud. And he realized he wasn't broken. He was grieving. And it was okay to take as long as it took.

Grief is normal, and it doesn't follow a schedule. But if, months later, you can't function, can't eat or sleep, feel hopeless, or think about not wanting to live, please talk to a counselor or your doctor. Sometimes grief gets stuck, and help can get it moving again. And if you're thinking about ending your life, call or text nine eight eight.

So here's what I'd love for you to hold onto.

First, Jesus weeps with you. He doesn't rush you. He stands at the grave with you and cries.

Second, your grief is your love. You hurt this much because you loved this much.

Third, let the waves come. Don't fight every tear. Some days will be harder. Anniversaries, holidays, songs. That's normal.

Fourth, find other mourners. A grief group, a friend who's lost someone, a counselor. You don't have to grieve alone.

And fifth, hold onto the resurrection. Jesus said, I am the resurrection and the life. For those who belong to Him, goodbye isn't forever.

You lost someone you love. That's one of the hardest things a person can go through. Jesus knows. He wept too. And He's right there with you at the grave.
"""),
        rec("05", "Lonely in a Crowd", "Loneliness", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/facing_05a.df8bdedb6234.mp3", "https://holysteps.org/sermon-audio/facing_05b.1fd0b74c6230.mp3"), """
You can be surrounded by people and still feel completely alone. At work, at family dinners, in a room full of friends, scrolling past hundreds of people online. And yet nobody really knows what's going on inside you. Nobody calls just to check. And at night, it's just you and the quiet. If you're lonely, I want to tell you about a man who was alone for thirty-eight years, in the middle of a crowd.

In John chapter five, there was a pool in Jerusalem called Bethesda. And around it, the Bible says, lay a great crowd of sick people. Blind, lame, paralyzed. People believed that when the water stirred, the first one in would be healed.

And there was a man there who'd been sick for thirty-eight years.

Jesus saw him lying there. And Jesus asked him, "Do you want to be made well?" That's John chapter five, verse six.

And the man's answer breaks my heart. "Sir, I have no one to put me into the pool when the water is stirred up." That's John chapter five, verse seven.

I have no one.

He was surrounded by people. A whole crowd. And he had no one. Thirty-eight years, and nobody to help him to the water.

That's loneliness. Not the absence of people. The absence of someone who's with you.

And Jesus didn't walk past him. Out of that whole crowd, Jesus stopped at the man who had no one. And He said, "Arise, take up your mat, and walk." That's John chapter five, verse eight. And the man was healed.

The man who had no one suddenly had Jesus.

Loneliness isn't a character flaw. It's a real human pain. Doctors and researchers say long-term loneliness can affect both mental and physical health. It's something worth taking seriously, just like any other health issue.

And God takes it seriously too. Psalm sixty-eight says, "God sets the lonely in families." That's Psalm sixty-eight, verse six. God's heart is to bring lonely people into belonging.

Sometimes He does it through new friends. Sometimes through a small group, a class, a volunteer team, a neighbor. And sometimes it starts with us taking a small, scary step toward people.

Picture a man in his forties who moved for a job and didn't know anyone. He worked, went home, watched TV, went to bed. For two years. He told himself he was fine. But he wasn't. One Saturday he saw a sign for a community garden needing volunteers. He almost didn't go. But he did. And he met an older man there who invited him for coffee. Then a Bible study. A year later, he had a handful of real friends. He says, I spent two years waiting for someone to put me in the pool. Then I finally took one step toward the water.

So here's what I'd love for you to hold onto.

First, Jesus notices the one who has no one. In a crowd of people, He stopped for the lonely man. He sees you too.

Second, say it out loud. Tell God, I'm lonely. Then tell one person. Loneliness gets lighter when it's spoken.

Third, take one small step. Join a group. Volunteer. Say yes to an invitation. Invite someone for coffee. It might feel awkward. That's okay.

Fourth, be someone's someone. Look around for the person who has no one. Check on them. You might be the answer to their loneliness, and they might be the answer to yours.

And fifth, get help if loneliness turns into depression. If you've felt empty and alone for weeks and it's getting heavier, talk to a counselor or your doctor.

You might feel like the man by the pool. Surrounded and alone. But God sets the lonely in families. And Jesus is already stopping by your mat.
"""),
        rec("07", "When You Don't Feel Like Enough", "Low self-worth", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/facing_07a.708f28cc1438.mp3", "https://holysteps.org/sermon-audio/facing_07b.3f8e72f2b569.mp3"), """
Have you ever felt like the second choice? Like someone else was always the favorite, and you were just... there? The sibling who wasn't as pretty or smart. The friend who's invited only when someone else can't come. The spouse who feels like they'll never measure up to someone from the past. If you've ever felt unchosen, I want to tell you about a woman named Leah.

Leah had a younger sister named Rachel. And the Bible says Rachel was beautiful. Leah, it says, had weak eyes. Nobody really knows exactly what that means. But it's clear that next to Rachel, Leah wasn't the one people noticed.

A man named Jacob fell in love with Rachel. He worked seven years for her father to marry her. But on the wedding night, her father tricked Jacob and gave him Leah instead. In the morning, Jacob was furious. And a week later, he married Rachel too.

So now Leah is married to a man who didn't want her. Who's in love with her sister. Living in the same house. Every day.

And the Bible says this. "The Lord saw that Leah was hated." That's Genesis chapter twenty-nine, verse thirty-one. Some translations say unloved. The Lord saw.

And Leah had a son. And she named him Reuben, which sounds like the Hebrew for see, a son. And she said, the Lord has looked at my affliction. For now my husband will love me.

Then she had another son. And she said, the Lord heard that I'm unloved, so He gave me this son too. Then a third. And she said, now this time my husband will be joined to me.

Do you hear what's happening? Every baby was another attempt to finally be loved. To finally be chosen. If I just do this, maybe he'll see me.

And then she has a fourth son. And something changes. She names him Judah. And she says, "This time I will praise the Lord." That's Genesis chapter twenty-nine, verse thirty-five.

This time, it's not about Jacob. It's not about earning his love. This time, I'll just praise God.

And here's the beautiful part. It was through Judah, that fourth son, that King David would come. And eventually Jesus. The unchosen woman became the mother of the line that led to the Savior.

Picture a woman who spent her whole life trying to win her mother's approval. Her brother was the golden child. She got straight A's, became a nurse, called every Sunday. And it never seemed to be enough. And in her forties, after a lot of counseling, she finally said, I'm going to stop trying to make her see me. God already does. And she said it was like setting down a heavy bag she didn't know she was carrying.

So here's what I'd love for you to take with you this week.

First, God sees you. The Lord saw Leah. He sees you too. You're not invisible to Him.

Second, notice when you're trying to earn love. Are you doing things just to finally be chosen? Name it.

Third, say, this time I'll praise the Lord. Shift your focus from winning someone else's approval to resting in God's.

Fourth, it's okay to grieve. Being unchosen hurts. Leah's pain was real. Talk to God about it. Talk to a counselor if it's deep.

And fifth, your story isn't over. Leah didn't know her son would lead to Jesus. God's doing things through your life that you can't see yet.

You may have felt like the second choice your whole life. But to God, you were never second. You're seen. You're chosen. You're His.
"""),
        rec("08", "When You're Burned Out", "Burnout", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/facing_08a.c7fb7a4cc22c.mp3", "https://holysteps.org/sermon-audio/facing_08b.47a59421673d.mp3"), """
You used to love it. Your job, your ministry, being a parent, caring for others. You used to have energy and ideas and patience. And now you're just... empty. You dread Monday on Sunday afternoon. Little things make you snap. You feel numb, cynical, and tired all the time. And you feel guilty, because you're supposed to care, and right now you can't find it. If that's you, you might be burned out. And Jesus has something to say to you.

In Mark chapter six, Jesus sent His twelve disciples out two by two to preach and heal. And they came back excited and exhausted. They told Jesus everything they'd done. And it was a lot. People everywhere were pressing in.

And here's what Jesus said. "Come away into a deserted place, and rest awhile." And then Mark adds this. "For there were many coming and going, and they had no leisure so much as to eat." That's Mark chapter six, verse thirty-one.

They didn't even have time to eat. And Jesus said, come away. Rest awhile.

Jesus was the one telling them to stop. Not because the work didn't matter. The work mattered a lot. People needed them. But Jesus knew you can't keep pouring out forever without being refilled.

And Jesus lived this way Himself. Luke tells us, "But he withdrew himself into the desert, and prayed." That's Luke chapter five, verse sixteen. Crowds were coming to Him for healing. And He kept stepping away to be alone with the Father.

If the Son of God needed to step away, so do you.

Burnout is real. It's not just being tired. It's exhaustion, feeling detached or cynical about the thing you used to care about, and feeling like nothing you do makes a difference. It often comes from too much for too long without enough rest or support.

And Jesus' invitation still stands. "Come to me, all you who labor and are heavily burdened, and I will give you rest. Take my yoke upon you, and learn from me, for I am gentle and lowly in heart; and you will find rest for your souls." That's Matthew chapter eleven, verses twenty-eight and twenty-nine.

Rest for your souls. Not just a nap. Rest for your soul.

Picture a nurse who'd worked ten years in an intensive care unit. She loved her patients. But after a really hard stretch, she started feeling nothing. She dreaded every shift. She snapped at her family. She felt like a fraud. She finally talked to her manager and her doctor. She took some time off. She started seeing a counselor. She set limits on extra shifts. She started protecting one day a week for rest and worship. And slowly, she found her compassion again. She said, I thought I'd lost my heart for this. I'd just run out of fuel.

So here's what I'd love for you to hold onto.

First, burnout doesn't mean you don't care. It usually means you've cared for too long without being refilled.

Second, come away and rest awhile. Take the break. Use the vacation days. Protect a day each week. Jesus told His friends to.

Third, withdraw and pray. Find a quiet place, even for ten minutes a day, to be alone with God.

Fourth, set limits. Say no to some extra things. Ask for help. Talk to your boss or the people you serve about what's realistic.

And fifth, get support. If burnout has turned into depression, constant dread, or physical symptoms, talk to your doctor or a counselor.

You don't have to keep running on empty. Jesus is gentle and lowly in heart. Come away with Him. Rest awhile. And find your soul again.
"""),
        rec("09", "When Everything Is Too Much", "Stress and overwhelm", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/facing_09a.8348940a9750.mp3", "https://holysteps.org/sermon-audio/facing_09b.c23b173c3176.mp3"), """
Some seasons, it's not one thing. It's everything. The car breaks down the same week your kid gets sick, your boss piles on more work, your mom calls with bad news, and the bills come due. And you're standing in the middle of it thinking, I can't. I can't do all of this. If that's where you are, I want to tell you about the worst day of David's life before he became king.

In First Samuel chapter thirty, David and his men came home to a town called Ziklag, where their families lived. And they found it burned to the ground. And their wives and children had been carried away by raiders.

Everything. Gone. In one day.

And the Bible says David and his men wept until they had no more strength to weep.

And then it got worse. David's own men, the ones who'd followed him for years, turned on him. They were so grief stricken that they started talking about stoning him.

His family gone. His home burned. His friends turning on him. That's overwhelm.

And then there's this sentence. "David was greatly distressed, for the people spoke of stoning him... but David strengthened himself in the Lord his God." That's First Samuel chapter thirty, verse six.

Greatly distressed. But David strengthened himself in the Lord.

He didn't pretend he wasn't overwhelmed. He was greatly distressed. But in the middle of it, he turned to God. And then he asked God what to do. And God told him to go after the raiders. And David and his men got every single person back. Nothing was missing.

David also wrote a psalm for overwhelming days. "From the end of the earth, I will call to you, when my heart is overwhelmed. Lead me to the rock that is higher than I." That's Psalm sixty-one, verse two.

When my heart is overwhelmed, lead me to the rock that's higher than I. When everything feels too big, you need something bigger to stand on.

Now, stress is part of life. But constant overwhelm takes a real toll. It can wreck your sleep, your mood, your body. So along with prayer, it helps to do some practical things. Break the pile into one next step. Write down everything that's on you, then pick just one thing to do today. Ask for help with the rest. Move your body. Breathe slowly. And get some sleep.

Picture a single dad who was juggling two jobs, a sick kid, and a car that wouldn't start. One night he sat in the parking lot and just stared at the steering wheel. He couldn't think straight. And he prayed, God, it's too much. Lead me to the rock. And then he did one thing. He called his brother and asked for help with the car. Then he made a list. The next morning, he did one thing on it. Then the next. It didn't all get fixed in a day. But the panic loosened its grip once he stopped trying to carry everything at once.

So here's what I'd love for you to hold onto.

First, it's okay to be greatly distressed. David was. Admit it to God.

Second, strengthen yourself in the Lord. Read a psalm. Pray one honest sentence. Remember times God came through before.

Third, ask God for the next step. David asked God what to do. You don't need the whole plan, just the next step.

Fourth, break it down. Write everything down. Pick one thing for today. Ask for help with the rest.

And fifth, take care of your body. Sleep, food, movement, breathing. And if stress has been crushing you for weeks, talk to your doctor or a counselor.

When everything is too much, you don't have to hold it all. Call out from the end of the earth. God will lead you to the rock that's higher than you.
"""),
        rec("10", "When the Future Scares You", "Fear", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/facing_10a.1a4914f0078d.mp3", "https://holysteps.org/sermon-audio/facing_10b.bb7ccb231d9f.mp3"), """
What scares you about the future? Maybe it's money. Retirement. Your health. Your kids' future. A big change coming. A diagnosis you're waiting on. A world that feels more and more uncertain. And you lie awake running scenarios. What if, what if, what if. If the future scares you, I want to tell you about a man God asked to walk into the unknown.

His name was Abram, later Abraham. He was seventy-five years old. Settled. Comfortable. And God spoke to him and said, leave your country, your relatives, and your father's house, and go to the land I'll show you.

I'll show you. Not, here's the map. Not, here's the plan. Just, go, and I'll show you.

And the book of Hebrews tells us what Abraham did. "By faith, Abraham, when he was called, obeyed to go out to the place which he was to receive for an inheritance. He went out, not knowing where he went." That's Hebrews chapter eleven, verse eight.

He went out, not knowing where he went.

That's the future for all of us, isn't it? We don't actually know. We pretend we do. We make plans. But none of us knows what next year holds. And that can be terrifying.

But Abraham didn't go alone. God went with him. And along the way, God kept His promises. Not always on Abraham's timeline. But faithfully.

Moses told Joshua something that fits right here. "The Lord himself is who goes before you. He will be with you. He will not fail you nor forsake you. Don't be afraid. Don't be discouraged." That's Deuteronomy chapter thirty-one, verse eight.

He goes before you. God is already in your future. He's already in next year. Already at the appointment. Already in the retirement years. He's not waiting for you to get there. He's there.

And David gave us a short prayer for scared moments. "When I am afraid, I will put my trust in you." That's Psalm fifty-six, verse three.

Notice, he says when, not if. Fear will come. And when it does, we can choose where to put our trust.

Picture a woman waiting on biopsy results. Every hour feels like a week. Her mind keeps running to the worst outcome. And she finds herself saying Psalm fifty-six three over and over. When I am afraid, I will trust in You. She also calls her friend, who sits with her. And she goes on a walk each day instead of searching the internet for worst cases. Whatever the results, she says, I know Someone's already there ahead of me.

Fear about the future is normal. But if fear is constant, keeps you from living your life, or comes with panic, please talk to your doctor or a counselor. Anxiety is very treatable.

So here's what I'd love for you to hold onto.

First, nobody knows the future. Not you. Not anyone. But God does. And He's already there.

Second, God goes before you. Picture Him already standing in next month, next year. Waiting for you.

Third, pray the short prayer. When I am afraid, I will trust in You. Say it as often as you need to.

Fourth, take the next step you can see. Abraham didn't know the destination. He just took the next step. Do the same.

And fifth, limit the what-ifs. Stop searching for worst cases. Write your fears down, pray over them, and then do something in the present.

The future is unknown. But you're not walking into it alone. The God who led Abraham is going before you too.
"""),
        rec("11", "When You Can't Stop Replaying It", "Overthinking", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/facing_11a.e40eb89f4036.mp3", "https://holysteps.org/sermon-audio/facing_11b.4edee1b254b7.mp3"), """
Do you ever replay a conversation over and over? What you said. What they said. What you should have said. What they meant by that look. Or you run through a future conversation fifty times before it even happens, rehearsing every possible way it could go wrong. Your brain just won't let it go. And it's exhausting. If you're an overthinker, I want to tell you about a night when Jacob couldn't stop replaying and rehearsing.

Years earlier, Jacob had cheated his brother Esau out of his blessing. Esau was so angry he wanted to kill him. So Jacob ran away and stayed gone for twenty years.

Now, God tells Jacob it's time to go home. And Jacob hears that Esau is coming to meet him. With four hundred men.

And Jacob's mind starts spinning. The Bible says, "Then Jacob was greatly afraid and was distressed." That's Genesis chapter thirty-two, verse seven.

So what does he do? He overthinks. He splits his family into two groups, so if Esau attacks one, the other can escape. He sends gift after gift ahead to soften Esau up. Goats. Sheep. Camels. Cows. Donkeys. And he rehearses his speech. He tells his servants exactly what to say.

And that night, he can't sleep. He sends everyone across the river. And the Bible says, "Jacob was left alone, and wrestled a man there until the breaking of the day." That's Genesis chapter thirty-two, verse twenty-four.

He spent the whole night wrestling. And it turned out he was wrestling with God. And at the end of it, God blessed him and gave him a new name.

And then the next morning, the moment he'd been dreading. He sees Esau coming. Four hundred men. And Jacob bows down seven times.

And here's what happened. "Esau ran to meet him, embraced him, fell on his neck, kissed him, and they wept." That's Genesis chapter thirty-three, verse four.

All that fear. All that planning. All that rehearsing. And his brother ran and hugged him.

That's often how overthinking works. Our minds build the worst possible version. And reality, even when it's hard, is often not as bad as the movie in our heads.

Paul gives us a way to handle runaway thoughts. He talks about "bringing every thought into captivity to the obedience of Christ." That's Second Corinthians chapter ten, verse five. Taking thoughts captive. Catching them. Questioning them. Not just letting them run.

And he tells us what to think about instead. "Whatever things are true, whatever things are honorable, whatever things are just, whatever things are pure, whatever things are lovely, whatever things are of good report; if there is any virtue, and if there is any praise, think about these things." That's Philippians chapter four, verse eight.

Whatever is true. Not whatever is possible. Whatever is true.

Picture a young woman who sent a text to a friend and didn't hear back for hours. And in her head, the friend was mad, the friendship was over, she'd said something wrong. She replayed every conversation for a week. Then her friend texted back. Sorry, my phone died. Want to get lunch? She laughed and cried at the same time. And she started practicing a question every time her mind spiraled. What do I actually know is true right now?

So here's what I'd love for you to hold onto.

First, notice the replay. When your mind starts looping, name it. I'm overthinking again.

Second, ask, what's true? Not what might be true. What do I actually know?

Third, take the thought captive. Write it down. Look at it. Pray over it. Then decide whether it deserves your attention.

Fourth, wrestle with God, not just with your thoughts. Jacob's long night became a blessing when he wrestled with God. Bring your spinning mind to Him in prayer.

And fifth, get help if it won't stop. If overthinking is keeping you up, wrecking your peace, or tied to anxiety or past hurts, a counselor can teach you tools that really help.

The conversation you're dreading might end in a hug. And even if it doesn't, God will be there. You don't have to rehearse your whole life in your head. Think on what's true.
"""),
        rec("12", "When Anger Takes Over", "Anger", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/facing_12a.8a27b1e436d4.mp3", "https://holysteps.org/sermon-audio/facing_12b.65c4f26c559f.mp3"), """
Have you ever said something in anger you can't take back? Yelled at your kids. Slammed a door. Sent a text you regret. Said something to your spouse that you'd never say if you were calm. Anger comes so fast. One second you're fine, and the next, it's like something else is driving. And afterward, you feel ashamed. If anger has been taking over in your life, I want to show you the very first time the Bible talks about anger. And what God said about it.

It's in Genesis chapter four. Adam and Eve had two sons, Cain and Abel. Both brought offerings to God. God accepted Abel's offering, but not Cain's. And Cain got really angry.

And here's what I love. Before Cain did anything, God came to him. And God asked him some questions. "Why are you angry? Why has the expression of your face fallen? If you do well, won't it be lifted up? If you don't do well, sin crouches at the door. Its desire is for you, but you are to rule over it." That's Genesis chapter four, verses six and seven.

Why are you angry? God didn't yell at Cain. He asked him to stop and look at his anger. What's underneath this?

And then He warned him. Sin is crouching at the door. Like an animal waiting to pounce. It wants you. But you're supposed to rule over it.

God was giving Cain a chance. Feel the anger. But don't let it take over. Rule over it.

And Cain didn't listen. He let the anger rule him. And he killed his brother.

Anger itself isn't always wrong. Sometimes it's a right response to injustice or hurt. But anger is like fire. It can warm a house, or burn it down. What matters is who's in charge.

James gives some really practical advice. "So, then, my beloved brothers, let every man be swift to hear, slow to speak, and slow to anger; for the anger of man doesn't produce the righteousness of God." That's James chapter one, verses nineteen and twenty.

And Proverbs says, "A fool vents all of his anger, but a wise man brings himself under control." That's Proverbs chapter twenty-nine, verse eleven.

Here are some things that really help with anger. Notice the early signs in your body. Tight jaw. Hot face. Clenched fists. Racing heart. When you notice them, pause. Step away if you can. Say, I need a few minutes. Breathe slowly. Walk. Then come back when you're calmer. And ask God's question. Why am I angry? Often, underneath anger is hurt, fear, or exhaustion.

Picture a dad who yelled a lot. His father yelled too. And he swore he'd be different, but there he was, red-faced in the kitchen over spilled milk. One night his little girl said, Daddy, you scare me. And it broke him. He started seeing a counselor. He learned to notice his body heating up. He started saying, I'm getting angry, I'm going to step outside for a minute. His kids thought it was funny at first. Then they started doing it too. And slowly, the yelling stopped.

If your anger has ever turned into hurting someone, or you're scared you might, please get help right away. Talk to a counselor or your doctor. And if someone else's anger is putting you in danger, you can call the National Domestic Violence Hotline at one, eight hundred, seven nine nine, seven two three three, or nine one one in an emergency.

So here's what I'd love for you to hold onto.

First, ask God's question. Why am I angry? Look underneath. Hurt? Fear? Tired? Embarrassed?

Second, notice the early signs. Learn what anger feels like in your body before it explodes.

Third, step away and breathe. It's okay to say, I need a minute. Come back when you're calm.

Fourth, be slow to speak. Wait before you answer. Most regret comes from what we say in the first ten seconds.

And fifth, get help. A counselor can teach you tools that really work. Ruling over anger is possible.

Anger is crouching at the door. But you don't have to open it. With God's help, you can rule over it.
"""),
        rec("13", "When You Can't Sleep", "Trouble sleeping", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/facing_13a.43b23aae849e.mp3", "https://holysteps.org/sermon-audio/facing_13b.b4079da50c38.mp3"), """
It's two in the morning. Again. You're staring at the ceiling. Your mind won't shut off. You keep going over tomorrow's to-do list. That conversation from last week. The bills. The what-ifs. You check the clock. Two-fifteen. You do the math on how much sleep you'll get if you fall asleep right now. Which makes you more anxious. Which makes it harder to sleep. If you've ever been stuck in that loop, I want to talk to you tonight.

There's a little detail in the book of Esther that I love. Esther chapter six starts with this. "On that night, the king couldn't sleep." That's Esther chapter six, verse one.

The most powerful man in the world. With every comfort you could imagine. Couldn't sleep.

So he asked his servants to bring him the book of records, the history of what had happened in his kingdom, and read it to him. Kind of like a medieval way of reading something boring to fall asleep.

And while they were reading, they came across a story about a man named Mordecai, who'd saved the king's life by uncovering a plot against him years earlier. And he'd never been rewarded. And that sleepless night set off a chain of events that saved the entire Jewish people.

God used a sleepless night.

I'm not saying every sleepless night has a big purpose. Sometimes it's just stress. But it reminds me that even when we're awake and worried, God's still working. He's not asleep.

Psalm one twenty-one says, "Behold, he who keeps Israel will neither slumber nor sleep." That's Psalm one hundred twenty-one, verse four. God doesn't sleep. Which means you don't have to stay awake to keep everything under control. He's got the night shift.

And Psalm four says something beautiful. "In peace I will both lay myself down and sleep, for you, Lord alone, make me live in safety." That's Psalm four, verse eight. And Psalm one twenty-seven says that God "gives sleep to his loved ones." That's Psalm one hundred twenty-seven, verse two. Sleep is a gift. Not something you have to earn by finishing everything first.

Now let me share some things that really help, because sleep matters so much for your mental health. If insomnia has been going on for weeks or months, the treatment doctors usually recommend first isn't a pill. It's a kind of therapy called CBT for insomnia. It teaches your brain and body to sleep again, and it often works really well. Ask your doctor about it.

And there are some things from that approach you can start tonight. Get up at the same time every morning, even after a bad night. Use your bed just for sleep, not for scrolling or working or worrying. And if you've been lying there awake for a while, maybe fifteen or twenty minutes, get up. Go to another room. Do something calm and boring in low light. Read something dull. Pray. Then go back to bed when you feel sleepy. That helps your brain stop connecting your bed with lying awake.

Also, try putting your phone in another room. Write down tomorrow's worries on paper before bed, so your mind doesn't have to hold them. And try slowing your breathing as you lie down. In slowly, out even slower.

And you can pray as you lie down. Just hand it all over. God, I'm putting tomorrow in Your hands. You're awake. I don't have to be.

Picture a dad who's been sleeping three or four hours a night since his business started struggling. He'd lie there doing math. And one night his wife suggested he try writing everything down on a notepad by the bed. Then praying over the list. Then saying out loud, God, You've got the night shift. It felt silly. But over a few weeks, combined with getting up at the same time every day and finally talking to his doctor, his sleep slowly came back.

So here's what I'd love for you to take with you this week.

First, God's awake. He neither slumbers nor sleeps. You don't have to keep watch over your whole life all night.

Second, write down the worries. Get them out of your head and onto paper before bed. Then pray over them.

Third, protect your bed. Use it for sleep. If you're lying awake a long time, get up and do something calm until you're sleepy.

Fourth, keep the same wake-up time. Even after a rough night. It helps reset your body clock.

And fifth, if it keeps going, get help. Talk to your doctor. Ask about therapy for insomnia. You deserve rest.

Tonight, when you lie down, say it with David. In peace I will lie down and sleep. For You alone, Lord, make me live in safety.
"""),
        rec("14", "When the Past Won't Let You Sleep", "Trauma and painful memories", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/facing_14a.611fccc52c25.mp3", "https://holysteps.org/sermon-audio/facing_14b.82839d1f0496.mp3"), """
Some memories don't stay in the past. They come back in nightmares. In flashbacks. In the way your body tenses when someone raises their voice, or when you smell a certain smell, or hear a certain song. You might be safe now. But your mind and body don't always feel it. If something terrible happened to you, whether it was abuse, violence, an accident, war, or losing someone suddenly, I want you to know something. What you're feeling makes sense. And healing is possible.

Joseph knew what it was like to carry painful memories. His own brothers threw him in a pit and sold him as a slave. He was taken to a foreign country. Falsely accused. Thrown in prison. Forgotten. Years of trauma.

And then, God raised him up. He became second in command over Egypt. He got married. And he had two sons.

And look at the names he gave them. "Joseph called the name of the firstborn Manasseh, 'For,' he said, 'God has made me forget all my toil, and all my father's house.' The name of the second, he called Ephraim: 'For God has made me fruitful in the land of my affliction.'" That's Genesis chapter forty-one, verses fifty-one and fifty-two.

God has made me forget my toil. And God has made me fruitful in the land of my affliction.

Now, I don't think Joseph literally forgot what happened. Later in his story, when he saw his brothers again, he wept so loudly the whole palace heard him. The pain was still there. But it wasn't running his life anymore. The memories lost their grip.

And notice the second name. Fruitful in the land of my affliction. Not after leaving the place of pain. In it. Healing and good things grew right there.

The Bible says this about God. "He heals the broken in heart, and binds up their wounds." That's Psalm one forty-seven, verse three.

Binds up their wounds. Like a doctor carefully wrapping an injury. Healing from trauma is often slow and careful like that.

Here's something important to know. Trauma can change how your brain and body respond to danger. That's why you might be jumpy, have nightmares, avoid reminders, or feel numb. That's not weakness. That's your body trying to protect you. And there are treatments that really help, especially therapies designed for trauma, with a trained counselor. Many people who've been through terrible things find real relief.

Picture a man who served in the military. Years later, he still couldn't sleep through the night. Fireworks sent him under the table. He drank to numb it. His wife finally convinced him to see a counselor who specialized in trauma. It was hard work. But over time, the nightmares came less often. He started sleeping. He told his pastor, I used to think God couldn't touch those memories. Now I'm learning He's been binding up the wounds the whole time.

If you're in danger right now, or someone is hurting you, please call nine one one. If memories are bringing thoughts of ending your life, call or text nine eight eight.

So here's what I'd love for you to hold onto.

First, your reactions make sense. Nightmares, flashbacks, jumpiness, numbness. They're common after trauma. You're not crazy.

Second, God binds up wounds. He's gentle with what's been broken. Bring your memories to Him, even the ones you can't say out loud.

Third, you can be fruitful in the land of your affliction. Good things can grow even where the pain happened.

Fourth, get trauma-informed help. Look for a counselor trained in trauma therapy. It's one of the most effective things you can do.

And fifth, go gently. Healing takes time. Celebrate small steps. A good night's sleep. A calmer day.

The past may still visit at night. But it doesn't have to stay. The God who made Joseph fruitful is binding up your wounds too.
"""),
        rec("15", "When You're Fighting Addiction", "Addiction", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/facing_15a.8fec6296e098.mp3", "https://holysteps.org/sermon-audio/facing_15b.c7af81227349.mp3"), """
Have you ever felt like something had control of you that you couldn't break? A drink. A pill. Gambling. Porn. Food. Your phone. Anger. And you've tried. You've promised yourself. You've promised others. And every time, it pulls you back. And you start to wonder if this is just who you are now. If you'll always be chained to it. There's a man in the Gospels who was living among the tombs. And Jesus came all the way across a lake to find him.

In Mark five, Jesus and His disciples crossed the Sea of Galilee to a region called the Gerasenes. And as soon as Jesus got out of the boat, a man came running out of the tombs. He was possessed by unclean spirits. The Bible says he lived among the graves. People had tried to restrain him with chains, but he'd break them. Night and day, he'd cry out and cut himself with stones.

He was isolated. Out of control. Hurting himself. Living among the dead. Everyone had given up on him.

And Jesus came anyway. He crossed a lake in a storm to get to this one man.

Jesus set him free. He cast out the spirits. And when the people from the nearby town came out, they found the man "sitting, clothed, and in his right mind." That's Mark chapter five, verse fifteen.

Sitting. Calm. Clothed. Dignity restored. In his right mind. Peace.

Now, I want to be careful. Addiction isn't the same as what that man had. But a lot of people in recovery say addiction feels like being chained to something stronger than they are. And Jesus' power to set people free is real.

And notice what Jesus said next. The man begged to go with Jesus. But Jesus said, "Go to your house, to your friends, and tell them what great things the Lord has done for you, and how he had mercy on you." That's Mark chapter five, verse nineteen.

Go home. Tell your story. Your freedom can help someone else.

Recovery usually doesn't happen in one dramatic moment. For most people, it's a process. It involves God's help and other people's help. Support groups. Counselors. Doctors. Sometimes medicine or treatment programs. Sponsors. Honest friends. All of those can be how God sets people free.

If you're struggling with substance use, you can call the national helpline at one, eight hundred, six six two, four three five seven. That's one, eight hundred, six six two, HELP. It's free, confidential, and open all day and night. They can help you find treatment near you.

And if you relapse, that doesn't erase your progress. Many people relapse on the road to recovery. Get back up. Call your support. Keep going.

Picture a man who drank every day for fifteen years. He lost his marriage, his job, almost everything. He felt like he was living among the tombs. And one night, at the bottom, he prayed, God, I can't break this. And the next morning, he walked into a recovery meeting. He's been sober for six years now. And he goes back to that same meeting every week, to tell his story to the new guys who walk in shaking. Go home and tell them what the Lord has done.

So here's what I'd love for you to take with you this week.

First, Jesus comes to the tombs. He's not afraid of your darkest place. He'll cross a storm to get to you.

Second, freedom is possible. Clothed and in your right mind. That can be you.

Third, get real help. Meetings. A counselor. A doctor. A treatment program. The helpline. God works through people.

Fourth, if you slip, get back up. Relapse isn't the end. Call your support and keep going.

And fifth, tell your story. Your freedom might be what gives someone else hope.

Whatever's had you chained, it doesn't have to be the end of your story. Jesus is still crossing the lake. And He's coming for you.
"""),
        rec("16", "When Your Heart Is Broken", "Heartbreak", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/facing_16a.926e33c005cd.mp3", "https://holysteps.org/sermon-audio/facing_16b.e3ab3c125ccc.mp3"), """
Breakups hurt. Divorce hurts. Being left hurts in a way that's hard to explain to anyone who hasn't felt it. You lose a person. You lose a future you'd pictured. You lose the version of yourself who was loved by them. And everywhere you go, there are reminders. A restaurant. A song. Their side of the closet. If your heart's broken right now, I'm so sorry. I want you to hear what God says to people whose hearts are in pieces.

Psalm thirty-four says this. "The Lord is near to those who have a broken heart, and saves those who have a crushed spirit." That's Psalm thirty-four, verse eighteen.

Near. Not far away, waiting for you to get over it. Near. Right next to the broken heart.

There's a passage in Isaiah where God speaks to His people like a woman who's been abandoned. Listen to how tender it is. God says, don't be afraid, for you won't be ashamed. You'll forget the shame of your youth. For your Maker is your husband.

And then He says, the Lord has called you as a wife forsaken and grieved in spirit. God knows exactly what it feels like. Forsaken. Grieved in spirit. He names it.

And then this promise. "For the mountains may depart, and the hills be removed; but my loving kindness will not depart from you, and my covenant of peace will not be removed." That's Isaiah chapter fifty-four, verse ten.

The mountains might move. People might leave. But My love won't depart from you.

When someone leaves, it can make you feel like you're unlovable. Like if they didn't want you, maybe nobody will. But your worth was never based on whether they stayed. God's love for you doesn't leave when someone else does.

Heartbreak can feel a lot like grief, because it is grief. And it can bring sadness, trouble sleeping, trouble eating, and replaying everything. That's normal for a while. Give yourself time.

Picture a woman whose husband told her, after twelve years, that he didn't love her anymore. He moved out the next week. She felt like the ground disappeared. She couldn't eat. She couldn't focus at work. She kept checking his social media. And her friend gently took her phone, deleted the app, and said, you need to stop watching him and start taking care of you. They went on walks every evening. She started seeing a counselor. She went to a divorce recovery group. And slowly, she started building a life that was hers. A year later she said, I didn't think I'd survive it. But God really was near the brokenhearted. I felt Him in my friends.

If heartbreak has turned into weeks of not functioning, hopelessness, or thoughts of not wanting to live, please talk to a counselor or your doctor. And call or text nine eight eight if you're thinking about ending your life.

So here's what I'd love for you to hold onto.

First, God is near the brokenhearted. Say it to yourself. He's near me right now.

Second, your worth didn't leave with them. Someone leaving doesn't make you unlovable. God's love hasn't moved.

Third, stop watching. Mute, unfollow, or delete what keeps the wound open. Give your heart room to heal.

Fourth, let people in. Walks with friends. A support group. A counselor. You don't have to grieve this alone.

And fifth, take it one day at a time. Eat something. Sleep when you can. Move your body. Pray. Small things help you heal.

The mountains may move. But His loving kindness won't depart from you. Your heart is broken. But you are still deeply loved.
"""),
        rec("17", "When You Compare Yourself to Others", "Comparison", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/facing_17a.31b716c9f903.mp3", "https://holysteps.org/sermon-audio/facing_17b.4eef0af55b43.mp3"), """
Do you ever find yourself scrolling and feeling worse with every post? Someone's vacation. Someone's new house. Someone's perfect-looking family. Someone's promotion. Someone's body. And you didn't even want those things five minutes ago. But now you feel behind. Like everyone's life is moving forward except yours. Comparison is one of the quietest thieves of joy. And there's a moment between Jesus and Peter that speaks right to it.

It happens at the very end of the Gospel of John. After Jesus rose from the dead, He met Peter on a beach. And this is the conversation where Jesus restored Peter after he'd denied Him three times. Do you love Me? Feed My sheep. It's beautiful.

And then Jesus tells Peter something heavy. He tells him that when he's old, someone else will lead him where he doesn't want to go. He was hinting at how Peter would die for his faith.

And what does Peter do? He turns around and sees John, another disciple, walking behind them. And he asks Jesus, "Lord, what about this man?" That's John chapter twenty-one, verse twenty-one.

What about him?

Isn't that so human? Jesus just told Peter something huge about his own life. And Peter's first instinct is to compare. Okay, but what's going to happen to him? Is his road going to be easier? Does he get a better deal?

And Jesus answers, "If I desire that he stay until I come, what is that to you? You follow me." That's John chapter twenty-one, verse twenty-two.

What is that to you? You follow Me.

That's not harsh. It's freeing. Jesus is saying, his story is his story. Yours is yours. Keep your eyes on Me.

Comparison always looks sideways. At somebody else's road. Somebody else's blessings. Somebody else's pace. And while you're looking sideways, you stop seeing your own path. And you stop seeing Jesus walking right in front of you.

Paul says something in Galatians that fits here. He says each person should test their own work, and then they'll have reason to boast in themselves, and not in comparing themselves to someone else.

And here's the thing about what we compare. We compare our behind-the-scenes to everybody else's highlight reel. We see their best moments. We live our ordinary ones.

Picture a woman in her thirties who felt like she was falling behind every single one of her friends. Married. Kids. Houses. And she was still single, renting, and working a job she didn't love. Every time she opened social media, she felt that sinking feeling. And one day she realized she'd spent so much time looking at their lives that she wasn't living hers. So she took a break from the apps for a month. She started writing down three things she was thankful for every night. She took a pottery class she'd always wanted to try. And she said that month, she finally stopped asking, what about them? And started asking, Jesus, what do You have for me?

So here's what I'd love for you to take with you this week.

First, notice when you're asking, what about them? Catch yourself in the comparison.

Second, hear Jesus' answer. What is that to you? You follow Me. Say it to yourself when comparison starts.

Third, limit the highlight reels. If certain apps or accounts make you feel worse, take a break. Mute them. Protect your heart.

Fourth, count your own gifts. Write down three things you're thankful for every night. It trains your eyes to see your own blessings.

And fifth, celebrate others on purpose. When someone else gets something good, congratulate them sincerely. It breaks comparison's grip.

Your road isn't supposed to look like anybody else's. Jesus has something for you. Stop looking sideways. Follow Him.
"""),
        rec("18", "When the Pain Doesn't Go Away", "Living with pain or illness", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/facing_18a.4a22d18a2ff8.mp3", "https://holysteps.org/sermon-audio/facing_18b.b3a095c5ed27.mp3"), """
Living with pain that doesn't go away is a kind of suffering most people don't see. Chronic illness. Back pain. Migraines. An autoimmune disease. Fatigue that never lifts. You wake up hurting and go to bed hurting. You've seen doctor after doctor. You've tried everything. And people say, you look fine. Or, have you tried yoga? And you're tired of explaining. If you live with pain or illness, I want to tell you about a woman who spent twelve years looking for healing.

Mark tells us about her. "A certain woman who had a discharge of blood for twelve years, and had suffered many things by many physicians, and had spent all that she had, and was no better, but rather grew worse." That's Mark chapter five, verses twenty-five and twenty-six.

Twelve years. Many doctors. All her money. And she was getting worse.

And in her culture, her condition made her ceremonially unclean. So she was also isolated. People avoided her. She probably hadn't been hugged in twelve years.

Then she heard about Jesus. And she thought, if I just touch His clothes, I'll be healed. So she pushed through a crowd, came up behind Him, and touched the edge of His cloak. And she was healed immediately.

And Jesus stopped. He asked, who touched Me? She was terrified. She came forward trembling, fell at His feet, and told Him the whole truth.

And Jesus said, "Daughter, your faith has made you well. Go in peace, and be cured of your disease." That's Mark chapter five, verse thirty-four.

Daughter. After twelve years of being avoided, Jesus called her family. He didn't just heal her body. He restored her dignity.

Now, I have to be honest with you. Not everyone gets healed the way she did, in this life. Some people pray for years and still live with pain. That's not because their faith is too small. Paul prayed three times for God to take away what he called a thorn in his flesh. And God said, My grace is sufficient for you.

And Paul wrote something that's helped a lot of people who live with pain. "Therefore we don't faint, but though our outward person is decaying, yet our inward person is renewed day by day." That's Second Corinthians chapter four, verse sixteen.

Your body might be struggling. But your inner self can be renewed every single day.

And one day, the Bible promises, God will wipe every tear and there will be no more pain. That's Revelation chapter twenty-one, verse four.

Living with chronic pain or illness also affects your mental health. It's very common to feel depressed, anxious, or isolated. That's not weakness. Getting help for your mood is part of caring for your whole self. Many people find real help from a pain specialist, a counselor who understands chronic illness, support groups, and learning to pace their days.

Picture a woman who's lived with chronic pain for fifteen years. Some days she can barely get out of bed. She lost friends who didn't understand. She felt like a burden. Then she joined an online support group for people with her condition. For the first time, people got it. She started working with a counselor who taught her how to pace her energy and manage the hard days. Her pain didn't go away. But she stopped feeling so alone in it. And she says, God hasn't taken the thorn, but He's given me grace every single morning.

So here's what I'd love for you to hold onto.

First, Jesus sees you. In a crowd of people, He stopped for the woman who'd suffered for twelve years. He sees your pain.

Second, you're His son or daughter. Your illness doesn't make you less valuable or less loved.

Third, your inner self can be renewed daily. Even when your body is struggling, ask God each morning for grace for that day.

Fourth, find people who get it. Support groups, online communities, friends who listen without fixing. You don't have to be alone.

And fifth, care for your mind too. If you feel depressed or hopeless, talk to your doctor or a counselor. And if pain ever brings thoughts of ending your life, call or text nine eight eight.

The pain might not go away today. But you're not forgotten. Jesus calls you daughter, son. And one day, there will be no more pain. Until then, His grace is enough for this day.
"""),
        rec("19", "When Panic Hits", "Panic attacks", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/facing_19a.a97f7f79371d.mp3", "https://holysteps.org/sermon-audio/facing_19b.04f5efe6f11b.mp3"), """
Your heart starts racing for no reason. Your chest gets tight. You can't catch your breath. Your hands tingle. You feel dizzy, maybe like you're going to pass out, or even die. And everything in you screams, get out, get out now. And then, after a while, it passes. And you're left shaking and exhausted and scared it'll happen again. If you've ever had a panic attack, you know how terrifying it is. And you might be surprised to hear that someone in the Bible described something that sounds a lot like it.

It's in Psalm fifty-five. David wrote it during a time when he was being betrayed and attacked. And listen to how he describes what was happening inside him.

"My heart is severely pained within me. The terrors of death have fallen on me. Fearfulness and trembling have come on me. Horror has overwhelmed me." That's Psalm fifty-five, verses four and five.

Heart pounding. Terror. Trembling. Overwhelmed.

And then he says this. "Oh that I had wings like a dove! Then I would fly away, and be at rest." That's Psalm fifty-five, verse six.

I just want to get out of here. I want to fly away.

That's the feeling, isn't it? When panic hits, you want to escape. Anywhere but here.

And here's what I love. David didn't hide that. He wrote it down. And it's in the Bible. Which means God's not ashamed of your panic. He's not mad at you for feeling it. He let it be written into Scripture.

And then, later in that same psalm, David says, "As for me, I will call on God. The Lord will save me. Evening, morning, and at noon, I will cry out in distress. He will hear my voice." That's Psalm fifty-five, verses sixteen and seventeen. And near the end, "Cast your burden on the Lord, and he will sustain you." That's Psalm fifty-five, verse twenty-two.

He didn't fly away. He called out to God. And he found that God could hold him up.

Now let me say some practical things, because they help. A panic attack feels dangerous, but it isn't the thing itself that harms you. Your body's alarm system is going off when there's no real fire. It rises, it peaks, and it passes, usually within minutes. The first time it happens, it's wise to get checked by a doctor to rule out anything else. But once you know what it is, you can learn to ride it out.

One thing that helps a lot is slowing your breathing. Breathe in slowly through your nose while you count to four. Then breathe out even slower, through your mouth, while you count to six or eight. A long, slow breath out tells your body it's safe. Do it again. And again.

Another thing is grounding. Look around and name five things you can see. Four things you can touch. Three things you can hear. It pulls your mind back into the room.

And if panic attacks keep happening, talk to a doctor or counselor. There are treatments that really work, including a kind of therapy that teaches you how to stop being afraid of the panic itself.

You can even pray while you breathe. Breathe in, the Lord is with me. Breathe out, I am not alone.

Remember when Jesus was asleep in the boat during a terrible storm? The disciples were sure they were going to die. And He stood up and said to the wind and the waves, "Peace! Be still!" That's Mark chapter four, verse thirty-nine. And everything went calm. He can speak peace to the storm inside you too.

Picture a college student who started having panic attacks before every exam. She thought she was going crazy. She thought she was having a heart attack the first time and ended up in the ER. When the doctor told her it was panic, she was embarrassed. But she started seeing a counselor on campus. She learned the breathing. She learned to say to herself, this is panic, it will pass. And she started praying Psalm fifty-five. She still gets anxious sometimes. But the attacks lost their power over her.

So here's what I'd love for you to take with you this week.

First, you're not crazy, and you're not weak. Panic is something a lot of people experience. David described it. God understands it.

Second, it will pass. Remind yourself in the middle of it. This feels awful, but it can't last forever.

Third, slow your breath. In for four. Out for six or eight. Practice it when you're calm so it's ready when you need it.

Fourth, pray while you breathe. Breathe in, the Lord is with me. Breathe out, I'm not alone.

And fifth, get help if it keeps happening. Talk to a doctor or counselor. Panic is very treatable.

When everything inside you is screaming, there's a voice that's bigger. Peace. Be still. He's in the boat with you.
"""),
        rec("20", "When You Just Had a Baby and Feel Like You're Drowning", "After having a baby", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/facing_20a.3ee722a85370.mp3", "https://holysteps.org/sermon-audio/facing_20b.385b8fe8539f.mp3"), """
You just had a baby. And everyone keeps telling you this is supposed to be the happiest time of your life. The cards say it. The relatives say it. The pictures online say it. But you're sitting in the dark at three in the morning, feeding a baby who won't stop crying, and you feel... nothing. Or worse than nothing. You feel scared. Numb. Like you're failing. Maybe you've even had thoughts that scare you. And you can't tell anybody, because what kind of mother feels like this? If that's you, I want you to hear something right now. You're not a bad mom. And you're not alone.

There's a woman in the Bible named Hagar. Her story is complicated. She was a servant in Abraham and Sarah's household. She had a son named Ishmael. And later, she and her little boy were sent away from the only home they knew. Out into the wilderness. With some bread and one skin of water.

And the water ran out.

Genesis twenty-one tells us she put her son under a bush. And she went and sat down a little way off. Because she couldn't bear to watch him suffer. And she lifted up her voice and wept.

That's a mother at the end of herself. Exhausted. Alone. No help. Crying in the wilderness.

And here's what God did. The Bible says, "God heard the voice of the boy." And an angel called to Hagar and said, "What troubles you, Hagar? Don't be afraid." That's Genesis chapter twenty-one, verse seventeen. And then this. "God opened her eyes, and she saw a well of water." That's Genesis chapter twenty-one, verse nineteen.

The well was already there. She just couldn't see it through the tears.

And years earlier, the first time Hagar was alone in the wilderness, God met her then too. And she gave God a name. She called Him, "You are a God who sees." That's Genesis chapter sixteen, verse thirteen.

The God who sees. He sees you. In that dark nursery at three in the morning. He sees you.

Now I want to talk plainly for a minute. A lot of new moms feel weepy and overwhelmed for the first week or two after having a baby. That's common. But when the sadness, the anxiety, the numbness, or the scary thoughts stick around longer than that, or get heavier, that can be postpartum depression or anxiety. It's real. It's a health condition, just like any other. It's nobody's fault. It's not a sign that you love your baby less, or that your faith is weak. And it's very treatable.

There are people whose whole job is helping moms through this. You can call or text the National Maternal Mental Health Hotline anytime, day or night. The number is one, eight three three, eight five two, six two six two. That's eight three three, TLC MAMA. It's free and confidential. And there's also Postpartum Support International, at one, eight hundred, nine four four, four seven seven three. Tell your doctor or your baby's doctor too. They ask about this because it's so common.

And if you ever have thoughts of harming yourself or your baby, or you feel confused, or you're seeing or hearing things that aren't there, that's an emergency. Call nine one one or nine eight eight right away. Getting help fast is the most loving thing you can do for both of you.

Picture a young mom who smiled through every visitor for three weeks. And then one afternoon her sister found her sitting on the bathroom floor, crying, saying, I don't think I can do this. Her sister didn't lecture her. She just held her. And then she sat right next to her while she called her doctor. That call was the well of water. It had been there the whole time.

Isaiah says something so tender about God. "He will gather the lambs in his arm, and carry them in his bosom. He will gently lead those who have their young." That's Isaiah chapter forty, verse eleven. Gently. That's how God leads new moms. Not with pressure. Gently.

So here's what I'd love for you to take with you this week.

First, God sees you. Say it out loud. You are a God who sees. He's not disappointed in you. He's right there in the dark with you.

Second, what you're feeling has a name, and it has help. Postpartum depression and anxiety are real and treatable. You don't have to push through alone.

Third, make one call. The hotline, your doctor, a friend. Just one. Let someone help you find the well.

Fourth, let people carry some of the load. Let someone else do a night feeding. Let someone bring dinner. Sleep when you can. Accepting help isn't failing.

And fifth, be gentle with yourself. God leads you gently. You can treat yourself that way too.

You're not a bad mom. You're a tired, hurting mom who's loved by a God who sees. And there's water in this wilderness. Let someone help you find it.
"""),
    ) }

    fun byId(id: String): SanctuaryJourney? = ALL.firstOrNull { it.id == id }

    /** Weekly (Kokoro) sermons that now have Joel's recording of the same topic: Kokoro id -> facing number. */
    private val JOEL_FOR = mapOf(
        "when_worry_wont_stop" to "01", "when_the_dark_days_come" to "02", "when_hope_feels_far" to "03",
        "when_you_lose_someone" to "04", "lonely_in_a_crowd" to "05", "when_you_dont_feel_enough" to "07",
        "when_youre_burned_out" to "08", "when_everything_is_too_much" to "09", "when_the_future_scares_you" to "10",
        "when_anger_takes_over" to "12", "when_you_cant_sleep" to "13", "when_the_past_wont_let_you_sleep" to "14",
        "when_youre_fighting_addiction" to "15", "when_your_heart_is_broken" to "16", "when_you_compare_yourself" to "17",
        "when_the_pain_doesnt_go_away" to "18",
    )

    /**
     * The sermon as this listener hears it. Paid (Full Audio Sanctuary): Joel's ElevenLabs recording replaces the Kokoro
     * one wherever there is one. Free: always the Kokoro preacher, never a recording (the free sermon is the weekly one).
     */
    fun forListener(j: SanctuaryJourney, paid: Boolean): SanctuaryJourney {
        if (!j.id.startsWith("sermon_")) return j
        if (paid) {
            val joel = JOEL_FOR[j.id.removePrefix("sermon_")]?.let { byId("sermon_facing_$it") } ?: return j
            return j.copy(script = joel.script, recordedUrl = joel.recordedUrl, recordedTakes = joel.recordedTakes, narrator = null)
        }
        if (j.recordedUrl == null) return j
        return j.copy(recordedUrl = null, recordedTakes = emptyList(), narrator = com.holysteps.app.audio.VoicePacks.PREACHER)
    }
}
