import { cues, pace, words, type Input } from "./coach";

export type Take = { words: number; fillers: number; pace: number };

export function measure(input: Input): Take {
  return {
    words: words(input.answer),
    fillers: cues(input).fillers.length,
    pace: pace(input),
  };
}

// State what changed and leave the judgement to the speaker.
export function compare(before: Take, after: Take) {
  const rows = [
    { label: "words", before: before.words, after: after.words },
    { label: "possible fillers", before: before.fillers, after: after.fillers },
  ];
  // A typed take has no pace.
  if (before.pace && after.pace)
    rows.push({ label: "wpm", before: before.pace, after: after.pace });
  return rows;
}
