package com.holysteps.app.ui.screens

import com.holysteps.app.data.lockLabel
import com.holysteps.app.data.canUse
import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.DevotionalDay
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.DEVOTIONAL_FREE_DAYS
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.fullDevotional
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

// ─────────────────────────────────────────────
// Devotional Plan definitions (30-day each)
// ─────────────────────────────────────────────

data class DevotionalPlan(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val colorHex: String,
    val forGender: UserGender?, // null = both
    val days: List<DevotionalDay>
)

val WOMEN_STRENGTH_PLAN = DevotionalPlan(
    id = "women_strength_30",
    title = "Women of Strength",
    subtitle = "30-Day Journey",
    emoji = "🌸",
    colorHex = "#EC4899",
    forGender = UserGender.FEMALE,
    days = listOf(
        DevotionalDay(1, "Be Still and Know", "Be still, and know that I am God: I will be exalted among the heathen, I will be exalted in the earth.", "Psalm 46:10",
            "In the rush of daily life, God calls us to pause. Stillness is not weakness — it is an act of trust. When you stop striving and simply rest in His presence, you acknowledge that He is in control. Today, find three minutes to sit quietly before the Lord.",
            "Lord, teach me to be still. In the noise and demands of life, help me find my rest in You alone. Amen.", "Sit in silence for 3 minutes before checking your phone today."),
        DevotionalDay(2, "Strength in Weakness", "Therefore I take pleasure in infirmities, in reproaches, in necessities, in persecutions, in distresses for Christ’s sake: for when I am weak, then am I strong.", "2 Corinthians 12:10",
            "Our culture equates strength with self-sufficiency. But Paul discovered something radical: in admitting weakness, the power of Christ rests on us. Your hardest moments are not evidence of God's absence — they are invitations to His strength.",
            "Father, I release my need to appear strong. Fill my weakness with Your power today. Amen.", "Tell one person today about a time God carried you through weakness."),
        DevotionalDay(3, "Fearless Faith", "For God hath not given us the spirit of fear; but of power, and of love, and of a sound mind.", "2 Timothy 1:7",
            "Fear speaks loudly. It whispers you're not enough, that failure is certain, that the future is bleak. But God's word declares a different reality: you carry divine power, love, and discipline within you through the Holy Spirit.",
            "God, silence every voice of fear in my life. Let Your perfect love cast it out. Amen.", "Name one fear out loud and speak 2 Timothy 1:7 directly against it."),
        DevotionalDay(4, "Your Worth Is Not Your Work", "Who can find a virtuous woman? for her price is far above rubies.", "Proverbs 31:10",
            "Society measures worth by productivity. But your value was set at Calvary — before you accomplished anything. You are precious not because of what you do, but because of Whose you are.",
            "Lord, help me receive my worth from You, not from what I achieve or how others see me. Amen.", "Write down three qualities God loves about you that have nothing to do with performance."),
        DevotionalDay(5, "The God Who Sees", "And she called the name of the Lord that spake unto her, Thou God seest me: for she said, Have I also here looked after him that seeth me?", "Genesis 16:13",
            "Hagar was a runaway slave, invisible to the world. Yet God came to her in the wilderness and saw her completely. No matter how forgotten or overlooked you feel, the God of the universe has His eyes on you.",
            "El Roi — the God who sees — thank You for never looking away from me. Amen.", "Journal a moment this week when you felt unseen, then write: 'But God sees me.'"),
        DevotionalDay(6, "Rooted and Established", "That Christ may dwell in your hearts by faith; that ye, being rooted and grounded in love.", "Ephesians 3:17",
            "A tree with deep roots withstands storms that flatten shallow-rooted ones. Paul prays that we'd be rooted — not in success, relationships, or approval — but in love. When your identity is rooted in Christ, nothing can uproot you.",
            "Plant me deeper in Your love, Lord. When storms come, let my roots hold. Amen.", "Identify one thing besides God you have been rooting your identity in this season."),
        DevotionalDay(7, "Rest Is Holy", "And on the seventh day God ended his work which he had made; and he rested on the seventh day from all his work which he had made.", "Genesis 2:2",
            "Rest is not laziness — it is obedience. God Himself rested, modeling that ceasing from work is sacred. In a hustle culture, choosing rest is an act of faith that says: God's provision does not depend on my striving.",
            "Father, give me permission to rest today. Help me trust that You work while I sleep. Amen.", "Block 30 minutes today with no phone, no tasks — just rest and presence with God."),
        DevotionalDay(8, "New Every Morning", "They are new every morning: great is thy faithfulness.", "Lamentations 3:23",
            "Yesterday's failures do not carry into today. Each morning God lays out a fresh supply of mercy — enough for every mistake, every regret, every shortcoming. You cannot exhaust His faithfulness.",
            "Thank You that today is a new start. I receive Your mercy fresh this morning. Amen.", "Before rising, name three mercies from yesterday you are grateful for."),
        DevotionalDay(9, "Courage to Begin", "Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the Lord thy God is with thee whithersoever thou goest.", "Joshua 1:9",
            "God commanded Joshua to be courageous not because the path was easy, but because God promised to be with him. Courage is not the absence of fear — it is stepping forward despite it, anchored in the promise that God goes with you.",
            "Lord, give me courage for the step in front of me today. I trust You to go before me. Amen.", "Take one action today on something you have been afraid to begin."),
        DevotionalDay(10, "The Peace That Passes Understanding", "And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus.", "Philippians 4:7",
            "Human logic says: peace comes when problems are solved. God's peace arrives in the middle of unsolved problems. It is a supernatural guard stationed over your heart and mind — not dependent on circumstances, but on trust.",
            "Guard my heart with Your peace today, Lord. Let me rest in what I cannot understand. Amen.", "Write your biggest worry on paper, then physically set it down and pray over it."),
        DevotionalDay(11, "You Are Not Alone", "Teaching them to observe all things whatsoever I have commanded you: and, lo, I am with you alway, even unto the end of the world. Amen.", "Matthew 28:20",
            "Jesus's last words before ascending were a promise of perpetual presence. Loneliness lies — it says no one is with you. But the risen Christ walks beside you in every ordinary moment of every ordinary day.",
            "Jesus, I believe You are with me right now, in this moment. Help me feel Your nearness. Amen.", "Talk to God out loud today as if He is walking beside you — because He is."),
        DevotionalDay(12, "Healing in His Wings", "But unto you that fear my name shall the Sun of righteousness arise with healing in his wings; and ye shall go forth, and grow up as calves of the stall.", "Malachi 4:2",
            "God is described as the Sun of Righteousness rising with healing in its wings. Wherever you carry wounds — in memory, in body, in spirit — God brings healing that the world cannot explain or replicate.",
            "Healer, I bring my wounds to You today. Touch every broken place with Your restoration. Amen.", "Name one area of your life that needs healing and present it specifically to God in prayer."),
        DevotionalDay(13, "Bold in Prayer", "Let us therefore come boldly unto the throne of grace, that we may obtain mercy, and find grace to help in time of need.", "Hebrews 4:16",
            "You do not approach God as a stranger hoping for a moment of His time. You come as His child, to a throne of grace — and you are welcomed with confidence. Your prayers are never an interruption; they are an invitation answered.",
            "Father, I come boldly today. I believe You hear me and love me. Amen.", "Pray one bold, specific request you have been afraid to ask — and trust His answer."),
        DevotionalDay(14, "Carry Each Other", "Bear ye one another’s burdens, and so fulfil the law of Christ.", "Galatians 6:2",
            "Faith was never meant to be a solo journey. We are designed to share the weight — to lift what others cannot carry alone and allow others to lift ours. Community is not optional; it is the law of Christ fulfilled in love.",
            "Lord, show me who needs me to carry something today, and give me the strength to do it. Amen.", "Reach out to one woman in your life and ask genuinely: 'How are you really doing?'"),
        DevotionalDay(15, "Halfway Celebration", "I can do all things through Christ which strengtheneth me.", "Philippians 4:13",
            "You are halfway through this journey — celebrate that! Paul wrote this verse not from a palace but from prison. His strength was not in circumstances but in Christ. You have made it this far by His strength, not your own willpower.",
            "Thank You, Lord, for carrying me this far. Fill me for the next 15 days. Amen.", "Celebrate this milestone — tell someone what God is doing in your life through this devotional."),
        DevotionalDay(16, "Guard Your Heart", "Keep thy heart with all diligence; for out of it are the issues of life.", "Proverbs 4:23",
            "What enters your heart shapes everything — your decisions, relationships, perspective. Guarding your heart means being intentional about what you feed your mind: the content you consume, the conversations you hold, the thoughts you entertain.",
            "Lord, help me guard what enters my heart today. Let me fill it with what is true and good. Amen.", "Audit your content consumption: does it lead your heart toward God or away?"),
        DevotionalDay(17, "She Laughs Without Fear", "Strength and honour are her clothing; and she shall rejoice in time to come.", "Proverbs 31:25",
            "The Proverbs 31 woman does not fear the future because her security is not in circumstances — it is in God. She laughs not because life is easy but because she knows Who holds tomorrow.",
            "Clothe me in strength and dignity today, Lord. Let me face tomorrow with holy laughter. Amen.", "Write down one thing about the future you have been anxious about and surrender it to God in prayer."),
        DevotionalDay(18, "When You Are Tired", "He giveth power to the faint; and to them that have no might he increaseth strength.", "Isaiah 40:29",
            "God's response to exhaustion is not a lecture to try harder — it is a promise to give strength. You were not designed to run on empty. When your tank is depleted, He refuels. Come to Him in your tiredness today.",
            "Lord, I am tired. Renew my strength. Let me soar on wings like eagles. Amen.", "Take a 20-minute rest today without guilt, trusting God works while you pause."),
        DevotionalDay(19, "You Are Being Made New", "Therefore if any man be in Christ, he is a new creature: old things are passed away; behold, all things are become new.", "2 Corinthians 5:17",
            "Your past does not define your future. In Christ, the old version of you — defined by sin, shame, and failure — has passed away. You are a new creation, still being formed, still becoming all God designed you to be.",
            "Thank You that in You I am new. Help me walk in that newness today and not drag the past with me. Amen.", "Write a letter to your old self, then write one sentence from your new self in Christ."),
        DevotionalDay(20, "His Plans Are Good", "For I know the thoughts that I think toward you, saith the Lord, thoughts of peace, and not of evil, to give you an expected end.", "Jeremiah 29:11",
            "God spoke these words to exiles — people in a painful season far from home. Even there, He declared: I have plans for you. Good plans. Hope-filled plans. Your current chapter does not determine your ending.",
            "Lord, I trust Your plans even when I cannot see them. You hold my future with good intentions. Amen.", "Write: 'The plan God has for me is good' and place it somewhere you will see it daily."),
        DevotionalDay(21, "Light in Darkness", "Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105",
            "God's word does not illuminate the entire road ahead — it gives enough light for the next step. Sometimes all you need is clarity for today, not a full five-year plan. Trust the light you have been given.",
            "Lord, illuminate my next step today. I do not need to see the whole path — just where to walk now. Amen.", "Open your Bible and read one Psalm, asking God to speak one specific word to your day."),
        DevotionalDay(22, "Generous Living", "Give, and it shall be given unto you; good measure, pressed down, and shaken together, and running over, shall men give into your bosom. For with the same measure that ye mete withal it shall be measured to you again.", "Luke 6:38",
            "Generosity is not just about money — it is a posture of the heart. Time, attention, kindness, resources — when given freely, they multiply. The generous woman trusts God as her source and lives with open hands.",
            "Lord, make me generous today in every way — with my time, words, attention, and resources. Amen.", "Find one small act of generosity to perform today — without expecting anything in return."),
        DevotionalDay(23, "Transforming Your Mind", "And be not conformed to this world: but be ye transformed by the renewing of your mind, that ye may prove what is that good, and acceptable, and perfect, will of God.", "Romans 12:2",
            "Transformation is not behavior management — it starts with the mind. The lies culture feeds us — about worth, beauty, success, identity — are countered not by willpower but by daily renewal in truth. What you think becomes how you live.",
            "Renew my mind today, Lord. Expose every thought that does not align with Your truth. Amen.", "Identify one cultural lie you believe and write the Bible's counter-truth next to it."),
        DevotionalDay(24, "Seek Him First", "But seek ye first the kingdom of God, and his righteousness; and all these things shall be added unto you.", "Matthew 6:33",
            "The order matters: seek first. Not second, after everything else is sorted. When God has first place, everything else finds its right place. Anxiety decreases when God increases — not because problems disappear but because perspective shifts.",
            "Lord, You are first today. I bring my whole day to You before I bring it to anything else. Amen.", "Before opening social media or email this morning, spend 5 minutes with God first."),
        DevotionalDay(25, "Nothing Can Separate You", "For I am persuaded, that neither death, nor life, nor angels, nor principalities, nor powers, nor things present, nor things to come, Nor height, nor depth, nor any other creature, shall be able to separate us from the love of God, which is in Christ Jesus our Lord.", "Romans 8:38-39",
            "Paul's list is exhaustive: death, life, angels, demons, present, future, height, depth — nothing. No failure you commit, no season you endure, no distance you travel can separate you from God's love. This is not a feeling; it is a fact.",
            "Nothing can take me from You, Lord. I rest in the security of Your love today. Amen.", "List the three things you fear could disqualify you from God's love, then read Romans 8:38-39 aloud over each."),
        DevotionalDay(26, "Holy Ambition", "And whatsoever ye do, do it heartily, as to the Lord, and not unto men.", "Colossians 3:23",
            "God is not threatened by your ambition — He invites it, redirected toward His glory. The same drive that pursues excellence in your career can pursue excellence in character, in kindness, in service. Work wholeheartedly for an audience of One.",
            "Lord, sanctify my ambition. Let everything I pursue be for Your glory, not my own. Amen.", "Name one area where you have been holding back from God, and offer it to Him fully today."),
        DevotionalDay(27, "Forgiving Yourself", "As far as the east is from the west, so far hath he removed our transgressions from us.", "Psalm 103:12",
            "God has not filed your sins away in a folder He can retrieve later. He has removed them — infinitely, completely. The hardest forgiveness is often forgiving ourselves. But holding onto what God has thrown away is not humility; it is pride.",
            "Lord, I receive Your forgiveness for the things I cannot forgive myself for. Help me let go. Amen.", "Write down something you have not forgiven yourself for, and then burn or tear up the paper as an act of release."),
        DevotionalDay(28, "Women Who Build", "Every wise woman buildeth her house: but the foolish plucketh it down with her hands.", "Proverbs 14:1",
            "Building is intentional. It requires vision, effort, patience, and skill. Wise women build — relationships, families, communities, faith. What you are building right now will outlast you. Build with wisdom, love, and God's blueprint.",
            "Make me a woman who builds, Lord. Give me wisdom for every relationship and responsibility in my care. Amen.", "Name one relationship in your life you want to invest in building stronger this week."),
        DevotionalDay(29, "He Completes What He Starts", "Being confident of this very thing, that he which hath begun a good work in you will perform it until the day of Jesus Christ.", "Philippians 1:6",
            "God does not start projects He abandons. The work He began in you at salvation — forming you into the image of Christ — He will finish. Your growth may feel slow, your progress imperfect, but He is faithful to complete what He started.",
            "Lord, I trust You with my growth. Keep shaping me, even when the process is uncomfortable. Amen.", "Journal: what does the 'completed version' of this season of your faith look like?"),
        DevotionalDay(30, "Go Forth in Strength", "Strength and honour are her clothing; and she shall rejoice in time to come.", "Proverbs 31:25",
            "You have journeyed 30 days. You have shown up, pressed in, and grown. You are not the same woman who began this plan. God has been at work — in the quiet readings, the honest prayers, the challenged habits. Now go. Live the strength you have found.",
            "Thank You, Lord, for 30 days of Your faithfulness. I go forward clothed in Your strength and dignity. Amen.", "Share this devotional plan with one woman who needs it. Pass the gift forward.")
    )
)

