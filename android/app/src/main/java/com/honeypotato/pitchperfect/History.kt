package com.honeypotato.pitchperfect

import android.content.Context
import org.json.JSONArray

class History(private val context: Context) {
    private val prefs=context.getSharedPreferences("practice",Context.MODE_PRIVATE)
    fun read():List<Report>{
        val rows=JSONArray(prefs.getString("history","[]")!!)
        return List(rows.length()){ i ->
            val row=rows.getJSONArray(i)
            val cues=row.getJSONArray(4)
            Report(row.getString(0),row.getInt(1),row.getInt(2),List(cues.length()){ j ->
                val event=cues.getJSONArray(j)
                Moment(event.getInt(0),event.getString(1),event.getString(2))
            },row.getBoolean(3),question=row.optString(5,""),limit=row.optInt(6,900),target=row.optInt(7,175), date=row.optLong(8,0L),
                voiceFade=row.opt(9) as? Boolean,postureObserved=row.optBoolean(10,false))
        }
    }
    fun save(history:List<Report>){
        val rows=JSONArray()
        history.take(10).forEach { report ->
            val cues=JSONArray()
            report.events.forEach { cues.put(JSONArray().put(it.at).put(it.label).put(it.tip)) }
            rows.put(JSONArray().put(report.topic).put(report.duration).put(report.words).put(report.voice).put(cues).put(report.question).put(report.limit).put(report.target).put(report.date)
                .put(report.voiceFade ?: org.json.JSONObject.NULL).put(report.postureObserved))
        }
        prefs.edit().putString("history",rows.toString()).apply()
        refreshWarmup(context)
    }
}
