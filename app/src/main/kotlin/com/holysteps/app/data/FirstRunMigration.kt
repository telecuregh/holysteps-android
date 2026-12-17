package com.holysteps.app.data

import android.content.Context

/**
 * First-run questions (language, age group, setup incl. sex) are for a NEW install only. Someone who already had HolySteps
 * and updates never sees them again. The decision is a pure function ([decide], tested in FirstRunMigrationTest); [FirstRun]
 * keeps the verdict on the phone.
 *
 * The verdict is made once, at the first launch of a version that has this code, and then kept: "existing" if anything the
 * PERSON did in an earlier version is on the phone, otherwise "new". Only things a person's own action writes count (setup
 * finished, terms accepted, welcome screen passed, an account, an age answer, the one-time backup step); anything the app
 * itself writes at launch does not, so a fresh install can never look existing.
 *
 * Why it holds up:
 *  - Delete my data / "Clear storage" / uninstall: Android wipes the app's data, so the verdict and every signal go too and the
 *    next launch is a new install (it sees the questions again).
 *  - New phone or Auto Backup restore: only own-backup/HolySteps-backup.hsb is backed up (backup_rules, data_extraction_rules);
 *    prefs and the DataStore are not, so a restored phone starts with no signals and is new (it then sees the restore offer).
 *
 * AGE (child safety): existing installs are NOT silently made adults. Play's age signal is used silently when it exists;
 * otherwise nothing blocks, the person is asked once, dismissibly (Home card, then Profile > Teen Mode), and until they
 * answer the long-standing adult default applies to that existing install only.
 */
object FirstRunMigration {
    enum class Install { NEW, EXISTING }

    /** What is on the phone at launch. Every field is something a person's own action wrote in an earlier version. */
    data class Signals(
        val onboardingDone: Boolean,
        val termsAccepted: Boolean,
        val welcomePassed: Boolean,
        val accountOnPhone: Boolean,
        val ageAnswered: Boolean,
        val backupStepDone: Boolean,
    ) {
        fun any() = onboardingDone || termsAccepted || welcomePassed || accountOnPhone || ageAnswered || backupStepDone
    }

    /** The kept verdict wins; otherwise any signal means an existing install. */
    fun decide(recorded: Install?, s: Signals): Install = recorded ?: if (s.any()) Install.EXISTING else Install.NEW

    /** The language chooser shows only when no language was chosen AND this is a new install. */
    fun showLanguageScreen(install: Install, hasExplicitChoice: Boolean): Boolean = !hasExplicitChoice && install == Install.NEW

    /** An existing install without a saved choice keeps seeing what it sees now: its current choice is saved as is (Automatic stays Automatic). */
    fun pinCurrentLanguage(install: Install, hasExplicitChoice: Boolean): Boolean = !hasExplicitChoice && install == Install.EXISTING

    /** The blocking age screen: new install without a band only. */
    fun blockingAgeGate(install: Install, hasBand: Boolean): Boolean = !hasBand && install == Install.NEW

    /** Whether to try Play's age signal silently at launch (existing install, no band yet). */
    fun trySilentSignal(install: Install, hasBand: Boolean): Boolean = !hasBand && install == Install.EXISTING

    /** The one dismissible ask for an existing install that has no band. */
    fun ageCardDue(install: Install, hasBand: Boolean, dismissed: Boolean): Boolean = !hasBand && install == Install.EXISTING && !dismissed

    enum class Silent { SET_TEEN, SET_ADULT, BLOCK_UNDER_13, NOTHING }

    /** What a Play age signal does silently for an existing install. */
    fun silentAction(o: AgeGate.Outcome?): Silent = when (o) {
        AgeGate.Outcome.TEEN -> Silent.SET_TEEN
        AgeGate.Outcome.ADULT -> Silent.SET_ADULT
        AgeGate.Outcome.UNDER_13 -> Silent.BLOCK_UNDER_13
        null -> Silent.NOTHING
    }
}

/** The kept verdict, on this phone (Keystore-sealed, outside backup, gone with "Delete my data"). */
object FirstRun {
    private const val PREFS = "hs_first_run"
    private const val K_INSTALL = "install"
    private const val K_AGE_DISMISSED = "age_card_dismissed"

    private fun p(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    /** Decides once and keeps the answer; for an existing install pins the current language. Safe to call on every launch. */
    fun ensure(ctx: Context, s: FirstRunMigration.Signals): FirstRunMigration.Install {
        val prefs = p(ctx)
        val recorded = prefs.getString(K_INSTALL, null)?.let { v -> FirstRunMigration.Install.entries.firstOrNull { it.name == v } }
        val install = FirstRunMigration.decide(recorded, s)
        if (recorded == null) prefs.edit().putString(K_INSTALL, install.name).commit()
        if (FirstRunMigration.pinCurrentLanguage(install, com.holysteps.app.i18n.I18n.hasExplicitChoice(ctx)))
            com.holysteps.app.i18n.I18n.keepCurrentAsChoice(ctx)
        return install
    }

    /** The kept verdict, or null before the first launch decided. */
    fun install(ctx: Context): FirstRunMigration.Install? =
        p(ctx).getString(K_INSTALL, null)?.let { v -> FirstRunMigration.Install.entries.firstOrNull { it.name == v } }

    fun ageCardDismissed(ctx: Context): Boolean = p(ctx).getBoolean(K_AGE_DISMISSED, false)
    fun dismissAgeCard(ctx: Context) { p(ctx).edit().putBoolean(K_AGE_DISMISSED, true).apply() }
}
