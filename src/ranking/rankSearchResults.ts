import {
  SearchDocument,
  RankedSearchResult,
  SortMode,
  SourceType,
  PlatformType,
  TimeRangeFilter
} from "../types/search";

export interface RankingConfig {
  relevanceWeight: number;
  authorityTrustWeight: number;
  freshnessWeight: number;
  maxPerDomain: number;
}

export const DEFAULT_RANKING_CONFIG: RankingConfig = {
  relevanceWeight: 0.45,
  authorityTrustWeight: 0.35,
  freshnessWeight: 0.20,
  maxPerDomain: 3
};

export function rankSearchResults(
  documents: SearchDocument[],
  rawQuery: string,
  options?: {
    sourceFilter?: "all" | "web_reference" | "social" | "maps";
    platformFilter?: PlatformType | "all";
    timeRange?: TimeRangeFilter;
    sortMode?: SortMode;
    config?: RankingConfig;
  }
): RankedSearchResult[] {
  const query = rawQuery.trim().toLowerCase();
  const tokens = query.split(/\s+/).filter(Boolean);
  const cfg = options?.config ?? DEFAULT_RANKING_CONFIG;
  const sortMode = options?.sortMode ?? "ranked";

  const filtered = documents.filter((doc) => {
    if (options?.sourceFilter === "web_reference") {
      if (doc.sourceType !== "web" && doc.sourceType !== "encyclopedia" && doc.sourceType !== "news") return false;
    } else if (options?.sourceFilter === "social") {
      if (doc.sourceType !== "social") return false;
    } else if (options?.sourceFilter === "maps") {
      if (doc.sourceType !== "map" && !doc.placeMeta) return false;
    }
    if (options?.platformFilter && options.platformFilter !== "all" && doc.platform !== options.platformFilter) {
      return false;
    }
    return true;
  });

  const scored: RankedSearchResult[] = filtered.map((doc) => {
    const whyRankedHigh: string[] = [];
    const trustReasons: string[] = [];

    let relevance = 40;
    if (query && doc.title.toLowerCase().includes(query)) {
      relevance += 34;
      whyRankedHigh.push("Exact phrase match in title");
    } else if (query && doc.snippet.toLowerCase().includes(query)) {
      relevance += 22;
      whyRankedHigh.push("Exact phrase match in snippet");
    }

    const matchedTokens = tokens.filter(
      (t) => doc.keywords.includes(t) || doc.title.toLowerCase().includes(t)
    );
    relevance = Math.min(100, relevance + matchedTokens.length * 12);

    let authority = 84;
    if (doc.domain.endsWith(".gov") || doc.domain.includes(".gov.")) {
      authority = 98;
      trustReasons.push(`Official sovereign government domain (${doc.domain})`);
    } else if (doc.sourceType === "encyclopedia") {
      authority = 96;
      trustReasons.push(`Peer-reviewed encyclopedia reference (${doc.platform})`);
    } else if (doc.placeMeta) {
      authority = 94;
      trustReasons.push("Verified geographic place record with GPS coordinates");
    }

    if (doc.canonicalUrl.startsWith("https://")) {
      trustReasons.push("Encrypted HTTPS canonical provenance");
    }
    if (doc.snippet.length < 45) {
      authority -= 18;
    }

    const trustScore = Math.min(
      100,
      Math.round(authority * 0.65 + (doc.summaryPoints.length > 0 ? 33 : 22))
    );
    const freshness = doc.sourceType === "encyclopedia" ? 93 : 92;
    const finalRankScore = Math.round(
      relevance * cfg.relevanceWeight +
        ((authority + trustScore) / 2) * cfg.authorityTrustWeight +
        freshness * cfg.freshnessWeight
    );

    const trustTierLabel =
      trustScore >= 94
        ? "Tier-1 Verified Authority"
        : trustScore >= 86
        ? "Trusted Multi-Source Node"
        : "Indexed Public Web";

    const scores = { relevance, authority, freshness, trustScore, finalRankScore };
    return {
      document: { ...doc, scores },
      scores,
      trustReasons,
      whyRankedHigh: [...whyRankedHigh, ...trustReasons].slice(0, 4),
      trustTierLabel
    };
  });

  return scored.sort((a, b) => {
    if (sortMode === "trusted") return b.scores.trustScore - a.scores.trustScore;
    if (sortMode === "newest") return b.document.publishedAt.localeCompare(a.document.publishedAt);
    return b.scores.finalRankScore - a.scores.finalRankScore;
  });
}
