import { z } from "zod";
export const requestSchema = z.object({
  mode: z.enum(["Interview", "Viva", "Pitch"]),
  question: z.string().trim().min(4).max(280),
  answer: z.string().trim().min(2).max(2400),
  seconds: z.number().int().min(0).max(300),
  pauses: z.number().int().min(0).max(100),
  prior: z.array(z.string().max(280)).max(6),
  habit: z.enum(["pace", "fillers", "depth", "none"]).optional(),
  baseline: z.number().min(0).max(600).default(0),
});
export type Input = z.infer<typeof requestSchema>;
export function words(s: string) {
  return s.trim().split(/\s+/).filter(Boolean).length;
}
export function pace(i: Input) {
  return i.seconds >= 5 ? Math.round((words(i.answer) * 60) / i.seconds) : 0;
}
function fillerPhrases(answer: string) {
  const candidates = answer.matchAll(
    /(?<![\p{L}\p{M}\p{N}])(um+|uh+|erm+|basically|you know|i mean|actually|matlab)(?![\p{L}\p{M}\p{N}])/giu,
  );
  const phrases: string[] = [];
  const protectedWords = new Set<string>();
  for (const match of candidates) {
    const phrase = match[0],
      key = phrase.toLowerCase();
    const before = answer.slice(0, match.index).trimEnd();
    const after = answer.slice(match.index + phrase.length).trimStart();
    // Avoid cutting meaningful uses such as "do you know", "I mean every
    // word", the MATLAB tool, or a contrast such as "it actually worked".
    const aside = /^[,;…]/.test(after) && (!before || /[.,;!?…]$/.test(before));
    if (
      /^(um+|uh+|erm+)$/i.test(key) ||
      (aside && !/^MATLAB$/.test(phrase)) ||
      (key === "basically" && (!before || /[.!?]$/.test(before)))
    ) {
      phrases.push(phrase);
    } else protectedWords.add(key);
  }
  // The editor cuts the first match. Skip a repeated phrase with mixed uses.
  return phrases.filter((p) => !protectedWords.has(p.toLowerCase()));
}

function asksForHelp(text: string) {
  return /\b(i don['’]?t know(?! (?:if|whether|why|how many))|i do not know|no idea|give me a hint|help me start|i['’]?m stuck|pata nah[iy]n?|samajh nah[iy]n? aa raha)\b|पता नहीं|समझ नहीं आ रहा/i.test(
    text,
  );
}

function teamOnly(answer: string) {
  return (
    /\b(we|team|our)\b/i.test(answer) &&
    !/\b(i|my)\b/i.test(answer.replace(/\bi mean,|\bmy team\b/gi, ""))
  );
}

export function cues(i: Input) {
  const fillers = fillerPhrases(i.answer);
  const unsure = /\b(not sure|i guess|maybe|i i|we we|shayad)\b/i.test(
    i.answer,
  );
  const speed = pace(i);
  const shifted =
    !!speed && !!i.baseline && Math.abs(speed - i.baseline) > i.baseline * 0.28;
  const needsStart =
    asksForHelp(i.answer) || words(i.answer) <= words(fillers.join(" "));
  const stuck =
    needsStart ||
    [fillers.length >= 2, unsure, i.pauses >= 2, shifted].filter(Boolean)
      .length >= 2;
  const evidence = /\d|\b(tested|measured|surveyed|verified)\b/i.test(i.answer);
  const support = stuck
    ? "Guide with one small, concrete question"
    : /\b(because|so that|compared|instead)\b/i.test(i.answer) && evidence
      ? "Challenge one assumption with a hypothetical"
      : "Probe a specific missing detail";
  const aim = stuck
    ? "Use Detail with a short sentence starter tied to the panel question. Let the speaker supply the facts."
    : i.mode === "Interview" && teamOnly(i.answer)
      ? "Use Detail to separate the speaker's contribution from the team's work."
      : i.habit === "fillers" && fillers.length
        ? "Help replace repeated filler phrases with a deliberate pause"
        : i.habit === "pace" && speed > 165
          ? "Use a Rhythm drill to slow down"
          : i.habit === "depth" && words(i.answer) < 22 && !evidence
            ? "Ask for one concrete detail using Detail"
            : "Respond to the new information";
  return { support, fillers, speed, shifted, aim };
}
const clean = (s: string) =>
  s
    .toLowerCase()
    .replace(/[^\p{L}\p{M}\p{N}]+/gu, " ")
    .trim();
