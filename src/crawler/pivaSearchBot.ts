import { SearchDocument, CrawlQueueItem, SourceType, PlatformType } from "../types/search";

const STRIP_TRACKING_PARAMS = new Set([
  "utm_source",
  "utm_medium",
  "utm_campaign",
  "utm_term",
  "utm_content",
  "fbclid",
  "gclid",
  "msclkid",
  "ref",
  "mc_cid",
  "mc_eid",
  "si",
  "igshid"
]);

export function normalizeCanonicalUrl(rawUrl: string): string {
  const input = rawUrl.trim();
  const withScheme = /^https?:\/\//i.test(input) ? input : `https://${input}`;
  const parsed = new URL(withScheme);
  parsed.hostname = parsed.hostname.toLowerCase().replace(/^www\./, "");
  for (const key of Array.from(parsed.searchParams.keys())) {
    const lower = key.toLowerCase();
    if (STRIP_TRACKING_PARAMS.has(lower) || lower.startsWith("utm_")) {
      parsed.searchParams.delete(key);
    }
  }
  return parsed.toString().replace(/\/$/, "");
}

export function isSoft404OrThinContent(title: string, snippet: string): boolean {
  const lowerTitle = title.toLowerCase();
  if (
    lowerTitle.includes("404 not found") ||
    lowerTitle.includes("page not found") ||
    lowerTitle.includes("access denied")
  ) {
    return true;
  }
  return snippet.trim().length < 35;
}

export async function computeSha256Hash(payload: string): Promise<string> {
  const normalized = payload.trim().toLowerCase().replace(/\s+/g, " ");
  const bytes = new TextEncoder().encode(normalized);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export function jaccardNearDuplicateSimilarity(a: string, b: string): number {
  const tokensA = new Set(a.toLowerCase().split(/\W+/).filter((t) => t.length > 2));
  const tokensB = new Set(b.toLowerCase().split(/\W+/).filter((t) => t.length > 2));
  if (tokensA.size === 0 || tokensB.size === 0) return 0;
  let intersection = 0;
  for (const t of tokensA) {
    if (tokensB.has(t)) intersection++;
  }
  const union = tokensA.size + tokensB.size - intersection;
  return intersection / union;
}
