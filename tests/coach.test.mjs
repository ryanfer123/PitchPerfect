import test from "node:test";
import assert from "node:assert/strict";
import { createParser } from "@openuidev/lang-core";
import spec from "../src/generated/spec.json" with { type: "json" };
import {
  requestSchema,
  words,
  pace,
  cues,
  duplicate,
  fallback,
  behaviour,
  nextOpening,
  cut,
  locate,
} from "../src/lib/coach.ts";

const parser = createParser(spec.schema, spec.root);
const input = (patch = {}) =>
  requestSchema.parse({
    mode: "Interview",
    answer: "I fixed the switch.",
    question: "How did you handle that challenge?",
    seconds: 0,
    pauses: 0,
    prior: [],
    ...patch,
  });

// Parse exactly what the browser receives against the generated component contract.
function workshop(take) {
  const program = fallback(take);
  const { root, meta } = parser.parse(program);
  assert.equal(meta.incomplete, false, program);
  for (const key of ["errors", "unresolved", "orphaned"]) {
    assert.deepEqual(meta[key], [], program);
  }
  assert.equal(root?.typeName, "Workshop", program);
  assert.ok(root.props.headline?.trim());
  assert.equal(root.props.tools.length, 1);
  assert.match(root.props.followUp, /^[^?]+\?$/u);
  const [tool] = root.props.tools;
  assert.ok(["Detail", "Rhythm", "Story", "Trim"].includes(tool.typeName));
  return { tool, follow: root.props.followUp };
}

test("validate bounds, trim whitespace and default an absent baseline", () => {
  const take = input({ answer: "   My result.   " });
  assert.equal(take.answer, "My result.");
  assert.equal(take.baseline, 0);
  const full = input({
    question: "a".repeat(280),
    answer: "b".repeat(2400),
    prior: Array(6).fill("c".repeat(280)),
    seconds: 300,
    pauses: 100,
    baseline: 600,
  });
  workshop(full);
  for (const [field, values] of Object.entries({
    mode: ["Practice", null],
    question: ["why", " ".repeat(10), "x".repeat(281)],
    answer: [" ", " a ", "x".repeat(2401), {}, null],
    seconds: [-1, 301, 1.5, "23", Infinity],
    pauses: [-1, 101, 0.5],
    prior: [Array(7).fill("Q"), ["x".repeat(281)], "Q"],
    baseline: [-1, 601, NaN],
  })) {
    for (const value of values) {
      assert.equal(
        requestSchema.safeParse({ ...take, [field]: value }).success,
        false,
        field,
      );
    }
  }
});

test("typed and sub-five-second turns never report a guessed speaking rate", () => {
  const answer = "   I\nchecked   every\tresult  twice. ";
  assert.equal(words(answer), 5);
  assert.equal(words("  "), 0);
  assert.equal(pace(input({ answer })), 0);
  assert.equal(pace(input({ answer, seconds: 4 })), 0);
  assert.equal(pace(input({ answer, seconds: 5 })), 60);
  assert.equal(cues(input({ answer, baseline: 150 })).shifted, false);
});

test("adapt support to the speaker's own baseline, not one isolated pause", () => {
  const turn = input({
    answer:
      "I measured the waiting times because the queue doubled on Fridays.",
    seconds: 6,
  });
  assert.equal(pace(turn), 110);
  const normal = cues({ ...turn, baseline: 110, pauses: 2 });
  assert.equal(normal.shifted, false);
  assert.match(normal.support, /challenge/i);
  const change = cues({ ...turn, baseline: 170, pauses: 2 });
  assert.equal(change.shifted, true);
  assert.match(change.support, /guide/i);
  assert.doesNotMatch(
    cues({ ...turn, baseline: 170, pauses: 1 }).support,
    /guide/i,
  );
});

test("distinguish requests for help, hesitation, and unsupported claims", () => {
  assert.match(cues(input({ answer: "Give me a hint" })).support, /guide/i);
  assert.match(
    cues(input({ answer: "Pata nahi, um, uh, I might try again." })).support,
    /guide/i,
  );
  assert.doesNotMatch(
    cues(input({ answer: "Maybe the pump worked." })).support,
    /guide|challenge/i,
  );
  assert.deepEqual(
    cues(input({ answer: "The summary included a human survey." })).fillers,
    [],
  );
});

