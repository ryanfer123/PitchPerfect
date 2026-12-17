// The recogniser is loaded only after a request, outside the initial app bundle.
import type { Model } from "vosk-browser";
type WindowModel = Window & { Vosk?: { Model: typeof Model } };
let engine: Promise<Model> | undefined;
async function load() {
  const w = window as WindowModel;
  if (!w.Vosk)
    await new Promise<void>((resolve, reject) => {
      const script = document.createElement("script");
      script.src = "/vosk.js";
      script.onload = () => resolve();
      script.onerror = reject;
      document.head.append(script);
    });
  if (!w.Vosk) throw Error("Worker unavailable");
  const model = new w.Vosk.Model(
    new URL("/english-in.tar.gz", location.href).href,
    -1,
  );
  return new Promise<Model>((resolve, reject) => {
    const failed = () => {
      clearTimeout(timer);
      model.terminate();
      reject(new Error("Model failed to load"));
    };
    const timer = setTimeout(failed, 70000);
    model.addEventListener("error", failed, { once: true });
    model.on("load", (m) => {
      if (m.event !== "load" || !m.result) {
        failed();
        return;
      }
      model.removeEventListener("error", failed);
      clearTimeout(timer);
      resolve(model);
    });
  });
}
export async function transcribe(blob: Blob) {
  engine ??= load().catch((e) => {
    engine = undefined;
    throw e;
  });
  const model = await engine;
  const decoder = new OfflineAudioContext(1, 16000, 16000);
  const buffer = await decoder.decodeAudioData(await blob.arrayBuffer());
  const data = buffer.getChannelData(0);
  const recognizer = new model.KaldiRecognizer(16000);
  try {
    return await new Promise<string>((resolve, reject) => {
      const out: string[] = [];
      // Each submitted audio chunk yields one partial or complete result.
      const block = 8000,
        total = Math.ceil(data.length / block);
      let count = 0;
      function advance() {
        if (count < total) {
          const start = count++ * block;
          recognizer.acceptWaveformFloat(
            data.slice(start, start + block),
            16000,
          );
        } else if (count === total) {
          count++;
          recognizer.retrieveFinalResult();
        } else resolve(out.join(" ").trim().slice(0, 2400));
      }
      recognizer.on("error", reject);
      recognizer.on("result", (e) => {
        if (e.event === "result" && e.result.text) out.push(e.result.text);
        advance();
      });
      recognizer.on("partialresult", advance);
      advance();
    });
  } finally {
    recognizer.remove();
  }
}
