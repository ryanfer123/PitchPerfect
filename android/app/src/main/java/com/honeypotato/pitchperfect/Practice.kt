package com.honeypotato.pitchperfect

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.*
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONArray
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private val face = FontFamily(Font(R.font.dm))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(title:String,close:()->Unit,art:String?=null,footer:(@Composable ()->Unit)?=null,content:@Composable ColumnScope.()->Unit){
    // The modal lives in a separate window. Keep the caller’s font scaling.
    val density=LocalDensity.current
    ModalBottomSheet(onDismissRequest=close,containerColor=paper,contentColor=ink,dragHandle={SheetHandle()},shape=RoundedCornerShape(topStart=27.dp,topEnd=27.dp),sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        CompositionLocalProvider(LocalDensity provides density){
            Column(Modifier.fillMaxWidth().padding(horizontal=21.dp)){
                Row(Modifier.padding(bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
                    if(art!=null) Sticker(art,Modifier.padding(end=10.dp).size(42.dp))
                    Text(title,Modifier.weight(1f),fontFamily=face,fontSize=25.sp,lineHeight=29.sp,letterSpacing=(-.8).sp)
                    IconButton(onClick=close,modifier=Modifier.semantics{contentDescription=uiLabel("Close")}){
                        Box(Modifier.size(34.dp).background(wash,CircleShape),contentAlignment=Alignment.Center){
                            Text("×",fontSize=24.sp,lineHeight=26.sp,color=ink,modifier=Modifier.clearAndSetSemantics{})
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(bottom=22.dp)){
                    content()
                }
                footer?.invoke()
            }
        }
    }
}

private fun fetchPrompts():String{
    // The free Render service can be waking up. A direct, public read keeps a refresh short.
    return try {
        readBank(URL("https://pitchperfect-practice.onrender.com/v1/questions"),false)
    } catch (_:java.io.IOException) {
        readDirectly()
    }
}

private fun readDirectly():String{
    val link=URL(BuildConfig.SUPABASE_URL+"/rest/v1/practice_prompts?select=id,topic,question&order=id&limit=60")
    return readBank(link,true)
}

private fun readBank(link:URL,direct:Boolean):String{
    val http=link.openConnection() as HttpsURLConnection
    try{
        http.connectTimeout=if(direct) 6000 else 3000
        http.readTimeout=if(direct) 6000 else 3500
        http.instanceFollowRedirects=false
        if(direct) http.setRequestProperty("apikey",BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        if(http.responseCode!=200) throw java.io.IOException("Could not load questions")
        return http.inputStream.bufferedReader().use { it.readText() }
    } finally {http.disconnect()}
}

internal fun questions(raw:String,topic:String):List<String>{
    val items=JSONArray(raw)
    return (0 until items.length()).mapNotNull{ i->
        val row=items.getJSONObject(i)
        row.getString("question").trim().takeIf{row.getString("topic")==topic && it.length in 10..140}
    }.distinct().also{require(it.isNotEmpty())}
}

@Composable
internal fun questionBank(topic:String,refresh:Boolean):List<String>{
    val context=LocalContext.current
    val bundled=remember {context.assets.open("prompts.json").bufferedReader().use{it.readText()}}
    return remember(topic,refresh){
        val cached=context.getSharedPreferences("prompts",0).getString("bank",null)
        val extra=cached?.let{runCatching{questions(it,topic)}.getOrNull()}.orEmpty()
        (questions(bundled,topic)+extra).distinctBy(::questionKey)
    }
}

@Composable
fun Questions(topic:String,current:String,deck:List<String>,close:()->Unit,select:(String)->Unit){
    val context=LocalContext.current
    val cache=remember {context.getSharedPreferences("prompts",0)}
    var list by remember(topic){mutableStateOf(deck)}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var custom by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    Sheet(uiLabel("Choose a question"),close,topic){
        OutlinedTextField(custom,{custom=it.take(140)},label={Text(uiLabel("Write your own"),fontSize=16.sp)},
            modifier=Modifier.fillMaxWidth(),maxLines=4,shape=RoundedCornerShape(16.dp))
        if(custom.isNotBlank()) TextButton(onClick={select(custom.trim())}){
            Text(uiLabel("Use my question"),fontFamily=face,fontSize=17.sp)
        }
        list.forEach{ q->
            Row(Modifier.fillMaxWidth().selectable(q==current,role=Role.RadioButton){select(q)}
                .padding(vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
                Text(q,Modifier.weight(1f).padding(end=8.dp),fontSize=18.sp,lineHeight=24.sp,fontWeight=if(q==current)FontWeight.Bold else FontWeight.Normal)
                if(q==current) Glyph("Check",Modifier.size(30.dp).background(gold,CircleShape).padding(5.dp),charcoal)
            }
            HorizontalDivider(color=wash)
        }
        TextButton(enabled=!busy,onClick={
            busy=true
            scope.launch{
                try{
                    val data=withContext(Dispatchers.IO){fetchPrompts()}
                    listOf("Viva","Pitch","Interview").forEach{ questions(data,it) }
                    list=(deck+questions(data,topic)).distinctBy(::questionKey)
                    cache.edit().putString("bank",data).apply()
                    status=uiLabel("Questions up to date")
                } catch(e:Exception){
                    if(e is CancellationException)throw e
                    status="Couldn’t refresh. You can still practise with these questions."
                } finally{ busy=false }
            }
        }){ Text(if(busy)uiLabel("Refreshing…") else uiLabel("Refresh questions"),fontSize=17.sp,fontFamily=face) }
        if(status.isNotEmpty())Text(status,fontSize=16.sp,color=muted)
    }
}

@Composable
fun Hint(topic:String,step:Int,close:()->Unit){
    val phrases=when(topic){
        "Viva" -> listOf("Our lab set out to find out whether…","We compared two groups and measured…","The clearest difference we found was…")
        "Interview" -> listOf("During my internship, our team ran into…","I took responsibility for…","By the end of the week, we had…")
        else -> listOf("Every morning, students on our campus…","Our first version makes it possible to…","With one more week, we could test…")
    }
    PitchDialog(listOf(uiLabel("Try this opening"),uiLabel("Build your point"),uiLabel("Finish your answer"))[step],close,topic){
        Text(phrases[step],Modifier.background(wash,RoundedCornerShape(17.dp)).padding(16.dp),fontSize=21.sp,lineHeight=28.sp)
        DialogAction(uiLabel("Got it"),action=close)
    }
}
