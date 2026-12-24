import fs from "node:fs";
import { applicationDefault, cert, getApps, initializeApp } from "firebase-admin/app";
import { FieldValue, Firestore, getFirestore } from "firebase-admin/firestore";
import {
  CrawlQueueRecord,
  PivaPageCategory,
  extractDomain,
  normalizeCanonicalUrl,
  sha256UrlHash,
} from "./adapters.js";

const SEED_URLS = [
  "https://en.wikipedia.org/wiki/Search_engine",
  "https://en.wikipedia.org/wiki/Web_crawler",
  "https://developer.mozilla.org/en-US/docs/Web/HTTP",
  "https://docs.typesense.org/guide/",
  "https://crawlee.dev/docs/introduction",
  "https://docs.searxng.org/",
];

/**
 * Firebase Firestore Persistence Store for Piva Search:
 * - crawl_queue: URL frontier with smart next_crawl_at scheduling & inbound_links_count
 * - domain_stats: per-domain politeness timestamps, page counts, & link authority
 * - search_analytics: aggregate query latency & hit-rate telemetry (zero PII)
 *
 * Gracefully falls back to an in-memory frontier when GOOGLE_APPLICATION_CREDENTIALS
 * is not mounted yet during local Docker bring-up.
 */
export class PivaFirestoreStore {
  private db: Firestore | null = null;
  private memoryQueue = new Map<string, CrawlQueueRecord>();
  private domainLastCrawlMs = new Map<string, number>();
  private initialized = false;

  async init(): Promise<void> {
    if (this.initialized) return;
    this.initialized = true;

    const credPath = process.env.GOOGLE_APPLICATION_CREDENTIALS;
    const databaseId = process.env.FIRESTORE_DATABASE_ID || "(default)";

    try {
      if (credPath && fs.existsSync(credPath)) {
        const serviceAccount = JSON.parse(fs.readFileSync(credPath, "utf8"));
        if (getApps().length === 0) {
          initializeApp({ credential: cert(serviceAccount) });
        }
        this.db =
          databaseId && databaseId !== "(default)"
            ? getFirestore(getApps()[0], databaseId)
            : getFirestore();
        console.log(`[FirestoreStore] Connected to Firebase Firestore (database: ${databaseId})`);
      } else if (process.env.GOOGLE_CLOUD_PROJECT) {
        if (getApps().length === 0) {
          initializeApp({ credential: applicationDefault() });
        }
        this.db =
          databaseId && databaseId !== "(default)"
            ? getFirestore(getApps()[0], databaseId)
            : getFirestore();
        console.log(`[FirestoreStore] Connected via Application Default Credentials`);
      } else {
        console.warn(
          "[FirestoreStore] GOOGLE_APPLICATION_CREDENTIALS not found; using in-memory frontier queue fallback."
        );
      }
    } catch (err) {
      console.warn(
        "[FirestoreStore] Firestore initialization failed; falling back to in-memory queue:",
        (err as Error).message
      );
      this.db = null;
    }

    await this.seedInitialFrontierIfEmpty();
  }

  isFirestoreConnected(): boolean {
    return this.db !== null;
  }

  private async seedInitialFrontierIfEmpty(): Promise<void> {
    const existing = await this.claimDueCrawlBatch(1, false);
    if (existing.length > 0) return;
    await this.enqueueUrls(SEED_URLS, {
      priority: 90,
      discoveredFrom: "piva_bootstrap_seed",
      immediate: true,
    });
  }

