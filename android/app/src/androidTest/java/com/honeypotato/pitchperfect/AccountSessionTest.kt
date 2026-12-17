package com.honeypotato.pitchperfect

import android.content.Context
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.net.URL
import java.security.KeyStore
import java.security.cert.Certificate
import java.util.ArrayDeque
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

/**
 * Only the HTTPS connection is simulated. The account client still constructs requests,
 * decodes replies, encrypts sessions with Android Keystore and persists them on device.
 * Each test owns separate stores and a fresh key. No calls leave the process.
 */
class AccountSessionTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val id = "instrumented." + UUID.randomUUID()
    private val training = "$id.training"
    private val alias = "$id.session"
    private val email = "speaker@example.invalid"
    private val password = UUID.randomUUID().toString()
    private val pending = ArrayDeque<Reply>()

    private data class Reply(val path: String, val status: Int, val text: String)

    private class Connection(url: URL, private val reply: Reply) : HttpsURLConnection(url) {
        val body = ByteArrayOutputStream()
        override fun getOutputStream() = body
        override fun getResponseCode() = reply.status
        override fun getInputStream() = reply.text.byteInputStream()
        override fun getErrorStream() = reply.text.byteInputStream()
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getCipherSuite() = "fixture"
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    private val requests = mutableListOf<Connection>()
    private fun client() = Account(app, id, training, alias) { url ->
        val next = pending.pollFirst() ?: throw AssertionError("Unexpected request")
        assertEquals(next.path, url.file)
        Connection(url, next).also { requests.add(it) }
    }

    private fun loginReply(expired: Boolean = false): JSONObject = JSONObject()
        .put("user", JSONObject().put("email", email))
        .put("expires_in", if (expired) 0 else 3600)
        .put("access_token", UUID.randomUUID().toString())
        .put("refresh_token", UUID.randomUUID().toString())

    private val passwordPath = "/auth/v1/token?grant_type=password"
    private val refreshPath = "/auth/v1/token?grant_type=refresh_token"
    private val logoutPath = "/auth/v1/logout?scope=local"

    @After fun cleanUp() {
        app.deleteSharedPreferences(id)
        app.deleteSharedPreferences(training)
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (containsAlias(alias)) deleteEntry(alias)
        }
    }

    @Test fun backupRoundtripAndFailedWrite()=runBlocking {
        val path="/auth/v1/user"
        val table="/rest/v1/training_completions"
        val fresh=JSONObject().put("email",email).put("user_metadata",JSONObject())
        val local=PracticeBackup(mapOf("night" to true,"weeklyGoal" to 4),setOf("posture","pace"))
        val saved=local.copy(completed=local.completed+"viva")
        val response=JSONObject().put("email",email)
            .put("user_metadata",JSONObject().put(backupField,saved.encode()))
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        pending.add(Reply(path,200,fresh.toString()))
        pending.add(Reply("$table?select=activity",200,"""[{"activity":"viva"}]"""))
        pending.add(Reply(table,201,""))
        pending.add(Reply(path,503,"{}"))
        pending.add(Reply(path,200,fresh.toString()))
        pending.add(Reply("$table?select=activity",200,"""[{"activity":"viva"},{"activity":"pace"}]"""))
        pending.add(Reply(path,200,response.toString()))
        pending.add(Reply(path,200,response.toString()))
        val account=client()
        account.signIn(email,password)
        try{account.syncBackup("wrong@example.invalid",local,local);fail("Cross-account write")}catch(_:AccountError){}
        try{account.syncBackup(email,local,local);fail("Write rejected")}catch(_:AccountError){}
        assertEquals(email,account.email)
        assertEquals(saved,account.syncBackup(email,local,local))
        assertEquals("PUT",requests.last().requestMethod)
        val data=JSONObject(requests.last().body.toString("UTF-8")).getJSONObject("data")
        assertEquals(listOf(backupField),data.keys().asSequence().toList())
        assertEquals(saved,PracticeBackup.decode(data.getJSONObject(backupField)))
        assertEquals(saved,account.readBackup(email))
        assertTrue(pending.isEmpty())
    }

    @Test fun automaticBackupRestoresAndRetriesWithoutMixingAccounts()=runBlocking {
        val prefix="$id.auto."
        val practice=app.getSharedPreferences(prefix+"practice",Context.MODE_PRIVATE)
        val store=PracticeStores(app,prefix)
        val owner=MutableStateFlow<String?>("")
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val account=client()
        val sync=BackupSync(app,account,{},prefix)
        val cloud=PracticeBackup(mapOf("language" to "hi","weeklyGoal" to 4),setOf("voice","posture"))
        val changed=cloud.copy(values=cloud.values+("night" to true))
        val path="/auth/v1/user"
        val table="/rest/v1/training_completions?select=activity"
        fun reply(data:PracticeBackup)=Reply(path,200,JSONObject().put("email",email)
            .put("user_metadata",JSONObject().put(backupField,data.encode())).toString())
        suspend fun awaitState(check:()->Boolean)=withTimeout(8000){while(!check())delay(30)}
        try{
            val guest=PracticeBackup(mapOf("goal" to "Interview"),setOf("panel"))
            store.restore(guest)
            pending.add(Reply(passwordPath,200,loginReply().toString()))
            pending.add(reply(cloud))
            pending.add(Reply(table,200,"[]"))
            pending.add(Reply(path,503,"{}"))
            pending.add(reply(cloud))
            pending.add(Reply(table,200,"[]"))
            pending.add(reply(changed))
            pending.add(Reply(logoutPath,204,""))
            sync.start(scope,owner)
            awaitState{app.getSharedPreferences(prefix+"backup_cache_v1",Context.MODE_PRIVATE)
                .getString("owner",null)=="guest"}
            account.signIn(email,password)
            owner.value=email
            awaitState{sync.state==BackupState.Saved}
            assertEquals(cloud,store.snapshot())
            practice.edit().putBoolean("night",true).apply()
            awaitState{sync.state==BackupState.Pending}
            assertEquals(changed,store.snapshot())
            sync.retry()
            awaitState{sync.state==BackupState.Saved}
            assertEquals("PUT",requests.last().requestMethod)
            assertEquals(changed,PracticeBackup.decode(JSONObject(requests.last().body.toString("UTF-8"))
                .getJSONObject("data").getJSONObject(backupField)))
            account.signOut()
            owner.value=""
            awaitState{sync.state==BackupState.Guest}
            assertEquals(guest,store.snapshot())
            assertTrue(pending.isEmpty())
        }finally{
            scope.coroutineContext.job.cancelAndJoin()
            for(name in listOf("practice","training","pip_practice","backup_cache_v1"))
                app.deleteSharedPreferences(prefix+name)
        }
    }

    @Test fun profileSaveRestoreFailureAndAccountIsolation() = runBlocking {
        val profile=SpeakerProfile("Aditi",Portrait.Fox)
        val updated=JSONObject().put("email",email).put("user_metadata",profile.metadata())
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        pending.add(Reply("/auth/v1/user",200,updated.toString()))
        pending.add(Reply("/auth/v1/user",503,"{}"))
        pending.add(Reply("/auth/v1/logout?scope=local",200,"{}"))
        pending.add(Reply(passwordPath,200,loginReply().put("user",JSONObject().put("email","next@example.invalid")).toString()))
        val account=client()
        account.signIn(email,password)
        try{account.saveProfile("other@example.invalid",profile);fail("Wrong owner")}catch(_:AccountError){}
        account.saveProfile(email,profile)
        assertEquals("PUT",requests[1].requestMethod)
        val data=JSONObject(requests[1].body.toString("UTF-8")).getJSONObject("data")
        assertEquals(setOf("pitch_name","pitch_icon"),data.keys().asSequence().toSet())
        assertEquals(profile.name,data.getString("pitch_name"))
        assertEquals(profile.icon.name,data.getString("pitch_icon"))
        val restored=client()
        restored.restore()
        assertEquals(profile,restored.profile)
        try{restored.saveProfile(email,SpeakerProfile("Different"));fail("Server failure")}catch(_:AccountError){}
        assertEquals(profile,restored.profile)
        restored.signOut()
        assertEquals(SpeakerProfile(),restored.profile)
        restored.signIn("next@example.invalid",password)
        assertEquals(SpeakerProfile(),restored.profile)
        assertTrue(pending.isEmpty())
    }

    @Test fun signInRestoresEncryptedSessionAndSignsOut() = runBlocking {
        val session = loginReply()
        pending.add(Reply(passwordPath, 200, session.toString()))
        pending.add(Reply(logoutPath, 204, ""))
        val initial = client()
        initial.signIn("  $email  ", password)
        assertEquals(email, initial.email)
        val request = requests.single()
        assertEquals("POST", request.requestMethod)
        val fields = JSONObject(request.body.toString("UTF-8"))
        assertEquals(email, fields.getString("email"))
        assertTrue(fields.getString("password") == password)
        val stored = app.getSharedPreferences(id, Context.MODE_PRIVATE).all
        assertEquals(setOf("session"), stored.keys)
        val encrypted = stored.getValue("session").toString()
        assertTrue(encrypted.isNotBlank())
        for (value in listOf(email, password, session.getString("access_token"), session.getString("refresh_token"))) {
            assertFalse(encrypted.contains(value))
        }
        val restored = client()
        restored.restore()
        assertEquals(email, restored.email)
        restored.signOut()
        assertNull(restored.email)
        val fresh = client()
        fresh.restore()
        assertNull(fresh.email)
        assertTrue(pending.isEmpty())
    }

    @Test fun registrationWithoutSessionKeepsTheUserSignedOut() = runBlocking {
        pending.add(Reply("/auth/v1/signup", 200, JSONObject().put("email", email).toString()))
        val account = client()
        assertFalse(account.signUp(email, password))
        assertNull(account.email)
        val fresh = client()
        fresh.restore()
        assertNull(fresh.email)
    }

    @Test fun registrationWithSessionSignsInImmediately() = runBlocking {
        pending.add(Reply("/auth/v1/signup", 200, loginReply().toString()))
        val account = client()
        assertTrue(account.signUp(email, password))
        assertEquals(email, account.email)
        val fresh = client()
        fresh.restore()
        assertEquals(email, fresh.email)
    }

    @Test fun signupRejectsPartialAndMismatchedSessions() = runBlocking {
        val account = client()
        val wrong = loginReply().put("user", JSONObject().put("email", "wrong@example.invalid"))
        for (reply in listOf(wrong,loginReply().put("refresh_token", ""))) {
            pending.add(Reply("/auth/v1/signup",200,reply.toString()))
            assertTrue(runCatching { account.signUp(email,password) }.exceptionOrNull() is AccountError)
            assertNull(account.email)
            assertFalse(app.getSharedPreferences(id,0).contains("session"))
        }
        assertTrue(pending.isEmpty())
    }

    @Test fun resetCannotReplaceAnExistingSession() = runBlocking {
        val account = client()
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        account.signIn(email,password)
        assertTrue(runCatching { account.requestPasswordReset(email) }.exceptionOrNull() is AccountError)
        account.openPasswordReset(UUID.randomUUID().toString())
        assertNull(account.resetEmail)
        assertEquals(email, account.email)
        assertEquals(1, requests.size)
    }

    @Test fun expiredSessionRefreshesBeforeSyncAndPersistsNewSession() = runBlocking {
        val old = loginReply(expired = true)
        val renewed = loginReply()
        pending.add(Reply(passwordPath, 200, old.toString()))
        pending.add(Reply(refreshPath, 200, renewed.toString()))
        pending.add(Reply("/rest/v1/training_completions?select=activity", 200, """[{"activity":"viva"}]"""))
        pending.add(Reply(logoutPath, 204, ""))
        client().signIn(email, password)
        val account = client()
        account.restore()
        assertEquals(1, account.syncProgress())
        val refreshBody = JSONObject(requests[1].body.toString("UTF-8"))
        assertTrue(refreshBody.getString("refresh_token") == old.getString("refresh_token"))
        val bearer = "Bearer " + renewed.getString("access_token")
        assertTrue(requests[2].getRequestProperty("Authorization") == bearer)
        val restored = client()
        restored.restore()
        restored.signOut()
        assertTrue(requests.last().getRequestProperty("Authorization") == bearer)
        assertTrue(pending.isEmpty())
    }

    @Test fun guestDoesNotSendEventsAndFailedCompletionCanRetry() = runBlocking {
        val rpc="/rest/v1/rpc/practice_progress"
        val snapshot = """{"today":"2026-12-15","today_xp":0,"total":0,"streak":0,"best":0,"spoken":0,"activities":[],"days":[],"award":0}"""
        val account=client()
        var warnings=0
        val sync=RewardSync(this,account,{fail("No optimistic rewards")},{warnings++})
        sync.changeAccount()
        sync.start("pace")
        sync.finish("pace")
        assertTrue(requests.isEmpty())
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        pending.add(Reply(rpc,200,snapshot))
        pending.add(Reply(rpc,200,JSONObject().put("ticket",UUID.randomUUID().toString()).toString()))
        pending.add(Reply(rpc,503,"{}"))
        pending.add(Reply(rpc,200,JSONObject(snapshot).put("total",5).put("today_xp",5).put("award",5).toString()))
        pending.add(Reply(logoutPath,204,""))
        account.signIn(email,password)
        sync.changeAccount()
        coroutineContext.job.children.toList().joinAll()
        sync.start("pace")
        sync.finish("pace")
        coroutineContext.job.children.toList().joinAll()
        assertEquals(0,sync.stats?.totalXp)
        assertEquals(1,warnings)
        assertNotNull(sync.error)
        sync.refresh()
        coroutineContext.job.children.toList().joinAll()
        assertEquals(5,sync.stats?.totalXp)
        assertEquals(requests[3].body.toString(),requests[4].body.toString())
        account.signOut()
        assertNull(sync.stats)
        assertTrue(pending.isEmpty())
    }

    @Test fun creditsAreAccountScopedAndRestoredFromServer() = runBlocking {
        val rpc="/rest/v1/rpc/practice_progress"
        val ticket = UUID.randomUUID()
        val reply = """{"today":"2026-12-15","today_xp":10,"total":60,"streak":1,"best":4,"spoken":2,"activities":["pace"],"days":["2026-12-15"],"award":10}"""
        val account = client()
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        pending.add(Reply(rpc,200,JSONObject().put("ticket",ticket.toString()).toString()))
        pending.add(Reply(rpc,200,reply))
        pending.add(Reply(logoutPath,204,""))
        account.signIn(email,password)
        assertEquals(ticket, account.startActivityCredit(email,"answer"))
        val receipt = account.practiceProgress(email,Completion("answer",ticket,12,14))
        assertEquals(10,receipt.award)
        val body = JSONObject(requests[2].body.toString("UTF-8"))
        assertEquals(setOf("p_action","p_task","p_ticket","p_words","p_seconds"), body.keys().asSequence().toSet())
        assertEquals("finish",body.getString("p_action"))
        account.signOut()
        try { account.practiceProgress(email); fail("Signed-out read") } catch (_:AccountError) {}
        pending.add(Reply(passwordPath,200,loginReply().toString()))
        pending.add(Reply(rpc,200,JSONObject(reply).put("award",0).toString()))
        val fresh=client()
        fresh.signIn(email,password)
        val restored=fresh.practiceProgress(email)
        assertEquals(0,restored.award)
        assertEquals(receipt.stats,restored.stats)
        assertEquals(60,restored.stats.totalXp)
        assertEquals(4,restored.stats.bestStreak)
        assertTrue(pending.isEmpty())
    }

    @Test fun rejectedRefreshClearsTheExpiredSession() = runBlocking {
        pending.add(Reply(passwordPath, 200, loginReply(expired = true).toString()))
        pending.add(Reply(refreshPath, 400, "{}"))
        val account = client()
        account.signIn(email, password)
        try {
            account.syncProgress()
            fail("Refresh rejection must require a new sign-in")
        } catch (e: AccountError) {
            assertEquals("Please sign in again to sync.", e.message)
        }
        assertNull(account.email)
        val fresh = client()
        fresh.restore()
        assertNull(fresh.email)
    }

    @Test fun signInAndOutFromTheForm() = accountForm(false)
    @Test fun createAccountFromForm() = accountForm(true)

    @Test fun passwordResetRequestFromForm()=accountForm(false,true)

    @Test fun passwordRecoveryDoesNotSignInEvenAfterColdStart()=runBlocking {
        val code=UUID.randomUUID().toString()
        pending.add(Reply(resetLinkPath,200,"{}"))
        pending.add(Reply("/auth/v1/token?grant_type=pkce",200,loginReply().toString()))
        client().requestPasswordReset("  $email  ")
        val request=JSONObject(requests.first().body.toString("UTF-8"))
        assertFalse(request.has("create_user"))
        assertEquals("s256",request.getString("code_challenge_method"))
        assertEquals(email,request.getString("email"))
        assertFalse(request.has("password"))
        val url=android.net.Uri.parse(requests.first().url.toString())
        assertEquals(resetCallback,url.getQueryParameter("redirect_to"))
        val saved=app.getSharedPreferences(id,0)
        val record=saved.getString("passwordReset",null)!!
        val restored=client()
        restored.openPasswordReset(code)
        val exchange=JSONObject(requests.last().body.toString("UTF-8"))
        assertEquals(code,exchange.getString("auth_code"))
        val verifier=exchange.getString("code_verifier")
        assertFalse(record.contains(verifier))
        assertFalse(record.contains(email))
        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray())
        assertEquals(request.getString("code_challenge"),java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hash))
        assertFalse(saved.contains("passwordReset"))
        assertNull(restored.email)
        assertEquals(email, restored.resetEmail)
        assertFalse(saved.contains("session"))
        assertTrue(runCatching { restored.saveNewPassword("short") }.exceptionOrNull() is AccountError)
        pending.add(Reply("/auth/v1/user",200,JSONObject().put("email",email).toString()))
        restored.saveNewPassword(password)
        assertEquals("PUT",requests.last().requestMethod)
        val fields = JSONObject(requests.last().body.toString("UTF-8"))
        assertEquals(setOf("password"),fields.keys().asSequence().toSet())
        assertTrue(password == fields.getString("password"))
        assertNull(restored.resetEmail)
        assertTrue(runCatching { restored.saveNewPassword(password) }.exceptionOrNull() is AccountError)
        val fresh=client()
        fresh.restore()
        assertNull(fresh.email)
        assertTrue(pending.isEmpty())
    }

    @Test fun differentAccountAndMissingRequestAreRejected()=runBlocking {
        val subject=client()
        val code=UUID.randomUUID().toString()
        assertTrue(runCatching{subject.openPasswordReset(code)}.exceptionOrNull() is AccountError)
        assertTrue(requests.isEmpty())
        pending.add(Reply(resetLinkPath,200,"{}"))
        pending.add(Reply("/auth/v1/token?grant_type=pkce",200,loginReply().toString()))
        subject.requestPasswordReset("another@example.invalid")
        assertTrue(runCatching{subject.openPasswordReset(code)}.exceptionOrNull() is AccountError)
        assertNull(subject.email)
        assertFalse(app.getSharedPreferences(id,0).contains("session"))
    }

    @Test fun acceptsOnlyMatchingCallbacks(){
        val code=UUID.randomUUID().toString()
        val uri=android.net.Uri.parse("$resetCallback?code=$code")
        assertEquals(code,emailCode(uri))
        val intent=android.content.Intent(android.content.Intent.ACTION_VIEW,uri).setPackage(app.packageName)
        assertEquals(MainActivity::class.java.name,intent.resolveActivity(app.packageManager)?.className)
        for(bad in listOf("$uri&code=$code","$uri#error=x","$uri&error=expired","$resetCallback?code=x",
            "com.honeypotato.pitchperfect://auth/other?code=$code","https://auth/login?code=$code")){
            assertNull(emailCode(android.net.Uri.parse(bad)))
        }
    }

    private fun accountForm(signup: Boolean,link:Boolean=false) {

        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        fun elements(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo>{
            if(node==null)return emptyList()
            return listOf(node)+(0 until node.childCount).flatMap{elements(node.getChild(it))}
        }
        fun find(label:String,match:(AccessibilityNodeInfo)->Boolean={it.text?.toString()==label}):AccessibilityNodeInfo{
            val until=SystemClock.uptimeMillis()+6500
            do {
                elements(automation.rootInActiveWindow).firstOrNull{
                    it.packageName==app.packageName && match(it)
                }?.let{return it}
                SystemClock.sleep(110)
            }while(SystemClock.uptimeMillis()<until)
            error("Missing $label")
        }
        fun tap(label:String){
            var node=find(label)
            while(!node.isClickable)node=node.parent?:error("Missing action")
            assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        }
        fun fill(secret:Boolean,value:String){
            val node=find("editable input"){it.isEditable && it.isPassword==secret}
            val args=android.os.Bundle().apply{
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)
            }
            assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))
        }
        val account=client()
        if(link)pending.add(Reply(resetLinkPath,200,"{}"))
        else {
            pending.add(Reply(if (signup) "/auth/v1/signup" else passwordPath,200,loginReply().toString()))
            pending.add(Reply(logoutPath,204,""))
        }
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            scenario.onActivity{activity->activity.setContent{
                MaterialTheme(colorScheme=if(night) darkColorScheme(primary=gold,onSurface=cream)
                    else lightColorScheme(primary=ink,onSurface=ink)){
                    CompositionLocalProvider(LocalContentColor provides ink){
                        Welcome(false,account){}
                    }
                }
            }}
            find("Sign in")
            fill(false,email)
            if(link){
                tap("Forgot password?")
                assertTrue(requests.isEmpty())
                tap("Send reset link")
                find("If this account exists, open the reset link on this phone.")
                find(email)
                assertNull(account.email)
                assertEquals(1,requests.size)
                tap("Back to sign in")
                find("Sign in")
                return@use
            }
            if (signup) {
                tap("Create an account")
                find("Create account")
                fill(true, "short")
                tap("Create account")
                find("Use at least 8 characters for your password.")
                assertTrue(requests.isEmpty())
            }
            fill(true,password)
            tap(if (signup) "Create account" else "Sign in")
            find("Edit profile")
            assertEquals(1, requests.size)
            assertEquals(email,account.email)
            SystemClock.sleep(450)
            find(email)
            java.io.File(app.filesDir,"test-profile.png").outputStream().use{
                automation.takeScreenshot()?.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
            }
            tap("Sign out")
            find("Sign in")
            assertNull(account.email)
            assertTrue(pending.isEmpty())
        }
    }
}
