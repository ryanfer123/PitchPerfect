/**
 * From the repo root, with the app running and Playwright installed:
 *   npm install --no-save --package-lock=false playwright
 *   node scripts/check-studio.mjs http://127.0.0.1:3000
 * Simulates the microphone, browser dictation and OpenUI replies, so it needs
 * no API key and sends no audio. Runs each check on a desktop and a phone size.
 * Set BROWSER_CHANNEL=chrome to use an installed Chrome.
 */
import assert from "node:assert/strict";
import { createRequire } from "node:module";

const { chromium, devices } = createRequire(import.meta.url)("playwright");
const root = process.argv[2] || "http://127.0.0.1:3000";
const sizes = {
  desktop: { viewport: { width: 1280, height: 820 } },
  phone: devices["Pixel 7"],
};

// Each engine says its own lines. All but the last then end by themselves, as
// browsers do after a silence. `slow` engines take that long to start listening.
function fakeDictation({ lines = [], slow = 0 }) {
  window.engines = 0;
  class Engine {
    start() {
      const turn = window.engines++;
      const wait = turn ? slow : 0;
      this.timers = [
        setTimeout(() => this.onstart?.(), wait),
        setTimeout(() => {
          if (lines[turn])
            this.onresult?.({ results: [[{ transcript: lines[turn] }]] });
        }, wait + 200),
      ];
      if (turn < lines.length - 1)
        this.timers.push(setTimeout(() => this.finish(), wait + 1200));
    }
    finish() {
      if (this.ended) return;
      this.ended = true;
      this.timers.forEach(clearTimeout);
      this.onend?.();
    }
    stop() {
      setTimeout(() => this.finish(), 10);
    }
    abort() {
      this.ended = true;
      this.timers.forEach(clearTimeout);
    }
  }
  window.SpeechRecognition = window.webkitSpeechRecognition = Engine;
}

const button = (page, name) => page.getByRole("button", { name, exact: true });
const press = (page, name) => button(page, name).click();
async function ask(page, question = "How did your team reduce the queue?") {
  await press(page, "Custom question");
  await page.locator("dialog textarea").fill(question);
  await press(page, "Use question");
}
async function coach(page, answer) {
  await press(page, "Type instead");
  await page.getByRole("textbox", { name: "Your answer" }).fill(answer);
  await press(page, "Coach my answer");
  await page.locator(".workbench").waitFor();
}
async function fits(page, stage) {
  const size = page.viewportSize();
  await page.setViewportSize({ width: 320, height: size.height });
  const width = await page.evaluate(() => document.documentElement.scrollWidth);
  assert(width <= 320, `${stage} overflows at 320px: ${width}px`);
  await page.setViewportSize(size);
}
const reply = (program) => (route) =>
  route.fulfill({ json: { source: "local", program } });
const detail =
  'root = Workshop("Show your part", [tool], "How did you staff it?")\ntool = Detail("What did you do?", "I took…")';
const rhythm =
  'root = Workshop("Give each idea a breath", [tool], "How did you check it?")\ntool = Rhythm(["We had a queue.", "I opened a counter.", "The wait fell."])';
const first =
  "Basically, we had a long queue. Basically, we opened another counter.";

