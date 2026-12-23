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

    fun stage(ctx: Context, uid: String, code: String, bytes: ByteArray) {
        val snapshot = (Backup.openFileBytes(bytes, code) as Backup.Fetched.Ok).snapshot
        snapshot.put("localProfile", slot(uid))
        val bound = OwnBackupFile.make(Vault.backupKeys(code), snapshot.toString().toByteArray(), System.currentTimeMillis() / 1000)
        check(validate(bound, uid, code) is Backup.Fetched.Ok)
        val target = file(ctx, uid)
        OwnBackup.writeAtomically(target, bound)
        check(read(ctx, uid, code) is Backup.Fetched.Ok)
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
