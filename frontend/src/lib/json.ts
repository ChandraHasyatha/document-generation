export function parseJsonObject(value: string, requireNonEmpty = false): Record<string, unknown> {
  let parsed: unknown;
  try {
    parsed = JSON.parse(value) as unknown;
  } catch {
    throw new Error('The value must be valid JSON.');
  }
  if (parsed === null || Array.isArray(parsed) || typeof parsed !== 'object') {
    throw new Error('The value must be a JSON object.');
  }
  if (requireNonEmpty && Object.keys(parsed).length === 0) {
    throw new Error('The JSON object must not be empty.');
  }
  return parsed as Record<string, unknown>;
}

export function formatJsonObject(value: string): string {
  return JSON.stringify(parseJsonObject(value), null, 2);
}
