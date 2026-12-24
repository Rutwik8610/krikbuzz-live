import { useCallback, useEffect, useState } from 'react';
import { Award, ChevronLeft, ChevronRight, Loader2, RefreshCw, Trophy } from 'lucide-react';
import { getGlobalLeaderboard, getMatchLeaderboard } from '../services/predictionApi';
import type { Match } from '../types/match';
import type { LeaderboardPage } from '../types/prediction';

interface LeaderboardPageProps {
  matches: Match[];
}

export function LeaderboardPage({ matches }: LeaderboardPageProps) {
  const [scope, setScope] = useState<'GLOBAL' | 'MATCH'>('GLOBAL');
  const [selectedMatchId, setSelectedMatchId] = useState<string>('');
  const [page, setPage] = useState(0);
  const [size] = useState(10);
  const [data, setData] = useState<LeaderboardPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!selectedMatchId && matches.length > 0) {
      setSelectedMatchId(matches[0].id);
    }
  }, [matches, selectedMatchId]);

  const loadLeaderboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (scope === 'GLOBAL') {
        setData(await getGlobalLeaderboard(page, size));
      } else if (selectedMatchId) {
        setData(await getMatchLeaderboard(selectedMatchId, page, size));
      } else {
        setData({
          scope: 'MATCH',
          matchId: null,
          content: [],
          page: 0,
          size,
          totalElements: 0,
          totalPages: 0,
        });
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load leaderboard.');
    } finally {
      setLoading(false);
    }
  }, [page, scope, selectedMatchId, size]);

  useEffect(() => {
    void loadLeaderboard();
  }, [loadLeaderboard]);

  return (
    <section className="space-y-6" aria-label="Prediction Leaderboard">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2.5 text-2xl font-bold text-white">
            <Trophy className="h-6 w-6 text-emerald-400" />
            Fan Prediction Leaderboard
          </h1>
          <p className="mt-1 text-sm text-slate-400">
            Rankings based on verified match prediction accuracy and points earned.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadLeaderboard()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3.5 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-800 disabled:opacity-50"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {/* Scope Toggle & Match Selector */}
      <div className="flex flex-wrap items-center gap-3">
        <div className="inline-flex rounded-xl border border-slate-800 bg-slate-900 p-1">
          <button
            type="button"
            onClick={() => {
              setScope('GLOBAL');
              setPage(0);
            }}
            className={`rounded-lg px-4 py-1.5 text-xs font-semibold transition ${
              scope === 'GLOBAL'
                ? 'bg-emerald-500 text-slate-950'
                : 'text-slate-300 hover:text-white'
            }`}
          >
            Global Rankings
          </button>
          <button
            type="button"
            onClick={() => {
              setScope('MATCH');
              setPage(0);
            }}
            className={`rounded-lg px-4 py-1.5 text-xs font-semibold transition ${
              scope === 'MATCH'
                ? 'bg-emerald-500 text-slate-950'
                : 'text-slate-300 hover:text-white'
            }`}
          >
            Match Rankings
          </button>
        </div>

        {scope === 'MATCH' && (
          <select
            value={selectedMatchId}
            onChange={(e) => {
              setSelectedMatchId(e.target.value);
              setPage(0);
            }}
            aria-label="Select match for leaderboard"
            className="rounded-xl border border-slate-700 bg-slate-900 px-3.5 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none"
          >
            {matches.length === 0 ? (
              <option value="">No matches available</option>
            ) : (
              matches.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.teamA} vs {m.teamB} ({m.status})
                </option>
              ))
            )}
          </select>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-2xl border border-rose-500/30 bg-rose-500/10 p-5 text-sm text-rose-200"
        >
          {error}
        </div>
      )}

      {loading ? (
        <div className="flex items-center justify-center gap-2 rounded-2xl border border-slate-800 bg-slate-900/60 py-16 text-sm text-slate-400">
          <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
          Loading leaderboard rankings...
        </div>
      ) : !data || data.content.length === 0 ? (
        <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-10 text-center">
          <Award className="mx-auto h-8 w-8 text-slate-500" />
          <p className="mt-3 text-sm font-medium text-slate-300">No leaderboard entries yet.</p>
          <p className="mt-1 text-xs text-slate-400">
            Submit predictions on upcoming matches to climb the rankings.
          </p>
        </div>
      ) : (
        <div className="overflow-hidden rounded-2xl border border-slate-800 bg-slate-900/70">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-800 text-left text-sm">
              <thead className="bg-slate-950/70 text-xs uppercase tracking-wider text-slate-400">
                <tr>
                  <th className="px-5 py-3.5">Rank</th>
                  <th className="px-5 py-3.5">Fan</th>
                  <th className="px-5 py-3.5 text-right">Points</th>
                  <th className="px-5 py-3.5 text-right">Correct</th>
                  <th className="px-5 py-3.5 text-right">Total Picks</th>
                  <th className="px-5 py-3.5 text-right">Accuracy</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/80">
                {data.content.map((entry) => {
                  const accuracy =
                    entry.totalPredictions > 0
                      ? Math.round((entry.correctPredictions / entry.totalPredictions) * 100)
                      : 0;
                  return (
                    <tr key={entry.userId} className="hover:bg-slate-800/40">
                      <td className="px-5 py-3.5 font-mono font-bold text-emerald-400">
                        #{entry.rank}
                      </td>
                      <td className="px-5 py-3.5 font-semibold text-white">{entry.username}</td>
                      <td className="px-5 py-3.5 text-right font-mono font-bold text-emerald-300">
                        {entry.points}
                      </td>
                      <td className="px-5 py-3.5 text-right text-slate-300">
                        {entry.correctPredictions}
                      </td>
                      <td className="px-5 py-3.5 text-right text-slate-400">
                        {entry.totalPredictions}
                      </td>
                      <td className="px-5 py-3.5 text-right font-mono text-slate-300">
                        {accuracy}%
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Pagination */}
          <div className="flex items-center justify-between border-t border-slate-800 bg-slate-950/50 px-5 py-3 text-xs text-slate-400">
            <span>
              Page {data.page + 1} of {Math.max(1, data.totalPages)} ({data.totalElements} users)
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={data.page <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 font-medium text-slate-200 transition hover:bg-slate-800 disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Prev
              </button>
              <button
                type="button"
                disabled={data.page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 font-medium text-slate-200 transition hover:bg-slate-800 disabled:opacity-40"
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