const checks = {
  "dropped dictation keeps every word": {
    dictation: { lines: ["We had a long queue", "so I opened a counter"] },
    async run(page) {
      await ask(page);
      await press(page, "Record answer");
      await page.getByText("so I opened a counter").waitFor();
      await press(page, "Finish answer");
      const entry = page.getByRole("textbox", { name: "Your answer" });
      assert.equal(
        await entry.inputValue(),
        "We had a long queue so I opened a counter",
      );
      assert.equal(await page.getByText(/may be missing/).count(), 0);
    },
  },
  "speech during a gap is flagged and can be transcribed": {
    dictation: { lines: ["We had a long queue", "after that"], slow: 2500 },
    async run(page) {
      await ask(page);
      await press(page, "Record answer");
      await page.getByText("after that").waitFor();
      await press(page, "Finish answer");
      await page.getByText(/some words may be missing/).waitFor();
      await button(page, "Transcribe on device · 36 MB").waitFor();
      await fits(page, "Gap warning");
    },
  },
  "a gap is flagged even when the browser cannot save audio": {
    dictation: { lines: ["We had a long queue", "after that"], slow: 2500 },
    async run(page) {
      await page.evaluate(() => {
        window.MediaRecorder = undefined;
      });
      await ask(page);
      await press(page, "Record answer");
      await page.getByText("after that").waitFor();
      await press(page, "Finish answer");
      await page.getByText(/some words may be missing. Check/).waitFor();
      assert.equal(await page.getByText(/Play it back/).count(), 0);
    },
  },
  "a second take is compared with the one before": {
    async run(page) {
      await page.route("**/api/coach", reply(detail));
      await ask(page);
      await coach(page, first);
      const strip = page.getByRole("group", { name: "Since your last take" });
      assert.equal(await strip.count(), 0);
      await press(page, "Rehearse this version");
      await coach(page, "I opened another counter.");
      const expected = /11 → 4 words[\s\S]*2 → 0 possible fillers/;
      assert.match(await strip.innerText(), expected);
      await fits(page, "Comparison");
      // Checking the transcript again is still the same second take.
      await press(page, "Back");
      await press(page, "Coach my answer");
      await page.locator(".workbench").waitFor();
      assert.match(await strip.innerText(), expected);
      await page.locator(".follow").click();
      await coach(page, "Two classmates helped.");
      assert.equal(await strip.count(), 0);
    },
  },
  "recording a beat leaves the answer alone": {
    async run(page) {
      await page.route("**/api/coach", reply(rhythm));
      await ask(page);
      await coach(page, first);
      await press(page, "Record this beat");
      await page.waitForTimeout(1200);
      await page.getByRole("button", { name: /^Finish/ }).click();
      const clip = page.locator(".rhythmTool audio");
      await clip.waitFor();
      assert.equal(await page.evaluate(() => window.engines), 0);
      assert.equal(
        await page.getByRole("textbox", { name: "Revised answer" }).inputValue(),
        first,
      );
      await fits(page, "Beat playback");
      await press(page, "Beat 2");
      assert.equal(await clip.count(), 0);
      await press(page, "Beat 1");
      assert.equal(await clip.count(), 1);
      await press(page, "History");
      assert.equal(await page.locator("dialog .log").count(), 1);
    },
  },
  "a topic always gets a question": {
    async run(page) {
      let offline = false;
      await page.route("**/api/question", (route) =>
        offline
          ? route.abort("failed")
          : route.fulfill({ json: { source: "unavailable" } }),
      );
      await press(page, "Marketing");
      await press(page, "Generate question");
      const heading = page.locator(".question h1");
      await heading.filter({ hasText: /Marketing.*\?$/ }).waitFor();
      await page.getByText("Local question", { exact: true }).waitFor();
      await fits(page, "Local question");
      const earlier = await heading.innerText();
      offline = true;
      await press(page, "New question");
      await heading.filter({ hasText: /Marketing.*\?$/ }).waitFor();
      assert.notEqual(await heading.innerText(), earlier);
      assert(await button(page, "Record answer").isEnabled());
    },
  },
};

const browser = await chromium.launch({
  channel: process.env.BROWSER_CHANNEL,
  args: [
    "--use-fake-device-for-media-stream",
    "--use-fake-ui-for-media-stream",
  ],
});
try {
  const results = await Promise.all(
    Object.entries(sizes).flatMap(([size, options]) =>
      Object.entries(checks).map(async ([name, { dictation = {}, run }]) => {
        const context = await browser.newContext({
          ...options,
          reducedMotion: "reduce",
          permissions: ["microphone"],
        });
        context.setDefaultTimeout(15000);
        try {
          const page = await context.newPage();
          const errors = [];
          page.on("pageerror", (error) => errors.push(error.message));
          await page.addInitScript(fakeDictation, dictation);
          await page.goto(new URL("/studio", root).href);
          await run(page);
          assert.deepEqual(errors, []);
          console.log(`ok   ${size}: ${name}`);
          return true;
        } catch (error) {
          console.log(`FAIL ${size}: ${name}\n     ${error.message.split("\n")[0]}`);
          return false;
        } finally {
          await context.close();
        }
      }),
    ),
  );
  if (results.includes(false)) process.exitCode = 1;
} finally {
  await browser.close();
}
