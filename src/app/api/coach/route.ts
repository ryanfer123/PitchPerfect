import { generateSystemPrompt } from "@openuidev/lang-core";
import spec from "@/generated/spec.json";
import { requestSchema, cues, fallback } from "@/lib/coach";
import { validate } from "@/lib/validate";
export const maxDuration = 30;
const { promptOptions, ...library } = spec;
const prompt = generateSystemPrompt({ cloud: true, library, promptOptions });
const requests = new Map<string, number[]>();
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
  const host = (req.headers.get("x-real-ip") ?? "local").slice(0, 65);
  const now = Date.now();
  const hits = (requests.get(host) ?? []).filter((t) => now - t < 60000);
  if (hits.length >= 12 || !process.env.THESYS_API_KEY)
    return respond(fallback(i), "local");
  if (requests.size > 3000) requests.clear();
  requests.set(host, [...hits, now]);
  try {
    const result = await fetch("https://api.thesys.dev/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer " + process.env.THESYS_API_KEY,
      },
      signal: AbortSignal.any([req.signal, AbortSignal.timeout(21000)]),
      cache: "no-store",
      body: JSON.stringify({
        model: "google/gemini-4-hydrogen-free",
        stream: false,
        max_tokens: 5500,
        reasoning_effort: "low",
        messages: [
          { role: "system", content: prompt },
          {
            role: "user",
            content: JSON.stringify({ ...i, delivery: cues(i) }),
          },
        ],
      }),
    });
    if (result.ok) {
      const raw = (await result.json()).choices?.[0]?.message?.content;
      if (typeof raw === "string") {
        const program = validate(raw, i);
        if (program) return respond(program, "gateway");
      }
    }
  } catch {
    /* A local workshop still works during a network outage. */
  }
  return respond(fallback(i), "local");
}
