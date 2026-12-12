package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Where the backup goes now (OWN-BACKUP-CONTRACT §2, §5): the person's own places, never HolySteps' server.
 *
 *  - `files/own-backup/HolySteps-backup.hsb` in the app's private storage. It is the ONE file Android backup and
 *    phone transfer may carry (data_extraction_rules.xml, backup_rules.xml), so it reaches the person's Google account
 *    backup and their next phone. It is sealed with their recovery code ([OwnBackupFile]).
 *  - A copy in a folder they pick once with the system's folder picker (Storage Access Framework, persistable
 *    permission): their Drive, their computer, an SD card. If that permission is taken away, the screen says
 *    "Choose folder again" instead of failing quietly.
 *
 * After the first backup that reached both the private file and the chosen folder, the old server copy is deleted
 * once (DELETE /backup/:lookup), and the phone remembers it did.
 *
 * This file's own settings ("hs_own_backup") are never in Android backup, so a backup file found at first launch
 * without them was put there by Android's restore: [systemRestored].
 */
object OwnBackup {
    private const val PREFS = "hs_own_backup"
    private const val K_FOLDER = "folder"              // the chosen tree URI
    private const val K_FOLDER_STATE = "folder_state"  // FolderState.name of the last copy
    private const val K_FOLDER_AT = "folder_at"
    private const val K_WROTE_HERE = "wrote_here"      // this install wrote the private file (so a file without it was restored by Android)
    private const val K_SERVER_DELETED = "server_deleted"
    private const val K_DELETE_MISSES = "server_delete_404s"
    /** After this many "nothing here" answers, the DELETE isn't sent again. */
    const val DELETE_MAX_MISSES = 5

    /** Pure (tested): the one DELETE is done on 200, or after [DELETE_MAX_MISSES] answers of 404 (nothing there). */
    fun serverDeleteDone(code: Int, misses404: Int): Boolean = code in 200..299 || (code == 404 && misses404 >= DELETE_MAX_MISSES)
    private const val K_SHEET_DONE = "sheet_done"      // the one-time sheet for people updating (or the sign-up choice) is done
    private const val K_SIGNUP = "signup_choice"       // the sign-up switch: "on" / "off", until it is applied
    private const val K_RESTORE_SEEN = "restore_offer_seen"
    private const val K_LAST_BG = "last_background_ms"
    /** The background run waits at least this long after the last one (the hourly run and "Back up now" don't). */
    private const val BACKGROUND_GAP_MS = 5 * 60_000L

    enum class FolderState { NONE, OK, REVOKED, FAILED }

    data class Status(val folder: Uri? = null, val folderName: String = "", val folderState: FolderState = FolderState.NONE,
                      val folderAt: Long = 0L, val serverDeleted: Boolean = false)

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun privateFile(ctx: Context): File = File(File(ctx.applicationContext.filesDir, OwnBackupFile.DIR), OwnBackupFile.NAME)

    fun refresh(ctx: Context) {
        val p = prefs(ctx)
        val folder = p.getString(K_FOLDER, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }
        var state = runCatching { FolderState.valueOf(p.getString(K_FOLDER_STATE, "") ?: "") }.getOrDefault(if (folder == null) FolderState.NONE else FolderState.OK)
        if (folder != null && !hasPermission(ctx, folder)) state = FolderState.REVOKED
        if (folder == null) state = FolderState.NONE
        _status.value = Status(folder, folder?.let { folderName(ctx, it) } ?: "", state, p.getLong(K_FOLDER_AT, 0L), p.getBoolean(K_SERVER_DELETED, false))
    }

    // ── Writing ─────────────────────────────────────────────────────────────

