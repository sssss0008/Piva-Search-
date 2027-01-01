import { CheerioCrawler, Configuration, RequestList, log } from "crawlee";
import {
  CrawlQueueRecord,
  CrawlerAdapter,
  PivaIndexedPage,
  SearchIndexAdapter,
  classifyCategoryAndRecrawlMs,
  extractCleanDocumentContent,
  extractDomain,
  normalizeCanonicalUrl,
  sha256UrlHash,
} from "./adapters.js";
import { PivaFirestoreStore } from "./firestoreStore.js";
import { createSearchIndexAdapter } from "./typesenseClient.js";
import { isPublicUrl } from "./urlGuard.js";

const THIN_CONTENT_WORD_THRESHOLD = 60;
const SPA_EMPTY_WORD_THRESHOLD = 25;

/**
 * 24/7 Continuous Polite Web Crawler powered by Apify Crawlee (https://github.com/apify/crawlee)
 * with CheerioCrawler high-speed HTTP parsing, optional PlaywrightCrawler fallback for JS SPAs,
 * Crawl4AI-style clean text/Markdown extraction, link-graph authority tracking, and dynamic
 * re-crawl scheduling (6h news, 48h blogs, 7d evergreen).
 */
export class PivaCrawleeAdapter implements CrawlerAdapter {
  readonly name = "crawlee" as const;

  constructor(
    private readonly store: PivaFirestoreStore,
    private readonly indexAdapter: SearchIndexAdapter
  ) {}

