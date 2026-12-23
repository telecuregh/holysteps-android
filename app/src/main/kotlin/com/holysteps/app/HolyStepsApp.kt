package com.holysteps.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.launch
import com.holysteps.app.data.AppUpdater
import com.holysteps.app.data.FreedomStore
import com.holysteps.app.data.PartnerSync
import com.holysteps.app.data.SafetyManager

class HolyStepsApp : Application() {
    companion object {
        lateinit var instance: HolyStepsApp
            private set
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        if (com.holysteps.app.data.DirectBoot.unlocked(base)) {
            com.holysteps.app.data.PhoneProfiles.finishSwitch(base)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Started for the wake-up alarm before the phone was first unlocked after a restart: the app's own storage
        // can't be opened yet, so nothing else starts until it is unlocked.
        if (!com.holysteps.app.data.DirectBoot.unlocked(this)) {
            com.holysteps.app.data.DirectBoot.whenUnlocked(this) { com.holysteps.app.data.PhoneProfiles.finishSwitch(this); startApp() }
            return
        }
        startApp()
    }

    private fun startApp() {
        // No Firebase Auth, Firestore or App Check on the main thread at launch: FirebaseGate opens them in the background
        // (startLocalOnly) for this install's HolySteps account, never in a Kids Profile.
        // Personal data on the phone is encrypted (SealedPrefs, SealedFiles): open the stores in the background, and seal
        // anything an older version left plain.
        com.holysteps.app.data.SealedPrefs.prewarm(this)
        com.holysteps.app.data.SealedFiles.sweep(this)
        com.holysteps.app.i18n.I18n.init(this)
        com.holysteps.app.data.TeenMode.init(this)   // Teen Mode's age band (notifications, widget and screens read it)
        com.holysteps.app.data.CrashReports.apply(this)   // crash reports only with the person's yes (off by default)
        com.holysteps.app.data.FaithFamilyFlag.load(this)
        com.holysteps.app.data.FaithFamily.init(this) // My Faith Family: the tree on this phone (no account, no server list)
        com.holysteps.app.data.FeatureUse.init(this)   // anonymous daily usage counts (no id; off in Teen Mode and Kids Profiles)
        com.holysteps.app.data.AppTelemetry.init(this) // retired: clears what older versions kept
        com.holysteps.app.data.AppIntegrity.check(this)
        // Backup runs by itself every hour while it's on (a phone on the old daily schedule moves to hourly here).
        if (com.holysteps.app.data.Backup.cloudOn(this)) com.holysteps.app.data.Backup.schedule(this)
        // Teen Mode: no own backup either; the backup file is removed so Android's backup carries nothing of a teen's.
        if (com.holysteps.app.data.TeenMode.isTeen) runCatching { com.holysteps.app.data.OwnBackup.removeForTeenMode(this) }
        // Own backup: also written when the app goes to the background (nothing is written when nothing changed).
        runCatching {
            androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) com.holysteps.app.data.OwnBackup.onBackground(this)
            })
        }
        FreedomStore.init(this)
        com.holysteps.app.data.PregnancyLoss.init(this)
        PartnerSync.init(this)
        SafetyManager.init(this)
        // Whether the short privacy promise may show without its caveat (fetched once a day; caveat until then).
        runCatching { com.holysteps.app.data.PrivacyPromise.refreshIfStale(this) }
        com.holysteps.app.live.LiveRoomManager.init(this)
        com.holysteps.app.live.LiveNotifier.createChannel(this)
        com.holysteps.app.live.LiveRoomService.createChannel(this)
        com.holysteps.app.data.PlanReminder.createChannel(this)
        com.holysteps.app.data.Habits.init(this)
        com.holysteps.app.data.MorningStretch.init(this)
        com.holysteps.app.data.BedtimeDnd.init(this)
        com.holysteps.app.data.NightSession.init(this)
        com.holysteps.app.data.PhoneSleep.init(this)
        com.holysteps.app.data.DayNudges.init(this)
        com.holysteps.app.data.StepMilestoneNotify.init(this)
        com.holysteps.app.data.MealWalk.init(this)
        com.holysteps.app.data.VerseReview.init(this)
        com.holysteps.app.data.CareSignals.init(this)
        com.holysteps.app.data.SundayReflection.init(this)
        com.holysteps.app.data.ListenPlanner.init(this)
        com.holysteps.app.data.DeclarationPlanner.init(this)
        com.holysteps.app.data.HealthHelper.init(this)
        com.holysteps.app.data.BodyBasics.init(this)
        com.holysteps.app.data.BloodPressure.init(this)
        com.holysteps.app.data.BibleStudies.init(this)
        com.holysteps.app.data.TeenNarration.init(this)   // Grace's teen packs open by id ("sanctuary/teen_dev_01")
        com.holysteps.app.data.NewParentCare.init(this)
        com.holysteps.app.data.MorningStretch.createChannel(this)
        com.holysteps.app.data.ScriptureWidget.init(this)
        com.holysteps.app.data.ReminderChannels.createAll(this)
        startLocalOnly()
        AppUpdater.init(this)
        AppUpdater.checkIfDue()
        // Every reminder is armed again at each start: a force-stop, deep sleep or a revoked exact-alarm permission
        // clears alarms without telling the app. Arming an alarm that is already set only replaces it.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.holysteps.app.data.ReminderRearm.all(this@HolyStepsApp) }
        }
        // The watch app follows Faith in Fitness (and the language): it hears the level from here.
        com.holysteps.app.data.WearSync.start(this, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO))
    }

    /**
     * Local-only (LOCAL-ONLY-CONTRACT): the relay client (never in Teen Mode or a Kids Profile), its background fetch,
     * the integrity pass for relay and AI calls, and the one-time move of an old signed-in account onto this phone.
     */
    private fun startLocalOnly() {
        val app = this
        com.holysteps.app.data.ErrorLog.appContext = applicationContext
        com.holysteps.app.data.relay.RelayApi.appContext = app
        com.holysteps.app.data.relay.RelayGroups.allowed = { !com.holysteps.app.data.TeenMode.isTeen && !com.holysteps.app.data.KidsMode.active }
        if (!com.holysteps.app.data.TeenMode.isTeen) com.holysteps.app.data.relay.RelayWorker.schedule(app) else com.holysteps.app.data.relay.RelayWorker.cancel(app)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.holysteps.app.data.LocalOnlyMigration.run(app) }
            // Every install has a HolySteps account (owner decision, Dec 17): made here on the first start (after the
            // move above, so a new account is never mistaken for an old one); then the plans granted to it.
            runCatching { com.holysteps.app.data.FirebaseGate.ensureSignedIn(app) }
            runCatching { com.holysteps.app.data.AccountPass.refresh(app) }
            runCatching { com.holysteps.app.data.relay.RelayGroups.syncAll(app) }
            runCatching { com.holysteps.app.data.EntStore.renewGrants(app) }
            runCatching { com.holysteps.app.data.EntStore.refreshMember(app) }
        }
    }
}