test("one transcript yields different follow-ups for each panel", () => {
  const questions = ["Interview", "Viva", "Pitch"].map(
    (mode) => workshop(input({ mode })).follow,
  );
  assert.equal(new Set(questions).size, 3);
  const team = workshop(input({ answer: "Our team fixed a switch." }));
  assert.equal(team.tool.typeName, "Detail");
  assert.match(team.follow, /personal|responsib|own|contribut/i);
  const survey = workshop(
    input({ mode: "Viva", answer: "I surveyed 15 people." }),
  );
  assert.match(survey.follow, /missing|perspective|respond|survey/i);
});

test("speak-in-beats and story editors preserve the same words at different speeds", () => {
  const sentences = [
    "I spoke to the college volunteers about the lunch queue.",
    "We opened a second counter and measured the waiting time.",
  ];
  const answer = sentences.join(" ");
  const typed = workshop(input({ answer })).tool;
  const fast = workshop(input({ answer, seconds: 5 })).tool;
  assert.equal(typed.typeName, "Story");
  assert.deepEqual(typed.props.beats, sentences);
  assert.equal(fast.typeName, "Rhythm");
  assert.deepEqual(fast.props.chunks, sentences);
});

test("only transcript filler phrases are offered as possible cuts", () => {
  const answer =
    "Um, um, I mean we never lost 15 kits. Basically, you know, uh, we counted twice.";
  const { tool } = workshop(input({ answer }));
  assert.equal(tool.typeName, "Trim");
  assert.ok(tool.props.phrases.length >= 1 && tool.props.phrases.length <= 4);
  for (const phrase of tool.props.phrases) {
    assert.ok(answer.toLowerCase().includes(phrase.toLowerCase()));
    assert.doesNotMatch(phrase, /never|lost|15|twice/);
  }
});

test("quoted Lang-like content remains text inside exactly one generated tool", () => {
  const lines = [
    'The file was called "a.txt" and cost ₹20.',
    'I read the line "root = Workshop([])" and kept $draft unchanged.',
  ];
  const { tool } = workshop(input({ answer: lines.join("\n") }));
  assert.equal(tool.typeName, "Story");
  assert.deepEqual(tool.props.beats, lines);
});

test("normalised and substantially overlapping questions are filtered", () => {
  const take = input({ prior: ["How would you check the result?"] });
  assert.ok(duplicate(" HOW did you handle THAT challenge!", take));
  assert.ok(duplicate("How could you check your result?", take));
  assert.equal(duplicate("Who would finance the rollout?", take), false);
});

test("an extended local session does not repeat the current or six most recent prompts", () => {
  for (const mode of ["Interview", "Viva", "Pitch"]) {
    let take = input({ mode });
    for (let turn = 1; turn <= 15; turn++) {
      const { follow } = workshop(take);
      assert.equal(
        duplicate(follow, take),
        false,
        mode + " turn " + turn + " repeated " + follow,
      );
      take = input({
        mode,
        prior: [...take.prior, take.question].slice(-6),
        question: follow,
      });
    }
  }
});

test("stuck speakers receive a sentence starter for the right panel, even after earlier filler practice", () => {
  for (const answer of [
    "Pata nahin",
    "मुझे पता नहीं",
    "I’m stuck",
    "Um, um, uh.",
  ]) {
    const prompts = new Set();
    for (const mode of ["Interview", "Viva", "Pitch"]) {
      const turn = input({ answer, mode, habit: "fillers" });
      assert.match(cues(turn).aim, /Detail/);
      const { tool, follow } = workshop(turn);
      assert.equal(tool.typeName, "Detail");
      assert.match(tool.props.starter, /…$/);
      assert.notEqual(follow, tool.props.question);
      prompts.add(tool.props.question);
    }
    assert.equal(prompts.size, 3);
  }
});

