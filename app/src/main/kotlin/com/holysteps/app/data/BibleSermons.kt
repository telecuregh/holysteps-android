package com.holysteps.app.data

/**
 * Joel's recorded sermons for paid listeners (ElevenLabs): one through each of the 66 books of the Bible, in order, and
 * 22 for hard seasons of life. Kept apart from the mental-health topic sermons. Audio is protected and saved encrypted on
 * the phone (SermonAudio); a sermon recorded more than once plays its takes in turn.
 */
object BibleSermons {
    private fun rec(id: String, title: String, subtitle: String, scene: SceneKind, takes: List<String>, script: String) =
        SanctuaryJourney(id = "sermon_$id", title = title, subtitle = subtitle, moment = SanctuaryMoment.MORNING,
            script = script.trimIndent(), soundscape = Soundscape.NONE, scene = scene, recordedUrl = takes.first(), recordedTakes = takes)

    /** Genesis to Revelation. */
    val BOOKS: List<SanctuaryJourney> by lazy { listOf(
        rec("faith_01", "Where Are You?", "Genesis · Book 1 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/joel_genesis.d6f1a9dee200.mp3", "https://holysteps.org/sermon-audio/joel_genesis_a.0a4761bc8317.mp3", "https://holysteps.org/sermon-audio/joel_genesis_b.0a22d103756a.mp3"), """
You ever do something you're ashamed of, and then just... avoid people? You don't answer the text. You skip the family dinner. You stay busy so nobody gets close enough to ask how you're really doing. And it's not because you don't love them. It's because you're scared of what they'll see. I think most of us know that feeling better than we'd like to admit. And it turns out it's one of the oldest feelings in the world. It shows up in the third chapter of the Bible.

Let's go back to the very beginning. In Genesis, chapter one, God makes everything. Light, water, land, animals, and then people. And when He's done, the Bible says, "God saw everything that he had made, and, behold, it was very good." That's Genesis chapter one, verse thirty-one. Very good. That's how the story starts. Not with shame. Not with failure. With God looking at what He made and smiling.

Then Adam and Eve eat the one fruit God told them not to eat. You know the story. And the first thing that happens isn't lightning from the sky. It's that they suddenly feel exposed. They grab fig leaves and try to cover up. And then this happens. The Bible says, "They heard the Lord God's voice walking in the garden in the cool of the day, and the man and his wife hid themselves from the presence of the Lord God among the trees of the garden." That's Genesis chapter three, verse eight.

They hid. From God. Behind trees. Which, honestly, is kind of funny when you think about it. You can't hide from the One who made the trees. But that's what shame does. It doesn't make sense. It just makes you want to disappear.

And here's the part I can't get over. God goes looking for them. The Bible says, "The Lord God called to the man, and said to him, 'Where are you?'" That's Genesis chapter three, verse nine.

Now think about that. God knew exactly where Adam was. He wasn't confused. He wasn't searching the bushes. That question wasn't for God's information. It was an invitation. It was God saying, come out. Talk to Me. Don't stay back there alone.

And Adam answers with the most honest sentence in the whole chapter. "I heard your voice in the garden, and I was afraid, because I was naked; and I hid myself." That's Genesis chapter three, verse ten. I was afraid, and I hid myself. That's it. That's what so many of us are doing right now. We're afraid, so we hide.

Maybe you're hiding from God because you think He's done with you. You messed up again. The same thing you promised you'd never do again. And now praying feels fake, so you just stopped. Or maybe you're hiding from people. You lost the job, and you haven't told your parents. You're behind on the bills, and you keep saying everything's fine. You relapsed, and you haven't told your sponsor. You said something cruel to your kid, and you can't bring yourself to apologize. So you stay behind the trees.

Picture a young guy who got kicked out of college. He doesn't tell his family. Every morning he leaves the house with his backpack like he's going to class. He sits in a coffee shop all day. Comes home at dinner and says classes were fine. Weeks go by. Then months. The lie gets heavier every single day. And the crazy thing is, when it finally comes out, his mom doesn't scream. She just cries and says, "Why didn't you tell me? I would've helped you." He spent all that time hiding from the one person who would've run toward him.

That's what God is like. He runs toward us. He walks into the garden calling our name.

Now, I want to be honest. There were consequences in that garden. God didn't pretend it didn't matter. Sin has real fallout, and Adam and Eve felt it. Life got harder. But look at what God does right before they leave the garden. The Bible says, "The Lord God made garments of animal skins for Adam and for his wife, and clothed them." That's Genesis chapter three, verse twenty-one.

God made them clothes. With His own hands, so to speak. He took away their flimsy fig leaves and gave them something real. That's not a God who's disgusted with you. That's a God who covers your shame even while you're dealing with the mess you made.

And that whole story keeps going through the rest of the Bible. Thousands of years later, Jesus said it plainly. "For the Son of Man came to seek and to save that which was lost." That's Luke chapter nineteen, verse ten. To seek. He's still doing what He did in the garden. Still walking. Still calling. Still asking, where are you?

David wrote about this too. In Psalm one thirty-nine he says, "Where could I go from your Spirit? Or where could I flee from your presence?" That's Psalm one hundred thirty-nine, verse seven. And he's not saying that like it's scary. He's saying it like it's a relief. There's no place you can go where God stops caring about you. Not the bottom of a bottle. Not the worst thing you ever did. Not the secret nobody knows.

And here's the promise for anybody who's ready to come out from behind the trees. First John says, "If we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness." That's First John chapter one, verse nine. And Romans says, "There is therefore now no condemnation to those who are in Christ Jesus." That's Romans chapter eight, verse one. No condemnation. None. Not a little. None.

So let me leave you with a few things to hold onto this week.

First, shame lies to you. It tells you that if anybody really saw you, they'd leave. But God already sees you. All of you. And He's still calling your name. He didn't wait for Adam to clean himself up. He came looking while Adam was still hiding.

Second, answer the question. When God asks, where are you, just tell Him the truth. You don't need fancy words. Adam's prayer was basically, I was scared, so I hid. You can pray that exact thing tonight. "God, I've been hiding. Here's why." That's a real prayer. Maybe the realest one you've prayed in a while.

Third, trade your fig leaves for what God gives. Fig leaves are all the ways we try to cover ourselves. Staying busy. Acting fine. Being funny so nobody gets serious. Working so hard nobody notices what's wrong. Those things don't last. Let God cover you instead. His forgiveness actually holds up.

Fourth, come out from behind the trees with at least one person. Pick somebody safe. A friend, your spouse, a counselor, a pastor you trust. Tell them the thing you've been hiding. You don't have to tell everybody. Just one. Hiding gets lighter the moment somebody else knows.

And fifth, remember how the story started. Very good. Before you ever messed up, God looked at what He made and called it very good. Your mistakes are real. But they're not the first word about you, and they're not the last one either.

So wherever you are right now, in a parked car, at the kitchen table, lying awake at two in the morning... God's asking the same question He asked in the garden. Where are you? Not because He's angry. Because He misses you. And He's already walking your way.
"""),
        rec("faith_02", "What's in Your Hand?", "Exodus · Book 2 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_02.19a674c1e993.mp3"), """
Have you ever been asked to do something and your first thought was, they've got the wrong person? Maybe it was a promotion at work. Maybe somebody asked you to lead something, speak somewhere, or step up in your family when things fell apart. And instead of feeling excited, you felt sick. Because inside, you're thinking, I'm not smart enough. I'm not put together enough. If they really knew me, they'd pick somebody else. If that's you, you're going to like Moses. Because he felt exactly the same way.

Here's the background. Moses was born a Hebrew slave in Egypt, but he grew up in Pharaoh's palace. Then one day he sees an Egyptian beating a Hebrew man, and he kills the Egyptian. He panics, runs away to the desert, and spends the next forty years taking care of sheep. Forty years. He went from the palace to the middle of nowhere. And I'd bet by then he figured his life was pretty much over. Big plans, big failure, and now just sheep.

Then one day, he sees a bush on fire that isn't burning up. And God speaks to him out of it. God says, I've seen how My people are suffering in Egypt. I've heard them crying. And I'm sending you to Pharaoh to bring them out.

And Moses says what most of us would say. In Exodus, chapter three, "Moses said to God, 'Who am I, that I should go to Pharaoh, and that I should bring the children of Israel out of Egypt?'" That's Exodus chapter three, verse eleven.

Who am I? That's the question. And notice how God answers. He doesn't say, "Moses, you're amazing. Believe in yourself." He says, "Certainly I will be with you." That's Exodus chapter three, verse twelve. That's the whole answer. God doesn't build up Moses' confidence. He points Moses to His presence. It's not about who you are. It's about who's going with you.

But Moses isn't done. He's got more excuses. In chapter four he says, "But, behold, they will not believe me, nor listen to my voice." That's Exodus chapter four, verse one. What if nobody takes me seriously?

And God asks him a simple question. "What is that in your hand?" And Moses says, "A rod." That's Exodus chapter four, verse two. Just a shepherd's stick. The most ordinary thing he owned. And God tells him to throw it down, and it turns into a snake. Then God tells him to pick it up, and it's a staff again. That same ordinary stick ends up parting the Red Sea later on.

I love that. God didn't hand Moses something new. He used what Moses already had. The stick from all those boring years in the desert. The years Moses probably thought were wasted.

And then Moses gives his last excuse. He says, "O Lord, I am not eloquent, neither before now, nor since you have spoken to your servant; for I am slow of speech, and of a slow tongue." That's Exodus chapter four, verse ten. I'm not good with words. I'll mess it up. And God says, "Who made man's mouth? ... Now therefore go, and I will be with your mouth, and teach you what you shall speak." That's Exodus chapter four, verses eleven and twelve.

And then Moses finally just says the quiet part out loud. "Oh, Lord, please send whomever else you wish to send." That's Exodus chapter four, verse thirteen. Basically, please pick somebody else.

Ever been there? Not, I can't. But, I don't want to, because I'm scared. And God doesn't give up on him. He sends Moses' brother Aaron to help. God made room for Moses' fear, but He didn't let the fear make the final decision.

Picture a woman whose husband just walked out. She's got three kids and a part time job, and she's never handled the money before. He always did. The first time she sits down with the bills, she cries. She thinks, I can't do this. I'm not that person. But she starts. One bill. One phone call. One budget written on the back of an envelope. A year later, she's the one helping her sister get her finances in order. She didn't become a different person. She just found out God could use the person she already was.

Or think about a young guy who stutters. He's been laughed at his whole life. And someone asks him to share his story at a recovery meeting. He almost says no. But he does it, slowly, and he stumbles over half the words. And afterward a teenager comes up to him and says, "I've never told anybody, but I stutter too. Thank you." His weakness was the very thing God used.

Paul says it in the New Testament. God told him, "My grace is sufficient for you, for my power is made perfect in weakness." That's Second Corinthians chapter twelve, verse nine. Made perfect in weakness. God's not waiting for you to stop being weak. He shows up best right there.

So here's what I want you to take with you this week.

First, stop asking who am I, and start asking who's with me. Moses' question was about himself. God's answer was about Himself. You don't have to feel ready. You just have to know you're not going alone.

Second, look at what's in your hand. What do you already have? A skill, a story, a kitchen table, a phone with people in it who trust you. Don't wait for something better. God loves to use ordinary sticks.

Third, those years you think were wasted probably weren't. Moses spent forty years in the desert learning how to lead stubborn sheep through rough land. Then God asked him to lead stubborn people through rough land. Your hard seasons might be training you for something you can't see yet.

Fourth, be honest about your fear, but don't let it vote. Tell God you're scared. Moses did, over and over. But then take the next small step anyway. Make the call. Fill out the application. Say yes to the thing.

And fifth, ask for help. God sent Aaron. You're allowed to have an Aaron too. Find somebody who'll walk with you, speak up for you, and stand next to you when your voice shakes.

Philippians says, "I can do all things through Christ, who strengthens me." That's Philippians chapter four, verse thirteen. Not through my own confidence. Through Christ. So whatever God's putting in front of you right now, the thing you feel way too small for, maybe you're not the wrong person after all. Maybe you're exactly who He meant. Look down. What's in your hand?
"""),
        rec("faith_03", "Let the Goat Carry It", "Leviticus · Book 3 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_03.49a62fbe661b.mp3"), """
Can I ask you something? What are you still carrying that God already took? I mean that thing from years ago. The thing you did in college, or in your first marriage, or the night you said what you said to your dad before he passed. You've prayed about it. You've asked for forgiveness. And yet somehow it still rides around with you everywhere you go. It shows up when you're trying to fall asleep. It shows up when somebody compliments you, and a little voice says, if they only knew.

Now, I know Leviticus isn't the book most people run to when they're hurting. It's full of rules about offerings and priests and what to eat. A lot of people start reading the Bible in January and quit somewhere around Leviticus. But hidden in the middle of it is one of the most beautiful pictures of forgiveness you'll ever find.

It's in chapter sixteen. It's about a day called the Day of Atonement. Once a year, the high priest would take two goats. One was offered as a sacrifice. But the second goat was different. The priest would put both his hands on that goat's head and confess every sin of the whole nation over it. Every wrong thing. Every failure. And then the Bible says this. "The goat shall carry all their iniquities on himself to a solitary land, and he shall release the goat in the wilderness." That's Leviticus chapter sixteen, verse twenty-two.

Can you picture that? The whole nation standing there, watching this goat get led out of the camp. Further and further. Past the tents. Past the edge of town. Until it's just a little dot on the horizon. And then it's gone. And everybody knows, that's where our sin went. Out there. Away from us. Not coming back.

God wanted them to see it. Not just hear it. See it walk away.

And I think God did that because He knows how we are. We need to see things to believe them. We can hear, you're forgiven, a hundred times and still not feel it. So God gave them a picture they'd never forget.

Here's the thing, though. Some of us keep running out into the wilderness to go get the goat. We drag it back into camp. We tie it up in the backyard and feed it every night. We look at it and say, see, I'm still guilty. God sent it away, and we keep going to get it.

Think about a mom who yelled at her teenage son the morning he got in a car accident. He was okay, thank God. Bruised up but okay. But she can't stop thinking about it. What if those had been the last words? She's apologized. He's forgiven her. He doesn't even remember what she said. But she still lies awake replaying it. She keeps going back out for the goat.

Or a guy who cheated on his taxes years ago. He fixed it. Paid it all back with penalties. Confessed it to God. Told his wife. And still, every time he sees a police car, his stomach drops. Like the past is about to catch up with him. The goat's gone, but he keeps checking the backyard.

The whole goat picture was pointing forward to something bigger. Jesus. Hebrews tells us that Jesus did once and for all what those yearly sacrifices only pictured. And the Psalms put it this way. "As far as the east is from the west, so far has he removed our transgressions from us." That's Psalm one hundred three, verse twelve. East and west never meet. You can travel east your whole life and never start going west. That's how far God puts your sin. It's not on a shelf where He can grab it later. It's gone.

And I love that Leviticus doesn't end with sin going away. It ends with God moving in. In chapter twenty-six God says, "I will walk among you, and will be your God, and you will be my people." That's Leviticus chapter twenty-six, verse twelve. That's the point of all those rules and all those sacrifices. Not to keep God far away. To clear the way so He could come close. God didn't take your sin away just to be done with you. He took it away so He could walk with you.

There's one more verse in Leviticus that people quote without even knowing where it's from. Chapter nineteen. "You shall love your neighbor as yourself." That's Leviticus chapter nineteen, verse eighteen. Right in the middle of all those laws. And here's why that matters. It's really hard to love your neighbor when you're still at war with yourself. People who can't forgive themselves often end up being hard on everyone around them. But when you finally believe the goat is gone, you've got room to breathe. And room to be kind.

So here's what I want you to carry this week instead of that old guilt.

First, if you've confessed it, it's gone. Not partly gone. Not gone unless you mess up again. Gone. Feelings might take a while to catch up, and that's okay. But the truth doesn't depend on your feelings.

Second, stop going back for the goat. When that old memory comes back, try saying out loud, "That's been carried away." Literally say it. It might feel silly. But you're training your heart to believe what God already said.

Third, if you need to make something right with a person, do it. Forgiveness from God doesn't cancel an apology you owe somebody. Make the call. Write the letter. Then let it go.

Fourth, let God walk close. Guilt makes you keep God at arm's length. But He took your sin so He could come near. Talk to Him like He actually wants to be in the room. Because He does.

And fifth, pass it on. Somebody in your life is still dragging their own goat around. Your sister. Your coworker. Your friend who keeps saying, "I'm such a screw up." Tell them what God did for you. Help them let it go too.

So tonight, before you fall asleep, picture that goat walking away. Smaller and smaller. Out past the edge of everything. And then gone. That's your sin. That's what God did with it. You don't have to carry it anymore.
"""),
        rec("faith_04", "Grasshoppers", "Numbers · Book 4 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_04.817099f7e80c.mp3"), """
What do you see when you look in the mirror? I don't mean your hair or your weight. I mean the person. Do you see somebody who can handle what's in front of them? Or do you see somebody small? Because I've noticed that how we see ourselves changes everything. It changes what we try. It changes what we quit. It changes what we even think is possible. And there's a story in the book of Numbers about how one bad mirror cost a whole generation forty years.

Here's what happened. God had brought the Israelites out of Egypt. He'd split the Red Sea. He'd fed them every morning with bread from heaven. And now they were standing right at the edge of the land He'd promised them. So Moses sends twelve men to scout it out. Check out the cities, the people, the land.

They come back forty days later carrying a cluster of grapes so big it took two men to carry it on a pole. The land was everything God said it would be. And ten of the scouts say, yeah, it's amazing, but we can't take it. The people there are huge. The cities have walls. And then they say this line, in chapter thirteen. "We were in our own sight as grasshoppers, and so we were in their sight." That's Numbers chapter thirteen, verse thirty-three.

Did you catch that? In our own sight. They saw themselves as grasshoppers first. And then they assumed everybody else saw them that way too. Nobody over there ever called them grasshoppers. They decided it themselves.

And that one report spread fear through the whole camp. The people cried all night. They talked about going back to Egypt. Back to slavery. Because slavery felt safer than the scary unknown.

But two of the scouts saw it differently. Joshua and Caleb. Same land. Same giants. Same walls. But they said, if the Lord is pleased with us, He'll bring us in. Don't be afraid of those people. The Lord is with us.

Same facts. Different mirror. Ten of them looked at the giants and then at themselves. Joshua and Caleb looked at the giants and then at God.

And God says something about Caleb that I'd love to have said about me. In chapter fourteen. "My servant Caleb, because he had another spirit with him, and has followed me fully." That's Numbers chapter fourteen, verse twenty-four. Another spirit. A different way of seeing. Not cocky. Not pretending the giants weren't real. Just trusting that God was bigger.

Now here's the sad part. Because the people believed the grasshopper report, they didn't go in. They spent the next forty years wandering in the wilderness. A whole generation missed what God had for them. Not because God failed them. Because they saw themselves as too small to receive it.

I think about a woman who's always wanted to go back to school. She's forty-five. She tells herself, I'm too old. Everybody in class will be twenty. I'm not smart like they are. So year after year, she doesn't apply. And the strange thing is, nobody ever told her she wasn't smart. She's the one who decided it. Grasshopper.

Or a guy who wants to start his own business. He's got the skills. People keep telling him he should do it. But every time he gets close, he hears his dad's voice from when he was a kid. You'll never amount to anything. He stopped hearing his dad years ago. But the grasshopper stayed.

Here's the good news. Caleb didn't miss out. Forty-five years later, when the people finally go into the land, Caleb is eighty-five years old. And he walks up to Joshua and says, I'm as strong now as I was the day Moses sent me. Give me that hill country. The one with the giants. And he takes it. At eighty-five.

That tells me it's not too late. It's not too late to see differently. It's not too late to take the hill.

The Bible gives us a different mirror. Psalm one thirty-nine says, "I will give thanks to you, for I am fearfully and wonderfully made." That's Psalm one hundred thirty-nine, verse fourteen. Ephesians says you're God's workmanship. Not a grasshopper. A masterpiece He's still working on.

So let me leave you with a few things this week.

First, notice the grasshopper talk. Pay attention to what you say about yourself. I'm not smart. I'm not that kind of person. I always mess up. Write those sentences down when you catch them. You'll be surprised how many there are.

Second, ask where it came from. A lot of our grasshopper thoughts came from somebody else. A parent, a teacher, an ex. You don't have to keep believing what they said.

Third, look at the giants and then look at God. Don't pretend the problem isn't real. Caleb didn't. But don't stop at the problem. Finish the thought. Yes, this is big. And God is bigger.

Fourth, find your Joshua. Caleb wasn't alone. Find one person who sees possibilities when you see walls. Spend more time with them than with the ten who always talk you out of things.

And fifth, take one step toward your hill. Apply for the class. Make the call. Write the business plan. You don't have to conquer the whole land this week. Just stop wandering.

You are not a grasshopper. You never were. And the God who walked with Caleb is walking with you. So go take a look at that hill again. Maybe it's yours.
"""),
        rec("faith_05", "Don't Forget the Road", "Deuteronomy · Book 5 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_05.2f962b4fb7c2.mp3"), """
Have you noticed how fast we forget? God answers a prayer, and we're thankful for about a week. Then a new problem shows up, and we panic like God's never come through for us before. It's like our memory resets every time life gets hard. And I think that's one of the biggest reasons we worry so much. Not because God hasn't been faithful. Because we forgot that He was.

The book of Deuteronomy is basically Moses' last talk before he dies. The Israelites are about to finally go into the promised land, and Moses knows he's not going with them. So he sits them down and says, more or less, before you go, remember. Remember where you came from. Remember what God did. Don't forget.

In chapter eight he says, "You shall remember all the way which the Lord your God has led you these forty years in the wilderness." That's Deuteronomy chapter eight, verse two. All the way. Not just the good parts. The whole road.

And then he reminds them of some details. He says your clothes didn't wear out. Your feet didn't swell. Think about that. Forty years of walking through the desert, and their sandals never fell apart. It's such a small thing, isn't it? But God took care of even that.

And then Moses warns them about something that surprised me the first time I read it. He doesn't say, be careful when life gets hard. He says, be careful when life gets good. When you've got nice houses, and full fridges, and money in the bank. That's when you'll forget. That's when you'll start thinking, I did all this myself.

He says don't say in your heart, my power and the strength of my hand got me this wealth. Remember the Lord your God, because He's the one who gives you power to get it.

I think that's so true. Hard times usually push us toward God. It's the comfortable times that slowly push us away. We don't decide to forget God. We just get busy. Things are going fine. And one day we realize we haven't prayed in months.

Picture a couple who went through a really rough first few years of marriage. No money. A baby in the NICU. One car that kept breaking down. They prayed every night because they had to. Then things got better. Good jobs. A house. Healthy kids. And somewhere along the way, they stopped praying together. Nobody decided to stop. It just faded. And now, when their teenager starts struggling, they don't even know where to start. Because they forgot the road.

So Moses gives them a plan for remembering. In chapter six, he says, "These words, which I command you today, shall be on your heart; and you shall teach them diligently to your children, and shall talk of them when you sit in your house, and when you walk by the way, and when you lie down, and when you rise up." That's Deuteronomy chapter six, verses six and seven.

Notice where that happens. At home. In the car. At bedtime. At breakfast. Not just at some special meeting once a week. In regular life. Faith gets passed down at the kitchen table more than anywhere else.

Think about a grandpa who tells his grandkids the same story every Thanksgiving. About the year the factory closed, and they didn't know how they'd make the mortgage, and somebody anonymously paid it. The kids roll their eyes because they've heard it a dozen times. But years later, when one of those grandkids loses a job, guess what story pops into his head? That's what Moses was talking about. Telling the story so the next generation doesn't forget either.

And then right near the end of the book, Moses says one of the most comforting things in the whole Bible. Chapter thirty-one. "Be strong and courageous. Don't be afraid or scared of them, for the Lord your God himself is who goes with you. He will not fail you nor forsake you." That's Deuteronomy chapter thirty-one, verse six.

He will not fail you. Moses could say that because he'd seen it for forty years. He wasn't guessing. He was remembering.

So here's what I want you to do this week.

First, write down the road. Grab a notebook or the notes app on your phone. Write down five times God came through for you. The job you got. The diagnosis that turned out okay. The friend who showed up. The money that came just in time. Don't skip the small stuff. Remember the sandals.

Second, read that list when you're scared. The next time you're lying awake worrying, pull it out. God who did that can do this.

Third, watch out for the good seasons. If things are going well right now, praise God. And also, be careful. Keep praying even when you don't feel like you need to. Especially then.

Fourth, tell your stories. Tell your kids, your grandkids, your nieces and nephews. Tell them at dinner and in the car. They might act like they're not listening. They are.

And fifth, say thank you out loud. Gratitude is how memory stays alive. Before you eat, before you sleep, say one specific thing you're thankful for.

You've come a long way. Some of that road was really hard. But look back for a minute. Your sandals didn't fall apart. You're still here. And the God who carried you this far isn't about to drop you now.
"""),
        rec("faith_06", "Get Your Feet Wet", "Joshua · Book 6 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_06.f84ab8c322b4.mp3"), """
Do you ever wish God would just show you the whole plan first? Like, if He'd just tell me how this is going to work out, then I'd step out. Show me the money will be there, and then I'll quit the job. Show me she'll say yes, and then I'll ask. Show me it'll all be fine, and then I'll trust You. I've prayed that kind of prayer more times than I can count. And there's a story in Joshua that pretty much tells us God doesn't usually work that way.

After forty years in the wilderness, the Israelites are finally about to cross into the promised land. Moses has died. Joshua's in charge now. And there's just one problem. The Jordan River is in the way. And it's not a lazy little creek. The Bible says it was harvest time, and the Jordan was flooding over all its banks.

So God tells Joshua the plan. The priests are going to carry the ark of the covenant, the box that represented God's presence, and they're going to walk into the river. And the water will stop.

Now here's the thing. The water didn't stop first. It says in chapter three, "When those who bore the ark had come to the Jordan, and the feet of the priests who bore the ark were dipped in the edge of the water... the waters which came down from above stood, and rose up in one heap." That's Joshua chapter three, verses fifteen and sixteen.

The feet got wet first. Then the water stopped.

Think about being one of those priests. You're carrying this heavy box. The river's rushing past, brown and fast and way over its banks. And you have to keep walking. Step, step, step. Right into the edge of it. Feeling that cold water hit your ankles. And only then, after you've already committed, does God move.

That's faith most of the time. You step, and then you see. Not the other way around.

Before all that, God had told Joshua something important. In chapter one, He says, "Haven't I commanded you? Be strong and courageous. Don't be afraid. Don't be dismayed, for the Lord your God is with you wherever you go." That's Joshua chapter one, verse nine. God said that to Joshua more than once. Be strong and courageous. I think He kept repeating it because Joshua kept needing it. He was taking over for Moses. Talk about big shoes to fill. He was scared. And God didn't scold him for being scared. He just kept reminding him, I'm with you.

Picture a guy who's been in a job he hates for twelve years. He's been feeling for a long time that God wants him to go into teaching. He's got savings for maybe six months. And he keeps waiting for some kind of sign that it'll all work out before he leaves. But the sign never comes. Finally he sits down with his wife, they pray, and he puts in his notice. He's terrified. And the week after he leaves, a school calls him about a job he'd applied for months ago and forgot about. Feet in the water. Then the river stopped.

Now I want to be careful. That doesn't mean every risky decision is faith. God doesn't promise to bless every impulsive move we make. Joshua didn't just decide to walk into a river because it felt bold. God told him to. So pray first. Get wise counsel. But once you know what God's asking, don't wait for the water to stop before you take a step.

And here's what happened after they crossed. God told Joshua to have twelve men pick up twelve stones from the middle of the riverbed, right where the priests had been standing. They stacked them up on the other side. And Joshua said, someday your kids are going to ask, what do these stones mean? And you'll tell them, this is where God stopped the Jordan so we could cross.

Memorial stones. A pile of rocks that said, God did something here.

I think we need memorial stones too. Things that remind us of the times we stepped out and God came through. Because there's going to be another river. There always is. And when you're standing at the edge of the next one, you're going to need to remember the last one.

So here's what I want you to take with you this week.

First, God usually moves after you step, not before. If you're waiting for a hundred percent certainty, you'll probably wait forever. Faith means taking the step while the water's still moving.

Second, make sure it's God's river. Pray about it. Talk to people you trust. Read what the Bible says. Don't confuse your own impatience with God's voice. But once you know, go.

Third, start with the edge. The priests didn't have to cross the whole river by themselves. They just had to get their feet wet. What's the first small step? Send the email. Make the appointment. Have the conversation. Just the edge.

Fourth, carry His presence with you. The priests were carrying the ark. God's presence went first. Before you step, pray. Ask God to go ahead of you into whatever's waiting.

And fifth, build your memorial stones. When God comes through, mark it. Keep the letter. Frame the picture. Write the date in your Bible. Tell the story. You're going to need it at the next river.

So whatever's flooding in front of you right now, the decision, the move, the hard conversation... God's not asking you to part the river. He's asking you to take a step. And He's already standing in the water, waiting for you.
"""),
        rec("faith_07", "God Is Patient With Your Doubts", "Judges · Book 7 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_07.1c7a44d5b58a.mp3"), """
Can I be honest with you? Sometimes I doubt. Not all the time. But there are days I wonder if God really hears me. Days I pray and it feels like I'm talking to the ceiling. And for a long time I thought that meant something was wrong with my faith. Like real believers never wondered. But then I read about Gideon, and it changed how I think about doubt.

The book of Judges covers a rough time in Israel's history. The people keep forgetting God, getting into trouble, crying out, and God sends someone to rescue them. Over and over. And when we meet Gideon in chapter six, Israel is being crushed by a group called the Midianites. They'd come in like locusts every harvest and take everything. Crops, animals, all of it. People were so scared they were living in caves.

And where do we find Gideon? He's threshing wheat in a winepress. Now, you normally thresh wheat out in the open, on a hill, where the wind can blow the chaff away. A winepress is a pit in the ground. He's down there, hiding, trying to get a little grain without the Midianites seeing him.

And an angel shows up and says, "The Lord is with you, you mighty man of valor!" That's Judges chapter six, verse twelve.

I honestly think Gideon looked around to see who he was talking to. Mighty man of valor? I'm hiding in a hole.

And Gideon pushes back. He says, if the Lord is with us, then why has all this happened to us? Where are all the miracles our parents told us about? That's a real question. A lot of people are asking it right now. If God's good, why is this happening?

Then God tells him, go, and save Israel. And Gideon says, "Oh, Lord, how shall I save Israel? Behold, my family is the poorest in Manasseh, and I am the least in my father's house." That's Judges chapter six, verse fifteen.

Poorest family. Youngest kid. Hiding in a hole. That's who God picked.

And then comes the part I love. Gideon asks for a sign. And God gives him one. Then later, before the big battle, Gideon puts out a fleece, a piece of wool, on the ground overnight. And he says, God, if the wool is wet with dew in the morning and the ground around it is dry, then I'll know You're going to do what You said. And the next morning, he wrings out a whole bowl of water from the fleece. Ground's bone dry.

And Gideon still isn't sure. So he says, okay God, please don't be angry with me, but let me try one more time. This time, let the fleece be dry and the ground be wet. And God does it.

God didn't get mad. He didn't say, come on, Gideon, I already showed you. He met him in his doubt. Again.

Now I'm not saying we should go around demanding signs from God all the time. But I am saying God is way more patient with honest doubt than we think. Gideon wasn't trying to get out of obeying. He wanted to obey. He was just scared. And God gave him what he needed to keep going.

There's a man in the New Testament who brought his sick son to Jesus. And Jesus said, all things are possible to him who believes. And the dad cried out, "I believe. Help my unbelief!" That's Mark chapter nine, verse twenty-four. And Jesus healed his son. He didn't wait for the dad to have perfect faith. Half faith was enough to start with.

Picture a woman who grew up going to services every week. Then her mom got cancer and died at fifty-two. And after that, she just couldn't pray the same way. She still believed, kind of. But she had so many questions. Why didn't God heal her? Where was He? For a long time she felt like a fraud. Then one night she finally told God the truth. I don't know if I trust You right now. And she said it was the first time in years that prayer felt real.

That's Gideon in the winepress. Honest. And God can work with honest.

Oh, and here's how the story ends. God tells Gideon to cut his army from thirty-two thousand men down to three hundred. Three hundred. Against an army the Bible says was as many as locusts. Because God wanted everyone to know who actually won the battle. And with three hundred men, some trumpets, and some torches in clay jars, Israel won.

The guy hiding in the winepress. The youngest kid from the poorest family. Full of doubts. God used him to rescue a nation.

So here's what I'd want you to hold onto this week.

First, God sees what you can be, not just where you're hiding. He called Gideon a mighty man of valor while he was crouched in a pit. God talks to who you're becoming.

Second, it's okay to bring your doubts to God. Don't hide them. Don't pretend. Tell Him exactly what you're wondering. Gideon asked, why has all this happened? God can handle that question.

Third, doubt isn't the opposite of faith. Quitting is. Gideon doubted all the way to the battle, but he kept showing up. Keep showing up, even with questions.

Fourth, pray the honest prayer. I believe, help my unbelief. That's enough to start with.

And fifth, don't wait until you feel brave. Gideon never really felt brave. He just obeyed while scared. God did the rest.

So if you're in a winepress right now, hiding, wondering if God's even there... He sees you. He's patient. And He's not done with you yet.
"""),
        rec("faith_08", "When Your Life Feels Bitter", "Ruth · Book 8 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_08.de5bf6ce7e1b.mp3"), """
Grief changes you. Anybody who's lost someone knows that. You don't just get sad and then get over it. It changes how food tastes. How mornings feel. Who you are. And sometimes it makes you bitter in a way you never thought you'd be. If that's where you are, I want you to meet two women from a little book called Ruth.

The story starts with a woman named Naomi. She and her husband and their two sons leave Bethlehem during a famine and move to a country called Moab. While they're there, her husband dies. Her two sons get married to Moabite women, Orpah and Ruth. And then, about ten years later, both of her sons die too.

So now Naomi's alone in a foreign country with two daughters-in-law and no husband and no sons. In that culture, that meant no protection and no income. Nothing.

She decides to go home to Bethlehem. And she tells both of the young women, go back to your own families. Find new husbands. I've got nothing left to give you. Orpah cries, kisses her, and goes home. But Ruth won't leave.

And she says one of the most beautiful things anybody says in the whole Bible. "Don't urge me to leave you, and to return from following you, for where you go, I will go; and where you stay, I will stay. Your people will be my people, and your God my God." That's Ruth chapter one, verse sixteen.

Ruth didn't have to do that. She was young. She could've started over. Instead she chose to stay with a grieving old woman with nothing to offer.

When they get to Bethlehem, the women in town recognize Naomi. And she says, "Don't call me Naomi. Call me Mara, for the Almighty has dealt very bitterly with me." That's Ruth chapter one, verse twenty. Naomi means pleasant. Mara means bitter. She literally changed her name. She said, the old me is gone. I'm bitter now. That's who I am.

And I want to say something about that. God didn't strike her down for saying that. It's in the Bible. Her pain is recorded right there, honestly. God's not scared of your grief. He's not offended by your anger.

But here's what Naomi couldn't see yet. Ruth was already the answer. God's kindness was standing right next to her, and she didn't notice.

Ruth goes out to pick up leftover grain in the fields so they can eat. That was how poor people survived back then. And the field she happens to end up in belongs to a man named Boaz, who turns out to be a relative of Naomi's husband. Boaz notices Ruth. He's heard how she stayed with Naomi. And he says to her, "May the Lord repay your work... under whose wings you have come to take refuge." That's Ruth chapter two, verse twelve.

Under His wings. Like a bird covering its babies.

Boaz starts quietly looking out for her. He tells his workers to drop extra grain on purpose so she can pick it up. Ruth comes home with way more than she should have. And for the first time in the whole story, Naomi sees a little light. She says, blessed be the Lord, who hasn't stopped showing kindness.

You probably know the ending. Boaz marries Ruth. They have a son named Obed. Obed has a son named Jesse. And Jesse has a son named David. King David. And eventually, from that same family line, Jesus.

The bitter widow and the foreign girl who wouldn't leave. God wove their story into the biggest story there is.

And at the end of the book, the women of Bethlehem put Naomi's grandson in her lap. And they say, he'll be a restorer of your life. Remember, she'd called herself bitter. But that's not where her story ended.

Picture a man whose wife died after thirty-eight years of marriage. For a year he barely left the house. His daughter came by every Sunday. She brought food. She sat with him while he watched the game. She didn't push. She just stayed. And one Sunday, his grandson asked him to come to his baseball game. He almost said no. He went. And for the first time in a year, he laughed. Out loud. Right there in the bleachers. His daughter was his Ruth. She stayed.

So here's what I want you to take with you this week.

First, it's okay to tell God you're bitter. Naomi did. Be honest. He'd rather have your real feelings than your fake smile.

Second, bitter isn't your final name. You might feel like Mara right now. But God's still writing. The ending isn't here yet.

Third, look for the Ruth standing next to you. Is there someone who keeps showing up? A friend who keeps texting? A sister who keeps calling? Don't push them away. They might be God's kindness in your life right now.

Fourth, be someone's Ruth. Who's grieving near you? Don't just say, let me know if you need anything. Show up. Bring food. Sit with them. Stay.

And fifth, God's working in the ordinary. Ruth just went to work picking up grain. She didn't see a miracle. She just showed up to a regular job in a regular field. And God was working the whole time.

If your life feels bitter right now, I'm so sorry. Really. But hold on. The God who turned Naomi's empty arms into a grandson in her lap hasn't forgotten you. He's still showing kindness. Even when you can't see it yet.
"""),
        rec("faith_09", "Pour It Out", "1 Samuel · Book 9 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_09.10f4b190903d.mp3"), """
There's a certain kind of pain that comes from wanting something good and not getting it. Not something selfish. Something good. A baby. A spouse. A healed body. A child who comes home. You pray, and you wait, and you watch everybody else get what you're praying for. And every baby shower, every wedding, every happy family photo online hurts a little more. If that's you, I want to tell you about Hannah.

The book of First Samuel opens with a woman named Hannah who couldn't have children. In her culture, that was more than heartbreaking. People often assumed it meant God was against you. And it got worse. Her husband had another wife, Peninnah, who had lots of kids. And the Bible says Peninnah used to provoke her, to irritate her, year after year. Making little comments. Rubbing it in.

Every year the family would travel to worship at Shiloh. And every year, it was the same thing. Peninnah's digs. Hannah crying. Not eating. Her husband would say, why are you crying? Aren't I better to you than ten sons? Which, I think he meant well. But it's kind of like when somebody tries to cheer you up and makes it worse.

So one year, Hannah gets up from the table and goes to pray. And the Bible says, "She was in bitterness of soul, and prayed to the Lord, and wept bitterly." That's First Samuel chapter one, verse ten.

She's praying so hard her lips are moving but no sound's coming out. And the priest, a man named Eli, sees her and thinks she's drunk. He actually says, how long will you be drunk? Put away your wine.

Can you imagine? You're at your lowest. Pouring your heart out to God. And the religious guy thinks you're drunk.

And Hannah says, "No, my lord, I am a woman of a sorrowful spirit. I have not been drinking wine or strong drink, but I poured out my soul before the Lord." That's First Samuel chapter one, verse fifteen.

I poured out my soul. I love that phrase. She didn't give God a polite little prayer. She poured. Everything. All of it.

And Eli says, go in peace. May God give you what you've asked. And then the Bible says this. "So the woman went her way, and ate; and her face was no longer sad." That's First Samuel chapter one, verse eighteen.

Now, notice something. She didn't have a baby yet. Nothing had changed. She wasn't pregnant. Peninnah was still Peninnah. But her face wasn't sad anymore. Something happened when she poured it all out. She left her burden with God, and she walked away lighter.

And eventually, God did give her a son. She named him Samuel, which sounds like the Hebrew for heard by God. And Samuel grew up to be one of the greatest prophets in Israel's history.

But I don't want you to miss this. I can't promise God will give you exactly what you're asking for. I wish I could. Some people pray for a baby and never get one. Some people pray for healing and it doesn't come this side of heaven. I'm not going to pretend that's not real. But I can promise you this. You can pour it out. And God will meet you there. And He can give you peace even before anything changes.

Picture a couple who's been through three rounds of fertility treatment. Each one ended in heartbreak. They stopped going to baby showers. They stopped answering the question, so when are you two having kids? And one night, the wife finally just lies on the bathroom floor and cries out to God. No pretty words. Just, why? I want this so much. And she said afterward, she didn't get an answer that night. But she got up off that floor feeling like God had been in the room with her. And that was enough to get her through the next day.

Psalm sixty-two says, "Trust in him at all times, you people. Pour out your heart before him. God is a refuge for us." That's Psalm sixty-two, verse eight. There it is again. Pour.

So here's what I want to leave with you this week.

First, pour it all out. Don't give God the cleaned-up version. Tell Him how much you want it. Tell Him how much it hurts. Tell Him what people said. Cry if you need to. He can take it.

Second, ignore the Elis. Some people won't understand your pain. They'll say the wrong thing. Even good people. Don't let their misunderstanding keep you from God.

Third, guard your heart from the Peninnahs. If somebody keeps poking at your wound, it's okay to put some distance there. Mute the account. Skip the event. Protect yourself.

Fourth, leave it with God and eat something. Seriously. Hannah got up, ate, and her face changed. After you pray, take care of yourself. Let God hold what you can't.

And fifth, remember your name means heard. Whatever the outcome, God heard you. Samuel's name was a reminder for Hannah. Let it be one for you too.

Your longing isn't too much for God. Pour it out. He's listening.
"""),
        rec("faith_10", "A Seat at the Table", "2 Samuel · Book 10 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_10.1eda5d51f2a2.mp3"), """
Do you ever feel like you don't deserve good things? Like when something nice happens, you're waiting for somebody to realize it was a mistake. Somebody gives you a gift, and you feel awkward. Somebody says I love you, and part of you thinks, you don't really know me. I want to tell you about a guy in Second Samuel named Mephibosheth. Yeah, it's a mouthful. But his story might be one of the best pictures of grace in the whole Old Testament.

Here's the background. King Saul and his son Jonathan were killed in battle on the same day. When the news reached the palace, a nurse grabbed Jonathan's five-year-old son, Mephibosheth, and ran. And in the panic, she dropped him. He was hurt so badly that both his feet were crippled for the rest of his life.

So now he's a kid with a disability, from the fallen king's family, which in those days was dangerous. New kings often wiped out the old king's family so nobody could challenge them. So Mephibosheth grows up hiding in a place called Lo Debar. And Lo Debar basically means no pasture. Nothing. A dry, forgotten place.

Years go by. David is king now. And one day David asks, "Is there yet any who is left of the house of Saul, that I may show him kindness for Jonathan's sake?" That's Second Samuel chapter nine, verse one. David and Jonathan had been best friends. And David had promised Jonathan he'd take care of his family.

They find Mephibosheth. And they bring him to the palace. Imagine how scared he must've been. He probably thought he was about to die. He limps in, and he falls on his face in front of the king.

And David says, "Don't be afraid; for I will surely show you kindness for Jonathan your father's sake, and will restore to you all the land of Saul your father. You will eat bread at my table continually." That's Second Samuel chapter nine, verse seven.

Eat at my table. Not in the servants' quarters. Not once as a nice gesture. Continually. Like one of David's own sons.

And look at Mephibosheth's response. "What is your servant, that you should look at such a dead dog as I am?" That's Second Samuel chapter nine, verse eight.

A dead dog. That's how he saw himself. Not just a dog. A dead one. Worthless. Forgotten.

But David doesn't argue with him. He just keeps showing kindness. And the Bible says Mephibosheth ate at the king's table like one of the king's sons. And it ends with this little detail. He was lame in both his feet. I think that's there on purpose. When he sat at that table, his feet were under it. Hidden. Nobody was looking at what was broken. They were just looking at a son of the king having dinner.

That's what God does for us. We come in thinking, I'm a dead dog. I'm broken. I don't belong here. And God says, sit down. You're family now. Not because of what you did. Because of a promise. Because of somebody else. For us, it's because of Jesus.

Picture a woman who spent her twenties making a mess of her life. Drugs, bad relationships, a couple of arrests. She's clean now, but she still walks into places feeling like everybody knows. When a family she met through a recovery group invites her over for Thanksgiving, she almost doesn't go. She sits in the car out front for twenty minutes. Finally she walks in, and the grandma hugs her like she's known her forever and sets a plate at the table with her name on a little card. She said she cried in the bathroom. Because nobody had saved her a seat in years.

That's the table. That's grace. You don't earn your way there. You're invited.

Ephesians says, "For by grace you have been saved through faith, and that not of yourselves; it is the gift of God, not of works, that no one would boast." That's Ephesians chapter two, verses eight and nine. A gift. You can't earn a gift. You can only receive it. And honestly, receiving is harder for some of us than earning.

So here's what I want to leave you with this week.

First, God's looking for you to show kindness. David went looking for Mephibosheth. Mephibosheth didn't go looking for David. God's not waiting for you to clean up and apply. He's sending for you.

Second, stop calling yourself a dead dog. Whatever name shame gave you, God didn't. Pay attention to what you say about yourself. And when you catch it, replace it with what God says. Child. Loved. Invited.

Third, let your feet be under the table. You don't have to hide your brokenness from God, and He's not staring at it either. Sit down. Eat. Enjoy being family.

Fourth, practice receiving. When someone does something kind for you this week, don't argue. Don't say, oh, you didn't have to. Just say thank you. That's practice for receiving grace from God.

And fifth, go find a Mephibosheth. Who's stuck in Lo Debar near you? Who's been forgotten? A neighbor who lives alone. A coworker who never gets invited. Save them a seat.

You might have walked in thinking you didn't belong. But the King's already set a place for you. Your name's on the card. Come sit down.
"""),
        rec("faith_11", "Under the Broom Tree", "1 Kings · Book 11 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_11.9dc0f60a0954.mp3"), """
You know that kind of tired that sleep doesn't fix? I'm not talking about staying up too late watching something. I mean the tired where you wake up and you're already behind. Where your body's out of bed, but the rest of you is still lying there. Where somebody asks, "How are you?" and you say "Good," because the real answer would take an hour. If that's you right now, I want to sit with you for a few minutes. Because there's a man in the Bible who felt exactly like that. And the way God handled him might surprise you.

His name was Elijah. And honestly, if anybody should've been on top of the world, it was him. He'd just had the biggest win of his life. On Mount Carmel, he stood up against four hundred and fifty prophets of Baal. He prayed, and fire fell from heaven. The whole nation saw it. People fell on their faces and said the Lord is God. Then he prayed again, and the rain came back after three and a half years of drought.

But then one message shows up. Queen Jezebel sends word that she's going to kill him by this time tomorrow. And this man who just called down fire from heaven gets up and runs. The Bible says in First Kings, chapter nineteen, "He himself went a day's journey into the wilderness, and came and sat down under a juniper tree. Then he requested for himself that he might die, and said, 'It is enough. Now, O Lord, take away my life; for I am not better than my fathers.'" That's First Kings chapter nineteen, verse four.

Read that again slowly. "It is enough." That's a man who's done. Not a little discouraged. Done.

And here's what gets me. This happened right after his biggest victory. Not after a failure. After a win. And I think that's something we don't talk about enough. Sometimes the crash comes right after you've been strong for a long time. You held it together through the hospital visits. You kept the house running while your spouse was out of work. You pushed through the busy season at your job. You got everybody through the move, the funeral, the semester. And then, when it's finally over, you just fall apart. And you think, what's wrong with me? Everything's fine now. Why do I feel like this?

Nothing's wrong with you. You're human. Elijah was human too. James says it plainly in the New Testament. "Elijah was a man with a nature like ours." That's James chapter five, verse seventeen. Same tiredness. Same fear. Same moment of, I can't do this anymore.

Picture a nurse who's been pulling doubles for months. She's good at her job. People count on her. She's the one who stays calm when everyone else is panicking. And then one night she gets home, sits in her car in the driveway, and can't make herself go inside. She just sits there. Engine off. Staring at nothing. That's the broom tree. That's the wilderness. And maybe you've had your own version of that driveway.

Or think about a dad who got laid off. He's sending out applications every day. He's smiling at dinner so the kids won't worry. He's telling his wife it'll work out. But inside, he's running on fumes. Every rejection email chips off a little more. Nobody sees it, because he's good at hiding it. That's Elijah too. Strong on the outside. Under the tree on the inside.

So what does God do with a man who's this low? This is the part I love. He doesn't lecture him. He doesn't say, "Elijah, I just sent fire from heaven, where's your faith?" He doesn't give him a pep talk. Look at what actually happens. The Bible says, "He lay down and slept under a juniper tree; and behold, an angel touched him, and said to him, 'Arise and eat!' He looked, and behold, there was at his head a cake baked on the coals, and a jar of water. He ate and drank, and lay down again." That's First Kings chapter nineteen, verses five and six.

God let him sleep. Then God fed him. And then God let him sleep again.

That's it. That was the first step of the healing. Not a sermon. A nap and a meal. And honestly, some of us need to hear that. Sometimes the most spiritual thing you can do is go to bed. We act like rest is weakness. But God built rest into the world from the very beginning. He rested on the seventh day, and He wasn't even tired.

Then the angel comes back a second time. And I love what he says. "Arise and eat, because the journey is too great for you." That's First Kings chapter nineteen, verse seven. Did you catch that? God didn't say, "You should be able to handle this." He said, "This is too much for you." God admitted it. The road really was too long. Elijah wasn't being dramatic. He wasn't weak. The load was just too heavy for one person. And God's answer wasn't, try harder. It was, let Me strengthen you.

There's something freeing about that. You can stop pretending you've got it all handled. God already knows you don't. And He's not disappointed. He's bringing bread.

Now, after Elijah gets his strength back, he travels forty days to Mount Horeb. He goes into a cave. And God asks him a question. "What are you doing here, Elijah?" That's First Kings chapter nineteen, verse nine. And Elijah pours it all out. He says, I've worked so hard for You. Everyone's turned away. They've killed the other prophets. And I'm the only one left. And now they're after me too.

Ever felt like that? Like you're the only one who cares? The only one holding everything together? The only one trying? That feeling is so heavy. And it's usually not true. But when you're exhausted, it sure feels true.

Then God tells him to go stand on the mountain, because the Lord is about to pass by. And here's what happens. "Behold, the Lord passed by, and a great and strong wind tore the mountains, and broke in pieces the rocks before the Lord; but the Lord was not in the wind. After the wind an earthquake; but the Lord was not in the earthquake. After the earthquake a fire passed; but the Lord was not in the fire. After the fire, there was a still small voice." That's First Kings chapter nineteen, verses eleven and twelve.

A still small voice. A gentle whisper.

Elijah was used to God in the fire. That's how God had shown up on Mount Carmel. Big, loud, unmistakable. But this time, when Elijah was broken, God didn't come in the big stuff. He came quietly. Softly. Close enough to whisper.

And I think that's how God often meets us when we're worn out. Not always with a dramatic answer. Sometimes it's quieter than that. A friend who texts at the exact right moment. A verse you read that suddenly feels like it was written just for you. A morning where the heaviness lifts a little, and you can breathe again. That's the whisper. And you can miss it if you're only looking for fire.

Then God does one more thing for Elijah. He gives him the truth he couldn't see. God says, "Yet I reserved seven thousand in Israel, all the knees which have not bowed to Baal." That's First Kings chapter nineteen, verse eighteen. In other words, you're not alone. You never were. There are seven thousand others standing where you're standing. You just couldn't see them from inside that cave.

And God gives him a friend. He sends Elijah to find a young man named Elisha, who becomes his helper and walks with him for the rest of his ministry. God's answer to Elijah's loneliness was a person. Somebody to share the load.

Jesus said something that fits right here. In Matthew eleven He says, "Come to me, all you who labor and are heavily burdened, and I will give you rest." That's Matthew chapter eleven, verse twenty-eight. Notice He doesn't say, come to Me once you've got yourself together. He says come while you're heavy. Come tired. Come worn out. That's the invitation.

And David wrote in Psalm twenty-three, "He makes me lie down in green pastures. He leads me beside still waters. He restores my soul." That's Psalm twenty-three, verses two and three. He makes me lie down. Sometimes God has to make us rest, because we won't do it on our own.

So let me leave you with a few things to carry with you this week.

First, being tired doesn't mean you've failed. Elijah crashed right after his greatest moment. Exhaustion isn't a sign that your faith is weak. It's a sign you've been carrying a lot. Be as kind to yourself as God was to Elijah.

Second, take care of your body, and don't feel guilty about it. God's first answer was sleep, food, and water. So go to bed a little earlier this week. Eat an actual meal, sitting down. Drink some water. Take a walk outside. That's not selfish. That's how God made you.

Third, the journey really might be too much for you alone. That's okay. Stop trying to prove you can do it by yourself. Ask God for strength every morning, even if it's just one sentence. Something like, "Lord, today is too big for me, so please carry me through it."

Fourth, listen for the whisper. Don't only look for the big dramatic answer. Pay attention to the small things. The kind word. The verse that sticks with you. The moment of peace you didn't expect. God is often in the quiet.

And fifth, you're not as alone as you feel. There are people around you who care, even when you can't see them from inside your cave. So this week, tell one person the truth. When someone asks how you're doing, try saying, "Honestly, I'm tired." Call that friend you've been meaning to call. Let somebody help. God sent Elisha to Elijah. He may be sending someone to you right now.

And look, if you're somewhere really dark right now, like Elijah under that tree saying it's enough, please don't sit there alone. Talk to someone today. You can call or text nine eight eight anytime, day or night. Reaching out isn't weakness. It's exactly what Elijah's story shows us. God sends help, and it's okay to take it.

So rest a little. Eat something good. Breathe. And remember what Isaiah wrote. "But those who wait for the Lord will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint." That's Isaiah chapter forty, verse thirty-one.

Your strength will come back. Maybe not all at once. Maybe a little bit at a time, like a meal under a tree, and then another. But it'll come back. The same God who fed Elijah in the wilderness sees you right where you are. And He's not done with you. Not even close.
"""),
        rec("faith_12", "Too Proud for the River", "2 Kings · Book 12 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_12.d34064992909.mp3"), """
Have you ever been offered help that felt beneath you? Maybe somebody suggested counseling, and you thought, I'm not crazy. Maybe a friend said, why don't you just apologize, and you thought, why should I go first? Maybe the doctor said, cut back on the salt and walk thirty minutes a day, and you wanted something more impressive. Sometimes the thing standing between us and healing isn't that the answer's too hard. It's that it's too simple. And our pride won't let us take it.

There's a guy in Second Kings, chapter five, named Naaman. He was the commander of the army of Aram. A big deal. The Bible says he was a great man, highly respected, a mighty man of valor. But then it adds four words. But he was a leper. He had a skin disease that, back then, had no cure. And it would slowly take everything.

In his house there's a young servant girl who'd been captured from Israel. And she tells Naaman's wife, I wish my master would go see the prophet in Samaria. He'd heal him. Think about that girl. Taken from her home. Serving in a foreign house. And she still cared enough about her master to tell him where to find help. That's a whole sermon by itself.

So Naaman loads up silver and gold and fancy clothes and heads to Israel. He pulls up at the prophet Elisha's house with his horses and chariots. And Elisha doesn't even come outside. He sends a messenger who says, go wash in the Jordan River seven times, and you'll be clean.

And Naaman is furious. He says, "Behold, I thought, 'He will surely come out to me, and stand, and call on the name of the Lord his God, and wave his hand over the place, and heal the leper.'" That's Second Kings chapter five, verse eleven. He had a picture in his head of how his healing was supposed to happen. Big ceremony. Waving hands. Respect. And instead he got a messenger and a muddy river.

And he says, aren't the rivers back home better than all the waters of Israel? Couldn't I wash in them? And he turns and leaves in a rage.

But then his servants come up to him. And they say this. "My father, if the prophet had asked you do some great thing, wouldn't you have done it? How much rather then, when he says to you, 'Wash, and be clean?'" That's Second Kings chapter five, verse thirteen.

I love those servants. They basically said, boss, if he'd asked you to do something hard, you would've done it in a heartbeat. Why won't you do something easy?

And Naaman listens. He goes down to the Jordan. Dips once. Nothing. Twice. Nothing. I imagine it got more humbling every time. A powerful general, stripping down, dunking himself in a muddy river while his men watch. Five. Six. And on the seventh time, the Bible says, "his flesh was restored like the flesh of a little child, and he was clean."

Like a little child. He had to become humble like a child to get healed like one.

Picture a guy whose marriage is falling apart. His wife keeps asking him to go to counseling with her. And he keeps saying no. He's a successful guy. Runs a team at work. He's thinking, we can figure this out ourselves. I don't need some stranger telling me how to talk to my wife. Months go by. Things get worse. Finally his brother says, man, you'd hire a consultant at work in a second if the numbers were bad. Why won't you do it for your marriage? And he goes. And it's humbling. He has to hear some hard things. But a year later, they're doing better than they have in a decade.

That's the Jordan. It's not glamorous. It's not what we pictured. But it's where the healing is.

James says it plainly in the New Testament. "God resists the proud, but gives grace to the humble." That's James chapter four, verse six. Pride doesn't just make us annoying. It literally keeps us from grace.

So here's what I'd love for you to take with you this week.

First, ask yourself where you're too proud for the river. Is there help you keep turning down? Advice you keep ignoring? An apology you keep putting off? Be honest.

Second, let go of how you pictured it. Naaman had a script in his head. God didn't follow it. Sometimes the answer comes in a way that feels ordinary, even disappointing. Don't miss it because it's not dramatic.

Third, listen to your servants. Naaman's breakthrough came because people who weren't important in his world told him the truth. Listen to the people around you, even the ones you don't usually take advice from.

Fourth, keep dipping. Naaman didn't get healed on the first dip. Or the fifth. Some healing takes time. Keep going to the meetings. Keep showing up to therapy. Keep praying. Seven is coming.

And fifth, be the servant girl. Somebody near you needs to know where help is. Tell them. Even if you feel small and unimportant. That little girl's one sentence changed a general's life.

There might be a river in front of you right now. It's not fancy. It's kind of embarrassing. But it's where God's waiting. Go get in the water.
"""),
        rec("faith_13", "Your Name Isn't Your Destiny", "1 Chronicles · Book 13 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_13.e83d7f18af65.mp3"), """
Some of us have been carrying a label for a long time. Maybe somebody gave it to you when you were young. The dumb one. The troublemaker. The accident. The one who'll never amount to anything. Or maybe you gave it to yourself after a failure. And that label's been following you around ever since, telling you who you are and what you can expect from life.

First Chronicles opens with nine chapters of names. Just lists of who was whose son. Honestly, it's the part most people skip. But right in the middle of chapter four, the list stops for a moment. And it tells a tiny story about a man named Jabez.

The Bible says, "Jabez was more honorable than his brothers. His mother named him Jabez, saying, 'Because I bore him with sorrow.'" That's First Chronicles chapter four, verse nine.

The name Jabez sounds like the Hebrew word for pain. So his mom basically named him Pain. Imagine growing up with that. Every time somebody called you for dinner, they were saying, hey, Pain. Every time you introduced yourself, you were reminding people that your birth hurt your mother. That's a heavy thing to carry around.

We don't know exactly what happened. Maybe it was a hard birth. Maybe she was going through something terrible at the time. Maybe the dad had left. But whatever it was, her pain got stamped on her son's name.

And I think a lot of us have names like that. Not on our birth certificate, but in our hearts. Things that happened before we could even choose. A dad who left. A family that struggled. A mom who was sick. And we grow up feeling like our story was written in sorrow before we ever had a say.

But here's what Jabez did. The Bible says, "Jabez called on the God of Israel, saying, 'Oh that you would bless me indeed, and enlarge my border! May your hand be with me, and may you keep me from evil, that I may not cause pain!'"

That I may not cause pain. Do you hear that? His name was Pain. And he prayed, God, don't let me become my name. Don't let me pass this on. Don't let me cause what I was named after.

And then the next sentence says, "God granted him that which he requested." That's First Chronicles chapter four, verse ten.

That's it. That's the whole story. Two verses in a long list of names. But it says so much. Jabez didn't accept that his name was his destiny. He went to God and asked for a different story.

Picture a man who grew up with a dad who drank and yelled and sometimes hit. He swore he'd never be like that. But when he became a father, he found himself yelling at his kids in that same voice. And it scared him. He didn't want to become his name. So he got help. He started praying every morning, God, don't let me pass this on. He went to counseling. He started apologizing to his kids when he lost his temper. It wasn't fast. But his kids are grown now, and they'll tell you their dad was safe. He broke it. With God's help, he broke it.

That's Jabez. That's a prayer God answers.

There's a verse in Second Corinthians that fits so well here. "If anyone is in Christ, he is a new creation. The old things have passed away. Behold, all things have become new." That's Second Corinthians chapter five, verse seventeen. New creation. You're not stuck with the name somebody gave you. God gives new names. He did it all through the Bible. Abram became Abraham. Jacob became Israel. Simon became Peter. God's in the business of renaming people.

So let me give you a few things to take with you this week.

First, name your label. What's the name that's been following you? Write it down. Sometimes just seeing it on paper helps you realize it's not actually the truth.

Second, pray the Jabez prayer. You can pray it exactly how he did. God, bless me. Enlarge my life. Keep Your hand on me. And keep me from causing the pain that was caused to me. That's a bold prayer. God likes bold prayers.

Third, break the cycle on purpose. If there's a pattern in your family, anger, addiction, silence, coldness, decide it stops with you. Get help if you need it. That's not weakness. That's courage.

Fourth, let God rename you. Read what the Bible says about you. Forgiven. Chosen. Loved. Child of God. Start agreeing with Him instead of with your old label.

And fifth, be careful what you name others. Our words become labels for our kids, our spouses, our coworkers. Call out what God sees in them, not just what you see on a bad day.

Your story might have started with pain. Mine did too, in some ways. But your beginning isn't your ending. Jabez asked God for a different story. And God said yes. He can do that for you too.
"""),
        rec("faith_14", "We Don't Know What to Do", "2 Chronicles · Book 14 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_14.2ac413435175.mp3"), """
Have you ever had so many things go wrong at once that you just froze? The car breaks down the same week the kid gets sick. The landlord raises the rent right after your hours get cut. You get a bad report from the doctor on the same day your marriage hits a wall. And you stand there thinking, I don't even know where to start. If that's where you are, I want to show you a prayer from Second Chronicles that's helped me more than once.

There was a king of Judah named Jehoshaphat. And in chapter twenty, somebody runs in with terrible news. A huge army is coming. Three nations together. They're already on their way. And Judah doesn't stand a chance.

The Bible says Jehoshaphat was afraid. I appreciate that it says that. Kings get scared too. But here's what he did with his fear. He set himself to seek the Lord. He called everybody together, men, women, children, babies, and they stood there and prayed.

And the prayer he prays is so honest. He reminds God of who He is. He reminds God of what He's done before. And then he ends with this line. "We have no might against this great company that comes against us. We don't know what to do, but our eyes are on you." That's Second Chronicles chapter twenty, verse twelve.

We don't know what to do. A king said that. In front of everyone. No plan. No strategy. Just, we're out of answers, God. We're looking at You.

And I think that's one of the most powerful prayers you can pray. Because a lot of us won't pray until we've got a plan. We want to come to God with our solution and ask Him to bless it. But sometimes the most honest thing is to say, I've got nothing. I don't know. I'm looking at You.

Then God speaks through a man in the crowd. And here's what He says. "Don't be afraid, neither be dismayed by reason of this great multitude; for the battle is not yours, but God's." That's Second Chronicles chapter twenty, verse fifteen.

The battle is not yours.

And then God gives them the strangest battle plan in history. He tells them to go out and face the army, but they won't need to fight. Just stand still and watch. And Jehoshaphat does something wild. He puts the singers in front of the army. The worship team leads the way. And they march out singing, "Give thanks to the Lord, for his loving kindness endures forever." That's Second Chronicles chapter twenty, verse twenty-one.

And the Bible says that when they started singing and praising, God set ambushes against the enemy armies. They got confused and turned on each other. By the time Judah got there, the battle was over. It took them three days just to carry away everything that was left behind.

They sang their way to a victory they didn't have to fight.

Now, I'm not saying that if you just sing a song, your bills will disappear. But I am saying something real happens when we take our eyes off the size of the problem and put them on God. Fear shrinks. Peace grows. And sometimes, God moves in ways we never would've planned.

Picture a single mom who just got laid off two weeks before Christmas. She's got two kids and rent due and no idea what to do. She sits at her kitchen table at midnight with a pile of bills, and all she can pray is, God, I don't know what to do. I'm looking at You. And she turns on some worship music, quietly, so the kids won't wake up, and she just cries and sings along. Nothing changed that night. But she said she went to bed with peace for the first time in two weeks. And over the next month, help came from places she never expected. A neighbor. Her old boss. A family from her kid's school she barely knew.

That's what happens when your eyes are on Him.

So here's what I want you to hold onto this week.

First, it's okay to not know what to do. Say it. Out loud. To God. You don't have to have a plan to pray. Sometimes not having one is exactly where God meets you.

Second, put your eyes on Him. When you're overwhelmed, it's natural to stare at the problem. Try a new habit. Every time you start spinning, stop and say, my eyes are on You.

Third, remember whose battle it is. Some fights are God's, not yours. You can do your part, make the calls, show up. But let Him carry what's too big for you.

Fourth, praise before the answer. Jehoshaphat's people sang before they saw anything. Try it this week. Put on a song that reminds you who God is. Sing it in the car. Thank Him before you see the victory.

And fifth, gather your people. Jehoshaphat didn't face this alone. He called everybody together. Call your people. Ask them to pray with you. Don't fight the big stuff alone.

Whatever army's coming at you right now, you don't have to have the answer. Just keep your eyes on the One who does. The battle is His.
"""),
        rec("faith_15", "Crying and Shouting at the Same Time", "Ezra · Book 15 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_15.a25b2e24a434.mp3"), """
Have you ever felt two completely different things at once? Like at a graduation where you're proud and also sad your kid's growing up. Or moving into a new house after a divorce, excited for a fresh start but grieving what you lost. Or the first holiday after a loved one dies, laughing at a story about them and then crying a minute later. Life's not always one feeling at a time. And there's a moment in the book of Ezra that shows that better than anything I know.

Here's the background. Years earlier, the Babylonians had destroyed Jerusalem. They burned the temple, the place where God's people worshiped, and they hauled the people off to Babylon. For seventy years, the Jewish people lived in exile. A whole generation grew up there. Some of the older folks still remembered what home looked like. The young ones only knew the stories.

Then God moved the heart of a Persian king named Cyrus, and he let them go home. So they head back to Jerusalem, and they find rubble. Everything's broken. And they start rebuilding the temple, one stone at a time.

In chapter three, they finish laying the foundation. Just the foundation. Not the whole building. And they have a celebration. The priests blow trumpets. People sing. And they sing this line. "He is good, for his loving kindness endures forever." That's Ezra chapter three, verse eleven.

And then the Bible tells us something beautiful. All the people shouted with a great shout, because the foundation was laid. But many of the old men who'd seen the first temple wept with a loud voice. And many shouted aloud for joy. And the people couldn't tell the sound of the shouts of joy from the sound of the weeping. The noise was heard far away.

Can you picture that? Some people shouting for joy because they're finally rebuilding. And right next to them, old men crying because they remember how glorious the first temple was, and this new one looks so small. And it all blended together into one sound. You couldn't tell which was which.

I love that God put that in the Bible. Because it means you don't have to pick one feeling. You can grieve what you lost and celebrate what's being rebuilt. At the same time. That's not confusion. That's being human.

Picture a woman who got married again three years after her first husband died. At the wedding, she's so happy. She loves this man. But during the first dance, she catches herself thinking about her first husband. And she feels guilty. Like being happy is betraying him. And then her daughter comes up and whispers, Dad would want you to be happy, Mom. And she cries and laughs at the same time. Both are true.

Or a guy who's starting his business over after the first one went under. He's excited. He's learned so much. But every now and then he drives past the building where his first shop used to be, and his chest gets tight. He's rebuilding, and he's grieving. Both.

Some of us think we can't start over until we stop being sad about what we lost. But that's not how it works. Those old men in Ezra were still crying while the foundation was being laid. The building went up anyway.

And here's the other thing. Rebuilding is slow. In Ezra, after that foundation was laid, opposition came. People tried to stop them. Work stopped for years. But eventually, they finished. Small foundations still lead to finished buildings. Just not overnight.

So here's what I want you to take with you this week.

First, it's okay to feel two things at once. You can be grateful and grieving. Hopeful and hurting. Don't force yourself to choose. God hears both sounds.

Second, don't despise a small foundation. The old men compared the new temple to the old one, and it looked like nothing. But it was a start. Whatever you're rebuilding, celebrate the foundation. Celebrate the first step.

Third, sing the line anyway. He is good, for His loving kindness endures forever. They sang that standing in the rubble. You can say it in the middle of yours.

Fourth, let the old people cry and the young people shout. If you're in a family or a group going through change, make room for both reactions. Don't shame the people who are sad. Don't shame the people who are excited.

And fifth, keep building. Even if it stops for a while. Even when people oppose you. Lay one more stone.

Whatever you lost, it mattered. It's okay to cry about it. And whatever God's helping you rebuild, it matters too. It's okay to shout about that. Let both sounds go up. God hears all of it.
"""),
        rec("faith_16", "I Can't Come Down", "Nehemiah · Book 16 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_16.04be55007ed2.mp3"), """
Have you ever started something good and then gotten pulled off course? You start going to the gym, and then a friend wants to hang out every night. You start reading your Bible in the mornings, and then the phone starts buzzing. You start fixing your finances, and somebody close to you keeps saying, come on, just this once. Sometimes the biggest threat to finishing isn't failure. It's distraction. And Nehemiah has a great answer for that.

Nehemiah was a Jewish man working in the palace of the Persian king. He was the king's cupbearer. A trusted position. And one day he hears that the walls of Jerusalem are still broken down, years after the people went home. The city's defenseless. People are living in shame.

And Nehemiah sits down and weeps. For days. He fasts and prays. Then he asks the king for permission to go rebuild the walls. And the king says yes.

When Nehemiah gets to Jerusalem, he rallies the people, and they start building. Every family takes a section of the wall near their own house. And it's going well. But then the opposition shows up.

There were these guys, Sanballat and Tobiah, who did not want that wall finished. First they mock. They say, what are these feeble Jews doing? If a fox jumped on that wall, it would knock it down. Then they threaten. They plan to attack. So Nehemiah gets creative. The Bible says, "Those who built the wall, and those who bore burdens loaded themselves; everyone with one of his hands worked in the work, and with the other held his weapon." That's Nehemiah chapter four, verse seventeen. One hand building. One hand ready to fight. They kept working even under pressure.

And then Sanballat and Tobiah try something sneakier. They send Nehemiah a friendly invitation. Hey, let's meet. Come down to this village in the plain. Let's talk. But Nehemiah knew they meant to harm him.

And he sends back one of my favorite lines in the Bible. "I am doing a great work, so that I can't come down. Why should the work cease, while I leave it, and come down to you?" That's Nehemiah chapter six, verse three.

I can't come down. I'm doing a great work.

They send the same invitation four times. And four times he says the same thing. Then they try spreading rumors about him. He says, that's not true, you're making it up. And he keeps building.

And the wall was finished in fifty-two days. Fifty-two days. After it had been broken down for years. And the Bible says that when their enemies heard about it, they lost their confidence, because they realized this work had been done by God.

I think a lot of us need to learn to say, I can't come down. Not in a rude way. But with clear priorities. Some invitations aren't evil. They're just not as important as what you're building.

Picture a young dad who decides he's going to stop working late and be home for dinner every night. It goes great for a couple weeks. Then his boss starts scheduling more late meetings. A coworker keeps inviting him out after work. His old buddies want him to join a weeknight league. None of those things are bad. But he's building something. A family that knows their dad shows up. So he learns to say, I can't come down. I've got something more important going on at six o'clock.

Or a woman who's eighty days sober. And people from her old life keep texting. Just come by, we'll catch up. She knows what that means. So she deletes the number. I'm doing a great work. I can't come down.

Later in the book, after the wall's finished, Nehemiah tells the people something else. They'd been crying because they realized how far they'd drifted from God. And he says, "Don't be grieved; for the joy of the Lord is your strength." That's Nehemiah chapter eight, verse ten. The joy of the Lord. That's what fuels the work. Not guilt. Not pressure. Joy.

So here's what I'd love for you to take with you this week.

First, know what your wall is. What's the great work God's given you right now? Your family? Your recovery? Your health? Your marriage? Name it.

Second, practice saying, I can't come down. Not every opportunity is your opportunity. It's okay to say no to good things so you can say yes to the best thing.

Third, build with one hand, guard with the other. Keep working, but be wise. Protect what you're building. Set boundaries. Have accountability.

Fourth, ignore the foxes. People might mock. They might say it'll never last. Let them talk. Keep laying bricks.

And fifth, let joy be your strength. Don't build out of fear or guilt. Build because you love God and you love the people you're building for. That joy will carry you farther than willpower ever could.

Whatever you're building, it's worth finishing. And somebody's going to invite you down. When they do, smile, and tell them you're busy. You're doing a great work.
"""),
        rec("faith_17", "For Such a Time as This", "Esther · Book 17 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_17.e498dec3fb60.mp3"), """
Do you ever wonder why you're where you are? Why you have this job, this neighborhood, this family, this set of friends? Sometimes life feels random. Like you just ended up here by accident. But there's a story in the Bible about a young woman who ended up somewhere she never planned to be. And it turned out she was there for a reason.

Here's something interesting about the book of Esther. God's name isn't mentioned once. Not one time in the whole book. And yet God is all over it. He's working behind the scenes the whole time. Which is kind of how life feels sometimes, isn't it? You can't always see God. But looking back, His fingerprints are everywhere.

Esther was a Jewish orphan being raised by her cousin Mordecai in Persia. The king of Persia, Ahasuerus, got rid of his queen and held a kind of contest to find a new one. And Esther was taken into the palace. She didn't apply for this. She was swept up in it. And the king chose her as queen.

Mordecai told her not to tell anybody she was Jewish. So she kept it quiet.

Then a powerful man named Haman got angry at Mordecai, because Mordecai wouldn't bow down to him. And Haman was so furious that he decided to wipe out not just Mordecai, but every Jewish person in the whole empire. He got the king to sign a law setting a date. On that day, all the Jews would be killed.

Mordecai hears about it, and he sends a message to Esther. You've got to go to the king. Beg him to save our people.

But there's a problem. In Persia, if you walked into the king's throne room without being called, you could be put to death. Unless the king held out his golden scepter to you. And the king hadn't called for Esther in thirty days.

So Esther's scared. And honestly, who wouldn't be? And Mordecai sends back this message. He says, don't think you'll escape just because you're in the palace. If you stay silent, help will come from somewhere else, but you and your family will die. And then he says the line that made this book famous. "Who knows if you haven't come to the kingdom for such a time as this?" That's Esther chapter four, verse fourteen.

For such a time as this. Maybe this is why you're here. Maybe all of it, the orphan years, getting taken to the palace, becoming queen, maybe it was all leading to this moment.

And Esther makes her choice. She says, gather everybody and fast for me. Three days. My maids and I will fast too. And then I'll go to the king, even though it's against the law. "If I perish, I perish." That's Esther chapter four, verse sixteen.

She goes. And the king holds out the scepter. She lives. And through a series of events that only God could arrange, Haman's plan falls apart, and her people are saved.

Picture a woman who works as a receptionist at a doctor's office. It's not her dream job. She sort of fell into it. But one day a teenage girl comes in alone, clearly scared, and while she's waiting, she starts crying. And the receptionist notices. She goes over and sits next to her. And the girl tells her she's in a really bad situation at home. That receptionist was the only adult who noticed. She helped her get connected to people who could help. Wrong job? No. She was there for such a time as this.

Or a guy who got transferred to a new city he didn't want to move to. Lonely. Doesn't know anybody. But his new neighbor just lost his wife, and they start talking over the fence. Then grilling on Saturdays. A year later, that neighbor says, I don't know what I would've done without you. Such a time as this.

Your position isn't random. Your job, your neighborhood, the people in your life. God may have put you there for something.

So here's what I'd like you to take with you this week.

First, look around. Where has God placed you? Your office. Your street. Your kid's school. Your group chat. Ask Him, why am I here?

Second, God's working even when you can't see Him. His name's not in Esther, but He's everywhere in it. When life feels quiet, don't assume He's absent.

Third, your comfort isn't the goal. Esther could've stayed safe in the palace. But she chose to risk it for others. Sometimes the reason you're comfortable is so you can help somebody who isn't.

Fourth, pray before you act. Esther didn't just rush in. She fasted and asked others to pray with her. When you've got something big and scary to do, get people praying.

And fifth, speak up. The scariest part for Esther was opening her mouth. Is there something you need to say? To your boss, your family, someone in power? It might be your moment.

You might feel like you just ended up where you are. But who knows? Maybe you're there for such a time as this.
"""),
        rec("faith_18", "When You Don't Get an Answer", "Job · Book 18 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_18.43566bcb15e5.mp3"), """
There's a kind of suffering that doesn't make sense. You didn't cause it. You didn't deserve it. You were doing your best, and it hit you anyway. The baby who doesn't make it. The good marriage that ends with a phone call from the hospital. The cancer in the friend who never smoked a day in her life. And when it happens, the biggest question isn't how. It's why. Why would God let this happen? I want to sit with that question for a few minutes. Not to give you a neat answer, because honestly, I don't have one. But to show you a man who asked it before us.

Job was a good man. The Bible says he was blameless and upright, someone who feared God and turned away from evil. He had ten kids, huge flocks, servants, the respect of everyone around him. And then in one day, he lost almost all of it. Raiders stole his animals. Fire killed his sheep. And a windstorm collapsed the house where all ten of his children were eating together. All of them died.

And Job tears his robe, shaves his head, falls on the ground, and says, "The Lord gave, and the Lord has taken away. Blessed be the Lord's name." That's Job chapter one, verse twenty-one.

Then it gets worse. He gets painful sores from the top of his head to the bottom of his feet. He's sitting in ashes, scraping his skin with a piece of broken pottery.

Then his three friends show up. And here's the part of the story I wish more people knew. The Bible says when they saw him, they didn't even recognize him. They wept, tore their clothes, and sat down on the ground with him "seven days and seven nights, and no one spoke a word to him, for they saw that his grief was very great." That's Job chapter two, verse thirteen.

Seven days of silence. That was the best thing they did in the whole book. They just sat with him.

Because then they opened their mouths. And they spent chapter after chapter trying to explain why this happened. You must've sinned, Job. God doesn't punish innocent people. Just confess and everything will be fine. They had answers for everything. And every answer hurt Job more.

And Job pushes back. He's honest. Raw. He curses the day he was born. He says, I want to argue my case with God. He asks why over and over. He says things a lot of us would be scared to say out loud.

Finally, God shows up. In a whirlwind. And here's what's surprising. God doesn't explain why. He never tells Job about the conversation in heaven at the start of the book. Instead, God asks Job questions. "Where were you when I laid the foundations of the earth?" That's Job chapter thirty-eight, verse four. He walks Job through the stars, the oceans, the animals, the storms. Basically saying, there's so much here you can't see. I'm holding all of it.

And Job's response isn't, oh, now I understand. It's this. "I had heard of you by the hearing of the ear, but now my eye sees you." That's Job chapter forty-two, verse five. He didn't get an answer. He got God. And somehow, that was enough.

And then God says something to Job's friends that I think is so important. He says, you haven't spoken of Me what is right, as My servant Job has. Job, the one who complained and questioned and argued, God said he spoke right. The friends with all the neat explanations, God said they got it wrong.

Your honest anguish is closer to faith than somebody else's tidy answers.

Picture a couple whose toddler drowned in a neighbor's pool. At the funeral, people said all kinds of things. God needed another angel. Everything happens for a reason. At least you're young, you can have more. Every one of those sentences felt like a knife. But one older man from down the street just came up, hugged the dad, and said, I don't have any words. I'm so sorry. And then he showed up every Tuesday for a year and mowed their lawn without saying anything. That's what they remember. Not the words. The presence.

So let me leave you with a few things this week, especially if you're hurting.

First, you're allowed to ask why. Job did, over and over, and God didn't condemn him for it. Bring your real questions to God. He can handle them.

Second, you may not get the answer, but you can get God. Sometimes He gives explanations. Often He gives Himself. And in the dark, His presence can hold you even when answers can't.

Third, if you're the friend, sit down and be quiet. Don't explain somebody's tragedy. Don't quote a verse to fix it. Just be there. Show up. Mow the lawn. Bring dinner. Cry with them.

Fourth, don't believe everything your friends say about your suffering. If someone tells you this happened because God's punishing you, remember Job. Suffering is not always a sign that you did something wrong.

And fifth, hold on. Job's story didn't end in the ashes. God restored him. That doesn't mean you'll get back exactly what you lost. But it means pain isn't the final chapter.

If you're sitting in the ashes right now, I'm not going to try to explain it. I'm just going to sit here with you for a minute. And remind you that the God who spoke out of the whirlwind sees you. Even if you can't see Him right now. He hasn't left.
"""),
        rec("faith_19", "Talking to Your Own Soul", "Psalms · Book 19 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_19.dc88ebf1ee6c.mp3"), """
Some days you wake up and there's just a heaviness. You can't even explain it. Nothing terrible happened. You've got food, a roof, people who love you. But there's this gray cloud sitting on your chest, and you can't make it move. And then you feel guilty for feeling that way, which makes it heavier. If you've ever been there, the book of Psalms might be the best friend you've got in the Bible.

The Psalms are songs and prayers, a lot of them written by King David, some by others. And what I love about them is how honest they are. They're not all happy. Some are full of praise. But a lot of them are full of tears, anger, fear, loneliness. It's like God put a whole book in the middle of the Bible to say, you can talk to Me like this.

There's one in particular I want to show you. Psalm forty-two. The writer's going through it. He says, "My tears have been my food day and night, while they continually ask me, 'Where is your God?'" That's Psalm forty-two, verse three. Tears for food. Day and night. People asking him, so where's your God now?

And then he remembers better days. He says, I used to go with the crowd to God's house, singing and celebrating. And now he's far away from all of that. Feeling cut off.

And then he does something really interesting. He starts talking to himself. "Why are you in despair, my soul? Why are you disturbed within me? Hope in God! For I shall still praise him for the saving help of his presence." That's Psalm forty-two, verse five.

He's preaching to his own soul. He's saying, hey, soul. Why are you down? I know you're hurting. But hope in God. I'm going to praise Him again someday.

And the thing is, he says it twice in this psalm, and again in the next one. Which tells me it didn't work the first time. He had to keep saying it. That's how it is sometimes. You don't fix depression with one prayer. You keep reminding yourself, over and over, of what's true.

Somebody once said that most of the time we listen to ourselves instead of talking to ourselves. Our thoughts run all day. Nobody loves you. Nothing will change. You'll always feel this way. And we just listen. But the psalmist talked back. He took charge of the conversation.

Picture a guy in his thirties who just can't seem to shake it. Work's fine. Marriage is fine. But every morning, he feels like he's walking through mud. He keeps telling himself to snap out of it. Finally he goes to his doctor and tells the truth. And it turns out there's a real medical side to what he's going through. He starts treatment. He starts seeing a counselor. And he starts something else too. Every morning, before he gets out of bed, he reads one psalm out loud. Not because it magically fixes everything. But because it gives him words to talk back to the heaviness.

I want to say something clearly. If you're dealing with depression, getting help isn't a lack of faith. Doctors and counselors and medicine can be part of how God takes care of you. The psalmist prayed honestly. You can pray honestly and see a doctor. Both.

And if the darkness ever gets to the point where you're thinking about not being here, please call or text nine eight eight. Right away. Day or night. You matter that much.

One more verse. Psalm thirty-four says, "The Lord is near to those who have a broken heart, and saves those who have a crushed spirit." That's Psalm thirty-four, verse eighteen. Near. Not far away, waiting for you to cheer up. Near. Right next to the broken heart.

So here's what I want to leave you with this week.

First, God gave you permission to be honest. Read the Psalms and you'll see people complain, cry, ask why, and say they feel abandoned. That's in the Bible on purpose. You don't have to fake it with God.

Second, talk back to your soul. When those heavy thoughts start, answer them. Out loud if you need to. Why are you so down, soul? Hope in God. You'll praise Him again.

Third, say it more than once. The psalmist repeated himself. You might have to remind yourself every hour. That's okay. Keep saying it.

Fourth, borrow the Psalms. When you don't have words, use theirs. Psalm twenty-three. Psalm forty-two. Psalm one twenty-one. Read them as your own prayers.

And fifth, get help. Talk to a friend. Talk to a counselor. Talk to your doctor. God often sends help through people.

You're not weak for feeling heavy. You're human. And the God who wrote a whole book of honest songs isn't afraid of yours. He's near. Right now. Close to your broken heart.
"""),
        rec("faith_20", "The Power of What You Say", "Proverbs · Book 20 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_20.7224904b74e4.mp3"), """
Can you remember something somebody said to you twenty years ago? I bet you can. Maybe it was something kind. A teacher who said, you're a really good writer. A coach who said, I believe in you. Or maybe it was something that hurt. A parent who said, why can't you be more like your sister? A friend who laughed at you in front of everybody. Words stick. Sometimes for a whole lifetime. And the book of Proverbs has a lot to say about that.

Proverbs is a collection of short sayings, most of them from King Solomon. And the story behind it is actually pretty cool. When Solomon became king, he was young and overwhelmed. And God appeared to him in a dream and said, ask for whatever you want. And Solomon could've asked for money or long life or for his enemies to disappear. But he said, give me an understanding heart, so I can tell right from wrong and lead these people well. And God was so pleased that He gave him wisdom like nobody else had. Proverbs is a lot of that wisdom written down.

And over and over, Proverbs comes back to one thing. Your words.

Chapter eighteen says, "Death and life are in the power of the tongue." That's Proverbs chapter eighteen, verse twenty-one. Death and life. That's strong. Your words can kill something in a person. Or bring something to life.

Chapter fifteen says, "A gentle answer turns away wrath, but a harsh word stirs up anger." That's Proverbs chapter fifteen, verse one. I've seen that one play out in my own house more times than I'd like to admit. Somebody snaps at you, and you snap back, and suddenly it's a fight about everything. Or somebody snaps, and you answer softly, and somehow the whole temperature drops.

Chapter twelve says, "There is one who speaks rashly like the piercing of a sword, but the tongue of the wise heals." That's Proverbs chapter twelve, verse eighteen. Words can stab. And words can heal.

Picture a dad who comes home from a rough day at work. His twelve-year-old son shows him a drawing he made. And the dad, without even really thinking, says, eh, the proportions are kind of off. Then he goes to change his clothes. And that's it for him. He forgot it five minutes later. But the boy stopped drawing. Took him years to pick it back up. The dad didn't mean any harm. But words don't need bad intentions to do damage.

Now picture a grandma who, every time her granddaughter calls, ends the call by saying, I'm so proud of the woman you're becoming. Every single time. The granddaughter's in her thirties now. Her grandma passed away. And she says on her worst days, she can still hear that sentence. It carried her through a divorce. Life and death in the tongue.

There's another verse in Proverbs that a lot of people know. Chapter three. "Trust in the Lord with all your heart, and don't lean on your own understanding. In all your ways acknowledge him, and he will make your paths straight." That's Proverbs chapter three, verses five and six. And I think that connects to our words too. When we're trusting God, we don't have to win every argument. We don't have to have the last word. We can be gentle, because we're not trying to protect ourselves anymore.

So here's what I want to give you for this week.

First, pause before you speak. Especially when you're angry. Count to five. Take a breath. Ask yourself, is this going to bring life or death?

Second, try the gentle answer. The next time somebody comes at you hot, try answering softly. Watch what happens. It won't work every time. But it works more than you'd think.

Third, say the good thing out loud. If you're proud of someone, tell them. If you love someone, say it. Don't assume they know. Words of life don't help anybody if they stay in your head.

Fourth, clean up old wounds. Is there something you said years ago that you know hurt somebody? It's not too late to apologize. Even a short text. I've been thinking about something I said to you, and I'm sorry.

And fifth, ask God for wisdom like Solomon did. Every morning, pray something simple. God, help me say the right things today, and help me keep my mouth shut when I should.

Your words are powerful. More powerful than you probably realize. Somebody's going to remember what you said today. Make it something that brings life.
"""),
        rec("faith_21", "Chasing the Wind", "Ecclesiastes · Book 21 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_21.1020bbd66272.mp3"), """
Have you ever gotten the thing you wanted and still felt empty? You finally get the promotion, and a month later it's just a job again. You buy the house, and then you're stressed about the mortgage. You hit your goal weight, and you still don't like the person in the mirror. We keep thinking the next thing is going to fix it. And it never quite does. There's a whole book in the Bible written by a man who chased everything. And he tells us what he found.

Ecclesiastes was written by someone who calls himself the Teacher, traditionally believed to be King Solomon. And Solomon had it all. More money than anybody. Huge building projects. Gardens, vineyards, servants, music, everything you could want. The Bible says he was the wisest man who ever lived.

And he opens his book with this. "Vanity of vanities, says the Preacher; vanity of vanities, all is vanity." That's Ecclesiastes chapter one, verse two. Some translations say meaningless. The Hebrew word means something like vapor or breath. Like the fog that comes off your coffee. You can see it, but you can't hold it.

He goes through everything he tried. He says he tried pleasure. He said whatever my eyes wanted, I didn't keep from them. He tried work. He built houses and planted vineyards and made pools of water. He tried wisdom. He tried wealth. And at the end of it all, he says, it's all like chasing the wind.

Have you ever tried to catch the wind? You can feel it. It's right there. But you can't grab it.

That's how a lot of us live. Chasing the next thing. Running hard. And then sitting in our nice car at a red light, wondering why we still feel restless.

Picture a guy who spent his twenties and thirties building his career. Long hours. Weekends at the office. He made a lot of money. Nice house, boat, all of it. And then one day his teenage daughter says, Dad, I don't really know you. And it hits him like a truck. He had everything he'd chased. And he'd missed the thing that mattered most.

But Ecclesiastes isn't just a sad book. Along the way, Solomon finds some things that do matter.

In chapter three he says, "For everything there is a season, and a time for every purpose under heaven: a time to be born, and a time to die... a time to weep, and a time to laugh; a time to mourn, and a time to dance." That's Ecclesiastes chapter three, verses one through four. Life comes in seasons. You don't have to make every season the best one. Some are for crying. Some are for dancing. Both are part of it.

In chapter four, he says, "Two are better than one, because they have a good reward for their labor. For if they fall, the one will lift up his fellow; but woe to him who is alone when he falls, and doesn't have another to lift him up." That's Ecclesiastes chapter four, verses nine and ten. People matter more than things. Friendship matters more than achievement.

He says over and over, enjoy your food. Enjoy your work. Enjoy your life with the person you love. Simple things. Ordinary gifts. Not big flashy wins. A good meal with people you love.

And at the very end, he wraps it all up. He says, here's the conclusion of the matter. Fear God, and keep His commandments. That's the whole thing. After chasing everything, he comes back to God.

Jesus said something that fits with all of this. "What will it profit a man, if he gains the whole world, and forfeits his life?" That's Matthew chapter sixteen, verse twenty-six.

So here's what I'd love for you to take with you this week.

First, notice what you're chasing. Be honest. Money? Approval? Followers? Comfort? Write it down. Then ask, if I got it, would it actually satisfy me?

Second, accept your season. If you're in a season of weeping, it's okay. If you're in a season of building, that's okay too. Don't compare your season to someone else's.

Third, invest in people. Two are better than one. Call a friend. Have dinner with your family without phones. Ask your kid about their day and actually listen.

Fourth, enjoy the small gifts. A hot cup of coffee. A walk outside. A good laugh. Solomon, the richest man in the world, ended up saying those are the things to enjoy.

And fifth, come back to God. All the chasing ends in the same place. Him. Not as a rule, but as rest. The thing you've been looking for in everything else was Him all along.

You don't have to keep chasing the wind. You can stop running for a minute. Take a breath. And find out that what you needed was already right there.
"""),
        rec("faith_22", "Catch the Little Foxes", "Song of Songs · Book 22 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_22.a6d671eb9da2.mp3"), """
Most marriages don't fall apart in one big moment. They drift. Little by little. You stop looking up when they walk in. You stop saying thank you. You stop asking how their day was, because you already kind of know. The phone comes to bed with you. Weeks go by without a real conversation. And one day you wake up next to someone who feels like a roommate. Nobody planned that. It just happened slowly.

There's a book in the Bible that's all about love. It's called Song of Songs, or Song of Solomon. And it might surprise you that it's even in there. It's a love poem between a husband and a wife. It's romantic. It's tender. It's honestly a little bit spicy in places. Which tells me God isn't shy about love and marriage. He created it. He thinks it's good.

The couple in this book say beautiful things to each other. They notice each other. They describe each other in detail. He says she's beautiful. She says he's handsome. They long for each other when they're apart. They go looking for each other.

And in chapter two, there's this little line that's always stuck with me. "Catch for us the foxes, the little foxes that plunder the vineyards; for our vineyards are in blossom." That's Song of Solomon chapter two, verse fifteen.

In those days, little foxes would sneak into vineyards and chew on the vines. Not big wolves. Not bears. Little foxes. And they could ruin a whole harvest. Because nobody paid attention to them. They were small. Easy to ignore.

That's how most relationships get hurt. Not by the big stuff. By the little foxes. The sarcastic comment. The forgotten birthday. The eye roll. The always being on your phone. Never saying sorry first. Little things, over and over, chewing on the vines.

Picture a couple who's been married fifteen years. Nothing terrible ever happened. No affair, no big fights. But they barely talk anymore. He watches sports. She scrolls on her phone. They text about groceries and the kids' schedules. And one night, she says, I miss you. And he says, I'm right here. And she says, I know. That's the problem. Little foxes.

But here's the good news. You can catch them. You can patch the vines. Little foxes are small, which means fixing them starts with small things too.

Near the end of the book, the bride says this. "Many waters can't quench love, neither can floods drown it." That's Song of Solomon chapter eight, verse seven. Real love is strong. It can survive a lot. But it still needs tending. A vineyard doesn't stay beautiful by accident.

And I think this book shows us something about how God loves us too. A lot of people have read Song of Songs as a picture of God's love for His people. Passionate. Pursuing. Noticing. God isn't a distant boss. He loves like the man in this poem. He comes looking for us.

Ephesians tells husbands to love their wives just as Christ loved His people and gave Himself up for them. That's the standard. Love that gives. Love that notices. Love that keeps showing up.

Now, if you're single and listening, this isn't just for married people. Every relationship has little foxes. Friendships. Family. Even your relationship with God. Things slowly drift when we stop paying attention.

So here's what I want you to do this week.

First, name your foxes. What are the little things chewing on your relationship? Be honest. Is it your phone? Your tone? Never asking questions? Write down one or two.

Second, catch one fox this week. Just one. If it's your phone, leave it in another room during dinner. If it's sarcasm, try catching yourself before it comes out. Small fixes add up.

Third, notice each other again. The couple in Song of Songs pay attention to each other. Tell your spouse something you love about them. Something specific. Not just, you're great. Something real.

Fourth, go looking for each other. Plan a date. Even if it's just a walk around the block after the kids go to bed. Pursue each other like you did at the start.

And fifth, invite God into it. Pray together. Even a short prayer before bed. It's hard to stay distant from someone you pray with.

Love is strong. Many waters can't put it out. But it still needs tending. So go catch some foxes. Your vineyard's worth it.
"""),
        rec("faith_23", "Spread the Letter Out", "Isaiah · Book 23 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_23.11523b15fce4.mp3"), """
Have you ever gotten a piece of mail that made your stomach drop? A bill you can't pay. A letter from a lawyer. A notice from the school. Test results from the doctor. And you just stand in the kitchen holding it, reading it over and over, and your mind starts racing. What do I do? Who do I call? What if this is as bad as I think? There's a king in the book of Isaiah who got a letter like that. And what he did with it is something I've tried to copy ever since.

His name was Hezekiah, king of Judah. And the most powerful empire in the world at that time, Assyria, had surrounded Jerusalem. They'd already wiped out city after city. And the king of Assyria sends Hezekiah a letter. And it's basically a threat. It says, don't let your God fool you. No other god has been able to save any nation from us. What makes you think yours will?

And in chapter thirty-seven, the Bible tells us what Hezekiah did. "Hezekiah received the letter from the hand of the messengers and read it. Then Hezekiah went up to the Lord's house, and spread it before the Lord." That's Isaiah chapter thirty-seven, verse fourteen.

He spread it out. He took the actual letter, walked into the temple, and laid it open in front of God. Like, here, God. Look at this. Read what they said.

And then he prayed. He said, You are God, You alone. You made heaven and earth. Listen to what they're saying about You. Save us, so everyone will know You're the Lord.

I love the picture of that. He didn't hide the letter. He didn't pretend it wasn't scary. He didn't try to handle it himself first. He took the very thing that terrified him and set it in front of God.

And God answered. Through the prophet Isaiah, God said, I've heard your prayer. And that very night, the Assyrian army was struck down. The king of Assyria went home in defeat. Jerusalem was saved.

Now I can't promise every scary letter you get will disappear overnight. But I can tell you there's something powerful about spreading it out before God. It changes where you're carrying it.

Later in Isaiah, God says some things that I think every worried person needs to hear. Chapter forty-one. "Don't you be afraid, for I am with you. Don't be dismayed, for I am your God. I will strengthen you. Yes, I will help you. Yes, I will uphold you with the right hand of my righteousness." That's Isaiah chapter forty-one, verse ten.

I will strengthen you. I will help you. I will uphold you. Three promises right in a row.

And in chapter forty-three. "When you pass through the waters, I will be with you, and through the rivers, they will not overflow you. When you walk through the fire, you will not be burned, and flame will not scorch you." That's Isaiah chapter forty-three, verse two.

Notice, it doesn't say if you pass through the waters. It says when. Hard things are coming. That's life. But God says, I'll be in the water with you. I'll be in the fire with you.

Picture a woman who gets a letter from her bank saying her house is going into foreclosure. She's been behind for months. She's embarrassed. She hasn't told anyone. That night, she literally lays the letter on her bed, kneels next to it, and prays. God, here it is. I don't know what to do. She doesn't get a miracle check in the mail the next day. But she gets the courage to call a housing counselor in the morning, something she'd been too ashamed to do. And they help her work out a plan. Spreading it before God gave her the strength to take the next step.

So here's what I'd love for you to do this week.

First, find your letter. What's the thing that's scaring you right now? Maybe it's a real piece of paper. Maybe it's an email, a text, or a diagnosis. Name it.

Second, spread it out. Literally, if you can. Put it on the table, on your bed, wherever. And pray over it. Show God what's scaring you. Tell Him everything.

Third, remember who He is. Hezekiah started his prayer by talking about how big God is. Before you get into your problem, remind yourself who you're talking to.

Fourth, hold onto the promises. Write down Isaiah forty-one ten. I will strengthen you. I will help you. I will uphold you. Stick it on your fridge or your mirror. Read it when the fear comes back.

And fifth, take the next step. Sometimes God answers by giving you courage to make the phone call you've been avoiding. Pray, then act.

Whatever came in the mail, whatever the doctor said, whatever's sitting in your inbox right now, you don't have to carry it alone. Spread it out before Him. He's reading it with you.
"""),
        rec("faith_24", "Back on the Wheel", "Jeremiah · Book 24 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_24.3c5ac3ef88fc.mp3"), """
Do you ever feel like you're too broken to be used? Like you've messed up so many times that God must be done with you? Maybe you've been through a divorce. Maybe you've been fired. Maybe you made choices you're ashamed of, and now you look at your life and see nothing but cracks. If that's you, I want to take you to a potter's house.

The prophet Jeremiah lived during a really hard time. Judah was turning away from God, and Jeremiah's job was to warn them. Most people didn't listen. He's sometimes called the weeping prophet because he cried so much over what was happening.

And in chapter eighteen, God tells Jeremiah to go down to the potter's house. So he goes. And he watches a potter working at his wheel, shaping a pot out of clay.

And here's what Jeremiah sees. "When the vessel that he made of the clay was marred in the hand of the potter, he made it again another vessel, as seemed good to the potter to make it." That's Jeremiah chapter eighteen, verse four.

The pot got messed up. Something went wrong. Maybe there was a lump in the clay. Maybe it collapsed on one side. And the potter didn't throw the clay away. He squished it back down and started over. Made it into something new.

And then God says to Jeremiah, can't I do with you just like this potter? Behold, as the clay in the potter's hand, so are you in My hand.

The clay didn't get thrown out. It got remade.

I think that's one of the most hopeful pictures in the whole Bible. Because a lot of us feel like we've been marred. Something went wrong in our lives. Some of it was our fault. Some of it wasn't. And we assume God's going to toss us aside and find better clay. But that's not what potters do. A good potter knows the clay's still valuable. It just needs to be reshaped.

Now, being reshaped isn't always comfortable. The clay gets pressed and pushed and spun. Sometimes what God's doing in our lives feels like that. Like everything's being squished down. But it's not the end. It's the beginning of something new.

Picture a man who spent eighteen years as an accountant. Then he got caught up in a scheme at work and lost everything. His job. His license. A lot of friends. He spent a year feeling like his life was over. Then a friend invited him to volunteer at a program that teaches money skills to people coming out of prison. He started teaching. He found out he loved it. And because of his own fall, the guys listened to him in a way they never would've listened to someone with a perfect record. He became something different. Not the pot he used to be. But maybe a better one.

There's another verse from Jeremiah that a lot of people love. Chapter twenty-nine. God was talking to people who'd been taken into exile, and He said, "For I know the thoughts that I think toward you, says the Lord, thoughts of peace, and not of evil, to give you hope and a future." That's Jeremiah chapter twenty-nine, verse eleven.

Remember, He said that to people who were in exile. Who'd lost everything. Whose lives had collapsed. Hope and a future. Right there in the middle of the mess.

So here's what I want you to take with you this week.

First, you're still in His hands. Marred doesn't mean thrown away. The clay never left the potter's hands. Neither have you.

Second, let Him reshape you. Instead of fighting the process, try praying, God, make me into whatever You want. Even if it's not what I was before.

Third, the new shape might be better. Don't spend all your time grieving the old pot. Be open to what God's making now. It might surprise you.

Fourth, your cracks might help someone else. The things you've been through might be exactly what qualifies you to help somebody going through the same thing.

And fifth, hold onto hope and a future. Write down Jeremiah twenty-nine eleven. Read it every morning this week. God's thoughts toward you are good.

You're not too broken. You're clay on the wheel. And the Potter's still working.
"""),
        rec("faith_25", "New Every Morning", "Lamentations · Book 25 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_25.00f7f2fcbba2.mp3"), """
Sometimes everything falls apart at once. Not one bad thing. Everything. And you look around at your life and it looks like a city after a fire. Your marriage. Your health. Your finances. Your faith. And you're just sitting in the rubble, wondering how you got here and whether anything can ever be good again. There's a book in the Bible written from that exact place. It's called Lamentations.

Lamentations is a book of grief. It was written after the Babylonians destroyed Jerusalem. The city was burned. The temple was gone. People were starving. Families were torn apart. And the writer, traditionally believed to be Jeremiah, sits in the ruins and weeps. The whole book is basically five poems of mourning.

And it doesn't hold back. He says things like, "Is it nothing to you, all you who pass by? Look, and see if there is any sorrow like my sorrow." That's Lamentations chapter one, verse twelve. He describes children asking their mothers for bread. He says he's forgotten what happiness is. He says it feels like God has shut out his prayer.

This is raw. It's dark. And it's in the Bible.

And then, right in the middle of the book, in chapter three, something shifts. After all the grief, he says this. "This I recall to my mind; therefore I have hope." That's Lamentations chapter three, verse twenty-one.

And then he says the verses that have comforted people for thousands of years. "It is because of the Lord's loving kindnesses that we are not consumed, because his compassion doesn't fail. They are new every morning. Great is your faithfulness." That's Lamentations chapter three, verses twenty-two and twenty-three.

New every morning.

Think about where he is when he writes that. He's not sitting in a beautiful garden. He's sitting in ashes. The city's still destroyed. Nothing's been fixed. And still, he says, God's mercy is new every morning.

He's not pretending the pain isn't real. He spent two whole chapters crying about it. But he chooses to remember something else too. That God's compassion doesn't run out. That every single morning, there's a fresh supply.

You know how manna worked in the wilderness? God gave the Israelites bread every morning. But they couldn't store it up. If they tried to save it for tomorrow, it went bad. They had to trust God for new bread every day. I think mercy works that way too. You don't get a lifetime supply all at once. You get enough for today. And tomorrow, there'll be more.

Picture a woman whose husband left her for someone else after twenty-two years. She's devastated. For weeks she can barely get out of bed. And a friend gives her a little card with Lamentations three, twenty-two and twenty-three written on it. She sticks it on her bathroom mirror. And every morning, while she's brushing her teeth and trying not to cry, she reads it. New every morning. Great is Your faithfulness. She said some mornings she didn't believe it. But she read it anyway. And slowly, over months, she started to.

Later in that chapter, he also says, "For the Lord will not cast off forever. For though he cause grief, yet he will have compassion according to the multitude of his loving kindnesses." That's Lamentations chapter three, verses thirty-one and thirty-two. Grief isn't forever. Compassion comes.

So here's what I'd love for you to hold onto this week.

First, it's okay to lament. Lament is a fancy word for being honest about your grief before God. There's a whole book of it in the Bible. You're allowed to cry, to complain, to ask, how long?

Second, choose to remember. Notice he said, this I recall to my mind. It was a choice. In the middle of grief, deliberately remember one true thing about God.

Third, take it one morning at a time. Don't try to figure out how you'll get through the next year. Just this morning. God's mercy is enough for today.

Fourth, put it where you'll see it. Write those verses on a card. Put them on your mirror, your dashboard, your phone screen. Read them when you wake up.

And fifth, look for today's mercy. Each day, find one small sign of God's kindness. A text from a friend. A good cup of coffee. A moment of peace. Write it down. Those add up.

You might be sitting in the rubble right now. I won't pretend it's not real. But tomorrow morning, when the sun comes up, there's going to be fresh mercy waiting for you. And the morning after that too. His compassion doesn't run out. Great is His faithfulness.
"""),
        rec("faith_26", "Can These Bones Live?", "Ezekiel · Book 26 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_26.60056439967c.mp3"), """
Is there something in your life that feels dead? A dream you gave up on a long time ago. A relationship that's gone cold. A part of you that used to be passionate and full of life, and now it's just quiet. Maybe it's your faith. Maybe it's your marriage. Maybe it's your hope that anything will ever change. And if someone asked you, can this come back to life, you'd honestly say, I don't think so. If that's you, there's a story in Ezekiel that was written for you.

Ezekiel was a prophet who lived in exile in Babylon. God's people had lost their homeland. Their temple was destroyed. They felt like their story was over. And God gives Ezekiel a vision.

In chapter thirty-seven, God takes him to a valley full of bones. Dry bones. Not recently dead. Bones that had been lying in the sun so long they were bleached white. Scattered everywhere. The Bible says there were very many, and they were very dry.

And God asks Ezekiel a question. "Son of man, can these bones live?"

What would you say? I mean, the obvious answer is no. They're bones. Dry ones. There's no life left. But Ezekiel gives a really wise answer. He says, "Lord God, you know." That's Ezekiel chapter thirty-seven, verse three.

He doesn't say yes, because that seems impossible. He doesn't say no, because he knows who he's talking to. He just says, You know. Only You know.

And then God tells him to do something strange. Prophesy to the bones. Speak to them. Tell them to hear the word of the Lord.

So Ezekiel does. And as he speaks, there's a rattling sound. And the bones start coming together. Bone to bone. Then tendons appear. Then muscle. Then skin covers them. But they're still not breathing.

So God tells Ezekiel to speak to the breath. To call the wind from the four directions to breathe into them. And when he does, breath enters them. And they come alive and stand up on their feet. The Bible says it was an exceedingly great army.

And then God explains. These bones are My people. They're saying, our bones are dried up, our hope is lost, we're cut off. But I'm going to open your graves and bring you back. I'll put My Spirit in you, and you'll live.

Our hope is lost. That's what they were saying. And God said, I can work with that.

Picture a couple who've been married twenty-five years. They're basically roommates. They haven't been close in years. Somebody asks if their marriage can come back, and they'd both say, probably not. But then they start going to counseling. It's slow. Bone to bone at first. Just learning to talk without fighting. Then some tenderness comes back. Then one night, they laugh together like they used to. Breath. It's not perfect. But it's alive.

Or a man who walked away from God in his twenties. He's in his fifties now. He'd say his faith is dead. But his granddaughter asks him to come to her baptism. And he goes. And something rattles. Something he thought was gone stirs just a little. That's how it starts.

Earlier in Ezekiel, God makes another promise. Chapter thirty-six. "I will also give you a new heart, and I will put a new spirit within you. I will take away the stony heart out of your flesh, and I will give you a heart of flesh." That's Ezekiel chapter thirty-six, verse twenty-six. A heart of stone becomes a heart of flesh. God specializes in bringing dead things back.

So here's what I want to leave you with this week.

First, name your valley. What feels dead to you right now? Be honest about it.

Second, answer like Ezekiel. When you're asked if it can live, you don't have to fake confidence. Just say, Lord, You know. That's faith too.

Third, speak life over it. Ezekiel spoke to the bones. Pray over the dead things. Read God's promises out loud over your marriage, your kids, your dreams.

Fourth, be patient with the process. The bones didn't jump up all at once. First they came together. Then muscle. Then skin. Then breath. Restoration often happens in stages.

And fifth, ask for the breath. You can't bring dead things to life on your own. Ask God's Spirit to breathe into what's dry. That's His specialty.

Can these bones live? Only God knows. But I've seen Him do it before. Don't give up on the valley yet.
"""),
        rec("faith_27", "Even If He Doesn't", "Daniel · Book 27 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_27.a1d00e4aa34a.mp3"), """
Have you ever prayed for something with your whole heart, and it didn't happen? You prayed for your mom to beat the cancer, and she didn't. You prayed the adoption would go through, and it fell apart. You prayed your marriage would be saved, and the papers got signed anyway. And now you're wondering, is my faith broken? Did I not believe enough? I want to tell you about three young men who answered that question before they ever stepped into the fire.

In the book of Daniel, King Nebuchadnezzar of Babylon builds a giant gold statue, ninety feet tall. And he makes a law. When the music plays, everybody has to bow down and worship the statue. Anybody who doesn't will be thrown into a blazing furnace.

Three young Jewish men, Shadrach, Meshach, and Abednego, refuse to bow. They worship God alone. And somebody reports them.

The king's furious. He brings them in and gives them one more chance. And then he says, if you don't bow, you'll be thrown into the furnace. "Who is that god who will deliver you out of my hands?" That's Daniel chapter three, verse fifteen.

And here's what they say. This is chapter three. "Our God whom we serve is able to deliver us from the burning fiery furnace; and he will deliver us out of your hand, O king. But if not, be it known to you, O king, that we will not serve your gods or worship the golden image which you have set up." That's Daniel chapter three, verses seventeen and eighteen.

But if not.

Do you hear what they're saying? Our God can save us. We believe He will. But even if He doesn't, we're still not bowing.

That's a whole different kind of faith. It's not faith in the outcome. It's faith in God. They trusted Him whether He rescued them or not.

The king gets so angry that he orders the furnace heated seven times hotter. It's so hot that the soldiers who throw them in are killed by the flames. And the three men fall into the fire, tied up.

And then the king jumps up. He says, didn't we throw three men in there? Look! I see four men walking around in the fire, unbound, unharmed. And the fourth looks like a son of the gods.

Four men in the fire. God didn't keep them out of the furnace. He met them in it.

When they come out, the Bible says their hair wasn't singed, their clothes weren't scorched, and they didn't even smell like smoke.

Now, I want to be really careful here. Sometimes God does rescue people the way we pray. And sometimes He doesn't. Sometimes people of great faith die young. Sometimes the healing doesn't come this side of heaven. And when that happens, it's not because they didn't believe enough. These three men knew God might not save them. And they trusted Him anyway.

Picture a woman whose son was born with a serious heart condition. She prayed every day for healing. Her whole community prayed. He had surgery after surgery. And when he was six, he passed away. People said all kinds of things. Some even hinted that maybe she didn't have enough faith. And she said something I'll never forget. She said, I believed God could heal him. He chose to heal him in heaven instead of here. And I still trust Him. I don't understand Him. But I trust Him. That's but if not faith.

So here's what I'd love for you to take with you this week.

First, God is able. Don't stop believing that. Pray big prayers. Ask Him for what you need. He can do it.

Second, practice saying, but if not. When you pray, add that line. God, I'm asking You to do this. But if not, I'll still trust You. That's not weak faith. That's strong faith.

Third, if a prayer wasn't answered how you wanted, it's not because you failed. Don't let anybody tell you your faith wasn't big enough. Faith isn't a vending machine.

Fourth, look for the fourth man. If you're in the fire right now, look around. God's there. He might not have kept you out of it, but He hasn't left you alone in it.

And fifth, don't bow. Whatever pressure you're under to give up on God because life got hard, hold on. You can be honest about your pain and still refuse to walk away.

God is able. And even if He doesn't do it your way, He's still worthy. And He's still in the fire with you.
"""),
        rec("faith_28", "The Love That Buys You Back", "Hosea · Book 28 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_28.622969ff2306.mp3"), """
What does it feel like to be loved by someone you've hurt? Not just forgiven. Loved. Chased after. Brought home. Most of us have a hard time imagining that. We figure if we hurt someone badly enough, the love runs out. And honestly, with people, sometimes it does. But there's a prophet in the Bible whose whole life became a picture of a love that doesn't run out.

His name was Hosea. And God told him to do something really hard. Marry a woman named Gomer, knowing she'd be unfaithful to him. And she was. They had children together, but she kept leaving. She went after other men. She ended up in a really bad place. By chapter three, it seems like she'd been sold into some kind of slavery.

And God tells Hosea, go again. Love her again.

So Hosea goes to the marketplace. And he finds his wife being sold. And he buys her back. The Bible says, "So I bought her for myself for fifteen pieces of silver and a homer and a half of barley." That's Hosea chapter three, verse two. He paid for his own wife. A woman who'd betrayed him over and over. And he brought her home.

Why would God ask Hosea to do that? Because He wanted the people of Israel to see what His love for them looked like. They'd been unfaithful to God. Worshiping other gods. Chasing other things. Over and over. And God kept coming after them anyway.

In chapter two God says, "Therefore behold, I will allure her, and bring her into the wilderness, and speak tenderly to her." That's Hosea chapter two, verse fourteen. Speak tenderly. Not yell. Not punish. Speak tenderly. God's like a heartbroken husband who still wants his bride back.

In chapter eleven, God says, "I drew them with cords of a man, with ties of love." That's Hosea chapter eleven, verse four. He talks about teaching His people to walk when they were little. Picking them up in His arms. And how it hurts Him when they turn away.

That's how God feels about you. Not cold. Not indifferent. Heartbroken when you wander. And determined to bring you home.

Now I want to be careful here, because some people listening have been cheated on. And this story might stir up a lot. I want to say clearly, this story isn't telling you that you have to stay in a relationship where you're being hurt. Hosea's story is unique. It's a picture of God's love for us. It's not a rule that every betrayed spouse has to take their partner back. If you've been cheated on, your pain is real, and you need wisdom and support and safety. God sees you.

The main point here is about us and God. Because spiritually, we're all a little bit like Gomer. We drift. We chase things that promise to make us happy. Money, approval, relationships, comfort, all kinds of stuff. And then we end up in the marketplace, so to speak. Empty. Used up. Feeling like nobody would want us now.

And God shows up. He pays the price. That's what Jesus did. He paid for us. Not with silver and barley. With His own life.

Picture a young man who grew up in a believing home. He walked away in college. Partied. Did things he's ashamed of. Ended up broke and alone in another state. He finally calls home, not even sure his parents will answer. And his dad picks up on the first ring and says, son, where are you? I'm getting in the car. That's Hosea. That's God.

So here's what I want to leave you with this week.

First, God's love isn't fragile. It doesn't break when you mess up. It's not based on your performance. He chose you knowing everything.

Second, recognize your marketplace. What have you been chasing that's left you empty? Be honest. Name it.

Third, let Him buy you back. You don't have to earn your way home. The price has been paid. Just come.

Fourth, listen for the tender voice. God's not yelling at you. He's speaking tenderly, inviting you back. If the voice in your head is harsh and condemning, it's probably not His.

And fifth, if you've been betrayed by someone, take care of your heart. Get support. Talk to someone wise. God's love for you isn't asking you to keep getting hurt. It's asking you to know you're worth loving.

You might feel like Gomer right now. Far from home. Not sure anyone would want you. But God's already in the marketplace. He's already paid. And He's saying, come home.
"""),
        rec("faith_29", "The Years the Locusts Ate", "Joel · Book 29 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_29.ab91a611c9da.mp3"), """
Do you ever feel like you've lost years? Years to an addiction. Years to a bad marriage. Years to depression, or a job that sucked the life out of you, or a decision you can't take back. You look back and think, I wasted so much time. I'll never get those years back. There's a little book in the Bible called Joel that talks about exactly that. And it has one of the most hopeful promises I've ever read.

Joel was a prophet in Judah. And at the start of his book, a disaster has hit the land. Locusts. Not just a few bugs. Swarm after swarm of them. Joel describes them like an army. They came in waves, and each wave ate what the last one missed. The crops were gone. The vines were stripped. The fig trees were bare. Even the bark was chewed off the trees.

For a farming people, that was everything. Their food, their income, their future. All gone. Eaten.

Joel calls the people to return to God. In chapter two he says, "Tear your heart, and not your garments, and turn to the Lord, your God; for he is gracious and merciful, slow to anger, and abundant in loving kindness." That's Joel chapter two, verse thirteen. God isn't looking for a big show. He's looking for real hearts.

And then God makes a promise. Chapter two, verse twenty-five. "I will restore to you the years that the swarming locust has eaten."

Restore the years. Not the crops. The years.

Think about that. How do you restore years? Time doesn't go backwards. Nobody can give you back yesterday. But God says He'll restore what was eaten. I don't think that means He'll turn back the clock. I think it means He can bring so much good into the years ahead that the lost years don't have the final word. He can redeem them. Use them. Make something out of them.

And God goes on. He says, you'll have plenty to eat and be satisfied. And you'll praise the name of the Lord who has dealt wondrously with you.

Picture a man who spent fifteen years addicted to alcohol. He lost his marriage. Missed most of his kids growing up. When he finally gets sober in his forties, he's full of regret. All those years, gone. But then something happens. His adult son, who barely spoke to him for a decade, has a baby. And he invites his dad to be part of that little girl's life. And this man becomes the most present, loving grandfather you've ever seen. He shows up to everything. And his son says, you're the dad to her that I always wanted. The years the locusts ate. God's restoring them.

Or a woman who stayed in an abusive relationship for twelve years. When she finally gets out, she feels like her best years are gone. But she starts volunteering at a shelter. And the women there trust her in a way they don't trust anyone else, because she's been where they are. Those twelve years, as painful as they were, are now helping other women get out faster. Restored. Not erased. Redeemed.

Later in Joel there's another famous promise. God says, "I will pour out my Spirit on all flesh; and your sons and your daughters will prophesy. Your old men will dream dreams. Your young men will see visions." That's Joel chapter two, verse twenty-eight. Your old men will dream dreams. It's never too late to dream again.

So here's what I'd love for you to take with you this week.

First, be honest about the loss. Don't pretend those years didn't matter. Grieve them. Name what the locusts ate.

Second, tear your heart, not your clothes. God doesn't need a show. He wants your real heart. Turn back to Him simply and honestly.

Third, don't let regret steal the years you have left. The locusts already ate enough. Don't let regret eat today too.

Fourth, ask God to redeem it. Pray something like, God, You said You'd restore the years. Show me how You can use what I went through.

And fifth, dream again. If God can make old men dream dreams, He can do it for you. What did you used to hope for? Ask Him if it's time to pick it back up.

You can't get yesterday back. But the God who restores the years isn't limited by time. He's still writing. And He's really good at turning eaten fields into harvests.
"""),
        rec("faith_30", "Honest Scales", "Amos · Book 30 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_30.ae0908da3251.mp3"), """
Can I ask you something kind of uncomfortable? How do you treat people when there's nothing in it for you? The waiter who messed up your order. The cashier who's moving slow. The guy at work who can't do anything for your career. The neighbor who's kind of annoying. Because I've noticed that how we treat people who can't help us says a lot about what's really going on in our hearts. And there's a prophet in the Bible who had a lot to say about that.

His name was Amos. And he wasn't a professional prophet. He was a farmer. In chapter seven he says, "I was no prophet, neither was I a prophet's son, but I was a herdsman, and a farmer of sycamore figs; and the Lord took me from following the flock." That's Amos chapter seven, verses fourteen and fifteen. Just a regular guy with dirt under his fingernails. And God sent him to speak to Israel.

At that time, Israel was doing great on paper. The economy was strong. People had nice houses. Some had summer homes and winter homes. And they were very religious. They went to worship. They brought offerings. They sang songs.

But there was a problem. The way they treated people. The rich were cheating the poor. Business owners were using dishonest scales. In chapter eight, Amos describes merchants who couldn't wait for the holy day to be over so they could get back to selling. Making the measure small, and the price great, and dealing falsely with balances of deceit. In other words, they shorted people on what they sold and overcharged them for it. And then they'd show up to worship like everything was fine.

And God says, through Amos, I don't want your songs. I won't listen to your music. Take it away. Instead, "let justice roll on like rivers, and righteousness like a mighty stream." That's Amos chapter five, verse twenty-four.

That's chapter five. And it's a powerful image. Not a little trickle of goodness here and there. A river. Rolling. Constant. Flowing through every part of life.

Here's what God was saying. Your worship doesn't mean much to Me if you're cheating people on Monday. Faith isn't just about what you do at a service. It's about how you run your business. How you treat your employees. Whether you pay people fairly. Whether you're honest when nobody's checking.

Picture a guy who runs a small car repair shop. He's a believer. Prays before meals. Reads his Bible. And one day a single mom comes in with her minivan. She clearly doesn't know anything about cars. It would be so easy to tell her she needs five hundred dollars of work when really it's a fifty-dollar fix. Nobody would know. And he tells her the truth. Fifty bucks. She's so relieved she almost cries. And she tells everybody she knows about the honest mechanic. That's honest scales.

Or a manager who finds out one of her employees is going through a hard time at home and has been late a lot. She could just write him up. Instead she sits down with him, listens, and works out a schedule that helps. That's justice rolling down like a river. Not a big political speech. Just a person treating another person right.

Jesus said it like this. Whatever you did for the least of these, you did for Me.

So here's what I want to leave with you this week.

First, check your scales. Where in your life could you be a little more honest? Taxes, timesheets, expense reports, what you tell customers? Small things matter.

Second, notice the people who can't do anything for you. The custodian. The new kid. The grocery bagger. Learn their names. Treat them like they matter. Because they do.

Third, let your faith show up on Monday. Ask yourself, would the people I work with know I follow Jesus by the way I treat them?

Fourth, don't let worship become a cover. Singing on the weekend doesn't fix cheating during the week. Let what you sing about actually change how you live.

And fifth, remember God uses ordinary people. Amos was a farmer. You don't need a title to do what's right. You just need to be faithful where you are.

God's not just interested in your songs. He's interested in your scales. Let goodness roll through your life like a river. Every day. Toward everyone.
"""),
        rec("faith_31", "The Day You Stood Aside", "Obadiah · Book 31 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_31.2625c218aabb.mp3"), """
Is there someone in your family you haven't talked to in years? Maybe it started with something big. Maybe it was something small that just grew. A fight over Mom's house after she died. Something said at a wedding. Money borrowed and never paid back. And now it's been so long that nobody even remembers exactly how it started. You just know you don't talk. There's a book in the Bible that's only one chapter long, and it's about a family feud that lasted hundreds of years.

The book of Obadiah is about the nation of Edom. And to understand it, you have to go back to Genesis. Remember Jacob and Esau? Twin brothers. Jacob tricked Esau out of his birthright and his blessing. Esau was so angry he wanted to kill him. They eventually made peace, sort of. But their descendants, Israel from Jacob and Edom from Esau, never really did. The grudge got passed down for generations.

And then Babylon attacked Jerusalem. Destroyed it. And what did Edom do? Their brother nation was being crushed. And Edom just stood there and watched. Actually worse. They cheered. They grabbed some of the loot. They even blocked the roads so people escaping couldn't get away.

And God speaks through Obadiah. He says, "In the day that you stood aloof, in the day that strangers carried away his substance... even you were like one of them." That's Obadiah, verse eleven.

The day you stood aside. You didn't throw the first punch, Edom. But you watched your brother get hurt and did nothing. Worse, you enjoyed it.

And God tells them what the root of it was. Verse three. "The pride of your heart has deceived you." That's Obadiah, verse three.

Pride. Edom lived up in the mountains, in cities carved into rock. They felt untouchable. Superior. And that pride let them look down on their brother's suffering and feel nothing.

I think a lot of family grudges are like that. They start with a real hurt. Then pride keeps them going. Who's going to call first? Not me. I was the one who got wronged. And years go by.

And then something happens to the other person. They get sick. They lose a job. Their marriage falls apart. And part of us thinks, well, that's what they get. That's Edom. Standing aside. Maybe even a little glad.

Picture two sisters who stopped talking after their dad's funeral. There was a fight about the will. Words were said. Eight years go by. Then one sister hears through a cousin that the other one's been diagnosed with breast cancer. And her first reaction, she admits it, is, I'm not calling her. She's the one who started this. But that night she can't sleep. And she realizes she's acting just like the person she's mad at. So she calls. And her sister picks up and just starts crying. They didn't fix everything that night. But they started.

Proverbs says, "Pride goes before destruction, and an arrogant spirit before a fall." That's Proverbs chapter sixteen, verse eighteen. And Romans tells us, "Rejoice with those who rejoice. Weep with those who weep." That's Romans chapter twelve, verse fifteen. Not, rejoice when your enemy weeps. Weep with them.

So here's what I'd love for you to take with you this week.

First, name the feud. Is there someone you're not speaking to? A sibling, a parent, an old friend? Be honest about it.

Second, look for the pride. Not just the hurt. The hurt might be completely real. But is pride what's keeping the door shut?

Third, don't stand aside. If someone you're estranged from is going through something hard, don't sit back and watch. Reach out. Even a short message. I heard what you're going through. I'm thinking of you.

Fourth, refuse to enjoy someone else's fall. If you catch yourself feeling glad when someone you don't like struggles, take it to God. Ask Him to soften your heart.

And fifth, don't pass it down. Edom's grudge lasted generations. Don't hand your kids a feud they didn't start. Let it end with you.

You don't have to fix everything overnight. But you can decide not to stand aside anymore. Pick up the phone. The pride's not worth it.
"""),
        rec("faith_32", "Running From God, Mad at Grace", "Jonah · Book 32 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_32.3a5a7300d007.mp3"), """
Have you ever known exactly what God wanted you to do, and gone the other way? Maybe He's been nudging you to forgive someone. Or to apologize. Or to reach out to that person you really don't like. And you've been running. Not physically maybe. But you keep yourself busy, change the subject, do anything but that. If so, you've got a lot in common with Jonah.

Most people know Jonah as the guy who got swallowed by a big fish. But that's not really the main point of the story.

God tells Jonah to go to Nineveh, a huge city in Assyria, and warn them to turn from their wickedness. And Nineveh wasn't just any city. Assyria was Israel's enemy. They were known for being brutal. So Jonah does the exact opposite. Chapter one says, "Jonah rose up to flee to Tarshish from the presence of the Lord." That's Jonah chapter one, verse three. Nineveh was east. Tarshish was way west. He got on a boat headed as far in the other direction as he could go.

And a huge storm hits. The sailors are terrified. And where's Jonah? Asleep in the bottom of the boat. Running from God can make you numb like that.

Eventually he tells them, this is my fault. Throw me overboard. They do. The sea goes calm. And God sends a great fish to swallow him.

Three days and nights in that fish, Jonah prays. And it's a beautiful prayer. He says, "I called because of my affliction to the Lord. He answered me." That's Jonah chapter two, verse two. He thanks God for saving him. And the fish spits him out on dry land.

So God says again, go to Nineveh. And this time Jonah goes. He preaches one short message. In forty days, Nineveh will be overthrown. And the whole city, from the king down, repents. They fast. They put on sackcloth. They turn from violence. And God spares them.

And Jonah is furious.

Here's what he says in chapter four. "I knew that you are a gracious God, and merciful, slow to anger, and abundant in loving kindness." That's Jonah chapter four, verse two. He's not saying it like a compliment. He's saying it like a complaint. I knew You'd do this. I knew You'd forgive them. That's why I ran.

Jonah didn't run because he was scared. He ran because he didn't want his enemies to get grace.

Wow. That's honest. And it's convicting. Because sometimes we're okay with God's grace for us. But for them? The people who hurt us? The people we think don't deserve it? That's harder.

Picture a woman whose father was harsh and cold her whole childhood. Now he's old and dying, and he's become a believer. He wants to make things right. And instead of being glad, she's angry. Why does he get to be forgiven? Why does he get peace at the end, after everything he did? She's Jonah. And honestly, I get it. That kind of hurt is real. But she eventually realizes that her dad getting grace doesn't erase her pain. It just means God's grace is bigger than she thought. Even big enough for him. And for her too.

God ends the book with a question to Jonah. He basically says, shouldn't I care about this great city, with all these people who don't know right from wrong? And the book just ends. We never hear Jonah's answer. I think that's on purpose. The question is for us too.

So here's what I'd love for you to take with you this week.

First, where are you running? What has God been asking you to do that you keep avoiding? Name it.

Second, notice the storms. Sometimes the chaos in our lives is connected to our running. Not always. But sometimes.

Third, it's never too late to turn around. Jonah got a second chance. God came back and said, go again. He'll do the same for you.

Fourth, check your heart toward your Ninevehs. Who do you secretly hope doesn't get grace? Take that to God. Be honest about it.

And fifth, remember you needed grace too. Jonah was swallowed by a fish because he ran from God. And God still saved him. The same grace that rescued you is available for them.

God is gracious, merciful, slow to anger, and full of love. That's good news for you. And it's good news for your enemies too. Stop running. Go to Nineveh.
"""),
        rec("faith_33", "What God Actually Wants", "Micah · Book 33 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_33.52f1b6367828.mp3"), """
Sometimes faith can start to feel complicated. So many rules. So many opinions. Do this, don't do that, pray this way, read this plan, go to this event. And you start wondering, what does God actually want from me? Is it a list? Am I doing enough? There's a prophet named Micah who answered that question in one verse. And I think it might be the clearest summary of what God wants that you'll ever hear.

Micah lived around the same time as Isaiah. And like a lot of the prophets, he was speaking to people who were very religious on the outside but weren't living it out. They'd bring sacrifices. They'd show up for worship. But they were cheating people, taking advantage of the poor, and doing whatever they wanted the rest of the week.

In chapter six, Micah pictures the people asking, what should I bring to God? Should I bring burnt offerings? Calves a year old? Thousands of rams? Ten thousand rivers of oil? Should I give my firstborn child?

They're going bigger and bigger. Like, how much do I have to give to make God happy? What's the price?

And Micah answers with this. "He has shown you, O man, what is good. What does the Lord require of you, but to act justly, to love mercy, and to walk humbly with your God?" That's Micah chapter six, verse eight.

That's it. Three things.

Act justly. Do what's right. Be fair. Be honest. Treat people the way they should be treated.

Love mercy. Not just do mercy. Love it. Enjoy being kind. Look for chances to forgive. Care about people who are hurting.

Walk humbly with your God. Not perfectly. Not impressively. Humbly. Day by day. Step by step. Together.

It's not complicated. It's not a big sacrifice. It's a way of living.

Picture a guy who's been feeling like he's failing at faith. He doesn't pray as much as he thinks he should. He doesn't read his Bible every day. He feels guilty all the time. And then someone shows him Micah six, eight. And he realizes he's been treating faith like a performance. So he starts small. Every morning, he asks God, help me be fair today. Help me be kind. Help me walk with You. That's it. And slowly, faith starts feeling less like a test and more like a relationship.

Now, prayer and Bible reading matter. A lot. But they're part of walking with God, not a way to earn His approval.

Micah also says something beautiful about God's mercy at the end of his book. Chapter seven. "Who is a God like you, who pardons iniquity... He doesn't retain his anger forever, because he delights in loving kindness." That's Micah chapter seven, verse eighteen. And then, "You will cast all their sins into the depths of the sea." That's Micah chapter seven, verse nineteen.

God delights in mercy. And that's why He asks us to love mercy too. He wants us to be like Him.

And there's one more line in chapter seven I love. "Don't rejoice against me, my enemy. When I fall, I will arise." That's Micah chapter seven, verse eight. When I fall. Not if. Walking humbly means you'll stumble sometimes. And you get back up.

So here's what I want to leave you with this week.

First, simplify. If faith has felt overwhelming, come back to these three things. Do justice. Love mercy. Walk humbly.

Second, act justly in one specific way. Pay someone what you owe them. Correct a mistake that benefited you. Stand up for someone being treated unfairly.

Third, love mercy on purpose. Look for a chance to be kind this week when nobody expects it. Forgive someone. Give someone a break.

Fourth, walk humbly. Talk to God like you're walking next to Him. Throughout the day. In the car. On a break. Not a big performance. Just company.

And fifth, when you fall, get up. You're going to mess up. Micah said it. When I fall, I will arise. Don't stay down.

God isn't asking for ten thousand rivers of oil. He's asking for you. Your fairness. Your kindness. Your company. That's it. That's what He wants.
"""),
        rec("faith_34", "You Don't Have to Get Even", "Nahum · Book 34 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_34.b7b59071543d.mp3"), """
Has someone hurt you so badly that you can't stop thinking about it? Maybe they lied about you at work. Maybe they took advantage of your family. Maybe they abused you, or someone you love. And it feels like they got away with it. They're out there living their life, and you're the one stuck carrying the pain. And part of you wants them to pay. Part of you lies awake imagining what you'd say if you saw them again. I want to talk about that today, from one of the smallest and most overlooked books in the Bible.

Nahum is a short book. Three chapters. And it's all about Nineveh. Yes, the same city Jonah preached to. Remember, Nineveh repented back in Jonah's time, and God spared them. But that was about a hundred years earlier. By Nahum's time, they'd gone right back to their old ways. And they were worse than ever. Assyria was crushing nations. They were known for cruelty. They'd destroyed the northern kingdom of Israel. And Judah was terrified of them.

So God sends Nahum with a message. Nineveh's time is up. Justice is coming.

Now, that might sound harsh. But think about how it sounded to the people of Judah. They'd been bullied by this empire for generations. They'd watched their friends and relatives get carried off. And God was saying, I see it. I haven't forgotten. They won't get away with it.

And in the middle of all that, Nahum says one of the most comforting verses in the Bible. Chapter one. "The Lord is good, a stronghold in the day of trouble; and he knows those who take refuge in him." That's Nahum chapter one, verse seven.

A stronghold. A safe place in the day of trouble. And He knows you. He knows who's hiding in Him.

Here's what I think this book teaches us. God sees injustice. He sees what was done to you. And He doesn't shrug it off. He's not okay with it. But that also means you don't have to be the one to make it right. You don't have to carry the job of revenge.

Paul says it in Romans. "Don't seek revenge yourselves, beloved, but give place to God's wrath. For it is written, 'Vengeance belongs to me; I will repay, says the Lord.'" That's Romans chapter twelve, verse nineteen.

Give place. Make room. Step back and let God handle it.

That's not the same as saying what happened was okay. It wasn't. And it's not the same as never seeking justice. If a crime was committed, it's right to report it. If you need protection, get it. But it means you can let go of the burden of making them pay. That's God's job. And He's better at it than you.

Picture a woman whose ex-husband drained their savings and left her with the debt. She spent years so angry she could barely function. Every time she saw a picture of him on social media, smiling with his new girlfriend, she'd feel sick. Finally, a friend asked her, how long are you going to let him live in your head for free? And she started praying something simple every time she thought of him. God, I'm handing him to You. You deal with it. She said it took a long time. But one day she realized she hadn't thought about him in a week. And she felt free.

So here's what I'd love for you to take with you this week.

First, God sees what happened to you. He's not ignoring it. He's not okay with it. Your pain matters to Him.

Second, hand them over. Every time the anger comes up, pray, God, I'm giving this person to You. You're the judge, not me.

Third, get real help if you need it. If someone's still hurting you, or if a crime was committed, you can take action. Talk to someone you trust. Get protection. God works through those things too.

Fourth, run to the stronghold. When the memories hit, don't spiral alone. Hide in God. He's good. He's a safe place in the day of trouble.

And fifth, let it go a little at a time. Letting go isn't a one-time thing. You might have to do it every day for a while. That's okay. Each time, you're a little more free.

God is good. He's a stronghold. And He knows you. You don't have to get even. You can rest. He's got this.
"""),
        rec("faith_35", "Joy When Nothing's Working", "Habakkuk · Book 35 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_35.d77423c3892a.mp3"), """
What do you do when nothing's working? I don't mean one thing went wrong. I mean you look at your life and every area is struggling. Work's bad. Money's tight. The kids are having a hard time. Your health isn't great. And you've prayed, and you've waited, and nothing seems to be changing. There's a prophet in the Bible who ended up in that exact place. And the prayer he prayed at the end of his book has carried people through some of the worst seasons of their lives.

His name was Habakkuk. And his book is different from most of the prophets. Instead of God talking through him to the people, most of it is Habakkuk talking to God. Arguing with Him, really.

He starts with a complaint. Chapter one. "Lord, how long will I cry, and you will not hear?" That's Habakkuk chapter one, verse two. He looks around and sees violence, injustice, wicked people winning. And he says, God, why aren't You doing anything?

And God answers. He says, I am doing something. I'm raising up the Babylonians. And Habakkuk's like, wait, what? The Babylonians are worse than us! How is that the answer?

So he complains again. And then he says something I really respect. He says, I'm going to stand on my watchtower and wait to see what God says. He doesn't walk away. He's confused. He's frustrated. But he waits for God.

And God tells him to trust. That the righteous will live by faith. That justice will come in God's timing.

Then in chapter three, Habakkuk prays. And it ends with these words. "For though the fig tree doesn't flourish, nor fruit be in the vines; the labor of the olive fails, the fields yield no food; the flocks are cut off from the fold, and there is no herd in the stalls: yet I will rejoice in the Lord. I will be joyful in the God of my salvation!" That's Habakkuk chapter three, verses seventeen and eighteen.

Do you hear what he's saying? Even if the crops fail. Even if there's no food. Even if the animals are gone. Even if everything I depend on dries up. Yet I will rejoice in the Lord.

That's not happiness based on circumstances. That's joy rooted in God.

He's not saying the losses don't hurt. He's not saying, I'm fine, everything's fine. He's saying, I've lost almost everything, and I'm still going to find my joy in the One I haven't lost.

Picture a family farmer who goes through three years of drought in a row. His crops fail. He has to sell some of his land. His savings are gone. And one Sunday he stands up in front of a small group of people and reads Habakkuk three out loud, and his voice shakes. Though the fig tree doesn't flourish. And afterward he says, I don't know what's going to happen to my farm. But I know God's still good. And I'm going to keep thanking Him.

Or a mom with a chronically ill child. Hospital stays, medical bills, sleepless nights. And she keeps a little gratitude journal by her bed. Some nights, all she can write is, God, You're still here. Thank You. That's Habakkuk's prayer in today's language.

And then the very last verse of the book says, "The Lord, the Lord, is my strength. He makes my feet like deer's feet, and enables me to go in high places." That's Habakkuk chapter three, verse nineteen. Deer's feet. Deer can climb steep, rocky places without falling. God doesn't always take the mountain away. But He gives you feet that can climb it.

So here's what I'd love for you to take with you this week.

First, bring your complaints to God. Habakkuk did. He asked, how long? and why? That's allowed. God can handle it.

Second, wait on the watchtower. Don't walk away when God doesn't answer fast. Stay. Keep listening. Keep praying.

Third, write your own though and yet. Grab a piece of paper. Write, though, and list what's not working. Then write, yet I will rejoice in the Lord. Read it out loud.

Fourth, find one thing to thank Him for every day. Even on the worst days. Especially then. Gratitude is how joy grows when nothing else is.

And fifth, ask for deer's feet. Instead of only praying for the mountain to move, pray for strength to climb it.

Your fig tree might not be blooming right now. I'm sorry. But your joy doesn't have to wait for the harvest. It can come from the God who's still with you. Right now. In the empty field.
"""),
        rec("faith_36", "He Sings Over You", "Zephaniah · Book 36 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_36.ac9801fc0c4b.mp3"), """
When was the last time you felt like someone was genuinely happy to see you? Not just polite. Actually delighted. Like their face lit up when you walked in. Some of us haven't felt that in a long time. Maybe ever. And if you've never felt that from people, it's really hard to believe God could feel that way about you. Most of us picture God as disappointed. Frowning. Shaking His head. Waiting for us to get it together. But there's a verse in a tiny book called Zephaniah that completely changes that picture.

Zephaniah was a prophet during the reign of King Josiah. And most of his book is pretty heavy. He warns about the day of the Lord, when God will judge sin. He talks about how far the people had wandered.

But then, at the very end of the book, the tone completely changes. It's like the storm clears and the sun comes out. And God says this. Chapter three, verse seventeen.

"The Lord, your God, is among you, a mighty one who will save. He will rejoice over you with joy. He will calm you in his love. He will rejoice over you with singing." That's Zephaniah chapter three, verse seventeen.

Read that again slowly. He will rejoice over you with joy. He will calm you in His love. He will rejoice over you with singing.

God sings. Over you. Because He's happy about you.

Have you ever seen a parent singing to a newborn? They're not singing because the baby did something impressive. The baby can't do anything. It just lies there, cries, and needs diapers changed. The parent sings because they love that baby. That's it. They're delighted just because the baby exists and belongs to them.

That's the picture here. God isn't rejoicing over you because you finally got your act together. He's rejoicing because you're His.

And notice the middle part. He will calm you in His love. Some translations say, He will quiet you with His love. Like a mom rocking a crying baby until they settle. Some of us need that. We're so anxious. So restless. Our minds won't stop. And God wants to quiet us. Not with a lecture. With love.

Picture a young woman who grew up with a dad who was never satisfied. Straight A's? Why not an A plus? Made the team? Why aren't you starting? She spent her whole life trying to make him proud. And she brought that into her faith. She figured God was the same. Always wanting more. Then one day, someone read her Zephaniah three seventeen. And she said, I didn't know God could be happy about me. She cried for a long time. And slowly, she started believing that maybe she wasn't a disappointment to Him after all.

In the verses right after, God says, I will deal with all who oppress you. I'll save the lame. I'll gather the outcast. I'll give them praise and honor where they were put to shame. And I'll bring you home.

The ones who were limping. The ones who'd been left out. God gathers them and sings over them.

So here's what I'd love for you to take with you this week.

First, God is with you. Among you. Not far away. Right here. Start there.

Second, God is happy about you. Not just tolerating you. Delighted. Try saying it out loud. God is happy about me. It might feel weird. Say it anyway.

Third, let Him quiet you. When you're anxious, sit still for a few minutes. Breathe. Picture God calming you like a parent with a child. You don't have to fix anything in that moment. Just be still.

Fourth, imagine Him singing. I know that sounds strange. But when you're lying in bed tonight, picture the God of the universe singing over you. Not because you earned it. Because you're His.

And fifth, pass it on. Look for someone this week you can delight in. Let your face light up when they walk in. Tell your kid you're happy they exist. Show someone what God's love looks like.

You might feel like a disappointment. Like God's tired of you. But that's not what He says. He says He's rejoicing. He's singing. Over you. Right now.
"""),
        rec("faith_37", "The Bag With Holes", "Haggai · Book 37 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_37.3aeda436800e.mp3"), """
Do you ever feel like you're working so hard and getting nowhere? You get a raise, and somehow there's still not enough. You buy the thing, and you still feel empty. You're busy every second of every day, and at the end of the week you can't figure out where it all went. It's like you're pouring water into a bucket with a hole in the bottom. There's a little book in the Bible called Haggai that talks about exactly that.

Haggai was a prophet who spoke to the Jewish people after they'd come home from exile in Babylon. When they first got back, they started rebuilding God's temple. But then they ran into opposition, got discouraged, and stopped. And years went by. The temple sat half finished.

But in the meantime, the people were building their own houses. Nice ones. With paneling on the walls. They were focused on their own lives, their own comfort.

And they were struggling. Crops weren't doing well. Money never seemed to stretch. And God sends Haggai with this message. Chapter one.

"Consider your ways. You have sown much, and bring in little. You eat, but you don't have enough. You drink, but you aren't filled with drink. You clothe yourselves, but no one is warm; and he who earns wages earns wages to put them into a bag with holes in it." That's Haggai chapter one, verses five and six.

A bag with holes in it. That's such a good picture. You work and work, and you put your paycheck in the bag, and somehow it just leaks out.

And God says, consider your ways. Stop and think about this. Why is this happening? And His answer is, because My house lies in ruins while each of you is busy with your own house.

Now, I want to be careful. This isn't saying that if you go to services more, you'll get rich. That's not the point. The point is about priorities. They'd put God last. They told themselves, the time hasn't come yet to rebuild God's house. We'll get to it later. And everything else in their lives felt empty because the center was empty.

Jesus said something that fits so well here. "But seek first God's Kingdom and his righteousness; and all these things will be given to you as well." That's Matthew chapter six, verse thirty-three. Seek first. Not after everything else is taken care of. First.

Picture a guy who's working sixty hours a week. He keeps telling himself, once I get the promotion, I'll slow down. Once the house is paid off, I'll spend more time with the kids. Once things calm down, I'll get back to worship and prayer. But things never calm down. And he feels empty all the time, even though he's doing well on paper. Finally, he decides to start small. Ten minutes every morning with God before he checks his email. Sunday mornings off, no matter what. Dinner with his family three nights a week. And it's funny. His bank account didn't change much. But the bag stopped leaking. He felt full for the first time in years.

And here's the beautiful part. When the people listened and started rebuilding, God sent Haggai with a new message. Chapter two. "Be strong... and work, for I am with you." That's Haggai chapter two, verse four. And He said, from this day on, I will bless you.

So here's what I want you to take with you this week.

First, consider your ways. Sit down and honestly look at where your time and money go. What's at the center of your life right now?

Second, notice the holes. Where do you feel empty, even when you're getting what you want? That emptiness might be telling you something.

Third, stop saying, later. The people in Haggai said it wasn't time yet. Don't wait for life to calm down. It won't. Put God first now.

Fourth, start with something small. Ten minutes in the morning. One day a week set aside. A portion of your paycheck given first. Small first steps change the whole direction.

And fifth, be strong and work, because He's with you. Rebuilding your priorities takes effort. But you're not doing it alone.

You don't have to keep pouring your life into a bag with holes. Put God at the center. And watch what happens to everything else.
"""),
        rec("faith_38", "Don't Despise Small Beginnings", "Zechariah · Book 38 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_38.b4880c036353.mp3"), """
Have you ever started something and felt embarrassed by how small it was? Your first business with three customers. A Bible study with two people. A savings account with forty dollars in it. A recovery that's only on day three. And you compare it to where you want to be, or to what other people have, and it feels like nothing. Like why even bother. If that's how you feel, there's a verse in Zechariah I want you to hear.

Zechariah was a prophet who worked alongside Haggai. Same time period. The Jewish people had come back from exile and were rebuilding the temple. And it was going slowly. Really slowly. The people in charge of the work were a governor named Zerubbabel and a high priest named Joshua. And they were discouraged.

Remember, the old people who'd seen the first temple, Solomon's temple, were crying because this new one looked so small compared to it. Solomon's temple had been covered in gold. This one was built by poor people who'd just come home from exile. And there was opposition. People kept trying to stop the work. It must have felt hopeless.

And God sends Zechariah with a message for Zerubbabel. Chapter four. "Not by might, nor by power, but by my Spirit, says the Lord of Armies." That's Zechariah chapter four, verse six.

Not by might. Not by power. Not by how strong you are or how much money you've got or how many people are behind you. By My Spirit. God was saying, this isn't going to get done because you're impressive. It's going to get done because I'm in it.

And then a few verses later, God asks a question. "For who has despised the day of small things?" That's Zechariah chapter four, verse ten.

In other words, who are you to look down on small beginnings? Who decided that small means unimportant?

And God promises that Zerubbabel's hands laid the foundation of this house, and his hands would finish it. Small start. Finished building.

I think a lot of us despise our small beginnings. We think if it's not big right away, it doesn't count. But almost everything important starts small. Every oak tree was once an acorn. Every marathon runner once ran their first mile. Every strong marriage had a first awkward date.

Jesus talked about this too. He said the Kingdom of God is like a mustard seed. The smallest of seeds. But when it grows, it becomes a tree big enough for birds to nest in its branches.

Picture a retired teacher who notices kids in her neighborhood don't have anywhere to go after school. So she opens her kitchen table two afternoons a week for homework help. Two kids show up. Just two. She almost quits. But she keeps going. Two years later, it's twenty kids, three volunteers, and a room at the library. Small things.

Or a man who's been in debt for years. And he finally decides to start paying it off. His first payment is fifty dollars on a balance of forty thousand. It feels pointless. But he keeps going. Month after month. Five years later, he makes his final payment. And he frames that first fifty-dollar receipt. Because that's where it started.

So here's what I'd love for you to take with you this week.

First, stop comparing your beginning to someone else's middle. You're seeing their year ten. You're on day one. That's not a fair comparison.

Second, honor the small start. Whatever you're building, the first step matters. Celebrate it. Don't despise it.

Third, remember it's not by might. You don't have to be the strongest or the smartest. God's Spirit does the heavy lifting. Your job is to keep showing up.

Fourth, keep going. Most things fail not because they start small, but because people quit before they grow. Keep laying stones.

And fifth, plant a seed this week. Start something small. Pray for five minutes. Save ten dollars. Text one friend. Write one page. Small things grow.

Your small beginning isn't small to God. He sees what it's going to become. Don't despise the day of small things. That's where every great thing starts.
"""),
        rec("faith_39", "Turning Hearts Toward Home", "Malachi · Book 39 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_39.031b1d3a5c29.mp3"), """
Some of the deepest wounds people carry come from their parents. A father who was never there. A mother who was cold. A dad who only noticed you when you messed up. And some of the deepest regrets people carry are about their own kids. The game they missed. The years they worked too much. The way they yelled. The distance that grew and never closed. If either of those is you, I want to show you the very last words of the Old Testament.

Malachi is the last book in the Old Testament. After this, there are about four hundred years before Jesus is born where God doesn't send any new prophets. So whatever Malachi says at the end, those are the words that hang in the air for four centuries.

Most of the book is God confronting His people. They'd gotten lazy and cynical about their faith. They were bringing God their leftovers. Sick animals instead of their best. Some men were divorcing their wives carelessly. People were saying, what's the point of serving God anyway?

But even in all that, God says something steadying. Chapter three. "For I, the Lord, don't change." That's Malachi chapter three, verse six. People change. Moods change. Circumstances change. God doesn't. His promises are the same as they were.

And there's a sweet little moment in chapter three too. It says that the people who feared the Lord talked with each other, and the Lord listened and heard, and a book of remembrance was written before Him for those who feared Him. God was keeping a record of the faithful ones. Not the famous ones. Just the regular people who kept honoring Him when everybody else had given up.

And then the very last verses of the Old Testament. God promises to send Elijah the prophet before the great day of the Lord. And then this. Chapter four, verse six. "He will turn the hearts of the fathers to the children, and the hearts of the children to their fathers."

That's how the Old Testament ends. Not with a battle. Not with a temple. With families coming back together. Fathers turning toward their kids. Kids turning back toward their fathers.

I think that tells us how much God cares about this. Out of everything He could've said last, He talked about the relationship between parents and children.

And when the New Testament begins, the angel who announces John the Baptist's birth quotes this exact promise. John would come to turn the hearts of the fathers to the children. God picked up right where He left off.

Picture a man in his sixties who barely talked to his son for twenty years. They'd had a falling out when his son was a teenager. The father was stubborn. The son was angry. Years went by. Then the dad had a heart attack. Lying in the hospital, he realized he might die without ever fixing it. So when he got home, he wrote his son a letter. He didn't make excuses. He just said, I was wrong. I'm sorry. I've missed you every day. And a week later, his son called. They talked for three hours. Turned hearts.

Or a young woman whose father walked out when she was eight. She'd spent her whole life angry at him. He's sick now and has reached out a couple of times. And she's been ignoring it. But one day she decides, for her own sake, to call him back. Not because he deserves it. Because she doesn't want to carry this forever. Reconciling doesn't always mean everything gets fixed. Sometimes it's just opening a door.

I want to say something important here. If a parent abused you, turning your heart toward them doesn't mean pretending it didn't happen or putting yourself back in danger. Sometimes turning your heart means working toward forgiveness in your own heart while still keeping safe boundaries. Talk to someone wise about what that looks like for you.

So here's what I'd love for you to take with you this week.

First, God never changes. Whatever's shifting in your life right now, He's steady. You can lean on that.

Second, God remembers the faithful. Even when nobody else notices you doing the right thing, He's keeping a record.

Third, if you're a parent, turn toward your kids. Put the phone down. Ask about their day. Apologize when you get it wrong. Tell them you love them. It's never too late to start.

Fourth, if you're carrying a wound from your parents, bring it to God. Ask Him to begin turning your heart. That might mean reaching out. It might mean forgiving from a distance. Let Him guide you.

And fifth, pray for your family. Pray Malachi four six over your home. God, turn the hearts of the parents to the children, and the children to the parents. Start here.

The Old Testament ended with a promise to heal families. God still cares about that. And He's not finished with yours.
"""),
        rec("faith_40", "When You Start to Sink", "Matthew · Book 40 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_40.859270e628ba.mp3"), """
Have you ever started something in faith and then panicked halfway through? You took the job. You moved to a new city. You said yes to the hard thing. And at first, you felt brave. Then reality hit. The bills came. The loneliness came. The doubts came. And you started sinking. There's a story in Matthew about one of Jesus' closest friends who knew exactly what that felt like.

It's in chapter fourteen. Jesus had just fed five thousand people with five loaves and two fish. Then He sends His disciples out across the lake in a boat while He goes up on a mountain to pray. During the night, a storm kicks up. The wind's against them. The waves are beating on the boat. They're getting nowhere.

And sometime between three and six in the morning, they see someone walking toward them on the water. And they freak out. They think it's a ghost. And Jesus calls out, "Cheer up! It is I! Don't be afraid." That's Matthew chapter fourteen, verse twenty-seven.

And Peter, being Peter, says, Lord, if it's You, tell me to come to You on the water.

And Jesus says one word. Come.

And Peter gets out of the boat. Think about that for a second. In the middle of a storm, at night, he swings his legs over the side and steps onto the waves. And he walks. On water. Toward Jesus.

But then the Bible says, "When he saw that the wind was strong, he was afraid, and beginning to sink, he cried out, saying, 'Lord, save me!'" That's Matthew chapter fourteen, verse thirty.

He saw the wind. He took his eyes off Jesus and looked at the storm. And he started going down.

And then there's this beautiful line. "Immediately Jesus stretched out his hand, took hold of him." That's Matthew chapter fourteen, verse thirty-one.

Immediately. Jesus didn't wait. He didn't let Peter struggle for a while to teach him a lesson. Immediately. He reached out and grabbed him.

Now, Jesus does say, "You of little faith, why did you doubt?" But I don't think He said it angrily. I picture Him saying it gently, maybe even with a little smile, while He's holding Peter up. Like, buddy, you were doing it. Why'd you look away?

And here's something I don't want you to miss. Peter's the only one who got out of the boat. Eleven other guys stayed where it was safe. Peter sank, sure. But he also walked on water. Nobody else in that boat can say that.

Picture a woman who decided to go back to school at forty to become a nurse. She was so excited at first. Then the first semester hit. Anatomy exams. Clinical shifts. Juggling her kids. One night she sat at her kitchen table at two in the morning, crying over a textbook, and thought, what was I thinking? I can't do this. She was sinking. And she prayed, Lord, help me. That's it. And the next day, a classmate offered to study with her. Her mom offered to watch the kids on exam nights. Jesus reached out His hand. She graduated two years later.

Earlier in Matthew, Jesus also says, "Don't be anxious for tomorrow, for tomorrow will be anxious for itself. Each day's own evil is sufficient." That's Matthew chapter six, verse thirty-four. In other words, don't stare at the whole storm. Focus on the step in front of you, with your eyes on Him.

So here's what I'd love for you to take with you this week.

First, it's good that you got out of the boat. If you've stepped out in faith and now you're struggling, don't beat yourself up. You did something brave.

Second, notice when you're looking at the wind. What's got your attention right now? The bills? The diagnosis? The opinions? Those things are real. But they can pull your eyes off Jesus.

Third, pray the three-word prayer. Lord, save me. You don't need anything fancier. Peter didn't.

Fourth, expect His hand. Immediately, Jesus reached out. Look for how He's reaching toward you. A friend. A verse. An unexpected help. Grab hold.

And fifth, take today's step. Don't try to cross the whole lake in your head. Just today. Just the next step. Eyes on Him.

You might be sinking right now. But you're not alone out there. Jesus is closer than the waves. Reach up. He's already reaching down.
"""),
        rec("faith_41", "Friends Who Carry You", "Mark · Book 41 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_41.b95119cf1e87.mp3"), """
Who would carry you if you couldn't walk? I mean that literally and not literally. If your life fell apart tomorrow, who would show up? Who'd bring food, sit with you, pray for you when you couldn't pray for yourself? And here's the other question. Whose stretcher are you carrying? There's a story in Mark that I think is one of the best pictures of friendship in the whole Bible.

It's in chapter two. Jesus is in a house in Capernaum. And word has gotten out. So many people crowd in that there's no room left. Not even at the door. People are packed in, standing outside, trying to hear Him.

And four men show up carrying a friend of theirs on a mat. He's paralyzed. Can't walk. And they want to get him to Jesus. But they can't get through the crowd.

So what do they do? They go up on the roof. Houses back then had flat roofs made of beams, branches, and packed mud. And these guys start digging. They tear a hole in somebody's roof. Dirt and pieces falling on everybody inside. Can you imagine being in that room? Jesus is teaching, and suddenly there's debris coming down from the ceiling.

And then they lower their friend down on his mat, right in front of Jesus.

And the Bible says something I think is so important. "Jesus, seeing their faith, said to the paralytic, 'Son, your sins are forgiven you.'" That's Mark chapter two, verse five.

Seeing their faith. Not just the paralyzed man's faith. Their faith. The friends. The ones who carried him and dug through the roof.

And then Jesus heals him. Tells him to get up, take his mat, and go home. And he does. In front of everybody. And the people are amazed and give glory to God.

Here's what gets me about this story. The paralyzed man couldn't get to Jesus on his own. He needed friends. And not just any friends. Friends who were willing to get creative, get dirty, and do something kind of crazy to help him.

Sometimes we're the guy on the mat. We can't get to Jesus by ourselves. Our faith is weak. We're depressed or grieving or stuck. And we need people who'll carry us.

And sometimes we're supposed to be the friends. The ones who notice when somebody's stuck and do whatever it takes to help.

Picture a man who went through a really bad depression after his wife left. He stopped going to work. Stopped answering his phone. And three guys from his Bible study noticed. They showed up at his apartment. Knocked until he answered. They didn't lecture him. They just started showing up. One cleaned his kitchen. One drove him to a doctor's appointment. One just sat with him and watched football. They prayed for him when he couldn't pray. And months later, when he started getting better, he said, I don't know if I'd be here if those guys hadn't torn through my roof.

Or a young mom with postpartum depression. Her friends set up a meal schedule. One of them came over twice a week just to hold the baby so she could sleep. Another one helped her find a counselor. They carried her mat.

Galatians says, "Bear one another's burdens, and so fulfill the law of Christ." That's Galatians chapter six, verse two. That's what these four friends did. They literally carried the burden.

So here's what I want you to take with you this week.

First, let people carry you. If you're on the mat right now, don't be too proud to accept help. Answer the door. Say yes when someone offers.

Second, find your four. Who are the people who'd tear through a roof for you? If you don't have them, start building those friendships now. Join a group. Invite someone for coffee.

Third, be a roof tearer. Who do you know who's stuck right now? Don't just say, let me know if you need anything. Do something specific. Bring food. Drive them somewhere. Show up.

Fourth, your faith can help someone else. Jesus saw their faith. When someone you love can't believe right now, believe for them. Pray for them. Bring them to Jesus.

And fifth, don't be scared of a little mess. Tearing a roof is messy. Real friendship is messy. Do it anyway.

We're not supposed to do this alone. Not the faith. Not the hard times. Not life. Somebody might be waiting for you to pick up their stretcher. And somebody might be ready to carry yours.
"""),
        rec("faith_42", "He Ran", "Luke · Book 42 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_42.de94b6bb1dfa.mp3"), """
What do you think God's face looks like when you come back to Him? I mean after you've wandered. After you've messed up big time. After you've been gone for months or years. A lot of us picture a stern face. Arms crossed. A lecture coming. Well, where have you been? But Jesus told a story that paints a completely different picture. It's probably the most famous story He ever told.

It's in Luke, chapter fifteen. A man has two sons. And the younger son comes to him one day and says, give me my share of the inheritance. Now, in that culture, that was basically saying, I wish you were dead. I want your money now. I don't want you.

And the father gives it to him. And the son takes off to a far country and wastes every penny on wild living. Then a famine hits. And he's broke. He ends up feeding pigs. For a Jewish young man, that's about as low as you could go. He's so hungry that he's jealous of the pig food.

And then the Bible says, "But when he came to himself." That's Luke chapter fifteen, verse seventeen. He came to his senses. He thinks, my dad's servants have more than enough to eat, and I'm out here starving. I'll go home. I'll say, Father, I've sinned against heaven and against you. I'm not worthy to be called your son. Make me like one of your hired servants.

So he starts walking home. Practicing his speech. Probably expecting the worst.

And here's the line that wrecks me every time. "But while he was still far off, his father saw him, and was moved with compassion, and ran, and fell on his neck, and kissed him." That's Luke chapter fifteen, verse twenty.

While he was still far off, his father saw him. Which means the father had been watching. Looking down that road. Maybe every day since his son left.

And he ran. In that culture, older men didn't run. It was considered undignified. You'd have to pick up your robe and show your legs. But this father didn't care. He ran to his son.

And the son starts his speech. Father, I've sinned. I'm not worthy to be called your son. And the father doesn't even let him finish. He turns to the servants and says, bring the best robe. Put a ring on his finger. Shoes on his feet. Kill the fattened calf. Let's celebrate! For this son of mine was dead and is alive again. He was lost and is found.

The son was ready to beg to be a servant. The father wouldn't even hear it. He was home as a son.

That's what God's like. That's what Jesus was telling us. When you come back, God doesn't stand there with His arms crossed. He runs.

But there's another son in this story. The older brother. He'd stayed home. Worked hard. Never left. And when he hears the party, he's furious. He won't go in. He says, I've served you all these years, and you never threw me a party. But this son of yours wastes your money, and you kill the fattened calf for him?

And the father goes out to him too. He pleads with him. Son, you're always with me. Everything I have is yours. But we had to celebrate. Your brother was lost and now he's found.

Some of us are the younger son. We wandered. And some of us are the older brother. We stayed, but our hearts got bitter and proud. Either way, the father comes looking.

Picture a woman who grew up in a believing home but walked away at nineteen. She spent ten years doing things she's ashamed of. And one night, alone in a motel room, she prays for the first time in a decade. God, I don't even know if You want me back. And she said the strangest thing happened. She felt like God was running toward her. Not angry. Glad. She cried all night. It's been years, and she says that night still feels like coming home.

So here's what I'd love for you to take with you this week.

First, come to yourself. If you've been far away, stop and look at where you are. It's not too late to turn around.

Second, you don't need a speech. The son practiced his, but the father didn't need it. Just come home. God's already watching the road.

Third, you're a son or a daughter, not a servant. Don't come back expecting to earn your place. You're family. Put on the robe. Wear the ring.

Fourth, check for older brother bitterness. Are you resentful when other people get grace? Do you feel like you've earned more? Let the father come out to you too.

And fifth, celebrate when people come home. When someone returns to God, don't keep score. Throw the party. Be glad.

Wherever you are right now, whatever pig pen you're in, God's looking down the road for you. And the moment you turn toward Him, He's going to run.
"""),
        rec("faith_43", "Fully Known, Fully Loved", "John · Book 43 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_43.395593bf9d14.mp3"), """
Do you ever feel like if people really knew you, they wouldn't like you? Like you've got a public version that's pretty good, and then there's the real you. The one with the past. The one with the thoughts you'd never say out loud. And you're scared that if anybody saw that version, they'd walk away. If that's you, there's a woman in the Gospel of John who'd understand you completely.

It's in John, chapter four. Jesus and His disciples are traveling through Samaria. And this is important, because Jews and Samaritans didn't get along at all. Most Jews would go way out of their way to avoid even walking through Samaria. But Jesus goes right through it.

Around noon, He sits down by a well, tired from the trip. His disciples go into town to buy food. And a Samaritan woman comes to draw water.

Now, noon was the hottest part of the day. Most women came to the well early in the morning or in the evening when it was cool. They'd come together and talk. If you came at noon, it was probably because you didn't want to see anybody. Or they didn't want to see you.

And Jesus says to her, give me a drink. And she's shocked. She says, how is it that You, a Jew, ask for a drink from me, a Samaritan woman? Jews didn't talk to Samaritans. Men didn't usually talk to women they didn't know in public. And yet here He is.

And they start talking. Jesus tells her about living water. Water that will make it so she'll never be thirsty again. Water that becomes a spring welling up to eternal life. And she says, sir, give me this water.

And then Jesus says, go call your husband. And she says, I don't have a husband. And Jesus says, you're right. You've had five husbands, and the man you're with now isn't your husband.

He knew. Everything. Without her telling Him.

Now, think about how she might have felt in that moment. This is it. This is where He rejects me. This is where the conversation ends. But it doesn't. Jesus keeps talking to her. He tells her more about God than He'd told almost anyone. And when she says, I know the Messiah is coming, Jesus says, "I am he, the one who speaks to you." That's John chapter four, verse twenty-six.

He revealed who He was to her. The woman with the past. The one who came to the well alone.

And she drops her water jar. Leaves it right there. Runs back into town. The same town she was avoiding. And she tells everybody, "Come, see a man who told me everything that I did. Can this be the Christ?" That's John chapter four, verse twenty-nine.

Think about that. The thing she was most ashamed of became the beginning of her testimony. He told me everything I ever did. And He didn't leave.

And the Bible says many people in that town believed because of what she said.

Picture a man who's never told anyone about his past. Years of addiction. Some things he did to get money for drugs that still haunt him. He's been clean for a while. He's built a decent life. But he's terrified someone will find out. Then he finally tells a pastor. Everything. And he waits for the face to change. And it doesn't. The pastor just says, thank you for trusting me. God already knew all that, and He's still crazy about you. And this man says that was the first time in his life he felt fully known and fully loved at the same time.

So here's what I'd love for you to take with you this week.

First, Jesus comes to the well at noon. He goes where people are hiding. Wherever you're avoiding everyone, He'll meet you there.

Second, He already knows. There's nothing you can tell Him that'll surprise Him. And He's still here.

Third, drink the living water. You've probably tried to fill your thirst with all kinds of things. Relationships. Approval. Substances. Success. Jesus offers something that actually satisfies.

Fourth, tell one person. Find someone safe and tell them the thing you've been hiding. You might be surprised how much lighter you feel.

And fifth, let your story help someone else. The woman's shame became her testimony. Your past might be exactly what helps somebody else find Jesus.

He knows everything you've ever done. And He's still sitting at the well, waiting to talk to you.
"""),
        rec("faith_44", "Singing at Midnight", "Acts · Book 44 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_44.c30469471baf.mp3"), """
What do you do at midnight? Not the literal time. The midnight moments. When it's darkest. When something's gone wrong and you can't fix it. When you've been treated unfairly and there's nothing you can do about it. Most of us, at midnight, worry. Or cry. Or get angry. Or scroll our phones trying not to think. But there's a story in the book of Acts about two men who did something completely different at midnight.

Paul and Silas were traveling and sharing the good news about Jesus. They got to a city called Philippi. And there was a young slave girl there who was being used by her owners. She had some kind of spirit that let her tell fortunes, and her owners made a lot of money off her. Paul cast the spirit out of her, in Jesus' name. And she was free.

But her owners were furious. Their money was gone. So they dragged Paul and Silas to the authorities and stirred up a crowd. And the officials had Paul and Silas stripped and beaten with rods. Then thrown into prison. The jailer put them in the inner cell and fastened their feet in stocks.

So picture this. They'd done something good. They freed a girl from slavery. And for that, they got beaten, bloody, and locked in the deepest part of a prison with their feet clamped in wood. In the dark.

And then Acts sixteen says this. "But about midnight Paul and Silas were praying and singing hymns to God, and the prisoners were listening to them." That's Acts chapter sixteen, verse twenty-five.

Midnight. Bleeding. Chained. Singing.

And the other prisoners were listening. Of course they were. They'd probably never heard anything like it. Most people in that prison were cursing or moaning. And here are these two guys singing to God.

And then there's a great earthquake. The foundations of the prison shake. All the doors fly open. Everybody's chains come loose.

The jailer wakes up, sees the doors open, and assumes everybody's escaped. And back then, if prisoners escaped, the jailer could be executed. So he pulls out his sword to kill himself. And Paul shouts, "Don't harm yourself, for we are all here!" That's Acts chapter sixteen, verse twenty-eight.

Nobody ran. And the jailer comes running in, trembling, falls down in front of Paul and Silas, and asks, "Sirs, what must I do to be saved?" That's Acts chapter sixteen, verse thirty.

And they tell him, believe in the Lord Jesus, and you'll be saved, you and your household. And that very night, the jailer washes their wounds, and he and his whole family are baptized.

Do you see what happened? The way Paul and Silas responded to their midnight changed somebody else's life. The prisoners heard them singing. The jailer saw them stay. And a whole family came to faith.

Now, I don't want to make this sound easy. Singing in pain isn't natural. And I'm not saying you have to fake being happy when you're hurting. But there's something about choosing to turn toward God in the darkest moment that changes the atmosphere. And people are watching.

Picture a woman who's going through chemo. She's exhausted, sick, bald. And she keeps a playlist of worship songs on in her hospital room. She's not always singing along. Some days she just lies there and listens. But the nurses start lingering in her room. One of them finally asks her, how do you have so much peace? And she gets to tell her. Midnight singing.

So here's what I'd love for you to take with you this week.

First, midnight comes to everybody. Even when you do the right thing. Paul and Silas got beaten for doing good. Hard times don't mean you did something wrong.

Second, pray at midnight. When it's darkest, talk to God. Out loud if you can. Even if it's just, God, I'm hurting.

Third, sing if you can. Put on a song that reminds you who God is. Hum it. Sing it in the car. Let it be your response to the dark.

Fourth, people are listening. Your coworkers, your kids, your neighbors. They notice how you handle hard times. Your faith in the dark might be the thing that opens their hearts.

And fifth, stay when it's right to stay. Paul and Silas could've run. They stayed and saved the jailer's life. Sometimes the right thing isn't escaping. It's being present for someone else.

If you're in a midnight moment right now, I'm sorry. I know it's dark. But you can still pray. You can still sing. And God can still shake the foundations.
"""),
        rec("faith_45", "The Thing I Keep Doing", "Romans · Book 45 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_45.5e4432a92b41.mp3"), """
Do you have a struggle you just can't seem to beat? The same sin, over and over. You promise God it's the last time. You mean it. And then a week later, there you are again. Maybe it's your temper. Maybe it's something you look at online. Maybe it's drinking, or lying, or gossip, or the way you talk to your spouse. And every time you fall, you feel worse. Like a fraud. Like maybe your faith isn't even real. If that's you, I want you to know the guy who wrote half the New Testament felt the same way.

The book of Romans is a letter Paul wrote to believers in Rome. It's deep. It explains a lot about how God saves us. And right in the middle, in chapter seven, Paul gets really personal.

He says this. "For I don't know what I am doing. For I don't practice what I desire to do; but what I hate, that I do." That's Romans chapter seven, verse fifteen.

Paul. The apostle Paul. The guy who started groups of believers all over the world and saw miracles and wrote letters that would be read for thousands of years. He's saying, I do the things I hate. I don't do the things I want to do.

And he goes on. He says, the good that I want to do, I don't do. But the evil I don't want to do, that's what I keep doing. And then he cries out, "What a wretched man I am! Who will deliver me out of the body of this death?" That's Romans chapter seven, verse twenty-four.

Have you ever felt that? What a wretched person I am. Who's going to get me out of this?

And then Paul answers his own question. "I thank God through Jesus Christ, our Lord!" That's Romans chapter seven, verse twenty-five.

And then the very next chapter, chapter eight, starts with this. "There is therefore now no condemnation to those who are in Christ Jesus." That's Romans chapter eight, verse one.

No condemnation. Right after admitting he keeps doing what he hates. Paul doesn't say, so try harder. He says, Jesus has already taken care of the condemnation. And now His Spirit lives in me and helps me.

That doesn't mean the struggle doesn't matter. It does. Paul spends the rest of chapter eight talking about how God's Spirit helps us live differently. But here's the key. You don't fight your sin to earn God's love. You fight it from God's love. You're already accepted. Already His. And from that safe place, you keep going.

Romans eight also says, "We know that all things work together for good for those who love God, to those who are called according to his purpose." That's Romans chapter eight, verse twenty-eight. Even your struggles can be woven into something good.

And at the end of that chapter, Paul says nothing can separate us from God's love. Not death, not life, not angels, not anything in the present or the future, not height or depth, not anything else in all creation. Nothing. Not even your worst habit.

Picture a man who's struggled with anger his whole life. He's never hit anyone, but he yells. And he's said things to his kids that he can't take back. He's prayed about it a hundred times. And for years he felt like God must be sick of him. Then someone shows him Romans seven and eight. And he realizes, I've been trying to beat this alone, so God will accept me. But God already accepts me. So he starts working on it differently. He gets a counselor. He tells his wife to call him out when he starts getting loud. He prays every morning for help. He still slips sometimes. But less. And when he does, he apologizes quicker and gets back up faster.

So here's what I'd love for you to take with you this week.

First, you're not the only one. Paul struggled too. Every believer struggles with something. You're not a fraud.

Second, there's no condemnation. Read Romans eight one out loud. Every time you fall, say it again. God isn't condemning you.

Third, fight from love, not for love. You're already loved. That's where you start. Not where you end.

Fourth, get help. Tell someone you trust. Find a support group. See a counselor. God's Spirit often works through people.

And fifth, get back up fast. When you fall, don't wallow in shame for days. Confess it, receive forgiveness, and keep walking.

You might be tired of fighting the same battle. I get it. But nothing, not even this, can separate you from God's love. Thanks be to God through Jesus Christ. He's the One who delivers.
"""),
        rec("faith_46", "What Love Actually Looks Like", "1 Corinthians · Book 46 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_46.536d95671de3.mp3"), """
You've probably heard First Corinthians thirteen read at a wedding. Love is patient, love is kind. It's beautiful. It sounds great on a decorative sign above the couch. But have you ever tried to actually live it? On a Tuesday night? When your spouse forgot to take out the trash for the third time? When your teenager rolled their eyes at you? When your coworker took credit for your idea? That's when this chapter gets real.

Here's something most people don't know. Paul didn't write this chapter for a wedding. He wrote it to a group of believers in Corinth who were a mess. They were fighting with each other. Suing each other. Splitting into groups. Comparing who had the best spiritual gifts. Getting drunk at the Lord's Supper while poor members went hungry. They were proud and divided.

And Paul writes to them and says, you can have every spiritual gift there is. You can speak in tongues. You can prophesy. You can have faith that moves mountains. You can give away everything you own. But if you don't have love, you're nothing. Just a noisy gong. A clanging cymbal.

And then he tells them what love looks like. Chapter thirteen.

"Love is patient and is kind. Love doesn't envy. Love doesn't brag, is not proud, doesn't behave itself inappropriately, doesn't seek its own way, is not provoked, takes no account of evil; doesn't rejoice in unrighteousness, but rejoices with the truth; bears all things, believes all things, hopes all things, and endures all things. Love never fails." That's First Corinthians chapter thirteen, verses four through eight.

Now, let's slow down and look at a few of those.

Love is patient. That's not about waiting in line. It means being slow to get angry with people. Putting up with their quirks and weaknesses over and over.

Love doesn't envy. When someone else gets the promotion, the bigger house, the better marriage, love is happy for them.

Doesn't seek its own way. Love isn't always trying to win. It's willing to let the other person have it their way sometimes.

Takes no account of evil. I love that one. Love doesn't keep a list. Doesn't bring up what you did three years ago every time you argue.

Bears all things. Endures all things. Love doesn't quit when it gets hard.

Here's a little exercise that's really helped me. Take that passage and put your own name where it says love. Michael is patient. Michael is kind. Michael doesn't envy. Michael keeps no record of wrongs. When you read it that way, it gets uncomfortable fast. Because you realize how far you are from it.

But then try one more thing. Put Jesus' name in there. Jesus is patient. Jesus is kind. Jesus keeps no record of wrongs. Jesus never fails. And that's when it gets beautiful. Because that's exactly how He loves you. He's patient with you. He doesn't keep a list. He doesn't give up.

And the more you receive that kind of love from Him, the more you're able to give it.

Picture a couple who've been married about ten years. They fight about the same stuff all the time. Who does more around the house. Whose family they spend holidays with. And one night, after a big blowup, the husband reads First Corinthians thirteen and puts his name in it. And he says it made him sick to his stomach. Because he keeps a record of wrongs. Detailed. He could tell you every time she was late in the last year. So he starts trying. Not perfectly. But he starts letting small things go. Saying thank you more. Not bringing up the past. And she notices. And she starts doing the same. It's not magic. But the temperature of their home changes.

So here's what I'd love for you to take with you this week.

First, try the name exercise. Put your name in First Corinthians thirteen. Be honest about where you fall short.

Second, then put Jesus' name in it. Let yourself be loved that way. You can't give what you haven't received.

Third, pick one. Choose one quality of love to work on this week. Maybe it's patience. Maybe it's not keeping score. Focus on just that one.

Fourth, love the hard people. It's easy to love people who are easy. This chapter was written to people who were fighting. Love the difficult ones.

And fifth, remember love never fails. Gifts will fade. Knowledge will pass. But love lasts forever. It's worth investing in.

Love isn't just a feeling for a wedding day. It's a choice you make on a Tuesday night. And the God who loves you perfectly will help you love others a little better, one day at a time.
"""),
        rec("faith_47", "Cracked Pots", "2 Corinthians · Book 47 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_47.91a9b6fd036c.mp3"), """
Have you ever noticed that the people who help you most in hard times are usually people who've been through hard times themselves? When you lose a parent, the person whose words actually land is the one who lost theirs. When your marriage is struggling, the couple who almost divorced and made it through can say things nobody else can. Pain has a way of making us useful to others. And Paul talks about that in a really beautiful way in Second Corinthians.

Paul had been through a lot. In this letter, he lists some of it. He'd been beaten, whipped, shipwrecked three times, stoned once and left for dead. He'd been hungry, cold, sleepless. He'd been in danger from robbers, from his own people, from people who didn't believe. And on top of all that, he carried the daily pressure of caring for all the believers he'd brought to faith.

And yet this letter is full of comfort.

Right at the start, in chapter one, he says, "Blessed be the God and Father of our Lord Jesus Christ, the Father of mercies and God of all comfort; who comforts us in all our affliction, that we may be able to comfort those who are in any affliction, through the comfort with which we ourselves are comforted by God." That's Second Corinthians chapter one, verses three and four.

Read that slowly. God comforts us in our trouble so that we can comfort others in their trouble. With the same comfort we received.

Your pain isn't wasted. The comfort God gave you in your darkest season isn't just for you. It's meant to be passed on.

Then in chapter four, Paul says this. "But we have this treasure in clay vessels, that the exceeding greatness of the power may be of God, and not from ourselves." That's Second Corinthians chapter four, verse seven.

Clay vessels. Jars of clay. Back then, people would sometimes hide valuable things in cheap clay pots. Nobody would think to look there. And Paul says that's us. We're ordinary, breakable, cracked clay pots. And God puts His treasure inside us. Why? So it's obvious the power is His, not ours.

And then he describes what that looks like. "We are pressed on every side, yet not crushed; perplexed, yet not to despair; pursued, yet not forsaken; struck down, yet not destroyed." That's Second Corinthians chapter four, verses eight and nine.

Pressed but not crushed. Confused but not hopeless. Knocked down but not knocked out.

That's real life with God. It doesn't mean nothing bad happens. It means the bad things don't get the final word.

And there's something about cracks. When you put a light inside a clay pot, where does the light shine out? Through the cracks. The broken places are where God's light gets out.

Picture a woman who lost a baby late in pregnancy. It was the worst thing that ever happened to her. For a long time, she couldn't even talk about it. But slowly, God comforted her. Through her husband. Through a counselor. Through a support group. And a few years later, a woman at her work goes through the same thing. And everybody else is awkward and doesn't know what to say. But she knows. She sits with her. Brings her a meal. Tells her, I've been there. You're not alone. That's Second Corinthians one. Comfort passed on.

So here's what I'd love for you to take with you this week.

First, God is the God of all comfort. Whatever you're going through, go to Him first. Let Him comfort you.

Second, your pain can become someone else's help. Not right away, maybe. But one day, the comfort you received will be exactly what someone else needs.

Third, it's okay to be a clay pot. You don't have to be strong and perfect. God's treasure shows best in ordinary people.

Fourth, say the not's. Pressed, but not crushed. Struck down, but not destroyed. Say them about your own situation. Out loud.

And fifth, look for someone to comfort. Who's going through something you've been through? Reach out. Share what helped you. Let your cracks shine.

You might feel broken right now. Cracked all over. But that might be exactly where God's light is going to shine through. Hold on. You're pressed, but you're not crushed.
"""),
        rec("faith_48", "Who Are You Trying to Please?", "Galatians · Book 48 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_48.c73bdad88de2.mp3"), """
How much of your life is shaped by what other people think? Be honest. How many decisions do you make because you're worried about what they'll say? The clothes you wear. What you post. Whether you speak up in a meeting. Whether you say no to your family. Whether you take the job you actually want. A lot of us are living for an audience. And it's exhausting. Paul wrote a letter to some believers in Galatia that speaks right to that.

The believers in Galatia had started out strong. They'd heard the good news that you're saved by God's grace through faith in Jesus. Not by following rules. But then some people came in and started telling them, that's not enough. You also have to follow all the old Jewish laws. Get circumcised. Follow the food rules. Then God will really accept you.

And the Galatians started going along with it. Because these people seemed important. They seemed religious. And it's hard to stand up against people like that.

Paul is upset. He writes this letter fast and strong. And early on, in chapter one, he says, "For am I now seeking the favor of men, or of God? Or am I striving to please men? For if I were still pleasing men, I wouldn't be a servant of Christ." That's Galatians chapter one, verse ten.

If I were still trying to please people, I couldn't serve Christ.

That's pretty direct. You can't serve two audiences. Eventually, you have to pick.

Then in chapter two, Paul tells a story. He says Peter, one of Jesus' closest disciples, came to visit. And at first, Peter ate meals with the non-Jewish believers. Which was a big deal. It showed they were all equal in Christ. But then some important people from Jerusalem showed up. And Peter got scared of what they'd think. So he pulled back. Stopped eating with the non-Jewish believers. And other people followed his example.

And Paul confronted him. To his face. In front of everybody.

Isn't that something? Peter. The rock. The guy who walked on water. He still struggled with caring too much about what people thought. If Peter struggled with it, so will we.

People pleasing is sneaky. It often looks like being nice. Being agreeable. Being humble. But underneath, it's often fear. Fear of rejection. Fear of not being liked. And it can pull you away from doing what's right.

Picture a woman who's said yes to everything for years. Every committee. Every favor. Every family request. She's exhausted. She resents half of what she's doing. But she can't say no, because she's scared people will be disappointed in her. Then one day she reads Galatians one ten and realizes she's been living for everyone's approval except God's. So she starts practicing saying no. Kindly. Clearly. It's terrifying at first. Some people do get upset. But most don't. And she finds she has energy for the things God actually wants her to do.

Later in Galatians, Paul says, "Bear one another's burdens," and then a few verses later, "each man will bear his own burden." There's a balance. We help each other, but we're not responsible for everyone's happiness. We each answer to God.

And he says one more thing I love. "Let's not be weary in doing good, for we will reap in due season, if we don't give up." That's Galatians chapter six, verse nine. When you're doing what's right instead of what's popular, keep going. The harvest is coming.

So here's what I'd love for you to take with you this week.

First, notice who you're performing for. Before you make a decision, ask, am I doing this for God, or for them?

Second, practice a kind no. Pick one thing this week you'd normally say yes to out of guilt. Say no. Kindly. See what happens.

Third, remember Peter. If one of Jesus' closest friends struggled with this, give yourself grace. And then do better.

Fourth, be okay with some disappointment. Not everyone will be happy with you. That's okay. You weren't made to please everyone.

And fifth, live for an audience of One. Picture God as the only one in the stands. Live for His smile. His opinion is the only one that lasts.

You don't have to earn everybody's approval. You already have God's. Live free.
"""),
        rec("faith_49", "Don't Let the Sun Go Down", "Ephesians · Book 49 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_49.2a29baea3646.mp3"), """
How do you handle anger? Some people explode. They yell, slam doors, say things they regret. Other people stuff it down. They smile and say it's fine, but inside they're boiling. And then it comes out sideways. Sarcasm. Silence. Getting even in little ways. Both of those can wreck relationships. And there's a passage in Ephesians that gives some really practical advice about anger.

Ephesians is a letter Paul wrote to believers in Ephesus. The first half is all about who we are in Christ. Chosen. Loved. Forgiven. Seated with Christ. It's one of the most encouraging things you'll ever read. And then the second half is about how to live because of that. How to treat each other.

And in chapter four, Paul says this. "Be angry, and don't sin. Don't let the sun go down on your wrath, and don't give place to the devil." That's Ephesians chapter four, verses twenty-six and twenty-seven.

Be angry, and don't sin. Notice, he doesn't say, never be angry. Anger isn't always wrong. Jesus got angry. When He saw people being taken advantage of in the temple, He flipped tables. There are things worth being angry about. Injustice. Abuse. Cruelty.

But Paul says, don't let your anger turn into sin. And here's the practical part. Don't let the sun go down on it. Deal with it the same day, if you can. Don't let it sit overnight.

Why? Because anger that sits overnight changes. It gets harder. It turns into bitterness. Resentment. Grudges. And Paul says that gives the devil a foothold. A place to stand in your life. A crack in the door.

Then a few verses later, he says, "Let all bitterness, wrath, anger, outcry, and slander be put away from you, with all malice. And be kind to one another, tender hearted, forgiving each other, just as God also in Christ forgave you." That's Ephesians chapter four, verses thirty-one and thirty-two.

Just as God forgave you. That's the standard. Not, forgive them if they deserve it. Forgive them like God forgave you. Which means when you didn't deserve it.

Picture a couple who have a rule. They don't go to bed angry. Now, sometimes that means they stay up until one in the morning talking it out. And sometimes they can't fully resolve it in one night. But at the very least, before they fall asleep, they hold hands and say, I love you, we'll figure this out. And they've been married thirty years. They say that one habit saved their marriage more times than they can count.

Or a guy who's been carrying a grudge against his brother for three years. Over something kind of small, honestly. But he let the sun go down on it. Then another sunset. Then another. And now it's this huge wall. One day, he reads Ephesians four and decides to call. And it's awkward. But by the end of the call, they're laughing. And he can't believe he let three years go by.

Now, I want to be clear. Forgiving someone doesn't mean what they did was okay. It doesn't mean you have to trust them again right away. If someone's abusing you, forgiving them doesn't mean staying in harm's way. Forgiveness is letting go of your right to get even and handing it to God. Trust is something that gets rebuilt over time, if it's safe.

So here's what I'd love for you to take with you this week.

First, it's okay to feel angry. Don't pretend you're not. Name it. I'm angry about this.

Second, don't let it turn into sin. Before you say or do something, pause. Breathe. Ask God for help.

Third, deal with it before the sun goes down. Have the conversation. Write it out. Pray it through. Don't let it sit overnight if you can help it.

Fourth, forgive like you've been forgiven. Think about how much God's forgiven you. Let that soften your heart toward the person who hurt you.

And fifth, be kind and tender-hearted. After you've dealt with the anger, choose kindness. Look for a way to show the other person you still care.

Anger doesn't have to win. With God's help, you can feel it, deal with it, and let it go. Before the sun goes down.
"""),
        rec("faith_50", "Peace That Doesn't Make Sense", "Philippians · Book 50 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_50.2867c0a37cf4.mp3"), """
Anxiety is everywhere these days. Maybe you feel it right now. That tight chest. The racing thoughts. The what-ifs that play on a loop at three in the morning. What if I lose my job? What if the test results come back bad? What if my kid gets hurt? What if I can't pay the bills? Anxiety can make you feel like you're drowning while standing on dry ground. And there's a letter in the Bible, written from a prison cell, that talks about it in a way I think you'll find really helpful.

Philippians was written by Paul while he was under arrest. Probably chained to a Roman guard. He didn't know if he'd be released or executed. And you'd think a letter written under those conditions would be gloomy. But it's one of the most joyful books in the Bible. He uses the word joy over and over.

And in chapter four, he says this. "In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God. And the peace of God, which surpasses all understanding, will guard your hearts and your thoughts in Christ Jesus." That's Philippians chapter four, verses six and seven.

Let's break that down. Because it's not just, don't worry. That's not helpful. If you could just stop worrying, you would've done it already. Paul gives a plan.

First, in everything. Not just big things. Everything. Bring all of it to God.

Second, by prayer and petition. That means asking. Specifically. Tell God exactly what you need. God, I need this job. God, I need the scan to be clear. God, I need my son to come home safe.

Third, with thanksgiving. This one's key. While you're asking, also thank Him. For what He's already done. For what He's given you. For who He is. Gratitude shifts your focus from what you're scared of to what you've been given.

And then here's the promise. The peace of God, which surpasses all understanding, will guard your heart and mind.

Peace that surpasses understanding. Peace that doesn't make sense. Your situation hasn't changed. The bills are still there. The diagnosis is still pending. But somehow, there's peace. And that peace stands guard over your heart, like a soldier at the gate.

Then Paul gives us one more practical tool. He says, whatever things are true, honorable, just, pure, lovely, of good report, if there's any virtue and anything worthy of praise, think about these things. In other words, watch what you're feeding your mind. Anxiety loves to think about worst-case scenarios. Paul says, redirect your thoughts to what's true and good.

And a few verses later, he says, "I have learned in whatever state I am, to be content." That's Philippians chapter four, verse eleven. Learned. It didn't come naturally to Paul either. He learned it. Which means you can too.

Picture a woman who's struggled with anxiety her whole life. She's been to counseling. Takes medication. Both have helped a lot. And she's also added something. Every morning, she writes down three things she's worried about, and next to each one, she writes one thing she's thankful for. Then she prays over the list. She says it doesn't make the worry vanish. But it shrinks it. And most mornings, she leaves the house with more peace than she woke up with.

I want to say clearly, if you have an anxiety disorder, prayer and medicine and counseling can all work together. Getting help isn't a lack of faith.

So here's what I'd love for you to take with you this week.

First, bring everything to God. Big and small. Don't filter it. Tell Him all of it.

Second, be specific. Don't just say, help me. Say exactly what you need.

Third, add thanks. Every time you pray about a worry, thank Him for something too. Make it a habit.

Fourth, watch your thoughts. When you catch your mind spiraling, stop and think about something true and good instead.

And fifth, practice contentment. Paul learned it. You can too. Notice what you have, not just what you're missing.

The God who gave Paul peace in a prison cell can give you peace in whatever you're facing. Not because everything's fixed. Because He's there, guarding your heart.
"""),
        rec("faith_51", "Work Like He's Watching", "Colossians · Book 51 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_51.9de4ba4165b1.mp3"), """
How do you feel about your job? Some people love what they do. But a lot of us don't. Maybe your boss doesn't appreciate you. Maybe you're doing work that feels pointless. Maybe you're stocking shelves, answering phones, cleaning rooms, driving routes, and nobody ever says thank you. And you go home feeling invisible. If that's you, there's a short verse in Colossians that changed how I think about work.

Colossians is a letter Paul wrote to believers in a town called Colossae. Most of it is about how great Jesus is. How He's above everything. How everything was created through Him and holds together in Him. And then near the end, Paul gets practical. He talks about family life, and then he talks about work.

Now, in Paul's time, a lot of the people he was writing to were servants. Some were slaves. They didn't choose their jobs. They didn't get promotions. Nobody thanked them. And Paul says this to them. Chapter three. "And whatever you do, work heartily, as for the Lord, and not for men." That's Colossians chapter three, verses twenty-three and twenty-four.

As for the Lord. Not for your boss. Not for the customer. For God.

And then he adds, "knowing that from the Lord you will receive the reward of the inheritance; for you serve the Lord Christ."

You serve the Lord Christ. Even when you're folding towels at a hotel. Even when you're entering data into a spreadsheet. Even when you're changing diapers at two in the morning. You're working for Jesus.

That changes things. Because your boss might not notice. But God does. Your customers might be rude. But God sees how you respond. Nobody else might care whether you do a good job. But God does.

And I think this is freeing. Because if you're working for people's approval, you'll always be disappointed. People forget. People take you for granted. But if you're working for God, every task matters. Every act of faithfulness is seen.

Picture a man who works the night shift as a janitor at a hospital. It's not glamorous. Nobody really notices him. But he decides that every floor he mops, he's mopping for Jesus. So he does it really well. And while he's working, he prays for the patients in the rooms he passes. Over the years, a couple of nurses start noticing. They ask him why he's always so peaceful. And he gets to tell them. Work for the Lord.

Or a mom who stays home with three little kids. Some days she feels like all she does is clean up messes that come right back. And she reads Colossians three twenty-three and realizes, every peanut butter sandwich, every load of laundry, every bedtime story, she's doing it for God. It doesn't make the work easier. But it makes it meaningful.

Earlier in that same chapter, Paul also says, "Whatever you do, in word or in deed, do all in the name of the Lord Jesus, giving thanks to God the Father through him." That's Colossians chapter three, verse seventeen. Everything. Words. Actions. All of it.

And to the bosses, Paul also has a word. He says, masters, give your servants what's just and fair, knowing you also have a Master in heaven. If you're in charge of people, remember you work for God too. Treat people well.

So here's what I'd love for you to take with you this week.

First, change who you're working for. Tomorrow morning, before you start work, say, Jesus, I'm doing this for You today.

Second, do it well, even when nobody's watching. Especially then. God sees.

Third, pray while you work. If your job lets your mind wander, use it. Pray for your coworkers, your customers, your family.

Fourth, if you're the boss, be fair. Treat the people under you the way you'd want God to treat you.

And fifth, give thanks. Even for a job you don't love. Thank God for the paycheck. For the coworker who makes you laugh. For the chance to serve Him in ordinary places.

Your job matters to God. Not just the big impressive ones. Yours. Whatever you do, work heartily. He's watching. And He's pleased.
"""),
        rec("faith_52", "Grieving With Hope", "1 Thessalonians · Book 52 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_52.84e9d03a8b41.mp3"), """
There's nothing quite like the pain of losing someone you love. The empty chair at the table. The phone number you can't bring yourself to delete. The moments when something happens and your first thought is, I've got to tell Mom, and then you remember. Grief changes everything. And if you're walking through it right now, I want you to know that the Bible doesn't tell you not to grieve. It tells you something else.

The believers in Thessalonica were new to their faith. Paul had been with them only a short time before he had to leave. And after he left, some of them died. And the ones still living were confused and heartbroken. They'd been told Jesus was coming back. They wondered, what happens to the ones who died before He comes? Did they miss it? Are they gone forever?

So Paul writes to them. And in chapter four, he says this. "But we don't want you to be ignorant, brothers, concerning those who have fallen asleep, so that you don't grieve like the rest, who have no hope." That's First Thessalonians chapter four, verse thirteen.

So that you don't grieve like the rest, who have no hope.

Notice what Paul doesn't say. He doesn't say, don't grieve. He says, don't grieve like people who have no hope. There's a difference. Grief is normal. Jesus Himself wept at His friend Lazarus' grave. Even knowing He was about to raise him from the dead. Tears aren't a lack of faith.

But for those who belong to Jesus, our grief has hope mixed in. It's not the end of the story.

Paul goes on. He says, for if we believe that Jesus died and rose again, even so God will bring with Him those who have fallen asleep in Jesus. And then he describes the day Jesus comes back. The dead in Christ will rise. And we'll be together with them. And we'll be with the Lord forever.

And then he says, "Therefore comfort one another with these words." That's First Thessalonians chapter four, verse eighteen.

Comfort one another. This isn't a doctrine to argue about. It's comfort. Something to hold onto at the graveside.

Picture a man whose wife of forty-one years just passed away. At the funeral, he's broken. He can barely stand. But his grandson walks up, puts his hand on his shoulder, and says, Grandpa, you'll see her again. And the old man just nods and cries. Because he believes it. He's grieving. Deeply. But it's grieving with hope.

Or a young mom who lost her father suddenly. For months, she couldn't stop crying. She felt guilty, like maybe her faith wasn't strong enough. But then she read First Thessalonians four, and she realized, Paul didn't say don't grieve. He said grieve with hope. And she gave herself permission to cry. And to hope. At the same time.

In the next chapter, Paul gives some short instructions that might help on hard days. "Rejoice always. Pray without ceasing. In everything give thanks." That's First Thessalonians chapter five, verses sixteen through eighteen. Now, rejoice always might sound impossible when you're grieving. But I don't think he means fake happiness. I think he means there's a deeper joy that can sit right next to the tears. Knowing God's still here. Knowing this isn't the end.

So here's what I'd love for you to take with you this week.

First, let yourself grieve. Don't rush it. Don't hide it. Jesus wept. You can too.

Second, hold onto hope. If your loved one knew Jesus, you'll see them again. Say it out loud. I'll see them again.

Third, comfort others with these words. Is someone near you grieving? Don't try to fix it. Just remind them gently that death isn't the end.

Fourth, talk to God constantly. Pray without ceasing doesn't mean praying formal prayers all day. It means keeping a running conversation with God. Through the tears. Through the memories.

And fifth, find one thing to be thankful for. Even in grief. Maybe it's the years you had together. Maybe it's a friend who showed up. Gratitude doesn't erase grief, but it can sit beside it.

If you're grieving right now, I'm so sorry. Your loss is real. But it isn't the final word. One day, we'll all be together with the Lord. Hold onto that. And comfort one another with these words.
"""),
        rec("faith_53", "Don't Be Shaken", "2 Thessalonians · Book 53 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_53.ce6b6ca7223b.mp3"), """
Have you noticed how much scary news there is? Every time you open your phone, there's something. A disaster. A war. A disease. A crisis. And some people are always saying, this is it. The end is near. And it can leave you shaken. Anxious. Wondering if there's even any point in planning for the future. There's a short letter in the Bible written to people who were feeling exactly that.

After Paul wrote his first letter to the believers in Thessalonica, some confusion spread. Someone was telling them that the day of the Lord had already come. That they'd missed it. Maybe somebody even forged a letter that looked like it was from Paul. And people were panicking. Some had even quit their jobs. They figured, why work if the world's about to end? They were just sitting around, waiting. And depending on others to feed them.

So Paul writes a second letter. And in chapter two he says, "Not to be quickly shaken in your mind, nor yet be troubled, either by spirit, or by word, or by letter as if from us, saying that the day of Christ had already come." That's Second Thessalonians chapter two, verse two.

Don't be quickly shaken. Don't let every rumor and every scary headline throw you into panic.

Paul tells them, Jesus is coming back. That's certain. But you don't need to freak out about it. God's in control of the timing. And until then, keep living faithfully.

Then in chapter three, he gets practical. He says, we hear some of you are living idly. Not working. Being busybodies. We command them to work quietly and earn their own living. And then he says this. "But you, brothers, don't be weary in doing well." That's Second Thessalonians chapter three, verse thirteen.

Don't be weary in doing well. Keep doing good. Keep working. Keep loving your neighbors. Keep paying your bills. Keep showing up. Faithfulness looks like ordinary life done well.

And earlier in that chapter, he gives them a promise. "But the Lord is faithful, who will establish you, and guard you from the evil one." That's Second Thessalonians chapter three, verse three.

The Lord is faithful. He'll make you steady. He'll protect you.

Picture a woman who spent a whole year glued to the news. Every night, she'd watch hours of coverage about everything going wrong in the world. She stopped sleeping well. She stopped planning for anything. She told her kids not to bother saving for college because who knows what'll happen. And one day her pastor asked her, has watching all that news made you more faithful, or more afraid? And she realized, it was fear. So she cut way back. She started reading her Bible in the mornings instead of scrolling. She started volunteering at a food pantry. And her peace came back.

Jesus said something similar in Matthew. He said there would be wars and rumors of wars. And then He said, see that you aren't troubled. These things have to happen, but the end isn't yet.

So here's what I'd love for you to take with you this week.

First, don't be quickly shaken. When scary news comes, pause before you panic. Remember who's in control.

Second, limit the noise. If the news or social media is making you anxious, set some limits. Check it once a day instead of all day.

Third, keep living faithfully. Go to work. Love your family. Plan for the future. Don't stop living while you wait for Jesus.

Fourth, don't get weary of doing good. Keep helping people. Keep giving. Keep serving. It matters.

And fifth, lean on God's faithfulness. He'll make you steady. He'll guard you. You don't have to carry the weight of the world.

The world might feel shaky right now. But God isn't. Stand on Him. Keep doing good. And don't be shaken.
"""),
        rec("faith_54", "Money and Contentment", "1 Timothy · Book 54 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_54.17ded6dd60d1.mp3"), """
Let's talk about money. I know, it can be uncomfortable. But money's on a lot of people's minds. Maybe you don't have enough. Bills are piling up, and you're stressed all the time. Or maybe you have plenty, but you still feel like you need more. A bigger house. A better car. A fatter retirement account. Either way, money has a way of grabbing our hearts. And Paul has some really wise words about it in a letter to a young pastor named Timothy.

Timothy was like a son to Paul. Paul had mentored him, and now Timothy was leading the believers in Ephesus. And Paul wrote him a letter full of advice. About leading. About living. About avoiding the traps that pull people away from God.

And in chapter six, Paul talks about money. He says, "But godliness with contentment is great gain. For we brought nothing into the world, and we certainly can't carry anything out. But having food and clothing, we will be content with that." That's First Timothy chapter six, verses six through eight.

We brought nothing in. We can't take anything out. You've heard people say, you never see a hearse pulling a U-Haul. That's what Paul's saying. Everything we accumulate stays here when we go.

And then he gives a warning. "But those who are determined to be rich fall into a temptation, a snare, and many foolish and harmful lusts, such as drown men in ruin and destruction. For the love of money is a root of all kinds of evil." That's First Timothy chapter six, verses nine and ten.

Notice, he doesn't say money is evil. He says the love of money is a root of all kinds of evil. Money itself is a tool. It can do a lot of good. But when we love it, when we're determined to get more and more, it becomes a trap.

He says some people have wandered away from the faith because of it, and pierced themselves through with many sorrows.

Pierced with sorrows. I've seen that. People who chased money and lost their marriages. Their health. Their kids. Their peace.

And then Paul gives advice to people who are rich. He says, tell them not to be arrogant, and not to put their hope in wealth, which is so uncertain. But to put their hope in God, who richly provides us with everything to enjoy. And to do good, to be rich in good works, to be generous and willing to share.

Picture a man who worked his whole life to build a successful company. He made a lot of money. But he was never satisfied. Always the next deal. The next goal. And he missed a lot. His kids grew up without him. His first marriage ended. And in his sixties, he had a health scare that made him stop and think. He started giving. Not just a little. A lot. To his community, to families in need. And he said that was the first time money ever actually made him happy. When he gave it away.

Or a young couple drowning in credit card debt. They're stressed and fighting all the time. And they decide to get serious. They cut up the cards. Make a budget. Learn to say, we can't afford that right now. It's hard. But a couple years later, they're debt free. And they say the best part isn't having money. It's having peace.

Paul also tells Timothy, "Let no man despise your youth." That's First Timothy chapter four, verse twelve. So if you're young and listening, you can live this way now. Don't wait until you're older to get wise about money.

So here's what I'd love for you to take with you this week.

First, check your heart. Do you love money? Do you think about it constantly? Do you believe more of it would solve your problems? Be honest.

Second, practice contentment. Write down five things you have that you're thankful for. Food. Clothes. A roof. People who love you. Let that be enough for today.

Third, make a plan. If you're struggling financially, make a simple budget. Get help if you need it. There are free resources and counselors who can walk you through it.

Fourth, put your hope in God, not your bank account. Money's uncertain. God's not.

And fifth, be generous. Whatever you have, give some away. Even if it's small. Generosity breaks money's grip on your heart.

Godliness with contentment is great gain. You don't need more to be happy. You need God. And a heart that's learned to say, this is enough.
"""),
        rec("faith_55", "Finish Well", "2 Timothy · Book 55 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_55.7b099c315f0d.mp3"), """
How do you want to be remembered? It's a heavy question, I know. But think about it for a second. When your life's over, what do you hope people will say about you? Not your job title. Not how much money you made. What kind of person you were. What you left behind. There's a letter in the Bible written by a man who knew he was about to die. And it might be one of the most powerful letters about finishing well that's ever been written.

Second Timothy is the last letter Paul ever wrote. He's in prison in Rome again. But this time is different. He knows he's not getting out. He's going to be executed. And he writes to Timothy, the young man he mentored like a son.

And the letter's full of emotion. In chapter one, Paul says he remembers Timothy's tears. He longs to see him. And he remembers Timothy's faith, which he says first lived in his grandmother Lois and his mother Eunice. A faith passed down through generations.

I love that. Paul's about to die, and he's thinking about a grandmother who taught her grandson about God. That's a legacy.

Then Paul gives Timothy a really important encouragement. "For God didn't give us a spirit of fear, but of power, love, and self-control." That's Second Timothy chapter one, verse seven. Timothy was young and maybe a little timid. And Paul tells him, fear isn't from God. God gives you power. Love. A sound mind.

Then in chapter four, Paul writes some of the most moving words in the whole Bible. "For I am already being offered, and the time of my departure has come. I have fought the good fight. I have finished the course. I have kept the faith." That's Second Timothy chapter four, verses six and seven.

I have fought the good fight. Finished the race. Kept the faith.

He's not saying he was perfect. Paul made a lot of mistakes. Before he met Jesus, he hunted down and hurt Christians. But at the end, he could say, I kept going. I didn't quit. I finished.

And then he says something really sad, and really human. He says, at my first defense, no one came to stand with me. Everybody deserted me. And then, "But the Lord stood by me, and strengthened me." That's Second Timothy chapter four, verse seventeen.

People left. But the Lord stood by him.

Picture an older woman who's been teaching a children's Sunday school class for forty years. She's not famous. Never written a book. Never been on TV. But hundreds of kids have come through her class. And at her retirement party, a man in his fifties stands up and says, I was a troubled kid. My home was a mess. But every Sunday, you told me Jesus loved me. And I believed you. I'm a pastor now because of you. That's a legacy. That's finishing well.

Or a grandpa who never had much money. But every night at dinner, he prayed with his grandkids. Every one of them knew that Grandpa loved God. When he passed, his granddaughter said, he didn't leave us much in his will. But he left us his faith. That's Lois and Eunice. That's what lasts.

So here's what I'd love for you to take with you this week.

First, think about your legacy. What do you want to leave behind? Write a few sentences about how you'd want people to remember you.

Second, invest in someone younger. Paul had Timothy. Lois had her grandson. Who can you pour into? A kid, a grandkid, a younger coworker?

Third, don't live in fear. God gave you power, love, and a sound mind. Fear might show up. But it doesn't get to drive.

Fourth, keep running. You don't have to win the race. You just have to finish it. Don't quit on God when it gets hard.

And fifth, know that the Lord stands with you. Even if people walk away, He won't. He'll stand by you and strengthen you all the way to the end.

You're still writing your story. It's not too late to make it a good one. Fight the good fight. Finish the race. Keep the faith.
"""),
        rec("faith_56", "Your Reputation Isn't Final", "Titus · Book 56 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_56.bf608c1fe3cd.mp3"), """
Have you ever been stuck with a reputation? Maybe in your family, you're known as the troublemaker. At work, you're the one who always messes up. In your hometown, people still remember who you were in high school. And no matter how much you change, they still see the old you. It's hard to grow when people keep putting you back in the same box. There's a little letter in the Bible written to a guy working with people who had a pretty bad reputation.

Titus was one of Paul's coworkers. And Paul left him on the island of Crete to help organize the believers there. And Crete had a reputation. In chapter one, Paul actually quotes one of their own poets who said, Cretans are always liars, evil beasts, and idle gluttons. That's what people thought of them. Liars. Lazy. Wild.

And Paul doesn't pretend that reputation wasn't real. Some of it was earned. But he also doesn't write them off. He tells Titus, teach them. Help them live differently. God's grace can change anybody.

And then in chapter three, Paul says something that I think is so honest and so hopeful. "For we were also once foolish, disobedient, deceived, serving various lusts and pleasures, living in malice and envy, hateful, and hating one another." That's Titus chapter three, verse three.

We were also. Paul's including himself. He's saying, we were all like that once. Every one of us.

And then he says this. "But when the kindness of God our Savior and his love toward mankind appeared, not by works of righteousness which we did ourselves, but according to his mercy, he saved us." That's Titus chapter three, verses four and five.

Not because of anything good we did. Because of His mercy.

That's the hope. Your past might be messy. Your reputation might be bad. But God's kindness showed up. And His mercy can rewrite your story.

Earlier, in chapter two, Paul says the grace of God appeared, bringing salvation to all people, and it teaches us to say no to ungodliness and to live self-controlled, upright lives. Grace doesn't just forgive us. It trains us. It changes how we live.

Picture a guy who spent his teens and twenties in and out of trouble. Everybody in his small town knew him. They'd lock their cars when they saw him coming. And then he found faith in his late twenties. He got sober. Got a job. But people still looked at him the old way. For years. And he kept showing up. Kept being honest. Kept helping people. And slowly, it changed. Years later, when the old lady down the street needed someone to look after her house while she was in the hospital, who did she call? Him. Grace rewrote his reputation.

Or a woman who was known in her family as the dramatic one. The one who always overreacted. And honestly, for a while, she was. But she started working on it. Counseling. Prayer. Learning to pause before reacting. And it took her family a long time to notice. But eventually her sister said, you've really changed. And she cried, because that was all she'd wanted to hear.

So here's what I'd love for you to take with you this week.

First, admit where you've been. Paul did. We were once foolish too. Don't pretend you've always been good. Honesty is where change starts.

Second, receive mercy. You're not saved by your good works. You're saved by God's kindness. Let that sink in.

Third, let grace train you. Change doesn't happen overnight. But God's grace teaches you, day by day, to live differently. Cooperate with it.

Fourth, be patient with people who still see the old you. Reputations take time to change. Keep being faithful. Let your life speak.

And fifth, give others a fresh start. Is there someone you've written off because of their reputation? Give them a chance. God gave you one.

You're not stuck with your old reputation. The kindness of God has appeared. And His mercy is rewriting your story.
"""),
        rec("faith_57", "Put It on My Account", "Philemon · Book 57 of 66", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/faith_57.c22d634b61f8.mp3"), """
Is there a relationship in your life that's broken and you don't know how to fix it? Maybe someone hurt you, and they want to make it right, but you're not sure you can trust them. Or maybe you're the one who did the hurting, and you don't know how to walk back in. Reconciliation is hard. It's awkward and scary and messy. And there's a tiny letter in the Bible, just one chapter, that's all about it.

Philemon was a believer, a wealthy man who hosted a group of believers in his home. And he had a slave named Onesimus. Now, slavery in the Roman world was a terrible thing, and I'm not going to pretend otherwise. But this story is about what happened between these two men.

Onesimus ran away from Philemon. And it seems like he may have taken some money or property with him. He ended up in Rome. And somehow, he met Paul, who was in prison there. And through Paul, Onesimus came to faith in Jesus.

And now Paul has a problem. Onesimus is a new believer. He's become like a son to Paul. But he's also a runaway who wronged Philemon. And Philemon's a believer too. Paul knows these two men need to be reconciled.

So Paul sends Onesimus back to Philemon. With this letter.

And it's a beautiful letter. Paul doesn't order Philemon around. He appeals to him in love. He says, I'm sending him back to you. He's my very heart. And he makes a play on words. The name Onesimus means useful. And Paul says, he was once useless to you, but now he's useful, to you and to me.

And then he asks Philemon to receive Onesimus not as a slave anymore, but as a beloved brother.

And then this. Verse eighteen. "But if he has wronged you at all, or owes you anything, put that to my account." That's Philemon, verse eighteen.

Put it on my account. Paul says, whatever he owes you, I'll pay it. Charge it to me.

Do you see the picture? That's what Jesus did for us. We owed a debt we couldn't pay. And Jesus said to the Father, put it on My account. I'll pay it.

And Paul's asking Philemon to do the same thing for Onesimus that Christ did for him. Forgive. Receive. Treat him as family.

We don't know for sure what Philemon did. But the fact that this letter was saved and passed around suggests he said yes.

Picture a woman whose best friend borrowed a lot of money from her and then disappeared for two years. They hadn't spoken. Then one day, the friend shows up at her door. She's changed. She's gotten her life together. She wants to make things right. And the woman isn't sure. Can she trust her? But then she remembers how much God's forgiven her. And she decides to try. Not all at once. Trust takes time. But she opens the door. That's Philemon.

Or a son who stole from his parents to support a drug habit. Now he's clean. He shows up and says, I know I can't pay it all back right now, but I want to try. And his dad says, son, I've already forgiven it. Let's just start over. Put it on my account.

Now, reconciliation doesn't mean ignoring what happened. And it doesn't mean being naive. Sometimes trust needs to be rebuilt slowly, and that's wise. But it means being willing to open the door.

So here's what I'd love for you to take with you this week.

First, think of a broken relationship. Is there someone you need to reconcile with? Someone who hurt you, or someone you hurt?

Second, remember your account. How much has God forgiven you? Let that shape how you see the other person.

Third, take a step. If you owe an apology, give it. If someone's reaching out to you, consider responding. One step. Not the whole journey.

Fourth, be a Paul. Is there someone you could help reconcile? Two friends, two family members who aren't speaking? Sometimes people need someone in the middle to help.

And fifth, let trust grow slowly. Forgiveness can happen in a moment. Trust takes time. Both are okay.

Jesus put your debt on His account. Paid in full. And now He's asking you to do the same for someone else. It's hard. But it's how broken things get put back together.
"""),
        rec("faith_58", "Keep Running", "Hebrews · Book 58 of 66", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/faith_58.859b26ba3a2e.mp3"), """
Have you ever wanted to quit? Not just a bad day. I mean really quit. Quit the marriage. Quit the job. Quit the recovery. Quit on God. You're so tired, and it's been so long, and nothing seems to be changing. And you think, what's the point? If that's you, there's a letter in the Bible written to people who were thinking about giving up. And it has some words I think you need to hear.

We don't know for sure who wrote Hebrews. But we know who it was written to. Jewish believers who were going through a really hard time. They were being persecuted. Some had lost their property. Some had been thrown in prison. And some of them were thinking about going back to their old way of life. It just seemed easier.

So the writer encourages them. Over and over. He tells them how great Jesus is. Better than angels. Better than Moses. Better than the old priests and the old sacrifices.

And in chapter four, he says something really comforting. "For we don't have a high priest who can't be touched with the feeling of our infirmities, but one who has been in all points tempted like we are, yet without sin." That's Hebrews chapter four, verse fifteen.

Jesus gets it. He knows what it's like to be tired. Tempted. Rejected. Hurt. He's not some distant God who doesn't understand. He's been there.

Then in chapter eleven, the writer gives a long list of people who lived by faith. Abraham. Sarah. Moses. Rahab. Gideon. David. And a lot of people whose names we don't even know. People who were mocked, beaten, chained, who wandered around in deserts and caves. And he says many of them died without receiving everything God promised. But they kept believing.

And then chapter twelve. "Therefore let us also, seeing we are surrounded by so great a cloud of witnesses, lay aside every weight and the sin which so easily entangles us, and let us run with perseverance the race that is set before us, looking to Jesus, the author and perfecter of faith." That's Hebrews chapter twelve, verses one and two.

Picture a stadium. And the stands are full of all those people from chapter eleven. People who ran their race and finished. And they're cheering for you.

And the writer gives three pieces of advice.

Lay aside every weight. Runners don't run in heavy coats. What's weighing you down? Some things aren't even sins. They're just weights. Distractions. Habits. Things that slow you down.

Run with perseverance. Endurance. This isn't a sprint. It's a marathon. Pace yourself.

And look to Jesus. Keep your eyes on Him. Not on the finish line. Not on the other runners. On Him.

Picture a man who's been sober for three years, and he's struggling. His marriage is hard. His job is stressful. And he's thinking, a drink wouldn't be that bad. Just one. And he calls his sponsor, who tells him, you've come so far, man. Think about everybody who's cheering for you. Your kids. Your wife. Me. Don't stop now. And he hangs up and prays. And he doesn't drink. One more day.

And near the end of Hebrews, there's a promise I want you to take with you. Chapter thirteen. "I will in no way leave you, neither will I in any way forsake you." That's Hebrews chapter thirteen, verse five.

So here's what I'd love for you to take with you this week.

First, Jesus understands. Whatever you're going through, He's felt something like it. Talk to Him like He gets it, because He does.

Second, look at the cloud of witnesses. Think about people who've finished well. Grandparents. Friends. People in the Bible. Let them cheer you on.

Third, lay aside a weight. What's one thing slowing you down? Something you could set down this week? Do it.

Fourth, keep your eyes on Jesus. When you feel like quitting, look at Him. He endured the cross. He finished. He'll help you finish too.

And fifth, remember He'll never leave you. Even when you feel alone in the race, He's right there.

Don't quit. Not now. You've come too far. Keep running. The finish line is coming. And Jesus is waiting there for you.
"""),
        rec("faith_59", "Slow Down Your Mouth", "James · Book 59 of 66", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/faith_59.17b72cab1126.mp3"), """
How many times have you said something you wish you could take back? I've lost count. A sharp comment to my spouse. A sarcastic reply to my kid. A text I sent too fast. An email at work I wrote while I was angry. And it only takes a second. A few words. But the damage can last for years. James has some really practical things to say about that.

Here's something interesting about the man who wrote this letter. James was the brother of Jesus. They grew up in the same house. And the Gospel of John tells us that during Jesus' ministry, His brothers didn't believe in Him. Imagine that. Growing up with Jesus and still not believing. Maybe James thought his brother had gone crazy. But after the resurrection, Jesus appeared to James. And everything changed. James became one of the leaders of the early believers in Jerusalem.

So James knew what it was like to be wrong. To be stubborn. And to be changed.

And his letter is really practical. It's less about big theology and more about how to live. And one of the things he talks about most is the tongue.

In chapter one he says, "So, then, my beloved brothers, let every man be swift to hear, slow to speak, and slow to anger." That's James chapter one, verse nineteen.

Quick to listen. Slow to speak. Slow to get angry. That's simple. But it's so hard.

Most of us are the opposite. Slow to listen. Quick to speak. Quick to get angry. We're already forming our answer while the other person's still talking. We interrupt. We react.

Then in chapter three, James gets really vivid. He says the tongue is small, like a bit in a horse's mouth, or a rudder on a ship. But it can steer the whole thing. And then he says, "See how a small fire can spread to a large forest!" That's James chapter three, verse five.

One spark. That's all it takes. One careless word can burn down a friendship, a marriage, a reputation.

And then he says something that hits hard. With the same tongue we bless God and curse people who are made in God's image. Praise and cursing out of the same mouth. My brothers, he says, this shouldn't be.

Ouch. We sing on Sunday and snap at our families on the drive home.

Also in chapter one, James says, "Count it all joy, my brothers, when you fall into various temptations, knowing that the testing of your faith produces endurance." That's James chapter one, verses two and three. And I think one of the ways our faith gets tested is in how we speak when we're under pressure.

Picture a dad who has a short fuse. When his kids don't listen, he yells. Every time, he feels terrible afterward. But it keeps happening. So he tries something. Every time he feels the anger rising, he says out loud, give me a second. And he walks into another room. Takes three deep breaths. Prays, God, help me. Then comes back. His kids think it's kind of funny at first. But over time, the yelling goes way down. And his teenage son says to him one day, Dad, I've noticed you don't yell anymore. That's James one nineteen.

Or a woman who's known for being blunt. She tells it like it is. And she's proud of that. But she starts noticing that people don't really open up to her. So she starts practicing asking questions before giving her opinion. Listening longer. And she's surprised. People start trusting her more.

So here's what I'd love for you to take with you this week.

First, practice listening. In your next conversation, try not to interrupt. Let the other person finish. Ask a follow-up question before you share your thoughts.

Second, slow down your speech. Before you respond, especially when you're upset, pause. Count to five. Ask, is this going to help?

Third, watch for sparks. Notice the little things you say that hurt people. Sarcasm. Eye rolls. Under-your-breath comments. Small sparks.

Fourth, use the same mouth for good. If you're going to praise God with your mouth, use it to bless people too. Encourage someone today.

And fifth, ask for help. James knew what it was like to be changed by Jesus. Ask Jesus to change how you speak. He can do it.

Your words are powerful. They can start fires or bring healing. Be quick to listen, slow to speak, and slow to anger. It might be the most practical thing you do this week.
"""),
        rec("faith_60", "After You've Failed", "1 Peter · Book 60 of 66", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/faith_60.1edf7e69aac0.mp3"), """
Have you ever let someone down so badly that you didn't know how to face them? Not just a small mistake. A real betrayal. You broke a promise. You weren't there when they needed you. You said or did something you can't undo. And now you're stuck in that shame. Wondering if you can ever be trusted again. If that's you, the man who wrote this letter knows exactly how you feel.

First Peter was written by the apostle Peter. And to understand why his words are so powerful, you have to know what happened to him.

Peter was one of Jesus' closest friends. Bold. Loud. Loyal. The night before Jesus was crucified, Peter swore he'd never leave Him. Even if everybody else did, he'd stay. He'd die for Him.

And then, a few hours later, Jesus was arrested. And Peter followed at a distance. He ended up in a courtyard near a fire. And three different people recognized him. And three times, Peter said, I don't know Him. The third time, he even cursed and swore. And right then, a rooster crowed. And Luke says Jesus turned and looked at Peter. And Peter went out and wept bitterly.

Can you imagine? Your best friend is being beaten and tried, and you just said three times that you don't even know him. And he looked at you.

But that's not the end of Peter's story. After the resurrection, Jesus met Peter on a beach. And He cooked him breakfast. And then three times, Jesus asked him, Peter, do you love Me? Three times. Once for every denial. And each time Peter said yes, Jesus said, feed My sheep. He restored him. He gave him his calling back.

So when Peter writes this letter years later, he's writing as a man who's been forgiven. A man who knows what it's like to fail and be restored.

And in chapter five, he says this. "Casting all your worries on him, because he cares for you." That's First Peter chapter five, verse seven.

Cast it. Throw it. Like a fisherman casting a net. Peter was a fisherman. He knew how to throw something with all his strength. And he's saying, throw your worries on God. All of them. Because He cares about you.

Peter also talks a lot in this letter about suffering. And hope. He says, in chapter one, that we've been given a living hope through the resurrection of Jesus. Living hope. Not dead hope. Not wishful thinking. Hope that's alive because Jesus is alive.

Picture a man who cheated on his wife. When it came out, his whole world fell apart. His wife was devastated. His kids were angry. His friends didn't know what to say. And he felt like Peter in that courtyard, weeping. He'd betrayed the person he loved most. But slowly, through a lot of counseling and a lot of humility, things began to heal. It took years. His wife chose to stay and work through it. And he said, I don't deserve her forgiveness. And I don't deserve God's. But I've received both. And it's made me a different man.

Restoration doesn't always look like that. Sometimes relationships don't come back. But with God, there's always restoration available.

So here's what I'd love for you to take with you this week.

First, failure isn't the end. Peter failed big. And Jesus still called him. Your worst moment isn't your final chapter.

Second, let Jesus restore you. He's not standing there with His arms crossed. He's on the beach, cooking breakfast, waiting to talk to you.

Third, cast your worries. Every anxiety. Every regret. Throw it on Him. He cares about you.

Fourth, make it right where you can. Restoration with God often leads to restoration with people. Apologize. Make amends. Be patient with the process.

And fifth, hold onto living hope. Jesus is alive. That means your story isn't over.

Peter went from denying Jesus to writing part of the Bible. If God could do that with him, He can do something with you too. Cast it all on Him. He cares.
"""),
        rec("faith_61", "God Isn't Slow, He's Patient", "2 Peter · Book 61 of 66", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/faith_61.97b2ecefd119.mp3"), """
Have you ever prayed for someone for years and wondered why God's taking so long? Your son who walked away from faith. Your husband who doesn't believe. Your best friend who's lost in addiction. And you've been praying and praying, and nothing seems to change. And you start wondering, is God even listening? Why doesn't He just do something? Peter talks about that in his second letter.

Second Peter was written near the end of Peter's life. He knew he didn't have much time left. And he was worried about the believers he was writing to. People were mocking them. Saying things like, where's this Jesus who's supposed to come back? It's been years. Nothing's changed. Everything's going on just like it always has.

And in chapter three, Peter responds. He says, don't forget this. With the Lord, one day is like a thousand years, and a thousand years like one day. God doesn't experience time the way we do.

And then he says this. "The Lord is not slow concerning his promise, as some count slowness; but is patient with us, not wishing that anyone should perish, but that all should come to repentance." That's Second Peter chapter three, verse nine.

God isn't slow. He's patient.

Do you hear the difference? Slow means He's late. Like He forgot or doesn't care. Patient means He's waiting on purpose. Because He loves people. Because He's giving everyone time to turn to Him.

That changes how I think about waiting. When I'm praying for someone and it feels like nothing's happening, maybe God's not ignoring me. Maybe He's being patient with them. The same patience He showed me.

Because think about it. How long did God wait for you? How many years did you wander before you came back? How many times did He give you another chance?

Peter also talks about growing in faith. In chapter one he says, add to your faith virtue, and to virtue knowledge, and to knowledge self-control, and to self-control perseverance, and to perseverance godliness, and to godliness brotherly kindness, and to brotherly kindness love. It's like building a staircase. One step at a time. You don't get all of it at once. You grow.

And I think God is patient with that growth too. He doesn't expect you to be perfect overnight.

Picture a mom who's been praying for her son for fifteen years. He walked away from God in college. He's been through a divorce, a DUI, a lot of pain. And every night, she prays for him. Sometimes she gets discouraged. Sometimes she wonders if it's pointless. But she keeps praying. And one day, when he's thirty-eight, he calls her. He says, Mom, I went to a service last Sunday. I don't know what's happening. But I think God's getting my attention. And she cries for an hour. Fifteen years. God wasn't slow. He was patient.

Or a man who's been trying to break a habit for years. He feels like he's failing. But when he looks back, he realizes, he's not where he used to be. He's growing. Slowly. One step at a time. And God's been patient with him the whole way.

So here's what I'd love for you to take with you this week.

First, God isn't slow. When you're tempted to think He's forgotten, remember, He's patient. He's working on His timeline, not yours.

Second, keep praying for that person. Don't give up. God's patience with them might be exactly what saves them.

Third, remember His patience with you. Think about how long He waited for you. Let that give you patience for others.

Fourth, keep growing. Pick one thing from Peter's list. Self-control. Kindness. Perseverance. Work on that one this week.

And fifth, trust His timing. You might not see the answer when you want it. But God's not late. He's never late.

He's not slow. He's patient. And His patience is the reason any of us are here at all.
"""),
        rec("faith_62", "You Are His Child", "1 John · Book 62 of 66", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/faith_62.f6fbd81d15d1.mp3"), """
What did you need from your parents that you never got? Maybe it was affection. A hug. Someone saying, I love you. Maybe it was approval. Someone saying, I'm proud of you. Maybe it was safety. Someone who protected you instead of scaring you. A lot of us are walking around with a hole where that love was supposed to be. And it affects everything. How we see ourselves. How we treat people. Even how we see God. If that's you, I want to read you something from First John.

First John was written by the apostle John. He was one of Jesus' closest friends. In his gospel, he calls himself the disciple whom Jesus loved. Isn't that something? He didn't call himself the disciple who was the smartest or the most faithful. He identified himself by being loved.

And by the time he writes this letter, he's an old man. And his main message is love. God's love for us. And our love for each other.

In chapter three, he says this. "Behold, how great a love the Father has given to us, that we should be called children of God!" That's First John chapter three, verse one.

Behold. Look at this. Stop and see it. How great a love. That we should be called His children.

And then he adds, and we are. It's not just a nice title. It's true. You are God's child.

Think about what that means. Not His servant. Not His employee. Not someone He tolerates. His child. With full access. Full love. Full belonging.

And in chapter four, John says, "There is no fear in love; but perfect love casts out fear." That's First John chapter four, verse eighteen.

Perfect love casts out fear. A lot of our fears come from not being sure we're loved. Fear of rejection. Fear of not being enough. Fear of being abandoned. And God's perfect love drives that fear out. When you know, really know, that you're loved by God, the fear loses its grip.

And then John connects it to how we treat people. He says we love because He first loved us. And if someone says, I love God, but hates his brother, he's a liar. Because you can't love God whom you haven't seen if you don't love the person you have seen.

It's like a cup. When God fills you with His love, it overflows onto other people.

Picture a woman who grew up with a father who was cold and critical. Nothing she did was ever good enough. And she brought that into her faith. She saw God the same way. Distant. Disappointed. Always waiting for her to mess up. And then a friend gave her a card with First John three one written on it. Behold, how great a love the Father has given to us, that we should be called children of God. And she said she read it a hundred times. And slowly, she started to believe that God was a different kind of father. And it changed how she parented her own kids. She hugged them more. Told them she was proud of them. Because she'd finally received it herself.

Or a man who grew up in foster care. Bounced from home to home. Never really belonged anywhere. And when he became a believer, the idea that God adopted him into His family was the most powerful thing he'd ever heard. He finally had a Father who'd never send him away.

So here's what I'd love for you to take with you this week.

First, behold it. Stop and look at how much God loves you. Read First John three one every day this week.

Second, call yourself what God calls you. Child of God. Say it out loud. I am a child of God.

Third, let love cast out fear. When you feel afraid of rejection or failure, remind yourself, I'm loved by God. That can't be taken away.

Fourth, receive before you give. You can't give love you've never received. Let God fill you up first.

And fifth, let it overflow. Love someone this week the way God loves you. Patiently. Generously. Without keeping score.

Whatever you didn't get from your parents, God wants to give you. You're His child. Fully loved. Fully accepted. Fully home.
"""),
        rec("faith_63", "Face to Face", "2 John · Book 63 of 66", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/faith_63.bdef696f3391.mp3"), """
When was the last time you had a real conversation with someone? Not a text. Not a comment on a post. Not a quick wave across the parking lot. A real, face to face, sit down and talk conversation. A lot of us are more connected than ever and lonelier than ever. We've got hundreds of contacts and nobody to call at midnight. There's a short letter in the Bible, just thirteen verses, that ends with a line I think a lot of us need to hear.

Second John was written by the apostle John, the same John who wrote the gospel and the first letter. By now he's an old man. And this letter is addressed to "the chosen lady and her children." Some people think that was an actual woman and her family. Others think it was John's way of referring to a local group of believers. Either way, it's personal. It's warm.

And the letter is about two things that go together. Truth and love.

John says he loves them in the truth. And he says he was so glad to find some of her children walking in truth. And then he reminds them of a command they've had from the beginning. "That we love one another." That's Second John, verse five.

And then he defines love. "This is love, that we should walk according to his commandments." That's Second John, verse six. Love isn't just a feeling. It's a way of walking. A way of living.

He also warns them about people going around teaching things that weren't true about Jesus. And he tells them, be careful. Don't let those people mislead you.

So he holds both together. Love people. But hold onto the truth. Don't give up one for the other.

Some of us are all truth and no love. We're right, and we make sure everyone knows it. But we're harsh. Cold. Nobody wants to be around us. And some of us are all love and no truth. We're so nice that we never say anything hard. We let things slide that shouldn't slide. John says you need both. Truth spoken in love. Love that doesn't abandon truth.

And then at the very end of the letter, John says this. "Having many things to write to you, I don't want to do so with paper and ink, but I hope to come to you, and to speak face to face, that our joy may be made full." That's Second John, verse twelve.

Face to face. That our joy may be complete.

He's saying, there's only so much I can do in a letter. I want to see you. Because something happens when we're together in person that can't happen any other way.

I think that's so relevant right now. We text when we should call. We call when we should visit. We send a thumbs-up emoji when we should give a hug. And our joy isn't full.

Picture a woman who's been texting her mom every day for years. Little updates. Pictures of the kids. Quick check-ins. And she thought that was enough. But then her mom got sick. And she drove four hours to see her. And they sat on the porch and talked for six hours. About everything. Things they'd never said in a text. And she said, I can't believe how much I'd been missing. Face to face.

Or two friends who'd drifted apart. They'd still like each other's posts. Wish each other happy birthday online. But they hadn't actually talked in years. Then one of them said, let's grab coffee. And they sat there for three hours. And both of them left saying, why did we wait so long?

So here's what I'd love for you to take with you this week.

First, hold truth and love together. Check yourself. Do you lean too far toward being right? Or toward being nice? Ask God to help you balance.

Second, walk in love. Love isn't just what you feel. It's how you act. Do something loving for someone today.

Third, pick up the phone. Instead of texting someone this week, call them. Hear their voice.

Fourth, go see someone. Who have you been meaning to visit? A parent? An old friend? Someone who's lonely? Make it happen.

And fifth, put the phone down when you're with people. When you're face to face, be fully there. Look them in the eye.

There's a kind of joy that only comes when people are together. John knew it. Don't settle for paper and ink. Go see the people you love. Face to face.
"""),
        rec("faith_64", "Be a Gaius, Not a Diotrephes", "3 John · Book 64 of 66", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/faith_64.b21de30a0b38.mp3"), """
Have you ever worked with someone who always needed to be in charge? They had to be first. They had to have the last word. They had to get the credit. And if they didn't, they'd make everyone miserable. We've all met someone like that. And if we're honest, sometimes we've been that person. There's a little letter in the Bible, the shortest book in the New Testament, that talks about two very different kinds of people.

Third John is another letter from the apostle John. And it's written to a man named Gaius. And John loves him. He opens with this. "I pray that you may prosper in all things and be healthy, even as your soul prospers." That's Third John, verse two.

Isn't that a nice way to start a letter? I hope you're doing well in everything. I hope you're healthy. Just like your soul is healthy. John cared about Gaius as a whole person. Body, soul, all of it.

And then John praises Gaius for something specific. Hospitality. Traveling believers would come through town, people spreading the message about Jesus, and Gaius would take them in. Feed them. Give them a place to stay. Send them on their way with what they needed. Even though they were strangers to him. John says, you're doing a faithful thing. You're showing love.

Gaius was generous. Welcoming. Open.

But then John mentions someone else. A man named Diotrephes. And John says, "Diotrephes, who loves to be first among them, doesn't accept what we say." That's Third John, verse nine.

Who loves to be first. That's how John describes him. That was his main characteristic. He loved being in charge.

And John lists what Diotrephes was doing. He was gossiping about John with wicked words. He wouldn't welcome the traveling believers. And he was stopping other people from welcoming them too. He was even kicking people out of the fellowship if they did.

So you've got Gaius, who opens his door. And Diotrephes, who slams it shut. Gaius, who serves. Diotrephes, who controls.

And then John gives a simple instruction. "Beloved, don't imitate that which is evil, but that which is good." That's Third John, verse eleven.

Don't copy the bad example. Copy the good one.

I think we all have a little Gaius and a little Diotrephes in us. There's a part of us that wants to be generous and welcoming. And there's a part that wants to be first. That wants control. That wants credit.

Jesus talked about this. He said, whoever wants to be first must be last of all and servant of all. That's the opposite of Diotrephes. Jesus, who had every right to be first, washed His disciples' feet.

Picture a woman who's been running a volunteer group for years. And a new person joins with some great ideas. And her first reaction is to feel threatened. To shut them down. This is how we've always done it. But she catches herself. She thinks, am I being a Diotrephes? So she invites the new person to lead a project. And it goes great. And the whole group gets better.

Or a family that opens their home every Thanksgiving to anyone who doesn't have somewhere to go. College students. Coworkers far from home. A widow from down the street. Their table's crowded and loud and messy. And people still talk about it years later. That's Gaius.

So here's what I'd love for you to take with you this week.

First, pray for people's whole lives. Like John prayed for Gaius. Pray for their health, their work, their soul. Tell them you're praying.

Second, open your door. Invite someone over for a meal. Someone new. Someone who might be lonely. Practice hospitality.

Third, check your need to be first. Where do you need control? Where do you need credit? Be honest. Ask God to help you let go.

Fourth, don't gossip. Diotrephes talked trash about John. If you catch yourself talking negatively about someone who isn't there, stop.

And fifth, imitate what's good. Look for the Gaiuses in your life. People who are generous and welcoming. Learn from them. Be like them.

The world has plenty of people who love to be first. Be the one who opens the door instead.
"""),
        rec("faith_65", "Kept", "Jude · Book 65 of 66", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/faith_65.ff2e8ede62ea.mp3"), """
Do you ever worry that you won't make it? That you'll fall away from God someday. That the pressure, the temptation, the doubt, the pain will eventually be too much. And you'll just drift. Maybe you've seen it happen to people you know. People who were on fire for God, and then one day, they just weren't. And you wonder, could that be me? There's a one-chapter book near the end of the Bible that speaks right to that fear.

Jude was another brother of Jesus. Like James, he didn't believe at first. But after the resurrection, he did. And he became a leader among the early believers.

He says at the start that he wanted to write about the salvation they all shared. But he felt like he had to write about something more urgent. False teachers had slipped in among the believers. People who were twisting God's grace into an excuse to do whatever they wanted. And Jude warns them strongly. Most of the letter is a pretty intense warning.

But then, near the end, his tone shifts. He gives the believers some instructions. And then he ends with one of the most beautiful blessings in the whole Bible.

First, the instructions. Verse twenty-one. "Keep yourselves in God's love." That's Jude, verse twenty-one.

Keep yourselves in God's love. Not, earn God's love. Not, make God love you. Keep yourself in it. Stay where the love is. Like staying in the sunshine instead of wandering into the shade.

How do you do that? Jude says, by building yourselves up in your faith. By praying. By waiting for the mercy of Jesus.

And then he says something about other people. Verse twenty-two. "On some have compassion, making a distinction." That's Jude, verse twenty-two. Some translations say, have mercy on those who doubt.

Have mercy on those who doubt. Not judgment. Not shaming. Mercy. If you know someone struggling with their faith, be gentle with them.

And then, the ending. Verses twenty-four and twenty-five. "Now to him who is able to keep them from stumbling, and to present you faultless before the presence of his glory in great joy, to God our Savior, who alone is wise, be glory and majesty, dominion and power, both now and forever. Amen." That's Jude, verses twenty-four and twenty-five.

To Him who is able to keep you from stumbling.

Do you hear that? It's not ultimately about whether you can hold on. It's about whether He can hold on to you. And He can. He's able.

And not only will He keep you, He'll present you faultless before His glory. With great joy. Not, with reluctance. Not, barely. With great joy.

Picture a man who went through a really dark season. His wife died. He lost his job. And he got so angry at God that he stopped praying for almost two years. He thought his faith was gone. But one day, he walked past a chapel and heard a hymn his wife used to sing. And he sat down on the steps outside and wept. And he realized, he hadn't let go of God. God had never let go of him. He'd been kept, even when he couldn't keep himself.

Or a young woman who's terrified of falling away. Every time she doubts, she panics. And someone shows her Jude twenty-four. He is able to keep you from stumbling. And she realizes, it's not all on her. God's holding her too. And that brings a peace she's never felt.

So here's what I'd love for you to take with you this week.

First, keep yourself in God's love. Stay close. Pray. Read. Spend time with other believers. Stay in the sunshine.

Second, have mercy on doubters. If someone you love is struggling with their faith, don't lecture them. Be gentle. Be patient. Love them.

Third, if you're the one doubting, be gentle with yourself. Doubt doesn't mean you're lost. Bring your questions to God.

Fourth, remember who's holding on. It's not just about your grip. It's about His. He's able to keep you.

And fifth, picture that day. You, standing before God. Faultless. And Him, full of great joy. That's where this is all heading.

You might be afraid you won't make it. But you're not holding on alone. He's able to keep you. And He will.
"""),
        rec("faith_66", "Every Tear", "Revelation · Book 66 of 66", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/faith_66.01c1a00dcc6a.mp3"), """
We're almost at the end. Not just the end of this series. The end of the Bible. And I don't know what you're carrying right now. Maybe it's grief. Maybe it's sickness. Maybe it's a broken marriage, a kid who's lost, a job that's gone, a body that's failing. Maybe you're just tired of how hard this world is. And you're wondering, does it ever get better? Is there a point to all this? The very last book of the Bible answers that question.

Revelation was written by the apostle John. By now, he's very old. Most of the other apostles have been killed for their faith. And John's been exiled to a small island called Patmos. Basically a prison island. Alone. Far from the people he loved.

And while he's there, God gives him a vision. A huge, sweeping vision of what's coming. And a lot of Revelation is hard to understand. There are beasts and battles and symbols that people have argued about for two thousand years. But the main message is actually really clear. God wins. Evil loses. And everything sad comes untrue.

Early in the book, Jesus speaks to seven groups of believers. And to one of them, He says this. Chapter three. "Behold, I stand at the door and knock. If anyone hears my voice and opens the door, then I will come in to him, and will dine with him, and he with me." That's Revelation chapter three, verse twenty.

Jesus knocking. Not breaking the door down. Knocking. Waiting for you to open it. And when you do, He comes in and eats with you. That's friendship. That's closeness.

Then, at the end of the book, in chapter twenty-one, John sees a new heaven and a new earth. The old world, with all its pain, has passed away. And he hears a loud voice from the throne. And it says this.

"Behold, God's dwelling is with people; and he will dwell with them, and they will be his people, and God himself will be with them as their God. He will wipe away from them every tear from their eyes. Death will be no more; neither will there be mourning, nor crying, nor pain, any more. The first things have passed away." That's Revelation chapter twenty-one, verses three and four.

He will wipe away every tear.

Not just stop the crying. Wipe the tears. Personally. Like a parent kneeling down and wiping their child's face.

Every tear. The ones you cried at the funeral. The ones you cried in the hospital. The ones you cried alone in the car so nobody would see. The ones nobody knows about. Every single one.

No more death. No more mourning. No more crying. No more pain.

And then the one sitting on the throne says, "Behold, I am making all things new." That's Revelation chapter twenty-one, verse five.

All things. Not some things. All things.

And remember, this is how the Bible ends. Genesis started with a garden, and God walking with people. And then it all went wrong. And the whole Bible is the story of God working to bring us back. And here, at the very end, God's living with His people again. Face to face. In a city with a river and a tree of life. Back where it started. Only better.

Picture a woman who's lived with chronic pain for twenty years. Every day hurts. And sometimes she wonders if it'll ever end. And she reads Revelation twenty-one four, and she starts crying. Because she realizes, it will. One day, there'll be no more pain. Not just less. None. And that hope is what gets her out of bed on the hard mornings.

Or a man standing at his son's grave. And somebody reads these verses. No more death. And he holds onto that like a lifeline. Because he believes he'll see his son again. In a place where nobody ever says goodbye.

So here's what I want to leave you with. Not just for this week. For the rest of your life.

First, open the door. Jesus is knocking. If you've never let Him in, or if you've shut Him out for a while, open the door. He wants to sit with you.

Second, your tears matter. God sees every one. He's keeping track. And one day, He'll wipe them all away.

Third, this isn't the end. Whatever you're going through right now, it's not the final chapter. The final chapter is a new heaven, a new earth, and God with His people forever.

Fourth, live with hope. Not wishful thinking. Real hope. Let the ending shape how you live today. Be kind. Be brave. Be faithful. Because you know how the story ends.

And fifth, hold on. A little longer. He's making all things new. Including you.

We started this whole journey in a garden, with God asking, where are you? And we end with God saying, I'm here. I'm with you. I'll wipe every tear. I'm making everything new.

That's the story. That's the whole Bible. God coming to find us, and God bringing us home. And He's not done. Not with the world. Not with you. Behold, He's making all things new.
"""),
    ) }

    /** Sermons for hard seasons (new parents, betrayal, overwhelm, doubt...). */
    val SEASONS: List<SanctuaryJourney> by lazy { listOf(
        rec("wellness_67", "For the Mom Who Feels Like She's Drowning", "Genesis 16 and 21, Hagar", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/facing_20a.3ee722a85370.mp3", "https://holysteps.org/sermon-audio/facing_20b.385b8fe8539f.mp3"), """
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
        rec("wellness_68", "For the New Dad Who's Struggling Too", "Matthew 1 and 2, Joseph", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/wellness_68.72deb18bebb7.mp3"), """
When a new baby comes home, almost everyone asks how the mom is doing. And that's good. She needs it. But hardly anybody asks the dad. And so a lot of new fathers just push through. They go back to work. They stay strong. They hold everything together. And inside, some of them are falling apart. Anxious. Irritable. Exhausted. Feeling disconnected from the baby. Feeling like they're failing at the most important job they've ever had. If that's you, I want to tell you about a new dad in the Bible who carried a lot quietly.

His name was Joseph. Jesus' earthly father.

Think about what Joseph went through. His fiancée tells him she's pregnant, and it's not his. And the Bible says Joseph was a righteous man and didn't want to shame her. He was trying to figure out how to handle it quietly. And then an angel tells him in a dream, don't be afraid to take Mary as your wife.

Don't be afraid. Which tells me Joseph was afraid.

Then they have to travel to Bethlehem while she's about to give birth. No room anywhere. The baby's born in a place where animals were kept. And not long after, Joseph has another dream. Herod is trying to kill the child. Get up. Take the child and His mother. Go to Egypt.

And the Bible says, "He arose and took the young child and his mother by night, and departed into Egypt." That's Matthew chapter two, verse fourteen.

By night. In the dark. With a newborn and a wife who'd just given birth. Moving to a foreign country. No job lined up. No family nearby. Just a man trying to protect his family.

And you know what's amazing? Joseph never says a single word in the whole Bible. Not one recorded sentence. He just quietly carries it.

A lot of dads are like that. Carrying fear and pressure without saying a word.

Now here's what I want you to know. Fathers can have postpartum depression and anxiety too. It's real. It doesn't make you less of a man. It can show up as sadness. But in a lot of dads, it shows up as anger, irritability, working all the time, drinking more, pulling away, or feeling numb. And it can be treated.

Postpartum Support International helps dads too. You can call them at one, eight hundred, nine four four, four seven seven three. And talking to your own doctor is a strong move, not a weak one.

Picture a new dad who started staying later and later at work after the baby came. He told himself he was providing. But really, he was scared to go home. He felt useless with the baby, and every time she cried, his chest got tight. His wife thought he didn't care. And one night he finally broke down in the car and called his brother. And his brother said, man, I went through the same thing. Go talk to somebody. And he did. And a few months later, he was the one doing bath time every night. Laughing.

The Bible says God is a Father. Psalm one oh three says, "Like a father has compassion on his children, so the Lord has compassion on those who fear him." That's Psalm one hundred three, verse thirteen. God isn't a harsh father who wants you to just tough it out. He has compassion on you.

So here's what I'd love for you to take with you this week.

First, you're allowed to struggle. Joseph was afraid. You can be too. Strong men still need help.

Second, notice the signs. Anger, pulling away, numbness, drinking more, working too much. Those can be signs you're hurting, not just stressed.

Third, say it to someone. Your wife. A friend. A brother. A doctor. Don't carry it in silence like Joseph had to.

Fourth, take care of your body. Sleep when you can. Eat real food. Move. Cut back on alcohol. Your mind depends on your body.

And fifth, lean on your Father. God has compassion on you. Talk to Him like a son talks to a good dad.

You're doing something hard and holy. You don't have to do it alone or in silence. Your family needs you healthy. And so does God's heart for you.
"""),
        rec("wellness_69", "When Panic Hits", "Psalm 55", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/facing_19a.a97f7f79371d.mp3", "https://holysteps.org/sermon-audio/facing_19b.04f5efe6f11b.mp3"), """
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
        rec("wellness_70", "When You Can't Sleep", "Esther 6 and Psalm 4", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/facing_13a.43b23aae849e.mp3", "https://holysteps.org/sermon-audio/facing_13b.b4079da50c38.mp3"), """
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
        rec("wellness_71", "When You Don't Want to Be Here Anymore", "2 Corinthians 1 and Psalm 88", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/wellness_71.a78f5e87b62a.mp3"), """
I want to talk to you gently for a few minutes. Because maybe you're in a place right now where life feels like too much. Where you're so tired of hurting that you've thought it would be easier not to be here. Maybe you haven't told anyone. Maybe you feel ashamed of even thinking it. If that's you, I'm really glad you're listening. And before anything else, I want you to know this. You are not alone. What you're feeling can change. And help is real.

If you're in danger right now, please stop and call or text nine eight eight. Or call nine one one. Right now. Someone will answer. You can come back to this later.

Let me tell you something that might surprise you. The Bible doesn't pretend people never feel this way. Some of the strongest people of faith felt it.

The apostle Paul, the man who wrote much of the New Testament, wrote this in Second Corinthians. He said, "We were weighed down exceedingly, beyond our power, so much that we despaired even of life." That's Second Corinthians chapter one, verse eight.

Despaired even of life. Paul. And then he goes on. He says that it happened so they would rely not on themselves, but on God who raises the dead. And he says God delivered them, and would deliver them again.

There's a psalm too, Psalm eighty-eight, that's one of the saddest prayers in the whole Bible. The writer says his soul is full of troubles. He feels like he's near the grave. He feels forgotten and alone. And unlike most psalms, it doesn't end with a happy turn. It ends in darkness.

Why would God put a prayer like that in the Bible? I think it's so you'd know you can bring Him even this. Even the darkest feelings. He's not shocked. He's not angry. He's not going to turn away. The person who prayed Psalm eighty-eight was still talking to God. Still reaching. That counts.

And here's what I want you to hear really clearly. The pain you're in right now is real. But the thought that it'll never get better is not the truth. Depression and despair tell you that things will always feel like this. They lie. People who have felt exactly where you are have found their way back to hope. Over and over. With support, with treatment, with time, with people who love them. It really does get better.

So here are a few things I'd ask you to do. Please.

Tell someone today. A friend. A family member. A pastor. A counselor. Your doctor. Say the actual words: I've been having thoughts of not wanting to be here. It might be the hardest sentence you've ever said. But it's the beginning of getting help. People who love you would rather know.

Call or text nine eight eight. Any time, day or night. You don't have to be in the middle of a crisis to call. You can call just because you're struggling. They're there to listen.

Make your space safer. If there's anything around that you've thought about using to hurt yourself, ask someone you trust to hold onto it for a while. That one step can make a big difference during the hardest moments.

And make a plan for the hard moments. Write down a few people you can call. A few things that help you get through, even a little. A walk. A song. A shower. A prayer. A place you can go. Keep that list on your phone.

Jesus said, "Come to me, all you who labor and are heavily burdened, and I will give you rest." That's Matthew chapter eleven, verse twenty-eight. He didn't say, come once you're feeling better. He said, come heavy. Come tired. Come as you are.

Picture a young man who'd been hiding these thoughts for months. He finally texted his older sister late one night. Just, I'm not okay. And she called him right back and stayed on the phone until he agreed to call nine eight eight together with her. He started seeing a counselor that week. It took time. There were hard days. But a year later he said, I'm so glad I'm still here. I didn't think I'd ever say that.

So here's what I'd love for you to take with you. Not just this week. Today.

First, you're not alone. Paul despaired of life. The psalmist sat in darkness. You're not weird or weak or faithless for hurting this much.

Second, tell one person today. Say the words. Let someone in.

Third, call or text nine eight eight. Save the number in your phone right now.

Fourth, make your space safer, and make a plan for the hard moments.

And fifth, hold on to hope, even if it's borrowed hope right now. Let other people hold it for you until you can hold it yourself. God delivered Paul. And He has not given up on you.

You matter. Your life matters. Please stay. And please reach out today.
"""),
        rec("wellness_72", "What About Him?", "John 21", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/facing_17a.31b716c9f903.mp3", "https://holysteps.org/sermon-audio/facing_17b.4eef0af55b43.mp3"), """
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
        rec("wellness_73", "Who Holds Up Your Arms?", "Exodus 17", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/wellness_73.f53fdf2b99b1.mp3"), """
Are you taking care of someone right now? A spouse who's sick. A child with special needs. A parent with dementia. A family member in recovery. Day after day, you show up. You manage the appointments, the medicines, the meltdowns, the bills. And you love them. But you're so tired. And nobody's really asking how you're doing. If you're a caregiver, I want to tell you about a moment where even Moses needed someone to hold him up.

In Exodus seventeen, the Israelites are attacked by an army called the Amalekites. Joshua leads the fighting down in the valley. And Moses goes up on a hill with the staff of God in his hands, with his brother Aaron and a man named Hur.

And the Bible says that as long as Moses held his hands up, Israel was winning. But when his arms got tired and he lowered them, the enemy started winning.

And of course, his arms got tired. You can't hold your arms up all day. Try it. A few minutes, and they start shaking.

So here's what happened. Aaron and Hur took a stone and put it under Moses so he could sit down. And then they stood on either side of him and held up his arms. One on each side. And the Bible says, "His hands were steady until the going down of the sun." That's Exodus chapter seventeen, verse twelve.

Steady until sunset. Not because Moses was strong enough. Because he wasn't doing it alone.

Caregiving is a lot like holding your arms up all day. It's important. It matters so much. And it's exhausting. And you can't do it forever without help.

And notice, they gave him a rock to sit on. Even Moses needed to sit down.

Caregivers often feel guilty for needing a break. Like if they rest, they're failing the person they love. But burnout doesn't help anybody. When caregivers get completely depleted, everyone suffers. Getting help, taking breaks, and caring for your own health are part of caring well.

Picture a man whose wife has early-onset Alzheimer's. He's been her full-time caregiver for three years. He hasn't had a full night's sleep in months. He stopped seeing friends. He stopped going to the doctor himself. And one day his old friend from work shows up and says, I'm taking your Tuesdays. Every Tuesday, I'm sitting with her for four hours, and you're going to do something for you. He resisted at first. But that Tuesday, he went fishing for the first time in two years. And he cried in the boat. Because somebody was holding up his arms.

Or a mom of a child with autism who joined a parent support group. Just being in a room with people who understood made her feel less alone. That's Aaron and Hur too.

There's a verse in Galatians that I think every caregiver should hear. "Let's not be weary in doing good, for we will reap in due season, if we don't give up." That's Galatians chapter six, verse nine. And right before that, "Bear one another's burdens." That's Galatians chapter six, verse two. You bear their burden. But someone needs to help bear yours.

So here's what I'd love for you to take with you this week.

First, your work matters. What you do as a caregiver is holy. God sees every appointment, every sleepless night.

Second, find your Aaron and Hur. Who can help hold up your arms? A sibling. A friend. A neighbor. Ask. Be specific. Can you take Tuesdays?

Third, sit down on the rock. Take breaks without guilt. Rest is how you keep going.

Fourth, look into support. Respite care, caregiver support groups, local agencies, and your loved one's doctor can often point you to help. You don't have to figure it all out yourself.

And fifth, take care of your own health. Go to your own doctor. Talk to a counselor if you're overwhelmed. Your loved one needs you healthy.

You were never meant to hold your arms up alone. Let somebody stand beside you. Steady until the going down of the sun.
"""),
        rec("wellness_74", "You Can't Do It Alone", "Exodus 18", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/wellness_74.e91260b44466.mp3"), """
Are you the person everyone depends on? At work, at home, in your family, in your friend group. You're the fixer. The strong one. The one who always says, I've got it. And you're proud of that, in a way. But you're also running on empty. And somewhere deep down, you're scared that if you ask for help, everyone will see you're not as strong as they think. There's a conversation in the Bible between Moses and his father-in-law that I think every strong person needs to hear.

After God led the Israelites out of Egypt, Moses' father-in-law, a man named Jethro, came to visit. And the next morning, he watched Moses work.

And it was a lot. The Bible says Moses sat from morning until evening, with people standing in line all day long, bringing him their problems and disputes. Every single case. Moses handled all of them himself.

And Jethro watched this and said, what are you doing? Why are you sitting here alone, with everyone standing around you from morning to evening?

And Moses explained, the people come to me to ask God's direction. I settle their disagreements. I teach them God's laws.

And Jethro said this. "The thing that you do is not good. You will surely wear away, both you, and this people that is with you; for the thing is too heavy for you. You are not able to perform it yourself alone." That's Exodus chapter eighteen, verses seventeen and eighteen.

You're going to wear yourself out. It's too heavy for you. You can't do it alone.

And then Jethro gave him a plan. Find capable, trustworthy people. Let them handle the smaller things. You handle the biggest ones. And he said, if you do this, "you will be able to endure."

And Moses listened. He did exactly what Jethro said.

I love that. Moses, the man who talked to God face to face, needed his father-in-law to tell him to ask for help. And he was humble enough to listen.

Asking for help isn't weakness. It's wisdom. It's how you endure.

And that includes asking for help with your mental health. A lot of strong people wait way too long to talk to a counselor or a doctor. They figure they should be able to handle it. But Jethro's words apply there too. It's too heavy for you. You're not able to do it alone.

Picture a woman who's a nurse manager, a mom of three, and the person her whole extended family calls when anything goes wrong. She's been having trouble sleeping, snapping at her kids, and crying in the car on her way to work. And she keeps telling herself it's just a busy season. Until a coworker pulls her aside and says, gently, you're not okay. And you don't have to be okay. Let me help you find someone to talk to. And she finally makes an appointment with a counselor. And she starts letting her husband take over some of the family calls. And she says, I didn't realize how heavy it was until I set some of it down.

Proverbs says, "Where there is no counsel, plans fail; but in a multitude of counselors they are established." That's Proverbs chapter fifteen, verse twenty-two.

So here's what I'd love for you to take with you this week.

First, listen to your Jethro. Is someone in your life telling you you're doing too much? They might be right. Listen.

Second, admit it's too heavy. Say it out loud. This is too much for me to carry alone.

Third, hand something off. Pick one thing you've been doing that someone else could do. Ask them. Let them.

Fourth, ask for help with your heart and mind too. If you're struggling, talk to a counselor, your doctor, or a pastor. That's how strong people endure.

And fifth, let others grow. When Moses shared the load, other people got to use their gifts. Your asking for help might be a blessing to them too.

You don't have to do it all alone. God never meant you to. Ask for help. That's how you'll endure.
"""),
        rec("wellness_75", "When Someone Close Betrays You", "Psalm 55 and John 13", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/wellness_75.5fafeb19fb08.mp3"), """
There's a kind of pain that's different from almost any other. It's when the person who hurts you is someone you trusted. A best friend who shared your secret. A spouse who cheated. A business partner who stole. A family member who turned on you. An enemy's attack hurts. But a friend's betrayal cuts all the way to the bone. And it makes you wonder if you can ever trust anyone again.

David knew this pain. In Psalm fifty-five, he writes, "For it was not an enemy who insulted me, then I could have endured it." That's Psalm fifty-five, verse twelve. He says, if it had been an enemy, I could've handled it. I could've hidden from him.

"But it was you, a man like me, my companion, and my familiar friend. We took sweet fellowship together." That's Psalm fifty-five, verses thirteen and fourteen.

It was you. My friend. We used to talk for hours. We worshiped side by side.

You can hear the heartbreak in that, can't you?

And Jesus knew this pain too. Judas was one of His twelve closest friends. He traveled with Jesus for three years. He ate with Him. And at the last supper, Jesus said, one of you will betray Me. And then Judas went out and did it. With a kiss.

So when you bring God the pain of betrayal, you're bringing it to Someone who's been there. He knows exactly what it feels like.

Now let me say some things that I hope will help.

First, betrayal often causes real trauma. You might find yourself replaying it over and over. Having trouble sleeping. Feeling suspicious of everyone. Feeling anxious or depressed. Those are normal reactions to a deep wound. They're not signs that you're weak.

Second, forgiveness and trust are two different things. Forgiveness is letting go of your right to get even. Handing the person to God. That can happen even if they never say sorry. But trust is something that gets rebuilt over time, through changed behavior. You can forgive someone and still not trust them yet. You can forgive someone and still keep a healthy distance. And sometimes, especially if the person is unsafe, distance is the wise and right choice.

Third, don't let one betrayal close your heart to everyone. That's what betrayal wants to do. Make you so scared of being hurt that you never let anyone close again. But healing usually happens in relationships. Safe ones. Slowly.

Picture a woman whose husband had a secret affair for two years. When it came out, her whole world collapsed. She couldn't eat or sleep. She felt like a fool. And for a long time, she didn't trust anyone. Not friends. Not family. Not even God. She started seeing a counselor who specialized in betrayal trauma. And slowly, she began to heal. She forgave him, eventually, though their marriage didn't survive. And she learned to trust again, one safe person at a time. She says now, the betrayal was real. But it didn't get the last word.

David ended Psalm fifty-five with this. "Cast your burden on the Lord, and he will sustain you." That's Psalm fifty-five, verse twenty-two. And then, "But I will trust in you." That's Psalm fifty-five, verse twenty-three.

He was betrayed by his friend. But he still chose to trust God.

So here's what I'd love for you to take with you this week.

First, your pain is real. Betrayal by someone close is one of the deepest wounds. Don't minimize it.

Second, Jesus understands. He was betrayed by a friend with a kiss. Bring Him your pain. He knows.

Third, separate forgiveness from trust. You can work toward forgiving without immediately trusting. Let trust be earned slowly, if it's safe at all.

Fourth, get support. Talk to a counselor, especially if you're stuck replaying it, can't sleep, or feel anxious all the time.

And fifth, keep your heart open to safe people. Don't let one betrayal lock you away from everyone. Let healing happen in safe relationships, slowly.

Someone you trusted hurt you. That's real. But God hasn't betrayed you. Cast your burden on Him. He'll hold you up.
"""),
        rec("wellness_76", "For the Parent of a Struggling Child", "Matthew 15", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/wellness_76.af9a26901e0f.mp3"), """
There's a special kind of helplessness that comes from watching your child struggle and not being able to fix it. Maybe your teenager is depressed and won't talk to you. Maybe your son is caught in addiction. Maybe your daughter is anxious all the time, or hurting herself, or pulling away. And you'd do anything. Anything. To make it better. But you can't make it go away. If that's where you are, there's a mother in the Gospels I want you to meet.

In Matthew fifteen, Jesus goes to the region of Tyre and Sidon. That's outside Israel. Gentile territory. And a Canaanite woman comes running to Him. And she's crying out, loud. "Have mercy on me, Lord, you son of David! My daughter is severely demonized!" That's Matthew chapter fifteen, verse twenty-two.

Have mercy on me. Notice that. Her daughter was the one suffering. But she says, have mercy on me. Because when your child hurts, you hurt.

And here's the hard part. At first, Jesus doesn't answer her. Not a word. And His disciples get annoyed and say, send her away, she keeps shouting at us.

But she doesn't stop. She comes and kneels in front of Him and says, "Lord, help me." That's Matthew chapter fifteen, verse twenty-five.

Lord, help me. That's it. That's the prayer.

Jesus tests her. He says something that sounds hard about the children's bread and dogs. And she doesn't back down. She says, yes, Lord, but even the dogs eat the crumbs that fall from their master's table. She's saying, I'll take crumbs. Just help my daughter.

And Jesus says, "Woman, great is your faith! Be it done to you even as you desire." That's Matthew chapter fifteen, verse twenty-eight. And her daughter was healed that very hour.

What I see in this mom is persistence. She didn't give up when Jesus was silent. She didn't give up when the disciples tried to push her away. She kept asking. She kept fighting for her child.

That's what so many parents of struggling kids do. They keep showing up. They keep praying. They keep knocking on doors. They keep asking for help.

Now let me say a few practical things. If your child is struggling with their mental health, you don't have to have all the answers. Their pediatrician or doctor is a good place to start. A licensed counselor who works with kids or teens can help a lot. And if your child ever talks about wanting to die or hurting themselves, take it seriously every time. Stay with them. Call or text nine eight eight together, or call nine one one if they're in danger. And make your home safer by putting away or locking up anything they could use to hurt themselves.

And please, take care of yourself too. Parents of struggling kids often carry so much fear and guilt that they fall apart themselves. You can't pour from an empty cup. Find a support group for parents. Talk to a counselor yourself. Let your friends know what you're going through.

And here's something important. Your child's struggle is not proof that you failed as a parent. Good parents have kids who struggle. It happens in loving families all the time.

Picture a dad whose sixteen-year-old son started withdrawing. Stopped eating much. Stopped seeing friends. Stayed in his room. The dad kept asking what was wrong and got nothing. And one night he just sat outside his son's door and said, I'm not going anywhere. I love you. When you're ready, I'm right here. A week later, his son opened up. They went to the doctor together. Then to a counselor. It's been a long road. But they're on it together. And the dad says that night outside the door, all he prayed was, Lord, help me.

So here's what I'd love for you to take with you this week.

First, pray the simple prayer. Lord, help me. Help my child. You don't need more words than that.

Second, keep knocking. Don't give up when help is slow. Call another doctor. Ask another question. Keep fighting for your kid.

Third, get professional help. A doctor or counselor who works with young people can make a real difference. You don't have to figure it all out alone.

Fourth, take warning signs seriously. If your child talks about wanting to die or hurting themselves, act right away. Call or text nine eight eight, or nine one one in an emergency.

And fifth, care for yourself too. Find support. Talk to someone. It's not your fault. And you can't carry this alone.

You love your child so much. And God loves them even more than you do. Keep bringing them to Jesus. Lord, help me. He hears that prayer.
"""),
        rec("wellness_77", "When Someone Else's Win Feels Like Your Loss", "1 Samuel 18, Saul and David", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/wellness_77.2d7a1cae7961.mp3"), """
Have you ever been happy for someone with your mouth while something sour twisted in your stomach? Your coworker gets the promotion you wanted. Your friend's business takes off. Your sister's kids win every award. And you say congratulations. But inside, it feels like their win is your loss. Like there's only so much good to go around, and they just took your share. There's a king in the Bible who let that feeling eat him alive.

His name was Saul. He was Israel's first king. Tall, strong, chosen by God. And then a young shepherd named David killed the giant Goliath. And everybody loved him.

When the army came home from battle, the women came out of every town, singing and dancing. And this is what they sang. "Saul has slain his thousands, and David his ten thousands." That's First Samuel chapter eighteen, verse seven.

And the Bible says, "Saul was very angry, and this saying displeased him." That's First Samuel chapter eighteen, verse eight. He said, they've given David ten thousands, and me only thousands. What more can he get but the kingdom?

And then there's this chilling line. "Saul watched David from that day and forward." That's First Samuel chapter eighteen, verse nine.

He watched him. Not with admiration. With suspicion. Jealousy took up residence in Saul's heart. And it changed everything. He started throwing spears at David. He chased him through the wilderness for years. He wasted the rest of his reign trying to destroy someone who'd only ever served him.

Here's what's sad. Nothing David did took anything away from Saul. David was loyal. He served the king. He played music to calm him when he was troubled. Saul was still king. But comparison convinced him that David's success was a threat.

That's what comparison does. It tells you that someone else's blessing means less for you. But God isn't running out of good things. His love isn't a pie that gets smaller when someone else gets a slice.

And here's something worth knowing. Comparison and envy aren't just spiritual problems. They can feed real anxiety and depression. When you're always measuring yourself against others, especially online, it can make you feel worse about your life, even when your life is okay.

Picture a man whose college roommate became wildly successful. Big house. Fancy car. Always traveling. And every time he saw a post, he felt smaller. He started being short with his wife. Unhappy with his job. Unhappy with everything. Until one day his wife said, you were happy before you started watching his life. And he realized she was right. He muted the account. He started writing down what he was thankful for. And he called his old roommate and actually talked to him. Turns out the guy was going through a divorce and was lonely. The highlight reel wasn't the whole story.

So here's what I'd love for you to take with you this week.

First, notice the sour feeling. When someone else's good news makes you feel worse, pay attention. That's comparison talking.

Second, remember God's not running out. Someone else's blessing doesn't shrink yours. Say it out loud. There's enough.

Third, don't watch them. Saul watched David from that day forward. If certain people's lives make you miserable, stop watching so closely. Mute. Unfollow. Step back.

Fourth, bless them on purpose. Say something kind to the person you envy. Pray for them by name. It breaks the spell.

And fifth, look at your own life with gratitude. Write down three good things every night this week. Your life has blessings you've stopped seeing.

Saul lost years to jealousy. You don't have to. Let other people win. And keep your eyes on the God who has plenty for you too.
"""),
        rec("wellness_78", "The One Who Felt Unchosen", "Genesis 29, Leah", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/facing_07a.708f28cc1438.mp3", "https://holysteps.org/sermon-audio/facing_07b.3f8e72f2b569.mp3"), """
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
        rec("wellness_79", "When Your Own Family Betrays You", "Genesis 50, Joseph", SceneKind.NIGHT, listOf("https://holysteps.org/sermon-audio/wellness_79.d81374a53ffb.mp3"), """
Betrayal by a stranger hurts. Betrayal by your own family can feel like it breaks something inside you that never quite heals. A parent who chose someone else over you. Siblings who turned on you. Family who lied about you, stole from you, or left you when you needed them most. If that's part of your story, I want to tell you about a man whose brothers sold him.

Joseph was seventeen and his father's favorite. His brothers hated him for it. And one day, out in the fields, they grabbed him, threw him in a pit, and sold him to traders headed to Egypt. Then they dipped his coat in goat's blood and let their father believe he was dead.

His own brothers.

Joseph became a slave in Egypt. Then he was falsely accused and thrown in prison. Years went by. Thirteen years from the pit to the palace. But eventually God raised him up to become second in command over all of Egypt.

And then a famine hit. And who shows up in Egypt begging for food? His brothers. They don't recognize him. But he recognizes them.

Imagine that moment. Every ounce of power is in his hands. He could get revenge. He could throw them in prison. He could make them slaves like they made him.

And here's what the Bible tells us about Joseph's heart. When he sees them, he has to leave the room to cry. Over and over. He weeps so loudly that the Egyptians hear him.

He didn't cry because he didn't care. He cried because it still hurt. Years later. Betrayal doesn't stop hurting just because time passes.

Eventually Joseph tells them who he is. And later, after their father dies, the brothers are terrified Joseph will finally get revenge. And Joseph says this, in Genesis fifty. "Don't be afraid, for am I in the place of God? As for you, you meant evil against me, but God meant it for good." That's Genesis chapter fifty, verses nineteen and twenty.

You meant evil against me. He didn't pretend it was fine. He named it. What you did was evil. But God took it and brought good out of it.

That's not excusing what they did. It's refusing to let what they did have the last word.

Now, I want to be careful. Joseph's story ended in reconciliation. Not every family story does. Some family members never apologize. Some are still unsafe. Forgiveness means letting go of revenge. It doesn't always mean going back to the way things were. Sometimes healthy boundaries are the right choice.

Picture a man whose parents cut him off when he was twenty after a family fight. Twenty years of silence. Missed weddings. Missed grandkids. He went through years of counseling to deal with the hurt. And when his father finally reached out, sick and old, he had to decide. He chose to meet him. Carefully. With his counselor's help. It wasn't a movie ending. But he said, I could finally say, you hurt me, and also, I'm not going to let that hurt run my life anymore.

So here's what I'd love for you to take with you this week.

First, name it honestly. Joseph said, you meant evil. Don't pretend family betrayal didn't hurt.

Second, it's okay that it still hurts. Joseph wept years later. Old wounds can still ache. That doesn't mean you're not healing.

Third, let go of revenge. You're not in the place of God. Let Him handle justice.

Fourth, choose boundaries wisely. Forgiveness and reconciliation aren't the same. Get wise counsel about what's safe.

And fifth, look for the good God can bring. Not to excuse the evil. But to refuse to let it be the end of your story.

What your family did might have been meant for evil. But God isn't done. He's still writing. And He can bring good out of even this.
"""),
        rec("wellness_80", "When Someone You Raised Turns Against You", "Psalm 3, David and Absalom", SceneKind.DAWN, listOf("https://holysteps.org/sermon-audio/wellness_80.dab661eeb7cd.mp3"), """
Some betrayals come from enemies. Some come from friends. But some of the most painful come from people you raised. Your child. Someone you mentored. Someone you gave everything to. And they turn on you. Tell lies about you. Take your place. Leave you behind. If you've felt that, King David has been there.

David's son Absalom was handsome, charming, and ambitious. And he slowly turned the people's hearts away from his father. He'd stand at the city gate and say, if only I were judge, I'd give you justice. He was building a following. And eventually he declared himself king and marched on Jerusalem.

David had to flee his own city. Barefoot. Weeping. With his head covered. Running from his own son.

And while he was running, he wrote Psalm three. It starts like this. "Lord, how my adversaries have increased! Many are those who rise up against me. Many there are who say of my soul, 'There is no help for him in God.'" That's Psalm three, verses one and two.

People were saying, God's done with David. And David's own son was leading them.

But then David says, "But you, Lord, are a shield around me, my glory, and the one who lifts up my head." That's Psalm three, verse three.

The one who lifts up my head. When you're betrayed, your head drops. Shame. Grief. Exhaustion. And God lifts it.

And then this. "I laid myself down and slept. I awakened; for the Lord sustains me." That's Psalm three, verse five.

Think about that. David's on the run. His son wants him dead. And he lies down and sleeps. Not because everything was fine. Because he trusted God to hold him through the night.

If betrayal is keeping you up at night, replaying everything, this psalm is for you.

And here's the part of David's story that breaks my heart. When Absalom was killed in the battle, David didn't celebrate. He wept. "Oh my son Absalom, my son, my son Absalom! I wish I had died for you." That's Second Samuel chapter eighteen, verse thirty-three. Even after the betrayal, he still loved his son.

Love and betrayal can live in the same heart. That's what makes it so painful.

Picture a mom whose adult daughter, struggling with addiction, stole from her, lied about her to the rest of the family, and cut her off. She's heartbroken and furious and still loves her. All at once. She lies awake every night. Her counselor suggested she pray Psalm three before bed. And she started saying, Lord, You're my shield. You lift up my head. I'm going to lie down and sleep, because You'll sustain me. It didn't fix her daughter. But it helped her survive the nights.

So here's what I'd love for you to take with you this week.

First, you can love someone and still be hurt by them. Both are real. Don't let anyone tell you that you have to pick one.

Second, let God lift your head. Betrayal makes you hang your head. Ask God to lift it.

Third, pray Psalm three at night. Read it before bed. Say, I'll lie down and sleep, because You sustain me.

Fourth, protect yourself. Loving someone doesn't mean letting them keep hurting you. Set boundaries. Get support.

And fifth, get help for the nights. If betrayal has wrecked your sleep for weeks, talk to a counselor or your doctor. You need rest to heal.

David was betrayed by his own son. And God still held him up. He'll hold you up too. Lie down tonight. He's watching.
"""),
        rec("wellness_81", "Open My Eyes", "2 Kings 6, Elisha's Servant", SceneKind.DUSK, listOf("https://holysteps.org/sermon-audio/wellness_81.c778063a3378.mp3"), """
Have you ever woken up already panicking? Before your feet even hit the floor, your heart's racing, your chest is tight, and your mind is screaming about everything that could go wrong. It's like your body sees danger everywhere. Even when you're safe. There's a story in Second Kings about a young man who woke up and panicked. And how God answered.

The prophet Elisha was helping Israel by warning the king about every move the enemy army of Aram made. So the king of Aram got furious and sent a huge army with horses and chariots to capture Elisha. They came at night and surrounded the city where he was staying.

Early the next morning, Elisha's servant got up and went outside. And there it was. A massive army. Horses. Chariots. Everywhere he looked.

And he ran back to Elisha and said, "Alas, my master! What shall we do?" That's Second Kings chapter six, verse fifteen.

That's panic. Pure panic. What do we do? What do we do?

And Elisha said this. "Don't be afraid; for those who are with us are more than those who are with them." That's Second Kings chapter six, verse sixteen.

And then Elisha prayed. "Lord, please open his eyes, that he may see." That's Second Kings chapter six, verse seventeen.

And God opened the young man's eyes. And he looked again. And the mountain was full of horses and chariots of fire all around Elisha.

The army was real. But so was God's protection. The servant just couldn't see it.

Panic does that. It narrows your vision. All you can see is the danger. Your body goes into full alarm, and your brain locks on to the threat. It's like tunnel vision. And sometimes the most helpful thing is to slowly widen your view again. To see what else is true.

That's actually close to something counselors teach for panic. When it hits, slow your breathing way down. Breathe out longer than you breathe in. And then ground yourself in the present. Look around and name what you see. Feel your feet on the floor. Notice what's actually happening right now, not just what your fear is shouting.

And you can pray the same prayer Elisha prayed. Lord, open my eyes. Help me see what's really true. Help me see You here.

And if panic is happening a lot, please talk to your doctor or a counselor. Panic is very treatable. You don't have to live like this.

Picture a woman who started having panic attacks after a car accident. Every time she got behind the wheel, her heart would race and she'd feel like she couldn't breathe. All she could see was danger. She started working with a counselor who helped her practice slow breathing and grounding. And she added her own piece. Before she started the car, she'd pray, Lord, open my eyes. Help me see that You're here. It took time. But slowly, driving stopped feeling like a battlefield.

So here's what I'd love for you to take with you this week.

First, the fear feels real, and that's okay. The army was real too. Don't beat yourself up for panicking.

Second, there's more than you can see. Those who are with you are more than those against you. God's there, even when panic hides Him.

Third, widen your view. When panic hits, slow your breath. Name what you see. Feel your feet. Come back to right now.

Fourth, pray Elisha's prayer. Lord, open my eyes. It's short enough to pray in the middle of panic.

And fifth, get help if it keeps happening. Talk to a doctor or counselor. There's real help for panic.

You might wake up surrounded by fear. But you're also surrounded by something else. Ask God to open your eyes. He's closer than the fear.
"""),
        rec("wellness_82", "Jesus Knows What Overwhelm Feels Like", "Luke 22, Gethsemane", SceneKind.MEADOW, listOf("https://holysteps.org/sermon-audio/wellness_82.83dce0c81e77.mp3"), """
Have you ever felt anxiety in your body? Not just worried thoughts. Physical. Your stomach in knots. Your hands shaking. Sweat running down your back. Your heart pounding so hard you can feel it in your ears. It can be scary. And sometimes you feel ashamed of it, like a person of faith shouldn't feel like this. If that's you, I want to take you to a garden on the worst night of Jesus' life.

After the Last Supper, Jesus went to a garden called Gethsemane with His disciples. He knew what was coming. Betrayal. Arrest. Torture. The cross. And He took Peter, James, and John a little farther and said to them, "My soul is exceedingly sorrowful, even to death. Stay here, and watch with me." That's Matthew chapter twenty-six, verse thirty-eight.

My soul is overwhelmed. That's Jesus talking.

Then He went a little farther, fell on His face, and prayed. "My Father, if it is possible, let this cup pass away from me; nevertheless, not what I desire, but what you desire." That's Matthew chapter twenty-six, verse thirty-nine.

And Luke, who was a doctor, adds a detail the others don't. "Being in agony he prayed more earnestly. His sweat became like great drops of blood falling down on the ground." That's Luke chapter twenty-two, verse forty-four.

Agony. Sweat pouring off of Him. His body reacting to the overwhelming stress.

Jesus. The Son of God. Experiencing distress so intense it showed up in His body.

That tells me something important. Feeling overwhelmed isn't a sin. Your body reacting to stress isn't a lack of faith. Jesus felt it. And He didn't hide it. He told His friends. He fell on His face. He prayed honestly.

And look at what He did with it. He asked His friends to stay with Him. He brought it to the Father, honestly, more than once. And He surrendered to God's will.

And Luke tells us something else. An angel came and strengthened Him. God didn't take the cup away. But He sent strength for it.

Isaiah says, "You will keep whoever's mind is steadfast in perfect peace, because he trusts in you." That's Isaiah chapter twenty-six, verse three. Not a mind that never feels fear. A mind that keeps coming back to God.

Picture a man who gets so anxious before his job reviews that he gets physically sick. Shaking hands. Upset stomach. Can't sleep for days. And he's always felt embarrassed by it. Weak. Until someone pointed out Luke twenty-two to him. Jesus sweat like drops of blood. And he realized, my body reacting doesn't make me a failure. So he started doing what Jesus did. Telling a friend. Praying honestly. Asking for strength, not just escape. And he talked to his doctor, who helped him find a counselor. The anxiety's still there sometimes. But it doesn't control him anymore.

So here's what I'd love for you to take with you this week.

First, your body's response isn't shameful. Jesus' body showed His distress. Yours can too. It's part of being human.

Second, tell someone. Jesus asked His friends to stay with Him. Ask yours.

Third, pray honestly. Tell God exactly what you're scared of. Then say, not my will, but Yours. Both prayers are allowed.

Fourth, ask for strength, not just escape. Sometimes God doesn't take the hard thing away. But He sends strength for it.

And fifth, care for your body. Slow breathing, walking, sleep, and less caffeine can all help. And if anxiety is showing up in your body a lot, talk to your doctor.

Jesus knows what overwhelm feels like. He's been in the garden. He's not ashamed of you. He's with you in it.
"""),
        rec("wellness_83", "Learning to Rest When Life Isn't Calm", "Mark 4, Asleep in the Storm", SceneKind.FOREST, listOf("https://holysteps.org/sermon-audio/wellness_83.2803cdb453b3.mp3"), """
Do you ever feel like you can't rest until everything's fixed? Like you can't relax until the bills are paid, the kids are okay, the project's done, and the problem's solved? And since something's always wrong, you never really rest. Your body's in bed, but your mind is still on duty. There's a moment in the Gospels where Jesus did something that seems almost impossible. He slept in a storm.

In Mark four, Jesus and His disciples got into a boat to cross the Sea of Galilee. And a huge windstorm came up. Waves were crashing over the sides. The boat was filling with water.

And where was Jesus? Mark tells us. "He himself was in the stern, asleep on the cushion."

Asleep. On a cushion. In a storm.

The disciples, several of whom were experienced fishermen, were terrified. They woke Him up and said, "Teacher, don't you care that we are dying?" That's Mark chapter four, verse thirty-eight.

And Jesus got up, spoke to the wind and the waves, and said, "Peace! Be still!" That's Mark chapter four, verse thirty-nine. And the wind stopped, and there was a great calm.

But I keep coming back to that cushion. Jesus could sleep in the storm because He knew who held the storm. His rest didn't depend on the weather. It depended on His trust in the Father.

A lot of us can't sleep because we feel like we have to keep watch over everything. If I stop worrying, something bad will happen. But worrying at two in the morning doesn't keep anyone safe. It just keeps you tired.

Jesus said, "Come to me, all you who labor and are heavily burdened, and I will give you rest." That's Matthew chapter eleven, verse twenty-eight. And, "my yoke is easy, and my burden is light."

Now, rest is spiritual. But it's also practical. Sleep matters so much for your mental health. Poor sleep makes anxiety and depression worse. And anxiety and depression make sleep worse. It's a cycle.

So here are some things that help. Keep a steady wake-up time, even on weekends. Keep your bed for sleep, not scrolling. If you can't sleep after a while, get up and do something calm in dim light until you're sleepy. Cut back on caffeine in the afternoon. Put your phone across the room. And if insomnia has lasted for weeks, talk to your doctor about a therapy called CBT for insomnia. It often helps more than sleeping pills, and the results tend to last.

And as you lie down, you can picture Jesus asleep on that cushion. Breathe slowly. And pray, Lord, You're in the boat. I can rest.

Picture a single mom who hadn't slept well in a year. Every night she'd lie there worrying about money, about her son, about everything. And she felt like if she stopped worrying, she'd be letting her guard down. One night she read Mark four and realized, Jesus wasn't careless when He slept. He was trusting. So she started a small routine. Phone in the kitchen. A short prayer handing everything to God. Slow breathing. Same wake-up time every day. And she talked to her doctor, who connected her to a sleep program. Slowly, the nights got easier.

So here's what I'd love for you to take with you this week.

First, rest is trust. Jesus slept in the storm because He trusted His Father. Rest doesn't mean you don't care. It means you trust Someone bigger.

Second, you don't have to keep watch all night. Worrying at night doesn't protect anyone. Hand it to God before bed.

Third, build a wind-down routine. Same time. Phone away. Dim lights. Short prayer. Slow breathing.

Fourth, protect your mornings. Wake up at the same time every day. It helps your body find its rhythm.

And fifth, get help if sleep stays broken. Talk to your doctor. Ask about CBT for insomnia. You deserve real rest.

The storm might still be blowing. But Jesus is in the boat. You can lay your head down tonight.
"""),
        rec("wellness_84", "God Is in This Place", "Genesis 28, Jacob at Bethel", SceneKind.STREAM, listOf("https://holysteps.org/sermon-audio/wellness_84.870c636c7399.mp3"), """
Have you ever had a night where you felt completely alone? Maybe you just moved somewhere new. Maybe your marriage fell apart and you're in a new apartment with boxes everywhere. Maybe you're in a hospital bed. And when the lights go off, the loneliness and the fear come rushing in. And sleep feels impossible. There's a story about a young man spending one of the loneliest nights of his life. And what happened while he slept.

Jacob had messed up. Badly. He'd tricked his father and stolen his brother Esau's blessing. And Esau was so angry he planned to kill him. So Jacob ran. Leaving home. Leaving his mother. Heading to a far-off land where he didn't know anyone.

And on the first night, he stopped in the middle of nowhere. No inn. No house. Just open land. The Bible says he took one of the stones there, put it under his head, and lay down to sleep.

A rock for a pillow. Alone. On the run. Probably scared. Probably feeling guilty.

And while he slept, he had a dream. He saw a stairway reaching from earth to heaven, with angels going up and down on it. And God stood above it and spoke to him. And God made him a promise.

"Behold, I am with you, and will keep you, wherever you go, and will bring you again into this land. For I will not leave you, until I have done that which I have spoken of to you." That's Genesis chapter twenty-eight, verse fifteen.

I am with you. I will keep you. I will not leave you.

God said that to a guy who'd just lied to his father and stolen from his brother. On the run. Sleeping on a rock.

And Jacob woke up and said, "Surely the Lord is in this place, and I didn't know it." That's Genesis chapter twenty-eight, verse sixteen.

He thought he was alone. He wasn't.

That's what I want you to hear tonight. Wherever you're lying down, whatever brought you there, God is in this place. Even if you didn't know it.

Nights can be the hardest time for people who are struggling. Anxiety gets louder in the dark. Loneliness feels heavier. Bad memories come back. If nights are hard for you, you're not alone in that. And it's worth building some gentle habits to help. A calming routine before bed. Dim lights. Putting your phone away. Writing down worries so your mind can let go of them. Listening to something peaceful. And praying. Even just Jacob's words. Lord, You're in this place.

And if nighttime loneliness or fear is getting really heavy, or if you're having dark thoughts at night, reach out. Call a friend. Call or text nine eight eight. You don't have to wait until morning.

Picture a young woman who moved across the country for her first job. She didn't know anyone. And the first few weeks, she'd lie in bed every night and cry. The apartment felt so empty. One night she read Genesis twenty-eight and stopped at, surely the Lord is in this place, and I didn't know it. And she wrote it on a sticky note and put it on the wall next to her bed. Every night, she'd read it before turning off the light. It didn't fix the loneliness overnight. But it reminded her she wasn't as alone as she felt. And slowly, she started making friends.

So here's what I'd love for you to take with you this week.

First, God is in this place. Wherever you're lying down tonight. Say it out loud.

Second, God meets messy people. Jacob had just done wrong. God still showed up. You don't have to be perfect for Him to be near.

Third, make nights gentler. Build a calming routine. Dim lights. Phone away. Write down worries. Pray.

Fourth, put a promise where you can see it. Write Genesis twenty-eight fifteen on a note by your bed. I am with you. I will not leave you.

And fifth, reach out at night if you need to. Don't wait until morning if it's heavy. Call a friend. Call or text nine eight eight.

You might be sleeping on a rock tonight. But heaven isn't far. God is in this place. And He's not leaving.
"""),
        rec("wellness_85", "When You Feel Like You Can't Go On", "Numbers 11, Moses", SceneKind.MOUNTAIN, listOf("https://holysteps.org/sermon-audio/wellness_85.63a36b174174.mp3"), """
I want to talk to anyone who's carrying so much that it feels like it's crushing you. Maybe you've even thought, I can't do this anymore. I'd rather not be here than keep living like this. If you're in that place right now, please hear this first. If you're in danger, call or text nine eight eight, or call nine one one. Right now. You can come back to this later.

There's a moment in the book of Numbers where Moses hit the wall.

He'd been leading the Israelites through the wilderness for a long time. And they complained constantly. About the food. About the water. About everything. And in Numbers eleven, they were crying again, saying, we want meat. We remember the food we ate in Egypt. All we have is this manna.

And Moses broke. He went to God and said, why have You treated me this way? Why did You put the weight of all these people on me? Did I give birth to them? Where am I supposed to get meat for all of them? And then he said, "I am not able to bear all this people alone, because it is too heavy for me." That's Numbers chapter eleven, verse fourteen.

And he went further. He told God that if this was how it was going to be, he'd rather die than keep going.

Moses. One of the greatest leaders who ever lived. So overwhelmed that he told God he didn't want to live.

And here's what's so important. God didn't scold him. God didn't say, how dare you, after everything I've done for you. God heard him. And God responded with help.

God told Moses to gather seventy trusted leaders. And God said He would put His Spirit on them too, "and they shall bear the burden of the people with you, that you not bear it yourself alone." That's Numbers chapter eleven, verse seventeen.

That you not bear it yourself alone.

God's answer to Moses' despair was people. Help. Sharing the load. Not a lecture. Support.

I think that's still how God often answers. Through people. Through a friend who listens. Through a counselor. Through a doctor. Through a crisis line worker at two in the morning. Through someone who helps carry what's too heavy for you.

So if you're feeling like Moses, here's what I'd ask you to do.

Say it out loud to God. Moses was completely honest. You can be too. God can handle it.

Then tell a person. Today. A friend, a family member, a pastor, a counselor, or your doctor. Use plain words. I've been feeling like I can't go on. Saying it to someone is how help begins.

Call or text nine eight eight. Anytime. You don't have to be in immediate danger. You can reach out just because it's too heavy.

Make your space safer. If there's anything around you've thought about using to hurt yourself, ask someone you trust to keep it for a while.

And let people share the load. Moses needed seventy helpers. You might need a few too. That's not failure. That's how God designed us.

Picture a pastor who'd been carrying everyone's problems for years. Hospital visits. Funerals. Marriages in crisis. And nobody was carrying him. One night, alone in his office, he realized he'd started thinking it'd be easier not to be here. And it scared him. The next morning, he called a counselor. Then he told his wife. Then he told the elders he needed help and some time off. They stepped up. He got treatment. He's still serving today. And he tells other leaders, I almost didn't make it because I tried to carry it alone.

So here's what I'd love for you to hold onto.

First, you're not the first to feel this. Moses did. Elijah did. Paul did. You're not faithless or weak.

Second, God hears you. He didn't turn away from Moses. He won't turn away from you.

Third, God sends help through people. Let them in. Tell someone today.

Fourth, call or text nine eight eight. Save it in your phone now.

And fifth, you don't have to bear it alone. That was God's promise to Moses. It's His promise to you.

Please stay. Please reach out today. There are people ready to help carry this with you.
"""),
        rec("wellness_86", "For the Anxious New Parent", "Exodus 2, Jochebed", SceneKind.OCEAN, listOf("https://holysteps.org/sermon-audio/wellness_86.b54a6ccd5270.mp3"), """
You love your baby more than anything. And you're terrified. Every cough. Every time they sleep too long. Every news story. You check on them over and over at night. And sometimes, terrible thoughts pop into your head out of nowhere. What if I drop them? What if something awful happens? And the thoughts scare you so much that you're afraid to say them out loud. If that's you, I want you to know you're not a bad parent. And you're not alone.

There's a mother in the Bible named Jochebed. She was Moses' mother. And she gave birth at the worst possible time.

Pharaoh had ordered that every Hebrew baby boy be thrown into the Nile River. Every one. And Jochebed had a son.

The Bible says that when she saw he was a fine child, she hid him for three months.

Can you imagine those three months? Every cry could give him away. Every knock at the door could be soldiers. She couldn't rest. She couldn't stop listening. That's a mother living in constant fear for her baby.

And when she couldn't hide him anymore, she made a basket, covered it with tar so it would float, put her baby inside, and set it in the reeds by the river. And she had his big sister, Miriam, stand nearby to watch.

That must have been the hardest thing she ever did. Letting go. Trusting that her baby would be okay outside her arms.

And God took care of him. Pharaoh's own daughter found the basket, felt compassion for the crying baby, and adopted him. And through Miriam's quick thinking, Jochebed got to nurse her own son. And she even got paid for it.

God protected that baby. And He gave him back to his mother.

Now let me say some things clearly, because they matter. A lot of new parents feel very anxious. And many have sudden, unwanted, scary thoughts about their baby getting hurt. Those thoughts can feel horrifying. But having them is common, and it doesn't mean you want them to happen or that you'll act on them. It's often part of postpartum anxiety, which is very treatable. Please tell your doctor. Saying it out loud to a professional is how you get help.

You can also call or text the National Maternal Mental Health Hotline at one, eight three three, eight five two, six two six two. Or reach Postpartum Support International at one, eight hundred, nine four four, four seven seven three. They help moms and dads.

But if you're ever confused about what's real, hearing or seeing things others don't, or feel like you might act on thoughts of harming yourself or your baby, that's an emergency. Call nine one one or nine eight eight right away.

Picture a new dad who couldn't stop checking whether his baby was breathing. Ten, fifteen times a night. He barely slept. And he kept having these flashes of awful things happening. He was ashamed. He thought something was wrong with him. Finally he told his wife, and she said, I've been having them too. They called their doctor together. And they learned it's common, it's treatable, and they weren't bad parents. They both got support. And the nights slowly got calmer.

So here's what I'd love for you to take with you this week.

First, your fear shows your love. Jochebed was afraid because she loved her baby so much. You're not a bad parent for feeling anxious.

Second, scary thoughts are common, and they're treatable. You don't have to hide them. Tell your doctor.

Third, reach out for help. The hotline. Postpartum Support International. Your doctor. You don't have to do this alone.

Fourth, let others help watch. Jochebed had Miriam. Let a partner, family member, or friend take some shifts so you can sleep.

And fifth, place your baby in God's hands. You can't control everything. But you can trust Him with what you can't control. Pray over your baby every night.

Jochebed put her baby in the river in a basket. And God was there. He's watching over your little one too. And He's watching over you.
"""),
        rec("wellness_87", "Clothed and in His Right Mind", "Mark 5, The Man Among the Tombs", SceneKind.RAIN, listOf("https://holysteps.org/sermon-audio/facing_15a.8fec6296e098.mp3", "https://holysteps.org/sermon-audio/facing_15b.c7af81227349.mp3"), """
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
        rec("wellness_88", "Jesus Meets You in Your Doubt", "John 20, Thomas", SceneKind.DAY, listOf("https://holysteps.org/sermon-audio/wellness_88.fc4d8b12b81a.mp3"), """
Do you ever feel like your faith has holes in it? You want to believe. You used to believe easily. But now you've got questions. Maybe something terrible happened and you can't make sense of it. Maybe you've been depressed so long that God feels far away. Maybe you've been hurt by people who claimed to follow Him. And now doubt sits with you like a heavy fog. And you feel guilty about it. If that's you, I want you to meet Thomas.

Thomas was one of Jesus' twelve disciples. And after Jesus was crucified, the disciples were crushed. Hiding. Scared. Grieving.

Then Jesus rose from the dead and appeared to them. But Thomas wasn't there that night. And when the others told him, we've seen the Lord, Thomas said this.

"Unless I see in his hands the print of the nails, and put my finger into the print of the nails, and put my hand into his side, I will not believe." That's John chapter twenty, verse twenty-five.

People call him Doubting Thomas. But think about where he was. His best friend and teacher had just been brutally killed. His hopes were shattered. And now people were telling him something that sounded too good to be true. He'd been hurt. He didn't want to be hurt again.

And for a whole week, Thomas lived with that doubt.

Then Jesus came back. And Thomas was there this time. And Jesus walked right up to him. Not to scold him. To meet him. And He said, "Reach here your finger, and see my hands. Reach here your hand, and put it into my side. Don't be unbelieving, but believing." That's John chapter twenty, verse twenty-seven.

Jesus gave Thomas exactly what he needed. He met him right where his doubt was.

And Thomas said, "My Lord and my God!" That's John chapter twenty, verse twenty-eight.

Some of the strongest words of faith in the whole Bible came from the guy who'd been doubting.

Here's what I want you to hear. Doubt doesn't disqualify you. Jesus doesn't walk away from people with questions. He comes closer.

And sometimes, doubt is tied up with other things. Grief. Trauma. Depression. When you're depressed, it can feel like God's gone silent, even when He hasn't. Taking care of your mental health can sometimes help the fog lift spiritually too. Talking to a counselor who respects your faith can be a big help.

And notice, Thomas came back to the group. He was with the other disciples when Jesus appeared. He didn't isolate himself completely. Stay connected with people even when you're doubting.

Picture a woman who lost her mom to cancer after years of praying for healing. Afterward, she couldn't pray. Couldn't read her Bible. Didn't know if she believed anymore. She felt like a fraud. But she kept going to a small group, even though she just sat there quietly. And one night, someone shared their own season of doubt. And she started crying. And she realized, God hadn't left. She'd just been too hurt to feel Him. Slowly, over many months, her faith came back. Different. Deeper. But real.

So here's what I'd love for you to take with you this week.

First, doubt doesn't disqualify you. Thomas doubted, and Jesus came for him.

Second, be honest about your questions. Tell God exactly what you're struggling to believe. He can handle it.

Third, stay connected. Thomas came back to the group. Don't isolate yourself, even if you just sit quietly with people of faith.

Fourth, care for your heart and mind. Grief, trauma, and depression can make God feel far. Getting help for those things can help your faith too.

And fifth, watch for Jesus to meet you. He met Thomas exactly where he was. He can meet you too. Maybe not the way you expect. But He's coming close.

You might be in your week of doubt right now. That's okay. Jesus hasn't given up on you. He's on His way. And He'll meet you right there.
"""),
    ) }

    fun byId(id: String): SanctuaryJourney? = BOOKS.firstOrNull { it.id == id } ?: SEASONS.firstOrNull { it.id == id }
}
