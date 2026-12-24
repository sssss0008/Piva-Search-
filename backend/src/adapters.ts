import crypto from "node:crypto";
import type { CheerioAPI } from "cheerio";

export type PivaPageCategory = "web" | "news";
export type PivaSearchCategory = "web" | "news" | "images";

export interface PivaIndexedPage {
  id: string;
  url: string;
  domain: string;
  title: string;
  meta_description: string;
  headings: string[];
  body_text: string;
  markdown_excerpt: string;
  favicon_url: string;
  og_image: string;
  category: PivaPageCategory;
  word_count: number;
  is_https: boolean;
  inbound_links_count: number;
  outbound_links: string[];
  crawled_at: number; // Unix epoch seconds for Typesense int64 sorting
}

export interface UnifiedSearchResult {
  id: string;
  url: string;
  domain: string;
  title: string;
  snippet: string;
  favicon_url: string;
  thumbnail_url: string;
  category: PivaSearchCategory;
  source: "Piva Index" | "Live Web";
  relevance_score: number;
  inbound_links_count: number;
  crawled_at: number;
}

export interface SearchQueryOptions {
  query: string;
  page: number;
  perPage: number;
  category: PivaSearchCategory;
}

export interface SearchIndexResult {
  hits: UnifiedSearchResult[];
  found: number;
  highConfidenceCount: number;
}

export interface SearchIndexAdapter {
  readonly name: "typesense" | "meilisearch" | "yacy";
  ensureReady(): Promise<void>;
  healthCheck(): Promise<boolean>;
  upsertPage(page: PivaIndexedPage): Promise<void>;
  search(options: SearchQueryOptions): Promise<SearchIndexResult>;
  suggest(prefix: string, limit?: number): Promise<string[]>;
}

export interface CrawlQueueRecord {
  url_hash: string;
  url: string;
  domain: string;
  status: "pending" | "crawled" | "rejected_thin" | "error";
  priority: number;
  inbound_links_count: number;
  category: PivaPageCategory;
  next_crawl_at: number; // Unix epoch ms
  last_crawled_at: number | null;
  word_count: number;
  discovered_from: string;
  retry_count: number;
}

export interface CrawlerAdapter {
  readonly name: "crawlee" | "scrapy";
  crawlBatch(urls: CrawlQueueRecord[]): Promise<number>;
}

const TRACKING_PARAMS = new Set([
  "fbclid",
  "gclid",
  "dclid",
  "msclkid",
  "yclid",
  "mc_cid",
  "mc_eid",
  "igshid",
  "si",
  "ref",
  "ref_src",
  "ref_url",
  "spm",
  "ved",
  "ei",
  "sxsrf",
  "feature",
  "_hsenc",
  "_hsmi",
]);

/**
 * Normalizes a URL to canonical form, strips tracking parameters (utm_*, fbclid, gclid, etc.),
 * removes URL fragments, and rejects non-HTTP(S) schemes.
 */
export function normalizeCanonicalUrl(rawUrl: string, baseUrl?: string): string | null {
  try {
    const parsed = baseUrl ? new URL(rawUrl.trim(), baseUrl) : new URL(rawUrl.trim());
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
      return null;
    }

    parsed.hash = "";
    parsed.hostname = parsed.hostname.toLowerCase();

    if (
      (parsed.protocol === "https:" && parsed.port === "443") ||
      (parsed.protocol === "http:" && parsed.port === "80")
    ) {
      parsed.port = "";
    }

    const keysToDelete: string[] = [];
    parsed.searchParams.forEach((_val, key) => {
      const lower = key.toLowerCase();
      if (lower.startsWith("utm_") || TRACKING_PARAMS.has(lower)) {
        keysToDelete.push(key);
      }
    });
    for (const key of keysToDelete) {
      parsed.searchParams.delete(key);
    }

    // Sort remaining query params deterministically for deduplication
    parsed.searchParams.sort();

    // Normalize trailing slash on non-root paths
    if (parsed.pathname.length > 1 && parsed.pathname.endsWith("/")) {
      parsed.pathname = parsed.pathname.slice(0, -1);
    }

    return parsed.toString();
  } catch {
    return null;
  }
}

export function sha256UrlHash(canonicalUrl: string): string {
  return crypto.createHash("sha256").update(canonicalUrl).digest("hex");
}

export function extractDomain(canonicalUrl: string): string {
  try {
    return new URL(canonicalUrl).hostname.replace(/^www\./, "").toLowerCase();
  } catch {
    return "unknown";
  }
}

/**
 * Classifies page category (news vs web) and computes dynamic smart re-crawl interval:
 * - Breaking news / fresh articles: 6 hours
 * - Active blogs / feeds / journals: 48 hours
 * - Evergreen reference pages: 7 days
 */
