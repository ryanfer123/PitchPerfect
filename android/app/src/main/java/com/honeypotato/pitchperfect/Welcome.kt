package com.honeypotato.pitchperfect

import android.content.Context
import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val display = FontFamily(Font(R.font.dm))
private val accent = FontFamily(Font(R.font.instrument))
private data class Goal(
    val mode: String,
    val label: String,
    val first: String,
    val shorter: String
)

private val goals = listOf(
    Goal("Viva", "Project viva",
        "Basically, we did a survey of 40 students in our college.",
        "We surveyed 40 students at our college."),
    Goal("Interview", "Campus interview",
        "I was actually the person who was in charge of our college fest.",
        "I led our college fest."),
    Goal("Pitch", "Idea pitch",
        "So, basically, the idea is to help students share auto rides.",
        "Our app helps students share auto rides.")
)

@Composable
fun Welcome(firstRun: Boolean, account: Account, guest:(()->Unit)?=null, statsContent:@Composable ()->Unit={}, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("practice", Context.MODE_PRIVATE) }
    var page by rememberSaveable { mutableIntStateOf(if (firstRun) 0 else 4) }
    var choice by rememberSaveable {
        mutableIntStateOf(goals.indexOfFirst { it.mode == prefs.getString("goal", "Viva") }.coerceAtLeast(0))
    }
    var busy by remember { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun back() {
        if (busy) return
        focus.clearFocus()
        when {
            creating -> creating = false
            firstRun && page > 0 -> page--
            else -> onDone()
        }
    }
    BackHandler(enabled = page > 0) { back() }
    Column(
        Modifier.fillMaxSize().background(paper).safeDrawingPadding().imePadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 62.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (page == 0) {
                Image(painterResource(R.drawable.mark), null, Modifier.size(31.dp).clip(RoundedCornerShape(10.dp)))
                BoxWithConstraints(Modifier.weight(1f).padding(start=8.dp)){
                    val room=maxWidth.value/androidx.compose.ui.platform.LocalDensity.current.fontScale
                    if(room>=99f)Text("PitchPerfect",fontFamily=display,maxLines=1,
                        fontSize=when{room>=126f->21.sp;room>=110f->18.sp;else->16.sp},letterSpacing=(-1).sp)
                }
            } else {
                TextButton(onClick = { back() }, enabled = !busy) {
                    Glyph("Back", Modifier.size(20.dp))
                    Text(uiLabel("Back"), Modifier.padding(start = 8.dp), fontSize = 16.sp, fontFamily = display)
                }
                Spacer(Modifier.weight(1f))
            }
            if(page==4 && account.email!=null) {
                Image(painterResource(R.drawable.mark),null,Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)))
                Text("PitchPerfect",Modifier.padding(start=7.dp),fontFamily=display,fontSize=18.sp)
            }
            if(page<4 || account.email==null) LanguageButton()
            if (page < 3) TextButton(onClick = { page = 3 }) {
                Text(uiLabel("Skip"), fontSize = 16.sp, fontFamily = display)
            }
        }
        if (page < 4) {
            Intro(page, choice, select = {
                choice = it
                prefs.edit().putString("goal", goals[it].mode).apply()
            }, next = { page=(page+1).coerceAtMost(4) })
        } else {
            val scroll = rememberScrollState()
            LaunchedEffect(creating, account.email) { scroll.scrollTo(0) }
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f)
                .verticalScroll(scroll).padding(bottom = 20.dp)) {
                val signedIn = account.email
                if (signedIn != null) {
                    Profile(scope, account, signedIn, busy, { busy = it }, statsContent, onDone)
                } else {
                    SignIn(scope, account, creating, { creating = it }, busy, { busy = it }, onDone,guest?:onDone)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Intro(page: Int, choice: Int, select: (Int) -> Unit, next: () -> Unit) {
    Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f)) {
        AnimatedContent(page, modifier = Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(240)) { it / 12 * direction } + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(140)) { -it / 12 * direction } + fadeOut(tween(130)))
        }, label = "Introduction") { step ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp), verticalArrangement = Arrangement.Center) {
                if (step == 0) {
                    val host=androidx.compose.ui.platform.LocalView.current
                    val scene by animateColorAsState(listOf(leaf,gold,orange)[choice],tween(230),label="Practice backdrop")
                    Row(Modifier.fillMaxWidth().padding(bottom=18.dp).clip(RoundedCornerShape(28.dp))
                        .background(scene).padding(start=18.dp,end=6.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f).padding(vertical=16.dp)){
                            Text(tr("Hi, I’m Pip!","मैं Pip हूँ!","मी Pip आहे!","நான் Pip!"),
                                fontFamily=display,fontSize=25.sp,lineHeight=29.sp,letterSpacing=(-.8).sp,color=charcoal)
                            val greeting=when(choice){
                                1->tr("Let’s tell your story.","अपनी कहानी कहें।","तुमची गोष्ट सांगा.","உங்கள் கதையைச் சொல்லுங்கள்.")
                                2->tr("Bring your idea to life.","अपना विचार पेश करें।","कल्पना मांडूया.","உங்கள் யோசனையைச் சொல்லுங்கள்.")
                                else->tr("Walk me through your project.","अपने प्रोजेक्ट के बारे में बताएं।","तुमचा प्रकल्प समजावून सांगा.","உங்கள் திட்டத்தை விளக்குங்கள்.")
                            }
                            Text(greeting,Modifier.padding(top=5.dp).arrive(choice,vertical=6),fontSize=17.sp,lineHeight=22.sp,color=charcoal)
                        }
                        Crossfade(choice,Modifier.fillMaxWidth(.42f).height(149.dp),label="Meet Pip"){index->
                            Penguin(Modifier.fillMaxSize(),index,look=practiceLook(index),interactive=true,
                                actionLabel=tr("Change goal","लक्ष्य बदलें","ध्येय बदला","இலக்கை மாற்று"),ask={host.navHaptic(false);select((choice+1)%goals.size)})
                        }
                    }
                    Title("What’s", "coming up?",tr("","किसकी तैयारी है?","कशाची तयारी आहे?","என்ன பயிற்சி?"))
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        goals.forEachIndexed { i, goal ->
                            val selected = choice == i
                            val background by animateColorAsState(if (selected) gold else wash,
                                tween(165), label = "Practice choice")
                            Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(19.dp))
                                .background(background)
                                .selectable(selected, role = Role.RadioButton, onClick = { if(i!=choice)host.navHaptic(false);select(i) })
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Sticker(goal.mode,Modifier.size(36.dp),selected)
                                Text(uiLabel(goal.label), Modifier.weight(1f).padding(horizontal = 14.dp),
                                    fontFamily = display, fontSize = 18.sp, lineHeight = 23.sp,color=if(selected)charcoal else ink)
                                if (selected) Glyph("Check", Modifier.size(24.dp),charcoal)
                            }
                        }
                    }
                } else if(step==1){
                    val context=LocalContext.current
                    var selected by remember{mutableStateOf(savedFocus(context))}
                    val host=androidx.compose.ui.platform.LocalView.current
                    Text(uiLabel("What trips you up?"),fontFamily=display,fontSize=29.sp,lineHeight=35.sp,letterSpacing=(-.7).sp)
                    Row(Modifier.padding(vertical=12.dp).fillMaxWidth().background(wash,RoundedCornerShape(22.dp)).padding(8.dp),
                        verticalAlignment=Alignment.CenterVertically){
                        Penguin(Modifier.size(80.dp),mode=choice,look=when(selected){
                            Focus.Posture->PipLook.Guide
                            Focus.Voice->PipLook.Voice
                            Focus.Flow->PipLook.Thinking
                            else->PipLook.Coach
                        })
                        Text(uiLabel(selected.tip),Modifier.padding(horizontal=9.dp).weight(1f).arrive(selected,vertical=6)
                            .semantics{liveRegion=LiveRegionMode.Polite},fontSize=17.sp,lineHeight=22.sp)
                    }
                    FocusChoices(selected,compact=true){
                        if(it!=selected)host.navHaptic(false)
                        selected=it
                        context.getSharedPreferences("practice",Context.MODE_PRIVATE).edit().putString("pipFocus",it.name).apply()
                    }
                } else if(step==2) Example(goals[choice]) else ModelSetup()
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp)
            .semantics { contentDescription = "Step ${page + 1} of 4" },
            horizontalArrangement = Arrangement.Center) {
            repeat(4) { index ->
                val width by animateDpAsState(if (index == page) 32.dp else 9.dp,
                    tween(200), label = "Step indicator")
                Box(Modifier.padding(horizontal = 3.dp).size(width, 8.dp)
                    .background(if (index == page) ink else Color(0xffcbc7bd), CircleShape))
            }
        }
        Action(if(page==3)"Continue" else "Next", false, next)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Example(goal: Goal) {
    var picked by rememberSaveable(goal.mode){mutableIntStateOf(-1)}
    val host=androidx.compose.ui.platform.LocalView.current
    val short=if(goal.mode=="Interview")0 else 1
    val correct=picked==short
    val feedback=when{
        picked<0->tr("Tap the clearer opening.","साफ़ शुरुआत चुनें।","स्पष्ट सुरुवात निवडा.","தெளிவான தொடக்கத்தைத் தேர்ந்தெடுங்கள்.")
        !correct->tr("Try starting with the action.","काम से शुरुआत करें।","कृतीपासून सुरुवात करा.","செயலில் இருந்து தொடங்குங்கள்.")
        else->tr("That’s it! Now say it aloud.","सही! अब बोलकर देखें।","बरोबर! आता बोलून पाहा.","சரி! இப்போது சொல்லிப் பாருங்கள்.")
    }
    Row(Modifier.fillMaxWidth().padding(bottom=16.dp),verticalAlignment=Alignment.CenterVertically){
        Penguin(Modifier.size(102.dp),mode=2,look=if(correct)PipLook.Winner else PipLook.Guide,
            celebration=if(correct)1 else 0)
        Text(feedback,Modifier.weight(1f).padding(start=10.dp).arrive(picked,vertical=8)
            .semantics{liveRegion=LiveRegionMode.Polite},fontFamily=display,fontSize=25.sp,lineHeight=30.sp,letterSpacing=(-.6).sp)
    }
    Text(uiLabel(goal.label),Modifier.padding(bottom=9.dp),fontSize=16.sp,fontFamily=display,color=muted)
    Column(Modifier.selectableGroup(),verticalArrangement=Arrangement.spacedBy(12.dp)){
        repeat(2){i->
            val active=i==picked
            val fill by animateColorAsState(if(!active)wash else if(correct)leaf else gold,tween(180),label="Answer")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(fill)
                .selectable(active,role=Role.RadioButton,onClick={host.navHaptic(false);picked=i}).padding(18.dp),
                verticalAlignment=Alignment.Top){
                Box(Modifier.size(32.dp).background(if(active)charcoal else paper,CircleShape),contentAlignment=Alignment.Center){
                    if(active && correct)Glyph("Check",Modifier.size(19.dp),cream)
                    else Text(if(i==0)"A" else "B",fontFamily=display,fontSize=16.sp,color=if(active)cream else ink)
                }
                Text(if(i==short)goal.shorter else goal.first,Modifier.weight(1f).padding(start=12.dp),
                    color=if(active)charcoal else ink,fontFamily=display,fontSize=19.sp,lineHeight=25.sp)
            }
        }
    }
    if(picked>=0){
        Row(Modifier.fillMaxWidth().padding(top=9.dp),horizontalArrangement=Arrangement.Center){
            ReadAloud(if(correct)goal.shorter else goal.first)
        }
        if(correct)QuickTake(goal.shorter,12,goal.mode,line=goal.shorter)
    }
}

