# Web studio: keep the words, show the improvement

## Why

PitchPerfect promises a loop: answer, work on one thing, say it again. Four
faults break that loop in the web studio. They were reproduced in a browser on
1 January 2027.

1. Browser dictation that ends early is never restarted. Recording continues,
   later words are lost, no warning appears, and on-device transcription is
   hidden because some text exists.
2. A rehearsed second take is reviewed with no reference to the first.
3. Recording one Rhythm beat replaces the whole answer with that beat.
4. With no usable gateway response, "Generate question" only shows an error.

The reader we design for is a student who practises the same answer repeatedly.

## Goals

- Restart dictation when it drops and keep the earlier words. Where words may
  still be missing, say so and offer on-device transcription.
- After "Rehearse this version", show a "Since your last take" strip above the
  exercise: words, possible fillers and pace, as `before → after`.
- Record and replay each beat inside the exercise. The answer and draft stay as
  they are.
- When the gateway gives no question, use a built-in one containing the topic,
  labelled "Local question".
- Test each fix. Run the web checks on every pull request.

## Non-goals and anti-goals

- No Android changes, redesign or new dependency.
- No change to what history stores. The comparison lives in memory and goes when
  the speaker leaves the studio, changes question or takes a follow-up.
- No score, grade or claim about confidence. The strip states facts only.
- Never invent a fact about the speaker's project in a local question.

## Approaches

| Way | Trade-off |
| --- | --- |
| **Targeted fixes, with logic in small testable modules (picked)** | Small diff. The studio page stays large. |
| Send every recording to on-device transcription | No dropped words, but a 36 MB download for everyone. |
| Ask the model to compare takes | Richer prose, but slower, unavailable offline, and able to invent praise. |

## Calls left to the builder

- Pace appears only when both takes were recorded, since typing has no pace.
- Restarts stop after repeated immediate failures, so a blocked speech service
  cannot loop.
- A local question is chosen in the browser, so it also works with no connection.