const ignore = new Set([
  "would",
  "did",
  "you",
  "could",
  "the",
  "your",
  "to",
  "a",
  "what",
  "tell",
  "me",
  "please",
  "can",
  "that",
  "which",
  "was",
  "is",
  "about",
]);
const synonyms = new Map([
  ["verify", "check"],
  ["validate", "check"],
  ["results", "result"],
  ["outcome", "result"],
  ["personally", "yourself"],
]);
export function duplicate(q: string, i: Input) {
  const tokens = (s: string) =>
    new Set(
      clean(s)
        .split(" ")
        .filter((t) => !ignore.has(t))
        .map((t) => synonyms.get(t) ?? t),
    );
  const a = tokens(q);
  return [...i.prior, i.question].some((p) => {
    const b = tokens(p);
    return (
      clean(q) === clean(p) ||
      (a.size > 1 &&
        [...a].filter((x) => b.has(x)).length >=
          0.75 * Math.max(a.size, b.size))
    );
  });
}

const starters = {
  Interview: [
    "Which task did you face?",
    "My task was…",
    "What was the first thing you tried?",
    "Who else was involved?",
  ],
  Viva: [
    "What did you want to find out?",
    "I wanted to check whether…",
    "What is one thing you could observe?",
    "What could you compare it with?",
  ],
  Pitch: [
    "Who has the problem?",
    "The person I want to help is…",
    "What is one thing they struggle with?",
    "What do they use today?",
  ],
};

