// Use separate quotas so browsing panels cannot exhaust the review budget.
const requests = new Map<string, number[]>();
export async function generate(
  req: Request,
  task: "question" | "coach",
  prompt: string,
  payload: unknown,
): Promise<string | null> {
  const host = task + (req.headers.get("x-real-ip") ?? "local").slice(0, 65);
  const now = Date.now();
  const hits = (requests.get(host) ?? []).filter((t) => now - t < 60000);
  if (hits.length >= 12 || !process.env.THESYS_API_KEY) return null;
  if (requests.size > 3000) requests.clear();
  requests.set(host, [...hits, now]);
  try {
    const result = await fetch("https://api.thesys.dev/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer " + process.env.THESYS_API_KEY,
      },
      signal: AbortSignal.any([
        req.signal,
        AbortSignal.timeout(task === "question" ? 9500 : 21000),
      ]),
      cache: "no-store",
      body: JSON.stringify({
        model: "google/gemini-4-hydrogen-free",
        stream: false,
        max_tokens: task === "question" ? 1400 : 5500,
        reasoning_effort: "low",
        messages: [
          { role: "system", content: prompt },
          {
            role: "user",
            content: JSON.stringify(payload),
          },
        ],
      }),
    });
    if (result.ok) {
      const raw = (await result.json()).choices?.[0]?.message?.content;
      if (typeof raw === "string") return raw;
    }
  } catch {
    // Callers label local exercises explicitly.
  }
  return null;
}
