package com.holysteps.app.data

/**
 * CDC's "Learn the Signs. Act Early." developmental milestones (revised 2022), birth to 2 years: what most babies
 * (75% or more) do by each age. US government work, public domain. Not a screening tool: missing one is a reason to
 * talk with the doctor, not a diagnosis. Extracted from CDC's milestone checklists PDF; do not edit by hand.
 */
object CdcMilestones {
    data class Group(val area: String, val items: List<String>)
    data class Age(val months: Int, val label: String, val groups: List<Group>, val screening: Boolean)
    val AGES: List<Age> = listOf(
        Age(2, "2 months", listOf(
            Group("Social and emotional", listOf("Calms down when spoken to or picked up", "Looks at your face", "Seems happy to see you when you walk up to her", "Smiles when you talk to or smile at her")),
            Group("Language and communication", listOf("Makes sounds other than crying", "Reacts to loud sounds")),
            Group("Learning and thinking", listOf("Watches you as you move", "Looks at a toy for several seconds")),
            Group("Movement", listOf("Holds head up when on tummy", "Moves both arms and both legs", "Opens hands briefly"))
        ), screening = false),
        Age(4, "4 months", listOf(
            Group("Social and emotional", listOf("Smiles on his own to get your attention", "Chuckles (not yet a full laugh) when you try to make her laugh", "Looks at you, moves, or makes sounds to get or keep your attention")),
            Group("Language and communication", listOf("Makes sounds like “oooo”, “aahh” (cooing)", "Makes sounds back when you talk to him", "Turns head towards the sound of your voice")),
            Group("Learning and thinking", listOf("If hungry, opens mouth when she sees breast or bottle", "Looks at his hands with interest")),
            Group("Movement", listOf("Holds head steady without support when you are holding her", "Holds a toy when you put it in his hand", "Uses her arm to swing at toys", "Brings hands to mouth", "Pushes up onto elbows/forearms when on tummy"))
        ), screening = false),
        Age(6, "6 months", listOf(
            Group("Social and emotional", listOf("Knows familiar people", "Likes to look at himself in a mirror", "Laughs")),
            Group("Language and communication", listOf("Takes turns making sounds with you", "Blows “raspberries” (sticks tongue out and blows)", "Makes squealing noises")),
            Group("Learning and thinking", listOf("Puts things in her mouth to explore them", "Reaches to grab a toy he wants", "Closes lips to show she doesn’t want more food")),
            Group("Movement", listOf("Rolls from tummy to back", "Pushes up with straight arms when on tummy", "Leans on hands to support himself when sitting"))
        ), screening = false),
        Age(9, "9 months", listOf(
            Group("Social and emotional", listOf("Is shy, clingy, or fearful around strangers", "Shows several facial expressions, like happy, sad, angry, and surprised", "Looks when you call her name", "Reacts when you leave (looks, reaches for you, or cries)", "Smiles or laughs when you play peek-a-boo")),
            Group("Language and communication", listOf("Makes different sounds like “mamamama” and “babababa”", "Lifts arms up to be picked up")),
            Group("Learning and thinking", listOf("Looks for objects when dropped out of sight (like his spoon or toy)", "Bangs two things together")),
            Group("Movement", listOf("Gets to a sitting position by herself", "Moves things from one hand to her other hand", "Uses fingers to “rake” food towards himself", "Sits without support"))
        ), screening = true),
        Age(12, "1 year", listOf(
            Group("Social and emotional", listOf("Plays games with you, like pat-a-cake")),
            Group("Language and communication", listOf("Waves “bye-bye”", "Calls a parent “mama” or “dada” or another special name", "Understands “no” (pauses briefly or stops when you say it)")),
            Group("Learning and thinking", listOf("Puts something in a container, like a block in a cup", "Looks for things he sees you hide, like a toy under a blanket")),
            Group("Movement", listOf("Pulls up to stand", "Walks, holding on to furniture", "Drinks from a cup without a lid, as you hold it", "Picks things up between thumb and pointer finger, like small bits of food"))
        ), screening = false),
        Age(15, "15 months", listOf(
            Group("Social and emotional", listOf("Copies other children while playing, like taking toys out of a container when another child does", "Shows you an object she likes", "Claps when excited", "Hugs stuffed doll or other toy", "Shows you affection (hugs, cuddles, or kisses you)")),
            Group("Language and communication", listOf("Tries to say one or two words besides “mama” or “dada,” like “ba” for ball or “da” for dog", "Looks at a familiar object when you name it", "Follows directions given with both a gesture and words. For example, he gives you a toy when you hold out your hand and say, “Give me the toy.”", "Points to ask for something or to get help")),
            Group("Learning and thinking", listOf("Tries to use things the right way, like a phone, cup, or book", "Stacks at least two small objects, like blocks")),
            Group("Movement", listOf("Takes a few steps on his own", "Uses fingers to feed herself some food"))
        ), screening = false),
        Age(18, "18 months", listOf(
            Group("Social and emotional", listOf("Moves away from you, but looks to make sure you are close by", "Points to show you something interesting", "Puts hands out for you to wash them", "Looks at a few pages in a book with you", "Helps you dress him by pushing arm through sleeve or lifting up foot")),
            Group("Language and communication", listOf("Tries to say three or more words besides “mama” or “dada”", "Follows one-step directions without any gestures, like giving you the toy when you say, “Give it to me.”")),
            Group("Learning and thinking", listOf("Copies you doing chores, like sweeping with a broom", "Plays with toys in a simple way, like pushing a toy car")),
            Group("Movement", listOf("Walks without holding on to anyone or anything", "Scribbles", "Drinks from a cup without a lid and may spill sometimes", "Feeds herself with her fingers", "Tries to use a spoon", "Climbs on and off a couch or chair without help"))
        ), screening = true),
        Age(24, "2 years", listOf(
            Group("Social and emotional", listOf("Notices when others are hurt or upset, like pausing or looking sad when someone is crying", "Looks at your face to see how to react in a new situation")),
            Group("Language and communication", listOf("Points to things in a book when you ask, like “Where is the bear?”", "Says at least two words together, like “More milk.”", "Points to at least two body parts when you ask him to show you", "Uses more gestures than just waving and pointing, like blowing a kiss or nodding yes")),
            Group("Learning and thinking", listOf("Holds something in one hand while using the other hand; for example, holding a container and taking the lid off", "Tries to use switches, knobs, or buttons on a toy", "Plays with more than one toy at the same time, like putting toy food on a toy plate")),
            Group("Movement", listOf("Kicks a ball", "Runs", "Walks (not climbs) up a few stairs with or without help", "Eats with a spoon"))
        ), screening = true),
    )
}
