package com.honeypotato.pitchperfect

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

private val display=FontFamily(Font(R.font.dm))
private val modelTitle get()=tr("Pip’s models","Pip के मॉडल","Pip चे मॉडेल","Pip மாதிரிகள்")
private val readyLabel get()=tr("Ready","तैयार","तयार","தயார்")
private val retryLabel get()=tr("Try again","फिर कोशिश करें","पुन्हा प्रयत्न करा","மீண்டும் முயலவும்")
private val resumeLabel get()=tr("Resume","जारी रखें","पुढे सुरू करा","தொடரவும்")
private val downloadLabel get()=tr("Download","डाउनलोड करें","डाउनलोड करा","பதிவிறக்கு")

@Composable internal fun ModelSetting(){
    val context=LocalContext.current
    var show by remember{mutableStateOf(false)}
    val installed=remember(show){Gemma.ready(context)}
    SettingRow(modelTitle,"voice",if(installed)"Gemma 4 E2B · $readyLabel"
        else tr("Speech and coaching","आवाज़ और मार्गदर्शन","आवाज आणि मार्गदर्शन","பேச்சும் வழிகாட்டலும்")){show=true}
    if(show)Sheet(modelTitle,{show=false}){ModelSetup()}
}

private enum class VoicePhase { Prepare,Load,Ready,Failed }

@Composable private fun Pack(title:String,detail:String,done:Boolean,progress:Float?,active:Boolean,action:@Composable ()->Unit={}){
    Column(Modifier.fillMaxWidth().padding(top=12.dp).background(wash,RoundedCornerShape(22.dp))
        .animateContentSize().padding(17.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(title,Modifier.weight(1f),fontSize=20.sp,lineHeight=25.sp,fontFamily=display)
            if(done)Glyph("Check",Modifier.size(26.dp).background(leaf,RoundedCornerShape(14.dp)).padding(5.dp),charcoal)
        }
        Text(detail,Modifier.padding(top=5.dp),color=muted,fontSize=16.sp,lineHeight=22.sp)
        if(active){
            val bar=Modifier.padding(top=13.dp,bottom=5.dp).fillMaxWidth().height(8.dp)
            if(progress==null)LinearProgressIndicator(bar,color=gold,trackColor=paper)
            else LinearProgressIndicator({progress},bar,color=gold,trackColor=paper)
        }
        action()
    }
}

