import { useEffect, useState } from "react";

type Status = "LIVE" | "STALE" | "UNAVAILABLE";

interface Quote {
  symbol: string;
  kind: "FX" | "CRYPTO";
  price: string;
  changePercent?: string | null;
  provider: string;
  updatedAtIso: string;
  status: Status;
}

interface ProviderHealth {
  name: string;
  status: Status;
  latencyMs?: number | null;
  lastError?: string | null;
}

interface MarketSnapshot {
  generatedAtIso: string;
  overallStatus: Status;
  quotes: Quote[];
  providers: ProviderHealth[];
}

const badgeClass = (status: Status | "RECONNECTING") => {
  if (status === "LIVE") return "bg-emerald-500/15 text-emerald-300 border-emerald-500/40";
  if (status === "STALE") return "bg-amber-500/15 text-amber-300 border-amber-500/40";
  return "bg-rose-500/15 text-rose-300 border-rose-500/40";
};

export default function App() {
  const [snapshot, setSnapshot] = useState<MarketSnapshot | null>(null);
  const [conn, setConn] = useState<"LIVE" | "RECONNECTING">("RECONNECTING");
  const [refreshing, setRefreshing] = useState(false);

  useEffect(() => {
    const source = new EventSource("/api/v1/stream");
    source.onopen = () => setConn("LIVE");
    source.addEventListener("market-snapshot", (evt) => {
      const data = JSON.parse((evt as MessageEvent<string>).data) as MarketSnapshot;
      setSnapshot(data);
      setConn("LIVE");
    });
    source.onerror = () => setConn("RECONNECTING");
    return () => source.close();
  }, []);

  async function manualRefresh() {
    setRefreshing(true);
    try {
      const res = await fetch("/api/v1/quotes/refresh", { method: "POST" });
      if (res.ok) {
        setSnapshot((await res.json()) as MarketSnapshot);
      }
    } finally {
      setRefreshing(false);
    }
  }

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <header className="border-b border-slate-800 bg-slate-900/80 backdrop-blur sticky top-0">
        <div className="max-w-5xl mx-auto px-4 py-4 flex items-center justify-between gap-4">
          <div>
            <h1 className="text-lg font-bold">Market Aggregator Live</h1>
            <p className="text-xs text-slate-400">Ktor Coroutines · StateFlow · SSE Streaming PWA</p>
          </div>
          <div className="flex items-center gap-3">
            <span className={`px-2.5 py-1 rounded-full text-xs font-semibold border ${badgeClass(conn)}`}>
              SSE: {conn}
            </span>
            <button
              type="button"
              onClick={() => void manualRefresh()}
              disabled={refreshing}
              className="rounded-lg bg-violet-600 hover:bg-violet-500 disabled:opacity-50 px-3 py-1.5 text-xs font-semibold"
            >
              {refreshing ? "Refreshing..." : "Refresh now"}
            </button>
          </div>
        </div>
      </header>

      <main className="max-w-5xl mx-auto px-4 py-6 space-y-6">
        <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {(snapshot?.quotes ?? []).map((q) => (
            <div key={q.symbol} className="rounded-xl bg-slate-900 border border-slate-800 p-4">
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold">{q.symbol}</span>
                <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold border ${badgeClass(q.status)}`}>
                  {q.status}
                </span>
              </div>
              <p className="text-2xl font-bold mt-2 font-mono">{q.price}</p>
              <p className="text-xs text-slate-400 mt-1">
                {q.provider} {q.changePercent ? `· ${Number(q.changePercent).toFixed(2)}%` : ""}
              </p>
            </div>
          ))}
          {snapshot && snapshot.quotes.length === 0 && (
            <p className="text-sm text-slate-400 col-span-full">Waiting for first market snapshot...</p>
          )}
        </section>

        <section className="rounded-xl bg-slate-900 border border-slate-800 p-4">
          <h2 className="text-sm font-semibold mb-3">Provider Health</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {(snapshot?.providers ?? []).map((p) => (
              <div key={p.name} className="rounded-lg bg-slate-950 border border-slate-800 px-3 py-2 flex items-center justify-between">
                <div>
                  <p className="text-xs font-semibold">{p.name}</p>
                  {p.lastError && <p className="text-[11px] text-rose-300">{p.lastError}</p>}
                </div>
                <div className="flex items-center gap-2">
                  {p.latencyMs != null && <span className="text-[11px] text-slate-400">{p.latencyMs}ms</span>}
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold border ${badgeClass(p.status)}`}>
                    {p.status}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </section>
      </main>
    </div>
  );
}
