export type JsonArrayResult<T> = { ok: true; value: T[] } | { ok: false; error: string };

export function parseJsonArray<T>(text: string, itemLabel: string): JsonArrayResult<T> {
  let parsed: unknown;
  try {
    parsed = JSON.parse(text);
  } catch (e) {
    return { ok: false, error: `Invalid JSON: ${e instanceof Error ? e.message : String(e)}` };
  }
  if (!Array.isArray(parsed)) return { ok: false, error: `Expected a JSON array of ${itemLabel}.` };
  if (parsed.some((item) => typeof item !== 'object' || item === null || Array.isArray(item))) {
    return { ok: false, error: `Every array entry must be a JSON object (${itemLabel}).` };
  }
  return { ok: true, value: parsed as T[] };
}