export function classifyCategoryAndRecrawlMs(
  canonicalUrl: string,
  title: string,
  hasArticleMeta: boolean
): { category: PivaPageCategory; recrawlIntervalMs: number } {
  const lowerUrl = canonicalUrl.toLowerCase();
  const lowerTitle = title.toLowerCase();

  const isNews =
    hasArticleMeta ||
    /\/(news|breaking|world|politics|finance|markets|tech-news|latest|202[5-9]\/\d{2})\b/.test(lowerUrl) ||
    /(reuters|apnews|bbc\.co|theguardian|techcrunch|arstechnica|theverge|npr\.org|aljazeera)/.test(lowerUrl) ||
    /\b(breaking|live updates|announced today)\b/.test(lowerTitle);

  if (isNews) {
    return {
      category: "news",
      recrawlIntervalMs: 6 * 60 * 60 * 1000, // 6 hours
    };
  }

  const isBlog =
    /\/(blog|posts|articles|journal|changelog|releases|medium\.com|substack\.com|dev\.to)\b/.test(lowerUrl);
  if (isBlog) {
    return {
      category: "web",
      recrawlIntervalMs: 48 * 60 * 60 * 1000, // 48 hours
    };
  }

  return {
    category: "web",
    recrawlIntervalMs: 7 * 24 * 60 * 60 * 1000, // 7 days
  };
}

/**
 * Crawl4AI-inspired clean Markdown & article text extractor:
 * Strips scripts, styles, nav bars, footers, ads, cookie dialogs, and hidden elements,
 * returning structured headings, clean readable body text, and concise Markdown excerpt.
 */
export function extractCleanDocumentContent($: CheerioAPI, canonicalUrl: string): {
  title: string;
  metaDescription: string;
  headings: string[];
  bodyText: string;
  markdownExcerpt: string;
  wordCount: number;
  faviconUrl: string;
  ogImage: string;
  outboundLinks: string[];
  hasArticleMeta: boolean;
} {
  const rawTitle = ($("title").first().text() || $("meta[property='og:title']").attr("content") || "")
    .replace(/\s+/g, " ")
    .trim();

  const metaDescription = (
    $("meta[name='description']").attr("content") ||
    $("meta[property='og:description']").attr("content") ||
    ""
  )
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 480);

  const ogImageRaw = $("meta[property='og:image']").attr("content") || "";
  const ogImage = ogImageRaw ? normalizeCanonicalUrl(ogImageRaw, canonicalUrl) || "" : "";

  const iconHref =
    $("link[rel='icon']").attr("href") ||
    $("link[rel='shortcut icon']").attr("href") ||
    $("link[rel='apple-touch-icon']").attr("href") ||
    "/favicon.ico";
  const faviconUrl =
    normalizeCanonicalUrl(iconHref, canonicalUrl) ||
    `https://${extractDomain(canonicalUrl)}/favicon.ico`;

  const ogType = ($("meta[property='og:type']").attr("content") || "").toLowerCase();
  const hasArticleMeta =
    ogType === "article" ||
    $("meta[property='article:published_time']").length > 0 ||
    $("time[datetime]").length > 0;

  // Collect outbound HTTP(S) links prior to DOM pruning
  const outboundSet = new Set<string>();
  $("a[href]").each((_idx, el) => {
    if (outboundSet.size >= 40) return;
    const rel = ($(el).attr("rel") || "").toLowerCase();
    if (rel.includes("nofollow")) return;
    const href = $(el).attr("href");
    if (!href) return;
    const normalized = normalizeCanonicalUrl(href, canonicalUrl);
    if (normalized && normalized !== canonicalUrl) {
      outboundSet.add(normalized);
    }
  });

  // Remove noise nodes (Crawl4AI style DOM pruning)
  $(
    "script, style, noscript, iframe, svg, canvas, nav, footer, header, aside, form, " +
      "[role='navigation'], [role='banner'], [role='complementary'], " +
      ".advertisement, .ads, .ad-slot, .cookie-banner, #cookie-banner, .sidebar, .comments"
  ).remove();

  const headings: string[] = [];
  $("h1, h2").each((_idx, el) => {
    const text = $(el).text().replace(/\s+/g, " ").trim();
    if (text.length >= 3 && text.length <= 220 && headings.length < 18) {
      headings.push(text);
    }
  });

  const mainContainer = $("article, main, [role='main']").first();
  const root = mainContainer.length > 0 ? mainContainer : $("body");

  const markdownBlocks: string[] = [];
  root.find("h1, h2, h3, p, li, blockquote").each((_idx, el) => {
    if (markdownBlocks.length >= 40) return;
    const tag = el.tagName?.toLowerCase() || "p";
    const text = $(el).text().replace(/\s+/g, " ").trim();
    if (text.length < 20) return;
    if (tag === "h1") markdownBlocks.push(`# ${text}`);
    else if (tag === "h2") markdownBlocks.push(`## ${text}`);
    else if (tag === "h3") markdownBlocks.push(`### ${text}`);
    else if (tag === "li") markdownBlocks.push(`- ${text}`);
    else if (tag === "blockquote") markdownBlocks.push(`> ${text}`);
    else markdownBlocks.push(text);
  });

  const rawBody =
    markdownBlocks.length > 0
      ? markdownBlocks.join("\n").replace(/^#+\s*/gm, "")
      : root.text().replace(/\s+/g, " ").trim();

  const bodyText = rawBody.replace(/\s+/g, " ").trim().slice(0, 18000);
  const wordCount = bodyText.length === 0 ? 0 : bodyText.split(/\s+/).filter(Boolean).length;
  const markdownExcerpt = markdownBlocks.slice(0, 12).join("\n\n").slice(0, 2400);

  return {
    title: rawTitle || headings[0] || extractDomain(canonicalUrl),
    metaDescription: metaDescription || bodyText.slice(0, 220),
    headings,
    bodyText,
    markdownExcerpt,
    wordCount,
    faviconUrl,
    ogImage,
    outboundLinks: Array.from(outboundSet),
    hasArticleMeta,
  };
}