  async crawlBatch(records: CrawlQueueRecord[]): Promise<number> {
    if (records.length === 0) return 0;

    let indexedCount = 0;
    const spaFallbackUrls: string[] = [];

    const requestList = await RequestList.open(
      null,
      records.map((rec) => ({
        url: rec.url,
        userData: {
          urlHash: rec.url_hash,
          inboundLinksCount: rec.inbound_links_count,
        },
      }))
    );

    const maxConcurrency = Number(process.env.CRAWL_MAX_CONCURRENCY || 5);

    const crawler = new CheerioCrawler(
      {
        requestList,
        maxConcurrency,
        maxRequestsPerMinute: 90,
        requestHandlerTimeoutSecs: 20,
        maxRequestRetries: 1,
        respectRobotsTxtFile: true,
        additionalMimeTypes: ["application/xhtml+xml"],
        preNavigationHooks: [
          async ({ request }) => {
            if (!(await isPublicUrl(request.url))) {
              request.noRetry = true;
              throw new Error(`Blocked non-public address: ${request.url}`);
            }
            request.headers = {
              ...(request.headers || {}),
              "User-Agent": "PivaBot/2.0 (+https://piva.search/bot; Polite Open-Source Crawler)",
              "Accept-Language": "en-US,en;q=0.9",
              DNT: "1",
              "Sec-GPC": "1",
            };
          },
        ],
        requestHandler: async ({ request, $, response }) => {
          const finalUrlRaw = response?.url || request.loadedUrl || request.url;
          // A redirect can land on an internal address; never index what it returned.
          if (!(await isPublicUrl(finalUrlRaw))) return;
          const canonicalHref = $("link[rel='canonical']").attr("href");
          const canonicalUrl =
            (canonicalHref ? normalizeCanonicalUrl(canonicalHref, finalUrlRaw) : null) ||
            normalizeCanonicalUrl(finalUrlRaw);

          if (!canonicalUrl) return;

          const robotsMeta = ($("meta[name='robots']").attr("content") || "").toLowerCase();
          if (robotsMeta.includes("noindex")) {
            await this.store.markCrawlOutcome({
              urlHash: sha256UrlHash(canonicalUrl),
              url: canonicalUrl,
              domain: extractDomain(canonicalUrl),
              status: "rejected_thin",
              category: "web",
              wordCount: 0,
              nextCrawlAtMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
            });
            return;
          }

          const extracted = extractCleanDocumentContent($, canonicalUrl);
          const urlHash = sha256UrlHash(canonicalUrl);
          const domain = extractDomain(canonicalUrl);

          // Detect JS-rendered SPAs with nearly empty HTML shell for optional Playwright fallback
          if (
            extracted.wordCount < SPA_EMPTY_WORD_THRESHOLD &&
            process.env.ENABLE_PLAYWRIGHT_FALLBACK === "true"
          ) {
            spaFallbackUrls.push(canonicalUrl);
            return;
          }

          // Reject thin/spam pages (< 60 words)
          if (extracted.wordCount < THIN_CONTENT_WORD_THRESHOLD) {
            await this.store.markCrawlOutcome({
              urlHash,
              url: canonicalUrl,
              domain,
              status: "rejected_thin",
              category: "web",
              wordCount: extracted.wordCount,
              nextCrawlAtMs: Date.now() + 14 * 24 * 60 * 60 * 1000,
            });
            return;
          }

          const { category, recrawlIntervalMs } = classifyCategoryAndRecrawlMs(
            canonicalUrl,
            extracted.title,
            extracted.hasArticleMeta
          );

          // Update link graph authority in Firestore & enqueue discovered outbound links
          if (!robotsMeta.includes("nofollow") && extracted.outboundLinks.length > 0) {
            await this.store.enqueueUrls(extracted.outboundLinks.slice(0, 20), {
              priority: 55,
              discoveredFrom: domain,
              immediate: false,
              incrementInbound: true,
            });
          }

          const inboundLinksCount = await this.store.markCrawlOutcome({
            urlHash,
            url: canonicalUrl,
            domain,
            status: "crawled",
            category,
            wordCount: extracted.wordCount,
            nextCrawlAtMs: Date.now() + recrawlIntervalMs,
          });

          const pageDoc: PivaIndexedPage = {
            id: urlHash,
            url: canonicalUrl,
            domain,
            title: extracted.title,
            meta_description: extracted.metaDescription,
            headings: extracted.headings,
            body_text: extracted.bodyText,
            markdown_excerpt: extracted.markdownExcerpt,
            favicon_url: extracted.faviconUrl,
            og_image: extracted.ogImage,
            category,
            word_count: extracted.wordCount,
            is_https: canonicalUrl.startsWith("https://"),
            inbound_links_count: inboundLinksCount,
            outbound_links: extracted.outboundLinks,
            crawled_at: Math.floor(Date.now() / 1000),
          };

          await this.indexAdapter.upsertPage(pageDoc);
          indexedCount++;
          console.log(
            `[PivaCrawler] Indexed (${category}, ${extracted.wordCount}w, inbound=${inboundLinksCount}): ${canonicalUrl}`
          );
        },
        failedRequestHandler: async ({ request }) => {
          const normalized = normalizeCanonicalUrl(request.url);
          if (!normalized) return;
          await this.store.markCrawlOutcome({
            urlHash: sha256UrlHash(normalized),
            url: normalized,
            domain: extractDomain(normalized),
            status: "error",
            category: "web",
            wordCount: 0,
            nextCrawlAtMs: Date.now() + 12 * 60 * 60 * 1000,
          });
        },
        configuration: new Configuration({ persistStorage: false }),
      }
    );

    await crawler.run();

    // Optional PlaywrightCrawler SPA fallback (loaded dynamically only when ENABLE_PLAYWRIGHT_FALLBACK=true)
    if (spaFallbackUrls.length > 0 && process.env.ENABLE_PLAYWRIGHT_FALLBACK === "true") {
      indexedCount += await this.runPlaywrightSpaFallback(spaFallbackUrls);
    }

    return indexedCount;
  }

