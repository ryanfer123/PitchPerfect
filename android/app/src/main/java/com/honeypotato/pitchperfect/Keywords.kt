package com.honeypotato.pitchperfect

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

internal data class Story(val mode:String,val question:String,val keys:List<String>){
    val prompt get()="$question Use ${keys.joinToString(", ")}."
    fun matches(text:String):List<String>{
        val words=Regex("""[\p{L}\p{N}]+""").findAll(text.lowercase()).map{it.value}.toSet()
        return keys.filter{it.lowercase() in words}
    }
}
internal val stories=listOf(
    Story("Pitch","How would you cut the canteen queue?",listOf("lunch","token","time")),
    Story("Viva","Explain how you checked the water quality.",listOf("sample","test","result")),
    Story("Interview","Describe a change you made in a group project.",listOf("team","deadline","change")),
    Story("Pitch","Pitch a safer late bus for students.",listOf("route","hostel","cost")),
    Story("Interview","How would you welcome a new intern?",listOf("mentor","task","feedback")),
    Story("Viva","Explain a weakness in a campus survey.",listOf("data","bias","improve")),
    Story("Pitch","How could juniors borrow second-hand lab coats?",listOf("size","deposit","return")),
    Story("Interview","Describe a time you disagreed with a mentor.",listOf("reason","listen","decision")),
    Story("Viva","How did you decide which prototype to keep?",listOf("compare","trial","design")),
    Story("Pitch","Pitch a quiet study space during exams.",listOf("room","slot","library")),
    Story("Viva","What could explain an unexpected reading?",listOf("error","repeat","equipment")),
    Story("Interview","Tell a recruiter how you learnt a new tool.",listOf("practice","mistake","progress")),
    Story("Pitch","Suggest a way to prevent food waste in the mess.",listOf("meal","portion","order")),
    Story("Viva","How would you verify a rainfall forecast?",listOf("record","local","accuracy")),
    Story("Interview","Describe a task you had to delegate.",listOf("trust","support","outcome")),
    Story("Pitch","How would you make a college fest more accessible?",listOf("entry","map","help")),
    Story("Viva","Describe a safeguard for student survey responses.",listOf("permission","access","delete")),
    Story("Interview","How would you handle two urgent requests?",listOf("priority","explain","plan"))
)

private val strong=FontFamily(Font(R.font.dm))

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun KeywordTracker(story:Story,text:String,review:Boolean=false){
    val found=remember(story,text){story.matches(text)}
    Row(Modifier.fillMaxWidth().padding(top=12.dp), verticalAlignment=Alignment.CenterVertically){
        Text("${found.size} of 3 words "+if(review)"recognised" else "used",
            Modifier.weight(1f).semantics{ liveRegion=LiveRegionMode.Polite },
            color=muted,fontSize=17.sp,fontFamily=strong)
        repeat(story.keys.size){i->
            val progress by animateColorAsState(if(i<found.size)gold else ink.copy(alpha=.14f),label="Matched count")
            Spacer(Modifier.padding(start=4.dp).size(19.dp,7.dp).background(progress,CircleShape))
        }
    }
    FlowRow(Modifier.fillMaxWidth().padding(vertical=12.dp),
        horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        story.keys.forEach{ word->
            val used=word in found
            val tint by animateColorAsState(if(used)leaf else wash,label="keyword found")
            Row(Modifier.background(tint,RoundedCornerShape(12.dp)).padding(horizontal=9.dp,vertical=9.dp)
                .semantics{stateDescription=if(used)"Matched" else "Missing"},verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(16.dp),contentAlignment=Alignment.Center){
                    if(used)Glyph("Check",Modifier.fillMaxSize().arrive(vertical=0,startScale=.6f),charcoal)
                    else Spacer(Modifier.size(11.dp).border(1.5.dp,muted,CircleShape))
                }
                Text(word,Modifier.padding(start=4.dp),color=if(used)charcoal else ink,fontSize=17.sp,fontFamily=strong)
            }
        }
    }
    if(review)Text("Check the transcript for misheard words. This counts exact words only.",color=muted,fontSize=16.sp)
}