val MEN_STRENGTH_PLAN = DevotionalPlan(
    id = "men_strength_30",
    title = "Men of Purpose",
    subtitle = "30-Day Journey",
    emoji = "⚔️",
    colorHex = "#3B82F6",
    forGender = UserGender.MALE,
    days = listOf(
        DevotionalDay(1, "The Man God Uses", "And when he had removed him, he raised up unto them David to be their king; to whom also he gave testimony, and said, I have found David the son of Jesse, a man after mine own heart, which shall fulfil all my will.", "Acts 13:22",
            "God did not choose David because he was the tallest, strongest, or most impressive — He chose a shepherd boy with a sincere heart. The man God uses is not the most capable; he is the most surrendered.",
            "Lord, make me a man after Your own heart. Use me for Your purposes, not my glory. Amen.", "Spend 5 minutes in silence asking God: 'What do You want to do in me this month?'"),
        DevotionalDay(2, "Courageous Leadership", "Watch ye, stand fast in the faith, quit you like men, be strong.", "1 Corinthians 16:13",
            "Paul's command is fourfold: be watchful, stand firm, be courageous, be strong. Biblical courage is not recklessness — it is conviction in action. It leads, protects, and serves even when the cost is high.",
            "Lord, give me the courage to lead well — in my home, my workplace, and my community. Amen.", "Identify one area where you have been passive. Take one courageous step in that area today."),
        DevotionalDay(3, "Integrity in Secret", "The integrity of the upright shall guide them: but the perverseness of transgressors shall destroy them.", "Proverbs 11:3",
            "Integrity is what you do when no one watches. It is the alignment of your private self with your public persona. Men of God are not different people depending on the audience — they are the same in the dark as in the light.",
            "God, make me the same man in secret that I am in public. Build integrity into my character. Amen.", "Audit one private area of your life — does it align with who you say you are?"),
        DevotionalDay(4, "The Weight of Your Words", "Death and life are in the power of the tongue: and they that love it shall eat the fruit thereof.", "Proverbs 18:21",
            "Words have extraordinary power. The words you speak over your family, your colleagues, yourself — they create or destroy, build or tear down. A man who controls his tongue controls his life.",
            "Lord, set a guard over my mouth today. Let every word I speak carry life, not death. Amen.", "Before speaking today in a tense situation, pause and ask: does this word build or tear down?"),
        DevotionalDay(5, "Disciplined and Free", "But I keep under my body, and bring it into subjection: lest that by any means, when I have preached to others, I myself should be a castaway.", "1 Corinthians 9:27",
            "Paul treated his body as a servant of his mission, not a master of it. Discipline is not punishment — it is freedom. The man who cannot say no to his impulses is controlled by them. Discipline creates the capacity for greatness.",
            "Lord, help me discipline my body and mind for Your purposes. What I feed grows; help me feed what matters. Amen.", "Choose one physical or mental discipline to practice this week — and do it today."),
        DevotionalDay(6, "Provider and Protector", "But if any provide not for his own, and specially for those of his own house, he hath denied the faith, and is worse than an infidel.", "1 Timothy 5:8",
            "Provision is more than money — it is presence, prayer, protection, and purpose. A godly man invests in the whole wellbeing of those in his care. He shows up not just financially but spiritually, emotionally, and physically.",
            "Lord, show me how to provide for those in my care in every dimension — not just financially. Amen.", "Have one real, present conversation with someone who depends on you — without your phone."),
        DevotionalDay(7, "The Man Who Serves", "For even the Son of man came not to be ministered unto, but to minister, and to give his life a ransom for many.", "Mark 10:45",
            "The model of greatness in God's kingdom is upside-down from the world's model. The greatest man is not the one with the most power, but the one who serves most faithfully. Jesus — Lord of everything — washed feet.",
            "Lord, humble my heart. Give me the posture of a servant-leader like Jesus. Amen.", "Perform one act of service today that no one will know about and no one will credit you for."),
        DevotionalDay(8, "Fatherhood as Ministry", "And, ye fathers, provoke not your children to wrath: but bring them up in the nurture and admonition of the Lord.", "Ephesians 6:4",
            "Whether biological or spiritual, a godly man fathers. He does not crush spirits — he shapes them. He brings children toward God, not through cold rules, but through lived example. How you live at home is your loudest sermon.",
            "Lord, help me father with gentleness and strength. Let my home be a place where faith is caught, not just taught. Amen.", "If you have children or mentor someone younger, pray specifically for them by name today."),
        DevotionalDay(9, "When You Feel Like Quitting", "And let us not be weary in well doing: for in due season we shall reap, if we faint not.", "Galatians 6:9",
            "The harvest does not come the day you plant. There is a season between sowing and reaping where nothing is visible — where quitting feels rational. But the promised harvest belongs to those who do not give up between the planting and the yield.",
            "Lord, sustain me in the in-between seasons. Help me keep sowing when I cannot see the harvest. Amen.", "Name one area where you are tempted to quit. Write why you are still going."),
        DevotionalDay(10, "Brotherhood", "Iron sharpeneth iron; so a man sharpeneth the countenance of his friend.", "Proverbs 27:17",
            "Men were not designed for isolation. Iron does not sharpen iron by sitting in a drawer — it requires friction, contact, pressure. Godly brotherhood involves the courage to speak truth, the humility to receive it, and the commitment to show up.",
            "Lord, give me and be me the kind of brother who sharpens instead of just comforts. Amen.", "Text one man today and schedule time together — in person, not just online."),
        DevotionalDay(11, "Sexual Purity in a Broken World", "Flee fornication. Every sin that a man doeth is without the body; but he that committeth fornication sinneth against his own body. What? know ye not that your body is the temple of the Holy Ghost which is in you, which ye have of God, and ye are not your own?", "1 Corinthians 6:18-19",
            "Paul's command is to flee — not negotiate, not get as close as possible. The battle for purity is won upstream, in what you choose to look at, the situations you place yourself in, the patterns you allow to form.",
            "Lord, give me the courage to flee and the wisdom to build strong boundaries. Keep my body and mind pure for Your purposes. Amen.", "Identify one boundary you need to set or a pattern to break. Take one concrete step today."),
        DevotionalDay(12, "Financial Stewardship", "He that is faithful in that which is least is faithful also in much: and he that is unjust in the least is unjust also in much.", "Luke 16:10",
            "God entrusted resources to you as a steward, not an owner. How you handle money — giving, saving, spending — is a spiritual act. Faithfulness with small amounts precedes trust with greater ones.",
            "Lord, make me a faithful steward. Help me handle money with wisdom and generosity. Amen.", "Review your spending from last week — does it reflect your values and priorities?"),
        DevotionalDay(13, "Anger Under Authority", "Wherefore, my beloved brethren, let every man be swift to hear, slow to speak, slow to wrath.", "James 1:19",
            "Anger itself is not sin — Jesus overturned tables. But ungoverned anger destroys relationships, families, and testimonies. The man who listens before speaking, who slows before reacting, is a man whose anger serves justice rather than self.",
            "Lord, govern my anger. Help me be slow to it and quick to hear. Use me for justice, not destruction. Amen.", "The next time you feel anger rising today, take three deep breaths and ask: is this righteous or reactive?"),
        DevotionalDay(14, "Mental Health and Faith", "The Lord is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.", "Psalm 34:18",
            "Men are told to be strong and silent. But God is close to the brokenhearted — He does not reward emotional stoicism. Acknowledging struggle is not weakness; it is honesty. And honesty with God opens the door to His healing presence.",
            "Lord, I bring You the parts of me that are struggling. Meet me in this place with Your nearness. Amen.", "Talk to one trusted person today about how you are actually doing — not just 'fine'."),
        DevotionalDay(15, "Halfway — The Long Obedience", "Wherefore seeing we also are compassed about with so great a cloud of witnesses, let us lay aside every weight, and the sin which doth so easily beset us, and let us run with patience the race that is set before us.", "Hebrews 12:1",
            "Fifteen days in. Faith is not a sprint — it is a marathon run with perseverance. The race is marked out for you specifically — it is not someone else's race. You are right where you need to be.",
            "Lord, thank You for the grace to run this far. Fill me with what I need for the second half. Amen.", "Tell someone what God has been doing in you through this devotional."),
        DevotionalDay(16, "The Humble Man Rises", "But he giveth more grace. Wherefore he saith, God resisteth the proud, but giveth grace unto the humble.", "James 4:6",
            "Humility is not thinking less of yourself — it is thinking of yourself less. The humble man is not a pushover; he is secure enough in God's approval that he does not need the world's. God actively favors and elevates the humble.",
            "Lord, root out pride from my heart. I want to be a man You can trust with favor. Amen.", "Ask God today: where am I proud in a way that is hindering You?"),
        DevotionalDay(17, "Guard Your Eyes", "I made a covenant with mine eyes; why then should I think upon a maid?", "Job 31:1",
            "Job made a deliberate covenant — a binding agreement — with his own eyes. Visual temptation does not arrive with warning; it must be guarded against proactively. Purity begins with what you allow your eyes to consume.",
            "Lord, help me make and keep a covenant with my eyes. What I see shapes what I want; keep my sight pure. Amen.", "Review the content you have been consuming online this week — make one specific change."),
        DevotionalDay(18, "The Power of Confession", "Confess your faults one to another, and pray one for another, that ye may be healed. The effectual fervent prayer of a righteous man availeth much.", "James 5:16",
            "Sin thrives in silence. When brought into the light — to God and to a trusted brother — it loses its power. Confession is not weakness; it is the most courageous spiritual act a man can perform.",
            "Lord, give me the courage to confess where I need to. I do not want to carry this in secret. Amen.", "If there is something you have been hiding, tell one trusted person today."),
        DevotionalDay(19, "Wisdom Over Knowledge", "If any of you lack wisdom, let him ask of God, that giveth to all men liberally, and upbraideth not; and it shall be given him.", "James 1:5",
            "Knowledge is data; wisdom is knowing what to do with it. The smartest man in the room may still make foolish decisions. Wisdom is a gift from God, available to anyone who asks — and He gives it generously, without lecturing you for not having it.",
            "Lord, I need Your wisdom today. Give me clarity to see clearly and courage to act rightly. Amen.", "Before making a decision today, ask: 'Lord, what is the wise thing to do here?'"),
        DevotionalDay(20, "A Man of Prayer", "Confess your faults one to another, and pray one for another, that ye may be healed. The effectual fervent prayer of a righteous man availeth much.", "James 5:16b",
            "Many men are comfortable with action but uncomfortable with prayer. Yet prayer is the most powerful action available to you. The righteous man's prayer moves heaven. What you do not bring to God, you carry alone — and you were never designed to carry it alone.",
            "Lord, make me a man of prayer — persistent, believing, and surrendered. Amen.", "Set three prayer alarms today — morning, midday, and night. Pray at each one, however briefly."),
        DevotionalDay(21, "Excellence Without Pride", "And whatsoever ye do, do it heartily, as to the Lord, and not unto men.", "Colossians 3:23",
            "Excellence honors God; pride worships self. The difference is not in the quality of work but in the motivation. Working with all your heart for the Lord means excellence is an act of worship, not ego.",
            "Lord, let my work be done for You. Free it from pride and fill it with purpose. Amen.", "Do one task today with full focus and excellence — as if God Himself will review it."),
        DevotionalDay(22, "Healing Your Father Wound", "And will be a Father unto you, and ye shall be my sons and daughters, saith the Lord Almighty.", "2 Corinthians 6:18",
            "Many men carry wounds from earthly fathers — absent, harsh, or simply human. God's fatherhood is the template: perfectly present, fully committed, never disappointed by your imperfection. He parents you with power and patience.",
            "Father, heal the places in me wounded by imperfect earthly fathers. Teach me to be fathered by You. Amen.", "Write a letter to God as Father — tell Him what you needed from your dad that you did not receive."),
        DevotionalDay(23, "The Legacy You Are Building", "A good man leaveth an inheritance to his children’s children: and the wealth of the sinner is laid up for the just.", "Proverbs 13:22",
            "Legacy is not built in one dramatic moment — it is assembled in thousands of ordinary days. How you treat your family tonight, what you say to your colleague tomorrow, how you respond under pressure on Tuesday — this is the material of legacy.",
            "Lord, help me build something worth leaving. Let my life matter beyond my lifetime. Amen.", "Write one sentence: 'The legacy I am building is...'"),
        DevotionalDay(24, "Resisting Temptation", "There hath no temptation taken you but such as is common to man: but God is faithful, who will not suffer you to be tempted above that ye are able; but will with the temptation also make a way to escape, that ye may be able to bear it.", "1 Corinthians 10:13",
            "God guarantees two things in every temptation: it will not exceed your capacity with His help, and there is always a way out. You are never trapped. The exit may require courage, but it is always there.",
            "Lord, help me find the way out today. I trust that You will not let temptation overwhelm me. Amen.", "Identify your most recurring temptation and plan your escape route before it comes."),
        DevotionalDay(25, "The Man Who Listens", "My sheep hear my voice, and I know them, and they follow me.", "John 10:27",
            "Jesus describes His relationship with His followers as one of listening and recognition. The man who leads well is first a man who listens — to God in prayer, to the Spirit through scripture, to the people he has been given to serve.",
            "Lord, give me ears that hear Your voice clearly today. Speak — I am listening. Amen.", "Spend 10 minutes in silence today, specifically listening rather than talking to God."),
        DevotionalDay(26, "Accountability", "Without counsel purposes are disappointed: but in the multitude of counsellors they are established.", "Proverbs 15:22",
            "Solo decision-making is a vulnerability, not a strength. Wise men surround themselves with counsel — not yes-men, but truth-tellers who will speak honestly because they care deeply. Accountability is not shame; it is scaffolding.",
            "Lord, give me the humility to seek counsel and the courage to hear hard truth from people who love me. Amen.", "Ask one trusted person: 'Is there a blind spot in my life I should know about?'"),
        DevotionalDay(27, "When You Have Failed", "For a just man falleth seven times, and riseth up again: but the wicked shall fall into mischief.", "Proverbs 24:16",
            "The mark of a righteous man is not that he never falls — it is that he always rises. Failure is not the end of your story; giving up is. God's grace is not shocked by your falls. It is positioned to help you rise every time.",
            "Lord, I have fallen. I receive Your grace and I am rising again today. Amen.", "Name one failure you have been defined by and declare: 'This is not the end of my story.'"),
        DevotionalDay(28, "Mentoring the Next Generation", "And the things that thou hast heard of me among many witnesses, the same commit thou to faithful men, who shall be able to teach others also.", "2 Timothy 2:2",
            "Paul's model is generational: truth passed from teacher to student to the next generation. Every older man is called to invest in someone younger. The wisdom you have gathered through difficulty is not for hoarding — it is for giving away.",
            "Lord, show me who I am supposed to be investing in. Help me give away what You have given me. Amen.", "Identify one younger man you could intentionally mentor or encourage this month."),
        DevotionalDay(29, "Rest as Strength", "He maketh me to lie down in green pastures: he leadeth me beside the still waters. He restoreth my soul: he leadeth me in the paths of righteousness for his name’s sake.", "Psalm 23:2-3",
            "Even the Good Shepherd creates rest for His sheep. Soul rest is not retreat — it is renewal. The man who never rests becomes a man who eventually breaks. Rest is not a reward for completed work; it is a requirement for sustained effectiveness.",
            "Shepherd, lead me to rest today. Refresh the parts of my soul that are worn thin. Amen.", "Take one full hour of complete rest today — no productivity, no screens — and do not feel guilty about it."),
        DevotionalDay(30, "Go and Do Likewise", "And he said, He that shewed mercy on him. Then said Jesus unto him, Go, and do thou likewise.", "Luke 10:37",
            "Jesus ends the parable of the Good Samaritan not with applause but with a command: go and do likewise. Thirty days of formation lead to one purpose — to go into your world as a changed man, living what you have received.",
            "Lord, I go from this month changed. Use what You have built in me for the people around me. Amen.", "Share one thing God taught you this month with someone who needs to hear it.")
    )
)

