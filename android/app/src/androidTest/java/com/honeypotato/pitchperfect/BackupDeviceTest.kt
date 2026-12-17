package com.honeypotato.pitchperfect

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

private fun Context.cleanBackupFixtures(prefix:String){
    for(name in listOf("training","practice","pip_practice","backup_cache_v1"))deleteSharedPreferences(prefix+name)
}

class BackupDeviceTest {
    private val app=InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix="isolated."+UUID.randomUUID()+"."

    @After fun clean(){app.cleanBackupFixtures(prefix)}

    @Test fun installRoundtripAndDataMinimisation(){
        val training=app.getSharedPreferences(prefix+"training",Context.MODE_PRIVATE)
        val practice=app.getSharedPreferences(prefix+"practice",Context.MODE_PRIVATE)
        val reminders=app.getSharedPreferences(prefix+"pip_practice",Context.MODE_PRIVATE)
        training.edit().putInt("weeklyGoal",4).putString("event","Pitch").putString("eventDate","2027-04-05")
            .putStringSet("completed",setOf("posture","pace","panel")).putInt("bestWords",24).apply()
        practice.edit().putString("pipFocus","Clarity").putInt("seconds",150).putInt("pace",175)
            .putBoolean("headphones",true).putBoolean("night",false).putBoolean("camera",false)
            .putString("language","mr").putString("voiceLanguage","hi").putBoolean("speakFeedback",true)
            .putString("goal","Viva").putString("history","excluded").putBoolean("welcomed",true)
            .putStringSet("ignoredWords",setOf("private")).apply()
        reminders.edit().putInt("hour",19).putString("last","2026-12-15").apply()
        val original=PracticeStores(app,prefix).snapshot()
        val payload=original.encode().toString()
        assertFalse(payload.contains("history") || payload.contains("ignoredWords") ||
            payload.contains("welcomed") || payload.contains("last"))
        assertEquals(15,original.values.size)
        training.edit().clear().apply()
        practice.edit().clear().putString("history","new device").apply()
        reminders.edit().clear().apply()
        val restored=PracticeStores(app,prefix)
        restored.restore(PracticeBackup.decode(JSONObject(payload)))
        assertEquals(original,restored.snapshot())
        assertEquals("new device",practice.getString("history",null))
        assertEquals(setOf("posture","pace","panel"),training.getStringSet("completed",null))
        assertEquals("Clarity",practice.getString("pipFocus",null))
        assertEquals(19,reminders.getInt("hour",-1))
    }
}

// This opt-in smoke test reads the signed-in user's existing backup through the normal app
// client. Only a fresh, isolated namespace receives restored preferences. It never signs out.
class BackupLiveRestoreCheck {
    @Test fun restoreIntoEmptyStores()=runBlocking {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("verifyExistingBackup")=="true")
        val app=InstrumentationRegistry.getInstrumentation().targetContext
        val prefix="isolated."+UUID.randomUUID()+"."
        try{
            val client=Account(app)
            client.restore()
            val owner=checkNotNull(client.email){"Sign in first"}
            val remote=checkNotNull(client.readBackup(owner)){"Waiting for the first backup"}
            val blank=PracticeStores(app,prefix)
            assertEquals(PracticeBackup(),blank.snapshot())
            blank.restore(remote)
            val restored=blank.snapshot()
            val original=PracticeStores(app).snapshot()
            assertTrue("Restored settings should match the phone",restored.values==original.values)
            assertTrue("Restored drills should match the phone",restored.completed==original.completed)
            assertTrue("Restored snapshot should match the server",restored==remote)
        }finally{app.cleanBackupFixtures(prefix)}
    }
}
