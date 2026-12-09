import React, { useState, useMemo } from "react";
import { SearchDocument, RankedSearchResult, SortMode } from "../types/search";
import { rankSearchResults } from "../ranking/rankSearchResults";
import { PivaAnalyticsDashboard } from "./PivaAnalyticsDashboard";

export interface PivaSearchBrowserState {
  query: string;
  sourceFilter: "all" | "web_reference" | "social" | "maps";
  sortMode: SortMode;
  results: RankedSearchResult[];
}

export function runPivaBrowserQuery(
  documents: SearchDocument[],
  query: string,
  sourceFilter: "all" | "web_reference" | "social" | "maps" = "all",
  sortMode: SortMode = "ranked"
): PivaSearchBrowserState {
  return {
    query,
    sourceFilter,
    sortMode,
    results: rankSearchResults(documents, query, { sourceFilter, sortMode })
  };
}

export interface PivaSearchBrowserProps {
  documents: SearchDocument[];
  initialQuery?: string;
}

export const PivaSearchBrowser: React.FC<PivaSearchBrowserProps> = ({
  documents,
  initialQuery = "Nepal"
}) => {
  const [query, setQuery] = useState<string>(initialQuery);
  const [sourceFilter, setSourceFilter] = useState<"all" | "web_reference" | "social" | "maps">("all");
  const [sortMode, setSortMode] = useState<SortMode>("ranked");
  const [showAnalytics, setShowAnalytics] = useState<boolean>(true);

  const rankedResults = useMemo(() => {
    return rankSearchResults(documents, query, { sourceFilter, sortMode });
  }, [documents, query, sourceFilter, sortMode]);

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 p-6 space-y-6">
      <header className="flex flex-col md:flex-row items-center justify-between gap-4 border-b border-slate-800 pb-4">
        <div>
          <h1 className="text-2xl font-extrabold text-blue-400">
            Piva Search — Multi-Source Web, Encyclopedia & Recharts Telemetry
          </h1>
          <p className="text-xs text-slate-400">
            Powered by PivaSearchBot/1.0 • Cloud Firestore (search_documents • crawl_queue • user_history)
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAnalytics((prev) => !prev)}
          className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-xs font-bold"
        >
          {showAnalytics ? "Hide Recharts Dashboard" : "Show Recharts Dashboard"}
        </button>
      </header>

      <div className="flex flex-wrap gap-2 items-center">
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search Nepal, Finance, AI & Tech, Mayo Clinic..."
          className="flex-1 min-w-[260px] px-4 py-3 rounded-xl bg-slate-900 border border-slate-700 text-slate-100"
        />
        {(["all", "web_reference", "social", "maps"] as const).map((filter) => (
          <button
            key={filter}
            type="button"
            onClick={() => setSourceFilter(filter)}
            className={`px-3 py-2 rounded-lg text-xs font-bold ${
              sourceFilter === filter ? "bg-blue-600 text-white" : "bg-slate-800 text-slate-300"
            }`}
          >
            {filter.toUpperCase()}
          </button>
        ))}
        {(["ranked", "trusted", "newest"] as const).map((mode) => (
          <button
            key={mode}
            type="button"
            onClick={() => setSortMode(mode)}
            className={`px-3 py-2 rounded-lg text-xs font-bold ${
              sortMode === mode ? "bg-purple-600 text-white" : "bg-slate-800 text-slate-300"
            }`}
          >
            Sort: {mode.toUpperCase()}
          </button>
        ))}
      </div>

      {showAnalytics && <PivaAnalyticsDashboard documents={documents} />}

      <div className="space-y-4">
        {rankedResults.map((item, idx) => (
          <article
            key={item.document.id || idx}
            className="p-4 rounded-2xl bg-slate-900/90 border border-slate-800 space-y-2"
          >
            <div className="flex items-center justify-between text-xs text-slate-400">
              <span>
                #{idx + 1} • {item.document.platform.toUpperCase()} • {item.document.domain}
              </span>
              <span className="font-mono text-emerald-400">
                Trust {item.document.scores.trustScore}/100 • Final {item.document.scores.finalRankScore}/100
              </span>
            </div>
            <h2 className="text-lg font-bold text-blue-400">{item.document.title}</h2>
            <p className="text-sm text-slate-300">{item.document.snippet}</p>
          </article>
        ))}
      </div>
    </div>
  );
};