val FOUNDATIONS_PLAN = DevotionalPlan(
    id = "faith_foundations_21",
    title = "Faith Foundations",
    subtitle = "21-Day Journey",
    emoji = "🕊️",
    colorHex = "#8B5CF6",
    forGender = null,
    days = listOf(
        DevotionalDay(1, "Who Is God?", "In the beginning God created the heaven and the earth.", "Genesis 1:1",
            "Every story has a beginning. The beginning of everything is God. He is not an idea or a force — He is a Person who creates, communicates, and cares. Starting here means starting right.",
            "God, I want to know You — not just know about You. Reveal Yourself to me this month. Amen.", "Write one word that describes how you currently see God."),
        DevotionalDay(2, "Who Are You?", "So God created man in his own image, in the image of God created he him; male and female created he them.", "Genesis 1:27",
            "You are not an accident. You were made in the image of God — which means creativity, reason, relationship, and moral conscience were placed in you on purpose. Your value is intrinsic, not earned.",
            "Creator, help me see myself as You see me — made in Your image, loved, and valuable. Amen.", "Look in a mirror and say: 'I am made in the image of God.'"),
        DevotionalDay(3, "The Problem with the World", "For all have sinned, and come short of the glory of God.", "Romans 3:23",
            "Something is wrong with the world — and with us. Scripture calls it sin: the universal human tendency to live independently of God. It is not just bad behavior; it is a broken relationship.",
            "Lord, I acknowledge my need. I cannot fix myself. I need You. Amen.", "Be honest with God about one area where you fall short — without self-condemnation, just honesty."),
        DevotionalDay(4, "The Solution", "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.", "John 3:16",
            "God's response to human brokenness was not distance — it was sacrifice. He gave His most precious thing so that the broken relationship could be restored. The gospel is not about becoming good enough; it is about being loved enough.",
            "Thank You, God, for giving what I could never earn. I receive Your love today. Amen.", "Tell one person today what John 3:16 means to you personally."),
        DevotionalDay(5, "New Life", "The thief cometh not, but for to steal, and to kill, and to destroy: I am come that they might have life, and that they might have it more abundantly.", "John 10:10",
            "Jesus did not come just to give you a ticket to heaven — He came to give you abundant life now. This life is not perfect circumstances but deep meaning, real joy, and genuine peace in any circumstances.",
            "Jesus, I want the full life You offer. Lead me into it, one day at a time. Amen.", "Write: what would 'life to the full' look like for you this year?"),
        DevotionalDay(6, "Prayer — Talking to God", "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.", "Philippians 4:6",
            "Prayer is simply honest conversation with God. There is no required formula — just come as you are, say what is true, ask what you need, and thank Him for what He has done. He already knows; He wants you to come.",
            "God, teach me to pray — not perfectly, but honestly. Amen.", "Pray out loud for 5 minutes — just talk to God like you're talking to a trusted friend."),
        DevotionalDay(7, "Scripture — God's Voice to You", "Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105",
            "The Bible is not a rulebook — it is God's self-revelation. Through its pages He speaks, corrects, comforts, and guides. Daily time in scripture is not religious duty; it is hearing from the Person who loves you most.",
            "Lord, speak to me through Your word. Give me ears to hear what You are saying. Amen.", "Read one complete chapter of the Bible today — just read, without analyzing."),
        DevotionalDay(8, "Community — Faith Together", "Not forsaking the assembling of ourselves together, as the manner of some is; but exhorting one another: and so much the more, as ye see the day approaching.", "Hebrews 10:25",
            "Faith was never designed to be a solo sport. We are formed by community — by worshipping together, praying for each other, being known and knowing others. Isolation stunts spiritual growth.",
            "Lord, connect me with people who will help me grow. Help me invest in others too. Amen.", "If you're not part of a faith community, research one to visit this week."),
        DevotionalDay(9, "Forgiveness Received", "In whom we have redemption through his blood, the forgiveness of sins, according to the riches of his grace.", "Ephesians 1:7",
            "Every sin — past, present, and future — is covered by what Jesus did. Forgiveness is not something you earn through behavior improvement; it is a gift received through trust. You are fully forgiven before you get it all figured out.",
            "Thank You for forgiveness I could not earn. I receive it fully today. Amen.", "Write down one thing you have been trying to atone for yourself and release it to God."),
        DevotionalDay(10, "Forgiveness Given", "And forgive us our debts, as we forgive our debtors.", "Matthew 6:12",
            "Jesus links receiving and giving forgiveness. Unforgiveness does not hurt the person who wronged you — it poisons you. Extending forgiveness is not excusing wrong; it is refusing to let someone else's sin define and destroy your peace.",
            "Lord, give me the grace to forgive those who have wronged me. Release me from bitterness. Amen.", "Name one person you need to forgive. Begin the process today, even if it takes time."),
        DevotionalDay(11, "The Holy Spirit", "And I will pray the Father, and he shall give you another Comforter, that he may abide with you for ever.", "John 14:16",
            "Jesus did not leave His followers alone — He sent the Holy Spirit: a constant Counselor, Guide, and Comforter who lives within believers. You are never navigating life without divine help inside you.",
            "Holy Spirit, make Your presence real to me today. Lead, guide, and comfort me. Amen.", "Ask: 'Holy Spirit, what do You want me to know today?' — then listen in silence for 5 minutes."),
        DevotionalDay(12, "Worship Is a Lifestyle", "I beseech you therefore, brethren, by the mercies of God, that ye present your bodies a living sacrifice, holy, acceptable unto God, which is your reasonable service.", "Romans 12:1",
            "Worship is not just what happens in church on Sunday — it is what happens in your Monday through Saturday. How you treat people, spend money, use time — all of it is worship when offered to God.",
            "Lord, let my whole life be an act of worship. Everything I do, I offer to You. Amen.", "Identify one ordinary task today and do it consciously as an act of worship to God."),
        DevotionalDay(13, "Dealing with Doubt", "And straightway the father of the child cried out, and said with tears, Lord, I believe; help thou mine unbelief.", "Mark 9:24",
            "The father who spoke these words had real faith and real doubt — simultaneously. Jesus did not rebuke him for the doubt; He responded to the faith. Honest doubt brought to God is different from faithless rejection. God is not afraid of your questions.",
            "Lord, I believe. Help me where I struggle to believe. I bring my doubt to You honestly. Amen.", "Write your biggest doubt about God and place it at the beginning of a prayer — not as a wall, but a door."),
        DevotionalDay(14, "Trusting God's Timing", "He hath made every thing beautiful in his time: also he hath set the world in their heart, so that no man can find out the work that God maketh from the beginning to the end.", "Ecclesiastes 3:11",
            "Beauty in its time — not before, not after. God's timing looks like slowness from our perspective and perfect precision from His. The unanswered prayer, the delayed promise, the circuitous path — He is making something beautiful.",
            "Lord, I trust Your timing. Help me wait well, without losing faith. Amen.", "Name one thing you have been impatiently waiting on. Write a prayer of surrender over that specific thing."),
        DevotionalDay(15, "God's Love Is Unconditional", "But God commendeth his love toward us, in that, while we were yet sinners, Christ died for us.", "Romans 5:8",
            "While. We were still. Sinners. God's love was not activated by your improvement — it was demonstrated at your worst. This is the foundation of everything: you are loved not because you have become lovable but because God is love.",
            "Lord, let the depth of Your unconditional love sink into the deepest part of me today. Amen.", "Sit with this truth for 5 minutes: 'I am loved at my worst, not just my best.'"),
        DevotionalDay(16, "Bearing Fruit", "I am the vine, ye are the branches: He that abideth in me, and I in him, the same bringeth forth much fruit: for without me ye can do nothing.", "John 15:5",
            "Fruit grows from connection, not effort. The branch does not strain to produce fruit — it stays connected to the vine and fruit is the natural result. Christian growth is not performance; it is abiding.",
            "Lord, help me stay connected to You. Let fruit come naturally from that connection. Amen.", "Name one area of spiritual fruit (love, patience, kindness) you want to see grow — and ask God for it specifically."),
        DevotionalDay(17, "Spiritual Disciplines", "But refuse profane and old wives’ fables, and exercise thyself rather unto godliness.", "1 Timothy 4:7",
            "Godliness does not arrive fully formed — it is trained. Prayer, fasting, scripture, generosity, silence — these are not ways to earn God's favor; they are exercises that build spiritual capacity. Athletes train; so do followers of Jesus.",
            "Lord, help me build consistent spiritual habits that form me more into Your likeness. Amen.", "Choose one spiritual discipline to practice daily for the rest of this devotional plan."),
        DevotionalDay(18, "Sharing Your Faith", "But sanctify the Lord God in your hearts: and be ready always to give an answer to every man that asketh you a reason of the hope that is in you with meekness and fear.", "1 Peter 3:15",
            "You do not need a theology degree to share your faith — you need a story. Your experience of God is unique and irreplaceable. When asked about hope, tell the truth: this is what happened to me.",
            "Lord, give me courage to talk about You naturally. Help my life be a question that leads people to ask. Amen.", "Write your 3-sentence faith story: before Christ, how you met Him, and what changed."),
        DevotionalDay(19, "Generosity", "Every man according as he purposeth in his heart, so let him give; not grudgingly, or of necessity: for God loveth a cheerful giver.", "2 Corinthians 9:7",
            "Generosity flows from a heart that trusts God as the ultimate provider. When you believe God is your source, holding tightly loses its grip. Cheerful giving is a sign of deep trust.",
            "Lord, make me a generous person — with money, time, attention, and kindness. Amen.", "Give something away today — money, time, or resources — with a cheerful heart."),
        DevotionalDay(20, "Perseverance", "Blessed is the man that endureth temptation: for when he is tried, he shall receive the crown of life, which the Lord hath promised to them that love him.", "James 1:12",
            "The blessing is not for the one who avoids trial — it is for the one who perseveres through it. Endurance is not grim survival; it is faith-sustained forward movement. The trial is not the end of the story.",
            "Lord, sustain me in every trial. I trust that You are building something in the difficulty. Amen.", "Write about a past trial you survived — what did God build in you through it?"),
        DevotionalDay(21, "Now What?", "Go ye therefore, and teach all nations, baptizing them in the name of the Father, and of the Son, and of the Holy Ghost.", "Matthew 28:19",
            "Twenty-one days of foundations. The Great Commission is Jesus' parting words: now go. Take what you have received — forgiveness, faith, the Spirit, community — and share it with the world around you. The journey is just beginning.",
            "Lord, thank You for these 21 days. Send me into my world with what I have received. Use me for Your purposes. Amen.", "Decide on three next steps in your faith journey and write them down.")
    )
)

