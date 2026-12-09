export type SourceType = "web" | "encyclopedia" | "news" | "social" | "map";
export type PlatformType =
  | "website"
  | "wikipedia"
  | "britannica"
  | "youtube"
  | "facebook"
  | "x"
  | "linkedin"
  | "maps";

export type CrawlStatus = "pending" | "crawled" | "blocked" | "error";
export type SortMode = "ranked" | "trusted" | "newest";
export type TimeRangeFilter = "any" | "24h" | "week" | "month";

export interface PlaceMeta {
  address: string;
  rating: number;
  category: string;
  hours: string;
  lat: number;
  lng: number;
  placeLink?: string;
}

export interface PreviewMeta {
  siteName: string;
  faviconUrl: string;
  imageUrl: string;
  liveExcerpt: string;
}

export interface DocumentScores {
  relevance: number;
  authority: number;
  freshness: number;
  trustScore: number;
  finalRankScore: number;
}

export interface SearchDocument {
  id: string;
  userId: string;
  url: string;
  canonicalUrl: string;
  title: string;
  snippet: string;
  summaryPoints: string[];
  keywords: string[];
  sourceType: SourceType;
  platform: PlatformType;
  domain: string;
  authorOrHandle: string;
  publishedAt: string;
  fetchedAt: string;
  contentHash: string;
  placeMeta?: PlaceMeta;
  previewMeta?: PreviewMeta;
  scores: DocumentScores;
}

export interface CrawlQueueItem {
  id: string;
  userId: string;
  url: string;
  domain: string;
  sourceType: SourceType;
  status: CrawlStatus;
  priority: number;
  nextCrawlAt: string;
  retryCount: number;
}

export interface RankedSearchResult {
  document: SearchDocument;
  scores: DocumentScores;
  trustReasons: string[];
  whyRankedHigh: string[];
  trustTierLabel: string;
}
