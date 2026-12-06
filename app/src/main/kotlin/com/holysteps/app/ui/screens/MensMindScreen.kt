package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*

// ── Data ─────────────────────────────────────────────────────────────────────

data class MindTalk(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val free: Boolean,
    val script: String
)

val MEN_MIND_TALKS = listOf(
    MindTalk("mtalk_depression", "Depression", "When It Doesn't Look Like Sadness",
        "Depression in men often shows up as anger, numbness or overwork. Here's how to spot it.", true,
        "Let's talk about something a lot of guys miss in themselves. Depression doesn't always look like crying in bed. For a lot of men it looks like being short with everybody. It looks like working sixty hours so you don't have to sit still. It looks like a few more drinks than usual, or zoning out on your phone until two in the morning, or just feeling flat, like the color got turned down on your life.\n\nAnd here's the thing — men are a lot less likely to get help for it. The CDC put out a report using 2024 survey data, and it found that about thirteen percent of men took medication for their mental health in the past year, compared to about twenty-five percent of women. That gap isn't because men hurt less. It's because men wait longer, or never go at all.\n\nSo how do you know if it's more than a rough patch? Doctors look at whether it's been going on most days for two weeks or more. Losing interest in things you used to enjoy. Sleep that's way off. Feeling worthless or guilty. Trouble focusing. Low energy. Irritability counts too, especially for men.\n\nIf you're nodding along right now, that's not weakness. That's information. And depression is one of the most treatable things a doctor sees. Therapy works. Medication works for a lot of people. Exercise helps. Most guys who get treatment feel real relief, often within weeks.\n\nNotice the signs that don't look like sadness — anger, numbness, overworking, drinking more. Those count. Make one call. Your regular doctor is a fine place to start. You can literally say, I think I might be depressed, and they'll take it from there. Tell one person. Not everybody. One. And if it ever gets heavy enough that you think about not being here, call your local emergency number, or reach out to a crisis line where you live. Any time, day or night.\n\nYou don't have to feel this way forever. Getting help is how a lot of strong men got their lives back."),
    MindTalk("mtalk_dark_thoughts", "Depression", "If You've Thought About Not Being Here",
        "What to do when the darkness gets that heavy. Research-backed, no judgment.", true,
        "If you've had thoughts about not wanting to be here, or about ending your life, I want you to know something first: having those thoughts doesn't make you broken, and it doesn't mean you'll act on them. But it does mean you're carrying something heavy, and you don't have to carry it alone.\n\nResearch is very clear that most people who reach that level of pain and get support — real support — feel significantly better. The thought passes. The life continues. And many of them are grateful they're still here.\n\nSo here's what matters right now.\n\nTell someone today. It doesn't have to be a dramatic conversation. A text saying 'I've been in a dark place and I need to talk' is enough to open the door. A friend, a family member, a doctor, a pastor. Anyone.\n\nReach out to a crisis line where you live. Many are free, confidential, and open twenty-four hours a day. You don't have to be in immediate danger to call. You just have to be struggling.\n\nIf you're in immediate danger, call your local emergency number or go to your nearest emergency room.\n\nAnd know this: the part of you that reached for this audio, that part is fighting for you. That's real strength. The world is better with you in it, even when you can't feel that right now. Please reach out today."),
    MindTalk("mtalk_anxiety", "Anxiety", "The Racing Mind",
        "What's actually happening when you can't turn the thoughts off — and what actually helps.", false,
        "You know that feeling where your brain just won't stop? You're trying to sleep and it starts running through everything you said in that meeting three days ago, or what might go wrong next month, or the conversation you haven't had yet. That's anxiety doing what it was designed to do — scan for threats. The problem is it's really bad at telling the difference between a real danger and a hypothetical one.\n\nHere's what the research says. Anxiety affects about nineteen percent of adults in the US every year. It's one of the most common mental health conditions, and it's also one of the most treatable. But less than forty percent of people with anxiety get help. Men especially tend to push through it, work around it, or drink around it.\n\nSo what actually helps? A few things with real evidence behind them.\n\nDiaphragmatic breathing. Breathe in for four counts, hold for four, out for six. The extended exhale activates your parasympathetic nervous system — the calm-down system. It doesn't feel like much in the moment but it works.\n\nScheduled worry time. Set a fifteen minute block each day to write down what you're worried about. Outside that window, when a worry comes up, tell yourself you'll handle it at worry time. This sounds silly but it genuinely reduces how much time you spend anxious.\n\nMovement. Even a twenty minute walk lowers anxiety markers in your blood for hours afterward.\n\nIf it's bigger than these strategies can handle, therapy works extremely well. Cognitive behavioral therapy has decades of evidence. Many people see major improvement in eight to twelve sessions. You don't have to white-knuckle this."),
    MindTalk("mtalk_panic", "Anxiety", "What a Panic Attack Really Is",
        "The body mechanics of panic — and why the fear of the attack is usually worse than the attack.", false,
        "If you've ever had a panic attack, you know it doesn't feel like anxiety. It feels like a heart attack, like you're dying, like something is catastrophically wrong. Your heart races, your chest tightens, you can't breathe right, you feel disconnected from your own body.\n\nHere's what's actually happening. Your nervous system fired an emergency signal — the same one that would kick in if a car was about to hit you. Your body flooded with adrenaline. Your heart rate jumped. Your breathing shifted to bring in more oxygen. Your muscles tensed to run or fight. All of that is working perfectly. The problem is there's no car. The alarm went off for no external reason, and now your body is in full emergency mode with nowhere to point it.\n\nThe single most important thing to know: panic attacks always end. They typically peak in about ten minutes. They feel like they'll last forever or kill you. They won't. Your body literally cannot sustain that level of adrenaline output.\n\nWhat helps in the moment: ground yourself. Name five things you can see, four you can hear, three you can touch, two you can smell, one you can taste. Breathe slowly. The panic is not dangerous.\n\nWhat helps long-term: working with a therapist on exposure and response prevention. This means gradually getting comfortable with the physical sensations of anxiety so they lose their power. It has a very high success rate.\n\nYou're not crazy. You're not dying. Your body ran a fire drill without telling you."),
    MindTalk("mtalk_anger", "Anger", "Under the Anger",
        "Anger is usually a secondary emotion. What's really going on underneath — and how to work with it.", false,
        "Here's something a lot of men don't realize: anger is usually what's sitting on top of something else. Under the anger is almost always hurt, or fear, or shame, or grief. Anger is the emotion men are most allowed to show, so it ends up being the outlet for everything else.\n\nThis isn't a character flaw. It's a learned pattern, and it makes sense. But it means that if you just try to manage the anger without looking at what's underneath, you're treating a symptom without touching the cause.\n\nSo what's under yours? For a lot of men it's one of a few things. Fear — of losing control, of being disrespected, of failing. Hurt — from a relationship, from a loss, from something that felt like rejection. Shame — which is the belief that there's something fundamentally wrong with you. Or grief — over something that's gone, something you wanted that didn't happen.\n\nThe research is pretty clear that anger management techniques — breathing, counting, taking space — are helpful in the moment. But sustained change usually requires getting to the layer underneath. This is what therapy is actually good at.\n\nIn the meantime: when you feel anger rising, ask yourself what's really going on. Is it fear? Is it hurt? Can you name the actual thing? Even just naming it internally shifts something.\n\nAnd if anger is damaging your relationships, your work, or your health — that's information. Reaching out to a therapist isn't giving up. It's doing the harder, braver thing."),
    MindTalk("mtalk_loneliness", "Loneliness", "The Friendship Recession",
        "Men are lonelier than at any point in modern history. Why it happened and what to do about it.", false,
        "There's a masculinity crisis underneath the friendship crisis. Men have fewer close friends than at any point in recent history. A 2021 survey found that fifteen percent of men have no close friends at all — up from three percent in 1990. Twenty-eight percent of men said they had no one they could turn to for personal support.\n\nThis isn't a personal failing. It's a structural one. Men's friendships are built around activities and shared context — work, sports, military service, school. When those structures disappear, so do the friendships. Women's friendships are more built around direct emotional connection, which travels better across life changes.\n\nAnd loneliness isn't just uncomfortable. Research links it to higher rates of heart disease, stroke, depression, and early death. The health effects of chronic loneliness are comparable to smoking fifteen cigarettes a day.\n\nSo what do you do about it? The honest answer is you have to initiate, and it feels awkward, and you do it anyway.\n\nRepeat contact is what turns acquaintances into friends. That means reaching out more than once. It means suggesting something specific, not just saying we should hang out sometime. It means showing up even when you're not sure you want to.\n\nDepth requires vulnerability. That means at some point saying something real instead of just talking about sports or work. Men who have close friendships are men who learned to do this.\n\nAnd if you're in a season where the structure for friendship isn't there, consider building a new one. A regular pickup game. A men's group at church. A class. A team. Something that creates the repeated contact."),
    MindTalk("mtalk_burnout", "Burnout", "Running on Empty at Work",
        "The difference between stress and burnout — and the evidence-based path back.", false,
        "Stress is when you have too much to do and not enough time. Burnout is when you've been there so long that you stop caring about any of it. Burnout is exhaustion, cynicism, and a feeling that nothing you do matters. It's a different thing from stress, and it needs a different response.\n\nThe World Health Organization added burnout to the International Classification of Diseases in 2019. It has three dimensions: emotional exhaustion, depersonalization — that's the cynicism, treating people as objects, stopping caring — and reduced sense of accomplishment.\n\nWhat causes it? Consistently too much work with too little control. Not enough recognition. Unfair treatment. Values mismatch — being asked to do things that conflict with what you believe in. And isolation, feeling like you're carrying it alone.\n\nWhat actually helps?\n\nFirst, rest. Real rest, not just switching from one screen to another. Sleep. Time in nature. Physical activity. These are not luxuries — they are what allows the nervous system to repair.\n\nSecond, some form of control over your work. Even small amounts of autonomy significantly reduce burnout. If you can negotiate any flexibility in how or when you work, do it.\n\nThird, talking to someone. A therapist, a trusted mentor, a doctor. Burnout can slide into depression and it's worth getting ahead of that.\n\nIf you're in a job where burnout is structural — where the culture, the demands, the leadership make recovery impossible — that's information too. Sometimes the right answer is to change the environment, not just your response to it."),
    MindTalk("mtalk_job_loss", "Burnout", "After the Layoff",
        "Job loss hits men's identity harder than most expect. What the research shows about recovering well.", false,
        "For a lot of men, the job isn't just the income — it's the identity. When it goes, something deeper goes with it. Research on men who experience job loss consistently shows higher rates of depression, anxiety, and substance use, and the effects can persist long after a new job is found.\n\nThis makes sense. Work provides structure, purpose, social connection, and identity. Losing it suddenly strips all of that away at once. What you're feeling isn't weakness — it's a reasonable response to a genuinely destabilizing event.\n\nA few things that research says help.\n\nMaintain structure. The urge to sleep in and avoid the world is strong. It makes things worse. Wake at a consistent time. Have a schedule. Treat the job search like a job — with start and end times.\n\nKeep moving. Physical activity during job loss is one of the strongest predictors of maintaining mental health. It doesn't have to be much. Walk daily.\n\nStay connected. Isolation is the enemy. Tell people what's happening. Let them help. This is not a personal failure to be hidden.\n\nWatch the alcohol. Stress drinking during job loss is common and it makes everything harder — the sleep, the focus, the interviews, the mood.\n\nAnd allow yourself to grieve. If you were there a long time, if you were good at it, if it mattered to you — you're allowed to feel the loss of that before you pivot to what's next."),
    MindTalk("mtalk_grief", "Grief", "Grieving Like a Man",
        "Men process grief differently — and the differences get them into trouble. What actually helps.", false,
        "Men grieve differently than women, on average. They tend toward what researchers call instrumental grieving — taking action, staying busy, being the strong one. This can look like coping on the outside while something hardens on the inside.\n\nThe problem isn't how men grieve — it's what happens when the grief never actually gets processed. Unresolved grief shows up as anger, numbness, substance use, disconnection from relationships, and eventually physical health problems.\n\nThere's no right timeline for grief. The old idea that you go through stages and come out the other side is not what the research supports. Grief is more like waves — it comes and goes, it changes shape over time, and certain things will always bring it back. That's not a sign you're doing it wrong.\n\nWhat helps?\n\nLetting yourself actually feel it, even briefly. Some men find it easier to allow grief in a car alone, or at the gym, or on a run — somewhere with physical movement and privacy. That's fine. The goal isn't to perform grief. It's to not permanently seal it off.\n\nTalking to someone. Not necessarily about grief directly. Just not being alone. The research on men and grief consistently shows that social connection matters more than formally talking through the loss.\n\nAnd patience with yourself. Grief doesn't have a schedule, and the expectation that you should be over it by now — that's not evidence-based. It's just cultural pressure. You're allowed to still miss them."),
    MindTalk("mtalk_new_dad", "Depression", "New Dads Get It Too",
        "Paternal postpartum depression is real, common, and undertreated. What to know.", false,
        "Most people know about postpartum depression in mothers. What most people don't know is that it affects fathers at significant rates too. Research suggests eight to ten percent of fathers experience depression in the first year after a child is born — and in the first three to six months, that number is higher, up to around twenty-five percent in some studies.\n\nPaternal postpartum depression looks different than maternal. It tends to show up as irritability, anger, withdrawal, working more, risk-taking behaviors, and substance use rather than the sadness and crying that people associate with postpartum depression.\n\nWhat drives it? Sleep deprivation, which is brutal and real. The enormous responsibility shift. Financial pressure. Partner relationship stress. And for some men, their own history of depression or anxiety, which pregnancy and newborn stress can trigger.\n\nThis is not a character flaw. It's a recognized clinical phenomenon with effective treatments.\n\nIf you're in this — if you feel disconnected from your baby, if you're angrier than you've ever been, if you're fantasizing about escape or just feeling flat and numb in a season that's supposed to be joyful — that's information worth acting on.\n\nTell your partner if you can. Tell your doctor. The treatment — therapy, sometimes medication, addressing sleep where possible — works. And getting help makes you a better father and a better partner. That's not weakness. That's the job."),
    MindTalk("mtalk_alcohol", "Recovery", "When the Drink Stops Helping",
        "How alcohol goes from relief to problem — and the evidence on what actually helps people get out.", false,
        "Alcohol is incredibly common as a coping mechanism for men dealing with stress, anxiety, loneliness, and pain. The research is clear on why: it works, in the short term. It lowers anxiety, numbs emotional pain, and lowers inhibition. The problem is the relief is temporary and the costs accumulate.\n\nOver time, the brain adapts to alcohol. You need more to get the same effect. The anxiety it relieves becomes worse between drinks. Sleep, which alcohol initially seems to help, gets worse. Relationships, work, and health begin to suffer.\n\nAbout fifteen million Americans have alcohol use disorder. Men are twice as likely as women to develop it. And the stigma around getting help is higher for men, which means men wait longer — and get sicker — before seeking treatment.\n\nWhat actually works?\n\nIf you want to cut down, the evidence supports setting specific limits in advance and tracking what you actually drink — most people significantly underestimate. Changing your environment to reduce triggers helps. Telling someone you trust what you're trying to do creates accountability.\n\nIf you're wondering whether it's become a problem, the CAGE questionnaire is a quick self-check: Have you ever felt you should Cut down? Has anyone Annoyed you by criticizing your drinking? Have you ever felt Guilty about drinking? Have you ever had a drink first thing in the morning? Two or more yes answers suggest it's worth talking to a doctor.\n\nIf you want to stop, medical support can be important — withdrawal can be serious. Talk to a doctor. A doctor or a counselor can help you find treatment near you."),
    MindTalk("mtalk_betting", "Recovery", "When the Bet Is Betting You",
        "Sports betting and gambling disorder in men — what the research shows about the brain and the way out.", false,
        "Sports betting is legal in most US states now, and it's being marketed aggressively at men. The industry has learned to use the same psychological mechanics as slot machines — variable reward schedules, near-misses, the illusion of skill — and package them as a fan experience.\n\nGambling disorder affects about one to three percent of adults, with men significantly more affected than women. It's characterized by chasing losses, increasing bet sizes to get the same excitement, being unable to stop despite wanting to, lying about gambling, and continuing despite serious consequences.\n\nHere's what's happening in the brain: gambling activates the same dopamine pathways as drugs of abuse. The brain literally responds to a near-miss the same way it responds to a win, which is why the losses feel like they should be wins and why walking away is so hard.\n\nThe good news: gambling disorder responds well to treatment. Cognitive behavioral therapy is very effective. Problem gambling helplines in many places offer confidential support. Gamblers Anonymous has meetings everywhere.\n\nIf you're wondering if it's become a problem: are you thinking about gambling most of the day? Are you hiding it? Have you tried to stop and couldn't? Has it caused financial or relationship damage? Those are signs worth taking seriously.\n\nThis isn't about being weak with money. It's about a brain system being hijacked by something it wasn't designed for."),
    MindTalk("mtalk_sleep", "Anxiety", "Sleep Is Not Optional",
        "What actually happens to the brain and body when you don't sleep — and the evidence on fixing it.", false,
        "Men undervalue sleep at extremely high rates. Working through the night is treated as a badge of honor. Sleep is treated as something you do when everything else is done.\n\nHere's what happens when you do that. After seventeen hours without sleep, your cognitive performance is equivalent to a blood alcohol level of 0.05. After twenty-four hours, it's equivalent to 0.10, which is legally drunk in every state. Your emotional regulation degrades — you're irritable, impulsive, and reactive. Your cortisol spikes. Your immune system weakens. And the metabolic effects accumulate over time in ways that increase risk for diabetes, heart disease, and obesity.\n\nThe research on sleep in men also shows specific effects on testosterone. Men who sleep five hours a night have significantly lower testosterone than those who sleep eight hours. Sleep deprivation is not just a mental performance issue — it's a hormonal one.\n\nWhat actually helps?\n\nConsistency matters more than total hours. Going to bed and waking at the same time — yes, on weekends — stabilizes your circadian rhythm more than anything else.\n\nAlcohol disrupts sleep architecture even when it helps you fall asleep. The sleep you get after drinking is lower quality.\n\nScreen light suppresses melatonin. Dim your environment an hour before bed.\n\nIf you've done all this and still can't sleep, talk to a doctor. Sleep apnea, which is significantly underdiagnosed in men, can be the culprit."),
    MindTalk("mtalk_exercise", "Depression", "Move to Feel Better",
        "The evidence on exercise as treatment for depression and anxiety — it's stronger than most people realize.", false,
        "Exercise for mental health isn't a soft recommendation. The research is as strong as it gets in psychiatry.\n\nA major 2023 meta-analysis in the British Journal of Sports Medicine looked at 97 studies covering 128,000 people. It found that exercise was significantly more effective than antidepressants or therapy alone for depression and anxiety — not slightly more effective, significantly. Walking, running, strength training, yoga, it all worked. The effect sizes were larger than most pharmaceutical interventions.\n\nHere's what's happening. Exercise increases brain-derived neurotrophic factor, which is essentially fertilizer for brain cells — it promotes growth in regions involved in mood and memory that depression shrinks. It lowers cortisol over time. It triggers endorphin and endocannabinoid release. And it creates a sense of agency and accomplishment that depression specifically attacks.\n\nFor depression, the evidence suggests thirty to forty-five minutes of moderate exercise, three times a week, as the minimum effective dose. But even shorter bouts help. Even a twenty minute walk has measurable effects on mood that last for hours.\n\nThe challenge is that depression and anxiety make movement feel impossible. That's part of what makes them so self-reinforcing. The times when you least feel like moving are the times when moving would help most.\n\nStart small. Shoes on, door open, ten minutes. The bar is on the floor to begin with. Raise it once you're moving."),
    MindTalk("mtalk_ptsd", "Grief", "After Something Terrible",
        "PTSD in men — what it looks like, why men avoid getting help, and what the evidence shows works.", false,
        "Post-traumatic stress disorder is significantly underdiagnosed in men. Men experience traumatic events at comparable or higher rates than women — combat, serious accidents, violent crime, childhood abuse — but are far less likely to seek help. And PTSD in men often looks different: more anger, more risk-taking, more substance use, less obvious re-experiencing and avoidance.\n\nWhat's happening in the brain is a memory that didn't get properly filed away as past. The nervous system stays on threat alert. Certain triggers — a sound, a smell, a situation — can pull you back into the original experience as if it's happening now. The brain literally hasn't distinguished between then and now.\n\nThis is not a character flaw or weakness. Some experiences are traumatic enough to do this to any nervous system. The idea that if you're strong enough, it won't affect you, is not supported by evidence. PTSD rates after combat are significant across military branches regardless of individual strength or character.\n\nWhat works? Trauma-focused therapies have very strong evidence: Prolonged Exposure, EMDR, and Cognitive Processing Therapy all have decades of research behind them. These are not about endlessly talking about what happened — they're structured approaches to helping the brain process and file the memory properly.\n\nIf you're a veteran, the VA offers all of these.\n\nFor everyone: the symptoms get worse the longer they go untreated. Getting help sooner means getting your life back sooner."),
    MindTalk("mtalk_breakup", "Grief", "When the Relationship Ends",
        "Men and relationship loss — why it hits hard, why it stays hidden, and what helps.", false,
        "Research consistently shows that men take longer to recover from breakups and divorce than women, and that they're more likely to experience serious mental health consequences — depression, anxiety, elevated health risks — following relationship loss.\n\nThere are a few reasons. Men tend to have smaller emotional support networks, so the relationship carries more of the weight of their social and emotional life. They're less likely to process grief openly, which means it goes unprocessed. And the cultural expectation to move on quickly, to not be visibly affected, keeps them from getting the support they need.\n\nIf you're in this — if someone is gone, if a marriage is ending, if something important is over — it's worth knowing that what you're feeling is proportionate to what was real. The relationship was real. The loss is real. Trying to skip the grief doesn't work.\n\nWhat actually helps?\n\nLet yourself actually feel it, in whatever form is natural for you. For a lot of men, that's physical — running hard, being in the gym, being in nature. That's legitimate.\n\nStay connected. The instinct to disappear is strong and it makes things worse. Even if you don't want to talk about what happened, being around people helps.\n\nDon't rush the next relationship to avoid feeling this one. That approach tends to carry the unresolved grief forward.\n\nAnd give yourself time. The research on romantic grief suggests it takes significantly longer than people expect — often a year or more for a serious relationship. That's not abnormal. That's how it works."),
    MindTalk("mtalk_body_image", "Self-Worth", "Big Enough",
        "Male body image pressure is real and rising — and the evidence on where it leads.", false,
        "Male body image pressure has gotten significantly worse in the past twenty years. Social media, advertising, and the fitness industry have created an increasingly narrow standard — lean, muscular, the specific proportions of someone who works out six days a week and eats to a plan.\n\nSurveys show that more than a third of men report being dissatisfied with their body, and that number is rising. Boys as young as ten report wanting to be more muscular.\n\nThis has real consequences. Research links male body dissatisfaction to depression, anxiety, disordered eating, and anabolic steroid use. Muscle dysmorphia — an obsessive belief that your body is never muscular enough — is increasingly common and not well recognized clinically.\n\nThe social media piece matters. Experimental studies show that exposure to idealized male body images increases body dissatisfaction and negative mood in men — not just in women who've been studied much longer.\n\nThis isn't about telling you that health and fitness don't matter. They do. The issue is when the goal shifts from health to a specific appearance, and when falling short of that appearance becomes a source of shame.\n\nNotice whether your relationship to exercise and food is about how you feel — energy, strength, health — or primarily about how you look. Notice whether you're in a cycle where you're never satisfied. That's worth taking seriously, the same way you'd take a physical symptom seriously."),
    MindTalk("mtalk_therapy", "Recovery", "Your First Therapy Appointment",
        "What actually happens in therapy, what to expect from a first session, and how to find someone.", false,
        "If you've never been to therapy, you probably have a mental picture of it that's wrong. It's not lying on a couch while someone analyzes your childhood. It's not being told what to do. It's not being judged.\n\nHere's what it actually looks like. You meet with someone — in person or by video — for about fifty minutes. The first session is mostly them getting to know you: what brought you in, what's going on, what you've tried, what you want to get out of it. You don't have to say anything you're not ready to say.\n\nThere are different kinds of therapy. Cognitive behavioral therapy focuses on the relationship between thoughts, feelings, and behavior — it's structured and practical. Psychodynamic therapy looks at patterns and their history. Acceptance and Commitment Therapy works on values and flexibility. For specific things like trauma or anxiety, there are specialized approaches with strong evidence.\n\nHow do you find someone? Psychology Today has a therapist finder at psychologytoday.com. If you have insurance, your plan's website will have a list of in-network providers.\n\nIf cost is a barrier, Open Path Collective offers sessions at reduced rates. Community mental health centers are available in most areas.\n\nIt might take a few tries to find the right person. Fit matters. If it doesn't feel right after a few sessions, you can try someone else. That's not failure — that's how you find the right fit."),
    MindTalk("mtalk_provider", "Burnout", "The Weight of Providing",
        "The specific mental health burden of financial pressure and provider identity in men.", false,
        "The pressure to provide is one of the most specific and underexamined stressors in men's lives. Research consistently shows that men's self-worth is more closely tied to financial adequacy than women's — not because men are shallow, but because that's what they've been socialized to believe their worth depends on.\n\nThis means financial stress hits men's identity, not just their bank account. A job loss, a business failure, a period of earning less than a partner — these can trigger a kind of identity crisis that isn't visible from the outside and that men rarely name.\n\nThe specific effects: elevated cortisol, sleep disruption, relationship strain, and significantly higher rates of depression and substance use during periods of financial pressure.\n\nWhat helps?\n\nSeparating what you earn from what you're worth. These are not the same thing, even though the culture has told you they are. Your value as a person, a father, a partner, a friend, is not measured in dollars. This sounds obvious and is very hard to actually believe.\n\nTalking to someone about the financial stress specifically. Financial stress is one of the leading things people don't talk about — there's shame attached to it. That silence makes it heavier.\n\nAnd practical action on the actual financial situation, one step at a time. When you're overwhelmed, pick one thing. The local NFCC at nfcc.org has free financial counseling. Local community services can connect you to assistance where you live.\n\nThe pressure is real. You don't have to carry it completely alone."),
    MindTalk("mtalk_purpose", "Recovery", "Who Am I Now?",
        "Identity crises in men after major life transitions — and how to find ground again.", false,
        "Men often build their identity around what they do: their job, their role as a father, their position in a team or community. When one of those structures disappears — through retirement, a career change, kids leaving home, a health change that takes something away — the question underneath surfaces: who am I without that?\n\nThis isn't a midlife cliché. It's a real psychological phenomenon. Research on major identity transitions in men shows elevated rates of depression, anxiety, and aimlessness, particularly when the previous identity was strongly tied to performance or role.\n\nWhat helps is not rushing to fill the space. The instinct is to immediately find the next thing, the next accomplishment, the next role to identify with. Sometimes that's right. But sometimes what's needed is a period of genuine exploration — asking what you actually value, what you actually enjoy, who you actually want to be when it's not being defined by what's expected of you.\n\nThis is work, and it's uncomfortable. It's also often the kind of work that people look back on as the most meaningful of their life.\n\nPractically: What did you want before the role took over? What activities made time disappear? Who do you admire, and why? These aren't trivial questions. They're pointers toward what matters to you underneath the structure.\n\nAnd if you're in this — if you feel unmoored, if you're not sure who you are right now — that's not a failure. It's the in-between. It passes. And what comes out the other side is often more genuinely yours than what was there before."),
    MindTalk("mtalk_div_first_months", "Divorce", "The First Months After the Split",
        "The specific mental health challenges of the early weeks of separation — and how to get through them.", false,
        "The first months after a separation are often the hardest. The structure of your daily life disappears. Where you sleep, how you eat, what you do in the evenings — all of it changes at once. Research on men after divorce shows this period carries the highest risk for depression, substance use, and social withdrawal.\n\nIf you're in it right now, a few things matter most.\n\nStructure. Create some. It doesn't have to be impressive — a consistent wake time, a few regular activities, something to show up to each day. Structure is what the brain uses to orient itself when everything else is disoriented.\n\nDon't be alone too much. The reflex to isolate is strong. It makes things worse. Reach out even when you don't feel like it. Text someone. Show up somewhere. The connection doesn't have to be about what's happening — it just has to exist.\n\nWatch the alcohol. Stress drinking during early separation is extremely common and extremely unhelpful. It disrupts sleep, amplifies emotional pain, and can spiral.\n\nGet legal and financial advice early. Decisions made in the first weeks can have long-term consequences. Find a lawyer. Find a financial advisor. You don't have to do it alone and you shouldn't try.\n\nAnd give yourself permission to not be okay right now. This is hard. The fact that it's hard is not evidence of weakness. It's evidence that the relationship was real and that something real is ending."),
    MindTalk("mtalk_div_coparent", "Divorce", "Co-Parenting Without the War",
        "What the research shows about co-parenting conflict, kids' outcomes, and what actually helps.", false,
        "Every piece of research on children and divorce comes to the same conclusion: it's not the divorce itself that damages children most. It's the conflict between their parents.\n\nChildren who grow up watching their parents fight, speak badly about each other, use them as messengers or weapons — those children carry the effects for decades. Higher rates of anxiety, depression, relationship problems, and academic difficulties are all linked to high-conflict co-parenting, not to the divorce itself.\n\nSo the most important thing you can do for your kids, even when you're furious at their other parent, is to make the co-parenting relationship function.\n\nWhat this looks like practically: Never speak negatively about the other parent to the kids. Never use the kids to send messages. Keep communication business-like — logistics, health, school. If you can't be in the same room without it escalating, do parallel parenting: minimal direct communication, everything through apps like OurFamilyWizard or coParenter.\n\nIf co-parenting conflict is unmanageable, a co-parenting coordinator or mediator can help set a structure that takes the volatility down.\n\nAnd take care of your own mental health. Research shows that your mental health during this period is one of the strongest predictors of your kids' adjustment. You being okay — not perfect, not happy, but functional and present — matters enormously to them."),
    MindTalk("mtalk_div_kids", "Divorce", "Telling the Kids",
        "What child development research says about how and when to talk to kids about divorce.", false,
        "What you say to your children about the divorce — and how you say it — matters significantly for how they process it. Research on children and parental separation shows clear patterns about what helps and what harms.\n\nWhat helps:\n\nTelling them together if possible. Having both parents present for the conversation communicates that you're both still their parents and that the split is not about them.\n\nAge-appropriate language. Young children need simple, concrete information — 'Mom and Dad are going to live in different houses, and you'll see both of us.' Teenagers can handle more complexity but don't need every adult detail.\n\nRepeating what hasn't changed. 'We both love you. That will never change. This is not your fault.'\n\nAnswering questions over time, not just once. Kids process things in stages. The first conversation is not the only one.\n\nWhat harms:\n\nBlaming the other parent in front of the children. This puts children in an impossible position.\n\nMaking children keep secrets. 'Don't tell Dad that...' creates anxiety and divided loyalty.\n\nSharing adult information — infidelity, financial details, legal conflicts. Children cannot and should not be carrying adult burdens.\n\nExpecting children not to be upset. Sadness, anger, confusion, and acting out are all normal responses. The goal is not no reaction — it's connection and reassurance through the reaction."),
    MindTalk("mtalk_div_money", "Divorce", "Money Stress After Divorce",
        "The financial reality of divorce for men — and evidence-based approaches to stabilizing.", false,
        "Divorce is expensive. For men who were primary earners, the financial impact often includes child support, potential spousal support, legal fees, and the cost of establishing a separate household — all at once. Research on men post-divorce consistently shows financial stress as a major factor in mental health outcomes during this period.\n\nA few things that research and financial counseling support.\n\nGet clear about the actual numbers as early as possible. The tendency to avoid looking at the financial reality clearly, because it's painful, makes decision-making harder. Know what you owe, what you earn, what your obligations will be.\n\nFind a financial advisor who has specific experience with divorce. The decisions made during the settlement — about retirement accounts, the family home, insurance — have long-term consequences that aren't always obvious. A CDFA (Certified Divorce Financial Analyst) specializes in exactly this.\n\nIf child support or alimony calculations feel wrong, don't just accept them. The formulas are specific to your state and your situation, and legal representation matters.\n\nWatch lifestyle inflation on the other side of things. The reflex after financial pressure is to spend when things improve. Building stability — an emergency fund, retirement contributions, a sustainable budget — matters more in this season.\n\nAnd if you're in genuine hardship, local community services can connect you to assistance programs. NFCC at nfcc.org offers free and low-cost financial counseling."),
    MindTalk("mtalk_div_empty_house", "Divorce", "Loneliness and the Empty House",
        "The specific loneliness of an empty home after separation — and what helps men through it.", false,
        "One of the least talked about aspects of divorce for men is the quiet. If you were the one who moved out, or if the kids are with their other parent, there are evenings and weekends that are suddenly completely silent in a way they never were before.\n\nThis hits men particularly hard. Research on loneliness and divorce shows that men's social support networks are more dependent on the family unit than women's. When the family structure disappears, so does much of the connection.\n\nThe silence isn't just uncomfortable — chronic loneliness has measurable health effects. It elevates cortisol and blood pressure, disrupts sleep, and significantly increases depression risk.\n\nSo the practical question is: how do you fill the space in a healthy way?\n\nStructure the time deliberately. Don't just leave evenings open — something specific in that slot is better than a free evening that becomes a scroll into nothing.\n\nUse the time to invest in something. Men post-divorce who report the best long-term outcomes are often the ones who used the transition to do something they'd been putting off — a fitness goal, a skill, a creative project, a service commitment. This isn't denial. It's channeling.\n\nReach out. The texting, the calling, the making plans — do it even when you don't feel like it. Friendship requires initiation, especially at this age.\n\nAnd give yourself permission to find the quiet strange and hard. That's honest. It's also temporary."),
    MindTalk("mtalk_div_dating", "Divorce", "Dating Again",
        "What men should know about re-entering dating after divorce — including what the research says about timing.", false,
        "Research on men who re-enter dating after divorce shows some clear patterns about what helps and what leads to problems.\n\nTiming matters. Men who start dating before they've processed the grief from their marriage tend to carry that grief into new relationships — either avoiding real intimacy, or attaching too quickly and intensely to the first person who shows them warmth. The research suggests giving yourself genuine time, not a fixed number of months, but until you're not dating primarily to escape the pain.\n\nWhat the kids are carrying matters. If you're a father, your children are going through their own processing of the divorce. Research on children's adjustment shows that introducing dating partners too early, or with too much intensity, adds to their stress. Waiting until a relationship is genuinely serious — not the first few months — before introducing someone to your children is what child development research supports.\n\nYour own patterns matter. Most people bring the same patterns from their marriage into new relationships unless they've actually worked on them. Therapy or at minimum genuine reflection on what happened and what you contributed to it matters for not repeating the same dynamics.\n\nAnd some practical things: be honest about where you are in the process. Someone worth being with will appreciate honesty more than a performance of being fine. Take it slowly. The confidence that you're making a healthy choice matters more than the speed of the relationship.")
)

