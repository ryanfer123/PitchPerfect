// Gateway responses may carry a library identifier, even for non-streaming
// requests. Accept one complete frame only. Callers still validate its tree.
export function unwrapProgram(raw: string): string {
  const content = raw.trim();
  const frame = content.match(
    /^\]\]>openui:content\?thesys=true(?:&libraryVersion=pitchperfect)?\s+([\s\S]*?)\s*\]\]>openui:end$/,
  );
  const inner = (frame?.[1] ?? content).trim();
  if (inner.includes("]]>openui:")) return "";
  const body = inner.match(/^```(?:openui-lang|openui)?\s*([\s\S]*?)```$/)?.[1] ?? inner;
  return body.includes("```") ? "" : body.trim();
}