@Composable
private fun Title(first: String, second: String, localized:String) {
    Column(Modifier.padding(bottom = 18.dp).semantics(mergeDescendants = true) { heading() }) {
        if(localized.isNotEmpty()) {
            Text(localized,fontFamily=display,fontSize=30.sp,lineHeight=38.sp)
            return@Column
        }
        Text(first, fontFamily = display, fontSize = 40.sp, lineHeight = 43.sp,
            letterSpacing = (-1.6).sp)
        Text(second, fontFamily = accent, fontSize = 48.sp, lineHeight = 51.sp,
            letterSpacing = (-.7).sp)
    }
}

@Composable
private fun Action(label: String, busy: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape=RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = charcoal,
            disabledContainerColor=gold.copy(alpha=.7f),disabledContentColor=charcoal)) {
        if (busy) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(20.dp), strokeWidth = 2.dp)
        Text(uiLabel(label), fontFamily = display, fontSize = 18.sp, lineHeight = 23.sp,color=charcoal)
        if (!busy) Glyph("Go", Modifier.padding(start = 10.dp).size(22.dp),charcoal)
    }
}

@Composable
private fun Message(text: String, error: Boolean = false) {
    Text(uiLabel(text), Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        fontSize = 16.sp, lineHeight = 23.sp, color = if (error && night) orange else if (error) Color(0xff942b18) else muted)
}

