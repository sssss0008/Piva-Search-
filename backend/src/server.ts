import cors from "cors";
import express from "express";
import helmet from "helmet";
import {
  PivaSearchCategory,
  UnifiedSearchResult,
  extractDomain,
  normalizeCanonicalUrl,
  sha256UrlHash,
} from "./adapters.js";
import { PivaFirestoreStore } from "./firestoreStore.js";
import { createSearchIndexAdapter } from "./typesenseClient.js";

const PORT = Number(process.env.PORT || 3000);
const SEARXNG_URL = (process.env.SEARXNG_URL || "http://searxng:8080").replace(/\/$/, "");
const MIN_HIGH_CONFIDENCE_HITS = 8;
const FLYWHEEL_ENQUEUE_LIMIT = 15;

interface SearxngRawResult {
  url?: string;
  title?: string;
  content?: string;
  img_src?: string;
  thumbnail_src?: string;
  thumbnail?: string;
  score?: number;
  publishedDate?: string;
}

interface SearxngApiResponse {
  results?: SearxngRawResult[];
  number_of_results?: number;
}

function parseCategory(raw: unknown): PivaSearchCategory {
  const s = String(raw || "web").toLowerCase().trim();
  if (s === "news") return "news";
  if (s === "images" || s === "image") return "images";
  return "web";
}

function mapSearxngCategory(category: PivaSearchCategory): string {
  if (category === "news") return "news";
  if (category === "images") return "images";
  return "general";
}

async function querySearxng(
  query: string,
  page: number,
  category: PivaSearchCategory
): Promise<UnifiedSearchResult[]> {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 5500);

  try {
    const searxCat = mapSearxngCategory(category);
    const endpoint =
      `${SEARXNG_URL}/search?q=${encodeURIComponent(query)}` +
      `&format=json&categories=${encodeURIComponent(searxCat)}&pageno=${Math.max(1, page)}`;

    const res = await fetch(endpoint, {
      method: "GET",
      headers: {
        Accept: "application/json",
        "User-Agent": "PivaSearchApi/1.0 (+https://piva.search)",
      },
      signal: controller.signal,
    });

    if (!res.ok) return [];
    const payload = (await res.json()) as SearxngApiResponse;
    const rawItems = Array.isArray(payload.results) ? payload.results : [];

    const mapped: UnifiedSearchResult[] = [];
    for (let i = 0; i < rawItems.length; i++) {
      const item = rawItems[i];
      const canonical = item.url ? normalizeCanonicalUrl(item.url) : null;
      if (!canonical) continue;

      const domain = extractDomain(canonical);
      const baseScore = typeof item.score === "number" ? Math.min(25, item.score * 4) : 12;
      const unifiedScore = Math.max(
        35,
        Math.min(92, Number((68 + baseScore - i * 1.15).toFixed(2)))
      );

      const publishedTs = item.publishedDate
        ? Math.floor(Date.parse(item.publishedDate) / 1000) || Math.floor(Date.now() / 1000)
        : Math.floor(Date.now() / 1000);

      mapped.push({
        id: sha256UrlHash(canonical),
        url: canonical,
        domain,
        title: (item.title || domain).replace(/\s+/g, " ").trim(),
        snippet: (item.content || "").replace(/\s+/g, " ").trim().slice(0, 320),
        favicon_url: `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=64`,
        thumbnail_url: item.img_src || item.thumbnail_src || item.thumbnail || "",
        category,
        source: "Live Web",
        relevance_score: unifiedScore,
        inbound_links_count: 1,
        crawled_at: publishedTs,
      });
    }

    return mapped;
  } catch {
    return [];
  } finally {
    clearTimeout(timeout);
  }
}

async function querySearxngAutocomplete(prefix: string): Promise<string[]> {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 2500);
  try {
    const res = await fetch(
      `${SEARXNG_URL}/autocompleter?q=${encodeURIComponent(prefix)}`,
      { signal: controller.signal }
    );
    if (!res.ok) return [];
    const data = (await res.json()) as unknown;
    // OpenSearch format: [query, [suggestion1, suggestion2, ...]]
    if (Array.isArray(data) && Array.isArray(data[1])) {
      return data[1].map((x) => String(x)).filter(Boolean).slice(0, 8);
    }
    if (Array.isArray(data)) {
      return data.map((x) => String(x)).filter(Boolean).slice(0, 8);
    }
    return [];
  } catch {
    return [];
  } finally {
    clearTimeout(timeout);
  }
}

