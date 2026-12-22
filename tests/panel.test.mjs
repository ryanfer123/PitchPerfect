import test from "node:test";
import assert from "node:assert/strict";
import { registerHooks } from "node:module";
import {
  panelProgram,
  practiceContext,
  UnusedOpenings,
  questionRequest,
} from "../src/app/studio/panel.ts";

const hooks = registerHooks({
  resolve(specifier, context, next) {
    if (
      context.parentURL?.endsWith("/api/question/program.ts") &&
      (specifier === "../../studio/panel" || specifier === "../../../lib/openui-envelope")
    )
      return next(specifier + ".ts", context);
    return next(specifier, context);
  },
});
const { validateQuestion, openingContext, questionPrompt } = await import(
  "../src/app/api/question/program.ts"
);
hooks.deregister();

const text = "How would you check the reliability of your measurements?";
const program = panelProgram(text);
test("gateway and bare OpenUI Lang questions render the same canonical panel", () => {
  assert.match(questionPrompt, /PanelQuestion/);
  const wrapped =
    "]]>openui:content?thesys=true\n```openui-lang\n" +
    program +
    "\n```\n]]>openui:end";
  for (const raw of [program, wrapped, wrapped.replace("true", "true&libraryVersion=pitchperfect")])
    assert.deepEqual(validateQuestion(raw, [], "measurements"), {
      program,
      text,
    });
});
test("reject plain text, extra actions, malformed, unsafe and repeated prompts", () => {
  for (const bad of [
    text,
    "Advice\n" + program,
    program + '\nfoo=Action("x")',
    program.slice(0, -1),
    panelProgram("Tell me something about your experiment."),
    panelProgram("How did you measure it? What next?"),
    panelProgram("What is your email address?"),
    panelProgram("Have you opened https://example.org?"),
    panelProgram("How " + "long ".repeat(35) + "is it?"),
  ])
    assert.equal(validateQuestion(bad, [], "measurements"), null);
  for (const previous of [
    text,
    text.toUpperCase(),
    text.replace("would", "could"),
  ])
    assert.equal(validateQuestion(program, [previous], "measurements"), null);
});
test("openers use bounded same-panel cues and public questions only", () => {
  const take = {
    mode: "Viva",
    count: 20,
    speed: 141,
    fillers: 3,
    pauses: 2,
    question: "private custom prompt",
    date: 123,
    answer: "private speech",
  };
  const log = [
    { ...take, mode: "Pitch", generated: true },
    { ...take, question: text, generated: true },
    ...Array(5).fill(take),
  ];
  const input = practiceContext(
    "Viva",
    60,
    "fillers",
    [text, "What surprised you?"],
    log,
    "measurements",
  );
  assert.deepEqual(questionRequest.parse(input), {
    mode: "Viva",
    seconds: 60,
    topic: "measurements",
    habit: "fillers",
    avoid: [text, "What surprised you?"],
    recent: Array(4).fill({ count: 20, speed: 141, fillers: 3, pauses: 2 }),
  });
  assert.equal(openingContext(input), input);
  assert.equal(
    questionRequest.safeParse({ ...input, answer: "private" }).success,
    false,
  );
  assert.equal(
    questionRequest.safeParse({ ...input, seconds: 20 }).success,
    false,
  );
  assert.equal(
    questionRequest.safeParse({ ...input, recent: [take] }).success,
    false,
  );
});
test("all three cold-start panels get a theme and no example phrasing", () => {
  for (const mode of ["Interview", "Viva", "Pitch"]) {
    const cold = openingContext(
      practiceContext(mode, 30, "none", [], [], "measurements"),
    );
    assert.ok(cold.suggestedTheme);
    assert.ok(!cold.suggestedTheme.includes("?"));
    assert.deepEqual(cold.avoid, []);
  }
});

const generated = { source: "gateway", text, program };
test("unused openings survive panel and duration switches only for the same delivery context", () => {
  const cache = new UnusedOpenings();
  const viva = practiceContext("Viva", 60, "none", [], [], "measurements");
  assert.equal(cache.accept(viva, generated), text);
  assert.equal(cache.lookup({ ...viva, mode: "Pitch" }), undefined);
  assert.equal(cache.lookup({ ...viva, topic: "databases" }), undefined);
  assert.equal(cache.lookup({ ...viva, seconds: 90 }), undefined);
  assert.equal(cache.lookup({ ...viva, avoid: [text] }), text);
  assert.equal(new UnusedOpenings().lookup(viva), undefined);
  assert.equal(cache.lookup({ ...viva, habit: "pace" }), undefined);
  cache.accept(viva, generated);
  assert.equal(
    cache.lookup({
      ...viva,
      recent: [{ speed: 150, fillers: 1, count: 45, pauses: 2 }],
    }),
    undefined,
  );
});
test("fresh, attempted and history-cleared openings cannot be resurrected", () => {
  const cache = new UnusedOpenings();
  const panel = practiceContext(
    "Interview",
    60,
    "none",
    [],
    [],
    "measurements",
  );
  cache.accept(panel, generated);
  assert.equal(cache.lookup(panel, true), undefined);
  assert.equal(cache.lookup(panel), undefined);
  cache.accept(panel, generated);
  cache.use(text);
  assert.equal(cache.lookup(panel), undefined);
  cache.accept(panel, generated);
  cache.clear();
  assert.equal(cache.lookup(panel), undefined);
});
test("do not cache local, stale, malformed or answer-bearing results", () => {
  const cache = new UnusedOpenings();
  const input = practiceContext("Pitch", 60, "none", [], [], "measurements");
  for (const invalid of [
    { ...generated, source: "local" },
    { ...generated, answer: "private" },
    { ...generated, program: "plain text" },
  ])
    assert.equal(cache.accept(input, invalid), undefined);
  assert.equal(cache.accept({ ...input, avoid: [text] }, generated), undefined);
  assert.equal(cache.lookup(input), undefined);
});

test("topics are required and must reach the model for every panel", () => {
  for (const mode of ["Interview", "Pitch", "Viva"]) {
    const input = practiceContext(mode, 60, "none", [], [], "Study groups");
    assert.equal(
      openingContext(questionRequest.parse(input)).topic,
      "Study groups",
    );
    for (const topic of [undefined, null, " ", "@", "<form>", "a".repeat(101)])
      assert.equal(
        questionRequest.safeParse({ ...input, topic }).success,
        false,
      );
  }
});
test("reject unrelated questions and keep recent topics private", () => {
  const study = panelProgram("How does your study group split revision tasks?");
  assert.ok(validateQuestion(study, [], "Study groups"));
  assert.equal(validateQuestion(study, [], "Cloud computing"), null);
  assert.equal(validateQuestion(program, [], "Study groups"), null);
  assert.ok(
    validateQuestion(panelProgram("How would you measure AI bias?"), [], "AI"),
  );
  const previous = {
    mode: "Viva",
    generated: true,
    question: "Whose private research?",
    count: 56,
    fillers: 1,
    pauses: 0,
    speed: 110,
    date: 1,
  };
  const payload = practiceContext(
    "Viva",
    60,
    "none",
    [],
    [previous],
    "Study groups",
  );
  assert.deepEqual(payload.avoid, []);
  assert.ok(!JSON.stringify(payload).includes("private"));
});
