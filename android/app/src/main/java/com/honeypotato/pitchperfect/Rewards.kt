package com.honeypotato.pitchperfect

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.json.JSONObject

internal val rewardsZone: ZoneId = ZoneId.of("Asia/Kolkata")

internal data class RewardStats(
    val todayXp: Int, val totalXp: Int, val streak: Int, val bestStreak: Int,
    val activeToday: Boolean, val days: Set<String>,
    val today: LocalDate, val activities: Set<String>, val spokenCount: Int
) {
    val dailyGoal get() = 20
    val dailyCap get() = 50
    val goalReached get() = todayXp >= dailyGoal
}

internal data class Receipt(val stats: RewardStats, val award: Int)
internal fun JSONObject.receipt(): Receipt {
    fun strings(key: String) = getJSONArray(key).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
    val date = LocalDate.parse(getString("today"))
    val days = strings("days")
    val stats = RewardStats(getInt("today_xp"), getInt("total"), getInt("streak"), getInt("best"),
        date.toString() in days, days, date, strings("activities"), getInt("spoken"))
    return Receipt(stats, getInt("award"))
}

internal val paidDrills = campusDrills.map { it.id }.toSet() + setOf("panel","words","prompter")
internal fun Report.qualifiesForCredit(interrupted:Boolean) =
    !interrupted && voice && duration >= 100 && words >= 5

internal data class Completion(val task:String, val ticket:UUID, val words:Int?=null, val seconds:Int?=null)

// No durable XP or points are computed here. Only confirmed server receipts may update the UI.
internal class RewardSync(
    private val scope: CoroutineScope,
    private val account: Account,
    private val celebrate:(Int)->Unit,
    private val warn:()->Unit
) {
    private var owner:String? = null
    private var snapshot by mutableStateOf<RewardStats?>(null)
    val stats get() = snapshot.takeIf { owner != null && owner == account.email }
    var error by mutableStateOf<String?>(null)
        private set
    private val writes = Mutex()
    private val pending = mutableListOf<Completion>()
    private val tickets = mutableMapOf<String,Deferred<UUID?>>()

    fun changeAccount() {
        owner = account.email
        snapshot = null
        error = null
        pending.clear()
        tickets.clear()
        refresh()
    }

    fun start(task:String) {
        val user = account.email ?: return
        if (owner != user || (task != "answer" && task !in paidDrills)) return
        tickets[task] = scope.async {
            try { account.startActivityCredit(user, task) }
            catch (_:AccountError) { null }
        }
    }

    fun finish(task:String, report:Report?=null) {
        val user = account.email ?: return
        val handle = tickets.remove(task) ?: return
        scope.launch {
            val ticket = handle.await()
            if (owner != user || account.email != user) return@launch
            if (ticket == null) {
                warn()
                return@launch
            }
            pending.add(Completion(task, ticket, report?.words, report?.duration?.div(10)))
            sync(user, true)
        }
    }

    fun refresh() {
        val user = account.email ?: return
        if (owner == user) scope.launch { sync(user, false) }
    }

    private suspend fun sync(user:String, finished:Boolean) = writes.withLock {
        if (owner != user || account.email != user) return@withLock
        error = null
        try {
            do {
                val event = pending.firstOrNull()
                val result = account.practiceProgress(user,event)
                if (owner != user || account.email != user) return@withLock
                if (event != null) pending.remove(event)
                snapshot = result.stats
                if (result.award > 0 && finished) celebrate(result.award)
            } while (pending.isNotEmpty())
        } catch (e:AccountError) {
            if (owner == user && account.email == user) {
                if (e.rejected && pending.isNotEmpty()) pending.removeAt(0)
                error = if (pending.isEmpty()) "Couldn’t refresh progress." else "Your latest activity hasn’t synced yet."
                if (finished) warn()
            }
        }
    }
}
