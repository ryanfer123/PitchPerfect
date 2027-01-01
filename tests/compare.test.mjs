import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import { requestSchema } from "../src/lib/coach.ts";

const hooks = registerHooks({
  resolve(specifier, context, next) {
    if (context.parentURL?.endsWith("/lib/compare.ts") && specifier === "./coach")
      return next("./coach.ts", context);
    return next(specifier, context);
  },
});
const { measure, compare } = await import("../src/lib/compare.ts");
hooks.deregister();

const take = (answer, seconds = 0) =>
  measure(
    requestSchema.parse({
      mode: "Interview",
      question: "How did your team reduce the lunch queue?",
      answer,
      seconds,
      pauses: 0,
      prior: [],
    }),
  );
const first =
  "Basically, we had a long queue at our college canteen. I mean, we opened another counter. Basically, we cut the wait from ten minutes to five.";
const second =
  "I timed the canteen queue and opened a second counter. That cut the wait from ten minutes to five.";

test("a revised answer reports its words and fillers beside the earlier take", () => {
  assert.deepEqual(compare(take(first), take(second)), [
    { label: "words", before: 26, after: 19 },
    { label: "possible fillers", before: 3, after: 0 },
  ]);
});
test("pace needs two recorded takes", () => {
  assert.deepEqual(compare(take(first, 12), take(second, 10)).at(-1), {
    label: "wpm",
    before: 130,
    after: 114,
  });
  for (const pair of [
    [take(first, 12), take(second)],
    [take(first), take(second, 10)],
  ])
    assert.equal(compare(...pair).length, 2);
});
