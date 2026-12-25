/** Trims whitespace and trailing slashes; returns null unless it is an http(s) URL. */
export function normalizeServerUrl(raw: string): string | null {
  const url = raw.trim().replace(/\/+$/, "");
  return /^https?:\/\/\S+$/.test(url) ? url : null;
}
