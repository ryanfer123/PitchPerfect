package com.honeypotato.pitchperfect

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

internal enum class Focus(val title:String,val drill:String,val tip:String,val cue:String) {
    Auto("Let Pip choose","","I’ll use your recent practice to suggest a drill.","Give one specific tip based on the answer."),
    Pace("Slow down","pace","Let’s leave a beat after each point.","Show where to pause between two ideas."),
    Fillers("Fewer fillers","clarity","Try a quiet beat instead of a filler.","Suggest a clean opening without filler words."),
    Flow("Avoid going blank","extempore","Keep one example ready for the next pause.","Give a short bridge to connect two thoughts."),
    Clarity("Clearer answers","viva","Say the main point before the detail.","Help the student lead with one clear point."),
    Voice("Steady volume","voice","Keep the last few words as clear as the first.","Suggest a short closing line and a place to pause before it. Avoid judging confidence or claiming you heard the speaker."),
    Posture("Comfortable posture","posture","Find a comfortable position before your next line.","Give one gentle cue to get comfortable before the next line. Do not infer confidence or eye contact.")
}

internal data class Suggestion(val focus:Focus,val reason:String,val mode:String,val habit:WordHabit?=null,
    val preferred:String?=null, val personalTip:String?=null) {
    val tip get()=personalTip ?: habit?.cue ?: focus.tip
    val drill get()=preferred ?: when{
        focus!=Focus.Clarity -> focus.drill
        mode=="Interview" -> "placement"
        mode=="Pitch" -> "pitch"
        else -> "viva"
    }
}

internal fun suggestion(choice: Focus, mode: String, records: List<Report>): Suggestion {
    if (choice != Focus.Auto) return Suggestion(choice, "You chose this focus.", mode)
    return adaptivePlan(mode, records)
}

internal fun savedFocus(context:Context):Focus {
    val key=context.getSharedPreferences("practice",Context.MODE_PRIVATE).getString("pipFocus",null)
    return Focus.entries.firstOrNull{it.name==key}?:Focus.Auto
}

private val face=FontFamily(Font(R.font.dm))

@Composable internal fun FocusChoices(value:Focus, compact:Boolean = false, pick:(Focus)->Unit){
    Focus.entries.forEach{option->
        val chosen=value==option
        Row(Modifier.fillMaxWidth().padding(vertical=if(compact) 3.dp else 4.dp).clip(RoundedCornerShape(16.dp))
            .background(if(chosen)gold else wash).selectable(chosen,role=Role.RadioButton){pick(option)}
            .heightIn(min=if(compact) 48.dp else 54.dp).padding(horizontal=15.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
            Text(uiLabel(option.title),Modifier.weight(1f),fontFamily=face,fontSize=18.sp,color=if(chosen)charcoal else ink)
            if(chosen)Glyph("Check",Modifier.size(23.dp),charcoal)
        }
    }
}

private val Focus.symbol get()=when(this){
    Focus.Auto -> "Pitch"
    Focus.Pace -> "History"
    Focus.Fillers -> "Practice"
    Focus.Flow -> "NavGraph"
    Focus.Clarity -> "Pitch"
    Focus.Voice -> "NavMic"
    Focus.Posture -> "NavUser"
}

@Composable internal fun FocusEditor(onSave:(Focus)->Unit,close:()->Unit) {
    val context=LocalContext.current
    var value by remember{mutableStateOf(savedFocus(context))}
    SettingsEditor(uiLabel("Practice goal"),uiLabel("This guides Pip’s tips and your next drill."),
        if(value==Focus.Auto)uiLabel("I’ll adapt your drills as you practise.") else uiLabel(value.tip),
        value.ordinal%3,uiLabel("Save goal"),close,save={
            context.getSharedPreferences("practice",Context.MODE_PRIVATE).edit().putString("pipFocus",value.name).apply()
            onSave(value)
            close()
        }){
        Column(Modifier.selectableGroup()){
            Focus.entries.forEach{option->
                SettingsOption(uiLabel(option.title),value==option,{value=option}){text->
                    if(option==Focus.Auto)Penguin(Modifier.size(27.dp))
                    else Glyph(option.symbol,Modifier.size(26.dp),text)
                }
                if(option==Focus.Auto)HorizontalDivider(Modifier.padding(vertical=8.dp),color=ink.copy(alpha=.12f))
            }
        }
    }
}
