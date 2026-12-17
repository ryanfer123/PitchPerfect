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
    var page by rememberSaveable { mutableIntStateOf(if (firstRun) 0 else 3) }
    var choice by rememberSaveable {
        mutableIntStateOf(goals.indexOfFirst { it.mode == prefs.getString("goal", "Viva") }.coerceAtLeast(0))
    }
    var busy by remember { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf(false) }
    var linkSent by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun back() {
        if (busy) return
        focus.clearFocus()
        when {
            linkSent -> linkSent = false
            confirmation -> confirmation = false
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
            if(page==3 && account.email!=null) {
                Image(painterResource(R.drawable.mark),null,Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)))
                Text("PitchPerfect",Modifier.padding(start=7.dp),fontFamily=display,fontSize=18.sp)
            }
            if(page<3 || account.email==null) LanguageButton()
            if (page < 3) TextButton(onClick = { page = 3 }) {
                Text(uiLabel("Skip"), fontSize = 16.sp, fontFamily = display)
            }
        }
        if (page < 3) {
            Intro(page, choice, select = {
                choice = it
                prefs.edit().putString("goal", goals[it].mode).apply()
            }, next = { page++ })
        } else {
            val scroll = rememberScrollState()
            LaunchedEffect(creating, confirmation, linkSent, account.email) { scroll.scrollTo(0) }
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f)
                .verticalScroll(scroll).padding(bottom = 20.dp)) {
                val signedIn = account.email
                if (signedIn != null) {
                    Profile(scope, account, signedIn, busy, { busy = it }, statsContent, onDone)
                } else {
                    SignIn(scope, account, creating, { creating = it }, confirmation, { confirmation = it },
                        linkSent, {linkSent=it}, busy, { busy = it }, onDone,guest?:onDone)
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
                    Penguin(Modifier.align(Alignment.CenterHorizontally).size(164.dp), choice,look=practiceLook(choice))
                    Title("What’s", "coming up?",tr("","किसकी तैयारी है?","कशाची तयारी आहे?","என்ன பயிற்சி?"))
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        goals.forEachIndexed { i, goal ->
                            val selected = choice == i
                            val background by animateColorAsState(if (selected) gold else wash,
                                tween(165), label = "Practice choice")
                            Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(19.dp))
                                .background(background)
                                .selectable(selected, role = Role.RadioButton, onClick = { select(i) })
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
                    Penguin(Modifier.size(108.dp).align(Alignment.CenterHorizontally),mode=selected.ordinal%3,interactive=true)
                    Text(uiLabel("What trips you up?"),fontFamily=display,fontSize=29.sp,lineHeight=35.sp)
                    Text(uiLabel(selected.tip),Modifier.padding(vertical=12.dp),fontSize=17.sp,color=muted)
                    FocusChoices(selected){
                        selected=it
                        context.getSharedPreferences("practice",Context.MODE_PRIVATE).edit().putString("pipFocus",it.name).apply()
                    }
                } else Example(goals[choice])
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp)
            .semantics { contentDescription = "Step ${page + 1} of 3" },
            horizontalArrangement = Arrangement.Center) {
            repeat(3) { index ->
                val width by animateDpAsState(if (index == page) 32.dp else 9.dp,
                    tween(200), label = "Step indicator")
                Box(Modifier.padding(horizontal = 3.dp).size(width, 8.dp)
                    .background(if (index == page) ink else Color(0xffcbc7bd), CircleShape))
            }
        }
        Action("Next", false, next)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Example(goal: Goal) {
    var revised by rememberSaveable(goal.mode) { mutableStateOf(false) }
    Title("Keep it", "short.",tr("","कम शब्दों में कहें","थोडक्यात सांगा","சுருக்கமாகச் சொல்லுங்கள்"))
    Text(uiLabel("Try saying both versions out loud. Which one feels easier?"), color = muted,
        fontSize = 18.sp, lineHeight = 26.sp)
    Column(Modifier.fillMaxWidth().padding(top = 22.dp).clip(RoundedCornerShape(26.dp))
        .background(panelInk).padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(goal.mode, Modifier.size(24.dp), gold)
            Text(uiLabel(goal.label), Modifier.padding(start = 10.dp), fontFamily = display,
                fontSize = 16.sp, color = gold)
        }
        AnimatedContent(revised, label = "Shorter answer",
            transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(120)) }) {
            Text("“${if (it) goal.shorter else goal.first}”",
                Modifier.fillMaxWidth().padding(top = 15.dp).heightIn(min = 126.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                fontFamily = display, fontSize = 23.sp, lineHeight = 30.sp, color = cream)
        }
        TextButton(onClick = { revised = !revised }, contentPadding = PaddingValues(0.dp)) {
            Text(if (revised) uiLabel("Show original") else uiLabel("Show shorter answer"), color = gold,
                fontFamily = display, fontSize = 17.sp)
        }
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
    confirmation: Boolean, setConfirmation: (Boolean) -> Unit,
    linkSent:Boolean, setLinkSent:(Boolean)->Unit,
    busy: Boolean, setBusy: (Boolean) -> Unit, onDone: () -> Unit, guest:()->Unit
) {
    val focus = LocalFocusManager.current
    var email by remember { mutableStateOf("") }
    // Keep sensitive input in this composition only, including when the activity is recreated.
    var password by remember(creating, confirmation) { mutableStateOf("") }
    var typingPassword by remember(creating,confirmation){mutableStateOf(false)}
    var visible by remember(creating, confirmation) { mutableStateOf(false) }
    var error by remember(creating, confirmation) { mutableStateOf<String?>(null) }
    var waitUntil by remember { mutableLongStateOf(0L) }
    var waitSeconds by remember { mutableIntStateOf(0) }
    var requestedAgain by remember(confirmation) { mutableStateOf(false) }
    fun startCooldown() {
        waitSeconds = 60
        waitUntil = android.os.SystemClock.elapsedRealtime() + 60_000L
    }
    LaunchedEffect(waitUntil) {
        while (waitSeconds > 0) {
            kotlinx.coroutines.delay(1000)
            waitSeconds = ((waitUntil - android.os.SystemClock.elapsedRealtime() + 999L) / 1000L)
                .coerceAtLeast(0).toInt()
        }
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
        visible = false
        setBusy(true)
        scope.launch {
            try {
                val signedIn = if (creating) account.signUp(address, password) else {
                    account.signIn(address, password)
                    true
                }
                if (!signedIn) {
                    startCooldown()
                    setCreating(false)
                    setConfirmation(true)
                } else {
                    onDone()
                }
            } catch (e: AccountError) {
                if (e.needsConfirmation) {
                    setCreating(false)
                    setConfirmation(true)
                } else error = e.message ?: "Couldn’t connect. Please try again."
            } finally {
                setBusy(false)
            }
        }
    }
    var sendingLink by remember{mutableStateOf(false)}
    fun sendLink(){
        if(busy || waitSeconds>0)return
        focus.clearFocus()
        val address=email.trim()
        if(!Patterns.EMAIL_ADDRESS.matcher(address).matches()){
            error="Enter a valid email address."
            return
        }
        password=""
        visible=false
        error=null
        sendingLink=true
        setBusy(true)
        scope.launch{
            try{
                account.sendSignInLink(address)
                startCooldown()
                setLinkSent(true)
            }catch(e:AccountError){
                error=e.message?:"Couldn’t request a sign-in link."
            }finally{sendingLink=false;setBusy(false)}
        }
    }
    if(linkSent){
        Penguin(Modifier.size(110.dp).align(Alignment.CenterHorizontally),mode=2,look=PipLook.Greeting)
        Title("Check your","inbox.",tr("","अपना ईमेल देखें","ईमेल पहा","மின்னஞ்சலைப் பாருங்கள்"))
        Text(email.trim(),fontFamily=display,fontSize=18.sp,lineHeight=24.sp)
        Message(uiLabel("Open the newest sign-in email on this phone. Tap the link and choose PitchPerfect if prompted."))
        Message(uiLabel("Only existing accounts receive a sign-in link. Check Spam if it’s missing."))
        error?.let{Message(it,true)}
        OutlinedButton({sendLink()},enabled=!busy && waitSeconds==0,
            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),shape=RoundedCornerShape(17.dp)){
            Text(when{
                sendingLink->uiLabel("Requesting link…")
                waitSeconds>0->"Resend in ${waitSeconds}s"
                else->uiLabel("Resend sign-in link")
            },fontFamily=display,fontSize=17.sp)
        }
        TextButton({error=null;setLinkSent(false)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
            Text(uiLabel("Back to sign in"),fontFamily=display,fontSize=17.sp)
        }
    }else if (confirmation) {
        Penguin(Modifier.size(110.dp).align(Alignment.CenterHorizontally))
        Title("Confirm your", "email.",tr("","ईमेल की पुष्टि करें","ईमेलची पुष्टी करा","மின்னஞ்சலை உறுதிப்படுத்தவும்"))
        Text(email.trim(), fontSize = 18.sp, fontFamily = display, color = ink)
        Message("New here? Look for “Confirm your email address” from Supabase in your inbox or spam folder.")
        Text(uiLabel("Already confirmed?"), fontFamily = display, fontSize = 19.sp)
        Message("Sign in with your original password. Creating the account again won’t send a new link or change your password.")
        Action(uiLabel("Go to sign in"), busy) { setConfirmation(false) }
        TextButton(onClick = {
            if (!busy && waitSeconds == 0) {
                error = null
                requestedAgain = false
                setBusy(true)
                scope.launch {
                    try {
                        account.resendConfirmation(email)
                        requestedAgain = true
                        startCooldown()
                    } catch (e: AccountError) {
                        error = e.message ?: "Couldn’t request another link."
                    } finally { setBusy(false) }
                }
            }
        }, enabled = !busy && waitSeconds == 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(when {
                busy -> uiLabel("Requesting link…")
                waitSeconds > 0 -> "Resend link in ${waitSeconds}s"
                else -> uiLabel("Resend confirmation link")
            }, fontFamily = display, fontSize = 17.sp)
        }
        if (error != null) Message(error.orEmpty(), error = true)
        else if (requestedAgain) Message("Link requested. Only accounts awaiting confirmation can receive a new link.")
    } else {
        val compact = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current)>0
        Row(Modifier.fillMaxWidth().padding(top=if(compact)0.dp else 16.dp,bottom=9.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).arrive(creating,vertical=6)) {
                if(compact || appLanguage!="en"){
                    Text(if(creating)uiLabel("New account") else uiLabel("Welcome back"),fontFamily=display,fontSize=23.sp)
                }else{
                    Text(if(creating)"Join" else "Welcome",fontFamily=display,fontSize=35.sp,lineHeight=39.sp,letterSpacing=(-1.4).sp)
                    Text(if(creating)"Pip." else "back.",fontFamily=accent,fontSize=49.sp,lineHeight=51.sp)
                }
            }
            Penguin(Modifier.size(if(compact)58.dp else 112.dp),mode=if(error!=null)1 else if(email.isNotBlank())2 else 0,
                interactive=true,talking=busy,eyesClosed=typingPassword || visible)
        }
        if(!compact)Text(if(creating)uiLabel("Already signed up? Sign in with your original password.") else uiLabel("Sign in to restore your streak and XP."),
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
        OutlinedTextField(email,{email=it;error=null},field.semantics{contentDescription=uiLabel("Email address")},
            enabled=!busy,isError=emailError,singleLine=true,colors=colours,
            placeholder={Text("you@example.com",fontSize=17.sp)},shape=RoundedCornerShape(17.dp),
            textStyle=LocalTextStyle.current.copy(fontSize=18.sp),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email,imeAction=ImeAction.Next),
            keyboardActions=KeyboardActions(onNext={focus.moveFocus(FocusDirection.Down)}))
        if(emailError)Message(error.orEmpty(),true)
        Text(uiLabel("Password"),fontFamily=display,fontSize=17.sp,modifier=Modifier.padding(top=if(emailError)0.dp else 14.dp,bottom=6.dp))
        OutlinedTextField(password,{password=it;error=null},field.onFocusChanged{typingPassword=it.isFocused}
            .semantics{contentDescription=uiLabel("Password")},enabled=!busy,isError=passwordError,singleLine=true,colors=colours,
            placeholder={Text(if(creating)uiLabel("At least 8 characters") else uiLabel("Enter password"),fontSize=17.sp)},
            shape=RoundedCornerShape(17.dp),textStyle=LocalTextStyle.current.copy(fontSize=18.sp),
            visualTransformation=if(visible)VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,imeAction=ImeAction.Done),
            keyboardActions=KeyboardActions(onDone={submit()}),
            trailingIcon={
                TextButton(onClick={visible=!visible},enabled=!busy){
                    Text(if(visible)uiLabel("Hide") else uiLabel("Show"),fontSize=16.sp,fontFamily=display)
                }
            })
        if(!emailError)error?.let{Message(it,error=true)}
        Spacer(Modifier.height(if(error!=null)6.dp else 20.dp))
        Action(when {
            busy && creating -> uiLabel("Creating account…")
            sendingLink -> uiLabel("Sign in")
            busy -> uiLabel("Signing in…")
            creating -> uiLabel("Create account")
            else -> uiLabel("Sign in")
        }, busy) { submit() }
        if(!creating)OutlinedButton({sendLink()},enabled=!busy && waitSeconds==0,
            modifier=Modifier.fillMaxWidth().padding(top=10.dp).heightIn(min=54.dp),
            shape=RoundedCornerShape(18.dp)){
            Text(when{
                sendingLink -> uiLabel("Requesting link…")
                waitSeconds>0 -> "Email link available in ${waitSeconds}s"
                else -> uiLabel("Email me a sign-in link")
            },fontFamily=display,fontSize=17.sp,lineHeight=22.sp)
        }
        TextButton(onClick = {
            focus.clearFocus()
            setCreating(!creating)
        }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(if (creating) uiLabel("Already have an account? Sign in") else uiLabel("Create an account"),
                fontFamily = display, fontSize = 16.sp, lineHeight = 22.sp)
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = wash)
    TextButton(onClick = { focus.clearFocus(); guest() }, enabled = !busy,
        modifier = Modifier.fillMaxWidth()) {
        Text(uiLabel("Continue as guest"), fontSize = 17.sp, fontFamily = display,color=muted)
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

@Composable private fun BackupStatus(account:Account){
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
