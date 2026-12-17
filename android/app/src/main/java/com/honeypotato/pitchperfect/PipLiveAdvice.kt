package com.honeypotato.pitchperfect

internal fun moveAdvice(move:NextMove,topic:String)=when(move){
    NextMove.METHOD->tr("Walk through one test you ran.","एक परीक्षण के चरण बताएँ।","एका चाचणीचे टप्पे सांगा.","ஒரு சோதனையை எப்படி செய்தீர்கள்?")
    NextMove.PROOF->tr("What evidence supports that point?","इसका क्या सबूत है?","याचा पुरावा काय आहे?","அதற்கு என்ன ஆதாரம் உள்ளது?")
    NextMove.DETAIL->tr("Give one specific example.","अपने काम का एक उदाहरण दें।","तुमच्या कामाचे एक उदाहरण द्या.","உங்கள் பணியிலிருந்து ஓர் உதாரணம் சொல்லுங்கள்.")
    NextMove.OUTCOME->tr("What changed after that?","उसके बाद क्या बदला?","त्यानंतर काय बदललं?","அதன் பிறகு என்ன மாறியது?")
    NextMove.ROLE->tr("What did you do for the team?","टीम में आपने क्या किया?","संघासाठी तुम्ही काय केलं?","குழுவில் உங்கள் பங்கு என்ன?")
    NextMove.AUDIENCE->tr("Who would use this first?","इसे सबसे पहले कौन इस्तेमाल करेगा?","हे सर्वात आधी कोण वापरेल?","இதை முதலில் யார் பயன்படுத்துவார்கள்?")
    NextMove.CLOSE->if(topic=="Pitch")tr("Close with what you need next.","अब आपको क्या चाहिए, बताएँ।","पुढे काय हवं ते सांगा.","அடுத்து என்ன தேவை என்று கூறுங்கள்.")
        else tr("End with one thing you learnt.","अंत में एक सीख बताएँ।","शेवटी एक शिकलेली गोष्ट सांगा.","கற்றுக்கொண்ட ஒன்றைக் கூறி முடிக்கவும்.")
}

internal fun deliveryAdvice(meter:Meter):String?{
    val cue=meter.cue
    val word=Moment(0,cue,"").habitWord()
    return when{
        meter.signal==VoiceSignal.Clipping->tr("Move a little away from the mic.","माइक से थोड़ा दूर जाएँ।","माइकपासून थोडे दूर जा.","மைக்கிலிருந்து சிறிது விலகவும்.")
        cue=="Long pause" || cue=="Continue when ready"->tr("Take a breath. Then finish the thought.","साँस लें और बात पूरी करें।","श्वास घ्या आणि वाक्य पूर्ण करा.","மூச்செடுத்து வாக்கியத்தை முடிக்கவும்.")
        meter.signal==VoiceSignal.Silent->tr("Try your opening line out loud.","पहली पंक्ति बोलकर देखें।","पहिले वाक्य मोठ्याने बोला.","முதல் வரியைச் சத்தமாகச் சொல்லுங்கள்.")
        meter.signal==VoiceSignal.Fading->tr("Keep the last words as clear as the first.","अंतिम शब्द भी साफ़ बोलें।","शेवटचे शब्दही स्पष्ट बोला.","கடைசி வார்த்தைகளையும் தெளிவாகச் சொல்லவும்.")
        meter.signal==VoiceSignal.Soft->tr("Come a little closer to the mic.","माइक के थोड़ा पास आएँ।","माइकजवळ थोडे सरका.","மைக் அருகில் வரவும்.")
        cue=="Slow down a little" || meter.signal==VoiceSignal.Rushing->tr("Pause between your main points.","मुख्य बातों के बीच रुकें।","दोन मुद्द्यांमध्ये थोडे थांबा.","கருத்துகளுக்கு இடையில் இடைவெளி விடவும்.")
        word!=null && cue.startsWith("Possible restart")->tr("After “$word”, try finishing the sentence.","“$word” के बाद वाक्य पूरा करें।","“$word” नंतर वाक्य पूर्ण करा.","“$word”க்குப் பின் வாக்கியத்தை முடிக்கவும்.")
        word!=null->tr("Try a quiet pause instead of “$word”.","“$word” की जगह थोड़ा रुकें।","“$word” ऐवजी क्षणभर थांबा.","“$word”க்கு பதில் சற்று நிறுத்தவும்.")
        else->null
    }
}

internal fun cameraAdvice(status:String,scene:Exposure?):String=when{
    status=="Add light in front" && scene==Exposure.DARK->
        tr("Try a lamp behind your phone","फ़ोन के पीछे लैंप रखें","फोनच्या मागे दिवा ठेवा","போன் பின்னால் விளக்கு வைக்கவும்")
    status=="Show face and shoulders" && scene==Exposure.BRIGHT->
        tr("Move away from glare","तेज़ रोशनी से हटें","प्रखर प्रकाशापासून दूर व्हा","அதிக ஒளியிலிருந்து விலகவும்")
    else->statusLabel(status)
}

internal fun closingAdvice(topic:String)=when(topic){
    "Interview"->tr("Wrap up with your impact.","अंत में अपना असर बताएँ।","शेवटी परिणाम सांगा.","உங்கள் பங்களிப்பின் விளைவைக் கூறவும்.")
    "Pitch"->tr("Leave them with one clear next step.","आगे का एक कदम बताएँ।","पुढची एक कृती सांगा.","அடுத்த படியைக் கூறுங்கள்.")
    else->tr("Finish with your key finding.","अंत में मुख्य नतीजा बताएँ।","मुख्य निष्कर्ष सांगून थांबा.","முக்கிய முடிவைக் கூறி முடிக்கவும்.")
}