    /**
     * Writes [fileBytes] (a whole `.hsb` file) to the private file (temp + rename) and then to the chosen folder.
     * Throws only when the private file couldn't be written. After the first time both places worked, deletes the
     * old server copy once.
     */
    fun save(ctx: Context, keys: Vault.BackupKeys, fileBytes: ByteArray) {
        val app = ctx.applicationContext
        writeAtomically(privateFile(app), fileBytes)
        prefs(app).edit().putBoolean(K_WROTE_HERE, true).putBoolean(K_RESTORE_SEEN, true).apply()
        val folderState = copyToFolder(app, fileBytes)
        refresh(app)
        if (folderState == FolderState.OK && !prefs(app).getBoolean(K_SERVER_DELETED, false)) scope.launch { deleteServerCopy(app, keys) }
    }

    /** Temp file in the same folder, then rename over the old one: a backup is never half written. */
    internal fun writeAtomically(target: File, bytes: ByteArray) {
        val dir = target.parentFile ?: error("No folder for the backup.")
        if (!dir.isDirectory && !dir.mkdirs()) error("Couldn't make the backup folder on this phone.")
        val tmp = File(dir, target.name + ".tmp")
        java.io.FileOutputStream(tmp).use { out -> out.write(bytes); out.fd.sync() }
        if (!tmp.renameTo(target)) {
            // Some file systems won't rename over an existing file: remove it first, then rename.
            target.delete()
            if (!tmp.renameTo(target)) { tmp.delete(); error("Couldn't save the backup on this phone.") }
        }
    }

    // ── The chosen folder ───────────────────────────────────────────────────

