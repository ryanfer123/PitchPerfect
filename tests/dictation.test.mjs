import test from "node:test";
import assert from "node:assert/strict";
import { dictate } from "../src/app/dictation.ts";

// A stand-in for the browser engine. Tests decide when it hears or ends.
function setup() {
  const engines = [];
  let clock = 0;
  let latest = "";
  class Engine {
    constructor() {
      engines.push(this);
    }
    start() {
      this.onstart?.();
    }
    stop() {
      this.stopped = true;
    }
    abort() {
      this.aborted = true;
    }
    hear(...parts) {
      this.onresult({ results: parts.map((transcript) => [{ transcript }]) });
    }
  }
  const session = dictate(
    Engine,
    (text) => (latest = text),
    () => clock,
  );
  return {
    engines,
    session,
    last: () => engines.at(-1),
    text: () => latest,
    wait: (ms) => (clock += ms),
  };
}

test("words before and after a dropped engine are both kept once", () => {
  const t = setup();
  t.session.start();
  t.last().hear("we had a");
  t.last().hear("we had a long queue");
  t.wait(5000);
  t.last().onend();
  assert.equal(t.engines.length, 2);
  t.last().hear("so I opened");
  t.last().hear("so I opened", "a second counter");
  assert.equal(t.text(), "we had a long queue so I opened a second counter");
});

test("a late event from a replaced engine cannot change the transcript", () => {
  const t = setup();
  t.session.start();
  const old = t.last();
  old.hear("first point");
  t.wait(5000);
  old.onend();
  t.last().hear("second point");
  old.hear("first point again");
  old.onend();
  assert.equal(t.text(), "first point second point");
  assert.equal(t.engines.length, 2);
});

test("only speech heard while dictation is down counts as a gap", () => {
  const t = setup();
  t.session.start();
  t.session.sound();
  t.last().hear("one");
  t.wait(5000);
  t.last().onend();
  t.session.sound();
  assert.equal(t.session.gap(), false);

  const slow = setup();
  slow.session.start();
  slow.last().hear("one");
  slow.wait(5000);
  // The next engine has been asked to start but is not listening yet.
  slow.last().constructor.prototype.start = () => {};
  slow.last().onend();
  assert.equal(slow.session.gap(), false);
  slow.session.sound();
  assert.equal(slow.session.gap(), true);
});

test("an engine that keeps ending at once is not restarted forever", () => {
  const t = setup();
  t.session.start();
  for (let i = 0; i < 10; i++) {
    t.wait(50);
    t.last().onend?.();
  }
  assert.equal(t.engines.length, 3);
  t.session.sound();
  assert.equal(t.session.gap(), true);
});

test("quiet stretches do not use up the restarts", () => {
  const t = setup();
  t.session.start();
  for (let i = 0; i < 6; i++) {
    t.wait(8000);
    t.last().onend();
  }
  assert.equal(t.engines.length, 7);
});

test("a blocked speech service is not asked again", () => {
  const t = setup();
  t.session.start();
  t.last().onerror({ error: "not-allowed" });
  t.wait(5000);
  t.last().onend();
  assert.equal(t.engines.length, 1);
  assert.equal(t.session.blocked(), true);
});

test("stopping reports once, whether or not an engine is still running", () => {
  const t = setup();
  let calls = 0;
  t.session.start();
  t.last().hear("done");
  t.session.stop(() => calls++);
  assert.equal(calls, 0);
  t.last().onend();
  t.last().onend();
  assert.equal(calls, 1);
  assert.equal(t.engines.length, 1);

  const ended = setup();
  ended.session.start();
  ended.last().onerror({ error: "not-allowed" });
  ended.last().onend();
  ended.session.stop(() => calls++);
  assert.equal(calls, 2);
});

test("aborting ignores later events and long transcripts stay within the limit", () => {
  const t = setup();
  t.session.start();
  t.last().hear("word ".repeat(700));
  assert.equal(t.text().length, 2400);
  const before = t.text();
  t.session.abort();
  t.last().hear("more");
  t.last().onend();
  assert.equal(t.text(), before);
  assert.equal(t.engines.length, 1);
  assert.equal(t.last().aborted, true);
});
