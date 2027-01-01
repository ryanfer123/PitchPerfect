# PitchPerfect

**A speaking coach for placement interviews, project vivas and pitches.** Give one answer and Pip builds a rehearsal exercise around the part worth practising next.

[![PitchPerfect, a speaking coach for interviews, vivas and pitches](public/screens/hero.webp)](https://pitchperfect-mu.vercel.app/studio)

[**Open the studio**](https://pitchperfect-mu.vercel.app/studio) · [Product tour](https://pitchperfect-mu.vercel.app/) · [Web demo](https://pitchperfect-mu.vercel.app/pitchperfect-demo.mp4) · [Android demo](https://pitchperfect-mu.vercel.app/pitchperfect-live.mp4) · [Download Android 1.2.0](https://github.com/ryanfer123/PitchPerfect/releases/tag/android-v1.2.0)

## Try it in a minute

1. Choose **Interview**. Enter a target role to generate a question, or select **Custom question** to try this example. Ask “How did your team reduce the lunch queue?”
2. Choose **Record answer**. Say “Basically, we had a long queue at our college canteen. I mean, we opened another counter. Basically, we cut the wait from ten minutes to five.”
3. Check the transcript and choose **Coach my answer**. Use the exercise to revise the answer, then choose **Rehearse this version** or take the **Panel follow-up**.

Try a second answer that leaves out your own contribution. An interviewer can now ask which decision you made. A viva examiner might probe how you measured the wait.

## How OpenUI shapes the session

The web app is the **Application** entry for [Burn The Chat](https://www.burnthechat.com/). The model answers in [OpenUI Lang](https://www.openui.com/docs/getting-started). The [opening question](src/app/api/question/program.ts) becomes a `PanelQuestion` after you choose a subject. Each `Workshop` gives the speaker one action, an editable draft and a follow-up that starts the next take.

| What the speaker needs | What the generated tool lets them do |
| --- | --- |
| Fewer repeated phrases | **Trim** removes selected phrases and can restore the original. |
| A clearer sequence | **Story** lets them re-record, edit or reorder individual beats. |
| A missing example or decision | **Detail** lets them speak the missing fact, check the transcript and add it to the draft. |
| More space between ideas | **Rhythm** lets them record and replay one thought at a time without changing the answer. |

The [coaching logic](src/lib/coach.ts) combines wording, recent questions and practice patterns for the selected panel. Recorded answers can also supply estimated pace and pauses. These cues guide the exercise and difficulty. They cannot measure confidence or verify subject knowledge.

The [Next.js route](src/app/api/coach/route.ts) sends a structured request to the OpenUI Gateway. The [validator](src/lib/validate.ts) parses the response, checks the component tree and rejects issues such as new numbers or repeated questions. The [renderer](src/app/studio/page.tsx) uses only the [registered React components](src/lib/library.tsx). With no gateway key, a timeout, rate limiting or a rejected response, rules build an OpenUI exercise labelled **Local drill**, and a topic gets a built-in question labelled **Local question**. Review suggestions for accuracy before rehearsing.

After **Rehearse this version**, the next review shows **Since your last take** with the change in words, possible fillers and pace. Pace needs two recorded takes. The comparison stays in memory until the speaker changes question or leaves the studio.

## Run the web app

Use Node.js 22.19 or later and npm. From the repository root, run `npm ci`, then `npm run dev`. Open [the studio](http://localhost:3000/studio). Typed practice works without microphone access or an account.

For model-generated workshops, run `npm run generate:apiKey` and follow the OpenUI CLI sign-in, or set `THESYS_API_KEY` in an ignored `.env.local` file. Restart the server after configuration. Keep this variable server-side and set it separately in the deployment environment.

```sh
npm run generate
npm test
npm run lint
npm run typecheck
npm run build
npm start
```

`generate` copies the browser speech worker and regenerates the [OpenUI spec](src/generated/spec.json). Development and production builds run it automatically. The Node tests exercise coaching rules and fallback programs without making paid requests.

For the studio checks that run on every pull request, run `npm install --no-save --package-lock=false playwright`, `npx playwright install chromium` and `node scripts/check-studio.mjs http://127.0.0.1:3000` with the server running. They simulate the microphone, dictation and OpenUI at desktop and phone sizes, so they need no key.

For a Chrome check using the bundled recording, install ffmpeg and Chrome, then run `npm install --no-save --package-lock=false playwright` and `node scripts/check-browser.mjs http://127.0.0.1:3000` with the server running. This exercises a simulated microphone, Indian English transcription, an OpenUI edit, the next question and history reset. Set `REQUIRE_GATEWAY=1` for a live model check.

## Speech and privacy on the web

- Recording requires HTTPS or localhost. Browser dictation may send audio to the browser vendor’s speech service. Dictation restarts if the browser ends it early. If the transcript is empty or words may be missing, and a recording is available, **Transcribe on device** downloads the Indian English Vosk model on demand (about 36 MB).
- **Generating a question** sends your topic, panel, time limit, recent delivery summaries and previous standard or generated questions to the server and may use the OpenUI gateway. It excludes the current draft and audio.
- **Coach my answer** sends text, panel context, recent questions and delivery summaries to the app server, which may forward them to the gateway. The coaching request excludes the audio clip. A local drill can appear after a network request.
- **Switching panels** can reuse an unused generated opening in the current session. Starting an answer consumes the preview. Choosing **New question** requests a fresh one.
- **History** keeps up to 40 summaries in this browser, including dates, panel, exercise type and counts. Topics and generated questions stay in session memory. It omits transcripts, custom question text and audio. Use **History → Clear history** to remove the summaries.

## Android companion

<p align="center">
  <img alt="Choose your speaking goal" width="23%" src="public/screens/welcome.webp">
  <img alt="Talk to Pip for a pacing drill" width="23%" src="public/screens/tip.webp">
  <img alt="Select a sparring panel" width="23%" src="public/screens/panel.webp">
  <img alt="Optional camera in a live interview" width="23%" src="public/screens/live-setup.webp">
</p>

**[Android 1.2.0](https://github.com/ryanfer123/PitchPerfect/releases/tag/android-v1.2.0)** supports email and password sign-in. Your profile, completed drills, practice goals, supported settings, streak and XP come back when you sign in again. Check **Account** for a successful sync before uninstalling.

Guest progress and local reviews stay on the device. The new app installs alongside the older guest previews and cannot import their data. Keep your previous installation if you need its history.

**Sparring** lets you pick a [panel](docs/sparring-sources.md), topic, pressure level and 1, 2, 3 or 5 minutes of speaking time. Pip’s questions and processing time don’t use up the clock. Listen to the question, answer aloud and pause to hand the floor back. A team answer can lead to a question about your contribution. A survey result can lead to a question about who was left out. Turn on the front camera for local framing and posture tips.

**How Pip asks the next question**

On a supported phone, [Gemma](android/app/src/main/java/com/honeypotato/pitchperfect/InterviewGeneration.kt) writes the opening and uses your latest answer, recent questions and delivery cues to decide what to ask next. Try giving two different answers to the same opening. If the model is unavailable, you can choose guided prompts.

**Start drill** chooses the first warm-up for your selected mode. Future picks use your practice goal, speaking patterns and feedback. A drill you found difficult can return with different material. Guided reading exercises keep a set order.

**Talk to Pip** helps you work on a particular habit. Say “I rush” and Pip offers a breathing cue and a short drill. You can also record a keyword story, practise the opening of a script or repeat a tricky line.

The separate [Kotlin and Jetpack Compose app](android/) supports voice practice, front-camera coaching and on-device speech recognition. The official APK connects to Supabase. For source builds, follow the [Android setup](android/README.md#build). On first launch, choose a goal, practise an opening and prepare the bundled speech engine. The optional 2.34 GB Gemma download adds local coaching on supported phones. The web workshop runs independently of these features.

With JDK 17 and Android SDK 36 installed, run the following from the repository root.

```sh
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

See the [Android guide](android/README.md) for device requirements, optional model setup, sensor behaviour and speech checks.

## Credits and licences

The PitchPerfect web app uses [OpenUI](https://github.com/thesysdev/openui) (MIT). Vosk and the bundled Indian English and Hindi models are covered by [Apache 2.0](public/Apache-2.0.txt). See the [model notices](public/NOTICE.txt) and [browser repackaging script](scripts/prepare-speech.py). [DM Sans](public/fonts/dmsans-LICENSE.txt) and [Instrument Serif](public/fonts/instrumentserif-LICENSE.txt) use the SIL Open Font License.
