package com.honeypotato.pitchperfect

internal fun nextQuestion(mode:String, answer:String):String =
    frameQuestion(roleFor(mode),"en",answer,"",QuestionTrail()).fallback
