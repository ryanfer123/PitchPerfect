"use client";
import Link from "next/link";
import { useState, useRef, useEffect, useCallback } from "react";
import {
  Renderer,
  createLibrary,
  defineComponent,
} from "@openuidev/react-lang";
import {
  Mic,
  GraduationCap,
  BriefcaseBusiness,
  Lightbulb,
  ArrowRight,
  AudioLines,
  X,
  Timer,
  Keyboard,
  Volume2,
  RefreshCw,
  PencilLine,
  CircleHelp,
  History,
  Square,
  ChevronDown,
  ArrowLeft,
  Check,
  Trash2,
  LockKeyhole,
  RotateCcw,
  LoaderCircle,
  VolumeX,
} from "lucide-react";
import Pip from "../pip";
import { transcribe } from "../local";
import { record } from "../recorder";
import { library, TakeContext } from "@/lib/library";
import {
  type Input,
  fallback,
  words,
  pace,
  cues,
  behaviour,
} from "@/lib/coach";
import { compare, measure, type Take } from "@/lib/compare";
import { localQuestion } from "./local";
import { TopicSetup } from "./topic";
import styles from "./topic.module.css";
import {
  panel,
  panelProgram,
  practiceContext,
  UnusedOpenings,
  type QuestionRequest,
  type Summary as Saved,
} from "./panel";

function Heading({ text }: { text: string }) {
  return (
    <h1 aria-live="polite" className={text.length > 95 ? "long" : ""}>
      {text}
    </h1>
  );
}

function TimeOptions({
  limit,
  choose,
}: {
  limit: QuestionRequest["seconds"];
  choose: (value: QuestionRequest["seconds"]) => void;
}) {
  return ([30, 60, 90, 120] as const).map((t) => (
    <button key={t} className="row" onClick={() => choose(t)}>
      {t} seconds {limit === t && <Check />}
    </button>
  ));
}

const questionLibrary = createLibrary({
  root: panel.name,
  components: [
    defineComponent({
      ...panel,
      component: ({ props }) => <Heading text={props.text} />,
    }),
  ],
});

const modes = ["Interview", "Viva", "Pitch"] as const;
type Mode = (typeof modes)[number];
type Phase =
  | "ready"
  | "typing"
  | "permission"
  | "recording"
  | "thinking"
  | "review";
type Origin = "gateway" | "local" | "custom" | "follow";
const people = ["Placement interviewer", "Viva examiner", "Pitch judge"];
const icons = [BriefcaseBusiness, GraduationCap, Lightbulb];
const clock = (n: number) =>
  Math.floor(n / 60) + ":" + String(n % 60).padStart(2, "0");
