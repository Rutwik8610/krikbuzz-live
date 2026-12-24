import { ChevronRight, MapPin } from 'lucide-react';
import type { Match, MatchStatus } from '../types/match';

interface MatchCardProps {
  match: Match;
  onSelect: (match: Match) => void;
}

const statusStyles: Record<MatchStatus, string> = {
  LIVE: 'bg-emerald-500/15 text-emerald-300 ring-emerald-500/30',
  UPCOMING: 'bg-amber-500/15 text-amber-300 ring-amber-500/30',
  COMPLETED: 'bg-slate-700/50 text-slate-300 ring-slate-600/50',
  CANCELLED: 'bg-rose-500/15 text-rose-300 ring-rose-500/30',
};

export function MatchCard({ match, onSelect }: MatchCardProps) {
  return (
    <button
      type="button"
      onClick={() => onSelect(match)}
      className="group flex w-full flex-col justify-between rounded-2xl border border-slate-800 bg-slate-900/70 p-5 text-left transition hover:border-emerald-500/50 hover:bg-slate-900 focus:outline-none focus:ring-2 focus:ring-emerald-500/60"
    >
      <div>
        <div className="flex items-center justify-between gap-2">
          <span className="rounded-md bg-slate-800 px-2.5 py-1 text-xs font-semibold tracking-wide text-slate-300">
            {match.matchType}
          </span>
          <span
            className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ring-1 ${statusStyles[match.status]}`}
          >
            {match.status === 'LIVE' && (
              <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-emerald-400" />
            )}
            {match.status}
          </span>
        </div>

        <div className="mt-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-base font-semibold text-white">{match.teamA}</span>
            <span className="font-mono text-sm font-semibold text-slate-200">
              {match.teamAScore}/{match.teamAWickets}{' '}
              <span className="text-xs font-normal text-slate-400">({match.teamAOvers} ov)</span>
            </span>
          </div>
          <div className="flex items-center justify-between">
            <span className="text-base font-semibold text-white">{match.teamB}</span>
            <span className="font-mono text-sm font-semibold text-slate-200">
              {match.teamBScore}/{match.teamBWickets}{' '}
              <span className="text-xs font-normal text-slate-400">({match.teamBOvers} ov)</span>
            </span>
          </div>
        </div>
      </div>

      <div className="mt-5 flex items-center justify-between gap-2 border-t border-slate-800/80 pt-3 text-xs text-slate-400">
        <span className="inline-flex items-center gap-1.5 truncate">
          <MapPin className="h-3.5 w-3.5 shrink-0 text-slate-500" />
          <span className="truncate">
            {match.status === 'COMPLETED' && match.result
              ? match.result
              : match.targetScore != null && match.status === 'LIVE'
                ? `Target ${match.targetScore} • ${match.venue}`
                : match.venue}
          </span>
        </span>
        <span className="inline-flex shrink-0 items-center gap-1 font-medium text-emerald-400 group-hover:translate-x-0.5 transition-transform">
          Details
          <ChevronRight className="h-3.5 w-3.5" />
        </span>
      </div>
    </button>
  );
}
