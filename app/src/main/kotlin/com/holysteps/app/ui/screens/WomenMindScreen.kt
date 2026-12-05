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

data class WomenMindTalk(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val free: Boolean,
    val script: String
)

val WOMEN_MIND_TALKS = listOf(
    WomenMindTalk("wtalk_depression", "Depression", "It's Not Just a Bad Week",
        "Depression in women — what it looks like, why it hides, and the evidence on what actually helps.", true,
        "Let's talk about something that affects one in five women at some point in their lives, and that still gets mistaken for being weak, dramatic, or just sad.\n\nDepression isn't a bad week. It isn't a character flaw or a lack of gratitude or proof that you have nothing to be sad about. It's a clinical condition that changes the brain's chemistry and function, that makes the things you used to care about feel colorless, that exhausts you even when you've slept, that tells you persistent lies about your worth and your future.\n\nWhat makes depression hard to spot in women is that it often looks like it's supposed to look — like functioning. You show up. You take care of people. You smile when you're supposed to. And underneath, you're running on empty in a way that you can't explain to anyone and sometimes can barely name yourself.\n\nHere's what the research says: depression in women is often triggered or worsened by hormonal changes — the week before a period, after giving birth, during perimenopause. It's also closely linked to perfectionism, the pressure to manage everyone else's emotional lives, and the specific kind of exhaustion that comes from constantly putting your own needs last.\n\nWhat actually helps? Therapy works — specifically cognitive behavioral therapy and interpersonal therapy have strong evidence for women. Exercise has research that equals antidepressants for mild to moderate depression. And for many women, medication makes an enormous difference, especially when hormonal factors are involved.\n\nIf you recognize yourself in this — if the weight is real and you've been carrying it alone — please tell someone. Your regular doctor is a fine place to start. You deserve support, not just coping."),
    WomenMindTalk("wtalk_anxiety", "Anxiety", "When Worry Runs Everything",
        "Anxiety in women — the patterns that keep it going and what the research says actually stops it.", true,
        "Women are diagnosed with anxiety disorders at twice the rate of men. That's not because women are weaker — it's because of a combination of hormonal factors, socialization patterns that reward hypervigilance, and the specific pressures of managing multiple roles while also being expected to monitor everyone else's emotional state.\n\nAnxiety has a job: it scans for threats. The problem is that an anxious mind is not very good at distinguishing real threats from imagined ones, present dangers from future ones, or things within your control from things that aren't. So it treats everything as an emergency that requires your immediate attention.\n\nSome patterns that show up specifically in women: the anxiety that presents as productivity — staying so busy that there's no space to feel it. The anxiety that presents as controlling your environment because that's the only thing that feels safe. The anxiety that presents as people-pleasing, because if everyone is okay and nobody is upset, maybe you can breathe.\n\nWhat the research shows works: Cognitive behavioral therapy is highly effective and usually shows significant results in eight to twelve weeks. Specifically for anxiety, the evidence strongly supports gradually facing the situations you've been avoiding — avoidance maintains anxiety, approach reduces it.\n\nPhysical movement matters a lot. Even twenty minutes of moderate exercise reduces anxiety symptoms for hours. Sleep matters. Caffeine significantly worsens anxiety in many people.\n\nAnd one that takes practice: tolerating uncertainty. Anxiety is fundamentally about trying to control an uncontrollable future. The skill of allowing uncertainty to exist without acting on it is learnable, and it changes things.\n\nYou don't have to run on this frequency forever."),
    WomenMindTalk("wtalk_pmdd", "PMS/PMDD", "The Week Before",
        "What PMDD actually is, how it's different from PMS, and the evidence-based treatments that work.", false,
        "If you've experienced symptoms severe enough to disrupt your relationships, your work, or your sense of self in the week or two before your period, and those symptoms resolve within a few days of your period starting, you may be dealing with PMDD — Premenstrual Dysphoric Disorder.\n\nPMDD is not the same as PMS. PMS is uncomfortable. PMDD is significantly disabling. Research suggests it affects between three and eight percent of women in their reproductive years, and it's characterized by mood symptoms — severe depression, anxiety, irritability or rage, feeling out of control — that are closely tied to the luteal phase of the menstrual cycle.\n\nWhat causes it? The leading research suggests that women with PMDD have a heightened sensitivity to the normal hormonal fluctuations of the cycle, particularly to progesterone and its metabolites, which affect the brain's GABA system. It's not that hormone levels are abnormal — it's that the brain responds to them differently.\n\nThis is important because it means: it is not in your head, it is not a character flaw, and it is not something you should be able to control by trying harder.\n\nWhat works? The evidence is actually strong. SSRIs — antidepressants — taken either continuously or only during the luteal phase are effective for a majority of women. The pill, specifically formulations with drospirenone, helps many women by suppressing the hormonal fluctuations. Calcium supplementation at 1200 milligrams per day has evidence. Cognitive behavioral therapy helps with the psychological components.\n\nIf this sounds like you, tracking your symptoms for two to three cycles with a symptom diary — available through the IAPMD at iapmd.org — will help your doctor understand what's happening. This is treatable. You don't have to white-knuckle through it every month."),
    WomenMindTalk("wtalk_postpartum", "Postpartum", "Not the Joy You Expected",
        "Postpartum depression — what it is, why it happens, and what women need to know about getting help.", false,
        "The cultural story about becoming a mother is overwhelmingly positive. And the reality — for one in five women — is a postpartum period that includes significant depression, anxiety, or both.\n\nPostpartum depression is not the baby blues. The baby blues are common, usually peak around day three or four, and resolve on their own within two weeks. Postpartum depression is different — it can start anytime in the first year after birth, it doesn't go away on its own, and it includes persistent sadness, emptiness, numbness, difficulty connecting with your baby, feeling like a terrible mother, anxiety, and sometimes intrusive thoughts.\n\nWhat causes it? A combination of the massive hormonal crash after delivery, sleep deprivation, the identity shift of becoming a parent, and in some women, a vulnerability that was already present. Women with a personal or family history of depression or anxiety are at higher risk. So are women who had a difficult birth, who lack support, or who experienced trauma.\n\nHere's what matters: postpartum depression is not a reflection of how much you love your baby. It's not proof you're a bad mother. It's a medical condition.\n\nAnd it's treatable. Therapy — specifically CBT and interpersonal therapy — has strong evidence for postpartum depression. Antidepressants that are compatible with breastfeeding are available. Getting help sooner leads to better outcomes for both you and your baby.\n\nTell your OB, your midwife, or your primary care doctor what's going on. If you're having thoughts of harming yourself or your baby, call your local emergency number now, or reach out to a crisis line where you live.\n\nYou deserve support, not just survival."),
    WomenMindTalk("wtalk_pregnancy_anxiety", "Postpartum", "Worried All Through Pregnancy",
        "Prenatal anxiety — why it's so common, often missed, and what helps during pregnancy.", false,
        "Everyone talks about postpartum depression, but far less attention goes to the anxiety that can run all through pregnancy itself. Prenatal anxiety is as common as postpartum depression — affecting somewhere between fifteen and twenty percent of pregnant women — and it's significantly undertreated.\n\nWorrying during pregnancy is normalized, even by well-meaning providers. Of course you're worried — something important is happening. But there's a difference between ordinary concern and the kind of anxiety that makes it impossible to sleep, that sends you catastrophizing about every symptom, that leaves you unable to enjoy the pregnancy because your brain is constantly scanning for disaster.\n\nPrenatal anxiety is associated with real outcomes: increased risk of postpartum depression, greater likelihood of sleep disruption, and in some studies, effects on fetal development through the stress hormone pathways. Getting help isn't optional — it matters.\n\nWhat's safe during pregnancy? Cognitive behavioral therapy is the first-line treatment and highly effective. Mindfulness-based approaches have good evidence. Antidepressants and anti-anxiety medications can be used during pregnancy — the decision is about risk-benefit with your provider, but many are considered compatible with pregnancy, especially after the first trimester.\n\nTell your OB or midwife what's going on. Many practices now screen for prenatal anxiety routinely. If yours doesn't, say something: 'I'm having a lot of anxiety and I'd like to talk about treatment options.'\n\nYou're not supposed to endure this silently because you're pregnant. Getting help now is taking care of your baby."),
    WomenMindTalk("wtalk_pregnancy_loss", "Grief", "After a Pregnancy Loss",
        "The grief of miscarriage, stillbirth, and pregnancy loss — what research shows and what women need.", false,
        "Pregnancy loss is one of the most common and least supported forms of grief. Research suggests that up to twenty percent of known pregnancies end in miscarriage. And the cultural response — often silence, minimizing, or the painful phrase 'at least it was early' — leaves many women grieving alone without acknowledgment that the loss was real.\n\nIt was real. The life you were beginning to imagine, the child you were already in relationship with, even if only in hopes and heartbeat — that is a real loss. And grief after pregnancy loss is legitimate regardless of gestational age.\n\nWhat research shows about grief after pregnancy loss: it is frequently complicated by guilt, even when there is nothing a woman could have done differently. It is frequently complicated by the pressure to try again quickly or to 'move on.' And it is frequently minimized by the people around the woman, including sometimes medical providers.\n\nSymptoms that are common and worth taking seriously include persistent sadness or numbness lasting more than a few weeks, significant anxiety about future pregnancies, difficulty functioning at work or in relationships, and intrusive thoughts or avoidance of triggers.\n\nIf this is you: grief doesn't have a timeline. The pressure to be over it by a certain point is cultural, not evidence-based. Connecting with other women who've experienced pregnancy loss — through support groups like those at nationalshare.org or the March of Dimes — can be profoundly helpful in a way that people who haven't experienced it often cannot replicate.\n\nTell your provider if symptoms are significantly affecting your life. And tell the people closest to you what you need — which may be acknowledgment more than advice."),
    WomenMindTalk("wtalk_infertility", "Grief", "The Waiting and the Hoping",
        "The mental health toll of infertility — the grief, the relationship strain, and what the research supports.", false,
        "Infertility treatment is one of the most psychologically demanding experiences a person can go through. Studies consistently show that women undergoing fertility treatment report levels of psychological distress comparable to cancer diagnosis — the uncertainty, the invasiveness, the monthly cycles of hope and loss, the financial pressure, the identity challenge.\n\nAnd yet, the emotional toll of infertility is drastically underacknowledged. The cultural conversation focuses on the medical. The grief, the anger, the shame, the relationship strain, the existential questioning — these are often treated as side effects rather than as the central human experience of what's happening.\n\nWhat the research shows: women struggling with infertility have significantly elevated rates of depression and anxiety. The relationship strain between partners is real and documented. And the grief — for the pregnancy that hasn't come, for the life you imagined, for the ease of a process that for others requires nothing — is legitimate grief.\n\nWhat helps?\n\nPsychological support specifically for infertility has good evidence. Mind-body programs combining cognitive behavioral therapy with relaxation techniques have been shown to both improve emotional outcomes and in some studies, pregnancy rates.\n\nConnection with others who understand. Groups like RESOLVE, the National Infertility Association at resolve.org, offer support groups, resources, and community.\n\nAnd permission to set limits on what you can sustain — the number of cycles, the financial exposure, the emotional cost — without that being failure.\n\nIf you're in this, your feelings are proportionate to the difficulty of what you're doing. Getting support is not weakness. It's taking the experience seriously."),
    WomenMindTalk("wtalk_grief", "Grief", "Living With Loss",
        "Grief that stays — what research shows about long-term loss and how to carry it without being crushed by it.", false,
        "Some losses don't get better in the way people expect. The death of a parent, a child, a partner, a sibling, or a close friend can reshape a life in ways that persist long after the acute grief recedes. And the cultural timeline for grief — the expectation that you'll be significantly healed by six months, that by a year you'll be yourself again — is not what the research shows.\n\nGrief comes in waves. It shifts shape. Certain anniversaries, sensory cues, life events, and transitions bring it back. This is not a sign that something is wrong with your healing. It's the shape of love persisting after loss.\n\nWhat research distinguishes is complicated grief — now called Prolonged Grief Disorder — which is different from ordinary grief in that it significantly interferes with functioning for more than a year after the loss. It includes intense yearning, bitterness or anger about the loss, difficulty accepting the reality of it, feeling that life is meaningless without the person, and difficulty engaging with other relationships or activities. This form of grief responds to a specific therapy called Complicated Grief Treatment, developed by Dr. M. Katherine Shear at Columbia.\n\nFor grief that is not prolonged but is still present and real: connection matters more than time. Women who maintain relationships and talk about their grief, even years later, do better than those who try to move on by suppressing it.\n\nThere is no right way to grieve, and there is no deadline. What you're carrying is real. How you carry it can change."),
    WomenMindTalk("wtalk_perimenopause", "Depression", "Is It Me, or Is It Perimenopause?",
        "The mental health effects of perimenopause — often unrecognized, frequently undertreated.", false,
        "Perimenopause — the transition leading up to menopause, which can begin in the late thirties or forties and last anywhere from a few months to ten years — is one of the most psychologically significant hormonal transitions in a woman's life, and one of the most medically undertreated.\n\nThe symptoms are wide-ranging: irregular periods, hot flashes, sleep disruption, brain fog, fatigue, and significantly, mood changes. Research shows that women in perimenopause have a fourfold increased risk of a first depressive episode compared to premenopausal women. Even women with no previous mental health history can experience significant depression and anxiety during this transition.\n\nAnd yet, many women in perimenopause who seek help for mood symptoms are told this is just part of aging, or given antidepressants alone without addressing the hormonal component, or not recognized as being in perimenopause at all because they're 'too young.'\n\nHere's what helps: for women whose mood symptoms are primarily hormone-driven, hormone therapy — specifically estrogen — is often significantly more effective than antidepressants for depression during the menopause transition. The North American Menopause Society has updated guidelines that are worth discussing with a provider who specializes in menopause care.\n\nFinding a menopause-informed provider matters. The Menopause Society at menopause.org has a directory of certified menopause practitioners.\n\nAnd validating what you're experiencing matters. The fogginess, the emotional instability, the sense that you're not yourself — these are real. They are not inevitable for life. And they are treatable."),
    WomenMindTalk("wtalk_menopause", "Burnout", "Hot Nights, Foggy Days",
        "Sleep disruption, cognitive symptoms, and fatigue in menopause — and what the evidence supports.", false,
        "One of the least-discussed aspects of menopause is what it does to sleep — and by extension, to cognitive function, mood, and quality of life.\n\nVasomotor symptoms — hot flashes and night sweats — affect up to eighty percent of women during the menopause transition. When they happen at night, they fragment sleep. And fragmented sleep, night after night, produces the same effects as any form of chronic sleep deprivation: impaired memory and concentration, lowered mood, irritability, fatigue, and reduced ability to manage stress.\n\nThe brain fog of menopause — the difficulty finding words, the moments of forgetting what you walked into the room for, the sense that your mind isn't as sharp — is in significant part a sleep-deprivation effect, compounded by estrogen's role in cognitive function.\n\nWhat helps?\n\nFor vasomotor symptoms: hormone therapy is the most effective treatment by significant margin. For women who cannot or choose not to use hormones, some non-hormonal options have evidence — specifically fezolinetant (Veozah), and in some studies, certain antidepressants and gabapentin.\n\nFor sleep itself: cognitive behavioral therapy for insomnia (CBT-I) is as effective as sleep medication without the dependency. Sleep restriction therapy, the core of CBT-I, is counterintuitive but highly effective.\n\nFor cognitive symptoms: exercise has the strongest evidence for maintaining cognitive function during the menopause transition. Even moderate aerobic activity three times a week makes a measurable difference.\n\nYou are not losing your mind. This is a transition. It is manageable with the right support."),
    WomenMindTalk("wtalk_mental_load", "Burnout", "The Invisible To-Do List",
        "Mental load and cognitive labor — the research on women's disproportionate burden and how to redistribute it.", false,
        "The mental load is the work of managing a household and family that happens before any task is done. It's knowing that the dentist appointment needs to be scheduled, that the school permission slip comes home Thursday, that the house is running low on a particular thing, that someone's birthday is coming. It's the constant background process of tracking, anticipating, and coordinating — without which the visible tasks never get done.\n\nResearch consistently shows that this cognitive labor falls disproportionately on women, including in partnerships where visible household tasks are more equally divided. A 2019 study found that women do significantly more household planning, anticipating needs, and monitoring — the invisible work — even in households that describe themselves as egalitarian.\n\nThe cost is real: chronic mental load is associated with higher rates of stress, burnout, and depression in women. It is also associated with relationship dissatisfaction, because the person carrying the load often feels unseen and unappreciated for work that is by definition invisible.\n\nWhat helps?\n\nNaming it, specifically. 'I am managing the planning for our family, and that is cognitive work, and I need that to be shared' is different from 'you never help.'\n\nRedistributing entire domains rather than tasks. Giving one person full ownership of a category — school communication, medical appointments, birthday logistics — reduces the coordination overhead that is itself the burden.\n\nAnd in many couples, structured conversations about labor distribution — not in the moment of frustration but as a regular check-in — make a significant difference.\n\nThis is not a small thing. It is a significant equity issue with real mental health consequences."),
    WomenMindTalk("wtalk_caregiving", "Burnout", "Caring for Everyone But You",
        "Women and caregiver burnout — the research on what happens when you give everything and don't refill.", false,
        "Women make up sixty percent of the United States' unpaid caregiving workforce. That includes caring for aging parents, for children with disabilities, for ill or disabled partners or siblings, for anyone in the family who needs more than typical support. This caregiving is largely invisible in economic and cultural accounting, and it comes at significant personal cost.\n\nCaregiver burnout is a recognized clinical phenomenon: exhaustion so deep that the compassion that drove the caregiving begins to erode. It includes emotional and physical depletion, social withdrawal, increasing resentment, health neglect, and in many cases, depression.\n\nThe research on women caregivers specifically shows higher rates of depression, anxiety, and physical health problems — including immune dysfunction and cardiovascular effects from sustained stress — compared to non-caregiving women of the same age.\n\nAnd the cultural script around women's caregiving makes it worse. The expectation that this should come naturally, that good women don't feel resentment, that needing support is weakness — these narratives keep women from asking for help until they're significantly depleted.\n\nSo what helps?\n\nRespite care. Even brief breaks — a few hours a week of someone else providing care — have measurable effects on caregiver wellbeing. Many communities have adult day programs, respite care services, and senior centers that provide this. The Eldercare Locator at eldercare.acl.gov is a starting point.\n\nSupport groups for caregivers. Connecting with people who understand without having to explain everything changes the experience of carrying it.\n\nAnd medical care for yourself. Caregivers' own health is frequently neglected. Your health matters independent of your ability to continue caregiving."),
    WomenMindTalk("wtalk_body_image", "Self-Worth", "The Mirror and the Feed",
        "Body image pressure on women — what the research shows about the specific harm of social media exposure.", false,
        "Body image dissatisfaction affects the majority of women at some point in their lives. And the research on social media and body image has become unambiguous: exposure to idealized body images on Instagram, TikTok, and similar platforms significantly increases body dissatisfaction, particularly in women under thirty-five — but not only in them.\n\nThe mechanism is social comparison — the automatic, often unconscious process of evaluating yourself against the images you see. This process developed for good evolutionary reasons and runs even when you intellectually know that images are filtered, edited, and selected to present the most flattering version. Knowing doesn't stop the comparison.\n\nAnd the comparison is against an impossible standard. The images that dominate aesthetic content on social media represent a tiny sliver of bodies, often further altered by filters and editing, and often belonging to people whose full-time work is achieving and maintaining that appearance.\n\nThe mental health effects: higher rates of depression and anxiety, disordered eating behaviors, lower self-esteem, and in experimental studies, reduced mood after exposure to idealized body content — even brief exposure.\n\nWhat helps? The most evidence-based approach is reducing exposure. Studies show significant improvement in body image with even brief social media breaks. Curating your feed to include body diversity — following accounts that feature a range of bodies rather than a narrow ideal — also shows measurable effects.\n\nAnd distinguishing between your body as it feels versus your body as it looks. How your body performs, what it allows you to do, how it feels to be inside it — these are different from its appearance, and they're a more stable foundation."),
    WomenMindTalk("wtalk_eating", "Self-Worth", "When Food Feels Like a Fight",
        "Disordered eating in women — the spectrum, the signals, and where to get real help.", false,
        "Eating disorders and disordered eating behaviors exist on a spectrum, and they're far more common than the clinical cases that make it into public conversation. The National Eating Disorders Association estimates that twenty million women in the US will experience an eating disorder at some point in their lifetime. Many more will experience patterns that don't meet clinical criteria but still significantly affect their quality of life.\n\nWhat falls on this spectrum: restricting intake in ways that cause physical or psychological harm, binge eating episodes, purging, compensatory behaviors after eating, significant distress around food choices, and obsessive preoccupation with food, body weight, or specific eating rules.\n\nFor women, disordered eating is often invisible because restriction and control around food are culturally rewarded. Diet culture has normalized behaviors that, in a clinical lens, are harmful — skipping meals, labeling foods as 'bad', obsessive tracking, exercising to compensate for food.\n\nThe mental health overlap is significant: disordered eating often co-occurs with anxiety, depression, perfectionism, and trauma. And it carries real physical health consequences.\n\nIf this resonates — if your relationship with food causes significant distress, takes up significant mental space, or involves patterns you feel you can't stop — please reach out.\n\nYour doctor can point you to eating disorder specialists and support groups near you, and many of them meet online.\n\nThis is a real, serious, and treatable condition. The fact that it's common doesn't make it normal."),
    WomenMindTalk("wtalk_people_pleasing", "Self-Worth", "Learning to Say No",
        "People-pleasing and women's mental health — why it develops, what it costs, and how to change the pattern.", false,
        "People-pleasing is frequently mistaken for niceness. What it actually is: an anxiety-driven pattern of prioritizing others' approval and comfort over your own needs, to a degree that causes you harm.\n\nResearch on the development of people-pleasing in women shows clear roots: girls are socialized to be accommodating, agreeable, and emotionally available. Anger and assertiveness in girls and women is often punished — socially, relationally, sometimes literally — in ways that assertiveness in boys and men is not. The lesson many girls learn is that their safety and belonging depend on managing other people's feelings.\n\nThe adult cost: chronic boundary violations, difficulty saying no without spiraling guilt, relationships where your needs consistently come last, exhaustion from managing others' emotions, and in many cases, significant resentment that has nowhere to go because it isn't okay to express it.\n\nThe mental health consequences are real: higher rates of burnout, anxiety, and depression in people with strongly people-pleasing patterns.\n\nWhat helps? Cognitive behavioral therapy directly addresses the beliefs that drive people-pleasing — the belief that saying no will destroy the relationship, that your needs don't matter, that you're responsible for others' feelings. Working with those beliefs in therapy changes the pattern more reliably than trying to force different behavior.\n\nSome practical starting points: pausing before automatically agreeing. Practicing small nos in low-stakes situations. Noticing the difference between helping from genuine generosity and helping from fear. The difference is real and it matters.\n\nYou are allowed to exist without earning it."),
    WomenMindTalk("wtalk_relationship", "Self-Worth", "When the Relationship Hurts",
        "Relationship distress, emotional abuse, and the mental health effects — what women need to know.", false,
        "Not all relationship pain comes from dramatic events. Much of it accumulates quietly: through repeated criticism, contempt, dismissiveness, manipulation, control, or the daily experience of feeling unseen and unsafe with the person you're supposed to feel most safe with.\n\nResearch on the mental health effects of unhealthy relationship dynamics shows significant associations with depression, anxiety, low self-esteem, and complex trauma symptoms — particularly when the pattern is long-standing and the person in the relationship has normalized it over time.\n\nNormalization is part of how controlling or abusive patterns sustain themselves. When behavior escalates gradually, when it's followed by warmth and apology, when you've been told that you're the problem — it becomes difficult to trust your own perception of what's happening.\n\nSome signals worth taking seriously: feeling like you're walking on eggshells. Having your feelings consistently dismissed or turned around on you. Being monitored, restricted, or made to account for your time and choices. Feeling afraid of your partner's moods. Being isolated from people who care about you.\n\nIf this resonates: you're not crazy. What you're experiencing is real.\n\nDomestic violence helplines aren't only for physical violence. They cover emotional and psychological abuse, coercive control, and situations where you're not sure if what's happening is 'bad enough' to count. Many are open twenty-four hours a day, and you can find one where you live.\n\nYou deserve a relationship that is safe."),
    WomenMindTalk("wtalk_safety", "Self-Worth", "Is This Love, or Control?",
        "Understanding coercive control and the differences between love and domination — a guide for women.", false,
        "One of the most difficult aspects of being in a controlling relationship is that control is frequently packaged as love. 'I need to know where you are because I love you.' 'I don't want you seeing those friends because they're bad for you.' 'You shouldn't dress like that if you care about our relationship.' When care and control are mixed together from the beginning, distinguishing between them becomes very hard.\n\nCoercive control — the pattern of behavior that dominates or controls a person's everyday life — is now recognized in the UK and some US states as a form of domestic abuse even in the absence of physical violence. The research on its effects shows significant long-term psychological harm: anxiety, depression, PTSD symptoms, and profound damage to self-trust and autonomy.\n\nSome characteristics of coercive control that look like love: excessive jealousy framed as devotion. Wanting to know everything about you, framed as closeness. Making decisions for you, framed as protection. Criticizing your friends or family, framed as looking out for your best interests. Using affection and withdrawal to manage your behavior.\n\nSome ways to check your own experience: Can you make decisions about your own time, money, friendships, and appearance without fear? Do you feel free to disagree without significant consequences? Do you feel seen and respected, or managed and controlled?\n\nIf this is raising concerns, a domestic violence helpline where you live can help you think through your situation with a trained advocate. You don't have to be certain it's abuse to call."),
    WomenMindTalk("wtalk_adhd", "Self-Worth", "Maybe It's Not a Character Flaw",
        "ADHD in women — why it goes undiagnosed, what it looks like, and what changes with an answer.", false,
        "ADHD in women is one of the most underdiagnosed conditions in mental health. The classic presentation of ADHD — hyperactive, disruptive, unable to sit still — describes primarily how it shows up in boys. In girls and women, it most often presents as inattentive type: internal chaos, difficulty organizing thoughts and tasks, losing things, forgetting, struggling to follow through, and spending enormous energy masking the disorder to appear functional.\n\nThe cost of masking is real. Women with undiagnosed ADHD often spend decades blaming themselves for what they experience as failures — the relationships they've dropped the ball on, the tasks they couldn't complete, the careers that never reached what they felt possible, the constant experience of trying harder than everyone else just to do things that seem effortless for others.\n\nResearch shows that girls with ADHD are significantly more likely to internalize their struggles as character flaws rather than symptoms. The self-criticism, perfectionism, and low self-worth that result are frequently the presenting complaint — which is why many women are treated for anxiety and depression for years before ADHD is considered.\n\nIf this resonates — if your whole life has involved struggling with organization, attention, and follow-through in ways that feel disproportionate to your effort — an evaluation with a provider who has specific experience with ADHD in women is worth pursuing.\n\nADHD affects an estimated five percent of women. With the right support — which may include therapy, coaching, medication, or a combination — the experience of daily functioning can change significantly.\n\nThis is not a character flaw. It is a brain difference. And it is treatable."),
    WomenMindTalk("wtalk_loneliness", "Loneliness", "Lonely in a Full Life",
        "The specific loneliness of feeling unseen amid people — and what research shows helps women connect.", false,
        "There is a specific loneliness that comes not from being alone, but from being surrounded by people who don't really see you. The loneliness of a busy mother who hasn't had a real conversation about herself in months. The loneliness of a career woman whose relationships all exist in the context of work. The loneliness of someone whose inner life — her doubts, her dreams, her struggles — has no place to be spoken.\n\nResearch on women's social needs shows that quality of connection matters more than quantity. Brief social contact — small talk, coordinating logistics, being in a room with people — does not address the kind of loneliness that comes from not being known. What women consistently report as protective is relationships that include genuine emotional depth: being able to say something real and have it received.\n\nThe challenge is that the conditions for depth take time and repetition and vulnerability — all of which are hard to cultivate in busy lives where the deep conversations keep getting pushed to later.\n\nSome things the research supports: making time for friends deliberately, as an appointment rather than something that happens if everything else lines up. Creating conditions for depth rather than waiting for it — asking real questions, sharing something real yourself. And recognizing when social contact is substituting for connection but not providing it, and naming that honestly.\n\nIf loneliness is significant and persistent: group therapy has an unusual advantage over individual therapy for loneliness — the therapeutic relationship itself is a form of connection practice. Women's groups, support groups organized around shared experience, can also provide something that one-on-one relationships don't."),
    WomenMindTalk("wtalk_sleep", "Anxiety", "The 2 a.m. Mind",
        "Sleep disruption and women's mental health — why women are more vulnerable to insomnia and what the research supports.", false,
        "Women have higher rates of insomnia than men at almost every life stage. The reasons are partly hormonal — estrogen and progesterone affect sleep architecture, and their fluctuation across the menstrual cycle, pregnancy, and menopause creates vulnerability to sleep disruption. And partly they're situational: women who do more of the nighttime caregiving for children, who carry more of the mental load into the night, who are more likely to report worry as a reason for waking.\n\nThe two a.m. mind is a specific phenomenon: waking in the middle of the night to a cascade of thoughts and worries that feel utterly different from how they'd feel during the day. This is partly biological — cortisol starts rising in the early morning hours to prepare the body for waking, and anxiety symptoms peak in this window. But it's also partly the brain taking advantage of the quiet to process what hasn't been processed during the day.\n\nChronic insomnia — defined as difficulty falling or staying asleep at least three nights a week for more than three months — affects about fifteen percent of women. Its effects cascade: impaired emotional regulation, reduced cognitive function, lowered pain threshold, and significantly worsened depression and anxiety.\n\nWhat actually works: Cognitive behavioral therapy for insomnia (CBT-I) is more effective than sleep medication in the long term. It includes sleep restriction, stimulus control, and changing the thoughts that sustain insomnia. Many therapists offer it, and there are also digital programs with strong evidence.\n\nFor women with hormonal sleep disruption: addressing the hormonal factor — through menstrual cycle-aware strategies or, for perimenopause and menopause, hormone therapy — often makes the most difference.\n\nSleep is not a luxury. It is infrastructure."),
    WomenMindTalk("wtalk_div_first_months", "Divorce", "The First Months After the Split",
        "What to expect emotionally in the early weeks of separation, and how to get through them.", false,
        "The first months after a separation are often the most disorienting. Even when the relationship was unhealthy, even when you made the decision yourself, the structural collapse of a shared life is genuinely destabilizing. Where you live, how you eat, what evenings look like, the practical logistics of daily life — all of it shifts at once.\n\nResearch on women's adjustment after separation shows that the early months carry the highest risk for depression, anxiety, and health problems. They also carry significant grief — for the relationship, for the future that was imagined, and sometimes for the person who existed before the relationship defined so much.\n\nIf you're in the early months, some things that matter most:\n\nCreate any structure you can. The absence of the routines that organized your previous life is part of what makes this period feel so unmoored. Build new ones, even small ones — a consistent morning, a regular meal, something to show up to. Structure is what the brain uses to tell time when time has stopped making sense.\n\nLet yourself be helped. The reflex to present as fine, to not be a burden, to manage this privately — this is the wrong reflex right now. Let people in.\n\nGet legal and financial advice early. Decisions made in the first weeks have long-term consequences. Even if you can't do everything at once, one clear conversation with a lawyer and a financial advisor gives you better footing.\n\nAnd give yourself permission to not be okay. Something real has ended. The fact that it's hard is not evidence that it was wrong."),
    WomenMindTalk("wtalk_div_coparent", "Divorce", "Co-Parenting Without the War",
        "Research on conflict, children's outcomes, and what actually makes co-parenting functional after divorce.", false,
        "The research on children and divorce is unambiguous on one point: it is the conflict between parents, not the divorce itself, that most significantly affects children's outcomes. Children who grow up watching their parents fight, speak badly about each other, use them as intermediaries or weapons, carry those effects for decades.\n\nThis means that co-parenting well, even when you're furious at the other parent, even when you feel betrayed or hurt, is one of the most significant things you can do for your children.\n\nIn practice: never speak negatively about the other parent to the children. Never use the children to send messages. Never ask them how things are at the other house as a source of information. These behaviors feel like small things in the moment and have large effects over time.\n\nIf direct communication is too charged: parallel parenting, where you minimize contact and handle everything through apps and written communication, is a legitimate model. Apps like OurFamilyWizard are specifically designed to reduce co-parenting conflict.\n\nIf co-parenting conflict is unmanageable: a co-parenting coordinator or mediator can structure agreements that reduce the occasions for conflict.\n\nAnd take care of your own mental health seriously. Research shows that your adjustment — not your perfection, but your basic functioning and emotional availability — is one of the strongest predictors of your children's adjustment. Getting support for yourself is getting support for them."),
    WomenMindTalk("wtalk_div_kids", "Divorce", "What the Kids Actually Need",
        "What child development research says children need from their parents during and after divorce.", false,
        "Children experience divorce differently depending on their age, temperament, and what happens in the family after the split. And research is very clear about what helps and what hurts.\n\nWhat children need most:\n\nConsistency. Predictable routines, predictable homes, predictable access to both parents. The more stable the daily structure, the more securely children process the larger disruption.\n\nPermission to love both parents. Children should never feel they have to choose, should never feel that loving one parent is a betrayal of the other. This requires your discipline — not theirs.\n\nHonest, age-appropriate information. Young children need simple, concrete reassurance: 'Mom and Dad are going to live in different houses. You'll see both of us. This is not your fault.' Older children can handle more complexity but do not need adult details.\n\nAccess to their own feelings. Children whose grief, anger, and confusion are met with warmth and permission rather than minimizing or worry adjust better over time. The goal is not for them to be okay immediately — it's for them to know their feelings are safe with you.\n\nWhat children do not need:\n\nTo be told what happened, whose fault it was, or what the other parent did. This information burdens them in ways they cannot process.\n\nTo be managed emotionally to protect the parent. Children who sense they cannot be real with a parent — because the parent will fall apart — often suppress their own feelings to take care of the adult.\n\nYou don't have to be okay right now. But your ability to stay present with their feelings while having your own is the core of what they need from you."),
    WomenMindTalk("wtalk_div_money", "Divorce", "The Financial Reality of Divorce",
        "Understanding your financial position after separation — and evidence-based steps for stabilizing.", false,
        "Divorce has significant financial consequences for women, and research consistently shows that women — particularly those who reduced their careers for caregiving — face steeper financial decline post-divorce than men. Understanding the financial picture clearly, as early as possible, is one of the most protective things you can do.\n\nSome things worth knowing.\n\nGet a full picture of your marital finances before the settlement is finalized. This means knowing about all accounts, retirement funds, business interests, and debts. In many marriages, women have less visibility into the full financial picture and are at a disadvantage in negotiations as a result.\n\nThe family home often feels like the most important asset but may not be — particularly if keeping it comes at the cost of retirement assets. The house is a large, illiquid asset that costs money every month. A CDFA (Certified Divorce Financial Analyst) can model the long-term implications of different settlement structures.\n\nIf you stayed home or reduced your career for caregiving, that has economic value that may be recognized in spousal support calculations. Document it.\n\nGet your own credit established, or re-established, as early as possible. Credit in both your names, or only your spouse's name, is not your credit.\n\nAnd please seek legal representation. Even in amicable divorces, having an attorney review any agreement you sign matters. The LSAP (Legal Services Corporation) at lsc.gov offers free legal services for those who qualify."),
    WomenMindTalk("wtalk_div_empty_house", "Divorce", "When the Kids Are Gone",
        "The specific loneliness of custody transitions — and what helps women through it.", false,
        "One of the least anticipated difficulties of shared custody is the experience of custody transitions — the first time the children go to the other parent's home and you are alone in a house that suddenly feels completely wrong.\n\nResearch on women post-divorce specifically documents the isolation of custody transitions as a significant contributor to depression and loneliness. The structure of your days was organized around the children's needs. When they're not there, the structure collapses, and the silence is very loud.\n\nIf this is what you're facing, some things that matter:\n\nDon't leave the time empty and undefined. The amorphous unstructured hours are where the spiral happens. Plan something — even something small — for the custody time you have. It doesn't have to be impressive. It has to be real.\n\nConnect with other women in shared custody arrangements. This is a specific experience that is hard to understand without having lived it, and there's something specific about the relief of talking to someone who gets it.\n\nUse the time for yourself. This is advice that is easy to give and hard to receive when you're grieving, but: this time is yours. You didn't choose it and it feels wrong. It is also yours. The practice of being with yourself, learning what you want when no one else's needs are structuring your choices — that is something worth building, even if it starts with grief.\n\nAnd please reach out if the transitions are significantly affecting your functioning. This is worth getting support for."),
    WomenMindTalk("wtalk_div_dating", "Divorce", "Dating After Divorce",
        "What research shows about re-entering relationships after divorce — including the parts nobody says.", false,
        "Research on women re-entering dating after divorce shows some clear patterns about what helps and what leads to problems.\n\nOne of the most consistent findings: women who re-enter dating before they've genuinely processed the divorce tend to bring the unresolved grief and patterns forward into new relationships. This can look like attaching very quickly to someone who feels safe, or alternately, shutting down before intimacy can develop. Neither is a character flaw — both are responses to unprocessed loss.\n\nThe question of timing is not 'are you over it?' — nobody is fully over a marriage. It's 'are you choosing a relationship or escaping a feeling?' If the primary motivation is to not be alone, to prove you're desirable, or to fill the space — that's worth noticing.\n\nFor women with children: child development research supports waiting until a relationship is genuinely established — typically at least six months to a year — before introducing a partner to the children. The children are still adjusting to the divorce. Each new person they're asked to relate to is an additional adjustment.\n\nAnd some honest things about what changes:\n\nYou may know yourself better than you did when you first partnered. You have clearer data about what you need, what you won't accept, and what actually matters to you in a relationship. That's worth something.\n\nThe vulnerability of trying again, knowing what it felt like when it didn't work — that's real and it's not irrational. Dating after divorce takes genuine courage. So does being willing to trust again.\n\nTake it slowly. What's right reveals itself over time, not in the first few months.")
)

