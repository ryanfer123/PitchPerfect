type Recognition = {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  start: () => void;
  stop: () => void;
  abort: () => void;
  onresult: (e: {
    results: ArrayLike<ArrayLike<{ transcript: string }>>;
  }) => void;
  onend: () => void;
  onerror: (e: { error: string }) => void;
};
type RecWindow = Window & {
  webkitSpeechRecognition?: new () => Recognition;
  SpeechRecognition?: new () => Recognition;
};
export function record(
  limit: number,
  listen: () => void,
  onText: (s: string) => void,
  onFrame: (s: number, n: number) => void,
  finish: (
    t: string,
    n: number,
    p: number,
    blob: Blob | null,
    msg: string,
  ) => void,
) {
  const w = window as RecWindow,
    C = w.SpeechRecognition ?? w.webkitSpeechRecognition;
  let rec: Recognition | undefined,
    media: MediaStream | undefined,
    audio: AudioContext | undefined,
    writer: MediaRecorder | undefined;
  let stopped = false,
    closed = false,
    started = 0,
    elapsed = 0,
    text = "",
    issue = "",
    raf = 0,
    quiet = 0,
    voiced = false,
    pauses = 0;
  let timeout: ReturnType<typeof setTimeout>;
  const chunks: Blob[] = [];
  const clean = () => {
    clearTimeout(timeout);
    cancelAnimationFrame(raf);
    media?.getTracks().forEach((t) => t.stop());
    void audio?.close().catch(() => {});
  };
  function end(cancel = false) {
    if (closed) return;
    closed = true;
    try {
      rec?.abort();
    } catch {}
    function ready() {
      if (!cancel)
        finish(
          text.trim(),
          elapsed,
          pauses,
          chunks.length ? new Blob(chunks, { type: chunks[0].type }) : null,
          issue,
        );
    }
    if (writer?.state === "recording") {
      writer.onstop = ready;
      writer.stop();
    } else ready();
    clean();
  }
  function stop() {
    if (stopped || closed) return;
    stopped = true;
    cancelAnimationFrame(raf);
    elapsed = started
      ? Math.min(limit, Math.round((performance.now() - started) / 1000))
      : 0;
    if (!rec) {
      end();
      return;
    }
    timeout = setTimeout(() => end(), 850);
    try {
      rec.stop();
    } catch {
      end();
    }
  }
  async function begin() {
    try {
      media = await navigator.mediaDevices.getUserMedia({ audio: true });
      if (closed || document.hidden) {
        if (!closed) end();
        media.getTracks().forEach((t) => t.stop());
        return;
      }
      audio = new AudioContext();
      const meter = audio.createAnalyser();
      meter.fftSize = 1024;
      audio.createMediaStreamSource(media).connect(meter);
      const samples = new Float32Array(meter.fftSize);
      if (window.MediaRecorder) {
        writer = new MediaRecorder(media);
        writer.ondataavailable = (e) => {
          if (e.data.size) chunks.push(e.data);
        };
        writer.start();
      }
      if (C) {
        rec = new C();
        rec.lang = "en-IN";
        rec.continuous = true;
        rec.interimResults = true;
        rec.onresult = (e) => {
          if (closed) return;
          text = Array.from(e.results, (r) => r[0]?.transcript)
            .join(" ")
            .trim()
            .slice(0, 2400);
          onText(text);
        };
        rec.onerror = (e) => {
          if (!closed && !stopped && e.error !== "aborted")
            issue =
              "Auto-transcription stopped. You can play back your take and edit the words.";
        };
        rec.onend = () => {
          if (!closed && stopped) end();
        };
        try {
          rec.start();
        } catch {
          issue = "Please type what you said after recording.";
          rec = undefined;
        }
      } else
        issue =
          "Try on-device transcription or type along with your recording.";
      started = performance.now();
      listen();
      let last = 0;
      function loop() {
        if (stopped || closed) return;
        const now = performance.now(),
          sec = (now - started) / 1000;
        if (sec >= limit) {
          stop();
          return;
        }
        if (now - last > 55) {
          last = now;
          meter.getFloatTimeDomainData(samples);
          const level = Math.sqrt(
            samples.reduce((a, b) => a + b * b, 0) / samples.length,
          );
          if (level > 0.025) {
            if (voiced && quiet && now - quiet > 2000) pauses++;
            quiet = 0;
            voiced = true;
          } else if (voiced && !quiet) quiet = now;
          onFrame(Math.min(1, level * 7), Math.floor(sec));
        }
        raf = requestAnimationFrame(loop);
      }
      loop();
    } catch {
      issue =
        "Microphone unavailable. Allow access in your browser or type your answer here.";
      end();
    }
  }
  void begin();
  return { stop, cancel: () => end(true) };
}