  /**
   * Pushes discovered URLs (including SearXNG flywheel URLs) into crawl_queue
   * and atomically increments inbound_links_count when another page links to them.
   */
  async enqueueUrls(
    rawUrls: string[],
    options: {
      priority?: number;
      discoveredFrom: string;
      immediate?: boolean;
      incrementInbound?: boolean;
    }
  ): Promise<number> {
    const nowMs = Date.now();
    const priority = options.priority ?? 70;
    const uniqueCanonical = new Map<string, string>();

    for (const raw of rawUrls) {
      const canonical = normalizeCanonicalUrl(raw);
      if (!canonical) continue;
      uniqueCanonical.set(sha256UrlHash(canonical), canonical);
    }

    if (uniqueCanonical.size === 0) return 0;

    let enqueued = 0;

    if (this.db) {
      const batch = this.db.batch();
      let ops = 0;

      for (const [urlHash, canonical] of uniqueCanonical.entries()) {
        const domain = extractDomain(canonical);
        const docRef = this.db.collection("crawl_queue").doc(urlHash);
        const existingSnap = await docRef.get();

        if (existingSnap.exists) {
          const updateData: Record<string, unknown> = {
            updated_at: FieldValue.serverTimestamp(),
          };
          if (options.incrementInbound) {
            updateData.inbound_links_count = FieldValue.increment(1);
          }
          if (options.immediate) {
            updateData.next_crawl_at = nowMs;
            updateData.priority = Math.max(priority, Number(existingSnap.get("priority") || 50));
          }
          batch.set(docRef, updateData, { merge: true });
        } else {
          batch.set(docRef, {
            url_hash: urlHash,
            url: canonical,
            domain,
            status: "pending",
            priority,
            inbound_links_count: options.incrementInbound ? 1 : 0,
            category: "web",
            next_crawl_at: nowMs,
            last_crawled_at: null,
            word_count: 0,
            discovered_from: options.discoveredFrom,
            retry_count: 0,
            created_at: FieldValue.serverTimestamp(),
            updated_at: FieldValue.serverTimestamp(),
          });
          enqueued++;
        }

        if (options.incrementInbound) {
          const domainRef = this.db.collection("domain_stats").doc(domain.replace(/[^a-z0-9.-]/g, "_"));
          batch.set(
            domainRef,
            {
              domain,
              inbound_links_total: FieldValue.increment(1),
              updated_at: FieldValue.serverTimestamp(),
            },
            { merge: true }
          );
          ops++;
        }

        ops++;
        if (ops >= 400) break;
      }

      if (ops > 0) {
        await batch.commit();
      }
      return enqueued;
    }

    // In-memory frontier fallback
    for (const [urlHash, canonical] of uniqueCanonical.entries()) {
      const existing = this.memoryQueue.get(urlHash);
      if (existing) {
        if (options.incrementInbound) {
          existing.inbound_links_count += 1;
        }
        if (options.immediate) {
          existing.next_crawl_at = nowMs;
          existing.priority = Math.max(existing.priority, priority);
        }
      } else {
        this.memoryQueue.set(urlHash, {
          url_hash: urlHash,
          url: canonical,
          domain: extractDomain(canonical),
          status: "pending",
          priority,
          inbound_links_count: options.incrementInbound ? 1 : 0,
          category: "web",
          next_crawl_at: nowMs,
          last_crawled_at: null,
          word_count: 0,
          discovered_from: options.discoveredFrom,
          retry_count: 0,
        });
        enqueued++;
      }
    }
    return enqueued;
  }

