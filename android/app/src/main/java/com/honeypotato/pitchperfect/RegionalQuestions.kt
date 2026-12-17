package com.honeypotato.pitchperfect

// Each row has two openings, two short prompts, two probes and two objections.
private val conversations=mapOf(
    "hi" to listOf(
        "आपके प्रोजेक्ट से किसकी समस्या हल हुई?|आपने यह तरीका क्यों चुना?|आपने पहले क्या किया?|आपको क्या दिखा?|आपने नतीजे की जाँच कैसे की?|कौन सी चीज़ एक जैसी रखी?|इस नतीजे की और क्या वजह हो सकती है?|किस स्थिति में यह तरीका काम नहीं करेगा?",
        "आपने कोई मुश्किल काम कैसे पूरा किया?|आपने नई ज़िम्मेदारी कैसे सँभाली?|आपका पहला कदम क्या था?|आपने किससे मदद ली?|इसमें आपका अपना योगदान क्या था?|इससे आपने क्या सीखा?|आधा समय मिलता तो आप क्या बदलते?|कोई साथी असहमत होता तो आप क्या करते?",
        "आपके विचार की सबसे ज़्यादा ज़रूरत किसे है?|आप कौन सी समस्या हल करना चाहते हैं?|पहला ग्राहक कौन होगा?|शुरुआत कहाँ से करेंगे?|लोग अपना पुराना तरीका क्यों छोड़ेंगे?|आपको कैसे पता चलेगा कि लोग वापस आएँगे?|कोई आपके विचार की नकल करे तो आप क्या करेंगे?|बजट घट जाए तो क्या हटाएँगे?"
    ),
    "mr" to listOf(
        "तुमच्या प्रकल्पामुळे कोणाचा प्रश्न सुटला?|ही पद्धत का निवडली?|आधी काय केलं?|तुम्हाला काय दिसलं?|निकाल कसा तपासला?|कोणती गोष्ट स्थिर ठेवली?|या निकालाचं दुसरं कारण काय असू शकतं?|ही पद्धत कुठे अयशस्वी होईल?",
        "एखादं कठीण काम तुम्ही कसं पूर्ण केलं?|नवी जबाबदारी कशी सांभाळली?|पहिलं पाऊल कोणतं होतं?|कोणाची मदत घेतली?|यात तुमचं स्वतःचं योगदान काय होतं?|यातून काय शिकलात?|निम्मा वेळ मिळाला तर काय बदलाल?|सहकारी असहमत असेल तर काय कराल?",
        "तुमच्या कल्पनेची सर्वात जास्त गरज कोणाला आहे?|तुम्हाला कोणती समस्या सोडवायची आहे?|पहिला ग्राहक कोण असेल?|सुरुवात कुठून कराल?|लोक जुनी पद्धत का सोडतील?|लोक पुन्हा येतात हे कसं तपासाल?|कोणी नक्कल केली तर तुम्ही काय कराल?|बजेट कमी झालं तर काय वगळाल?"
    ),
    "ta" to listOf(
        "உங்கள் திட்டம் யாருடைய சிக்கலைத் தீர்த்தது?|இந்த முறையை ஏன் தேர்ந்தெடுத்தீர்கள்?|முதலில் என்ன செய்தீர்கள்?|என்ன கவனித்தீர்கள்?|முடிவை எப்படிச் சரிபார்த்தீர்கள்?|எதை மாற்றாமல் வைத்திருந்தீர்கள்?|இந்த முடிவுக்கு வேறு என்ன காரணம் இருக்கலாம்?|இந்த முறை எப்போது தோல்வியடையும்?",
        "கடினமான ஒரு வேலையை எப்படி முடித்தீர்கள்?|புதிய பொறுப்பை எப்படிக் கையாண்டீர்கள்?|முதல் படி என்ன?|யாரிடம் உதவி கேட்டீர்கள்?|இதில் உங்கள் பங்கு என்ன?|இதிலிருந்து என்ன கற்றீர்கள்?|பாதி நேரமே இருந்தால் என்ன மாற்றுவீர்கள்?|சக ஊழியர் மறுத்தால் என்ன செய்வீர்கள்?",
        "உங்கள் யோசனை யாருக்கு மிகவும் தேவை?|எந்தச் சிக்கலைத் தீர்க்க விரும்புகிறீர்கள்?|முதல் வாடிக்கையாளர் யார்?|எங்கே தொடங்குவீர்கள்?|மக்கள் பழைய முறையை ஏன் கைவிடுவார்கள்?|மக்கள் மீண்டும் வருவதை எப்படி அறியலாம்?|யாராவது இதை நகலெடுத்தால் என்ன செய்வீர்கள்?|செலவைக் குறைக்க எதை நீக்குவீர்கள்?"
    )
).mapValues{(_,rows)->rows.map{it.split('|')}}

private fun conversation(code:String,mode:String)=conversations.getValue(code)[when(mode){"Viva"->0;"Pitch"->2;else->1}]
internal fun voiceOpenings(code:String,mode:String):List<String>{
    if(code!="en")return conversation(code,mode).take(2)
    return when(mode){
        "Viva"->listOf("Whose problem did your project solve?","Why did you choose your approach?","What surprised you during testing?","Which part of your project was hardest to verify?")
        "Pitch"->listOf("Who needs your idea most, and why?","What would you show us in a one-minute demo?","How do people handle this problem today?","What would convince your first customer?")
        else->listOf("Tell me about a difficult task. How did you handle it?","When did you last take the lead?","How did you respond to a setback?","What have you recently taught yourself?")
    }
}

internal fun regionalQuestions(code:String,mode:String,tone:QuestionTone,answer:String):List<String>{
    val row=conversation(code,mode)
    val cue=when{
        Regex("सर्वे|मतदान|கருத்துக் கணிப்பு|கணக்கெடுப்பு").containsMatchIn(answer)->
            when(code){"hi"->"सर्वे में किसकी राय छूट गई?";"mr"->"सर्वेक्षणात कोणाचं मत राहून गेलं?";else->"கணக்கெடுப்பில் யாருடைய கருத்து விடுபட்டது?"}
        Regex("बजट|बजेट|खर्च|रुप|₹|செலவ|ரூபாய்").containsMatchIn(answer)->
            when(code){"hi"->"सबसे बड़ा खर्च क्या है?";"mr"->"सर्वात जास्त खर्च कशावर होतो?";else->"எதற்கு அதிகம் செலவாகும்?"}
        Regex("मिनट|मिनिट|समय|वेळ|நேரம்|நிமிட").containsMatchIn(answer)->
            when(code){"hi"->"आपने समय कैसे मापा?";"mr"->"वेळ कसा मोजला?";else->"நேரத்தை எப்படி அளந்தீர்கள்?"}
        else->null
    }
    val indices=when(tone){
        QuestionTone.Guide->listOf(2,3,4,5)
        QuestionTone.Explore->listOf(4,5,2,3,6,7)
        QuestionTone.Stretch->listOf(6,7,4,5,2,3)
    }
    return listOfNotNull(cue)+indices.map{row[it]}
}
