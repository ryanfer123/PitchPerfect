import { z } from "zod";

// Shared contract for the gateway prompt, parser and React renderer.
export const panel = {
  name: "PanelQuestion",
  props: z.object({ text: z.string().trim().min(14).max(160) }),
  description:
    "One specific spoken question in plain English for a student in India. At most 24 words. End with a single question mark.",
};

export const panelProgram = (text: string) =>
  "root = PanelQuestion(" + JSON.stringify(text) + ")";

export const topicSchema = z
  .string()
  .trim()
  .min(2)
  .max(100)
  .regex(/[\p{L}\p{N}]/u)
  .refine((value) => !/[<>@{}\n\r]|https?:|www\./i.test(value));

export const questionRequest = z.strictObject({
  topic: topicSchema,
  mode: z.enum(["Interview", "Viva", "Pitch"]),
  seconds: z.union([
    z.literal(30),
    z.literal(60),
    z.literal(90),
    z.literal(120),
  ]),
  habit: z.enum(["pace", "fillers", "depth", "none"]),
  recent: z
    .array(
      z.strictObject({
        count: z.number().int().min(0).max(2400),
        speed: z.number().int().min(0).max(600),
        fillers: z.number().int().min(0).max(1200),
        pauses: z.number().int().min(0).max(100),
      }),
    )
    .max(4),
  avoid: z.array(z.string().trim().min(4).max(160)).max(8),
});
export type QuestionRequest = z.infer<typeof questionRequest>;
export type PanelMode = QuestionRequest["mode"];
export type Summary = {
  mode: PanelMode;
  question: string;
  generated?: boolean;
  date: number;
  count: number;
  speed: number;
  fillers: number;
  pauses?: number;
};

// Whitelist fields: never resend answers, custom questions, personal follow-ups,
// or timestamps on initial page load or when switching panels.
export function practiceContext(
  mode: PanelMode,
  seconds: QuestionRequest["seconds"],
  habit: QuestionRequest["habit"],
  session: string[],
  history: Summary[],
  topic: string,
): QuestionRequest {
  const rows = history.filter((h) => h.mode === mode);
  return {
    mode,
    topic: topic.trim(),
    seconds,
    habit,
    recent: rows.slice(0, 4).map(({ count, speed, fillers, pauses }) => ({
      count,
      speed: Math.min(600, speed),
      fillers,
      pauses: pauses ?? 0,
    })),
    // Only this topic's session openings. History may be for another subject.
    avoid: [...new Set(session)].slice(0, 8),
  };
}

// One instance per mounted studio. Only validated generated openings go here.
// The avoid list changes as the user previews different durations, even when
// their practice history and delivery cues are unchanged.
export class UnusedOpenings {
  private slots = new Map<string, { text: string; cues: string }>();

  private key({ mode, seconds, topic }: QuestionRequest) {
    return JSON.stringify([mode, seconds, topic.trim()]);
  }

  private cues({ habit, recent }: QuestionRequest) {
    return JSON.stringify([habit, recent]);
  }

  lookup(input: QuestionRequest, fresh = false) {
    const key = this.key(input);
    const slot = this.slots.get(key);
    if (!slot) return;
    if (fresh || slot.cues !== this.cues(input)) {
      this.slots.delete(key);
      return;
    }
    return slot.text;
  }

  accept(input: QuestionRequest, response: unknown) {
    const result = gatewayOpening.safeParse(response);
    if (!result.success) return;
    const { text, program } = result.data;
    if (program !== panelProgram(text) || input.avoid.includes(text)) return;
    // Bound memory even if somebody cycles through a large number of topics.
    if (this.slots.size >= 12)
      this.slots.delete(this.slots.keys().next().value!);
    this.slots.set(this.key(input), { text, cues: this.cues(input) });
    return text;
  }

  use(text: string) {
    for (const [key, slot] of this.slots)
      if (slot.text === text) this.slots.delete(key);
  }

  clear() {
    this.slots.clear();
  }
}

const gatewayOpening = z.strictObject({
  source: z.literal("gateway"),
  text: panel.props.shape.text,
  program: z.string().max(1200),
});