@Composable internal fun ColumnScope.KeywordChallenge(rotation: DrillRotation, practise:(Story)->Unit){
    var index by remember(rotation){mutableIntStateOf(rotation.nextStory())}
    val drafts=remember{mutableStateMapOf<Int,String>()}
    val draft=drafts[index].orEmpty()
    val story=stories[index]
    val focus=LocalFocusManager.current
    val scroll=rememberScrollState()
    val complete=remember(story,draft){story.matches(draft).size==story.keys.size}
    LaunchedEffect(index){scroll.scrollTo(0)}
    LaunchedEffect(index, complete) { if (complete) rotation.completeStory(index) }
    Column(Modifier.weight(1f).verticalScroll(scroll)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Keyword challenge",Modifier.weight(1f).semantics { heading() },fontFamily=strong,
                fontSize=29.sp,lineHeight=33.sp,letterSpacing=(-.9).sp)
            Penguin(Modifier.size(72.dp),mode=if(complete)2 else 1,interactive=true,celebration=if(complete)1 else 0)
        }
        Text("Use all three words in a short answer.",Modifier.padding(top=6.dp,bottom=14.dp),fontSize=17.sp,lineHeight=22.sp,color=muted)
        Column(Modifier.fillMaxWidth().background(panelInk,RoundedCornerShape(21.dp))
            .padding(horizontal=16.dp,vertical=14.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Sticker(story.mode,Modifier.size(36.dp).arrive(token=index,vertical=0,startScale=.7f))
                Text(story.mode,Modifier.weight(1f).padding(start=8.dp),color=gold,fontFamily=strong,fontSize=17.sp)
                Text("${index+1} of ${stories.size}",fontSize=16.sp,color=cream)
            }
            Text(story.question,Modifier.padding(top=8.dp,bottom=16.dp).arrive(token=index,horizontal=12,vertical=0),
                color=cream,fontFamily=strong,fontSize=23.sp,lineHeight=28.sp,letterSpacing=(-.4).sp)
            RoundSteps(index, stories.size)
        }
        KeywordTracker(story,draft)
        QuickTake(story.prompt, 45, story.mode, story = story, draft = draft,
            onDraft = { drafts[index] = it })
        Spacer(Modifier.height(8.dp))
        var writing by remember(index){mutableStateOf(false)}
        if(draft.isBlank() && !writing){
            TextButton({writing=true}, Modifier.fillMaxWidth()){Text("Type instead",color=muted,fontSize=16.sp)}
        } else OutlinedTextField(draft,{drafts[index]=it.take(650)},Modifier.fillMaxWidth().semantics { contentDescription="Draft answer" },
            minLines=3,maxLines=5,
            textStyle=LocalTextStyle.current.copy(fontSize=18.sp,lineHeight=24.sp),
            placeholder={Text("Type your answer…",fontSize=17.sp)},shape=RoundedCornerShape(16.dp),
            colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=if(night)gold else ink,unfocusedBorderColor=muted))
        if(complete){
            Text("You used all three. Now say it in your own words.",Modifier.padding(top=10.dp).arrive(),
                fontSize=17.sp,lineHeight=22.sp,fontFamily=strong)
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        IconButton(onClick={focus.clearFocus();index=(index+stories.size-1)%stories.size},
            modifier=Modifier.semantics{contentDescription="Previous topic"}){
            Glyph("Back",Modifier.size(22.dp))
        }
        Spacer(Modifier.weight(1f))
        TextButton({
            focus.clearFocus()
            if (complete) {
                rotation.completeStory(index)
                drafts.remove(index)
                index = rotation.nextStory()
            } else index=(index+1)%stories.size
        }){
            Text(if(complete) "Next challenge" else "Next topic",fontSize=17.sp,fontFamily=strong)
            Glyph("Go",Modifier.padding(start=8.dp).size(21.dp))
        }
    }
    MainButton("Open in Practice",icon="Go"){
        focus.clearFocus()
        rotation.completeStory(index)
        practise(story)
    }
}
