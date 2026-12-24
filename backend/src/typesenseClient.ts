import Typesense from "typesense";
import type { CollectionCreateSchema } from "typesense/lib/Typesense/Collections.js";
import {
  PivaIndexedPage,
  SearchIndexAdapter,
  SearchIndexResult,
  SearchQueryOptions,
  UnifiedSearchResult,
  extractDomain,
  sha256UrlHash,
} from "./adapters.js";

export const PIVA_PAGES_COLLECTION = "piva_pages";

export const PIVA_PAGES_SCHEMA: CollectionCreateSchema = {
  name: PIVA_PAGES_COLLECTION,
  fields: [
    { name: "url", type: "string", index: true },
    { name: "domain", type: "string", facet: true },
    { name: "title", type: "string" },
    { name: "headings", type: "string[]" },
    { name: "meta_description", type: "string" },
    { name: "body_text", type: "string" },
    { name: "markdown_excerpt", type: "string", optional: true },
    { name: "favicon_url", type: "string", index: false, optional: true },
    { name: "og_image", type: "string", index: false, optional: true },
    { name: "category", type: "string", facet: true },
    { name: "word_count", type: "int32" },
    { name: "is_https", type: "bool", facet: true },
    { name: "inbound_links_count", type: "int32" },
    { name: "crawled_at", type: "int64" },
  ],
  default_sorting_field: "inbound_links_count",
};

/**
 * Primary Search Index & Ranking Engine backed by Typesense 29.1
 * (https://github.com/typesense/typesense).
 * Weighted fields: title (5), headings (3), meta_description (2), body_text (1).
 * Composite ranking: _text_match:desc,inbound_links_count:desc,crawled_at:desc.
 */
export class TypesenseSearchAdapter implements SearchIndexAdapter {
  readonly name = "typesense" as const;
  private readonly client: InstanceType<typeof Typesense.Client>;

  constructor() {
    this.client = new Typesense.Client({
      nodes: [
        {
          host: process.env.TYPESENSE_HOST || "localhost",
          port: Number(process.env.TYPESENSE_PORT || 8108),
          protocol: process.env.TYPESENSE_PROTOCOL || "http",
        },
      ],
      apiKey: process.env.TYPESENSE_API_KEY || "piva-local-dev-key-change-me",
      connectionTimeoutSeconds: 4,
    });
  }

  async ensureReady(): Promise<void> {
    try {
      await this.client.collections(PIVA_PAGES_COLLECTION).retrieve();
    } catch {
      await this.client.collections().create(PIVA_PAGES_SCHEMA);
      console.log(`[Typesense] Created collection '${PIVA_PAGES_COLLECTION}'`);
    }
  }

  async healthCheck(): Promise<boolean> {
    try {
      const health = await this.client.health.retrieve();
      return Boolean(health.ok);
    } catch {
      return false;
    }
  }

  async upsertPage(page: PivaIndexedPage): Promise<void> {
    await this.client.collections(PIVA_PAGES_COLLECTION).documents().upsert({
      id: page.id,
      url: page.url,
      domain: page.domain,
      title: page.title,
      headings: page.headings,
      meta_description: page.meta_description,
      body_text: page.body_text,
      markdown_excerpt: page.markdown_excerpt,
      favicon_url: page.favicon_url,
      og_image: page.og_image,
      category: page.category,
      word_count: page.word_count,
      is_https: page.is_https,
      inbound_links_count: page.inbound_links_count,
      crawled_at: page.crawled_at,
    });
  }