async function checkSearxngHealth(): Promise<boolean> {
  try {
    const res = await fetch(`${SEARXNG_URL}/healthz`, { signal: AbortSignal.timeout(2500) });
    return res.ok;
  } catch {
    return false;
  }
}

function mergeAndDeduplicateResults(
  localHits: UnifiedSearchResult[],
  liveHits: UnifiedSearchResult[]
): { merged: UnifiedSearchResult[]; unindexedLiveUrls: string[] } {
  const indexedUrls = new Set<string>();
  const dedupedMap = new Map<string, UnifiedSearchResult>();

  for (const hit of localHits) {
    const canonical = normalizeCanonicalUrl(hit.url) || hit.url;
    indexedUrls.add(canonical);
    if (!dedupedMap.has(canonical)) {
      dedupedMap.set(canonical, { ...hit, url: canonical });
    }
  }

  const unindexedLiveUrls: string[] = [];

  for (const hit of liveHits) {
    const canonical = normalizeCanonicalUrl(hit.url) || hit.url;
    if (!indexedUrls.has(canonical)) {
      unindexedLiveUrls.push(canonical);
    }
    const existing = dedupedMap.get(canonical);
    if (!existing) {
      dedupedMap.set(canonical, { ...hit, url: canonical });
    } else if (!existing.thumbnail_url && hit.thumbnail_url) {
      dedupedMap.set(canonical, { ...existing, thumbnail_url: hit.thumbnail_url });
    }
  }

  const merged = Array.from(dedupedMap.values()).sort(
    (a, b) => b.relevance_score - a.relevance_score || b.inbound_links_count - a.inbound_links_count
  );

  return { merged, unindexedLiveUrls };
}

