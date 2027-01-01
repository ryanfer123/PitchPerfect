export type Recognition = {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  start: () => void;
  stop: () => void;
  abort: () => void;
  onstart: () => void;
  onresult: (e: {
    results: ArrayLike<ArrayLike<{ transcript: string }>>;
  }) => void;
  onend: () => void;
  onerror: (e: { error: string }) => void;
};

const fatal = [
  "not-allowed",
  "service-not-allowed",
  "audio-capture",
  "language-not-supported",
];

// Browsers end dictation after a silence or a service hiccup, even in
// continuous mode. Keep what was heard and listen again until told to stop.
export function dictate(
  Engine: new () => Recognition,
  onText: (text: string) => void,
  now: () => number = () => performance.now(),
) {
  let engine: Recognition | undefined;
  let kept = "",
    current = "";
  let listening = false,
    dropped = false,
    missed = false,
    blocked = false,
    closed = false;
  let failures = 0;
  let finish: (() => void) | undefined;
  const text = () =>
    [kept, current].filter(Boolean).join(" ").slice(0, 2400);

  function start() {
    const next = new Engine();
    const began = now();
    let heard = false;
    engine = next;
    next.lang = "en-IN";
    next.continuous = true;
    next.interimResults = true;
    next.onstart = () => {
      if (engine === next) listening = true;
    };
    next.onresult = (e) => {
      if (closed || engine !== next) return;
      current = Array.from(e.results, (r) => r[0]?.transcript.trim())
        .filter(Boolean)
        .join(" ");
      heard ||= !!current;
      onText(text());
    };
    next.onerror = (e) => {
      if (engine === next && fatal.includes(e.error)) blocked = true;
    };
    next.onend = () => {
      if (closed || engine !== next) return;
      kept = text();
      current = "";
      engine = undefined;
      listening = false;
      if (finish) {
        closed = true;
        finish();
        return;
      }
      dropped = true;
      failures = !heard && now() - began < 1000 ? failures + 1 : 0;
      if (failures >= 3) blocked = true;
      if (!blocked) start();
    };
    try {
      next.start();
    } catch {
      engine = undefined;
      dropped = blocked = true;
    }
  }

  return {
    start,
    stop(done: () => void) {
      if (closed || finish) return;
      finish = done;
      try {
        if (engine) {
          engine.stop();
          return;
        }
      } catch {}
      closed = true;
      done();
    },
    abort() {
      closed = true;
      try {
        engine?.abort();
      } catch {}
    },
    // The recorder calls this whenever the microphone picks up a voice.
    sound() {
      if (dropped && !listening) missed = true;
    },
    gap: () => missed,
    blocked: () => blocked,
  };
}