    /** The picker's answer: keep the permission for good and back up there now. */
    fun setFolder(ctx: Context, tree: Uri) {
        val app = ctx.applicationContext
        runCatching { app.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        // The old folder's permission is given back, so the phone's list doesn't keep growing.
        prefs(app).getString(K_FOLDER, null)?.takeIf { it != tree.toString() }?.let { old ->
            runCatching { app.contentResolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        }
        prefs(app).edit().putString(K_FOLDER, tree.toString()).putString(K_FOLDER_STATE, FolderState.OK.name).apply()
        refresh(app)
    }

    /**
     * Whether a picked folder really takes files: some providers (often Google Drive's) list folders but can't create
     * documents in a whole-folder pick. A small test file is made and removed at once. Off the main thread.
     */
    fun folderWorks(ctx: Context, tree: Uri): Boolean = runCatching {
        val cr = ctx.applicationContext.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val probe = DocumentsContract.createDocument(cr, parent, "application/octet-stream", OwnBackupFile.NAME + ".check") ?: return false
        val wrote = runCatching { cr.openOutputStream(probe, "wt")?.use { it.write(byteArrayOf(0)) } != null }.getOrDefault(false)
        runCatching { DocumentsContract.deleteDocument(cr, probe) }
        wrote
    }.getOrDefault(false)

    /**
     * Android's own backup (Google account) runs on the phone's schedule, usually once a day while charging and on
     * Wi-Fi. Apps can't read whether it's on (BackupManager needs a system permission), so this opens the phone's
     * backup settings for the person to check: the system backup screen, then Google's, then Settings.
     */
    fun openSystemBackupSettings(ctx: Context): Boolean {
        val tries = listOf(
            Intent("android.settings.BACKUP_AND_RESET_SETTINGS"),
            Intent().setClassName("com.google.android.gms", "com.google.android.gms.backup.component.BackupSettingsActivity"),
            Intent(android.provider.Settings.ACTION_PRIVACY_SETTINGS),
            Intent(android.provider.Settings.ACTION_SETTINGS),
        )
        for (i in tries) if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return true
        return false
    }

    fun clearFolder(ctx: Context) {
        val app = ctx.applicationContext
        prefs(app).getString(K_FOLDER, null)?.let { old ->
            runCatching { app.contentResolver.releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        }
        prefs(app).edit().remove(K_FOLDER).remove(K_FOLDER_STATE).remove(K_FOLDER_AT).apply()
        refresh(app)
    }

    private fun hasPermission(ctx: Context, tree: Uri): Boolean = runCatching {
        ctx.applicationContext.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission && it.isReadPermission }
    }.getOrDefault(false)

    /** Where the folder is: its name and the app that keeps it ("Backups · Files", "HolySteps · a cloud app"). */
    private fun folderName(ctx: Context, tree: Uri): String {
        val name = folderOnlyName(ctx, tree)
        val app = runCatching {
            val pm = ctx.packageManager
            pm.resolveContentProvider(tree.authority ?: return@runCatching null, 0)?.applicationInfo?.loadLabel(pm)?.toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return if (app != null) "$name · $app" else name
    }

    private fun folderOnlyName(ctx: Context, tree: Uri): String = runCatching {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        ctx.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: tree.lastPathSegment?.substringAfterLast(':')?.ifBlank { null } ?: "Your folder"

    /** Copies the file into the chosen folder: a new temp document, then it replaces the old one. */
    private fun copyToFolder(ctx: Context, bytes: ByteArray): FolderState {
        val p = prefs(ctx)
        val tree = p.getString(K_FOLDER, null)?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return FolderState.NONE
        val state = if (!hasPermission(ctx, tree)) FolderState.REVOKED else runCatching { writeInTree(ctx, tree, bytes); FolderState.OK }.getOrElse {
            if (it is SecurityException) FolderState.REVOKED else FolderState.FAILED
        }
        val e = p.edit().putString(K_FOLDER_STATE, state.name)
        if (state == FolderState.OK) e.putLong(K_FOLDER_AT, System.currentTimeMillis())
        e.apply()
        return state
    }

    private fun writeInTree(ctx: Context, tree: Uri, bytes: ByteArray) {
        val cr = ctx.contentResolver
        val parentId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
        fun find(name: String): Uri? {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) if (c.getString(1) == name) return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
            }
            return null
        }
        val mime = "application/octet-stream"
        val tmpName = OwnBackupFile.NAME + ".tmp"
        find(tmpName)?.let { runCatching { DocumentsContract.deleteDocument(cr, it) } }
        val tmp = DocumentsContract.createDocument(cr, parent, mime, tmpName) ?: error("Couldn't write in that folder.")
        (cr.openOutputStream(tmp, "wt") ?: error("Couldn't write in that folder.")).use { it.write(bytes) }
        val existing = find(OwnBackupFile.NAME)
        // Replace: remove the old file and give the new one its name. A provider that can't rename gets the old file
        // overwritten in place instead (the new bytes are already safe in the temp document until then).
        val renamed = runCatching {
            existing?.let { DocumentsContract.deleteDocument(cr, it) }
            DocumentsContract.renameDocument(cr, tmp, OwnBackupFile.NAME)
        }.getOrNull()
        if (renamed == null) {
            val target = find(OwnBackupFile.NAME) ?: DocumentsContract.createDocument(cr, parent, mime, OwnBackupFile.NAME) ?: error("Couldn't write in that folder.")
            (cr.openOutputStream(target, "wt") ?: error("Couldn't write in that folder.")).use { it.write(bytes) }
            runCatching { DocumentsContract.deleteDocument(cr, tmp) }
        }
    }

    // ── Retiring the server copy (§5) ───────────────────────────────────────

    private suspend fun deleteServerCopy(ctx: Context, keys: Vault.BackupKeys) {
        if (prefs(ctx).getBoolean(K_SERVER_DELETED, false)) return
        val p = prefs(ctx)
        val r = Vault.request("DELETE", "/backup/${keys.lookup}", mapOf("X-Backup-Auth" to keys.secret))
        // 200: the server copy (or the record behind this code) answered and the backup is gone. 404: nothing for this
        // code yet, tried again after later backups, and given up after a few tries. Anything else: tried again.
        val misses = if (r.code == 404) p.getInt(K_DELETE_MISSES, 0) + 1 else 0
        val done = serverDeleteDone(r.code, misses)
        p.edit().putInt(K_DELETE_MISSES, misses).putBoolean(K_SERVER_DELETED, done).apply()
        if (done) refresh(ctx)
    }

    // ── Restore from Android's own backup (§4) ──────────────────────────────

    /** A backup file that Android's restore put here (new phone), not yet offered. */
    fun systemRestored(ctx: Context): Boolean {
        val p = prefs(ctx)
        return !p.getBoolean(K_WROTE_HERE, false) && !p.getBoolean(K_RESTORE_SEEN, false) && privateFile(ctx).let { it.isFile && it.length() > 0 }
    }

    fun restoreOfferSeen(ctx: Context) { prefs(ctx).edit().putBoolean(K_RESTORE_SEEN, true).apply() }

    // ── The switch at sign-up and the one-time sheet (§3) ───────────────────

    /** The sign-up switch (on unless the person turns it off). Saved now, applied when setup is finished. */
    fun setSignupChoice(ctx: Context, on: Boolean) { prefs(ctx).edit().putString(K_SIGNUP, if (on) "on" else "off").putBoolean(K_SHEET_DONE, true).apply() }
    fun signupChoice(ctx: Context): Boolean? = when (prefs(ctx).getString(K_SIGNUP, null)) { "on" -> true; "off" -> false; else -> null }

    /** After setup: turns automatic backup on as chosen at sign-up (once). */
    suspend fun applySignupChoice(ctx: Context) {
        val choice = signupChoice(ctx) ?: return
        prefs(ctx).edit().remove(K_SIGNUP).putBoolean(K_SHEET_DONE, true).apply()
        if (choice) Backup.setAutomatic(ctx, true)
    }

    /** The one-time sheet for people who already used HolySteps before this update. Never in UI test runs. */
    fun needsUpdateSheet(ctx: Context, onboardingDone: Boolean): Boolean =
        !TeenMode.isTeen && onboardingDone && !prefs(ctx).getBoolean(K_SHEET_DONE, false) && signupChoice(ctx) == null && !uiTestMode(ctx)

    fun sheetDone(ctx: Context) { prefs(ctx).edit().putBoolean(K_SHEET_DONE, true).apply() }

    /**
     * Android's equivalent of iPhone's `-uiTestReset`: an instrumented test run, Firebase Test Lab or Google Play's
     * pre-launch report, or a "monkey" run.
     */
    fun uiTestMode(ctx: Context): Boolean = runCatching {
        (android.os.Build.VERSION.SDK_INT >= 29 && android.app.ActivityManager.isRunningInUserTestHarness()) ||
            android.app.ActivityManager.isUserAMonkey() ||
            TelemetryRules.isTestLab(android.provider.Settings.System.getString(ctx.contentResolver, "firebase.test.lab")) ||
            runCatching { Class.forName("androidx.test.platform.app.InstrumentationRegistry"); true }.getOrDefault(false)
    }.getOrDefault(false)

    /**
     * Teen Mode has no backup (TEEN-CONTRACT §3.2): no backup file on the phone, so Android's backup carries nothing
     * of a teen's. Called at every start while Teen Mode is on.
     */
    fun removeForTeenMode(ctx: Context) {
        val f = privateFile(ctx)
        if (f.exists()) f.delete()
        java.io.File(f.parentFile, f.name + ".tmp").delete()
        runCatching { androidx.work.WorkManager.getInstance(ctx).cancelUniqueWork("holysteps_backup") }
    }

    // ── When the app goes to the background ─────────────────────────────────

    /** Backs up when the app leaves the screen (nothing is written when nothing changed). */
    fun onBackground(ctx: Context) {
        val app = ctx.applicationContext
        if (TeenMode.isTeen) return
        if (!Backup.cloudOn(app) || Backup.recoveryCode(app) == null) return
        val now = System.currentTimeMillis()
        val p = prefs(app)
        if (now - p.getLong(K_LAST_BG, 0L) < BACKGROUND_GAP_MS) return
        p.edit().putLong(K_LAST_BG, now).apply()
        scope.launch { runCatching { Backup.backUpNow(app, force = false) } }
    }
}
