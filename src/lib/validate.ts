import { unwrapProgram } from "./openui-envelope";
import { createParser } from "@openuidev/lang-core";
import spec from "../generated/spec.json";
import { cues, duplicate, locate, type Input } from "./coach";
import { z } from "zod";
const parser = createParser(spec.schema, spec.root);
const line = z.string().trim().min(1).max(260);
const props = z.discriminatedUnion("typeName", [
  z.object({
    typeName: z.literal("Trim"),
    props: z.object({ phrases: z.array(line).min(1).max(4) }),
  }),
  z.object({
    typeName: z.literal("Detail"),
    props: z.object({ question: line, starter: line }),
  }),
  z.object({
    typeName: z.literal("Story"),
    props: z.object({ beats: z.array(line).min(2).max(4) }),
  }),
  z.object({
    typeName: z.literal("Rhythm"),
    props: z.object({ chunks: z.array(line).min(2).max(5) }),
  }),
]);
const screen = z.object({
  typeName: z.literal("Workshop"),
  props: z.object({
    headline: z.string().trim().min(3).max(100),
    tools: z.array(props).length(1),
    followUp: line,
  }),
});

// Preserve signs and units. Formatting ₹1,20,000 as ₹120000 or 12% as
// 12 percent is fine, but 12 people must never turn into 12% or ₹12.
function quantities(text: string) {
  return Array.from(
    text
      .normalize("NFKC")
      .matchAll(
        /(?:[-−+]\s*)?(?:(?:\p{Sc}|\bINR\b|\bRs\.?)\s*)?\p{Nd}+(?:[.,]\p{Nd}+)*(?:\s*(?:%|per\s*cent\b|lakhs?\b|crores?\b))?/giu,
      ),
    ([raw]) =>
      raw
        .toLowerCase()
        .replace(/\s+/g, "")
        .replace("−", "-")
        .replace(/inr|rs\.?/, "₹")
        .replace("percent", "%")
        .replace(/(lakh|crore)s$/, "$1")
        .replace(/,(?=\d{2},|\d{3}(?!\d))/g, ""),
  );
}

function safeCut(phrase: string, input: Input) {
  const start = locate(input.answer, phrase);
  if (start < 0 || phrase.length > 56) return false;
  // The editor can offer the same button again. A later technical or literal
  // use of the same phrase must not be removed after the first cut.
  if (cues(input).fillers.some((s) => s.toLowerCase() === phrase.toLowerCase()))
    return true;
  // Dictation may omit punctuation. Allow adjacent spoken fillers, including
  // “Um, basically” and “I mean we…”, without permitting arbitrary fragments.
  if (
    !/^(?:um+|uh+|erm+|basically|i mean)(?:[,;…\s]+(?:um+|uh+|erm+|basically|i mean))*[,;…]?$/i.test(
      phrase,
    )
  )
    return false;
  let offset = start;
  while (offset >= 0) {
    const before = input.answer.slice(0, offset).trimEnd();
    if (before && !/[.!?,;…]$/.test(before)) return false;
    const after = input.answer.slice(offset + phrase.length);
    if (
      /i mean$/i.test(phrase) &&
      !/^\s*(?:[,;…]|(?:we|i|they|he|she|it)\b)/i.test(after)
    )
      return false;
    const next = locate(after, phrase);
    if (next < 0) break;
    offset += phrase.length + next;
  }
  return true;
}
export function validate(raw: string, i: Input) {
  if (raw.length > 4500) return null;
  const body = unwrapProgram(raw);
  if (
    body.length > 4200 ||
    !/^root\s*=\s*Workshop\(/.test(body) ||
    body
      .replace(/"(?:\\.|[^"\\])*"/g, "")
      .match(/[$@{}]|\b(Query|Mutation|Action)\b/)
  )
    return null;
  const parsed = parser.parse(body);
  const m = parsed.meta;
  if (
    m.incomplete ||
    m.unresolved.length ||
    m.errors.length ||
    m.orphaned.length
  )
    return null;
  const result = screen.safeParse(parsed.root);
  if (!result.success) return null;
  const {
    headline,
    tools: [tool],
    followUp,
  } = result.data.props;
  if (
    !followUp.endsWith("?") ||
    followUp.split("?").length !== 2 ||
    duplicate(followUp, i)
  )
    return null;
  const source = i.answer + " " + i.question;
  const text = [headline, followUp, JSON.stringify(tool.props)].join(" ");
  if (/https?:|you (?:sound|seem) (?:nervous|insecure)|<script/i.test(text))
    return null;
  const numbers = new Set(quantities(source));
  if (quantities(text).some((n) => !numbers.has(n))) return null;
  if (tool.typeName !== "Trim") {
    // A hypothetical in the panel question is not a first-person achievement.
    const answerNumbers = new Set(quantities(i.answer));
    const lines =
      tool.typeName === "Story"
        ? tool.props.beats
        : tool.typeName === "Rhythm"
          ? tool.props.chunks
          : [tool.props.starter];
    if (lines.some((s) => quantities(s).some((n) => !answerNumbers.has(n))))
      return null;
  } else {
    // Keep usable cuts even if the model also selected a protected word.
    tool.props.phrases = tool.props.phrases.filter((s) => safeCut(s, i));
    if (!tool.props.phrases.length) return null;
  }
  // Re-encode only the validated visual nodes. Never forward arbitrary programs or prose.
  return (
    "root = Workshop(" +
    JSON.stringify(headline) +
    ", [tool], " +
    JSON.stringify(followUp) +
    ")\ntool = " +
    tool.typeName +
    "(" +
    Object.values(tool.props)
      .map((v) => JSON.stringify(v))
      .join(", ") +
    ")"
  );
}
