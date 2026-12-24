import { useEffect, useState } from 'react';
import { Calendar, Loader2, MapPin, RefreshCw, Shield, Trophy, Wifi, WifiOff, X } from 'lucide-react';
import type { Delivery, Match, SocketConnectionState } from '../types/match';
import { deriveInningsSummary } from '../utils/matchStats';

interface MatchDetailsModalProps {
  match: Match | null;
  deliveries: Delivery[];
  loading: boolean;
  deliveriesError: string | null;
  socketState: SocketConnectionState;
  onClose: () => void;
  onRefresh: (id: string) => void;
}

function formatDeliveryBadge(delivery: Delivery): { label: string; style: string } {
  if (delivery.isWicket) {
    return { label: 'W', style: 'bg-rose-500/20 text-rose-300 ring-rose-500/40' };
  }
  if (delivery.extraType === 'WIDE') {
    return { label: `${delivery.extras}WD`, style: 'bg-amber-500/15 text-amber-300 ring-amber-500/30' };
  }
  if (delivery.extraType === 'NO_BALL') {
    const total = delivery.runsScored + delivery.extras;
    return { label: `${total}NB`, style: 'bg-amber-500/15 text-amber-300 ring-amber-500/30' };
  }
  if (delivery.extraType === 'BYE') {
    return { label: `${delivery.extras}B`, style: 'bg-sky-500/15 text-sky-300 ring-sky-500/30' };
  }
  if (delivery.extraType === 'LEG_BYE') {
    return { label: `${delivery.extras}LB`, style: 'bg-sky-500/15 text-sky-300 ring-sky-500/30' };
  }
  if (delivery.runsScored === 6) {
    return { label: '6', style: 'bg-emerald-500/20 text-emerald-300 ring-emerald-500/40' };
  }
  if (delivery.runsScored === 4) {
    return { label: '4', style: 'bg-emerald-500/15 text-emerald-300 ring-emerald-500/30' };
  }
  return {
    label: String(delivery.runsScored),
    style: 'bg-slate-800 text-slate-200 ring-slate-700',
  };
}

