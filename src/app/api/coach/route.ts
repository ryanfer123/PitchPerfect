import { generate } from "../gateway";
import { generateSystemPrompt } from "@openuidev/lang-core";
import spec from "@/generated/spec.json";
import { requestSchema, cues, fallback } from "@/lib/coach";
import { validate } from "@/lib/validate";
export const maxDuration = 30;
const { promptOptions, ...library } = spec;
const prompt = generateSystemPrompt({ cloud: true, library, promptOptions });
export async function POST(req: Request) {
  if (
    !req.headers.get("content-type")?.startsWith("application/json") ||
    req.headers.get("sec-fetch-site") === "cross-site"
  )
    return new Response(null, { status: 403 });
  if (Number(req.headers.get("content-length")) > 18000)
    return new Response(null, { status: 413 });
  const body = await req.text();
  if (body.length > 15000) return new Response(null, { status: 413 });
  const data = requestSchema.safeParse(
    await Promise.resolve()
      .then(() => JSON.parse(body))
      .catch(() => null),
  );
  if (!data.success) return new Response(null, { status: 400 });
  const i = data.data;
  const respond = (program: string, source: string) =>
    Response.json(
      { program, source },
      { headers: { "Cache-Control": "private, no-store" } },
    );
  const raw = await generate(req, "coach", prompt, { ...i, delivery: cues(i) });
  if (raw)
    try {
      const program = validate(raw, i);
      if (program) return respond(program, "gateway");
    } catch {
      // An invalid workshop should not strand the speaker on the review screen.
    }
  return respond(fallback(i), "local");
}
