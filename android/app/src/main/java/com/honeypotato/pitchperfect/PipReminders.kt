package com.honeypotato.pitchperfect

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.ZonedDateTime

private const val channel = "pip_practice"
private const val reminderId = 712
private const val off = -1
private val times = linkedMapOf(off to "Off", 8 to "8 am", 16 to "4 pm", 19 to "7 pm")

private fun Context.reminderPrefs() = getSharedPreferences(channel, Context.MODE_PRIVATE)

internal fun nextPipTime(now: ZonedDateTime, hour: Int): ZonedDateTime? {
    if (hour == off || hour !in times) return null
    val today = now.toLocalDate().atTime(hour, 0).atZone(now.zone)
    return if (today.isAfter(now)) today else today.plusDays(1)
}

internal fun shouldNudge(now: ZonedDateTime, hour: Int, last: String?, days: Set<String>, records: List<Report>): Boolean {
    val today = now.toLocalDate()
    // Drop delayed alarms outside the chosen window, including overnight.
    if (hour == off || hour !in times || now.hour !in hour..hour+1 || today.toString() == last) return false
    return today !in weekDays(days, records, today, now.zone)
}

private fun Context.allowedToNotify(): Boolean {
    val manager = getSystemService(NotificationManager::class.java) ?: return false
    return (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
}

// One local wall-clock alarm at a time. Re-arm at launch after a reboot.
internal fun reschedulePipReminder(context: Context) {
    val hour = context.reminderPrefs().getInt("hour", off)
    val scheduler = context.getSystemService(AlarmManager::class.java) ?: return
    val next = nextPipTime(ZonedDateTime.now(), hour)
    val enabled = next != null && context.allowedToNotify()
    val operation = PendingIntent.getBroadcast(context, reminderId,
        Intent(context, PipReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or (if (enabled) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE))
    if (operation == null) return
    if (!enabled) {
        scheduler.cancel(operation)
        return
    }
    scheduler.setWindow(AlarmManager.RTC, next.toInstant().toEpochMilli(), 30 * 60_000L, operation)
}

class PipReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.reminderPrefs()
        val hour = prefs.getInt("hour", off)
        if (hour == off || !context.allowedToNotify()) return
        reschedulePipReminder(context)
        val now = ZonedDateTime.now()
        val days = context.getSharedPreferences("training", Context.MODE_PRIVATE).getStringSet("days", null).orEmpty()
        if (!shouldNudge(now, hour, prefs.getString("last", null), days, History(context).read())) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(channel, "Pip practice reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java).apply {
            action = "com.honeypotato.pitchperfect.TRAIN"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val shortcut = PendingIntent.getActivity(context, reminderId, open, PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.pip_notice)
            .setContentTitle("Ready for a quick warm-up?")
            .setContentText("Pip has a speaking drill for you.")
            .setContentIntent(shortcut).setAutoCancel(true)
            .setTimeoutAfter(2 * 60 * 60_000L)
            .build()
        try {
            manager.notify(reminderId, note)
            prefs.edit().putString("last", now.toLocalDate().toString()).apply()
        } catch (_: SecurityException) {
            // The user revoked permission between checking and posting.
        }
    }
}

@Composable internal fun PipReminders() {
    val context = LocalContext.current
    var saved by remember { mutableIntStateOf(context.reminderPrefs().getInt("hour", off)) }
    var choice by rememberSaveable { mutableIntStateOf(saved) }
    var show by rememberSaveable { mutableStateOf(false) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    fun save(value: Int) {
        val denied = value != off && !context.allowedToNotify()
        if(denied){
            blocked=true
            show=true
            return
        }
        saved=value
        context.reminderPrefs().edit().putInt("hour", saved).apply()
        reschedulePipReminder(context)
        if (saved == off) context.getSystemService(NotificationManager::class.java)?.cancel(reminderId)
        blocked=false
        show=false
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        save(choice)
    }
    SettingRow(uiLabel("Pip reminders"), "panel", if (saved != off && !context.allowedToNotify()) uiLabel("Paused") else uiLabel(times[saved]?:"Off")) {
        choice = saved
        blocked = false
        show = true
    }
    if(show) ReminderEditor(choice,blocked,select={choice=it;blocked=false},close={show=false},
        settings={
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
        },save={
            if(choice!=off && Build.VERSION.SDK_INT>=33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                request.launch(Manifest.permission.POST_NOTIFICATIONS)
            else save(choice)
        })
}

internal fun reminderTip(hour:Int):String=when(hour){
    8 -> "I’ll check in around 8 am for a morning warm-up."
    16 -> "I’ll check in around 4 pm for a quick practice break."
    19 -> "I’ll check in around 7 pm for an evening drill."
    else -> "Reminders are off. You can practise whenever you like."
}

@Composable internal fun ReminderEditor(choice:Int,blocked:Boolean,select:(Int)->Unit,
    close:()->Unit,settings:()->Unit,save:()->Unit){
    SettingsEditor(uiLabel("Pip reminders"),uiLabel("Pip skips the reminder if you’ve already practised today."),
        if(blocked)uiLabel("Allow notifications in Settings, then save your reminder again.") else uiLabel(reminderTip(choice)),
        when(choice){8->2;19->1;else->0},if(choice==off)uiLabel("Save") else uiLabel("Set reminder"),close,save){
        if(blocked){
            TextButton(settings,Modifier.fillMaxWidth().heightIn(min=48.dp)){
                Text(uiLabel("Notification settings"),fontSize=17.sp,color=if(night)gold else ink)
                Glyph("Go",Modifier.padding(start=8.dp).size(20.dp))
            }
        }
        Column(Modifier.selectableGroup()){
            times.forEach{(hour,time)->
                val title=when(hour){8->"Morning";16->"Afternoon";19->"Evening";else->"Off"}
                SettingsOption(uiLabel(title),choice==hour,{select(hour)},if(hour==off)null else time){colour->
                    DayIcon(hour,colour)
                }
                if(hour==off)HorizontalDivider(Modifier.padding(vertical=8.dp),color=ink.copy(alpha=.12f))
            }
        }
    }
}

@Composable private fun DayIcon(hour:Int,tint:Color){
    Canvas(Modifier.size(26.dp)){
        val u=size.minDimension/24
        val stroke=Stroke(1.8f*u,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun line(x:Int,y:Int,xx:Int,yy:Int)=drawLine(tint,Offset(x*u,y*u),Offset(xx*u,yy*u),
            stroke.width,StrokeCap.Round)
        when(hour){
            8 -> {
                drawArc(tint,180f,180f,false,Offset(7*u,10*u),Size(10*u,10*u),style=stroke)
                line(2,16,22,16);line(5,20,19,20);line(12,3,12,6)
                line(4,7,6,9);line(20,7,18,9)
            }
            16 -> {
                drawCircle(tint,4.6f*u,style=stroke)
                for(i in 0..7){
                    val angle=i*Math.PI/4
                    val ray=Offset(kotlin.math.cos(angle).toFloat(),kotlin.math.sin(angle).toFloat())
                    drawLine(tint,center+ray*(7.8f*u),center+ray*(10*u),stroke.width,StrokeCap.Round)
                }
            }
            19 -> {
                drawPath(Path().apply{
                    moveTo(10*u,2.5f*u)
                    cubicTo(6*u,4*u,2*u,8*u,3*u,14*u)
                    cubicTo(5*u,24*u,19*u,24*u,21.5f*u,14*u)
                    cubicTo(14*u,17*u,7*u,10*u,10*u,2.5f*u)
                    close()
                },tint,style=stroke)
                line(17,3,17,9);line(14,6,20,6)
            }
            else -> {
                drawPath(Path().apply{
                    moveTo(6*u,9*u);lineTo(6*u,13*u);lineTo(4*u,17*u);lineTo(16*u,17*u)
                    moveTo(10*u,4*u);cubicTo(14*u,2*u,18*u,6*u,18*u,10*u);lineTo(18*u,12*u)
                },tint,style=stroke)
                line(10,20,14,20);line(3,3,21,21)
            }
        }
    }
}
