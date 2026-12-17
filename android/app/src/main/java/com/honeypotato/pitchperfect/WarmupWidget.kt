package com.honeypotato.pitchperfect

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.ComponentName
import java.time.ZoneId
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate

// Share just a drill title and weekly day count with the launcher.
internal fun refreshWarmup(context:Context){
    val manager=AppWidgetManager.getInstance(context)
    val ids=manager.getAppWidgetIds(ComponentName(context,WarmupWidget::class.java))
    if(ids.isNotEmpty()) WarmupWidget().onUpdate(context,manager,ids)
}

class WarmupWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids,content(context))
    }
    internal fun content(context:Context):RemoteViews{
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.honeypotato.pitchperfect.TRAIN"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val shortcut = PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val today=LocalDate.now()
        val index = Math.floorMod(today.toEpochDay().toInt(), campusDrills.size)
        val rounds=campusDrills[index].turns.size
        return RemoteViews(context.packageName, R.layout.warmup_widget).apply {
            setTextViewText(R.id.weekly_progress,"Warm up · $rounds rounds")
            setTextViewText(R.id.drill_title, campusDrills[index].title)
            setOnClickPendingIntent(R.id.open_drills, shortcut)
        }
    }
}
