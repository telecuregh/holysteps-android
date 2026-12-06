package com.holysteps.app.logic

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.holysteps.app.data.CryptoRetry
import com.holysteps.app.data.UnreadableCopy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.KeyStoreException
import java.security.ProviderException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.IllegalBlockSizeException

/** The part of the on-phone encryption that doesn't need the Keystore: when to try again, and getting data back after a bad moment. */
class CryptoRetryTest {

    // ── What counts as "can't be fixed by waiting" ──────────────────────────

    @Test fun dataThatDoesntMatchTheKeyIsPermanent() {
        assertTrue(CryptoRetry.isPermanent(AEADBadTagException("Tag mismatch")))
        assertTrue(CryptoRetry.isPermanent(BadPaddingException("bad")))
        assertTrue(CryptoRetry.isPermanent(IllegalBlockSizeException("size")))
        assertTrue(CryptoRetry.isPermanent(RuntimeException("wrapped", AEADBadTagException("Tag mismatch"))))
    }

    @Test fun keystoreTroubleMayPass() {
        assertFalse(CryptoRetry.isPermanent(ProviderException("Keystore not ready")))
        assertFalse(CryptoRetry.isPermanent(KeyStoreException("Keystore operation failed")))
        assertFalse(CryptoRetry.isPermanent(IllegalStateException("The saved key couldn't be loaded.")))
        assertFalse(CryptoRetry.isPermanent(IOException("disk")))
    }

    @Test fun aLoopOfCausesDoesNotHang() {
        val a = RuntimeException("a"); val b = RuntimeException("b")
        a.initCause(b); b.initCause(a)
        assertFalse(CryptoRetry.isPermanent(a))
    }

    // ── Trying again ────────────────────────────────────────────────────────

    @Test fun aWorkingFirstTryIsNotRepeated() {
        var calls = 0; val sleeps = mutableListOf<Long>()
        val r = CryptoRetry.attempt(longArrayOf(0, 250, 700), sleep = { sleeps += it }) { calls++; "ok" }
        assertEquals("ok", r); assertEquals(1, calls); assertTrue(sleeps.isEmpty())
    }

    @Test fun aBriefHiccupIsWaitedOut() {
        var calls = 0; var resets = 0; val sleeps = mutableListOf<Long>()
        val r = CryptoRetry.attempt(longArrayOf(0, 250, 700), reset = { resets++ }, sleep = { sleeps += it }) {
            if (++calls < 3) throw ProviderException("Keystore not ready")
            "opened"
        }
        assertEquals("opened", r)
        assertEquals(3, calls)
        assertEquals(2, resets)              // the cached key is dropped before each new try
        assertEquals(listOf(250L), sleeps)   // the first retry is immediate
    }

    @Test fun whenEveryTryFailsTheLastFailureIsThrown() {
        var calls = 0; var resets = 0; val sleeps = mutableListOf<Long>()
        val thrown = try {
            CryptoRetry.attempt(longArrayOf(0, 250, 700), reset = { resets++ }, sleep = { sleeps += it }) { throw ProviderException("try ${++calls}") }
            null
        } catch (e: ProviderException) { e }
        assertNotNull(thrown)
        assertEquals("try 4", thrown!!.message)
        assertEquals(4, calls)
        assertEquals(3, resets)
        assertEquals(listOf(250L, 700L), sleeps)
    }

    @Test fun aFailureThatCantPassIsNotRetried() {
        var calls = 0; var resets = 0
        try {
            CryptoRetry.attempt(longArrayOf(0, 250, 700), reset = { resets++ }, sleep = { fail("must not wait") }) { calls++; throw AEADBadTagException("Tag mismatch") }
            fail("should have thrown")
        } catch (e: AEADBadTagException) { /* expected */ }
        assertEquals(1, calls); assertEquals(0, resets)
    }

    // ── Getting the data back ───────────────────────────────────────────────

    @Test fun mergingAddsWhatIsMissingAndKeepsWhatIsNew() {
        val name = stringPreferencesKey("name"); val streak = intPreferencesKey("streak")
        val onboarded = booleanPreferencesKey("onboarded"); val tags = stringSetPreferencesKey("tags")
        val into = mutablePreferencesOf(name to "New name", onboarded to true)
        val old = preferencesOf(name to "Old name", streak to 41, onboarded to false, tags to setOf("a", "b"))
        UnreadableCopy.mergeMissing(into, old)
        assertEquals("New name", into[name])         // typed since the trouble: wins
        assertEquals(true, into[onboarded])
        assertEquals(41, into[streak])               // only the old copy had it
        assertEquals(setOf("a", "b"), into[tags])
    }