val ALL_PLANS = listOf(WOMEN_STRENGTH_PLAN, MEN_STRENGTH_PLAN, FOUNDATIONS_PLAN)

/** The plans for this person: their own (women's or men's) and the ones for everyone. Before a gender is set, all of them. */
fun plansFor(gender: UserGender): List<DevotionalPlan> =
    ALL_PLANS.filter { it.forGender == null || gender == UserGender.UNSET || it.forGender == gender }

/** Pure: the plan being read, or (none chosen yet) the first plan for this person, as the Devotional screen shows it. */
fun activeDevotionalPlan(planId: String?, gender: UserGender): DevotionalPlan = ALL_PLANS.find { it.id == planId } ?: plansFor(gender).first()

/** Pure: the plan's last day is done ([devotionalDay] is the next day to read). Nothing more to complete until another plan is chosen. */
fun devotionalPlanFinished(devotionalDay: Int, planDays: Int): Boolean = devotionalDay > planDays

// ─────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────

@Composable
fun DevotionalScreen(viewModel: AppViewModel, state: AppState, onBack: (() -> Unit)? = null) {
    val activePlan = activeDevotionalPlan(state.activeDevotionalPlanId, state.user.gender)
    // Every day of the plan is read: it stays finished (no "Complete Day 30" and its points again every day).
    val finished = devotionalPlanFinished(state.devotionalDay, activePlan.days.size)
    // After today's day is done, keep showing it (the next one opens tomorrow) instead of jumping ahead.
    val currentDay = (if (state.devotionalReadToday) state.devotionalDay - 1 else state.devotionalDay).coerceIn(1, activePlan.days.size)
    val dayContent = activePlan.days.getOrNull(currentDay - 1)
    // Scripture, prayer and completing the day are always free. The reflection and challenge are free for the first
    // days, then come with the Faith plan.
    val fullDay = state.user.fullDevotional(currentDay)
    var showPlanSelector by remember { mutableStateOf(false) }

    if (showPlanSelector) {
        PlanSelectorSheet(
            plans = plansFor(state.user.gender),
            currentPlanId = state.activeDevotionalPlanId,
            gender = state.user.gender,
            onSelect = { planId ->
                viewModel.selectDevotionalPlan(planId)
                showPlanSelector = false
            },
            onDismiss = { showPlanSelector = false },
            canStart = state.user.canUse(com.holysteps.app.data.Feature.DEVOTIONAL_PLANS)
        )
        return
    }

    // Reading the day to the bottom (after half a minute with it) completes it: no button needed, though it stays.
    val devoList = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(currentDay, state.devotionalReadToday) {
        if (state.devotionalReadToday || finished) return@LaunchedEffect
        val opened = System.currentTimeMillis()
        androidx.compose.runtime.snapshotFlow {
            val info = devoList.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: -1) >= info.totalItemsCount - 1
        }.first { it }
        val left = 30_000L - (System.currentTimeMillis() - opened)
        if (left > 0) kotlinx.coroutines.delay(left)
        viewModel.completeDevotionalDay(activePlan.days.size)
    }

    LazyColumn(
        state = devoList,
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (onBack != null) 4.dp else 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)
            ) {
                onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("DEVOTIONALS & PRAYER", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Quiet Strength in Busy Seasons", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
                        HarmonyItalicAccent(
                            text = "Day $currentDay of ${activePlan.days.size}",
                            fontSize = 17,
                            textAlign = TextAlign.Start
                        )
                    }
                    TextButton(onClick = { showPlanSelector = true }) {
                        Text("Other devotionals", color = HarmonyAccent, fontSize = 12.sp)
                        Icon(Icons.Default.KeyboardArrowRight, null, tint = HarmonyAccent, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Progress bar
                LinearProgressIndicator(
                    progress = currentDay.toFloat() / activePlan.days.size,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).height(6.dp),
                    color = HarmonyGoldButton,
                    trackColor = NeutralOverlay(0.1f)
                )
            }
        }

        if (dayContent != null) {
            // Scripture card
            item {
                Spacer(Modifier.height(8.dp))
                GlassCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth(),
                    glow = HarmonyRingFaith,
                    warm = true
                ) {
                    Text(dayContent.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "\"${dayContent.scripture}\"",
                        color = HarmonyAccent,
                        fontSize = 16.sp,
                        lineHeight = 26.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("— ${dayContent.reference}", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    com.holysteps.app.ui.ShareQuoteLink(dayContent.scripture, dayContent.reference, asCard = true)
                }
            }

            // Devotional body
            item {
                Spacer(Modifier.height(16.dp))
                DevotionalSection(icon = "📝", title = if (fullDay) "Today's Reflection" else "👑 Today's Reflection") {
                    if (fullDay) {
                        Text(dayContent.body, color = TextPrimary.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 26.sp)
                        com.holysteps.app.ui.ShareQuoteLink(dayContent.body, dayContent.title)
                    } else {
                        Text("Your first $DEVOTIONAL_FREE_DAYS days came with the full reflection and challenge. Today's Scripture and prayer are still yours, and the Faith plan opens the rest of every day.",
                            color = TextMuted, fontSize = 14.sp, lineHeight = 22.sp)
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { viewModel.showPaywall(PaywallReason.PREMIUM_DEVOTIONAL) }) {
                            Text("See plans", color = PurpleText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }

            // Prayer
            item {
                Spacer(Modifier.height(12.dp))
                DevotionalSection(icon = "🙏", title = "Prayer") {
                    Text(dayContent.prayer, color = PurpleText.copy(alpha = 0.9f), fontSize = 14.sp,
                        lineHeight = 24.sp, fontStyle = FontStyle.Italic)
                }
            }

            // Challenge
            if (fullDay) item {
                Spacer(Modifier.height(12.dp))
                DevotionalSection(icon = "⚡", title = "Today's Challenge") {
                    Text(dayContent.challenge, color = GoldPrimary.readable(), fontSize = 14.sp, lineHeight = 24.sp)
                }
            }

            // Complete button
            item {
                Spacer(Modifier.height(24.dp))
                Box(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                    if (state.devotionalReadToday || finished) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GreenPrimary.copy(alpha = 0.15f))
                                .border(1.dp, GreenPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Check, null, tint = GreenPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (finished) "🎉 Plan complete!" else "Day $currentDay done · the next one opens tomorrow", color = GreenPrimary.readable(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        // Completed by mistake: the day and its points come back off.
                        if (state.devotionalReadToday) TextButton(onClick = { viewModel.undoDevotionalDay() }, modifier = Modifier.align(Alignment.BottomEnd).padding(top = 52.dp)) {
                            Text("Undo", color = TextMuted, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.completeDevotionalDay(activePlan.days.size) },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                        ) {
                            Text("Complete Day $currentDay", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevotionalSection(icon: String, title: String, content: @Composable () -> Unit) {
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text(title, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun PlanSelectorSheet(
    plans: List<DevotionalPlan>,
    currentPlanId: String,
    gender: UserGender,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    /** False without the Faith plan: other plans show grayed out (the one being read can always be finished). */
    canStart: Boolean = true
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(SolidSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clickable(enabled = false) {}
                .padding(24.dp)
        ) {
            Text("Choose a devotional", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Each is a daily reading series. Switching starts the new one at Day 1.", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            plans.forEach { plan ->
                val isSelected = plan.id == currentPlanId
                val matchesGender = plan.forGender == null || plan.forGender == gender
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) PurplePrimary.copy(alpha = 0.2f) else NeutralOverlay(0.03f))
                        .border(1.dp, if (isSelected) PurplePrimary else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                        .then(if (!canStart && !isSelected) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.PREMIUM_DEVOTIONAL) else Modifier.clickable { onSelect(plan.id) })
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(plan.emoji, fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(plan.title, color = if (matchesGender) TextPrimary else TextMuted, fontWeight = FontWeight.SemiBold)
                        Text(plan.subtitle, color = TextMuted, fontSize = 12.sp)
                        if (!canStart && !isSelected) Text(com.holysteps.app.data.Feature.DEVOTIONAL_PLANS.lockLabel(), color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, null, tint = PurplePrimary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", color = TextMuted)
            }
        }
    }
}