val MEN_MIND_CATEGORIES = listOf("All", "Depression", "Anxiety", "Anger", "Loneliness",
    "Burnout", "Grief", "Self-Worth", "Recovery", "Divorce")

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MensMindScreen(onBack: () -> Unit) {
    val tint = Color(0xFF8B5CF6)
    var selectedCategory by remember { mutableStateOf("All") }
    var activeTalk by remember { mutableStateOf<MindTalk?>(null) }
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf("") }

    // Grace reads these talks (her recordings of the Mind library, through the Sanctuary player); the phone's own
    // text-to-speech is never used.
    DisposableEffect(Unit) {
        onDispose {
            if (playingId.isNotEmpty()) com.holysteps.app.audio.SanctuaryEngine.stop()
            isPlaying = false
            playingId = ""
        }
    }

    fun stopPlaying() {
        if (playingId.isNotEmpty()) com.holysteps.app.audio.SanctuaryEngine.stop()
        isPlaying = false
        playingId = ""
    }

    fun playTalk(talk: MindTalk) {
        val sameTalk = playingId == talk.id && isPlaying
        if (playingId.isNotEmpty()) com.holysteps.app.audio.SanctuaryEngine.stop()
        isPlaying = false
        playingId = ""
        if (sameTalk) return
        // Grace's recording of this talk (Mind library pack "j_<id>"). A talk she hasn't recorded doesn't pretend to play.
        val journey = com.holysteps.app.data.MindLibrary.byId(talk.id)?.journey ?: return
        com.holysteps.app.audio.SanctuaryEngine.play(context, journey, "af_heart", journey.soundscape, 0.08f, 0)
        isPlaying = true
        playingId = talk.id
    }

    val filtered = if (selectedCategory == "All") MEN_MIND_TALKS
    else MEN_MIND_TALKS.filter { it.category == selectedCategory }

    if (activeTalk != null) {
        MindTalkDetailScreen(
            talk = activeTalk!!,
            tint = tint,
            isPlaying = isPlaying && playingId == activeTalk!!.id,
            onPlay = { playTalk(activeTalk!!) },
            onBack = { stopPlaying(); activeTalk = null }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDark),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Header
        item {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.25f), BgDark)))
                    .padding(top = 52.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Column {
                    IconButton(onClick = { stopPlaying(); onBack() }, modifier = Modifier.padding(bottom = 4.dp)) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = tint)
                    }
                    Text("🧠 Men's Mental Health", color = tint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Audio guidance", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${MEN_MIND_TALKS.size} talks · Research-backed · Private · On-device", color = TextMuted, fontSize = 13.sp)
                }
            }
        }

        // Category chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MEN_MIND_CATEGORIES) { cat ->
                    val active = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) tint else Color(0xFF1A1035))
                            .border(1.dp, if (active) tint else Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(cat, color = if (active) Color.White else TextMuted, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }

        // Info banner
        item {
            Box(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.08f))
                    .padding(12.dp)
            ) {
                Text(
                    "🎙️ Read by Grace. Research-backed, no faith content. First 2 talks free.",
                    color = TextSecondary, fontSize = 12.sp
                )
            }
        }

        // Talk cards
        items(filtered) { talk ->
            MindTalkCard(
                talk = talk,
                tint = tint,
                isPlaying = isPlaying && playingId == talk.id,
                onTap = { activeTalk = talk },
                onPlay = { playTalk(talk) }
            )
        }
    }
}

