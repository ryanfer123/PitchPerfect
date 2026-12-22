import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";

// Mirror the Next.js bundler's local TypeScript and JSON resolution in Node.
const hooks = registerHooks({
  resolve(specifier, context, next) {
    if (!context.parentURL?.endsWith("/src/lib/validate.ts"))
      return next(specifier, context);
    if (specifier === "./openui-envelope") return next("./openui-envelope.ts", context);
    if (specifier === "./coach") return next("./coach.ts", context);
    if (specifier.endsWith(".json")) {
      return {
        ...next(specifier, context),
        importAttributes: { type: "json" },
      };
    }
    return next(specifier, context);
  },
});
const { validate } = await import("../src/lib/validate.ts");
hooks.deregister();

const take = {
  mode: "Interview",
  question: "What would you do with ₹500?",
  answer: "Um, basically we tested MATLAB. I mean we didn’t use it again.",
  seconds: 0,
  pauses: 0,
  prior: [],
  baseline: 0,
};
const program = (tool, question = "What did your team discover?") =>
  'root = Workshop("Give one clear example", [tool], ' +
  JSON.stringify(question) +
  ")\ntool = " +
  tool;
const trim = (phrases) => program("Trim(" + JSON.stringify(phrases) + ")");

test("valid model workshops survive parsing, normalisation and re-encoding", () => {
  for (const raw of [
    trim(["Um, basically", "I mean"]),
    program('Detail("What did you try?", "I started with…")'),
    program('Story(["We tested MATLAB.","We didn’t use it again."])'),
    program('Rhythm(["We tested MATLAB.","We didn’t use it again."])'),
  ]) {
    assert.equal(validate(raw, take), raw);
    assert.equal(validate("```openui-lang\n" + raw + "\n```", take), raw);
  }
});

test("a model cannot offer arbitrary technical terms, negations or fragments as cuts", () => {
  assert.equal(validate(trim(["Um", "MATLAB", "didn’t"]), take), trim(["Um"]));
  const mixed = {
    ...take,
    answer: "Basically, we tested it. It was basically complete.",
  };
  assert.equal(validate(trim(["basically"]), mixed), null);
  const repeated = {
    ...take,
    answer: "Um, basically we tested it. Basically we fixed it.",
  };
  assert.equal(
    validate(trim(["Um", "Basically"]), repeated),
    trim(["Um", "Basically"]),
  );
  for (const phrase of [
    "MATLAB",
    "matlab",
    "tested",
    "didn’t",
    "we didn’t",
    "never",
    "um",
  ]) {
    const input = {
      ...take,
      answer: "We tested MATLAB. We didn’t deploy it. Never skip the summary.",
    };
    assert.equal(validate(trim([phrase]), input), null, phrase);
  }
  assert.equal(
    validate(trim(["I mean"]), { ...take, answer: "I mean every word." }),
    null,
  );
  assert.equal(
    validate(trim(["you know"]), { ...take, answer: "Do you know MATLAB?" }),
    null,
  );
});

test("equivalent currency and percentage formatting is allowed but invented values are rejected", () => {
  const input = { ...take, answer: "I saved ₹1,20,000 and cut costs by 12%." };
  const amount = (s) =>
    program('Story(["I saved ' + s + '.", "Costs fell by 12 percent."])');
  assert.ok(validate(amount("₹120000"), input));
  for (const value of ["₹500", "₹12000", "₹12", "12", "−12%", "१३%"]) {
    assert.equal(validate(amount(value), input), null, value);
  }
  assert.equal(
    validate(program('Rhythm(["I received ₹500.", "I used it."])'), take),
    null,
  );
  assert.equal(
    validate(program('Detail("What changed?", "I saved ₹500 by…")'), take),
    null,
  );
});

test("reject broken, duplicate, non-workshop and ungrounded responses", () => {
  for (const raw of [
    "Here is some advice.",
    "root = Workshop(",
    program('Other("Test")'),
    program('Trim(["Um"])', take.question),
    program('Trim(["Um"])', "Why did you save ₹50?"),
    program('Trim(["Um"])', "What else? Why?"),
    program('Trim(["Um"])', "What did you do"),
  ]) {
    assert.equal(validate(raw, take), null, raw);
  }
});

test("accept one PitchPerfect gateway frame while preserving workshop checks", () => {
  const frame = (s) =>
    "]]>openui:content?thesys=true&libraryVersion=pitchperfect\n" +
    s + "\n]]>openui:end";
  const body = program('Detail("What did you test?", "I asked…")');
  assert.equal(validate(frame(body), take), body);
  assert.equal(validate(frame(body).replace("&libraryVersion=pitchperfect", ""), take), body);
  for (const raw of [
    frame(body).replace("pitchperfect", "another"),
    frame(body).replace("]]>openui:end", ""),
    frame(body) + frame(body),
    "Advice\n" + frame(body),
    frame("Plain chat"),
    frame(program('Detail("What changed?", "I saved ₹500 by…")')),
    frame(program('Trim(["Um"])', take.question)),
  ]) assert.equal(validate(raw, take), null);
});