@Composable
private fun ColumnScope.SignIn(
    scope: CoroutineScope, account: Account, creating: Boolean, setCreating: (Boolean) -> Unit,
    busy: Boolean, setBusy: (Boolean) -> Unit, onDone: () -> Unit, guest:()->Unit
) {
    val focus = LocalFocusManager.current
    var email by remember { mutableStateOf("") }
    // Passwords never enter saved state. A mode switch clears the previous input.
    var password by remember(creating) { mutableStateOf("") }
    var typingPassword by remember(creating) { mutableStateOf(false) }
    var error by remember(creating) { mutableStateOf<String?>(null) }
    var recovery by remember { mutableStateOf(false) }
    if (recovery && account.resetEmail == null) {
        RequestResetDialog(account, email) { address ->
            if (address != null) email = address
            recovery = false
        }
    }
    LaunchedEffect(account.resetEmail) {
        if (account.resetEmail != null) recovery = false
    }
    fun submit() {
        if (busy) return
        focus.clearFocus()
        val address = email.trim()
        error = when {
            !Patterns.EMAIL_ADDRESS.matcher(address).matches() -> "Enter a valid email address."
            password.isEmpty() -> "Enter your password."
            creating && password.length < 8 -> "Use at least 8 characters for your password."
            else -> null
        }
        if (error != null) return
        setBusy(true)
        scope.launch {
            try {
                if (creating) {
                    if (!account.signUp(address, password)) {
                        error = "Couldn’t start a session. Try signing in again."
                        return@launch
                    }
                } else account.signIn(address, password)
                password = ""
                setCreating(false)
                onDone()
            } catch (e: AccountError) {
                error = e.message ?: "Couldn’t connect. Please try again."
            } finally {
                setBusy(false)
            }
        }
    }
    val compact = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
    Row(Modifier.fillMaxWidth().padding(top=if(compact)0.dp else 16.dp,bottom=9.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).arrive(creating,vertical=6)) {
            if(compact || appLanguage!="en"){
                Text(if(creating)uiLabel("New account") else uiLabel("Welcome back"),fontFamily=display,fontSize=23.sp)
            }else{
                Text(if(creating)"Create an" else "Welcome",fontFamily=display,fontSize=35.sp,lineHeight=39.sp,letterSpacing=(-1.4).sp)
                Text(if(creating)"account." else "back.",fontFamily=accent,fontSize=49.sp,lineHeight=51.sp)
            }
        }
        Penguin(Modifier.size(if(compact)58.dp else 112.dp),mode=if(error!=null)1 else if(email.isNotBlank())2 else 0,
            interactive=true,talking=busy,eyesClosed=typingPassword,look=if(creating)PipLook.Greeting else practiceLook(2))
    }
    if(!compact)Text(if(appLanguage=="en") {
        if(creating) "Save your drills, goals, streak and XP across devices."
        else "Sign in to restore your drills, goals, streak and XP."
    } else if(creating)uiLabel("Save your streak and XP.") else uiLabel("Sign in to restore your streak and XP."),
        fontSize=17.sp,lineHeight=23.sp,color=muted,modifier=Modifier.padding(bottom=22.dp))
    val field=Modifier.fillMaxWidth().heightIn(min=58.dp)
    val colours=OutlinedTextFieldDefaults.colors(
        focusedContainerColor=wash,unfocusedContainerColor=wash,
        focusedBorderColor=if(night)gold else ink,unfocusedBorderColor=Color.Transparent,
        focusedTextColor=ink,unfocusedTextColor=ink,
        errorBorderColor=if(night)orange else Color(0xff942b18),errorTextColor=ink,
        errorContainerColor=wash,focusedPlaceholderColor=muted,unfocusedPlaceholderColor=muted)
    val emailError=error=="Enter a valid email address."
    val passwordError=error=="Enter your password." || error?.startsWith("Use at least")==true
    Text(uiLabel("Email"),fontFamily=display,fontSize=17.sp,modifier=Modifier.padding(bottom=6.dp))
    OutlinedTextField(email,{email=it;error=null},field.semantics{contentDescription=uiLabel("Email address");contentType=if(creating)ContentType.NewUsername else ContentType.Username},
        enabled=!busy,isError=emailError,singleLine=true,colors=colours,
        placeholder={Text("you@example.com",fontSize=17.sp)},shape=RoundedCornerShape(17.dp),
        textStyle=LocalTextStyle.current.copy(fontSize=18.sp),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email,imeAction=ImeAction.Next),
        keyboardActions=KeyboardActions(onNext={focus.moveFocus(FocusDirection.Down)}))
    if(emailError)Message(error.orEmpty(),true)
    Row(Modifier.fillMaxWidth().padding(top=if(emailError)0.dp else 6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(uiLabel("Password"),fontFamily=display,fontSize=17.sp,modifier=Modifier.weight(1f).heightIn(min=38.dp).padding(vertical=8.dp))
        if (!creating) TextButton(onClick = {
            focus.clearFocus()
            password = ""
            error = null
            recovery = true
        }, enabled = !busy) {
            Text(uiLabel("Forgot password?"), fontSize=16.sp, fontFamily=display)
        }
    }
    key(creating) {
        PasswordInput(password,{password=it;error=null},creating,busy,passwordError,
            onFocus={typingPassword=it}, submit={submit()})
    }
    if(!emailError)error?.let{Message(it,error=true)}
    Spacer(Modifier.height(if(error!=null)6.dp else 20.dp))
    Action(when {
        busy && creating -> uiLabel("Creating account…")
        busy -> uiLabel("Signing in…")
        creating -> uiLabel("Create account")
        else -> uiLabel("Sign in")
    }, busy) { submit() }
    TextButton(onClick = {
        focus.clearFocus()
        setCreating(!creating)
    }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(if (creating) uiLabel("Already have an account? Sign in") else uiLabel("Create an account"),
            fontFamily = display, fontSize = 16.sp, lineHeight = 22.sp)
    }
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = wash)
    TextButton(onClick = { focus.clearFocus(); guest() }, enabled = !busy,
        modifier = Modifier.fillMaxWidth()) {
        Text(uiLabel("Continue as guest"), fontSize = 17.sp, fontFamily = display,color=muted)
    }
}

