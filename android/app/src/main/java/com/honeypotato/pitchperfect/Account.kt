package com.honeypotato.pitchperfect

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AccountError(message: String, val rejected:Boolean=false) : Exception(message)

/** One client per activity. Rewards send only activity IDs and qualifying counts. */
class Account internal constructor(
    context: Context,
    accountStore: String,
    trainingStore: String,
    private val alias: String,
    private val connect: (URL) -> HttpsURLConnection
) {
    constructor(context: Context) : this(context, "account", "training", "pitchperfect.session.v1",
        { url -> url.openConnection() as HttpsURLConnection })

    private val app = context.applicationContext
    private val backupOwner=MutableStateFlow<String?>(null)
    private var backup:BackupSync?=null
    internal val backupState get()=backup?.state ?: BackupState.Guest
    internal val backupRevision get()=backup?.revision ?: 0

    internal fun enableBackup(scope:CoroutineScope,onRestore:()->Unit){
        check(backup==null)
        backup=BackupSync(app,this,onRestore).also{it.start(scope,backupOwner)}
    }

    internal fun retryBackup(){backup?.retry()}

    private val storage = context.getSharedPreferences(accountStore, Context.MODE_PRIVATE)
    private val training = context.getSharedPreferences(trainingStore, Context.MODE_PRIVATE)
    private val base = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val publicKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val lock = Mutex()
    private var session: JSONObject? = null
    var email by mutableStateOf<String?>(null)
        private set

    internal var profile by mutableStateOf(SpeakerProfile())
        private set

    // A password recovery exchange must never unlock progress or become a stored session.
    private var resetAccess: String? = null
    internal var resetEmail by mutableStateOf<String?>(null)
        private set

    internal fun cancelPasswordReset() {
        resetAccess = null
        resetEmail = null
    }

    // Session material is encrypted at rest. Passwords are never persisted.
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(spec)
            generateKey()
        }
    }

    private fun forget() {
        cancelPasswordReset()
        session = null
        profile = SpeakerProfile()
        email = null
        backupOwner.value=""
        storage.edit().clear().commit()
    }

    suspend fun restore() = withContext(Dispatchers.IO) {
        lock.withLock {
            val value = storage.getString("session", null) ?: run {
                backupOwner.value=""
                return@withLock
            }
            try {
                val json = decrypt(value,base)
                email = json.getString("email")
                session = json
                profile = json.speakerProfile()
                backupOwner.value=email
            } catch (_: Exception) {
                // Lost or invalidated device key. Require sign-in again.
                forget()
            }
        }
    }

    private fun decrypt(value:String,binding:String):JSONObject{
        val bytes=Base64.getDecoder().decode(value)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
        cipher.updateAAD(binding.toByteArray())
        return JSONObject(String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8))
    }

    private fun encrypt(json:JSONObject,binding:String):String{
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(binding.toByteArray())
        return Base64.getEncoder().encodeToString(cipher.iv+cipher.doFinal(json.toString().toByteArray()))
    }

    private fun persist(response: JSONObject, expectedEmail: String? = email) {
        val owner = response.optJSONObject("user")?.optString("email")
        if (owner.isNullOrBlank() || !owner.equals(expectedEmail, ignoreCase = true) ||
            response.optString("access_token").isBlank() || response.optString("refresh_token").isBlank()) {
            throw AccountError("Couldn’t start a session. Try signing in again.")
        }
        val json = JSONObject()
            .put("access", response.getString("access_token"))
            .put("refresh", response.getString("refresh_token"))
            .put("expires", response.optLong("expires_at", now() + response.optLong("expires_in", 0)))
            .put("email", response.getJSONObject("user").getString("email"))
        val user = response.getJSONObject("user")
        json.put("profile", user.speakerProfile("user_metadata").metadata())
        storeSession(json)
    }

    private fun storeSession(json: JSONObject) {
        val encrypted=encrypt(json,base)
        if (!storage.edit().putString("session", encrypted).remove("emailLink").remove("passwordReset").commit()) {
            throw AccountError("Couldn’t save your sign-in. Check your phone’s storage.")
        }
        cancelPasswordReset()
        session = json
        profile = json.speakerProfile()
        email = json.getString("email")
        backupOwner.value=email
    }

    private suspend fun <T> action(block: () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                block()
            } catch (e: AccountError) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                throw AccountError("Check your internet connection and try again.")
            } catch (_: Exception) {
                throw AccountError("Couldn’t complete that. Please try again.")
            }
        }
    }

    suspend fun signIn(email: String, password: String) = action {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        persist(JSONObject(request("/auth/v1/token?grant_type=password", body)), email.trim())
    }

    // Only the S256 challenge leaves the phone until the matching callback.
    // Keep the verifier encrypted through process death while the inbox is open.
    internal suspend fun requestPasswordReset(address:String)=action {
        if(session!=null)throw AccountError("You’re already signed in.")
        val encoder=Base64.getUrlEncoder().withoutPadding()
        val verifier=encoder.encodeToString(ByteArray(48).also{SecureRandom().nextBytes(it)})
        val challenge=encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val email=address.trim()
        val pending=JSONObject().put("email",email).put("verifier",verifier).put("issued",now())
        val encrypted=encrypt(pending,"$base/password-reset")
        val body=JSONObject().put("email",email)
            .put("code_challenge_method","s256").put("code_challenge",challenge)
        request(resetLinkPath,body)
        if(!storage.edit().remove("emailLink").putString("passwordReset",encrypted).commit())
            throw AccountError("Couldn’t save the reset request. Check your phone’s storage.")
    }

    internal suspend fun openPasswordReset(code:String)=action {
        if(session!=null)return@action
        val value=storage.getString("passwordReset",null) ?: throw AccountError(linkExpired)
        val pending=runCatching{decrypt(value,"$base/password-reset")}.getOrNull()
        if(pending==null || now()-pending.optLong("issued") !in 0L..3600L){
            storage.edit().remove("passwordReset").commit()
            throw AccountError(linkExpired)
        }
        val body=JSONObject().put("auth_code",code).put("code_verifier",pending.getString("verifier"))
        val result=JSONObject(request("/auth/v1/token?grant_type=pkce",body))
        storage.edit().remove("passwordReset").commit()
        val owner = pending.getString("email")
        if (!owner.equals(result.getJSONObject("user").getString("email"), true) ||
            result.optString("access_token").isBlank()) throw AccountError(linkExpired)
        resetAccess = result.getString("access_token")
        resetEmail = owner
    }

    internal suspend fun saveNewPassword(password: String) = action {
        if (session != null) throw AccountError("You’re already signed in.")
        if (password.length < 8) throw AccountError("Use at least 8 characters for your password.")
        val token = resetAccess ?: throw AccountError(linkExpired)
        val owner = resetEmail ?: throw AccountError(linkExpired)
        val response = JSONObject(request("/auth/v1/user", JSONObject().put("password", password), token, method = "PUT"))
        if (!owner.equals(response.optString("email"), true)) throw AccountError(linkExpired)
        cancelPasswordReset()
    }

    /** A successful status alone does not grant access to an account. */
    suspend fun signUp(email: String, password: String): Boolean = action {
        if (password.length < 8) throw AccountError("Use at least 8 characters for your password.")
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val result = JSONObject(request("/auth/v1/signup", body))
        if (result.optString("access_token").isBlank()) return@action false
        persist(result, email.trim())
        true
    }

    suspend fun signOut() {
        backup?.flushBeforeLogout()
        logout()
    }

    private suspend fun logout() = action {
        try {
            if (session != null) request("/auth/v1/logout?scope=local", JSONObject(), access())
        } catch (_: Exception) {
            // Always let the user sign out on a shared phone, even offline.
        } finally {
            forget()
        }
        Unit
    }

    private fun now() = System.currentTimeMillis() / 1000

    private fun access(): String {
        val current = session ?: throw AccountError("Sign in to sync your progress.")
        if (current.getLong("expires") <= now() + 60) {
            val body = JSONObject().put("refresh_token", current.getString("refresh"))
            persist(JSONObject(request("/auth/v1/token?grant_type=refresh_token", body)))
        }
        return session!!.getString("access")
    }

    internal suspend fun saveProfile(owner: String, draft: SpeakerProfile) = action {
        if (owner != email || !draft.valid) throw AccountError("Check your profile and try again.")
        val data = JSONObject().put("data", draft.metadata())
        val user = JSONObject(request("/auth/v1/user", data, access(), method = "PUT"))
        val saved = user.speakerProfile("user_metadata")
        if (owner != user.optString("email") || saved != draft)
            throw AccountError("Couldn’t confirm your changes. Please try again.")
        val updated = JSONObject(checkNotNull(session).toString()).put("profile", saved.metadata())
        storeSession(updated)
    }

    private fun checkedBackup(user:JSONObject,owner:String):PracticeBackup? {
        if(owner!=user.optString("email"))throw AccountError("Please sign in again.")
        val data=user.optJSONObject("user_metadata") ?: return null
        if(!data.has(backupField))return null
        return PracticeBackup.decode(data.getJSONObject(backupField))
    }

    internal suspend fun readBackup(owner:String)=action {
        if(owner!=email)throw AccountError("Please sign in again.")
        checkedBackup(JSONObject(request("/auth/v1/user",bearer=access())),owner)
    }

    internal suspend fun syncBackup(owner:String,base:PracticeBackup,local:PracticeBackup)=action {
        if(owner!=email)throw AccountError("Please sign in again.")
        val token=access()
        val remote=checkedBackup(JSONObject(request("/auth/v1/user",bearer=token)),owner)
        val merged=local.merge(base,remote)
        // Import checkmarks from older installs. Extra exercises are supported in v1 metadata.
        val table="/rest/v1/training_completions"
        val rows=JSONArray(request("$table?select=activity",bearer=token))
        val old=List(rows.length()){rows.getJSONObject(it).getString("activity")}.intersect(legacyDrills)
        val missing=merged.completed.intersect(legacyDrills)-old
        if(missing.isNotEmpty()){
            val insert=JSONArray()
            missing.forEach { insert.put(JSONObject().put("activity",it)) }
            request(table,insert,token)
        }
        val next=merged.copy(completed=merged.completed+old)
        if(remote!=next){
            val payload=JSONObject().put("data",JSONObject().put(backupField,next.encode()))
            val response=JSONObject(request("/auth/v1/user",payload,token,method="PUT"))
            if(checkedBackup(response,owner)!=next)throw AccountError("Couldn’t confirm the backup.")
        }
        next
    }

    private fun progress(user:String, data:JSONObject):JSONObject {
        if (email != user) throw AccountError("Please sign in again.")
        return JSONObject(request("/rest/v1/rpc/practice_progress", data, access()))
    }

    internal suspend fun startActivityCredit(user:String, task:String) = action {
        val result = progress(user, JSONObject().put("p_action","start").put("p_task",task))
        java.util.UUID.fromString(result.getString("ticket"))
    }

    internal suspend fun practiceProgress(user:String, completion:Completion? = null) = action {
        val body = JSONObject().put("p_action", if(completion == null) "read" else "finish")
        if (completion != null) {
            body.put("p_task",completion.task).put("p_ticket",completion.ticket.toString())
                .put("p_words",completion.words).put("p_seconds",completion.seconds)
        }
        progress(user,body).receipt()
    }

    /** Sync only when requested. A unique key makes retries and duplicate completions harmless. */
    suspend fun syncProgress(): Int = action {
        val token = access()
        val table = "/rest/v1/training_completions"
        val ids = legacyDrills
        fun completed() = training.getStringSet("completed", emptySet()).orEmpty().intersect(ids)
        val rows = JSONArray()
        completed().forEach { rows.put(JSONObject().put("activity", it)) }
        if (rows.length() > 0) request(table, rows, token)
        val saved = JSONArray(request("$table?select=activity", bearer = token))
        val merged = completed().toMutableSet()
        for (i in 0 until saved.length()) {
            val id = saved.getJSONObject(i).getString("activity")
            if (id in ids) merged.add(id)
        }
        val localOnly = training.getStringSet("completed", emptySet()).orEmpty() - ids
        if (!training.edit().putStringSet("completed", merged + localOnly).commit()) {
            throw AccountError("Couldn’t save your progress on this phone.")
        }
        merged.size
    }

    private fun request(path: String, body: Any? = null, bearer: String? = null, method: String = "POST"): String {
        if (!base.startsWith("https://") || publicKey.isBlank()) {
            throw AccountError("Accounts aren’t set up in this build. You can still practise as a guest.")
        }
        val connection = connect(URL(base + path))
        try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 8000
            connection.readTimeout = 12000
            connection.setRequestProperty("apikey", publicKey)
            connection.setRequestProperty("Accept", "application/json")
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                connection.requestMethod = method
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                if (body is JSONArray) connection.setRequestProperty("Prefer", "resolution=ignore-duplicates,return=minimal")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = connection.responseCode
            if (status in 200..299) return connection.inputStream.bufferedReader().use { it.readText() }
            val text = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val code = runCatching { JSONObject(text).optString("error_code") }.getOrNull()
            if (bearer != null && bearer == resetAccess && status == 401) {
                cancelPasswordReset()
                throw AccountError(linkExpired)
            }
            if ((bearer != null && status == 401) ||
                (path.endsWith("grant_type=refresh_token") && status in listOf(400, 401, 403))) {
                forget()
                throw AccountError("Please sign in again to sync.")
            }
            if(path.endsWith("grant_type=pkce") && status in listOf(400,401,403,422))
                throw AccountError(linkExpired)
            throw AccountError(accountMessage(status, code, path.endsWith("/signup")), rejected=status==400)
        } finally {
            connection.disconnect()
        }
    }
}

// Never display a raw server response, which might include personal data or debugging details.
internal fun accountMessage(status: Int, code: String?, signup: Boolean): String = when {
    code == "over_email_send_rate_limit" -> "Too many email requests. Wait before requesting another link."
    status == 429 -> "Too many attempts. Wait a few minutes and try again."
    code == "email_not_confirmed" -> "Try resetting your password to access this account."
    code == "same_password" -> "Choose a different password."
    code == "invalid_credentials" -> "Check your email and password and try again."
    code == "weak_password" -> "Choose a stronger password and try again."
    code == "email_address_invalid" -> "Check your email address and try again."
    code == "user_already_exists" || code == "email_exists" -> "Try signing in with this email."
    code == "email_address_not_authorized" -> "Email delivery is restricted for this address. You can still practise as a guest."
    code == "email_provider_disabled" -> "Email sign-up is currently unavailable. You can still practise as a guest."
    signup ->
        "We can’t create an account with that email right now. You can still practise as a guest."
    else -> "Can’t reach your account right now. Try again later."
}