export function fallback(i: Input) {
  const { fillers, speed, support } = cues(i);
  const team = i.mode === "Interview" && teamOnly(i.answer);
  const guide = support.startsWith("Guide");
  const [opening, stem, ...steps] = starters[i.mode];
  const options = {
    Interview: [
      "What would you do differently next time?",
      "Who disagreed with your approach?",
      "Which decision was hardest to make?",
      "What would you change with half the time?",
      "How did you explain the decision to others?",
      "Which skill did you have to learn?",
      "What did you choose to leave out?",
      "How would you apply that lesson here?",
      "How did you check your work?",
    ],
    Pitch: [
      "What would make people switch?",
      "Who would pay for a pilot?",
      "What would make a user come back?",
      "How would you test demand before building?",
      "What is hardest to copy?",
      "Which risk would stop the project?",
      "What is your smallest useful version?",
      "What would you cut if the budget halved?",
      "How would you measure repeat use?",
    ],
    Viva: [
      "Which assumption would you test first?",
      "What could explain a different result?",
      "How would a classmate repeat the test?",
      "How would you select a fair sample?",
      "When would this method fail?",
      "Which observation mattered most?",
      "How could you rule out coincidence?",
      "What would a simpler approach miss?",
      "Which variable would you keep fixed?",
    ],
  }[i.mode];
  const survey = /\b(survey|surveyed|interviewed|respondents)\b/i.test(
    i.answer,
  );
  const timing =
    /\b(minutes?|seconds?|wait(?:ing)? times?|queue|delay)\b/i.test(i.answer);
  const proposal = /\b(will|plan to|would|propose|intend to|going to)\b/i.test(
    i.answer,
  );
  if (support.startsWith("Challenge"))
    options.unshift(
      {
        Interview:
          "Which decision would change if your result went the other way?",
        Viva: "What other explanation would fit the same evidence?",
        Pitch: "What would you change if early users did not return?",
      }[i.mode],
    );
  if (timing)
    options.unshift(
      proposal
        ? "How would you test the change in waiting time?"
        : /\b(measured|timed|tracked|recorded)\b/i.test(i.answer)
          ? "What else could have affected those timings?"
          : "How would you measure the time difference?",
    );
  if (survey)
    options.unshift(
      proposal
        ? "How would you choose people for the survey?"
        : "Whose perspective could be missing from those responses?",
    );
  if (i.mode === "Pitch" && /₹|\b(rupees?|lakh|crore|inr)\b/i.test(i.answer))
    options.unshift("Which cost would you check first against that amount?");
  if (/\b(deadlines?|late|overdue|delayed|postponed)\b/i.test(i.answer))
    options.unshift(
      "Which part of the schedule could you change?",
      "Who needed to know about the timing first?",
    );
  if (/\b(conflict|disagreed|argued|disagreement)\b/i.test(i.answer))
    options.unshift(
      "What did the other person want?",
      "What would a fair compromise look like?",
    );
  if (/\b(budget|expenses?|costs?|funding)\b/i.test(i.answer))
    options.unshift(
      "Which expense would you protect if the budget shrank?",
      "How did you estimate that cost?",
    );
  if (/\b(offline|connectivity|network)\b/i.test(i.answer))
    options.unshift(
      "What happens when the connection returns?",
      "How would you handle two conflicting edits?",
    );
  if (/\b(errors?|bugs?|crashed|crash|outage)\b/i.test(i.answer))
    options.unshift(
      "How would you catch the same problem earlier?",
      "What was the first sign of trouble?",
    );
  if (team)
    options.unshift(
      proposal
        ? "How would you check your own contribution?"
        : "How did your own work affect the rest of the team?",
    );
  if (guide) options.unshift(...steps);
  const q =
    options.find((q) => !duplicate(q, i)) ??
    "What is the next step you would take?";
  const program = (h: string, t: string) =>
    "root = Workshop(" +
    JSON.stringify(h) +
    ", [tool], " +
    JSON.stringify(q) +
    ")\ntool = " +
    t;
  const detail = (h: string, label: string, hint: string) =>
    program(
      h,
      "Detail(" + JSON.stringify(label) + ", " + JSON.stringify(hint) + ")",
    );
  if (guide) return detail("Start with one small step", opening, stem);
  if (team)
    return proposal
      ? detail(
          "Name your role in the plan",
          "Which task would you take on?",
          "I would take responsibility for…",
        )
      : detail(
          "Show your part in the team effort",
          "What did you do personally?",
          "I took responsibility for…",
        );
  if (fillers.length >= 2 || (fillers.length && i.habit === "fillers"))
    return program(
      "Replace a filler with a pause",
      "Trim(" +
        JSON.stringify(
          [...new Set(fillers.map((s) => s.toLowerCase()))].slice(0, 4),
        ) +
        ")",
    );
  const list = i.answer.split(/(?<=[.!?।])\s+/).filter(Boolean);
  const fits = list.every((s) => s.length <= 260);
  if (speed > (i.habit === "pace" ? 165 : 175)) {
    // Dictation may return an entire take without punctuation.
    const chunks =
      list.length === 1
        ? i.answer.split(/\s+(?=and |but |because |so that |then |instead )/i)
        : list;
    if (
      chunks.length >= 2 &&
      chunks.length <= 5 &&
      chunks.every((s) => s.length <= 260)
    )
      return program(
        "Give each idea a breath",
        "Rhythm(" + JSON.stringify(chunks) + ")",
      );
  }
  if (
    list.length >= 2 &&
    list.length <= 4 &&
    fits &&
    !(i.habit === "depth" && words(i.answer) < 22 && !/\d/.test(i.answer))
  )
    return program(
      "Put your strongest point first",
      "Story(" + JSON.stringify(list) + ")",
    );
  if (survey)
    return proposal
      ? detail(
          "Plan a fair survey",
          "What would you ask each person?",
          "I would ask…",
        )
      : detail(
          "Ground the finding in a response",
          "What did one person tell you?",
          "One person said…",
        );
  if (proposal)
    return detail(
      "Make your plan testable",
      "What would count as a useful result?",
      "I would look for…",
    );
  if (i.mode === "Pitch")
    return detail(
      "Show the need behind the idea",
      "What is hard for people today?",
      "Right now, people have to…",
    );
  if (i.mode === "Interview")
    return detail(
      "Show the effect of your action",
      "What changed as a result?",
      "The result was…",
    );
  return detail(
    "Make one detail more concrete",
    "What observation supports your answer?",
    "One piece of evidence is…",
  );
}

