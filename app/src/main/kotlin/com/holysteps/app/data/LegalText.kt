package com.holysteps.app.data

// The in-app Terms of Service and Privacy Policy: a short, plain-words summary of the website text, which is the binding
// version (https://holysteps.org/terms and https://holysteps.org/privacy). Keep every line consistent with the website;
// when the website changes in a way that matters here, update this summary and bump [LegalText.VERSION] so everyone
// sees the consent screen again. Every line needs a Spanish entry in assets/i18n/es.json.

data class LegalSection(val heading: String, val body: List<String>)

enum class LegalDoc(val route: String, val title: String) {
    TERMS("terms", "Terms of Service"),
    PRIVACY("privacy", "Privacy Policy");
    companion object { fun fromRoute(r: String?): LegalDoc = entries.firstOrNull { it.route == r } ?: TERMS }
}

object LegalText {
    const val VERSION = "2026-12-08.1"
    const val LAST_UPDATED = "December 8, 2026"
    const val CONTACT_EMAIL = "support@holysteps.org"
    const val MIN_AGE = 18
    const val TERMS_URL = "https://holysteps.org/terms"
    const val PRIVACY_URL = "https://holysteps.org/privacy"

    const val TERMS_INTRO = "This is a short summary of the HolySteps Terms of Service, the agreement between you and Amdan Holdings, which runs HolySteps. The full Terms at holysteps.org/terms are the binding version. If anything here differs from them, the full Terms apply."
    const val PRIVACY_INTRO = "This is a short summary of the HolySteps Privacy Policy. The full policy at holysteps.org/privacy is the binding version. If anything here differs from it, the full policy applies."

    val terms: List<LegalSection> = listOf(
        LegalSection("Who can use HolySteps", listOf(
            "You must be 18 or older to use HolySteps.",
            "By using HolySteps you agree to these Terms and to the Privacy Policy.",
        )),
        LegalSection("What HolySteps is not", listOf(
            "HolySteps is a wellness companion with optional faith content. It is not medical care, therapy or professional counseling, and it does not diagnose or treat anything. Talk to a doctor before you start a new exercise program or if you have a health concern.",
            "HolySteps is not a crisis or emergency service. If you are in danger, contact your local emergency services. To find a free, confidential crisis line where you live, visit findahelpline.com.",
            "Cycle and fertility predictions are estimates. HolySteps is not birth control. Steps, distance, maps and Walk Safety depend on your phone's sensors and signal and can be wrong or late.",
        )),
        LegalSection("Plans and payments", listOf(
            "Some features need a paid plan: Faith (called Stillness in Wellness mode), Fitness, Cycle and Wellness, or Complete, which is all four. Couple is Faith, Cycle and Wellness for 2 people. Family is Complete for up to 6 people, and Church & groups is for 10 people or more.",
            "Website plans renew automatically until you cancel at holysteps.org/manage. Google Play subscriptions are managed and canceled in Google Play.",
            "Free week: a new account gets Complete free for its first 7 days, once per account and once per phone. It starts by itself, needs no payment details and never turns into a paid plan.",
            "Refunds: for website purchases, you can ask for a full refund within 30 days of a charge if you haven't used the features it unlocked. Otherwise we may refund at our discretion, or where the law requires. Google Play purchases follow Google Play's refund rules.",
            "Money challenges: in the website and Galaxy Store versions of the app, adults can back a pledge with a card. The card is charged only if the challenge is missed, and that money goes to the cause you picked, never to HolySteps. The Google Play version has no money challenges.",
        )),
        LegalSection("Your content and fair play", listOf(
            "You own what you post. Don't post anything unlawful, hateful, harassing or sexual, or anyone's private information. We may remove content and accounts that break these rules.",
            "Don't cheat steps or leaderboards, share or sell codes, misuse other people's accounts, or attack or scrape the service.",
        )),
        LegalSection("AI features", listOf(
            "AI replies are written by a computer, not a person, and can be wrong. Don't rely on them for medical, legal, money or crisis decisions.",
        )),
        LegalSection("Our responsibility", listOf(
            "HolySteps is provided as it is. To the extent the law allows, our responsibility is limited as the full Terms explain.",
            "We may update these Terms. Before an important change takes effect, we tell you in the app.",
        )),
        LegalSection("Contact", listOf(
            "Questions: support@holysteps.org.",
        )),
    )