  /**
   * Fetches the next batch of URLs whose next_crawl_at <= now, enforcing per-domain politeness spacing.
   */
  async claimDueCrawlBatch(limit: number, enforcePoliteness = true): Promise<CrawlQueueRecord[]> {
    const nowMs = Date.now();
    const minDomainIntervalMs = 2_500;
    const selected: CrawlQueueRecord[] = [];
    const seenDomainsInBatch = new Set<string>();

    let candidates: CrawlQueueRecord[] = [];

    if (this.db) {
      const snap = await this.db
        .collection("crawl_queue")
        .where("next_crawl_at", "<=", nowMs)
        .orderBy("next_crawl_at", "asc")
        .limit(limit * 3)
        .get();

      candidates = snap.docs.map((d) => {
        const data = d.data();
        return {
          url_hash: String(data.url_hash || d.id),
          url: String(data.url || ""),
          domain: String(data.domain || extractDomain(String(data.url || ""))),
          status: (data.status as CrawlQueueRecord["status"]) || "pending",
          priority: Number(data.priority || 50),
          inbound_links_count: Number(data.inbound_links_count || 0),
          category: (data.category as PivaPageCategory) || "web",
          next_crawl_at: Number(data.next_crawl_at || nowMs),
          last_crawled_at: data.last_crawled_at ? Number(data.last_crawled_at) : null,
          word_count: Number(data.word_count || 0),
          discovered_from: String(data.discovered_from || "seed"),
          retry_count: Number(data.retry_count || 0),
        };
      });
    } else {
      candidates = Array.from(this.memoryQueue.values())
        .filter((item) => item.next_crawl_at <= nowMs && item.status !== "rejected_thin")
        .sort((a, b) => b.priority - a.priority || a.next_crawl_at - b.next_crawl_at);
    }

    for (const item of candidates) {
      if (selected.length >= limit) break;
      if (!item.url) continue;

      if (enforcePoliteness) {
        const lastHit = this.domainLastCrawlMs.get(item.domain) || 0;
        if (nowMs - lastHit < minDomainIntervalMs || seenDomainsInBatch.has(item.domain)) {
          continue;
        }
        seenDomainsInBatch.add(item.domain);
        this.domainLastCrawlMs.set(item.domain, nowMs);
      }

      selected.push(item);
    }

    return selected;
  }

  async markCrawlOutcome(params: {
    urlHash: string;
    url: string;
    domain: string;
    status: CrawlQueueRecord["status"];
    category: PivaPageCategory;
    wordCount: number;
    nextCrawlAtMs: number;
  }): Promise<number> {
    const nowMs = Date.now();

    if (this.db) {
      const docRef = this.db.collection("crawl_queue").doc(params.urlHash);
      const snap = await docRef.get();
      const inboundCount = Number(snap.get("inbound_links_count") || 1);

      await docRef.set(
        {
          url_hash: params.urlHash,
          url: params.url,
          domain: params.domain,
          status: params.status,
          category: params.category,
          word_count: params.wordCount,
          last_crawled_at: nowMs,
          next_crawl_at: params.nextCrawlAtMs,
          updated_at: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      await this.db
        .collection("domain_stats")
        .doc(params.domain.replace(/[^a-z0-9.-]/g, "_"))
        .set(
          {
            domain: params.domain,
            pages_indexed: params.status === "crawled" ? FieldValue.increment(1) : FieldValue.increment(0),
            last_crawled_at: nowMs,
            updated_at: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );

      return inboundCount;
    }

    const existing = this.memoryQueue.get(params.urlHash);
    const inbound = existing?.inbound_links_count ?? 1;
    this.memoryQueue.set(params.urlHash, {
      url_hash: params.urlHash,
      url: params.url,
      domain: params.domain,
      status: params.status,
      priority: existing?.priority ?? 60,
      inbound_links_count: inbound,
      category: params.category,
      next_crawl_at: params.nextCrawlAtMs,
      last_crawled_at: nowMs,
      word_count: params.wordCount,
      discovered_from: existing?.discovered_from ?? "crawler",
      retry_count: params.status === "error" ? (existing?.retry_count ?? 0) + 1 : 0,
    });
    return inbound;
  }

  async recordSearchAnalytics(entry: {
    category: string;
    latencyMs: number;
    typesenseHits: number;
    searxngHits: number;
    flywheelQueued: number;
  }): Promise<void> {
    if (!this.db) return;
    try {
      const dayKey = new Date().toISOString().slice(0, 10);
      await this.db
        .collection("search_analytics")
        .doc(dayKey)
        .set(
          {
            date: dayKey,
            total_queries: FieldValue.increment(1),
            total_latency_ms: FieldValue.increment(entry.latencyMs),
            typesense_hits_total: FieldValue.increment(entry.typesenseHits),
            searxng_hits_total: FieldValue.increment(entry.searxngHits),
            flywheel_urls_queued: FieldValue.increment(entry.flywheelQueued),
            last_category: entry.category,
            updated_at: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
    } catch {
      // Non-blocking analytics telemetry
    }
  }
}