val WOMEN_MIND_CATEGORIES = listOf("All", "Depression", "Anxiety", "PMS/PMDD", "Postpartum",
    "Grief", "Self-Worth", "Burnout", "Loneliness", "Divorce")

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WomenMindScreen(onBack: () -> Unit) {
    val tint = Color(0xFFF472B6)
    var selectedCategory by remember { mutableStateOf("All") }
    var activeTalk by remember { mutableStateOf<WomenMindTalk?>(null) }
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

    fun playTalk(talk: WomenMindTalk) {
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

    val filtered = if (selectedCategory == "All") WOMEN_MIND_TALKS
    else WOMEN_MIND_TALKS.filter { it.category == selectedCategory }

    if (activeTalk != null) {
        WomenMindDetailScreen(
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
                    Text("💜 Women's Mental Health", color = tint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Audio guidance", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${WOMEN_MIND_TALKS.size} talks · Research-backed · Private · On-device", color = TextMuted, fontSize = 13.sp)
                }
            }
        }

        // Category chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WOMEN_MIND_CATEGORIES) { cat ->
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
            WomenMindTalkCard(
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
private fun WomenMindTalkCard(
    talk: WomenMindTalk,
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
                Text(talk.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(talk.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(talk.category, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun WomenMindDetailScreen(
    talk: WomenMindTalk,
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
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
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