  async search(options: SearchQueryOptions): Promise<SearchIndexResult> {
    const filterBy =
      options.category === "news"
        ? "category:=news"
        : options.category === "images"
          ? "og_image:!=``"
          : undefined;

    const searchParams: Record<string, unknown> = {
      q: options.query,
      query_by: "title,headings,meta_description,body_text",
      query_by_weights: "5,3,2,1",
      sort_by: "_text_match:desc,inbound_links_count:desc,crawled_at:desc",
      page: Math.max(1, options.page),
      per_page: Math.min(30, Math.max(1, options.perPage)),
      num_typos: 2,
      typo_tokens_threshold: 2,
      highlight_full_fields: "title,meta_description",
      highlight_start_tag: "",
      highlight_end_tag: "",
      snippet_threshold: 45,
    };

    if (filterBy) {
      searchParams.filter_by = filterBy;
    }

    const response = await this.client
      .collections(PIVA_PAGES_COLLECTION)
      .documents()
      .search(searchParams as never);

    const hits: UnifiedSearchResult[] = (response.hits || []).map((hit, idx) => {
      const doc = hit.document as Record<string, unknown>;
      const url = String(doc.url || "");
      const domain = String(doc.domain || extractDomain(url));
      const inbound = Number(doc.inbound_links_count || 0);
      const crawledAt = Number(doc.crawled_at || Math.floor(Date.now() / 1000));
      const textMatch = Number(hit.text_match || 0);
      const normalizedScore = Math.min(
        100,
        Number((70 + Math.min(20, Math.log10(Math.max(10, textMatch))) + Math.min(10, inbound * 0.5) - idx * 0.6).toFixed(2))
      );

      const highlightedSnippet =
        hit.highlights?.find((h) => h.field === "meta_description")?.snippet ||
        hit.highlights?.find((h) => h.field === "body_text")?.snippet ||
        String(doc.meta_description || String(doc.body_text || "").slice(0, 220));

      return {
        id: String(doc.id || sha256UrlHash(url)),
        url,
        domain,
        title: String(doc.title || domain),
        snippet: highlightedSnippet.slice(0, 320),
        favicon_url: String(doc.favicon_url || `https://${domain}/favicon.ico`),
        thumbnail_url: String(doc.og_image || ""),
        category: options.category === "images" ? "images" : (doc.category === "news" ? "news" : "web"),
        source: "Piva Index",
        relevance_score: normalizedScore,
        inbound_links_count: inbound,
        crawled_at: crawledAt,
      };
    });

    const highConfidenceCount = hits.filter((h) => h.relevance_score >= 72).length;
    return {
      hits,
      found: Number(response.found || hits.length),
      highConfidenceCount,
    };
  }

  async suggest(prefix: string, limit = 6): Promise<string[]> {
    if (!prefix.trim()) return [];
    try {
      const res = await this.client
        .collections(PIVA_PAGES_COLLECTION)
        .documents()
        .search({
          q: prefix,
          query_by: "title,headings",
          prefix: true,
          per_page: limit,
          include_fields: "title",
        } as never);

      const seen = new Set<string>();
      const out: string[] = [];
      for (const hit of res.hits || []) {
        const title = String((hit.document as Record<string, unknown>).title || "").trim();
        if (title && !seen.has(title.toLowerCase())) {
          seen.add(title.toLowerCase());
          out.push(title);
        }
      }
      return out;
    } catch {
      return [];
    }
  }
}

/**
 * Optional Pluggable Adapter for Meilisearch (https://github.com/meilisearch/meilisearch)
 * Enabled via SEARCH_INDEX_ADAPTER=meilisearch
 */
export class MeilisearchIndexAdapter implements SearchIndexAdapter {
  readonly name = "meilisearch" as const;
  private readonly baseUrl = (process.env.MEILISEARCH_URL || "http://meilisearch:7700").replace(/\/$/, "");
  private readonly apiKey = process.env.MEILISEARCH_API_KEY || "";

  private headers(): Record<string, string> {
    const h: Record<string, string> = { "Content-Type": "application/json" };
    if (this.apiKey) h.Authorization = `Bearer ${this.apiKey}`;
    return h;
  }

  async ensureReady(): Promise<void> {
    await fetch(`${this.baseUrl}/indexes`, {
      method: "POST",
      headers: this.headers(),
      body: JSON.stringify({ uid: PIVA_PAGES_COLLECTION, primaryKey: "id" }),
    }).catch(() => undefined);
  }

  async healthCheck(): Promise<boolean> {
    try {
      const res = await fetch(`${this.baseUrl}/health`);
      return res.ok;
    } catch {
      return false;
    }
  }

  async upsertPage(page: PivaIndexedPage): Promise<void> {
    await fetch(`${this.baseUrl}/indexes/${PIVA_PAGES_COLLECTION}/documents`, {
      method: "POST",
      headers: this.headers(),
      body: JSON.stringify([page]),
    });
  }

