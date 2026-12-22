# PitchPerfect for Android 1.2.0

A native Smart Education prototype for students to practise a project viva, interview or pitch. Built with Kotlin, Jetpack Compose, CameraX, ML Kit Pose and Vosk. This project runs independently of the website.

## Start with your voice

Pick a goal, choose a stronger opening and try it aloud. Setup prepares bundled speech recognition on the phone. To add Gemma on a compatible phone, opt into the separate download (2.34 GB). Pause and resume as needed. The app checks the file before use. The developer installation script below is optional.

[Download the signed APK](https://github.com/ryanfer123/PitchPerfect/releases/tag/android-v1.2.0). Sign in with email and password during onboarding or from **Account** to save progress to Supabase. Registration currently skips email confirmation. Use an address you control for password recovery. Guest mode is optional.

Version 1.2.0 uses a permanent application ID and release signer. It installs alongside the older 1.1.0 and 1.0.1 guest previews. Keep those apps to retain their local history.

## Review a take

In a review, tap a flagged moment to see its tip and move the marker. The current review can show the volume trace for that take. History keeps the question, settings and summary with coaching cues. Tap **Improve my answer** to review the current transcript and request a rewrite with one follow-up. Choose **Practise this question** to open it as a new prompt. You can check the wording before starting the microphone. On the current review, tap or slide along the speaking rhythm curve to compare estimated pace by time interval. The curve needs at least ten seconds and recognised speech.

## Adaptive questions

Choose a topic for your viva, pitch or interview. Pip waits for your choice before generating a question. Each mode remembers its topic for this session. Tap the topic to change it, swipe for another question or write your own. **Try again** on a review keeps the original. Tap the illustrated follow-up in a fresh review to practise the next question.

In **Voice rehearsal**, **Ask Pip** and answer reviews, Pip chooses what to probe from the role and the answer. For example, an interviewer can ask about individual responsibility after a group answer. An examiner can probe sampling bias. A judge can ask who pays. When installed, Gemma generates openings and follow-ups for Practice, Sparring and open-ended Training. Choose your role, project or idea first. Set the panel, pressure and speaking time (1, 2, 3 or 5 minutes) or supply your own opening. Choose **Practise aloud** to let your answer shape the next question. **Timer only** keeps the scenario without opening the mic.

Pip uses local rules to choose a short prompt, a deeper probe or a challenge. It can slow down its spoken reply. A direct request for help or several cues together can narrow the next question. A supported claim can invite a counterexample. A clear answer after help returns to a normal probe first. Gemma writes a question using the role, topic, earlier turns and current answer. If generation fails during a live interview, retry or switch to guided prompts. Repeated wording and some common paraphrases are checked against recent questions. Sparring reuses up to eight unused opening previews for matching panel settings while the screen stays open. It never caches answers or follow-ups. The guided decks are finite and eventually cycle.

English and Hindi voice rehearsals compare eligible speech with the same profile, mode and language after three prior samples. The rolling window keeps at most eight sets of rates for words, pauses and repairs. Review uses existing practice summaries. Marathi, Tamil and typed conversations rely on wording. The question history keeps up to 32 fingerprints per role and language. Both windows stay on the device and clear with Pip’s learning. The tone rules never change XP. They do not measure confidence, diagnose emotion or train model weights.

The design draws on [contingent support and fading](https://www.tandfonline.com/doi/full/10.1080/10508406.2018.1522258), [variation in disfluencies](https://pmc.ncbi.nlm.nih.gov/articles/PMC4203439/) and [bias in judging vocal confidence](https://pubmed.ncbi.nlm.nih.gov/35649917/). The thresholds are prototype choices. They have not been validated on a student population.

## Practice and account

On Practice, tap or slide between **Voice** and **Live**, then tap **Start**. Choosing a mode by itself does not start capture.

- **Voice** keeps the waveform, timer, speaking outline, delivery readings and Pip’s suggestions. The camera stays off.
- **Live** uses the front camera as a full-screen mirror. The timer, question and speaking outline stay visible. Tap the question to expand it, tap any outline stage to move, or tap Pip for a hint. A small camera indicator shows framing and lighting separately so you can still see speech advice. Tap **Voice** to turn off the camera without restarting the timer. The next attempt will also use Voice until you select Live again. Both modes end with the same review. Video is never recorded to a file.

The timer on Practice opens the same session controls as **Account → Session settings**. Swipe a question in either direction, tap the arrow for the next one or tap the question number to choose or write a prompt. Tap the numbered outline for a phrase hint. After signing in, open **Progress** and tap the streak or XP meter for dates, current and best streaks, and XP. A qualifying spoken answer earns 10 XP and the first completion of a distinct solo drill each day earns 5 XP. A spoken answer needs voice, 10 seconds and 5 recognised words. The goal is 20 XP and the cap is 50 per day in India. A single qualifying activity keeps the streak going.

Guests can practise without signing in. Supabase calculates streaks and XP from confirmed credit. After sign-in, automatic backup merges completed drills and saves the practice goal, weekly target, planned event and date, reminder hour, theme, session settings and language preferences. Check **Account** or **Manage account** for sync status. If a save is pending, reconnect and wait for confirmation before uninstalling. On a fresh install, sign in to the same account to restore the backup. Grant Android permissions again as needed.

Recordings, transcripts, review history, ignored words, drill rotation and personal coaching samples are excluded from the backup. Reinstall the optional Gemma model separately after uninstalling. Completing a drill while signed in can earn XP. Restoring a checkmark cannot.

## How Pip coaches a Live answer

The on-device pose detector looks for a stable baseline before giving posture suggestions. Pip keeps framing in a separate indicator so a dark room cannot hide a speaking cue. A detected gesture can take priority over a speaking cue. Tap Pip to open the current outline hint.

Voice and Live can prompt you about an extended pause, a possible restart, a burst of fast speech, sustained overload, quiet input or fading volume. These are estimates from local recognition and signal levels. They do not measure confidence. The extra delivery suggestions do not earn or deduct points.

With the optional Gemma package installed, Live also checks exposure from a 96 × 144 monochrome thumbnail and selects a follow-up from short speech excerpts. A thumbnail can be sampled after the first second and then at most once every 36 seconds. An eight-second speech excerpt needs at least four recognised words of progress and an unchanged speaking stage. There is a gap of at least nine seconds between excerpts. The model returns a category. The app checks the stage and time before showing a localised suggestion. Framing and delivery cues work during model startup. A hot device can skip these model checks. Closing Live or switching to Voice cancels the Live inference stream. No camera image or audio clip is written to disk or sent to the account backend.

## Before you speak

Tap the waveform in the top bar on Practice to open **Room check**. The level guide uses gravity or acceleration. Pip gives a short lighting suggestion using the light sensor when available. The app keeps the previous suggestion near the boundary to prevent flickering. This is separate from the camera's own framing check.

**Test mic** takes five seconds. Stay quiet for two seconds, then speak normally for three. When the contrast is clear, the measured noise floor helps the live pause detector and short voice turns on that input for up to ten minutes. A new check clears it. The test does not save audio, earn XP or change account settings. **Check framing** opens a separate preview. During camera coaching, sustained darkness while the pose is lost triggers a lighting suggestion. A dark frame never counts as poor posture.

## Voice and camera practice

Choose **Account → App language** or the language button during onboarding. Select English, Hindi, Marathi or Tamil to preview a greeting from Pip. Confirm in the selected language to apply it or cancel to keep the previous choice. English training exercises and some secondary guidance remain in English.

In **Training → Talk to Pip**, describe a speaking problem aloud or tap **Type a question**. Pip gives one technique and links directly to a drill. Try **I rush** to open **Speak in beats**, or **I go blank** for **Think on your feet**. Those shortcuts work without a microphone or Gemma. A coaching request never counts as a panel answer or updates the delivery baseline.

For panel questions, choose **Training → Sparring**. For a spoken rehearsal of the current practice prompt, tap the mic next to **Ask Pip**. Select a conversation language, listen to the question, speak and tap **Finish answer**. Turn **Read replies aloud** off for text replies. Closing the sheet clears the exchange. Voice conversations are separate from scored English sessions.

- English and Hindi use the bundled [Vosk speech models](https://alphacephei.com/vosk/models), with up to 45 seconds per turn. The Hindi model is vosk-model-small-hi-0.22 under Apache 2.0. With the optional Gemma model, Talk to Pip also checks nonempty turns up to 20 seconds using a second transcription. It keeps the Vosk text on timeout or a failed check. Live scored sessions keep Vosk word timestamps.
- If a word is wrong, use **Your answer → Edit → Update feedback**. This repeats the same turn with the corrected text. It does not add a turn or save training data.
- Marathi and Tamil use the optional Gemma checkpoint for up to 20 seconds per turn with [LiteRT-LM audio input](https://developers.google.com/edge/litert-lm/android). Without it, the app checks Android's [on-device recognition](https://developer.android.com/reference/android/speech/SpeechRecognizer) service. Language packs and accuracy vary by device.
- Gemma generates spoken coaching text. If generation fails, Talk to Pip uses local speaking tips and Voice rehearsal uses local follow-up prompts. Playback uses installed [Android speech voices](https://developer.android.com/reference/android/speech/tts/Voice) that do not require network access. If Marathi output is missing, there is an optional Hindi voice for reading Marathi text.
- In Practice, open the timer, choose **Live** and tap **Check framing** to practise positioning without the mic. **Room check** also offers this preview. Pose and movement cues use CameraX, ML Kit and phone sensors. Camera feedback appears in the review when available.

## Training and reviews

**Start drill** opens the recommendation shown above it. With no history, Viva starts with Project viva, Interview with Placement interview and Pitch with Hackathon final. Completing an exercise advances that mode’s warm-up sequence. A chosen goal, recurring delivery cue or check-in can keep the same skill in focus with new material. During an interview, a short answer can change the very next question. Eligible spoken answers of at least 10 seconds and five recognised words also contribute to the profile’s local coaching summaries. Guided line readings retain their intended order.

**Speak in beats** rotates through a set of practice lines. **Project viva** asks for your subject and builds a round around it. Reopen the drill or choose **Try again** to get another one. The pace exercise gives each sentence a time allowance based on word count. Project viva changes both the question and how much follow-up pressure to apply. A completed set counts towards progression. **Still tricky** and **Felt easier** can adjust the next level. Timers measure elapsed time only.

On the session screen, tap a stage name to jump to that part of your answer, or move through it with **Back** and **Next**. Pip and **Hint** both open a phrase suggestion. **End & review** stays at the bottom.

In **Recent reviews**, choose a mode to filter the list. Tap a point on the pace chart and use its heading to open the take. Short answers and recordings without detectable speech have separate labels.

## Personal patterns and reminders

Open **Progress → What Pip noticed** to see an observation and a suggested next step. Tap the heading to inspect cues, ignore a recurring word, restore it or clear coaching memory. The pattern summary omits unavailable readings. Reviews remain on the device.

**Account → Pip reminders** are off by default. Choose 8 am, 4 pm or 7 pm and save to request permission. The system schedules an approximate local alert and skips days with completed training or spoken practice. Tapping it opens Training. Reopen the app after a restart to re-arm the schedule. The alert contains no performance details.

## Train with Pip

Use **Practice goal** in Account or Coach Pip to choose pace, fillers, flow, clarity, volume or posture. Automatic mode learns from speaking signals and voluntary drill check-ins. After training, **Felt easier** suggests a new challenge and **Still tricky** offers a smaller step. Local summaries are separated by profile.

Tap the penguin on Practice, or **Ask Pip** from Progress or a review. With Gemma installed, use suggested starters or type an answer. Pip receives the current question, practice settings and the two latest exchanges. A current review can include up to 460 characters of recognised speech. Outside a review the app can use the latest same-mode metrics. Leaving the conversation clears its messages. A chosen follow-up becomes the next practice prompt. If you complete a spoken session, its question becomes part of local history.

- In **Training → Sparring**, pick a [panel](../docs/sparring-sources.md), topic, pressure level and optional opening question. Choose **Live interview**. Your panel speaks first and the microphone opens after each spoken prompt. Answer in English, then pause or tap **Finish answer**. The next question responds to your answer, recent questions and delivery. Choose 1, 2, 3 or 5 minutes of speaking time. The number of questions depends on your answers. Only accepted speaking turns count. The clock pauses for Pip and retries. You can finish your final turn up to the normal per-answer limit. At the end, review the transcript and one cue per turn. The last review stays in memory while Sparring is open. You can clear it or exit Sparring. Optional camera coaching runs on the phone. Timed drills and an optional Gemma text mode are also available.
- In **Training → Word game**, try usage, word stress or meaning. Word duel gives two people four different questions each and keeps scores for that match only.
- In **Training → Keyword challenge**, say a short answer using all three words. Open it in Practice for a spoken attempt. A review checks those exact words against recognised speech. Recognition errors affect this check.
- In a current **Review**, tap or slide along the speaking rhythm curve and choose **Rehearse this part**. Check the excerpt, choose text size and words per minute, then read it at that pace. This uses recognised words and their timestamps. The exercise never captures or splices audio.
- **Progress → Set a date** offers shortcuts and a calendar. The suggested drill changes as the date approaches. **Account** switches light and dark themes.

## Build

Debug builds work as a guest without configuration. Release builds require an ignored `android/client.local.json` or `PITCHPERFECT_CLIENT_FILE` pointing to a file outside Android assets. Supply only the project URL and an `sb_publishable_` client key in the JSON fields `url` and `publishable`. Never include a server key. The hosted backend needs email/password auth, the existing recovery redirect, owner-only training completions and the authenticated practice progress function.

Build with `./gradlew :app:assembleRelease` from this directory. From the repository root, run `bash android/scripts/sign-release.sh "$ANDROID_HOME/build-tools/36.0.0" dist` with `PITCHPERFECT_KEYSTORE` pointing to the persistent release keystore (alias `pitchperfect`) and `PITCHPERFECT_STORE_PASSWORD` supplied by your secure signing environment. The script checks the application ID, version, signature, native architectures, alignment and compiled client before writing the APK and its SHA-256 file. Preserve the signer for future updates.

Open this folder in Android Studio. Use JDK 17, Android SDK 36 and Gradle 8.14.3 through the included wrapper. Android 8 or later, arm64-v8a or x86_64. The first build resolves dependencies over the network.

    ./gradlew assembleDebug testDebugUnitTest
    ./gradlew assembleDebugAndroidTest

The debug APK is in app/build/outputs/apk/debug/. The automated device test has its own fixture with generated English speech followed by 3.2 seconds of silence.

## Add Gemma 4 E2B to the private debug build

Use adb with the desired phone selected. Retain the signing key for in-place updates. From the Android project folder run

```sh
./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
./scripts/install-gemma.sh
```

The script downloads the [GPU checkpoint](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/blob/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it-gpu.litertlm) to the computer, checks SHA-256 and copies it to app-private storage over adb. Pass an existing model file as the first argument to reuse a local copy. Allow 2.34 GB on the phone plus runtime workspace. The script uses run-as and requires a debuggable build. Clearing app data or uninstalling removes the model.

The installed model uses [LiteRT-LM](https://ai.google.dev/edge/litert-lm/android) with GPU acceleration. This checkpoint lacks the CPU graph. The coach reuses the engine within the sheet and starts a new conversation for each request. Closing the sheet releases it. With no checkpoint, the answer rewrite tool checks Gemini Nano availability via AICore. Typed Pip conversations require Gemma. If GPU initialisation fails, retry to check Nano. The app also has rule-based follow-ups. No speech or transcript goes to a cloud model.

## Progress and milestones

Weekly activity uses confirmed days in India. The optional warm-up widget opens Training without displaying personal coaching details on the launcher.

Tap a milestone to practise a speaking answer, the daily exercise or your next campus drill. Milestones use credited account activity.

## Try a session

Open **Account → Session settings → Phone setup** for a live level guide. The microphone and camera stay off for setup. During optional camera coaching, a jolt or rotation detected by the accelerometer or gyroscope pauses feedback for at least 900 ms. The app needs 15 stable frames for calibration. Without motion sensors the camera can still provide approximate cues. No sensor readings are stored.

1. Select a prompt. Choose Voice or Live. Live posture cues require the front camera. Place the phone at eye level with your nose and both shoulders visible. Hold a comfortable position as calibration starts.
2. Start practice and grant microphone access. The first session unpacks a local Indian English model. Speak in English, leave a pause of three seconds and continue. Use Next to step through the outline.
3. End early or wait for the chosen time limit. Review the estimated words per minute, possible filler words, long pauses and posture changes. Try again with the same prompt. History keeps up to ten reviews and can be cleared.

## Limits

- Network access supports optional question refreshes and account features. The app processes audio and camera frames in memory. Reviews store the question, date, session settings, duration, estimated word count, signal presence, optional end-volume and posture checks, and cue timestamps with short drill text. They do not store full transcripts or recordings.
- Pace is an estimate over the entire session including pauses. It requires five seconds and a recognised word. Rapid delivery is flagged above the selected alert threshold (175 wpm by default) after ten seconds. Recognition errors can affect both pace and filler counts. No claim of Hindi or Hinglish transcription accuracy.
- The energy gate marks gaps of at least 2.5 seconds after sound. Background noise and microphone gain can cause errors. A trailing silence can count as a gap.
- Posture compares the vertical nose-to-shoulder distance normalised by shoulder width with the first 15 usable frames. It needs a sustained change for 1.8 seconds and cannot assess every type of movement. It is not an anatomical assessment.
- The speaking outline is manual. Personal challenges compare repeated answers to the same question at matching time and pace settings. They do not grade content or subject knowledge.

- Headphone alerts are opt-in on Android 16 or later. They require a single supported wired, USB or Bluetooth LE headset. Classic Bluetooth speakers and uncertain routes are excluded.

## Model

The unmodified [Vosk Indian English mobile model](https://alphacephei.com/vosk/models) is bundled in app/src/main/assets/english.zip. SHA-256 20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7. See assets/NOTICE.txt and the license files.

## Device compatibility

The microphone first requests 16 kHz mono PCM with the voice recognition preset. It can fall back to the standard mic or to 48 kHz with filtering and conversion to the same 100 ms analysis frames. Permission denial stops setup. When CameraX cannot bind front preview and pose analysis together, the app retries preview alone. Before a demo on a different phone, verify mic access, framing, device stability and local model availability on that device.

## Local speech checks

Run the Android instrumentation class `RegionalBench` with the runner argument `split` set first to `dev` and then to `test` on a test device with Gemma installed. The app-private files `regional-dev.jsonl` and `regional-test.jsonl` contain synthetic references, PCM hashes, paired transcripts and timings. Score the exported files with `python3 scripts/score_speech.py regional-dev.jsonl regional-test.jsonl`. The Marathi fixtures use a Hindi synthesis voice. The comparisons are small regression checks of prompts and decoding. They do not measure real speaker accuracy or update model weights.


## Camera testing

The normal UI checks use a synthetic backdrop. Only the Android instrumentation class `RealLiveDeviceTest` with explicit runner argument `frontCamera=fixture` opens a real front camera with bundled audio. The optional `extended=yes` argument plays the 16.1-second fixture twice. Run it with an idle, unlocked test phone and camera permission already granted. The probe records stream state and app-generated suggestions, skips account and reward handlers, and does not take a screenshot. `MultimodalSmokeTest` uses synthetic greyscale images and speech. Use runner argument `vision=gpu` for GPU comparison.
