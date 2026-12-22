import { questionRequest } from "../../studio/panel";
import { questionPrompt, validateQuestion, openingContext } from "./program";
import { generate } from "../gateway";

export const maxDuration = 15;

export async function POST(req: Request) {
  if (
    !req.headers.get("content-type")?.startsWith("application/json") ||
    req.headers.get("sec-fetch-site") === "cross-site"
  )
    return new Response(null, { status: 403 });
  if (Number(req.headers.get("content-length")) > 7000)
    return new Response(null, { status: 413 });
  const body = await req.text();
  if (body.length > 5000) return new Response(null, { status: 413 });
  const input = questionRequest.safeParse(
    await Promise.resolve()
      .then(() => JSON.parse(body))
      .catch(() => null),
  );
  if (!input.success) return new Response(null, { status: 400 });
  const raw = await generate(
    req,
    "question",
    questionPrompt,
    openingContext(input.data),
  );
  const result =
    raw && validateQuestion(raw, input.data.avoid, input.data.topic);
  return Response.json(
    result ? { source: "gateway", ...result } : { source: "unavailable" },
    { headers: { "Cache-Control": "private, no-store" } },
  );
}