  async search(options: SearchQueryOptions): Promise<SearchIndexResult> {
    const res = await fetch(`${this.baseUrl}/indexes/${PIVA_PAGES_COLLECTION}/search`, {
      method: "POST",
      headers: this.headers(),
      body: JSON.stringify({
        q: options.query,
        limit: options.perPage,
        offset: (Math.max(1, options.page) - 1) * options.perPage,
      }),
    });
    if (!res.ok) return { hits: [], found: 0, highConfidenceCount: 0 };
    const data = (await res.json()) as { hits?: Array<Record<string, unknown>>; estimatedTotalHits?: number };
    const hits: UnifiedSearchResult[] = (data.hits || []).map((doc, idx) => {
      const url = String(doc.url || "");
      const domain = String(doc.domain || extractDomain(url));
      return {
        id: String(doc.id || sha256UrlHash(url)),
        url,
        domain,
        title: String(doc.title || domain),
        snippet: String(doc.meta_description || "").slice(0, 320),
        favicon_url: String(doc.favicon_url || `https://${domain}/favicon.ico`),
        thumbnail_url: String(doc.og_image || ""),
        category: options.category,
        source: "Piva Index",
        relevance_score: Math.max(55, 88 - idx * 2),
        inbound_links_count: Number(doc.inbound_links_count || 0),
        crawled_at: Number(doc.crawled_at || Math.floor(Date.now() / 1000)),
      };
    });
    return { hits, found: data.estimatedTotalHits || hits.length, highConfidenceCount: hits.length };
  }

  async suggest(prefix: string, limit = 6): Promise<string[]> {
    const res = await this.search({ query: prefix, page: 1, perPage: limit, category: "web" });
    return res.hits.map((h) => h.title);
  }
}

/**
 * Optional Pluggable Adapter for YaCy P2P Search Server (https://github.com/yacy/yacy_search_server)
 * Enabled via SEARCH_INDEX_ADAPTER=yacy
 */
export class YaCyIndexAdapter implements SearchIndexAdapter {
  readonly name = "yacy" as const;
  private readonly baseUrl = (process.env.YACY_URL || "http://yacy:8090").replace(/\/$/, "");

  async ensureReady(): Promise<void> {
    // YaCy manages its decentralized Solr index automatically
  }

  async healthCheck(): Promise<boolean> {
    try {
      const res = await fetch(`${this.baseUrl}/Status.html`);
      return res.ok;
    } catch {
      return false;
    }
  }

  async upsertPage(_page: PivaIndexedPage): Promise<void> {
    // YaCy indexes via its own P2P crawler API
  }

  async search(options: SearchQueryOptions): Promise<SearchIndexResult> {
    const url = `${this.baseUrl}/yacysearch.json?query=${encodeURIComponent(options.query)}&maximumRecords=${options.perPage}&startRecord=${(options.page - 1) * options.perPage}`;
    const res = await fetch(url);
    if (!res.ok) return { hits: [], found: 0, highConfidenceCount: 0 };
    const json = (await res.json()) as {
      channels?: Array<{ items?: Array<Record<string, unknown>>; totalResults?: string }>;
    };
    const items = json.channels?.[0]?.items || [];
    const hits: UnifiedSearchResult[] = items.map((item, idx) => {
      const link = String(item.link || "");
      const domain = extractDomain(link);
      return {
        id: sha256UrlHash(link),
        url: link,
        domain,
        title: String(item.title || domain),
        snippet: String(item.description || "").slice(0, 320),
        favicon_url: `https://${domain}/favicon.ico`,
        thumbnail_url: "",
        category: options.category,
        source: "Piva Index",
        relevance_score: Math.max(50, 82 - idx * 2),
        inbound_links_count: 1,
        crawled_at: Math.floor(Date.now() / 1000),
      };
    });
    return {
      hits,
      found: Number(json.channels?.[0]?.totalResults || hits.length),
      highConfidenceCount: hits.length,
    };
  }

  async suggest(prefix: string, limit = 6): Promise<string[]> {
    const res = await this.search({ query: prefix, page: 1, perPage: limit, category: "web" });
    return res.hits.map((h) => h.title);
  }
}

export function createSearchIndexAdapter(): SearchIndexAdapter {
  const mode = (process.env.SEARCH_INDEX_ADAPTER || "typesense").toLowerCase();
  if (mode === "meilisearch") return new MeilisearchIndexAdapter();
  if (mode === "yacy") return new YaCyIndexAdapter();
  return new TypesenseSearchAdapter();
}
