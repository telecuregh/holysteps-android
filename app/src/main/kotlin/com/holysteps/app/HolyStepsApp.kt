package com.holysteps.app

import android.app.Application
import android.content.Context
import com.holysteps.app.data.AppUpdater
import com.holysteps.app.data.FreedomStore
import com.holysteps.app.data.PartnerSync
import com.holysteps.app.data.SafetyManager

class HolyStepsApp : Application() {
    companion object {
        lateinit var instance: HolyStepsApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.holysteps.app.i18n.I18n.init(this)
        com.holysteps.app.data.FeatureUse.init(this)   // what gets used and what breaks (only while the console allows it)
        com.holysteps.app.data.AppTelemetry.init(this) // this install's hello and screen timeline (see the Privacy Policy)
        com.holysteps.app.data.AppIntegrity.check(this)
        // Backup runs by itself every hour while it's on (a phone on the old daily schedule moves to hourly here).
        if (com.holysteps.app.data.Backup.cloudOn(this)) com.holysteps.app.data.Backup.schedule(this)
        FreedomStore.init(this)
        com.holysteps.app.data.PregnancyLoss.init(this)
        PartnerSync.init(this)
        SafetyManager.init(this)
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
        com.holysteps.app.data.DayNudges.schedule(this)
        com.holysteps.app.data.VerseReview.init(this)
        com.holysteps.app.data.CareSignals.init(this)
        com.holysteps.app.data.SundayReflection.init(this)
        com.holysteps.app.data.SundayReflection.schedule(this)
        com.holysteps.app.data.ListenPlanner.init(this)
        com.holysteps.app.data.ListenPlanner.scheduleAll(this)
        com.holysteps.app.data.DeclarationPlanner.init(this)
        com.holysteps.app.data.DeclarationPlanner.scheduleAll(this)
        com.holysteps.app.data.HealthHelper.init(this)
        com.holysteps.app.data.BodyBasics.init(this)
        com.holysteps.app.data.BloodPressure.init(this)
        com.holysteps.app.data.BibleStudies.init(this)
        com.holysteps.app.data.BloodPressure.schedule(this)
        com.holysteps.app.data.NewParentCare.init(this)
        com.holysteps.app.data.HealthHelper.schedule(this)
        com.holysteps.app.data.MorningStretch.createChannel(this)
        com.holysteps.app.data.ScriptureWidget.init(this)
        AppUpdater.init(this)
        AppUpdater.checkIfDue()
    }
}
