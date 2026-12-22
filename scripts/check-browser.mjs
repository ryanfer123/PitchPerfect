/**
 * From the repo root, with Chrome and ffmpeg installed and the app running:
 *   npm install --no-save --package-lock=false playwright
 *   node scripts/check-browser.mjs http://127.0.0.1:3000
 * Uses a fresh browser profile, a simulated microphone and the bundled viva.
 * Generates a Viva opening on Study groups, then submits the fixture transcript.
 * Set CHECK_RECOVERY=1 to simulate failed video and speech-script requests.
 * Set REQUIRE_GATEWAY=1 to fail if a local OpenUI drill was returned.
 */
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync } from "node:fs";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const { chromium } = createRequire(import.meta.url)("playwright");
const root = process.argv[2] || "http://127.0.0.1:3000";
const pcm = fileURLToPath(
  new URL("../android/app/src/main/assets/viva.pcm", import.meta.url),
);
const temp = mkdtempSync(join(tmpdir(), "pitchperfect-"));
const wav = join(temp, "viva.wav");
let browser;
try {
  execFileSync("ffmpeg", [
    "-v",
    "error",
    "-f",
    "s16le",
    "-ar",
    "16000",
    "-ac",
    "1",
    "-i",
    pcm,
    "-ar",
    "48000",
    wav,
  ]);
  browser = await chromium.launch({
    channel: "chrome",
    args: [
      "--use-fake-device-for-media-stream",
      "--use-fake-ui-for-media-stream",
      "--use-file-for-fake-audio-capture=" + wav + "%noloop",
    ],
  });
  const page = await browser.newPage({
    reducedMotion: "reduce",
    viewport: { width: 1280, height: 820 },
  });
  const errors = [];
  page.on("pageerror", (error) => errors.push(error.message));
  // Force the browser down the local Vosk path without using vendor dictation.
  await page.addInitScript(() => {
    for (const key of ["SpeechRecognition", "webkitSpeechRecognition"]) {
      Object.defineProperty(window, key, { value: undefined });
    }
  });
  const click = (name) =>
    page.getByRole("button", { name, exact: true }).click();
  const checkLayout = async (stage) => {
    const width = await page.evaluate(
      () => document.documentElement.scrollWidth,
    );
    assert(
      width <= page.viewportSize().width,
      `${stage} overflow, width ${width}px`,
    );
  };
  let scriptLoads = 0;
  const checkRecovery = process.env.CHECK_RECOVERY === "1";
  if (checkRecovery) {
    const movie = "**/pitchperfect-demo.mp4";
    await page.route(movie, (route) => route.abort("failed"));
    await page.goto(root);
    await page.locator(".movieBtn").click();
    const retry = page.getByRole("button", { name: "Retry playback" });
    await retry.waitFor();
    assert.equal(
      await page.getByText("Open video directly").getAttribute("href"),
      "/pitchperfect-demo.mp4",
    );
    await page.unroute(movie);
    await retry.click();
    await page.waitForFunction(() => document.querySelector("video").currentTime > 0);
    await click("Close video");
    await page.route("**/vosk.js", (route) =>
      ++scriptLoads === 1 ? route.abort("failed") : route.continue(),
    );
  }
  await page.goto(new URL("/studio", root).href);
  await page.evaluate(() => document.fonts.ready);
  await click("Viva");
  await page.getByText("Viva examiner", { exact: true }).waitFor();
  await click("Study groups");
  const [opening] = await Promise.all([
    page.waitForResponse((r) => new URL(r.url()).pathname === "/api/question"),
    click("Generate question"),
  ]);
  assert.equal(opening.request().postDataJSON().topic, "Study groups");
  assert.equal((await opening.json()).source, "gateway");
  await page.locator(".question h1").filter({ hasText: /\?$/ }).waitFor();
  await page.locator("button:has-text('Record answer'):enabled").waitFor();
  await checkLayout("Desktop practice");
  const initial = await page.locator("h1").innerText();
  await click("Record answer");
  await page
    .locator(".readout time")
    .first()
    .filter({ hasText: /0:1[4-9]/ })
    .waitFor();
  await click("Finish answer");
  await page.getByRole("button", { name: /Transcribe on device/ }).click();
  const entry = page.getByRole("textbox", { name: "Your answer" });
  await page.waitForFunction(
    () => document.querySelector(".entry textarea")?.value.length > 0,
    null,
    { timeout: 90000 },
  );
  if (checkRecovery) assert.equal(scriptLoads, 2);
  const transcript = await entry.inputValue();
  assert.match(transcript, /study group/i);
  assert.match(transcript, /students?/i);
  console.log("Recognised the study-group fixture with local Vosk.");

  await page.setViewportSize({ width: 320, height: 844 });
  await checkLayout("Transcript");
  const [response] = await Promise.all([
    page.waitForResponse((r) => new URL(r.url()).pathname === "/api/coach"),
    click("Coach my answer"),
  ]);
  assert.equal(response.status(), 200);
  assert.equal(response.request().postDataJSON().answer, transcript.trim());
  const { source, program } = await response.json();
  assert.match(program, /^root = Workshop\(/);
  if (process.env.REQUIRE_GATEWAY === "1") assert.equal(source, "gateway");
  const follow = page.locator(".follow");
  await follow.waitFor();
  await checkLayout("Workshop");
  assert.equal(await page.locator(".tool").count(), 1);
  const draft = page.getByRole("textbox", { name: "Revised answer" });
  assert.equal(await draft.inputValue(), transcript.trim());
  await draft.fill("I tested the idea with my classmates.");
  await page.getByText(/words · Edited/).waitFor();
  await follow.click();
  await page.getByText("Viva examiner", { exact: true }).waitFor();
  const question = (await page.locator("h1").innerText()).trim();
  assert.notEqual(question, initial);
  assert.match(question, /\?$/);
  await checkLayout("Follow-up");
  await click("History");
  await page.locator("dialog .log").waitFor();
  await checkLayout("History");
  await click("Clear history");
  await click("Clear history");
  await page.locator("dialog").waitFor({ state: "hidden" });
  await click("History");
  await page.getByText("Your reviewed takes will appear here.").waitFor();
  assert.deepEqual(errors, []);
  console.log(
    `Passed ${source} workshop, edit, follow-up, 320px layout and history reset.`,
  );
} finally {
  try {
    await browser?.close();
  } finally {
    rmSync(temp, { recursive: true, force: true });
  }
}