test("meaningful discourse and software names survive suggested cuts", () => {
  const turn = input({
    answer:
      "Do you know MATLAB? I mean every word. It actually worked. It was basically complete.",
  });
  assert.deepEqual(cues(turn).fillers, []);
  assert.deepEqual(
    cues(input({ answer: "Matlab, um, I solved it." })).fillers,
    ["Matlab", "um"],
  );
  assert.equal(locate("summary", "um"), -1);
  assert.equal(locate("किताब", "कित"), -1);
  assert.equal(cut("I saw, um, the bus.", "um"), "I saw the bus.");
  assert.equal(cut("Um, we saved ₹200.", "um"), "We saved ₹200.");
});

test("short answers adapt to recent practice but evidence can move the speaker on", () => {
  const brief = { count: 7, speed: 0, fillers: 0 };
  const habit = behaviour([brief, brief]);
  assert.equal(habit, "depth");
  assert.equal(
    workshop(input({ habit, answer: "I checked the switch. It worked." })).tool
      .typeName,
    "Detail",
  );
  assert.equal(
    workshop(input({ habit, answer: "I checked 4 switches. Only 1 worked." }))
      .tool.typeName,
    "Story",
  );
  assert.equal(
    behaviour(
      Array(4)
        .fill({ ...brief, count: 45 })
        .concat(brief, brief),
    ),
    "none",
  );
});

test("pace history adjusts breath groups even in unpunctuated dictation", () => {
  const row = { count: 50, speed: 183, fillers: 0 };
  const habit = behaviour([row, row]);
  assert.equal(habit, "pace");
  const answer =
    "I tested the counter and I spoke to each volunteer because the queue was getting too long";
  const turn = input({ answer, seconds: 6, habit });
  assert.equal(pace(turn), 170);
  assert.equal(workshop(turn).tool.props.chunks.join(" "), answer);
  assert.notEqual(workshop({ ...turn, habit: "none" }).tool.typeName, "Rhythm");
});

test("a proposed pilot stays in the future and a budget prompts a cost question", () => {
  const survey = workshop(
    input({ mode: "Viva", answer: "I will survey students before the pilot." }),
  );
  assert.match(survey.follow, /would/);
  assert.match(survey.tool.props.starter, /would/);
  const pitch = workshop(
    input({ mode: "Pitch", answer: "I plan to run a pilot for ₹500." }),
  );
  assert.match(pitch.follow, /cost/);
  const interview = workshop(input({ answer: "My team will run the pilot." }));
  assert.match(interview.tool.props.starter, /would/);
});

test("paraphrases and already measured waiting times lead to a fresh probe", () => {
  const turn = input({
    question: "How did you check your results?",
    answer: "I measured waiting times in minutes.",
  });
  assert.equal(duplicate("How could you verify the outcome?", turn), true);
  assert.match(workshop(turn).follow, /affected/);
});

test("extreme pace with a long passage never breaks the per-beat limit", () => {
  const turn = input({
    answer: "I repeated this line ".repeat(50) + ". Then I paused.",
    seconds: 7,
  });
  assert.equal(workshop(turn).tool.typeName, "Detail");
});

test("new prompts react to the last answer and skip recent prompts", () => {
  const pool = [
    "Describe a difficult choice.",
    "Tell me about a teammate.",
    "How did you fix a mistake?",
    "Explain one decision.",
  ];
  const past = [{ question: pool[0], count: 38, speed: 110, fillers: 0 }];
  assert.equal(nextOpening(pool, past, [], "I worked with our team"), pool[1]);
  assert.equal(nextOpening(pool, past, [], "I fixed a bug"), pool[2]);
  assert.equal(nextOpening(pool, [{ ...past[0], speed: 194 }]), pool[3]);
  assert.equal(
    nextOpening(pool, past, pool.slice(1, 3), "I fixed a bug"),
    pool[3],
  );
});
test("same interview prompt, different answers, different probes", () => {
  for (const [answer, pattern] of [
    ["I surveyed students", /responses/],
    ["I missed the deadline", /schedule/],
    ["I managed the budget", /expense/],
    ["I fixed a network problem", /connection/],
  ]) {
    assert.match(fallback(input({ answer })).split("\n")[0], pattern);
  }
});