export function MatchDetailsModal({
  match,
  deliveries,
  loading,
  deliveriesError,
  socketState,
  onClose,
  onRefresh,
}: MatchDetailsModalProps) {
  const [selectedInnings, setSelectedInnings] = useState<number | undefined>(undefined);

  useEffect(() => {
    setSelectedInnings(match?.currentInnings);
  }, [match?.id, match?.currentInnings]);

  if (!match) {
    return null;
  }

  const summary = deriveInningsSummary(match, deliveries, selectedInnings);
  const runsRequired =
    match.targetScore != null && match.status !== 'COMPLETED'
      ? Math.max(0, match.targetScore - match.teamBScore)
      : null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="match-details-title"
    >
      <div className="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-2xl border border-slate-800 bg-slate-900 p-6 shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-800 pb-4">
          <div>
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-slate-800 px-2.5 py-0.5 text-xs font-semibold text-slate-300">
                {match.matchType}
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-300 ring-1 ring-emerald-500/30">
                {match.status === 'LIVE' && (
                  <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-emerald-400" />
                )}
                {match.status}
              </span>
              {match.status !== 'COMPLETED' && (
                <span
                  className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ${
                    socketState === 'connected'
                      ? 'bg-sky-500/10 text-sky-300 ring-sky-500/30'
                      : socketState === 'reconnecting' || socketState === 'connecting'
                        ? 'bg-amber-500/10 text-amber-300 ring-amber-500/30'
                        : 'bg-slate-800 text-slate-400 ring-slate-700'
                  }`}
                >
                  {socketState === 'connected' ? (
                    <Wifi className="h-3 w-3" />
                  ) : (
                    <WifiOff className="h-3 w-3" />
                  )}
                  {socketState === 'connected'
                    ? 'Live WS'
                    : socketState === 'reconnecting'
                      ? 'Reconnecting'
                      : socketState === 'connecting'
                        ? 'Connecting'
                        : 'Polling'}
                </span>
              )}
            </div>
            <h3 id="match-details-title" className="mt-2 text-xl font-bold text-white">
              {match.teamA} vs {match.teamB}
            </h3>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => onRefresh(match.id)}
              disabled={loading}
              className="rounded-lg border border-slate-700 p-2 text-slate-300 transition hover:bg-slate-800 hover:text-white disabled:opacity-50"
              title="Refresh match details"
            >
              <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
            </button>
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-700 p-2 text-slate-300 transition hover:bg-slate-800 hover:text-white"
              aria-label="Close match details"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        <div className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-4">
            <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
              {match.teamA}
            </p>
            <p className="mt-1 font-mono text-2xl font-bold text-white">
              {match.teamAScore}/{match.teamAWickets}
            </p>
            <p className="mt-0.5 text-xs text-slate-400">{match.teamAOvers} overs</p>
          </div>

          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-4">
            <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
              {match.teamB}
            </p>
            <p className="mt-1 font-mono text-2xl font-bold text-white">
              {match.teamBScore}/{match.teamBWickets}
            </p>
            <p className="mt-0.5 text-xs text-slate-400">{match.teamBOvers} overs</p>
          </div>
        </div>

        {match.status === 'COMPLETED' && match.result && (
          <div className="mt-4 flex items-center gap-2.5 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-sm font-semibold text-emerald-200">
            <Trophy className="h-4 w-4 shrink-0 text-emerald-400" />
            <span>{match.result}</span>
          </div>
        )}

        {match.targetScore != null && match.status !== 'COMPLETED' && (
          <div className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-sky-500/30 bg-sky-500/10 px-4 py-3 text-sm text-sky-200">
            <span className="font-semibold">Target: {match.targetScore}</span>
            {runsRequired !== null && (
              <span>
                {match.teamB} need <strong className="text-white">{runsRequired}</strong>{' '}
                {runsRequired === 1 ? 'run' : 'runs'}
              </span>
            )}
          </div>
        )}

        <dl className="mt-5 space-y-3 rounded-xl border border-slate-800 bg-slate-950/50 p-4 text-sm">
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-slate-400">
              <MapPin className="h-4 w-4 text-slate-500" />
              Venue
            </dt>
            <dd className="font-medium text-slate-200">{match.venue}</dd>
          </div>
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-slate-400">
              <Shield className="h-4 w-4 text-slate-500" />
              Current Innings
            </dt>
            <dd className="font-medium text-slate-200">Innings {match.currentInnings}</dd>
          </div>
          <div className="flex items-center justify-between gap-4">
            <dt className="text-slate-400">Toss</dt>
            <dd className="font-medium text-slate-200">
              {match.tossWinner
                ? `${match.tossWinner}${match.tossDecision ? ` elected to ${match.tossDecision}` : ''}`
                : 'Not yet recorded'}
            </dd>
          </div>
          <div className="flex items-center justify-between gap-4">
            <dt className="inline-flex items-center gap-2 text-slate-400">
              <Calendar className="h-4 w-4 text-slate-500" />
              Created
            </dt>
            <dd className="font-medium text-slate-200">
              {new Date(match.createdAt).toLocaleString()}
            </dd>
          </div>
        </dl>

        <div className="mt-6 space-y-5">
          {deliveriesError && (
            <div
              role="alert"
              className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200"
            >
              {deliveriesError}
            </div>
          )}

          {loading && deliveries.length === 0 ? (
            <div className="flex items-center justify-center rounded-xl border border-slate-800 bg-slate-950/40 py-8">
              <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
              <span className="ml-2.5 text-sm text-slate-300">Loading ball-by-ball stats...</span>
            </div>
          ) : deliveries.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-800 bg-slate-950/40 px-4 py-6 text-center text-sm text-slate-400">
              No deliveries recorded yet for this match.
            </div>
          ) : (
            <>
              {summary.availableInnings.length > 1 && (
                <div className="flex flex-wrap gap-2" role="tablist" aria-label="Select innings scorecard">
                  {summary.availableInnings.map((inn) => (
                    <button
                      key={inn}
                      type="button"
                      role="tab"
                      aria-selected={summary.innings === inn}
                      onClick={() => setSelectedInnings(inn)}
                      className={`rounded-full px-3 py-1 text-xs font-semibold transition ${
                        summary.innings === inn
                          ? 'bg-emerald-500 text-slate-950'
                          : 'border border-slate-800 bg-slate-950 text-slate-300 hover:text-white'
                      }`}
                    >
                      Innings {inn}
                    </button>
                  ))}
                </div>
              )}

              <div className="rounded-xl border border-slate-800 bg-slate-950/50 p-4">
                <div className="mb-3 flex items-center justify-between">
                  <h4 className="text-sm font-semibold text-white">
                    {summary.battingTeam} — Batting (Innings {summary.innings})
                  </h4>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs sm:text-sm">
                    <thead>
                      <tr className="border-b border-slate-800 text-slate-400">
                        <th className="pb-2 pr-3 font-medium">Batter</th>
                        <th className="pb-2 px-2 text-right font-medium">R</th>
                        <th className="pb-2 px-2 text-right font-medium">B</th>
                        <th className="pb-2 px-2 text-right font-medium">4s</th>
                        <th className="pb-2 px-2 text-right font-medium">6s</th>
                        <th className="pb-2 pl-2 text-right font-medium">SR</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/60">
                      {summary.batsmen.map((batter) => (
                        <tr key={batter.name}>
                          <td className="py-2 pr-3">
                            <span className="font-medium text-white">
                              {batter.name}
                              {batter.isCurrent ? ' *' : ''}
                            </span>
                            <span className="block text-[11px] text-slate-400">
                              {batter.isOut ? (
                                `out (${batter.wicketType ?? 'WICKET'})`
                              ) : batter.isCurrent ? (
                                <span className="text-emerald-400">striker</span>
                              ) : batter.isNonStriker ? (
                                <span className="text-sky-400">non-striker</span>
                              ) : (
                                'not out'
                              )}
                            </span>
                          </td>
                          <td className="px-2 py-2 text-right font-mono font-semibold text-white">
                            {batter.runs}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {batter.ballsFaced}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {batter.fours}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {batter.sixes}
                          </td>
                          <td className="py-2 pl-2 text-right font-mono text-slate-300">
                            {batter.strikeRate.toFixed(1)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/50 p-4">
                <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                  <h4 className="text-sm font-semibold text-white">
                    {summary.bowlingTeam} — Bowling
                  </h4>
                  {summary.currentBowler && (
                    <span className="rounded-full bg-emerald-500/10 px-2.5 py-0.5 text-xs font-medium text-emerald-300 ring-1 ring-emerald-500/30">
                      {match.currentBowler ? 'Current: ' : 'Last Over: '}
                      {summary.currentBowler.name}
                    </span>
                  )}
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs sm:text-sm">
                    <thead>
                      <tr className="border-b border-slate-800 text-slate-400">
                        <th className="pb-2 pr-3 font-medium">Bowler</th>
                        <th className="pb-2 px-2 text-right font-medium">O</th>
                        <th className="pb-2 px-2 text-right font-medium">B</th>
                        <th className="pb-2 px-2 text-right font-medium">M</th>
                        <th className="pb-2 px-2 text-right font-medium">R</th>
                        <th className="pb-2 px-2 text-right font-medium">W</th>
                        <th className="pb-2 pl-2 text-right font-medium">Econ</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/60">
                      {summary.bowlers.map((bowler) => (
                        <tr key={bowler.name}>
                          <td className="py-2 pr-3 font-medium text-white">
                            {bowler.name}
                            {bowler.isCurrent ? ' *' : ''}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {bowler.overs}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {bowler.legalBalls}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {bowler.maidens}
                          </td>
                          <td className="px-2 py-2 text-right font-mono text-slate-300">
                            {bowler.runsConceded}
                          </td>
                          <td className="px-2 py-2 text-right font-mono font-semibold text-white">
                            {bowler.wickets}
                          </td>
                          <td className="py-2 pl-2 text-right font-mono text-slate-300">
                            {bowler.economy.toFixed(2)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              {summary.recentDeliveries.length > 0 && (
                <div className="rounded-xl border border-slate-800 bg-slate-950/50 p-4">
                  <h4 className="mb-3 text-sm font-semibold text-white">Recent Deliveries</h4>
                  <ul className="space-y-2">
                    {summary.recentDeliveries.map((d) => {
                      const badge = formatDeliveryBadge(d);
                      return (
                        <li
                          key={d.id}
                          className="flex items-start gap-3 rounded-lg border border-slate-800/70 bg-slate-900/60 px-3 py-2 text-xs"
                        >
                          <span className="mt-0.5 w-10 shrink-0 font-mono text-slate-400">
                            {d.overNumber}.{d.ballNumber}
                          </span>
                          <span
                            className={`inline-flex h-6 min-w-8 shrink-0 items-center justify-center rounded-md px-1.5 font-mono text-xs font-bold ring-1 ${badge.style}`}
                          >
                            {badge.label}
                          </span>
                          <div className="min-w-0 flex-1">
                            <p className="font-medium text-slate-200">
                              {d.bowler} to {d.batsman}
                            </p>
                            {d.commentary && (
                              <p className="mt-0.5 text-slate-400">{d.commentary}</p>
                            )}
                          </div>
                        </li>
                      );
                    })}
                  </ul>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