  private async runPlaywrightSpaFallback(urls: string[]): Promise<number> {
    try {
      const crawleeModule = await import("crawlee");
      const cheerioModule = await import("cheerio");
      const PlaywrightCrawler = crawleeModule.PlaywrightCrawler;
      if (!PlaywrightCrawler) return 0;

      let count = 0;
      const pwCrawler = new PlaywrightCrawler(
        {
          maxConcurrency: 2,
          requestHandlerTimeoutSecs: 25,
          respectRobotsTxtFile: true,
          requestHandler: async ({ page, request }) => {
            await page.waitForLoadState("networkidle", { timeout: 10000 }).catch(() => undefined);
            const html = await page.content();
            const canonicalUrl = normalizeCanonicalUrl(page.url() || request.url);
            if (!canonicalUrl) return;
            const $ = cheerioModule.load(html);
            const extracted = extractCleanDocumentContent($, canonicalUrl);
            if (extracted.wordCount < THIN_CONTENT_WORD_THRESHOLD) return;

            const domain = extractDomain(canonicalUrl);
            const urlHash = sha256UrlHash(canonicalUrl);
            const { category, recrawlIntervalMs } = classifyCategoryAndRecrawlMs(
              canonicalUrl,
              extracted.title,
              extracted.hasArticleMeta
            );
            const inboundLinksCount = await this.store.markCrawlOutcome({
              urlHash,
              url: canonicalUrl,
              domain,
              status: "crawled",
              category,
              wordCount: extracted.wordCount,
              nextCrawlAtMs: Date.now() + recrawlIntervalMs,
            });
            await this.indexAdapter.upsertPage({
              id: urlHash,
              url: canonicalUrl,
              domain,
              title: extracted.title,
              meta_description: extracted.metaDescription,
              headings: extracted.headings,
              body_text: extracted.bodyText,
              markdown_excerpt: extracted.markdownExcerpt,
              favicon_url: extracted.faviconUrl,
              og_image: extracted.ogImage,
              category,
              word_count: extracted.wordCount,
              is_https: canonicalUrl.startsWith("https://"),
              inbound_links_count: inboundLinksCount,
              outbound_links: extracted.outboundLinks,
              crawled_at: Math.floor(Date.now() / 1000),
            });
            count++;
          },
          configuration: new Configuration({ persistStorage: false }),
        }
      );
      await pwCrawler.run(urls);
      return count;
    } catch (err) {
      console.warn("[PivaCrawler] Playwright SPA fallback unavailable:", (err as Error).message);
      return 0;
    }
  }
}

/**
 * Optional Pluggable Adapter for Scrapy (https://github.com/scrapy/scrapy)
 * Dispatches crawl batches to an external Scrapyd daemon when CRAWLER_ADAPTER=scrapy.
 */
export class ScrapyBridgeAdapter implements CrawlerAdapter {
  readonly name = "scrapy" as const;
  private readonly scrapydUrl = (process.env.SCRAPYD_URL || "http://scrapyd:6800").replace(/\/$/, "");

  async crawlBatch(records: CrawlQueueRecord[]): Promise<number> {
    let scheduled = 0;
    for (const rec of records) {
      try {
        const body = new URLSearchParams({
          project: "piva_spider",
          spider: "generic_web",
          start_url: rec.url,
        });
        const res = await fetch(`${this.scrapydUrl}/schedule.json`, {
          method: "POST",
          body,
        });
        if (res.ok) scheduled++;
      } catch {
        // Ignore individual Scrapyd dispatch failures
      }
    }
    return scheduled;
  }
}

async function runContinuousCrawlerDaemon(): Promise<void> {
  log.setLevel(log.LEVELS.WARNING);

  const store = new PivaFirestoreStore();
  await store.init();

  const indexAdapter = createSearchIndexAdapter();
  await indexAdapter.ensureReady();

  const crawlerAdapter: CrawlerAdapter =
    (process.env.CRAWLER_ADAPTER || "crawlee").toLowerCase() === "scrapy"
      ? new ScrapyBridgeAdapter()
      : new PivaCrawleeAdapter(store, indexAdapter);

  const batchSize = Number(process.env.CRAWL_BATCH_SIZE || 25);
  const pollIntervalMs = Number(process.env.CRAWL_POLL_INTERVAL_MS || 15000);

  console.log(
    `[PivaCrawler] 24/7 daemon started (adapter=${crawlerAdapter.name}, index=${indexAdapter.name}, batchSize=${batchSize})`
  );

  // Continuous self-healing loop
  while (true) {
    try {
      const dueRecords = await store.claimDueCrawlBatch(batchSize, true);
      if (dueRecords.length > 0) {
        const indexed = await crawlerAdapter.crawlBatch(dueRecords);
        console.log(
          `[PivaCrawler] Cycle complete: processed=${dueRecords.length}, indexed=${indexed}`
        );
      }
    } catch (err) {
      console.error("[PivaCrawler] Self-healing loop caught error:", (err as Error).message);
    }

    await new Promise((resolve) => setTimeout(resolve, pollIntervalMs));
  }
}

// Start worker automatically when executed directly
const isDirectExecution =
  typeof process !== "undefined" &&
  process.argv[1] &&
  (process.argv[1].endsWith("crawler.js") || process.argv[1].endsWith("crawler.ts"));

if (isDirectExecution) {
  runContinuousCrawlerDaemon().catch((err) => {
    console.error("[PivaCrawler] Fatal startup error:", err);
    process.exit(1);
  });
}
