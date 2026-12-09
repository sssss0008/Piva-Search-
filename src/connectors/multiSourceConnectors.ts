import { SearchDocument, PlaceMeta, PreviewMeta } from "../types/search";
import { normalizeCanonicalUrl } from "../crawler/pivaSearchBot";

export function normalizePlaceConnector(
  title: string,
  url: string,
  placeMeta: PlaceMeta,
  userId: string
): SearchDocument {
  const canonicalUrl = normalizeCanonicalUrl(url);
  return {
    id: canonicalUrl.replace(/[^a-z0-9_-]/gi, "_").slice(0, 96),
    userId,
    url,
    canonicalUrl,
    title,
    snippet: `${placeMeta.category} at ${placeMeta.address} (${placeMeta.hours}) • Rating: ${placeMeta.rating}/5.0`,
    summaryPoints: [
      `Address: ${placeMeta.address}`,
      `Coordinates: ${placeMeta.lat.toFixed(4)}, ${placeMeta.lng.toFixed(4)}`,
      `Hours: ${placeMeta.hours}`
    ],
    keywords: title.toLowerCase().split(/\W+/).filter(Boolean),
    sourceType: "map",
    platform: "maps",
    domain: "openstreetmap.org",
    authorOrHandle: "Piva Maps & Places Connector",
    publishedAt: new Date().toISOString(),
    fetchedAt: new Date().toISOString(),
    contentHash: `map_${placeMeta.lat}_${placeMeta.lng}`,
    placeMeta,
    previewMeta: {
      siteName: "Piva Maps & Places",
      faviconUrl: "https://www.openstreetmap.org/favicon.ico",
      imageUrl: "",
      liveExcerpt: `${placeMeta.address} • ★ ${placeMeta.rating}`
    },
    scores: {
      relevance: 94,
      authority: 95,
      freshness: 92,
      trustScore: 95,
      finalRankScore: 94
    }
  };
}
