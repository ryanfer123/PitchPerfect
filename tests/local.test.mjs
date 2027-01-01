import test from "node:test";
import assert from "node:assert/strict";
import { localQuestion } from "../src/app/studio/local.ts";

const modes = ["Interview", "Viva", "Pitch"];
test("every local question names the topic and can be sent back as used", () => {
  for (const mode of modes) {
    for (const topic of ["Solar energy", "सौर ऊर्जा", "x".repeat(100)]) {
      const used = [];
      for (let i = 0; i < 6; i++) {
        const q = localQuestion(mode, topic, used);
        assert.ok(q.includes(topic), q);
        assert.match(q, /^[^?]+\?$/);
        // The question request rejects a longer entry in its avoid list.
        assert.ok(q.length <= 160, q.length + " " + q);
        assert.ok(!used.includes(q), q);
        used.unshift(q);
      }
    }
  }
});
test("when every question is used the least recent one returns", () => {
  const used = [];
  for (let i = 0; i < 6; i++)
    used.unshift(localQuestion("Viva", "Databases", used));
  assert.equal(localQuestion("Viva", "Databases", used), used.at(-1));
});
test("a topic typed as a question still gives one clean question", () => {
  assert.match(
    localQuestion("Viva", " How do tides work?! ", []),
    /How do tides work[^?!]*\?$/,
  );
});
