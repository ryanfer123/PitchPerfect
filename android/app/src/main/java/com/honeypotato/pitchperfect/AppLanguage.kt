package com.honeypotato.pitchperfect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.util.Locale

internal var appLanguage by mutableStateOf("en")
internal val appLocale: Locale get() = Locale.forLanguageTag("$appLanguage-IN")
internal fun tr(en:String,hi:String,mr:String,ta:String) = when(appLanguage) {
    "hi" -> hi
    "mr" -> mr
    "ta" -> ta
    else -> en
}

private val names = linkedMapOf("en" to "English","hi" to "हिन्दी","mr" to "मराठी","ta" to "தமிழ்")
private val currentName get()=names[appLanguage] ?: "English"

@Composable internal fun LanguageSetting(){
    var open by remember{ mutableStateOf(false) }
    SettingRow(uiLabel("App language"),"words",currentName){open=true}
    if(open) LanguagePicker{open=false}
}

@Composable internal fun LanguageButton(){
    var open by remember{ mutableStateOf(false) }
    TextButton({open=true},contentPadding=PaddingValues(horizontal=9.dp),
        colors=ButtonDefaults.textButtonColors(contentColor=ink)){
        Text(currentName,fontSize=16.sp,fontWeight=FontWeight.Medium)
    }
    if(open) LanguagePicker{open=false}
}

@Composable private fun LanguagePicker(close:()->Unit){
    val context=LocalContext.current
    var picked by remember{ mutableStateOf(appLanguage) }
    val preview=when(picked){
        "hi"->"नमस्ते! आज किसकी तैयारी करें?"
        "mr"->"नमस्कार! आज कशाचा सराव करूया?"
        "ta"->"வணக்கம்! இன்று என்ன பயிற்சி செய்யலாம்?"
        else->"Hi! What shall we practise today?"
    }
    val confirm=when(picked){
        "hi"->"हिन्दी चुनें"
        "mr"->"मराठी निवडा"
        "ta"->"தமிழில் தொடரவும்"
        else->"Use English"
    }
    SettingsEditor(uiLabel("App language"),
        tr("Choose a language for menus and buttons. Exercises stay in English.",
            "मेन्यू और बटन की भाषा चुनें। अभ्यास अंग्रेज़ी में ही रहेंगे।",
            "मेनू आणि बटणांची भाषा निवडा. सराव इंग्रजीतच राहील.",
            "செயலியின் மொழியைத் தேர்ந்தெடுக்கவும். பயிற்சிகள் ஆங்கிலத்தில் இருக்கும்."),
        preview,names.keys.indexOf(picked)%3,confirm,close,save={
            context.getSharedPreferences("practice",0).edit().putString("language",picked).apply()
            appLanguage=picked
            close()
        },look=PipLook.Greeting){
        Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)){
            names.forEach{(code,name)->
                val selected=code==picked
                val english=when(code){"hi"->"Hindi";"mr"->"Marathi";"ta"->"Tamil";else->null}
                val glyph=when(code){"hi"->"अ";"mr"->"म";"ta"->"அ";else->"A"}
                SettingsOption(name,selected,{picked=code},english,roomy=true){color->
                    Box(Modifier.size(41.dp).background(if(selected)charcoal else wash,androidx.compose.foundation.shape.CircleShape),
                        contentAlignment=androidx.compose.ui.Alignment.Center){
                        Text(glyph,fontSize=22.sp,fontWeight=FontWeight.Bold,color=if(selected)gold else color)
                    }
                }
            }
        }
    }
}

internal fun completionLabel(n:Int,total:Int,label:String)=tr(
    "$n of $total $label","$n / $total पूरे","$n / $total पूर्ण","$n / $total முடிந்தது"
)
