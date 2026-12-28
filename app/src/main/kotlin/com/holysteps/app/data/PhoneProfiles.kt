package com.holysteps.app.data

import android.content.Context
import java.io.File

/** A private, non-exported copy. Neither the display name nor the last login selects a file. */
internal object PhoneProfiles {
    private fun root(ctx: Context) = File(ctx.noBackupFilesDir, "signed-out-profiles")
    fun sharedPhone(ctx: Context) = root(ctx).exists()
    private fun pending(ctx: Context) = File(root(ctx), "switch.pending")
    fun slot(uid: String): String {
        require(uid.isNotBlank())
        return Vault.hex(Vault.sha256("profile-v1|$uid".toByteArray()))
    }
    private fun file(ctx: Context, uid: String) = File(root(ctx), slot(uid) + ".hsb")

    internal fun validate(bytes: ByteArray, uid: String, code: String): Backup.Fetched {
        val result = Backup.openFileBytes(bytes, code)
        if (result is Backup.Fetched.Ok && result.snapshot.optString("localProfile") == slot(uid) &&
            result.snapshot.has("main")) return result
        return Backup.Fetched.Failed("This saved profile could not be verified. Your data hasn’t been replaced.")
    }

    fun read(ctx: Context, uid: String, code: String): Backup.Fetched? {
        val copy = file(ctx, uid)
        if (!copy.exists()) return null
        return runCatching { validate(copy.readBytes(), uid, code) }
            .getOrElse { Backup.Fetched.Failed("Could not open your saved profile. Retry without replacing it.") }
    }

    // The portable export is capped. The same phone also retains the complete
    // files directory under the verified profile slot. Never enumerate other slots.
    internal fun restoreWalkFiles(
        profiles: File, files: File, uid: String, walkIds: Collection<String>,
        sealLegacy: (ByteArray) -> ByteArray = { if (LocalCrypto.isSealed(it)) it else LocalCrypto.seal(it) }
    ) {
        val archive = File(profiles, "${slot(uid)}.previous/files/walks")
        if (!archive.isDirectory) return
        val active = File(files, "walks")
        for (id in walkIds.distinct()) {
            if (!isSafeWalkId(id)) continue
            for (extension in listOf("rt", "pr")) {
                val source = File(archive, "$id.$extension")
                val target = File(active, source.name)
                if (source.isFile && !target.exists()) {
                    OwnBackup.writeAtomically(target, sealLegacy(source.readBytes()))
                }
            }
        }
    }

    fun restoreLocalWalks(ctx: Context, uid: String, verified: org.json.JSONObject) {
        check(verified.getString("localProfile") == slot(uid))
        val raw = verified.getJSONObject("main").optJSONArray(PrefKeys.WALK_RECORDS.name)?.optString(1) ?: return
        restoreWalkFiles(root(ctx), ctx.filesDir, uid, parseWalkRecords(raw).map { it.id })
    }

    // Only defer the prompt on a known login. Recheck the authenticated UID before applying the band.
    private fun ageFile(ctx: Context, name: String) =
        File(root(ctx), slot("age-v1|" + AccountRules.normalizeUsername(name)) + ".age")
    fun returningAdult(ctx: Context, name: String) =
        !TeenMode.signalSaysMinor && !TeenMode.under13Blocked(ctx) &&
        TeenMode.band.value == null && ageFile(ctx, name).isFile

    fun restoreAge(ctx: Context) {
        val name = Account.username(ctx) ?: return
        if (!returningAdult(ctx, name)) return
        val user = FirebaseGate.auth(ctx)?.currentUser ?: return
        if (user.isAnonymous || user.email != AccountRules.email(name)) return
        if (runCatching { ageFile(ctx, name).readText() }.getOrNull() == slot(user.uid) && file(ctx, user.uid).isFile)
            TeenMode.setBand(ctx, AgeBand.ADULT, "gate")
    }

    fun stage(ctx: Context, uid: String, code: String, bytes: ByteArray, acceptedVersion: String? = null) {
        val snapshot = (Backup.openFileBytes(bytes, code) as Backup.Fetched.Ok).snapshot
        snapshot.put("localProfile", slot(uid))
        snapshot.remove("localTerms")
        if (acceptedVersion == LegalText.VERSION && TeenMode.band.value == AgeBand.ADULT)
            snapshot.put("localTerms", acceptedVersion)
        Consents.get(ctx, Consents.FAITH)?.let {
            snapshot.put(Consents.FAITH, org.json.JSONObject().put("on", it.on).put("day", it.day))
        }
        val bound = OwnBackupFile.make(Vault.backupKeys(code), snapshot.toString().toByteArray(), System.currentTimeMillis() / 1000)
        check(validate(bound, uid, code) is Backup.Fetched.Ok)
        val target = file(ctx, uid)
        OwnBackup.writeAtomically(target, bound)
        check(read(ctx, uid, code) is Backup.Fetched.Ok)
        Account.username(ctx)?.let { name ->
            val age = ageFile(ctx, name)
            if (TeenMode.band.value == AgeBand.ADULT && !TeenMode.signalSaysMinor && !TeenMode.under13Blocked(ctx))
                OwnBackup.writeAtomically(age, slot(uid).toByteArray())
            else age.delete()
        }
        OwnBackup.writeAtomically(pending(ctx), slot(uid).toByteArray())
    }

    fun stageRemoval(ctx: Context) {
        OwnBackup.writeAtomically(pending(ctx), "remove".toByteArray())
    }

    // Before providers, Firebase and DataStore initialize. A failure must never fall through to another profile.
    fun finishSwitch(ctx: Context) {
        val marker = pending(ctx)
        if (!marker.exists()) return
        val id = marker.readText()
        val removing = id == "remove"
        check(removing || (id.matches(Regex("[0-9a-f]{64}")) && File(root(ctx), "$id.hsb").length() > 0))
        val previous = File(root(ctx), "$id.previous")
        check(previous.isDirectory || previous.mkdirs())
        val sources = listOf("files", "shared_prefs", "databases", "cache", "app_webview").map { File(ctx.dataDir, it) } +
            listOf("sealed_prefs", "places", "sermon-audio").map { File(ctx.noBackupFilesDir, it) }
        for (source in sources) {
            if (!source.exists()) continue
            val dest = File(previous, source.name)
            check(dest.isDirectory || dest.mkdirs())
            for (child in checkNotNull(source.listFiles())) {
                val target = File(dest, child.name)
                if (target.exists()) check(target.deleteRecursively())
                check(child.renameTo(target))
            }
        }
        if (removing) check(previous.deleteRecursively())
        check(marker.delete())
    }
}
