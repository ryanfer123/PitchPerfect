package com.honeypotato.pitchperfect

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal const val backupField = "pitch_backup_v1"

// Only these preferences may cross the device boundary. Never serialize a preference store.
internal val legacyDrills = setOf("placement","viva","sparring","extempore","pitch","clarity","pace","prompter")
private val knownDrills = legacyDrills + setOf("voice","posture","panel","words","keywords")
private val languages = setOf("en","hi","mr","ta")
private val modes = setOf("Viva","Interview","Pitch")
private val practiceKeys = setOf("goal","pipFocus","seconds","pace","headphones","camera","night",
    "language","voiceLanguage","speakFeedback")
private val trainingKeys = setOf("weeklyGoal","bestWords","event","eventDate")
private val keys = practiceKeys + trainingKeys + "hour"

private fun validSetting(key:String,value:Any?):Boolean=when(key){
    "goal","event" -> value is String && value in modes
    "pipFocus" -> value is String && Focus.entries.any { it.name==value }
    "seconds" -> value is Int && value in 15..300
    "pace" -> value is Int && value in 80..300
    "headphones","camera","night","speakFeedback" -> value is Boolean
    "language","voiceLanguage" -> value is String && value in languages
    "weeklyGoal" -> value is Int && value in 1..7
    "bestWords" -> value is Int && value in 0..100000
    "hour" -> value is Int && value in setOf(-1,8,16,19)
    "eventDate" -> value is String && value.length==10 && runCatching{LocalDate.parse(value)}.isSuccess
    else -> false
}

internal data class PracticeBackup(
    val values:Map<String,Any> = emptyMap(),
    val completed:Set<String> = emptySet()
){
    companion object {
        fun read(field:(String)->Any?,completed:Collection<String>):PracticeBackup {
            val settings=mutableMapOf<String,Any>()
            for(key in keys){
                val value=field(key) ?: continue
                if(validSetting(key,value)) settings[key]=value
            }
            if("event" !in settings || "eventDate" !in settings){
                settings.remove("event")
                settings.remove("eventDate")
            }
            return PracticeBackup(settings,completed.intersect(knownDrills))
        }

        fun decode(data:JSONObject):PracticeBackup {
            val list=data.optJSONArray("completed") ?: JSONArray()
            return read(data::opt,List(list.length()){list.optString(it)})
        }
    }

    fun encode():JSONObject = JSONObject(values).put("completed",JSONArray(completed.sorted()))

    // Rebase only actual edits onto the latest server settings, including explicit event removal.
    // A blank install has no edits, even if onboarding has populated local defaults.
    fun merge(base:PracticeBackup,remote:PracticeBackup?):PracticeBackup {
        if(remote==null)return this
        val fields=remote.values.toMutableMap()
        val eventChanged=listOf("event","eventDate").any{values[it]!=base.values[it]}
        for(key in keys){
            if(values[key]==base.values[key] && !(eventChanged && key in setOf("event","eventDate")))continue
            val new=values[key]
            if(new==null)fields.remove(key) else fields[key]=new
        }
        val best=listOfNotNull(values["bestWords"] as? Int,remote.values["bestWords"] as? Int).maxOrNull()
        if(best!=null)fields["bestWords"]=best
        return PracticeBackup(fields,completed+remote.completed)
    }
}

internal class PracticeStores(private val context: Context, private val prefix:String=""){
    private fun prefs(name:String)=context.getSharedPreferences(prefix+name,Context.MODE_PRIVATE)
    private val practice=prefs("practice")
    private val training=prefs("training")
    private val reminders=prefs("pip_practice")
    private val fields=mapOf(practice to practiceKeys,training to trainingKeys,reminders to setOf("hour"))
    private val tracked=fields.flatMap { (prefs,names)->names.map{it to prefs} }.toMap()

    fun snapshot():PracticeBackup{
        val approved=mutableMapOf<String,Any>()
        for((prefs,names) in fields){
            val values=prefs.all
            for(key in names)values[key]?.let{approved[key]=it}
        }
        return PracticeBackup.read(approved::get,training.getStringSet("completed",null).orEmpty())
    }

    fun restore(saved:PracticeBackup){
        for((prefs,names) in fields){
            val edit=prefs.edit()
            for(key in names)when(val value=saved.values[key]){
                is Boolean->edit.putBoolean(key,value)
                is String->edit.putString(key,value)
                is Int->edit.putInt(key,value)
                null->edit.remove(key)
            }
            if(prefs==training)edit.putStringSet("completed",saved.completed)
            edit.apply()
        }
    }

    fun tracks(prefs:SharedPreferences,key:String?)=
        key==null || tracked[key]==prefs || (prefs==training && key=="completed")

    fun watch(listener:SharedPreferences.OnSharedPreferenceChangeListener)=
        fields.keys.forEach { it.registerOnSharedPreferenceChangeListener(listener) }

    fun stop(listener:SharedPreferences.OnSharedPreferenceChangeListener)=
        fields.keys.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) }
}