@Composable
private fun MindTalkCard(
    talk: MindTalk,
    tint: Color,
    isPlaying: Boolean,
    onTap: () -> Unit,
    onPlay: () -> Unit
) {
    val locked = !talk.free
    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1035))
            .border(1.dp, if (isPlaying) tint.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .clickable(onClick = onTap)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Play/Lock button
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(if (isPlaying) tint else tint.copy(alpha = 0.15f), CircleShape)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                if (locked) Icon(Icons.Default.Lock, "Locked", tint = tint.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                else Icon(Icons.Default.PlayArrow, if (isPlaying) "Pause" else "Play", tint = if (isPlaying) Color.White else tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(talk.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(3.dp))
                Text(talk.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(talk.category, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MindTalkDetailScreen(
    talk: MindTalk,
    tint: Color,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDark),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.25f), BgDark)))
                    .padding(top = 52.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Column {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = tint) }
                    Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(talk.category, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(talk.title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(talk.subtitle, color = TextSecondary, fontSize = 14.sp)
                }
            }
        }

        item {
            Box(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) Color(0xFF374151) else tint),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPlaying) "⏸ Playing…" else "▶ Listen (Read by Grace)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }

        item {
            Box(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1A1035))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text("📄 Read along", color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Text(talk.script, color = TextPrimary, fontSize = 14.sp, lineHeight = 22.sp)
                }
            }
        }
    }
}