@Composable
private fun PasswordInput(
    password: String, change: (String) -> Unit, new: Boolean, busy: Boolean, invalid: Boolean,
    onFocus: (Boolean) -> Unit = {}, submit: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(busy) { if (busy) visible = false }
    OutlinedTextField(password, change, Modifier.fillMaxWidth().heightIn(min=58.dp)
        .onFocusChanged { onFocus(it.isFocused) }
        .semantics {
            contentDescription = uiLabel("Password")
            contentType = if (new) ContentType.NewPassword else ContentType.Password
        },
        enabled = !busy, isError = invalid, singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor=wash, unfocusedContainerColor=wash, errorContainerColor=wash,
            focusedBorderColor=if(night) gold else ink, unfocusedBorderColor=Color.Transparent,
            focusedTextColor=ink, unfocusedTextColor=ink, errorTextColor=ink,
            errorBorderColor=if(night) orange else Color(0xff942b18),
            focusedPlaceholderColor=muted, unfocusedPlaceholderColor=muted),
        placeholder = { Text(uiLabel(if (new) "At least 8 characters" else "Enter password"), fontSize=17.sp) },
        shape = RoundedCornerShape(17.dp), textStyle = LocalTextStyle.current.copy(fontSize=18.sp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType=KeyboardType.Password, imeAction=ImeAction.Done),
        keyboardActions = KeyboardActions(onDone={submit()}),
        trailingIcon = {
            TextButton(onClick={ visible = !visible }, enabled = !busy) {
                Text(uiLabel(if (visible) "Hide" else "Show"), fontSize=16.sp, fontFamily=display)
            }
        })
}

