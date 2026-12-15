package com.holysteps.app.data

/**
 * The backup file people keep themselves (OWN-BACKUP-CONTRACT §1): `HolySteps-backup.hsb`, the same on Android and
 * iPhone. It is one header line, `HSB1 <android|ios> <unix-seconds>\n`, then exactly the sealed blob the app used to
 * upload to HolySteps' server: AES-256-GCM with the key from the recovery code (Vault.backupKeys), so a file opens
 * only with that code, the same way a server restore did. Nothing in it is ever unsealed.
 *
 * Android seals gzip with the context "holysteps-backup-v1:<lookup>"; iPhone seals zlib (raw deflate) with
 * "holysteps-backup-ios-v1:<lookup>". [open] tries both, so a file from either phone opens on either phone.
 *
 * Pure (no Android calls): the header, sealing and opening are unit tested against the shared test vector.
 */
object OwnBackupFile {
    const val NAME = "HolySteps-backup.hsb"
    const val DIR = "own-backup"
    /** The one path Android backup and phone transfer may carry (res/xml/data_extraction_rules.xml, backup_rules.xml). */
    const val PRIVATE_PATH = "$DIR/$NAME"
    const val MAGIC = "HSB1"
    const val ANDROID = "android"
    const val IOS = "ios"
    private const val MAX_HEADER = 64

    fun androidContext(lookup: String) = "holysteps-backup-v1:$lookup"
    fun iosContext(lookup: String) = "holysteps-backup-ios-v1:$lookup"
    /** The web app's files (WEBAPP-LOCAL-ONLY.md R-W2): gzip, sealed with this context; restored by merging. */
    fun webContext(lookup: String) = "holysteps-backup-web-v1:$lookup"
    const val WEB = "web"

    fun header(platform: String, unixSeconds: Long): String {
        require(platform == ANDROID || platform == IOS) { "platform" }
        require(unixSeconds >= 0) { "time" }
        return "$MAGIC $platform $unixSeconds\n"
    }

    /** The whole file: header then the sealed blob, byte for byte. */
    fun wrap(platform: String, unixSeconds: Long, sealed: ByteArray): ByteArray = header(platform, unixSeconds).toByteArray(Charsets.US_ASCII) + sealed

    data class Parsed(val platform: String, val createdAtSeconds: Long, val sealed: ByteArray)

    /** Null when [bytes] isn't a `.hsb` file (no header, an unknown platform, or nothing after the header). */
    fun parse(bytes: ByteArray): Parsed? {
        val end = (0 until minOf(bytes.size, MAX_HEADER)).firstOrNull { bytes[it] == '\n'.code.toByte() } ?: return null
        val line = runCatching { String(bytes, 0, end, Charsets.US_ASCII) }.getOrNull() ?: return null
        val parts = line.split(' ')
        if (parts.size != 3 || parts[0] != MAGIC) return null
        val platform = parts[1].takeIf { it == ANDROID || it == IOS || it == WEB } ?: return null
        val seconds = parts[2].takeIf { it.isNotEmpty() && it.length <= 12 && it.all(Char::isDigit) }?.toLongOrNull() ?: return null
        if (bytes.size <= end + 1) return null
        return Parsed(platform, seconds, bytes.copyOfRange(end + 1, bytes.size))
    }

    /** The sealed blob for [plainJson], exactly as the server backup was made on Android (gzip, then sealed). */
    fun sealAndroid(keys: Vault.BackupKeys, plainJson: ByteArray): ByteArray = Vault.seal(keys.key, Vault.gzip(plainJson), androidContext(keys.lookup))

    /** A whole Android file for [plainJson], made at [unixSeconds]. */
    fun make(keys: Vault.BackupKeys, plainJson: ByteArray, unixSeconds: Long): ByteArray = wrap(ANDROID, unixSeconds, sealAndroid(keys, plainJson))

    sealed interface Opened {
        /** [json] is the backup's own JSON, as the platform in [platform] wrote it. */
        data class Ok(val platform: String, val createdAtSeconds: Long, val json: ByteArray) : Opened
        object NotABackup : Opened
        object WrongCode : Opened
    }

    /** Strips the header and opens the blob with [keys], whichever phone made it. */
    fun open(keys: Vault.BackupKeys, bytes: ByteArray): Opened {
        val p = parse(bytes) ?: return Opened.NotABackup
        val plain = openBlob(keys, p.sealed) ?: return Opened.WrongCode
        return Opened.Ok(p.platform, p.createdAtSeconds, plain)
    }

    /** A sealed blob from either platform (Android gzip first, then iPhone raw deflate). */
    fun openBlob(keys: Vault.BackupKeys, sealed: ByteArray): ByteArray? =
        Vault.open(keys.key, sealed, androidContext(keys.lookup))?.let { Vault.gunzip(it) }
            ?: Vault.open(keys.key, sealed, iosContext(keys.lookup))?.let { inflateRaw(it) }
            ?: Vault.open(keys.key, sealed, webContext(keys.lookup))?.let { Vault.gunzip(it) }

    /** Apple's `NSData.compressed(using: .zlib)` writes raw DEFLATE (no zlib header); a zlib-wrapped one is read too. */
    fun inflateRaw(b: ByteArray, max: Int = 64 * 1024 * 1024): ByteArray? {
        for (nowrap in listOf(true, false)) {
            val out = runCatching {
                val inf = java.util.zip.Inflater(nowrap)
                try {
                    inf.setInput(b)
                    val o = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024); var total = 0
                    while (!inf.finished()) {
                        val n = inf.inflate(buf)
                        if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                        total += n; if (total > max) return null
                        o.write(buf, 0, n)
                    }
                    if (inf.finished()) o.toByteArray() else null
                } finally { inf.end() }
            }.getOrNull()
            if (out != null) return out
        }
        return null
    }
}