async function bootstrap(): Promise<void> {
  const store = new PivaFirestoreStore();
  await store.init();

  const indexAdapter = createSearchIndexAdapter();
  await indexAdapter.ensureReady().catch((err) => {
    console.warn(`[PivaAPI] Initial index ensureReady deferred: ${(err as Error).message}`);
  });

  const allowedOrigins = (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((o) => o.trim())
    .filter(Boolean);

  const app = express();
  app.disable("x-powered-by");
  app.use(helmet({ contentSecurityPolicy: false }));
  app.use(
    cors({
      origin: allowedOrigins.length > 0 ? allowedOrigins : false,
      methods: ["GET", "POST"],
    })
  );
  app.use(express.json({ limit: "256kb" }));

  // Minimal health check — never disclose internal database/adapter topology publicly
  app.get("/health", async (_req, res) => {
    const [indexOk, searxOk] = await Promise.all([
      indexAdapter.healthCheck(),
      checkSearxngHealth(),
    ]);
    res.status(indexOk || searxOk ? 200 : 503).json({
      status: indexOk && searxOk ? "ok" : "degraded",
      timestamp: new Date().toISOString(),
    });
  });

  /**
   * GET /api/search?q=<query>&page=<n>&category=<web|news|images>
   * 1. Queries local Typesense (`piva_pages`) first (`source: "Piva Index"`).
   * 2. Queries local SearXNG in fallback/augmentation mode whenever Typesense has < 8 high-confidence hits (`source: "Live Web"`).
   * 3. Deduplicates by normalized URL and ranks via unified relevance score.
   * 4. Self-Growing Index Flywheel: asynchronously enqueues top 15 unindexed SearXNG URLs into Firestore `crawl_queue`.
   */
  app.get("/api/search", async (req, res) => {
    const startedMs = Date.now();
    const query = String(req.query.q || "").trim();
    const page = Math.max(1, Number(req.query.page || 1) || 1);
    const perPage = Math.min(30, Math.max(5, Number(req.query.per_page || 20) || 20));
    const category = parseCategory(req.query.category);

    if (!query) {
      res.status(400).json({
        query: "",
        latency_ms: Date.now() - startedMs,
        total_results: 0,
        results: [],
        error: "Query parameter 'q' is required.",
      });
      return;
    }

    let localResult = { hits: [] as UnifiedSearchResult[], found: 0, highConfidenceCount: 0 };
    try {
      localResult = await indexAdapter.search({ query, page, perPage, category });
    } catch (err) {
      console.warn(`[PivaAPI] Index search fallback triggered: ${(err as Error).message}`);
    }

    let liveHits: UnifiedSearchResult[] = [];
    const needsLiveFallback =
      category === "images" || localResult.highConfidenceCount < MIN_HIGH_CONFIDENCE_HITS;

    if (needsLiveFallback) {
      liveHits = await querySearxng(query, page, category);
    }

    const { merged, unindexedLiveUrls } = mergeAndDeduplicateResults(localResult.hits, liveHits);
    const flywheelTargets = unindexedLiveUrls.slice(0, FLYWHEEL_ENQUEUE_LIMIT);

    // Self-Growing Index Flywheel (non-blocking async enqueue into Firestore crawl_queue)
    if (flywheelTargets.length > 0) {
      void store
        .enqueueUrls(flywheelTargets, {
          priority: 85,
          discoveredFrom: "searxng_flywheel",
          immediate: true,
          incrementInbound: false,
        })
        .catch((err) => {
          console.warn("[Flywheel] Enqueue warning:", (err as Error).message);
        });
    }

    const latencyMs = Math.max(1, Date.now() - startedMs);

    void store.recordSearchAnalytics({
      category,
      latencyMs,
      typesenseHits: localResult.hits.length,
      searxngHits: liveHits.length,
      flywheelQueued: flywheelTargets.length,
    });

    res.json({
      query,
      page,
      category,
      latency_ms: latencyMs,
      total_results: Math.max(localResult.found, merged.length),
      piva_index_hits: localResult.hits.length,
      live_web_hits: liveHits.length,
      flywheel_queued: flywheelTargets.length,
      results: merged.slice(0, perPage),
    });
  });

  /**
   * GET /api/suggest?q=<prefix>
   * Instant autocomplete combining Typesense prefix matches + SearXNG autocompleter.
   */
  app.get("/api/suggest", async (req, res) => {
    const startedMs = Date.now();
    const prefix = String(req.query.q || "").trim();
    if (!prefix) {
      res.json({ query: "", suggestions: [], latency_ms: 1 });
      return;
    }

    const [localSuggestions, liveSuggestions] = await Promise.all([
      indexAdapter.suggest(prefix, 6),
      querySearxngAutocomplete(prefix),
    ]);

    const seen = new Set<string>();
    const combined: string[] = [];
    for (const s of [...localSuggestions, ...liveSuggestions]) {
      const clean = s.trim();
      const key = clean.toLowerCase();
      if (clean && !seen.has(key)) {
        seen.add(key);
        combined.push(clean);
      }
      if (combined.length >= 10) break;
    }

    res.json({
      query: prefix,
      suggestions: combined,
      latency_ms: Math.max(1, Date.now() - startedMs),
    });
  });

  /**
   * POST /api/crawl { "url": "https://example.org" }
   * Protected with admin key (when PIVA_ADMIN_API_KEY is configured) and SSRF host validation.
   */
  app.post("/api/crawl", async (req, res) => {
    const adminKey = process.env.PIVA_ADMIN_API_KEY;
    if (adminKey) {
      const provided = String(req.header("x-piva-admin-key") || "");
      if (!provided || provided !== adminKey) {
        res.status(401).json({ error: "Unauthorized" });
        return;
      }
    }

    const rawUrl = String(req.body?.url || "").trim();
    const canonical = normalizeCanonicalUrl(rawUrl);
    if (!canonical) {
      res.status(400).json({ error: "Provide a valid public http(s) URL in JSON body { \"url\": \"...\" }" });
      return;
    }

    // SSRF guard: block private, loopback, link-local, metadata, and internal hostnames
    try {
      const parsed = new URL(canonical);
      const host = parsed.hostname.toLowerCase();
      const isPrivateOrInternal =
        host === "localhost" ||
        host === "0.0.0.0" ||
        host === "::1" ||
        host.endsWith(".local") ||
        host.endsWith(".internal") ||
        host.endsWith(".localhost") ||
        /^127\./.test(host) ||
        /^10\./.test(host) ||
        /^192\.168\./.test(host) ||
        /^169\.254\./.test(host) ||
        /^172\.(1[6-9]|2\d|3[0-1])\./.test(host);
      if (isPrivateOrInternal) {
        res.status(403).json({ error: "Private or internal network addresses are not permitted." });
        return;
      }
    } catch {
      res.status(400).json({ error: "Invalid URL format." });
      return;
    }

    const queued = await store.enqueueUrls([canonical], {
      priority: 95,
      discoveredFrom: "manual_api_submission",
      immediate: true,
      incrementInbound: false,
    });

    res.status(202).json({
      accepted: true,
      url: canonical,
      url_hash: sha256UrlHash(canonical),
      newly_enqueued: queued > 0,
    });
  });

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`[PivaAPI] Listening on http://0.0.0.0:${PORT} (index=${indexAdapter.name}, searxng=${SEARXNG_URL})`);
  });
}

bootstrap().catch((err) => {
  console.error("[PivaAPI] Fatal startup error:", err);
  process.exit(1);
});
