# PitchPerfect

**A speaking coach for placement interviews, project vivas and pitches.** Give one answer and Pip builds a rehearsal exercise around the part worth practising next.

[Open PitchPerfect](https://pitchperfect-mu.vercel.app/) · [Watch the demo](https://pitchperfect-mu.vercel.app/pitchperfect-demo.mp4) · [Android companion](android/README.md) · [Original iQOO project](https://pitchperfect-mu.vercel.app/iqoo)

## Try it in a minute

1. Choose **Interview** and select **Custom question**. Ask “How did your team reduce the lunch queue?”
2. Record an answer or choose **Type instead**. Try “Basically, we had a long queue at our college canteen. I mean, we opened another counter. Basically, we cut the wait from ten minutes to five.”
3. Check the transcript and choose **Coach my answer**. Use the exercise to revise the answer, then choose **Rehearse this version** or take the **Panel follow-up**.

Try a second answer that leaves out your own contribution. An interviewer can now ask which decision you made. A viva examiner might probe how you measured the wait.

## How OpenUI shapes the session

The web app is the **Application** entry for [Burn The Chat](https://www.burnthechat.com/). The model answers in [OpenUI Lang](https://www.openui.com/docs/getting-started). Each `Workshop` gives the speaker one action, an editable draft and a follow-up that starts the next take.

| What the speaker needs | What the generated tool lets them do |
| --- | --- |
| Fewer repeated phrases | **Trim** removes selected phrases and can restore the original. |
| A clearer sequence | **Story** lets them edit and reorder the beats of the answer. |
| A missing example or decision | **Detail** asks for the missing evidence and adds their words to the draft. |
| More space between ideas | **Rhythm** steps through one spoken thought at a time. |

The [coaching logic](src/lib/coach.ts) combines wording, recent questions and practice patterns for the selected panel. Recorded answers can also supply estimated pace and pauses. These cues guide the exercise and difficulty. They cannot measure confidence or verify subject knowledge.

The [Next.js route](src/app/api/coach/route.ts) sends a structured request to the OpenUI Gateway. The [validator](src/lib/validate.ts) parses the response, checks the component tree and rejects issues such as new numbers or repeated questions. The [renderer](src/app/page.tsx) uses only the [registered React components](src/lib/library.tsx). With no gateway key, a timeout, rate limiting or a rejected response, rules build an OpenUI exercise labelled **Local drill**. Review suggestions for accuracy before rehearsing.

## Run the web app

Use Node.js 22.19 or later and npm. From the repository root, run `npm ci`, then `npm run dev`. Open [localhost:3000](http://localhost:3000). Typed practice works without microphone access or an account.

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

For a Chrome check using the bundled recording, install ffmpeg and Chrome, then run `npm install --no-save --package-lock=false playwright` and `node scripts/check-browser.mjs http://127.0.0.1:3000` with the server running. This exercises a simulated microphone, Indian English transcription, an OpenUI edit, the next question and history reset. Set `REQUIRE_GATEWAY=1` for a live model check.

## Speech and privacy on the web

- Recording requires HTTPS or localhost. Browser dictation may send audio to the browser vendor’s speech service. If the transcript is empty and a recording is available, **Transcribe on device** downloads the Indian English Vosk model on demand (about 36 MB).
- **Coach my answer** sends text, panel context, recent questions and delivery summaries to the app server, which may forward them to the gateway. The coaching request excludes the audio clip. A local drill can appear after a network request.
- **History** keeps up to 40 summaries in this browser, including dates, panel, standard question and counts. It omits transcripts, custom question text and audio. Use **History → Clear history** to remove the summaries.

## Android companion

The separate [Kotlin and Jetpack Compose app](android/) supports voice practice, front-camera coaching and on-device speech recognition. The public checkout runs as a guest. Account sync requires a separately configured Supabase backend. The optional Gemma checkpoint is a separate download. The web workshop runs independently of these features.

With JDK 17 and Android SDK 36 installed, run the following from the repository root.

```sh
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

See the [Android guide](android/README.md) for device requirements, optional model setup, sensor behaviour and speech checks.

## Credits and licences

PitchPerfect is by Team Honey Potato. The web app uses [OpenUI](https://github.com/thesysdev/openui) (MIT). Vosk and the bundled Indian English and Hindi models are covered by [Apache 2.0](public/Apache-2.0.txt). See the [model notices](public/NOTICE.txt) and [browser repackaging script](scripts/prepare-speech.py). [DM Sans](public/iqoo/fonts/dmsans-LICENSE.txt) and [Instrument Serif](public/iqoo/fonts/instrumentserif-LICENSE.txt) use the SIL Open Font License.