@Composable
private fun RequestResetDialog(account: Account, initial: String, close: (String?) -> Unit) {
    var address by remember { mutableStateOf(initial.trim()) }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun submit() {
        if (busy || sent) return
        if (!Patterns.EMAIL_ADDRESS.matcher(address.trim()).matches()) {
            error = "Enter a valid email address."
            return
        }
        busy = true
        scope.launch {
            try {
                account.requestPasswordReset(address)
                sent = true
            } catch (e: AccountError) {
                error = e.message
            } finally { busy = false }
        }
    }
    PitchDialog(uiLabel("Reset password"), { if (!busy) close(null) }) {
        if (sent) {
            Text(address.trim(), fontFamily=display, fontSize=18.sp)
            Message("If this account exists, open the reset link on this phone.")
            Action("Back to sign in", false) { close(address.trim()) }
        } else {
            OutlinedTextField(address, {address=it;error=null}, Modifier.fillMaxWidth(),
                enabled=!busy, singleLine=true, shape=RoundedCornerShape(17.dp),
                label={ Text(uiLabel("Email address")) },
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email, imeAction=ImeAction.Send),
                keyboardActions=KeyboardActions(onSend={submit()}))
            error?.let { Message(it, true) }
            Spacer(Modifier.height(16.dp))
            Action(if (busy) "Requesting link…" else "Send reset link", busy) { submit() }
            TextButton({ close(null) }, enabled=!busy, modifier=Modifier.fillMaxWidth()) {
                Text(uiLabel("Back to sign in"), fontFamily=display, fontSize=17.sp)
            }
        }
    }
}