@Composable internal fun ModelSetup(){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var stage by remember{mutableStateOf(VoicePhase.Prepare)}
    var fraction by remember{mutableFloatStateOf(0f)}
    var attempt by remember{mutableIntStateOf(0)}
    var busy by remember{mutableStateOf<Job?>(null)}
    var installed by remember{mutableStateOf(Gemma.ready(context))}
    var bytes by remember{mutableLongStateOf(partialModel(context).length())}
    var confirm by remember{mutableStateOf(false)}
    var verifying by remember{mutableStateOf(false)}
    var problem by remember{mutableStateOf<SetupProblem?>(null)}
    val running=busy!=null
    val voiceActive=stage==VoicePhase.Prepare || stage==VoicePhase.Load
    LaunchedEffect(attempt){
        stage=VoicePhase.Prepare
        fraction=0f
        try{
            withContext(Dispatchers.IO){
                Speech.load(context){progress->
                    if(progress==null)stage=VoicePhase.Load else fraction=progress
                }
            }
            stage=VoicePhase.Ready
        }catch(e:CancellationException){throw e}
        catch(_:Exception){stage=VoicePhase.Failed}
    }
    fun start(metered:Boolean){
        confirm=false
        problem=null
        verifying=false
        busy=scope.launch{
            try{
                installModel(context,metered){n,checking->bytes=n;verifying=checking}
                installed=Gemma.ready(context)
            }catch(e:CancellationException){throw e}
            catch(e:SetupException){problem=e.reason}
            catch(_:Exception){problem=SetupProblem.Network}
            finally{busy=null;verifying=false;bytes=partialModel(context).length()}
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        PipStage(2,Modifier.size(102.dp),if(running||voiceActive)PipMood.Thinking else PipMood.Ready)
        Text(tr("Set up your coach","अपने कोच को तैयार करें","कोच तयार करा","பயிற்சியாளரைத் தயாராக்குங்கள்"),
            Modifier.weight(1f).padding(start=10.dp).semantics{heading()},
            fontSize=28.sp,lineHeight=33.sp,fontFamily=display,letterSpacing=(-.7).sp)
    }
    val voiceDetail=when(stage){
        VoicePhase.Prepare->tr("Unpacking speech files","आवाज़ की फ़ाइलें खुल रही हैं","फाइल उघडत आहे","கோப்புகளைத் திறக்கிறது")+" · ${(fraction*100).toInt()}%"
        VoicePhase.Load->tr("Loading the speech model…","मॉडल लोड हो रहा है…","मॉडेल लोड होत आहे…","மாதிரி ஏற்றப்படுகிறது…")
        VoicePhase.Ready->tr("Ready for your first take.","अभ्यास के लिए तैयार।","सरावासाठी तयार.","பயிற்சிக்குத் தயார்.")
        VoicePhase.Failed->tr("Couldn’t load speech. Check free space.","खाली जगह जाँचें।","रिकामी जागा तपासा.","காலியிடத்தைச் சரிபார்க்கவும்.")
    }
    Pack(tr("Indian English speech","भारतीय अंग्रेज़ी","भारतीय इंग्रजी","இந்திய ஆங்கிலம்"),voiceDetail,
        stage==VoicePhase.Ready,if(stage==VoicePhase.Prepare)fraction else null,voiceActive){
        if(stage==VoicePhase.Failed)TextButton({attempt++}){Text(retryLabel)}
    }
    val result=when(problem){
        SetupProblem.Space->tr("Free some space to continue.","कुछ जगह खाली करें।","थोडी जागा मोकळी करा.","இடத்தைக் காலியாக்கவும்.")
        SetupProblem.Network->tr("Check your connection or switch to Wi-Fi.","वाई-फाई कनेक्शन जाँचें।","वाय-फाय तपासा.","வைஃபை இணைப்பைச் சரிபார்க்கவும்.")
        SetupProblem.Integrity->tr("File check failed. Please download again.","फिर से डाउनलोड करें।","पुन्हा डाउनलोड करा.","மீண்டும் பதிவிறக்கவும்.")
        SetupProblem.Unavailable->tr("The model isn’t available right now.","मॉडल अभी उपलब्ध नहीं है।","मॉडेल सध्या उपलब्ध नाही.","மாதிரி தற்போது கிடைக்கவில்லை.")
        null->null
    }
    val info=when{
        installed->tr("Installed for custom scripts and coaching.","स्क्रिप्ट और सुझावों के लिए तैयार।","स्क्रिप्ट आणि मार्गदर्शनासाठी तयार.","உரைக்கும் வழிகாட்டலுக்கும் தயார்.")
        verifying->tr("Checking the downloaded file…","फ़ाइल जाँची जा रही है…","फाइल तपासत आहे…","கோப்பு சரிபார்க்கப்படுகிறது…")
        running||bytes>0->(if(running)downloadLabel else tr("Paused","रुका है","थांबले","இடைநிறுத்தம்"))+" · ${bytes/1_000_000} / ${Gemma.SIZE/1_000_000} MB"
        else->tr("Optional · 2.34 GB. Add custom scripts and follow-up coaching. You can do this later in Account.",
            "वैकल्पिक · 2.34 GB। स्क्रिप्ट और सुझाव। बाद में खाते से भी जोड़ सकते हैं।",
            "ऐच्छिक · 2.34 GB. स्क्रिप्ट आणि मार्गदर्शन. नंतर खात्यातून जोडा.",
            "விருப்பம் · 2.34 GB. உரை மற்றும் வழிகாட்டல். பின்னர் கணக்கிலிருந்து சேர்க்கலாம்.")
    }
    Pack("Gemma 4 E2B",info,installed,if(verifying)null else bytes.toFloat()/Gemma.SIZE,running){
        if(result!=null)Text(result,Modifier.padding(top=8.dp).semantics{liveRegion=LiveRegionMode.Polite},fontSize=16.sp)
        if(!installed){
            OutlinedButton({if(running)busy?.cancel() else confirm=true},
                Modifier.padding(top=12.dp).fillMaxWidth().heightIn(min=49.dp),
                shape=RoundedCornerShape(15.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=ink)){
                Text(when{
                    running->tr("Pause","रोकें","थांबवा","இடைநிறுத்து")
                    bytes>0->resumeLabel
                    else->downloadLabel
                },fontFamily=display,fontSize=17.sp)
            }
            if(running || bytes>0)Text(tr("Leaving this screen pauses the download.","बाहर जाने पर डाउनलोड रुकेगा।","बाहेर गेल्यावर डाउनलोड थांबेल.","வெளியேறினால் பதிவிறக்கம் நிற்கும்."),
                Modifier.padding(top=8.dp),color=muted,fontSize=16.sp)
        }
    }
    if(confirm)PitchDialog("Gemma 4 E2B",{confirm=false}){
        Text(tr("Up to 2.34 GB. Keep this screen open. Gemma needs a compatible GPU.",
            "2.34 GB तक। यह स्क्रीन खुली रखें। संगत GPU ज़रूरी है।",
            "2.34 GB पर्यंत. स्क्रीन उघडी ठेवा. सुसंगत GPU हवा.",
            "2.34 GB வரை. இந்தப் பக்கத்தைத் திறந்து வைக்கவும். இணக்கமான GPU தேவை."),fontSize=17.sp,lineHeight=23.sp)
        DialogAction(tr("Use unmetered data","बिना सीमा का डेटा","अमर्यादित डेटा","வரம்பற்ற தரவு")){start(false)}
        TextButton({start(true)},Modifier.fillMaxWidth()){Text(tr("Allow mobile data","मोबाइल डेटा की अनुमति दें","मोबाइल डेटा वापरा","மொபைல் தரவை அனுமதி"),color=ink,fontSize=17.sp)}
        TextButton({confirm=false},Modifier.fillMaxWidth()){Text(uiLabel("Cancel"),color=muted,fontSize=17.sp)}
    }
}