export function behaviour(
  rows: { count: number; speed: number; fillers: number }[],
) {
  const last = rows.slice(0, 4);
  if (last.filter((t) => t.speed > 175).length >= 2) return "pace";
  if (last.filter((t) => t.fillers >= 2).length >= 2) return "fillers";
  if (last.filter((t) => t.count < 20).length >= 2) return "depth";
  return "none";
}
export function locate(text: string, phrase: string) {
  if (!phrase.trim()) return -1;
  const escaped = phrase.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  return text.search(
    new RegExp(
      "(?<![\\p{L}\\p{M}\\p{N}])" + escaped + "(?![\\p{L}\\p{M}\\p{N}])",
      "iu",
    ),
  );
}
export function cut(text: string, phrase: string) {
  const start = locate(text, phrase);
  if (start < 0) return text;
  return (
    (text.slice(0, start) + text.slice(start + phrase.length))
      .replace(/\s+([,.;?!])/g, "$1")
      .replace(/([,;])[,;]+/g, "")
      .replace(/[,;]([.?!])/g, "$1")
      .replace(/(^|[.!?])\s*[,;]+\s*/g, "$1 ")
      .replace(/\s+/g, " ")
      .trim()
      .replace(/(^|[.!?] )([a-z])/g, (t) => t.toUpperCase()) || text
  );
}

// Keep only the chosen public prompt. The answer used to rank it stays in the current take.
export function nextOpening(
  pool: string[],
  recent: { question: string; count: number; speed: number; fillers: number }[],
  skipped: string[] = [],
  answer = "",
) {
  const avoid = [...skipped, ...recent.map((r) => r.question)].filter((q) =>
    pool.includes(q),
  );
  const unused = pool.filter((q) => !avoid.includes(q));
  const candidates = unused.length
    ? unused
    : pool.filter((q) => q !== avoid[0]);
  const habit = behaviour(recent);
  const latest = recent[0];
  const focus =
    habit === "none" && latest
      ? latest.speed > 175
        ? "pace"
        : latest.fillers >= 2
          ? "fillers"
          : latest.count < 20
            ? "depth"
            : "none"
      : habit;
  const links = [
    [/\b(we|our|team|group)\b/i, /responsibility|teammate|team|group/i],
    [/\b(cost|budget|price|pay|rupees)\b/i, /budget|pay|cost|buying/i],
    [
      /\b(measured|surveyed|survey|sample|data)\b/i,
      /assumption|reliable|measurement|pilot|data/i,
    ],
    [
      /\b(failed|error|failure|missed|bug)\b/i,
      /mistake|fail|break|incomplete/i,
    ],
    [
      /\b(conflict|disagreed|disagreement)\b/i,
      /group|unpopular|managers|feedback/i,
    ],
  ];
  function score(q: string) {
    const fit = links.some(
      ([said, probe]) => said.test(answer) && probe.test(q),
    )
      ? 6
      : 0;
    const bonus =
      focus === "depth" && /how|which|decision|result|example/i.test(q)
        ? 3
        : focus === "pace" && /one |first|simpler|without using jargon/i.test(q)
          ? 3
          : focus === "fillers"
            ? Math.max(0, 17 - words(q)) * 0.25
            : 0;
    return fit + bonus + (unused.length ? 0 : avoid.indexOf(q) * 10);
  }
  return candidates.sort((a, b) => score(b) - score(a))[0] ?? pool[0];
}