@Composable
internal fun NewPasswordDialog(account: Account, address: String, scope: CoroutineScope, done: (String) -> Unit) {
    var password by remember(address) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun submit() {
        if (busy) return
        if (password.length < 8) {
            error = "Use at least 8 characters for your password."
            return
        }
        busy = true
        scope.launch {
            try {
                account.saveNewPassword(password)
                password = ""
                done("Password saved. Sign in with your new password.")
            } catch (e: AccountError) {
                if (account.resetEmail == null) done(linkExpired) else error = e.message
            } finally { busy = false }
        }
    }
    PitchDialog(uiLabel("New password"), { if (!busy) account.cancelPasswordReset() }) {
        Text(address, fontFamily=display, fontSize=18.sp, modifier=Modifier.padding(bottom=12.dp))
        PasswordInput(password, {password=it;error=null}, true, busy, error!=null, submit={submit()})
        error?.let { Message(it, true) }
        Spacer(Modifier.height(16.dp))
        Action("Save", busy) { submit() }
        TextButton({ account.cancelPasswordReset() }, enabled=!busy, modifier=Modifier.fillMaxWidth()) {
            Text(uiLabel("Cancel"), fontFamily=display, fontSize=17.sp)
        }
    }
}

@Composable
private fun ColumnScope.Profile(scope: CoroutineScope, account: Account, email: String, busy: Boolean,
                                setBusy: (Boolean) -> Unit, statsContent:@Composable ()->Unit, onDone: () -> Unit) {
    var editing by rememberSaveable(email){mutableStateOf(false)}
    var saveError by remember{mutableStateOf<String?>(null)}
    var error by remember { mutableStateOf<String?>(null) }
    fun logout() {
        if (busy) return
        error = null
        setBusy(true)
        scope.launch {
            try {
                account.signOut()
                onDone()
            } catch (e: AccountError) {
                error = e.message
            } finally {
                setBusy(false)
            }
        }
    }
    ProfileHeading(account.profile,email,!busy){saveError=null;editing=true}
    if(editing)ProfileEditor(account.profile,busy,saveError,{editing=false}){draft->
        if(!busy){
            setBusy(true)
            saveError=null
            scope.launch {
                try{
                    account.saveProfile(email,draft)
                    editing=false
                }catch(e:AccountError){
                    saveError=e.message
                }finally{setBusy(false)}
            }
        }
    }
    BackupStatus(account)
    statsContent()
    error?.let { Message(it, error = true) }
    HorizontalDivider(Modifier.padding(top = 22.dp), color = ink.copy(alpha=.12f))
    Message(tr("Reviews and Pip’s coaching history stay on this phone.",
        "समीक्षा और Pip की सलाह इसी फ़ोन पर रहती हैं।",
        "आढावे आणि Pip चा सल्ला या फोनवरच राहतो.",
        "மதிப்பீடுகளும் Pip ஆலோசனைகளும் இந்தப் போனில் இருக்கும்."))
    TextButton(onClick = { logout() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(uiLabel("Sign out"), fontSize = 17.sp, fontFamily = display)
    }
}

@Composable internal fun BackupStatus(account:Account){
    val state=account.backupState
    if(state==BackupState.Guest)return
    val label=when(state){
        BackupState.Saved->tr("Drills, goals and settings saved","अभ्यास, लक्ष्य और सेटिंग्स सेव हैं","सराव, ध्येय आणि सेटिंग्ज जतन केली","பயிற்சி, இலக்குகள், அமைப்புகள் சேமிக்கப்பட்டன")
        BackupState.Pending->tr("Backup pending","बैकअप बाकी है","बॅकअप बाकी आहे","காப்புப்பிரதி நிலுவையில் உள்ளது")
        else->tr("Syncing your settings…","सेटिंग्स सिंक हो रही हैं…","सेटिंग्ज सिंक होत आहेत…","அமைப்புகள் ஒத்திசைகின்றன…")
    }
    Row(Modifier.fillMaxWidth().padding(top=17.dp).semantics{liveRegion=LiveRegionMode.Polite},verticalAlignment=Alignment.CenterVertically){
        if(state==BackupState.Saved)Glyph("Check",Modifier.size(24.dp),if(night)leaf else ink)
        if(state==BackupState.Syncing)CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
        Text(label,Modifier.weight(1f).padding(start=7.dp),fontSize=16.sp,lineHeight=21.sp,color=muted)
        if(state==BackupState.Pending)TextButton({account.retryBackup()}){Text(uiLabel("Retry"),fontSize=16.sp)}
    }
}