const storage = "pitchperfect.takes.1";
const openingStorage = "pitchperfect.openings.1";
function read<T>(key: string, base: T): T {
  try {
    return JSON.parse(localStorage.getItem(key) ?? "null") ?? base;
  } catch {
    return base;
  }
}
function save(key: string, v: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(v));
  } catch {}
}
const bars = Array.from(
  { length: 97 },
  (_, i) =>
    8 +
    Math.round(
      29 * Math.pow(Math.abs(Math.sin(i * 0.21) * Math.sin(i * 0.47)), 1.2) +
        10 * Math.sin(i * 153) ** 2,
    ),
);
function Wave({ levels }: { levels: number[] }) {
  return (
    <div className="wave" aria-hidden="true">
      {bars.map((h, i) => (
        <i
          key={i}
          style={{
            height: levels.length
              ? Math.max(4, (levels[levels.length - 97 + i] ?? 0) * 60)
              : h,
          }}
        />
      ))}
    </div>
  );
}
export default function Studio() {
  const [topics, setTopics] = useState<Partial<Record<Mode, string>>>({});
  const [choosing, setChoosing] = useState(true);
  // The reviewed take that the current rehearsal is trying to improve.
  const [before, setBefore] = useState<Take | null>(null);
  const [gap, setGap] = useState(false);
  const [offlineBusy, setOfflineBusy] = useState(false);
  const [mode, setMode] = useState<Mode>("Interview"),
    [question, setQuestion] = useState(""),
    [origin, setOrigin] = useState<Origin>("custom");
  const [phase, setPhase] = useState<Phase>("ready"),
    [modal, setModal] = useState(""),
    [custom, setCustom] = useState("");
  const [limit, setLimit] = useState<QuestionRequest["seconds"]>(60),
    [answer, setAnswer] = useState(""),
    [seconds, setSeconds] = useState(0);
  const [pauses, setPauses] = useState(0),
    [info, setInfo] = useState(""),
    [levels, setLevels] = useState<number[]>([]);
  const [program, setProgram] = useState(""),
    [draft, setDraft] = useState(""),
    [source, setSource] = useState("");
  const [history, setHistory] = useState<Saved[]>([]),
    [attempt, setAttempt] = useState(0);
  const [prior, setPrior] = useState<string[]>([]),
    [speaking, setSpeaking] = useState(false);
  const [clip, setClip] = useState(""),
    [script, setScript] = useState("");
  const capture = useRef<ReturnType<typeof record> | null>(null);
  const pending = useRef<AbortController | null>(null);
  const dialog = useRef<HTMLDialogElement>(null);
  const active = phase === "recording" || phase === "permission";
  const locked = active || phase === "thinking" || offlineBusy;
  const index = modes.indexOf(mode);
  const previous = history
    .filter((h) => h.mode === mode && h.speed)
    .slice(0, 6)
    .map((h) => h.speed)
    .sort((a, b) => a - b);
  const habit = behaviour(history.filter((h) => h.mode === mode));
  const goal = {
    pace: "Leave a short pause between your main points.",
    fillers: "Try a quiet breath before starting your next thought.",
    depth: "Include a specific example and what changed.",
    none: "",
  }[habit];
  const baseline =
    previous.length >= 3
      ? Math.min(600, previous[Math.floor(previous.length / 2)])
      : 0;
  const seen = useRef<Partial<Record<Mode, string[]>>>({});
  const openings = useRef(new UnusedOpenings());
  const pendingQuestion = useRef<AbortController | null>(null);
  const loadQuestion = useCallback(
    async (
      m: Mode,
      log: Saved[],
      duration: QuestionRequest["seconds"],
      topic: string,
      fresh = false,
    ) => {
      pendingQuestion.current?.abort();
      setChoosing(false);
      const past = seen.current[m] ?? [];
      const recent = log.filter((h) => h.mode === m);
      const context = practiceContext(
        m,
        duration,
        behaviour(recent),
        past,
        log,
        topic,
      );
      let text = openings.current.lookup(context, fresh);
      if (!text) {
        const controller = new AbortController();
        pendingQuestion.current = controller;
        setQuestion("");
        try {
          const response = await fetch("/api/question", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(context),
            signal: AbortSignal.any([
              controller.signal,
              AbortSignal.timeout(12500),
            ]),
          });
          if (response.ok) {
            const data = await response.json();
            if (controller.signal.aborted) return;
            text = openings.current.accept(context, data);
          }
        } catch {
          // A local question keeps the panel usable without a connection.
        }
        if (controller.signal.aborted) return;
      }
      setOrigin(text ? "gateway" : "local");
      text ??= localQuestion(m, topic, past);
      seen.current[m] = [text, ...past.filter((q) => q !== text)].slice(0, 8);
      setQuestion(text);
    },
    [],
  );
  useEffect(() => {
    const id = requestAnimationFrame(() => {
      const log = read<Saved[]>(storage, []);
      setHistory(log);
      const saved = read<Mode>("pp.mode", "Interview");
      const initial = modes.includes(saved) ? saved : "Interview";
      setMode(initial);
    });
    return () => {
      cancelAnimationFrame(id);
      capture.current?.cancel();
      pending.current?.abort();
      pendingQuestion.current?.abort();
      window.speechSynthesis?.cancel();
    };
  }, []);
  useEffect(
    () => () => {
      if (clip) URL.revokeObjectURL(clip);
    },
    [clip],
  );
  useEffect(() => {
    if (modal) dialog.current?.showModal();
    else dialog.current?.close();
  }, [modal]);
  useEffect(() => {
    const cancel = () => {
      if (document.hidden) capture.current?.stop();
    };
    document.addEventListener("visibilitychange", cancel);
    return () => document.removeEventListener("visibilitychange", cancel);
  }, []);
  useEffect(() => {
    document.title =
      phase === "review" ? "Review · PitchPerfect" : mode + " · PitchPerfect";
    if (phase === "review")
      requestAnimationFrame(() =>
        document
          .querySelector<HTMLElement>(".workbench h1")
          ?.focus({ preventScroll: true }),
      );
  }, [phase, mode]);
  function silence() {
    window.speechSynthesis?.cancel();
    setSpeaking(false);
  }
  function readQuestion() {
    if (speaking) {
      silence();
      return;
    }
    if (!window.speechSynthesis) {
      setInfo("Read-aloud is unavailable in this browser.");
      return;
    }
    const s = new SpeechSynthesisUtterance(question);
    s.lang = "en-IN";
    s.rate = 0.95;
    s.onend = () => setSpeaking(false);
    s.onerror = (e) => {
      setSpeaking(false);
      if (e.error === "canceled" || e.error === "interrupted") return;
      setInfo("Read-aloud stopped. Check your browser’s speech settings.");
    };
    setSpeaking(true);
    window.speechSynthesis.speak(s);
  }
  function reset() {
    silence();
    setAnswer("");
    setSeconds(0);
    setClip("");
    setPauses(0);
    setInfo("");
    setPhase("ready");
    setScript("");
    setLevels([]);
    setBefore(null);
    setGap(false);
  }
  function select(m: Mode, q: string, kind: Origin = "custom") {
    pendingQuestion.current?.abort();
    reset();
    window.scrollTo(0, 0);
    setMode(m);
    setChoosing(false);
    setQuestion(q);
    setOrigin(kind);
    setPrior(kind === "follow" ? [...prior, question].slice(-6) : []);
    save("pp.mode", m);
    setModal("");
  }
  function chooseTopic(m: Mode) {
    pendingQuestion.current?.abort();
    reset();
    setMode(m);
    setChoosing(true);
    setQuestion("");
    setPrior([]);
    save("pp.mode", m);
  }
  function generateTopic(topic: string) {
    if (topics[mode] !== topic) seen.current[mode] = [];
    setTopics((previous) => ({ ...previous, [mode]: topic }));
    void loadQuestion(mode, history, limit, topic);
  }
  function changeQuestion(m: Mode = mode, duration = limit) {
    const topic = topics[m];
    if (!topic) {
      chooseTopic(m);
      return;
    }
    reset();
    window.scrollTo(0, 0);
    setMode(m);
    save("pp.mode", m);
    setPrior([]);
    void loadQuestion(
      m,
      history,
      duration,
      topic,
      m === mode && duration === limit,
    );
  }
  function setDuration(t: QuestionRequest["seconds"]) {
    setLimit(t);
    if (
      !choosing &&
      t !== limit &&
      (!question || (origin === "gateway" && !script))
    )
      changeQuestion(mode, t);
    setModal("");
  }
  async function localText() {
    setOfflineBusy(true);
    setInfo("");
    try {
      const blob = await (await fetch(clip)).blob();
      const t = await Promise.race([
        transcribe(blob),
        new Promise<string>((_, reject) => setTimeout(reject, 85000)),
      ]);
      if (t) {
        setAnswer(t);
        setGap(false);
        setInfo("Check the transcript before you send it.");
      } else
        setInfo("No clear words detected. Play the take back or try typing.");
    } catch {
      setInfo(
        "Your recording is still here. Try transcribing again or replay it and type your answer.",
      );
    } finally {
      setOfflineBusy(false);
    }
  }
  function start() {
    openings.current.use(question);
    silence();
    setAnswer("");
    setInfo("");
    setSeconds(0);
    setPauses(0);
    setLevels([]);
    setClip("");
    setGap(false);
    setPhase("permission");
    capture.current = record(
      limit,
      () => setPhase("recording"),
      setAnswer,
      (level, s) => {
        setSeconds(s);
        setLevels((a) => [...a.slice(-96), level]);
      },
      (text, s, p, b, msg, missed) => {
        capture.current = null;
        setSeconds(s);
        setPauses(p);
        setAnswer(text);
        if (b) setClip(URL.createObjectURL(b));
        setGap(missed && !!b);
        setInfo(
          missed && text
            ? "Dictation paused during this take, so some words may be missing. " +
                (b ? "Play it back and check." : "Check the transcript.")
            : msg ||
                (!text
                  ? "No clear transcript. Type your answer or record again."
                  : ""),
        );
        setPhase("typing");
      },
    );
  }
  async function review() {
    silence();
    const input: Input = {
      mode,
      question,
      answer: answer.trim(),
      seconds,
      pauses,
      prior,
      baseline,
      habit,
    };
    if (input.answer.length < 2 || locked) return;
    const controller = new AbortController();
    pending.current = controller;
    setPhase("thinking");
    setInfo("");
    window.scrollTo(0, 0);
    let result: { program: string; source: string } | undefined;
    try {
      const r = await fetch("/api/coach", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(input),
        signal: AbortSignal.any([
          controller.signal,
          AbortSignal.timeout(22000),
        ]),
      });
      if (r.ok) {
        const data = await r.json();
        if (data.program) result = data;
      }
    } catch {
      /* Local OpenUI program */
    }
    if (controller.signal.aborted) return;
    result ??= { program: fallback(input), source: "local" };
    const take = {
      mode,
      // Never persist a chosen topic, a custom question or a derived prompt.
      question: origin === "custom" ? "Custom practice" : "Topic practice",
      pauses,
      date: new Date().getTime(),
      speed: pace(input),
      count: words(answer),
      fillers: cues(input).fillers.length,
    };
    const log = [take, ...history].slice(0, 40);
    openings.current.clear();
    save(storage, log);
    setHistory(log);
    setProgram(result.program);
    setSource(result.source);
    setDraft(input.answer);
    setAttempt((n) => n + 1);
    setPhase("review");
    window.scrollTo(0, 0);
  }
  function openCustom() {
    setCustom("");
    setModal("Your question");
  }
  const home = phase !== "review" && phase !== "thinking";
  const input: Input = {
    mode,
    answer,
    seconds,
    question,
    pauses,
    prior,
    baseline,
    habit,
  };
  return (
    <>
      <a className="skip" href="#practice">
        Skip to practice
      </a>
      <header>
        <div className="nav">
          <Link href="/" className="logo" style={{ textDecoration: "none" }}>
            <AudioLines size={25} strokeWidth={2.5} />
            <strong>PitchPerfect</strong>
          </Link>
          <div className="actions">
            <button
              className="navbtn"
              disabled={locked}
              onClick={() => setModal("Practice history")}
            >
              <History />
              History
            </button>
            <button
              className="navbtn about"
              disabled={locked}
              onClick={() => setModal("How it works")}
              aria-label="How it works"
            >
              <CircleHelp />
              <span>How it works</span>
            </button>
          </div>
        </div>
      </header>
      <main id="practice">
        {home && (
          <>
            <div className="top">
              <div className="modes" role="group" aria-label="Practice mode">
                {modes.map((m, i) => {
                  const Icon = icons[i];
                  return (
                    <button
                      aria-pressed={mode === m}
                      disabled={locked || phase === "typing"}
                      key={m}
                      onClick={() => {
                        if (m !== mode) changeQuestion(m);
                      }}
                    >
                      <Icon />
                      {m}
                    </button>
                  );
                })}
              </div>
              <button
                className="duration"
                disabled={locked || phase === "typing"}
                aria-label="Time limit"
                onClick={() => setModal("Time limit")}
              >
                <Timer />
                {limit} sec
                <ChevronDown />
              </button>
            </div>
            <section
              className={
                "stage " +
                mode +
                (choosing ? " " + styles.choosing : "") +
                (phase === "typing" ? " short" : "")
              }
            >
              <div className="question" key={question}>
                <div className="who">
                  <span className="dot" />
                  <span style={{ display: "grid", gap: 3 }}>
                    <span>{people[index]}</span>
                    {question &&
                      (origin === "local" ||
                        (origin === "follow" && source === "local")) && (
                        <small>Local question</small>
                      )}
                  </span>
                </div>
                {choosing ? (
                  <TopicSetup
                    mode={mode}
                    key={mode}
                    initial={topics[mode] ?? ""}
                    generate={generateTopic}
                    custom={openCustom}
                  />
                ) : (
                  <>
                    {phase === "ready" && (
                      <button
                        className={styles.change}
                        aria-label="Change topic"
                        onClick={() => chooseTopic(mode)}
                      >
                        <PencilLine />
                        <span>
                          {topics[mode] && origin !== "custom"
                            ? topics[mode] + " · Change topic"
                            : "Change topic"}
                        </span>
                      </button>
                    )}
                    {!question ? (
                      <h1 role="status" className="long">
                        Pip is preparing a question…
                      </h1>
                    ) : origin === "gateway" ? (
                      <Renderer
                        library={questionLibrary}
                        response={panelProgram(question)}
                      />
                    ) : (
                      <Heading text={question} />
                    )}
                    <div className="under">
                      <button
                        disabled={locked || !question}
                        onClick={readQuestion}
                        aria-label={
                          speaking ? "Stop reading" : "Listen to question"
                        }
                      >
                        {speaking ? <VolumeX /> : <Volume2 />}
                      </button>
                      {phase === "ready" && (
                        <>
                          <button
                            disabled={!question}
                            onClick={() => changeQuestion()}
                          >
                            <RefreshCw />
                            New question
                          </button>
                          <button
                            className="custom"
                            onClick={openCustom}
                            aria-label="Custom question"
                          >
                            <PencilLine />
                            <span>Custom question</span>
                          </button>
                        </>
                      )}
                    </div>
                  </>
                )}
              </div>
              <Pip listening={active || speaking || (!choosing && !question)} />
            </section>
            {choosing && (
              <p id="topic-privacy" className={styles.notice}>
                Generating a question sends your topic and recent practice cues
                to OpenUI. This browser keeps your topic in memory until you
                leave the studio.
              </p>
            )}
            {script && (
              <div className="reference">
                <strong>Your rehearsal notes</strong>
                <p>{script}</p>
              </div>
            )}
            {!choosing &&
              (phase === "typing" ? (
                <div className="entry">
                  <div className="between">
                    <h2>{clip ? "Check your transcript" : "Your answer"}</h2>
                    <button
                      className="bare"
                      disabled={offlineBusy}
                      onClick={reset}
                    >
                      <X />
                      Close
                    </button>
                  </div>
                  {clip && (
                    <div className="playback">
                      <audio src={clip} controls />
                      {(gap || !answer.trim()) && (
                        <button
                          className="light"
                          disabled={offlineBusy}
                          onClick={localText}
                        >
                          {offlineBusy ? (
                            <LoaderCircle className="spin" />
                          ) : (
                            <AudioLines />
                          )}
                          {offlineBusy
                            ? "Transcribing…"
                            : "Transcribe on device · 36 MB"}
                        </button>
                      )}
                    </div>
                  )}
                  <textarea
                    disabled={offlineBusy}
                    aria-label="Your answer"
                    autoFocus
                    rows={4}
                    maxLength={2400}
                    placeholder="Start with what happened, what you did and what changed…"
                    value={answer}
                    onChange={(e) => setAnswer(e.target.value)}
                  />
                  <div className="between">
                    <span>
                      {words(answer)} words
                      {seconds > 0 ? " · " + clock(seconds) : ""}
                    </span>
                    <button
                      className="primary"
                      disabled={answer.trim().length < 2}
                      onClick={review}
                    >
                      Coach my answer <ArrowRight />
                    </button>
                  </div>
                  <p className="privacy">
                    OpenUI receives your text, recent questions and practice
                    cues. Audio stays out of the coaching request.
                  </p>
                </div>
              ) : (
                <div className="booth">
                  {goal && !active && <p className="goal">{goal}</p>}
                  <div className="readout">
                    <time>{clock(seconds)}</time>
                    <Wave levels={levels} />
                    <time>{clock(limit)}</time>
                  </div>
                  {active && (
                    <p aria-live="polite">
                      {phase === "permission"
                        ? "Waiting for microphone access…"
                        : answer.slice(-180) || "Listening…"}
                    </p>
                  )}
                  <div className="controls">
                    {active ? (
                      <>
                        <button
                          className="primary"
                          disabled={phase === "permission"}
                          onClick={() => capture.current?.stop()}
                        >
                          <Square fill="currentColor" />
                          Finish answer
                        </button>
                        <button
                          className="light"
                          onClick={() => {
                            capture.current?.cancel();
                            capture.current = null;
                            reset();
                          }}
                        >
                          Cancel
                        </button>
                      </>
                    ) : (
                      <>
                        <button
                          className="primary"
                          disabled={!question}
                          onClick={start}
                        >
                          <Mic />
                          Record answer
                        </button>
                        <button
                          className="light"
                          disabled={!question}
                          onClick={() => {
                            silence();
                            openings.current.use(question);
                            setPhase("typing");
                          }}
                        >
                          <Keyboard />
                          Type instead
                        </button>
                      </>
                    )}
                  </div>
                  <p className="privacy">
                    <LockKeyhole />
                    Dictation may use your browser’s speech service.
                  </p>
                </div>
              ))}
            {info && <p role="status">{info}</p>}
          </>
        )}
        {phase === "thinking" && (
          <div className="thinking">
            <Pip listening />
            <h1 role="status">Finding your next drill…</h1>
            <LoaderCircle className="spin" />
            <button
              className="light"
              onClick={() => {
                pending.current?.abort();
                setPhase("typing");
              }}
            >
              Back to answer
            </button>
          </div>
        )}
        {phase === "review" && (
          <div className="feedback">
            <div className="between">
              <button className="bare" onClick={() => setPhase("typing")}>
                <ArrowLeft />
                Back
              </button>
              <button
                className="light"
                disabled={!question}
                onClick={() => changeQuestion()}
              >
                <RefreshCw />
                New question
              </button>
            </div>
            <div className="meta">
              <span className="mini">
                <Pip />
              </span>{" "}
              {mode} · {words(answer)} words
              {pace(input) ? " · " + pace(input) + " wpm" : ""}
              {source === "local" ? " · Local drill" : " · OpenUI"}
            </div>
            {before && (
              <div
                className="since"
                role="group"
                aria-label="Since your last take"
              >
                <strong>Since your last take</strong>
                {compare(before, measure(input)).map((row) => (
                  <span key={row.label}>
                    {row.before} → {row.after} {row.label}
                  </span>
                ))}
              </div>
            )}
            <TakeContext.Provider
              value={{
                original: answer.trim(),
                draft,
                change: setDraft,
                next: (q) => select(mode, q, "follow"),
                useDraft: () => {
                  reset();
                  setBefore(measure(input));
                  setScript(draft);
                  window.scrollTo(0, 0);
                },
              }}
            >
              <Renderer key={attempt} library={library} response={program} />
            </TakeContext.Provider>
            <details className="original">
              <summary>Original answer</summary>
              <p>{answer}</p>
              {clip && <audio src={clip} controls />}
            </details>
          </div>
        )}
      </main>
      <dialog
        ref={dialog}
        onClose={() => setModal("")}
        aria-label={modal}
        onClick={(e) => {
          if (e.target === dialog.current) setModal("");
        }}
      >
        <div className="sheet">
          <div className="between">
            <h2>{modal}</h2>
            <button onClick={() => setModal("")} aria-label="Close dialog">
              <X />
            </button>
          </div>
          {modal === "Time limit" && (
            <TimeOptions limit={limit} choose={setDuration} />
          )}
          {modal === "Your question" && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (custom.trim().length >= 4) select(mode, custom.trim());
              }}
            >
              <textarea
                aria-label="Custom question"
                maxLength={200}
                placeholder="What do you want to practise?"
                value={custom}
                onChange={(e) => setCustom(e.target.value)}
                rows={4}
              />
              <button className="primary" disabled={custom.trim().length < 4}>
                Use question <ArrowRight />
              </button>
            </form>
          )}
          {modal === "Practice history" && (
            <>
              <p>
                {history.length
                  ? "Saved on this device. Answers and audio aren’t stored here."
                  : "Your reviewed takes will appear here."}
              </p>
              {history.length > 0 && (
                <div className="trend">
                  <b>
                    {history.length} {history.length === 1 ? "take" : "takes"}
                  </b>
                  <span>
                    {history.reduce((sum, item) => sum + item.count, 0)} words
                    practised
                  </span>
                  {history.length >= 2 && (
                    <div
                      className="spark"
                      aria-label="Word counts, oldest first"
                    >
                      {history
                        .slice(0, 12)
                        .reverse()
                        .map((h) => (
                          <i
                            title={h.count + " words"}
                            key={h.date}
                            style={{
                              height: Math.max(
                                6,
                                (45 * h.count) /
                                  Math.max(
                                    ...history.slice(0, 12).map((t) => t.count),
                                  ),
                              ),
                            }}
                          />
                        ))}
                    </div>
                  )}
                </div>
              )}
              {history.map((h) => (
                <div className="log" key={h.date}>
                  <strong>
                    {h.mode} ·{" "}
                    {new Date(h.date).toLocaleDateString("en-IN", {
                      month: "short",
                      day: "numeric",
                    })}
                  </strong>
                  <p>{h.question}</p>
                  <span>
                    {h.count} words{h.speed ? " · " + h.speed + " wpm" : ""} ·{" "}
                    {h.fillers} possible fillers
                  </span>
                  {h.question !== "Custom practice" &&
                    h.question !== "Topic practice" &&
                    phase !== "typing" && (
                      <button
                        aria-label="Retry question"
                        onClick={() =>
                          select(
                            h.mode,
                            h.question,
                            h.generated ? "gateway" : "local",
                          )
                        }
                      >
                        <RotateCcw />
                      </button>
                    )}
                </div>
              ))}
              {(!!history.length || !!question) && (
                <button
                  className="bare"
                  onClick={() => setModal("Clear history?")}
                >
                  <Trash2 />
                  Clear history
                </button>
              )}
            </>
          )}
          {modal === "Clear history?" && (
            <>
              <p>
                This removes your saved practice stats and recent opening
                questions from this browser.
              </p>
              <button
                className="primary"
                onClick={() => {
                  openings.current.clear();
                  setHistory([]);
                  setBefore(null);
                  save(storage, []);
                  seen.current = {};
                  save(openingStorage, {});
                  setTopics({});
                  if (!question) chooseTopic(mode);
                  setModal("");
                }}
              >
                Clear history
              </button>
            </>
          )}
          {modal === "How it works" && (
            <>
              <h3>1. Pick your panel</h3>
              <p>
                Choose a panel and topic or enter your own question. Pip sends
                the topic, panel, time limit, recent delivery stats and this
                topic’s previous questions to OpenUI. Topics and their questions
                stay out of saved practice history.
              </p>
              <h3>2. Give it a go</h3>
              <p>
                Speak in English or type. Dictation may use your browser’s
                speech service. You can replay the audio and correct the words
                before sending.
              </p>
              <h3>3. Practise the next version</h3>
              <p>
                Pip uses OpenUI to turn your answer into an editing exercise or
                a speaking drill. Revise your draft, rehearse it or answer a
                follow-up. A local drill is available if the service is busy.
              </p>
              <div className="links">
                <a href="/pitchperfect-demo.mp4">
                  Watch the one-minute demo <ArrowRight />
                </a>
                <Link href="/">Explore PitchPerfect</Link>
              </div>
            </>
          )}
        </div>
      </dialog>
    </>
  );
}
