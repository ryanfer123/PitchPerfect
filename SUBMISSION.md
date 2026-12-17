# PitchPerfect

**Application track · Burn The Chat**

PitchPerfect turns a spoken answer into an interactive rehearsal, then asks a follow-up about what you actually said.

[Try the studio](https://pitchperfect-mu.vercel.app/studio) · [Product tour](https://pitchperfect-mu.vercel.app/) · [Source](https://github.com/ryanfer123/PitchPerfect) · [One-minute video](https://pitchperfect-mu.vercel.app/pitchperfect-demo.mp4) · [Captions](public/pitchperfect-demo.vtt)

## What to watch for

A student cuts the lunch queue from ten minutes to five. The interview answer buries that result under filler phrases. Pip builds a cutting tool, and the speaker removes six words while preserving both times. The interviewer picks up on the new counter and asks how it was staffed. “We took turns” prompts a different tool that asks for the speaker’s own contribution.

OpenUI Lang defines the workshop, the editing or speaking exercise and the next question. The person practising supplies the facts and chooses what to keep. The [component library](src/lib/library.tsx) also supports reordering a story and rehearsing it one breath at a time.

The web studio is the OpenUI entry. It builds on the earlier PitchPerfect concept. The separate Android app uses its own native interface. The video uses edited captures of the running web app, sample answers, a test recording and synthetic narration. The model can select different exercises on another run.

## Suggested launch post

I built PitchPerfect for students preparing for interviews, vivas and pitches. Speak an answer and @openuidev turns it into a hands-on drill. Cut fillers, fix the story, then face a follow-up about what you said. #BurnTheChat https://pitchperfect-mu.vercel.app/
