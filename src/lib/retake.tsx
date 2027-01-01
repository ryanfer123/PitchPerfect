import React, { useEffect, useEffectEvent, useRef, useState } from "react";
import { Check, Mic, Square, X } from "lucide-react";
import { record } from "../app/recorder";
import { transcribe } from "../app/local";

type Props = {
  action: string;
  prompt: string;
} & (
  | { limit: number; onUse: (words: string) => void; onClip?: undefined }
  // Keep only the sound. Nothing is transcribed.
  | { onClip: (clip: Blob) => void; limit?: undefined; onUse?: undefined }
);

export function Retake(props: Props) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        className="primary voiceRetake"
        onClick={() => setOpen(true)}
        aria-haspopup="dialog"
      >
        <Mic /> {props.action}
      </button>
      {open && <TakeSheet {...props} dismiss={() => setOpen(false)} />}
    </>
  );
}

function TakeSheet({
  action,
  prompt,
  limit = 0,
  onUse,
  onClip,
  dismiss,
}: Props & { dismiss: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const recorder = useRef<ReturnType<typeof record> | null>(null);
  const [phase, setPhase] = useState<
    "starting" | "listening" | "finishing" | "review" | "local"
  >("starting");
  const [words, setWords] = useState("");
  const [message, setMessage] = useState("");
  const [seconds, setSeconds] = useState(0);
  const [clip, setClip] = useState<Blob | null>(null);
  const [take, again] = useState(0);

  useEffect(() => {
    const el = dialog.current!;
    el.showModal();
    return () => el.close();
  }, []);

  const clipOnly = !!onClip;
  const keep = useEffectEvent((blob: Blob) => {
    onClip?.(blob);
    dismiss();
  });

  useEffect(() => {
    let finished = false;
    window.speechSynthesis?.cancel();
    document.querySelectorAll("audio").forEach((audio) => audio.pause());
    const session = record(
      20,
      () => setPhase("listening"),
      setWords,
      (_, elapsed) => setSeconds(elapsed),
      (text, _, __, blob, issue, gap) => {
        if (finished) return;
        finished = true;
        if (clipOnly && blob) {
          keep(blob);
          return;
        }
        setWords(text);
        setClip(text && !gap ? null : blob);
        setMessage(
          clipOnly
            ? "Nothing was recorded. Check microphone access and try again."
            : text
              ? gap
                ? "Dictation paused, so some words may be missing."
                : ""
              : blob
                ? "No transcript yet. Try on-device recognition or type below."
                : issue || "No words detected. Try again or type below.",
        );
        setPhase("review");
      },
      !clipOnly,
    );
    recorder.current = session;
    const hide = () => {
      if (!document.hidden || finished) return;
      finished = true;
      session.cancel();
      setMessage("Recording cancelled when you left the tab.");
      setPhase("review");
    };
    document.addEventListener("visibilitychange", hide);
    return () => {
      finished = true;
      session.cancel();
      document.removeEventListener("visibilitychange", hide);
    };
  }, [take, clipOnly]);

  async function local() {
    if (!clip) return;
    setPhase("local");
    setMessage("Transcribing on this device…");
    let timeout: ReturnType<typeof setTimeout> | undefined;
    try {
      const text = await Promise.race([
        transcribe(clip),
        new Promise<never>((_, reject) => {
          timeout = setTimeout(reject, 85000);
        }),
      ]);
      setWords(text);
      setMessage(text ? "" : "No clear words. Try again or type below.");
    } catch {
      setMessage("Couldn’t transcribe this take. Try again or type below.");
    } finally {
      clearTimeout(timeout);
      setClip(null);
      setPhase("review");
    }
  }
  const review = phase === "review";
  return (
    <dialog
      ref={dialog}
      className="takeSheet"
      aria-label={action}
      onCancel={dismiss}
    >
      <div className="sheet">
        <div className="between">
          <h2>{action}</h2>
          <button aria-label="Cancel recording" onClick={dismiss}>
            <X />
          </button>
        </div>
        <p>{prompt}</p>
        <div role="status">
          {phase === "starting"
            ? "Waiting for microphone access…"
            : phase === "listening"
              ? "Listening…"
              : phase === "finishing"
                ? "Finishing…"
                : message || "Check your words before using them."}
        </div>
        {review ? (
          <>
            {!clipOnly && (
              <textarea
                rows={3}
                aria-label="Spoken words"
                value={words}
                onChange={(e) => setWords(e.target.value)}
              />
            )}
            {!clipOnly && words.length > limit && (
              <p>Shorten this by {words.length - limit} characters to fit.</p>
            )}
            {clip && (
              <button className="light" onClick={local}>
                Transcribe on device · 36 MB
              </button>
            )}
            <div className="takeActions">
              {onUse && (
                <button
                  className="primary"
                  disabled={!words.trim() || words.length > limit}
                  onClick={() => {
                    onUse(words.trim());
                    dismiss();
                  }}
                >
                  <Check /> Use these words
                </button>
              )}
              <button
                onClick={() => {
                  setPhase("starting");
                  setWords("");
                  setClip(null);
                  setSeconds(0);
                  again((t) => t + 1);
                }}
              >
                <Mic />
                Try again
              </button>
            </div>
          </>
        ) : (
          phase === "listening" && (
            <>
              <p className="heard">{words}</p>
              <button
                className="primary"
                onClick={() => {
                  setPhase("finishing");
                  recorder.current?.stop();
                }}
              >
                <Square fill="currentColor" /> Finish · {20 - seconds}s left
              </button>
            </>
          )
        )}
        <p className="privacy">
          {clipOnly
            ? "This clip stays in this tab until you leave the exercise."
            : "Dictation may use your browser’s speech service."}
        </p>
      </div>
    </dialog>
  );
}
