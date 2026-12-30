package com.holysteps.app

import com.holysteps.app.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class UpdateBackupTest {
    private val code = Vault.newRecoveryCode()
    private fun snapshot() = JSONObject().put("v", 1).put("createdAt", 1234000L)
        .put("main", JSONObject().put("step_goal", org.json.JSONArray().put("i").put(5000)))
        .put("shared", JSONObject())
    private fun pack(s: JSONObject = snapshot()) = OwnBackupFile.make(Vault.backupKeys(code), s.toString().toByteArray(), 1234L)
    @Test fun validReadBack() {
        val file = pack()
        assertTrue(Backup.verifiedUpdateFile(file, file.copyOf(), code))
    }
    @Test fun wrongCodeMustNotRecommendReinstall() {
        val file = pack()
        assertFalse(Backup.verifiedUpdateFile(file, file, Vault.newRecoveryCode()))
    }
    @Test fun staleOrTruncatedReadBackIsNotSuccess() {
        val file = pack()
        assertFalse(Backup.verifiedUpdateFile(file, pack(snapshot().put("createdAt", 100L)), code))
        assertFalse(Backup.verifiedUpdateFile(file, file.copyOf(10), code))
    }
    @Test fun emptyOrExcludedRecordsDoNotRecommendReinstall() {
        for (json in listOf(snapshot().put("main", JSONObject()), snapshot().put("cycleLeftOut",true), JSONObject())) {
            val file=pack(json)
            assertFalse(Backup.verifiedUpdateFile(file,file,code))
        }
    }
}
