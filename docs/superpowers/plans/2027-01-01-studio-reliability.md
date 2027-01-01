# Web Studio Reliability Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Keep every spoken word, show what changed between takes, keep beats separate from the answer, and always have a question to practise.

**Architecture:** Decisions live in small pure modules under `src/lib` and `src/app`, tested with Node. React components only wire them up. A Playwright script covers the browser behaviour with a simulated microphone and dictation engine.

**Tech Stack:** Next.js 16, React 19, TypeScript, zod, Node test runner, Playwright.

**Spec:** `docs/superpowers/specs/2027-01-01-studio-reliability-design.md`

## Global Constraints

- Node.js 22.19 or later. No new dependency in `package.json`.
- No Android changes. History fields stay exactly as they are.
- Exact copy: `Since your last take`, `Local question`.
- No score, grade or confidence claim.

## Review Focus

- Dictation is blocked and ends instantly each time: stop restarting, keep the recording. (Task 1)
- A restarted engine repeats its results from index 0: earlier words survive, none double. (Task 1)
- One take typed and one recorded: no pace comparison. (Task 2)
- "Back", then coach again without a new take: no comparison against itself. (Task 2)
- Every topic question already used: still return a question. (Task 4)

---

### Task 1: Dictation that survives a drop

**Files:** Create `src/app/dictation.ts`; modify `src/app/recorder.ts`, `src/app/studio/page.tsx`, `src/lib/retake.tsx`; test `tests/dictation.test.mjs`

**Interfaces:** Produces `dictate(Engine: new () => Recognition, onText: (text: string) => void, now?: () => number): { start(): void; stop(done: () => void): void; abort(): void; gap(): boolean }`. `record`'s `finish` gains a final `gap: boolean`.

- [ ] Write failing tests with a fake engine: text before and after a drop is joined once; `gap()` is true after a drop and false for a clean take; three consecutive endings within 1000 ms without words stop restarts; `stop` calls `done` once even when the engine has already ended; an `error` of `not-allowed` stops restarts; text is capped at 2400.
- [ ] Run `node --experimental-strip-types --test tests/dictation.test.mjs`. Expected: FAIL, module not found.
- [ ] Implement `dictate`, then use it in `record`, keeping the 850 ms stop limit.
- [ ] In the studio and the retake sheet, when `gap` is true show "Dictation paused during this take, so some words may be missing. Play it back and check." and offer on-device transcription even when text exists.
- [ ] Run the tests. Expected: PASS. Commit.

### Task 2: Since your last take

**Files:** Create `src/lib/compare.ts`; modify `src/app/studio/page.tsx`, `src/app/globals.css`; test `tests/compare.test.mjs`

**Interfaces:** Produces `measure(input: Input): Take` with `Take = { words: number; fillers: number; pace: number }`, and `compare(before: Take, after: Take): { label: string; before: number; after: number }[]`.

- [ ] Write failing tests: the canteen answer (26 words, 3 fillers) against its 19-word revision gives `words 26→19` and `fillers 3→0`; pace is present only when both are above 0.
- [ ] Run the test. Expected: FAIL, module not found. Implement. Expected: PASS.
- [ ] In the studio, "Rehearse this version" stores the reviewed take; the next review shows the strip; new question, topic, follow-up, close and clear drop it. "Back" keeps the current comparison base.
- [ ] Commit.

### Task 3: Beats stay in the exercise

**Files:** Modify `src/lib/library.tsx`, `src/lib/retake.tsx`, `src/app/studio/page.tsx`, `src/app/globals.css`; test `scripts/check-studio.mjs`

**Interfaces:** `Retake` gains optional `onClip?: (clip: Blob) => void`. With it, the sheet finishes straight to saving the clip and skips the transcript. `recordLine` leaves `Tools`.

- [ ] Add a browser check: record beat 1, see an audio player for beat 1 only, and find the draft and original answer unchanged. Run it. Expected: FAIL.
- [ ] Store one object URL per beat in `RhythmEditor`; revoke it on replacement and unmount.
- [ ] Run the check. Expected: PASS. Commit.

### Task 4: A local question

**Files:** Create `src/app/studio/local.ts`; modify `src/app/studio/page.tsx`; test `tests/local.test.mjs`

**Interfaces:** Produces `localQuestion(mode: PanelMode, topic: string, avoid: string[]): string`.

- [ ] Write failing tests: for every mode, the question contains the topic, ends in one `?`, fits 280 characters with a 100-character topic, and avoids used ones until all are used, then returns the least recent.
- [ ] Run the test. Expected: FAIL. Implement at least six templates per mode. Expected: PASS.
- [ ] On gateway failure, show the local question with origin `local` instead of the error.
- [ ] Commit.

### Task 5: Checks on every pull request

**Files:** Create `.github/workflows/web.yml`, `scripts/check-studio.mjs`; modify `README.md`

- [ ] Finish the browser check: dropped dictation, comparison, beats, local question, and no overflow at 320 px.
- [ ] Add a workflow on pull requests and pushes to `main`: `npm ci`, generate, typecheck, lint, test, build, then the browser check. Pin actions by commit, as the Android workflow does.
- [ ] Update the README where behaviour changed. Run everything. Commit.