    val privacy: List<LegalSection> = listOf(
        LegalSection("The short version", listOf(
            "We don't sell your information, and there are no ads.",
            PrivacyPromise.BASE,
            PrivacyPromise.CAVEAT,
            "Your health, cycle, mood, journal and walk routes stay on your phone unless you choose to back them up with encryption or to share them.",
        )),
        LegalSection("What stays on your phone", listOf(
            "Cycle and pregnancy logs, mood check-ins, your journal and prayer list, Freedom, sleep sounds, Body & energy, the baby tracker and your walk routes are kept on your phone.",
            "They leave it only inside an encrypted backup you turn on, which only your recovery key opens, or when you choose to share something. Each of those asks you first.",
        )),
        LegalSection("What we receive", listOf(
            "An account ID, the display name you choose and your plan. We don't keep a log of when or where you open the app, and we don't keep your network address with your account. For fraud checks we keep, for 30 days and under a coded ID, when your account last checked in and the phones it was used on.",
            "Group posts, the names in groups, church care and your Walk Safety location are encrypted on your phone with a key only your group holds. We store and pass on only what we can't read, and keep it no longer than about a year after the group was last used.",
            "Posts made in groups before this update stay on our server unencrypted until we delete them, once everyone has had time to update.",
            SafetyBridge.POLICY,
            "Prayer Wall posts are visible to HolySteps members and can be read by HolySteps. New app versions don't record who wrote an anonymous post or who prays for which request.",
            "Church member lists, league step totals and your purchases are not encrypted.",
            CrashReports.LEGAL,
        )),
        LegalSection("What other people see", listOf(
            "Only what you share: your display name and weekly steps in a league or group you join, what you post in circles or on the wall, and your live location with your safety circle while you share a walk or send an SOS.",
            "Walk pictures you share hide where you start and finish.",
        )),
        LegalSection("AI", listOf(
            "When you use AI chat, only what you type is sent, through HolySteps' server, to one of our AI providers (OpenAI, Google (Gemini), xAI (Grok), and Groq) to write the reply. Your name, birth year, profile, steps and health information don't go with it, and HolySteps doesn't keep it. Freedom is never sent to AI.",
            AiDisclosure.PROVIDER_NOW,
            AiDisclosure.ON_PHONE,
            AiDisclosure.TRAINING,
            "AI chat comes with a paid plan, and is off in Teen Mode and in Kids profiles.",
        )),
        LegalSection("Your health information", listOf(
            "Health information you log is used on your phone to run the features you ask for. Anything that would send it off your phone asks you separately first, and you can take that back at any time.",
            "HolySteps is not a HIPAA-covered entity. We protect your health information as this policy and state health-privacy laws require.",
        )),
        LegalSection("Your choices", listOf(
            "You can delete your account and its data from Profile at any time: it's deleted right away and permanently, with no waiting period. You can also export your data, turn permissions off in Android Settings, and turn backup or sharing off whenever you like.",
        )),
        LegalSection("Age", listOf(
            "HolySteps is for adults 18 and older. We don't knowingly collect information from anyone younger.",
        )),
        LegalSection("Contact", listOf(
            "Questions or requests: support@holysteps.org.",
        )),
    )

    fun intro(doc: LegalDoc) = if (doc == LegalDoc.TERMS) TERMS_INTRO else PRIVACY_INTRO
    fun sections(doc: LegalDoc) = if (doc == LegalDoc.TERMS) terms else privacy
    /** The full, binding text on the website. */
    fun url(doc: LegalDoc) = if (doc == LegalDoc.TERMS) TERMS_URL else PRIVACY_URL
}
