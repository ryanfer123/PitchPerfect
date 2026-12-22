"use client";
import { useRef, useState } from "react";
import Image from "next/image";
import { ChevronRight, ChevronLeft, Play, X } from "lucide-react";
const screens = [
  ["practice", "Practice"],
  ["coach", "Talk to Pip"],
  ["tip", "Personal tip"],
  ["panel", "Sparring"],
  ["live-setup", "Live interview"],
  ["welcome", "Choose a goal"],
  ["choice", "First try"],
  ["models", "Speech setup"],
];
export function Preview() {
  const [step, set] = useState(0);
  const go = (n: number) =>
    set((i) => (i + n + screens.length) % screens.length);
  return (
    <div className="preview" role="group" aria-label="Android app preview">
      <div className="orbit">
        <svg viewBox="0 0 600 560" aria-hidden="true" className="pulse">
          {Array.from({ length: 54 }, (_, i) => {
            const dy = Math.round(
              14 + Math.abs(Math.sin(i * 0.4) * Math.cos(i * 0.28)) * 83,
            );
            return (
              <path
                key={i}
                style={{ animationDelay: -i * 0.13 + "s" }}
                d={"M" + (9 + i * 11) + " " + (270 - dy) + "v" + dy * 2}
                stroke="#1b1b23"
                strokeWidth={6}
                strokeLinecap="round"
              />
            );
          })}
        </svg>
        <div className="device">
          <Image
            key={step}
            priority
            src={"/screens/" + screens[step][0] + ".webp"}
            width={720}
            height={1480}
            alt={screens[step][1] + " on Samsung"}
          />
        </div>
      </div>
      <div className="previewBar">
        <div className="cycle">
          <button onClick={() => go(-1)} aria-label="Previous app screen">
            <ChevronLeft />
          </button>
          <span aria-live="polite">{screens[step][1]}</span>
          <button onClick={() => go(1)} aria-label="Next app screen">
            <ChevronRight />
          </button>
        </div>
      </div>
    </div>
  );
}
export function Film() {
  const dialog = useRef<HTMLDialogElement>(null),
    film = useRef<HTMLVideoElement>(null);
  const [failed, setFailed] = useState(false);
  function playFilm() {
    const player = film.current;
    if (!player) return;
    setFailed(false);
    if (player.error) player.load();
    void player.play().catch((error) => {
      if (dialog.current?.open && error.name !== "AbortError") setFailed(true);
    });
  }
  return (
    <>
      <button
        className="movieBtn"
        onClick={() => {
          dialog.current?.showModal();
          playFilm();
        }}
      >
        <Play aria-hidden="true" fill="currentColor" />
        <span>Watch demo <span className="demoDuration">· 1 min</span></span>
      </button>
      <dialog
        ref={dialog}
        className="movie"
        aria-label="PitchPerfect demo"
        onClose={() => film.current?.pause()}
        onClick={(e) => {
          if (e.target === dialog.current) dialog.current.close();
        }}
      >
        <button
          aria-label="Close video"
          onClick={() => dialog.current?.close()}
        >
          <X />
        </button>
        <video
          ref={film}
          onError={() => setFailed(true)}
          onPlaying={() => setFailed(false)}
          hidden={failed}
          controls
          playsInline
          preload="none"
          src="/pitchperfect-demo.mp4"
        >
          <track
            src="/pitchperfect-demo.vtt"
            kind="captions"
            srcLang="en"
            label="English"
          />
        </video>
        {failed && (
          <div className="filmRecovery">
            <p role="status">The demo couldn’t play. Check your connection and try again.</p>
            <button onClick={playFilm}>Retry playback</button>
            <a href="/pitchperfect-demo.mp4">Open video directly</a>
          </div>
        )}
      </dialog>
    </>
  );
}
