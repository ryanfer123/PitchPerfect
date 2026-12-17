package com.honeypotato.pitchperfect

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal enum class BackupState { Guest, Syncing, Saved, Pending }

// Keep each owner's saved baseline and pending changes separate. The unqualified preference
// names are only the active view, because existing practice screens use them directly.
internal class BackupSync(
    private val app:Context,
    private val account:Account,
    private val onRestore:()->Unit,
    private val prefix:String=""
) {
    private val prefs=PracticeStores(app,prefix)
    private val cache=app.getSharedPreferences(prefix+"backup_cache_v1",Context.MODE_PRIVATE)
    private val ownerKeys=PipStore(app)
    private val writes=Mutex()
    private var active:String?=null
    private var events:Channel<Unit>?=null

    var state by mutableStateOf(BackupState.Guest)
        private set
    var revision by mutableIntStateOf(0)
        private set

    private fun cached(key:String):PracticeBackup?=cache.getString(key,null)?.let{
        runCatching{PracticeBackup.decode(JSONObject(it))}.getOrNull()
    }

    private fun display(value:PracticeBackup){
        if(value==prefs.snapshot())return
        prefs.restore(value)
        revision++
        if(prefix.isEmpty()){
            reschedulePipReminder(app)
            refreshWarmup(app)
        }
        onRestore()
    }

    private fun switch(user:String?):String {
        val key=ownerKeys.key(user)
        val previous=cache.getString("owner",null)
        val old=prefs.snapshot()
        val edit=cache.edit()
        if(previous!=key){
            if(previous!=null)edit.putString("local.$previous",old.encode().toString())
            val next=when {
                // In-place upgrade of an existing signed-in install, or the initial guest.
                previous==null -> old
                else -> cached("local.$key") ?: if(previous=="guest"){
                    // Preserve onboarding choices, but never claim guest drills or dates.
                    PracticeBackup(old.values.filterKeys { it !in setOf("event","eventDate","bestWords") })
                } else PracticeBackup()
            }
            display(next)
            edit.putString("owner",key)
        }
        // Record the initial view before the first read. If that read fails, subsequent
        // offline edits still survive process death and take precedence when retried.
        if(!cache.contains("base.$key"))edit.putString("base.$key",prefs.snapshot().encode().toString())
        edit.apply()
        active=user
        return key
    }

    fun start(scope:CoroutineScope,owners:StateFlow<String?>){
        scope.launch(Dispatchers.Main.immediate){
            owners.filterNotNull().collectLatest { value->
                val owner=value.ifBlank{null}
                val key=switch(owner)
                if(owner==null){
                    state=BackupState.Guest
                    return@collectLatest
                }
                val queue=Channel<Unit>(Channel.CONFLATED)
                events=queue
                val listener=SharedPreferences.OnSharedPreferenceChangeListener{store,field->
                    if(prefs.tracks(store,field) && account.email==owner){
                        state=BackupState.Syncing
                        queue.trySend(Unit)
                    }
                }
                prefs.watch(listener)
                try {
                    var backoff=3000L
                    while(currentCoroutineContext().isActive && account.email==owner){
                        val ok=sync(owner,key,listener)
                        if(ok){
                            backoff=3000L
                            queue.receive()
                        }else{
                            withTimeoutOrNull(backoff){queue.receive()}
                            backoff=(backoff*2).coerceAtMost(120000L)
                        }
                        // Coalesce multi-field edits and rapid changes to the weekly target.
                        delay(420)
                        queue.tryReceive()
                    }
                } finally {
                    prefs.stop(listener)
                    events=null
                    queue.close()
                }
            }
        }
    }

    private suspend fun sync(owner:String,key:String,listener:SharedPreferences.OnSharedPreferenceChangeListener?):Boolean =
        writes.withLock {
            if(account.email!=owner || active!=owner)return@withLock true
            val local=prefs.snapshot()
            val base=cached("base.$key") ?: local
            state=BackupState.Syncing
            val confirmed=try {
                account.syncBackup(owner,base,local)
            }catch(_:AccountError){
                state=BackupState.Pending
                return@withLock false
            }
            if(account.email!=owner || active!=owner)return@withLock true
            // A change can land while the request is in flight. Keep it visible, then send
            // another delta against the acknowledged snapshot rather than discarding it.
            val updated=prefs.snapshot().merge(local,confirmed)
            cache.edit().putString("base.$key",confirmed.encode().toString()).apply()
            if(listener!=null)prefs.stop(listener)
            try {display(updated)} finally {if(listener!=null)prefs.watch(listener)}
            if(updated!=confirmed){
                retry()
            }else state=BackupState.Saved
            true
        }

    fun retry(){
        events?.trySend(Unit)
    }

    suspend fun flushBeforeLogout()=withContext(Dispatchers.Main.immediate){
        val user=active ?: return@withContext
        val key=ownerKeys.key(user)
        // Offline sign-out remains possible. Unsent changes are also cached per user.
        if(state!=BackupState.Pending && prefs.snapshot()!=cached("base.$key"))sync(user,key,null)
        Unit
    }
}