    @Test fun keepOnlyKeepsTheFirstCopy() {
        val dir = Files.createTempDirectory("hs-keep").toFile()
        try {
            val store = File(dir, "main.preferences_pb")
            store.writeBytes(byteArrayOf(1, 2, 3))
            UnreadableCopy.keep(store)
            assertArrayEquals(byteArrayOf(1, 2, 3), UnreadableCopy.fileFor(store).readBytes())
            store.writeBytes(byteArrayOf(9, 9, 9, 9))
            UnreadableCopy.keep(store)                // a later failure must not replace the first, better copy
            assertArrayEquals(byteArrayOf(1, 2, 3), UnreadableCopy.fileFor(store).readBytes())
        } finally { dir.deleteRecursively() }
    }

    @Test fun keepIgnoresMissingEmptyAndHugeFiles() {
        val dir = Files.createTempDirectory("hs-keep2").toFile()
        try {
            val missing = File(dir, "none.preferences_pb"); UnreadableCopy.keep(missing)
            assertFalse(UnreadableCopy.fileFor(missing).exists())
            val empty = File(dir, "empty.preferences_pb").apply { writeBytes(ByteArray(0)) }; UnreadableCopy.keep(empty)
            assertFalse(UnreadableCopy.fileFor(empty).exists())
            val huge = File(dir, "huge.preferences_pb").apply { writeBytes(ByteArray(9 * 1024 * 1024)) }; UnreadableCopy.keep(huge)
            assertFalse(UnreadableCopy.fileFor(huge).exists())
        } finally { dir.deleteRecursively() }
    }

    private fun newStore(dir: File, scope: CoroutineScope): Pair<DataStore<Preferences>, File> {
        val file = File(dir, "main.preferences_pb")
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }) to file
    }

    private fun waitUntil(check: () -> Boolean) = runBlocking {
        withTimeout(10_000) { while (!check()) delay(25) }
    }

    @Test fun aKeptCopyThatOpensComesBackAndIsRemoved() {
        val dir = Files.createTempDirectory("hs-recover").toFile()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val (store, file) = newStore(dir, scope)
            val name = stringPreferencesKey("name"); val streak = intPreferencesKey("streak")
            runBlocking { store.edit { it[name] = "New name" } }    // the person carried on after the trouble

            // The copy kept earlier: plain here, since a sealed one needs the phone's Keystore to open.
            val old = Buffer()
            runBlocking { PreferencesSerializer.writeTo(preferencesOf(name to "Old name", streak to 41), old) }
            UnreadableCopy.fileFor(file).writeBytes(old.readByteArray())

            UnreadableCopy.recoverInto(store, file, scope)
            waitUntil { !UnreadableCopy.fileFor(file).exists() }

            val now = runBlocking { store.data.first() }
            assertEquals("New name", now[name])
            assertEquals(41, now[streak])
        } finally { scope.cancel(); dir.deleteRecursively() }
    }

    @Test fun aKeptCopyThatCanNeverOpenIsDeleted() {
        val dir = Files.createTempDirectory("hs-junk").toFile()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val (store, file) = newStore(dir, scope)
            val streak = intPreferencesKey("streak")
            runBlocking { store.edit { it[streak] = 7 } }
            UnreadableCopy.fileFor(file).writeBytes("this is not a settings file".toByteArray())

            UnreadableCopy.recoverInto(store, file, scope)
            waitUntil { !UnreadableCopy.fileFor(file).exists() }

            assertEquals(7, runBlocking { store.data.first() }[streak])
        } finally { scope.cancel(); dir.deleteRecursively() }
    }

    @Test fun nothingHappensWhenThereIsNoKeptCopy() {
        val dir = Files.createTempDirectory("hs-none").toFile()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val (store, file) = newStore(dir, scope)
            UnreadableCopy.recoverInto(store, file, scope)
            assertFalse(UnreadableCopy.fileFor(file).exists())
            assertTrue(runBlocking { store.data.first() }.asMap().isEmpty())
        } finally { scope.cancel(); dir.deleteRecursively() }
    }
}
