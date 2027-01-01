import type { PanelMode } from "./panel";

// Used when OpenUI cannot supply an opening. Each question must read well with
// a role, a project or an idea, and must not assume anything about it. Keep the
// wording under 60 characters so a full-length topic still fits an avoid list.
const openings: Record<PanelMode, ((topic: string) => string)[]> = {
  Interview: [
    (t) => `What drew you to ${t}, and how have you prepared?`,
    (t) => `Which of your projects best shows you are ready for ${t}?`,
    (t) => `What would you want to learn first in ${t}?`,
    (t) => `Which skill for ${t} have you taught yourself?`,
    (t) => `What do you find hardest about ${t}, and why?`,
    (t) => `When did feedback change how you approach ${t}?`,
  ],
  Viva: [
    (t) => `What question did you want to answer about ${t}?`,
    (t) => `How would you check a finding about ${t}?`,
    (t) => `Which assumption about ${t} would you test first?`,
    (t) => `What would a simpler approach to ${t} miss?`,
    (t) => `How would a classmate repeat your work on ${t}?`,
    (t) => `Where could an error change a conclusion about ${t}?`,
  ],
  Pitch: [
    (t) => `Who would benefit first from your idea about ${t}?`,
    (t) => `What do people do today without your idea on ${t}?`,
    (t) => `How would you test demand for your idea on ${t}?`,
    (t) => `Which risk could stop your idea about ${t}?`,
    (t) => `What would you build first for your idea on ${t}?`,
    (t) => `Who would pay for your idea about ${t}, and why?`,
  ],
};

// `avoid` lists used questions, most recent first.
export function localQuestion(
  mode: PanelMode,
  topic: string,
  avoid: string[],
) {
  const subject = topic.replace(/[?!]+/g, "").trim();
  const pool = openings[mode].map((ask) => ask(subject));
  return (
    pool.find((q) => !avoid.includes(q)) ??
    pool.reduce((a, b) => (avoid.indexOf(b) > avoid.indexOf(a) ? b : a))
  );
}
