import { Calendar, MapPin, RefreshCw, Shield, X } from 'lucide-react';
import type { Match } from '../types/match';

interface MatchDetailsModalProps {
  match: Match | null;
  loading: boolean;
  onClose: () => void;
  onRefresh: (id: string) => void;
}

export function MatchDetailsModal({
  match,
  loading,
  onClose,
  onRefresh,
}: MatchDetailsModalProps) {
  if (!match) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="match-details-title"
    >
      <div className="w-full max-w-xl rounded-2xl border border-slate-800 bg-slate-900 p-6 shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-800 pb-4">
          <div>
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-slate-800 px-2.5 py-0.5 text-xs font-semibold text-slate-300">
                {match.matchType}
              </span>
              <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-300 ring-1 ring-emerald-500/30">
                {match.status}
              </span>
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
      </div>
    </div>
  );
}
