import { useEffect, useState } from 'react';
import { Bell, BellOff, Loader2, RefreshCw, Sparkles, Trophy, Wifi, WifiOff, X } from 'lucide-react';
import {
  getNotificationPermission,
  isMatchWicketAlertEnabled,
  isNotificationSupported,
  requestNotificationPermission,
  setMatchWicketAlertEnabled,
} from '../utils/wicketNotifications';
import type { AuthUser } from '../types/auth';
import type { ChatMessage } from '../types/chat';
import type { CommentaryEntry } from '../types/commentary';
import type { Delivery, Match, SocketConnectionState } from '../types/match';
import type { InningsSummary } from '../types/summary';
import {
  deriveAllInningsSummaries,
  deriveInningsSummary,
  deriveTopPerformer,
  getPlayerRoleSuffix,
} from '../utils/matchStats';
import { AskMatchPanel } from './AskMatchPanel';
import { FanChat } from './FanChat';
import { PredictionsPanel } from './PredictionsPanel';

type DetailTab = 'summary' | 'scorecard' | 'commentary' | 'predictions' | 'chat' | 'ask';

interface MatchDetailsModalProps {
  match: Match | null;
  deliveries: Delivery[];
  commentaries: CommentaryEntry[];
  inningsSummaries: InningsSummary[];
  loading: boolean;
  deliveriesError: string | null;
  socketState: SocketConnectionState;
  chatMessages: ChatMessage[];
  loadingChat: boolean;
  chatError: string | null;
  currentUser: AuthUser | null;
  onSendChatMessage: (content: string) => Promise<void>;
  onRequireLogin: () => void;
  onClose: () => void;
  onRefresh: (id: string) => void;
}

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase();
  }
  return `${parts[0][0] ?? ''}${parts[parts.length - 1][0] ?? ''}`.toUpperCase();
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
  commentaries,
  inningsSummaries,
  loading,
  deliveriesError,
  socketState,
  chatMessages,
  loadingChat,
  chatError,
  currentUser,
  onSendChatMessage,
  onRequireLogin,
  onClose,
  onRefresh,
}: MatchDetailsModalProps) {
  const [activeTab, setActiveTab] = useState<DetailTab>('summary');
  const [selectedInnings, setSelectedInnings] = useState<number | undefined>(undefined);
  const [wicketAlertsOn, setWicketAlertsOn] = useState(false);
  const [alertStatusNote, setAlertStatusNote] = useState<string | null>(null);

  useEffect(() => {
    setSelectedInnings(match?.currentInnings);
    setWicketAlertsOn(match ? isMatchWicketAlertEnabled(match.id) : false);
    setAlertStatusNote(null);
  }, [match?.id, match?.currentInnings]);

  const handleToggleWicketAlerts = async () => {
    if (!match) return;
    if (!isNotificationSupported()) {
      setAlertStatusNote('Browser notifications are not supported in this browser.');
      return;
    }
    if (wicketAlertsOn) {
      setMatchWicketAlertEnabled(match.id, false);
      setWicketAlertsOn(false);
      setAlertStatusNote(null);
      return;
    }
    const perm =
      getNotificationPermission() === 'granted'
        ? 'granted'
        : await requestNotificationPermission();
    if (perm === 'granted') {
      setMatchWicketAlertEnabled(match.id, true);
      setWicketAlertsOn(true);
      setAlertStatusNote(null);
    } else {
      setMatchWicketAlertEnabled(match.id, false);
      setWicketAlertsOn(false);
      setAlertStatusNote('Notification permission denied. Enable notifications in browser settings.');
    }
  };

  useEffect(() => {
    setActiveTab('summary');
  }, [match?.id]);

  if (!match) {
    return null;
  }

  const summary = deriveInningsSummary(match, deliveries, selectedInnings);
  const allSummaries = deriveAllInningsSummaries(match, deliveries);
  const topPerformer = deriveTopPerformer(match, allSummaries);
  const runsRequired =
    match.targetScore != null && match.status !== 'COMPLETED'
      ? Math.max(0, match.targetScore - match.teamBScore)
      : null;

  const formattedDate = new Date(match.createdAt).toLocaleDateString(undefined, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });

  const inningsDeliveriesDesc = [...deliveries]
    .filter((d) => d.innings === summary.innings)
    .reverse();

  const commentaryByDeliveryId = new Map(commentaries.map((c) => [c.deliveryId, c]));

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/85 p-3 backdrop-blur-sm sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="match-details-title"
    >
      <div className="max-h-[92vh] w-full max-w-5xl overflow-y-auto rounded-2xl border border-slate-800 bg-slate-900 shadow-2xl">
        {/* Top Header */}
        <div className="border-b border-slate-800 bg-slate-950/60 px-6 pt-5 pb-4">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
            <div className="flex flex-wrap items-center gap-2">
              <span>{formattedDate}</span>
              <span>•</span>
              <span className="font-semibold text-slate-300">{match.matchType}</span>
              <span>•</span>
              <span>{match.venue}</span>
            </div>

            <div className="flex items-center gap-2">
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
              <button
                type="button"
                onClick={() => void handleToggleWicketAlerts()}
                aria-pressed={wicketAlertsOn}
                className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
                  wicketAlertsOn
                    ? 'border-emerald-500/50 bg-emerald-500/15 text-emerald-300'
                    : 'border-slate-700 text-slate-300 hover:bg-slate-800 hover:text-white'
                }`}
                title={wicketAlertsOn ? 'Disable wicket push alerts' : 'Enable wicket push alerts'}
              >
                {wicketAlertsOn ? <Bell className="h-3.5 w-3.5" /> : <BellOff className="h-3.5 w-3.5" />}
                <span className="hidden sm:inline">Wickets</span>
              </button>
              <button
                type="button"
                onClick={() => onRefresh(match.id)}
                disabled={loading}
                className="rounded-lg border border-slate-700 p-1.5 text-slate-300 transition hover:bg-slate-800 hover:text-white disabled:opacity-50"
                title="Refresh match details"
              >
                <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
              </button>
              <button
                type="button"
                onClick={onClose}
                className="rounded-lg border border-slate-700 p-1.5 text-slate-300 transition hover:bg-slate-800 hover:text-white"
                aria-label="Close match details"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Centered Match Score Hero */}
          <h3 id="match-details-title" className="sr-only">
            {match.teamA} vs {match.teamB}
          </h3>
          <div className="mt-5 grid grid-cols-2 items-center gap-4 text-center sm:gap-8">
            <div className="flex flex-col items-center justify-center gap-2 sm:flex-row sm:justify-end sm:gap-5">
              <div className="flex flex-col items-center">
                <span className="flex h-11 w-14 items-center justify-center rounded-lg bg-gradient-to-br from-sky-500/20 to-indigo-500/20 text-sm font-bold text-sky-300 ring-1 ring-sky-500/30">
                  {getInitials(match.teamA)}
                </span>
                <span className="mt-1.5 text-sm font-semibold text-white">{match.teamA}</span>
              </div>
              <div className="text-center sm:text-right">
                <p className="font-mono text-2xl font-bold text-white">
                  {match.teamAScore}/{match.teamAWickets}
                </p>
                <p className="text-xs text-slate-400">({match.teamAOvers})</p>
              </div>
            </div>

            <div className="flex flex-col items-center justify-center gap-2 sm:flex-row sm:justify-start sm:gap-5">
              <div className="order-2 text-center sm:order-1 sm:text-left">
                <p className="font-mono text-2xl font-bold text-white">
                  {match.teamBScore}/{match.teamBWickets}
                </p>
                <p className="text-xs text-slate-400">({match.teamBOvers})</p>
              </div>
              <div className="order-1 flex flex-col items-center sm:order-2">
                <span className="flex h-11 w-14 items-center justify-center rounded-lg bg-gradient-to-br from-amber-500/20 to-emerald-500/20 text-sm font-bold text-amber-300 ring-1 ring-amber-500/30">
                  {getInitials(match.teamB)}
                </span>
                <span className="mt-1.5 text-sm font-semibold text-white">{match.teamB}</span>
              </div>
            </div>
          </div>

          {alertStatusNote && (
            <p className="mt-2 text-center text-xs text-amber-300">{alertStatusNote}</p>
          )}

          {/* Result / Target / Toss Subtitle */}
          <div className="mt-4 space-y-1 text-center">
            {match.status === 'COMPLETED' && match.result ? (
              <p className="text-sm font-semibold text-white">{match.result}</p>
            ) : match.targetScore != null ? (
              <p className="text-sm font-semibold text-sky-300">
                Target {match.targetScore} • {match.teamB} need {runsRequired}{' '}
                {runsRequired === 1 ? 'run' : 'runs'}
              </p>
            ) : null}

            <p className="text-xs text-slate-400">
              Innings {match.currentInnings}
              {match.tossWinner
                ? ` • ${match.tossWinner} won toss${
                    match.tossDecision ? ` (${match.tossDecision})` : ''
                  }`
                : ''}
            </p>
          </div>
        </div>

        {/* Underline Tabs: SUMMARY | SCORECARD | COMMENTARY | PREDICTIONS | FAN CHAT | ASK AI */}
        <div
          className="grid grid-cols-3 border-b border-slate-800 bg-slate-950/40 sm:grid-cols-6"
          role="tablist"
          aria-label="Match view tabs"
        >
          {(
            [
              { id: 'summary', label: 'SUMMARY' },
              { id: 'scorecard', label: 'SCORECARD' },
              { id: 'commentary', label: 'COMMENTARY' },
              { id: 'predictions', label: 'PREDICTIONS' },
              { id: 'chat', label: 'FAN CHAT' },
              { id: 'ask', label: 'ASK AI' },
            ] as const
          ).map((tab) => (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={activeTab === tab.id}
              onClick={() => setActiveTab(tab.id)}
              className={`border-b-2 py-3 text-center text-xs font-semibold tracking-wider transition sm:text-sm ${
                activeTab === tab.id
                  ? 'border-white bg-slate-800/40 text-white'
                  : 'border-transparent text-slate-400 hover:text-slate-200'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* Tab Body */}
        <div className="space-y-5 p-5 sm:p-6">
          {deliveriesError && (
            <div
              role="alert"
              className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200"
            >
              {deliveriesError}
            </div>
          )}

          {loading && deliveries.length === 0 && activeTab !== 'commentary' ? (
            <div className="flex items-center justify-center rounded-xl border border-slate-800 bg-slate-950/40 py-10">
              <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
              <span className="ml-2.5 text-sm text-slate-300">Loading match scorecard...</span>
            </div>
          ) : null}

          {/* SUMMARY TAB */}
          {activeTab === 'summary' && (
            <div className="space-y-5">
              {topPerformer && (
                <div className="flex items-center justify-between gap-4 rounded-xl bg-gradient-to-r from-sky-700/80 to-blue-800/70 px-5 py-4 text-white ring-1 ring-sky-400/30">
                  <div>
                    <p className="text-xs font-medium text-sky-100/90">{topPerformer.label}</p>
                    <p className="mt-0.5 text-base font-bold">
                      {topPerformer.name}{' '}
                      <span className="text-sm font-normal text-sky-100/90">
                        ({topPerformer.team}) • {topPerformer.statLine}
                      </span>
                    </p>
                  </div>
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-slate-950/40 text-sm font-bold text-white ring-2 ring-white/30">
                    {getInitials(topPerformer.name)}
                  </div>
                </div>
              )}

              {allSummaries.length === 0 ? (
                <div className="rounded-xl border border-dashed border-slate-800 bg-slate-950/40 px-4 py-8 text-center text-sm text-slate-400">
                  No deliveries recorded yet for this match.
                </div>
              ) : (
                allSummaries.map((innSummary) => {
                  const isTeamA = innSummary.innings % 2 === 1;
                  const teamScore = isTeamA ? match.teamAScore : match.teamBScore;
                  const teamWickets = isTeamA ? match.teamAWickets : match.teamBWickets;
                  const teamOvers = isTeamA ? match.teamAOvers : match.teamBOvers;
                  const aiSummary = inningsSummaries.find(
                    (s) => s.innings === innSummary.innings,
                  );

                  const topBatters = [...innSummary.batsmen]
                    .sort((a, b) => b.runs - a.runs || a.ballsFaced - b.ballsFaced)
                    .slice(0, 3);
                  const topBowlers = [...innSummary.bowlers]
                    .sort((a, b) => b.wickets - a.wickets || a.runsConceded - b.runsConceded)
                    .slice(0, 3);

                  const rowCount = Math.max(topBatters.length, topBowlers.length);

                  return (
                    <div
                      key={innSummary.innings}
                      className="rounded-xl border border-slate-800 bg-slate-950/50 p-4"
                    >
                      <div className="mb-4 flex items-center justify-center gap-2 text-sm font-semibold text-white">
                        <Trophy className="h-4 w-4 text-emerald-400" />
                        <span>
                          {innSummary.battingTeam} • {teamScore}/{teamWickets} ({teamOvers})
                        </span>
                      </div>

                      {aiSummary && (
                        <div className="mb-4 rounded-xl border border-emerald-500/25 bg-emerald-500/5 p-3.5">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <span className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-emerald-300">
                              <Sparkles className="h-3.5 w-3.5" />
                              Innings {aiSummary.innings} Summary
                            </span>
                            <span className="rounded-full bg-slate-900 px-2 py-0.5 text-[10px] font-semibold text-slate-300 ring-1 ring-slate-700">
                              {aiSummary.aiGenerated ? 'AI Summary' : 'Auto Summary'}
                            </span>
                          </div>
                          <p className="mt-2 text-xs leading-relaxed text-slate-200">
                            {aiSummary.summaryText}
                          </p>
                          {aiSummary.highlights.length > 0 && (
                            <ul className="mt-2.5 space-y-1.5">
                              {aiSummary.highlights.slice(0, 3).map((hl, hIdx) => (
                                <li
                                  key={hIdx}
                                  className="flex items-start gap-2 text-xs text-slate-300"
                                >
                                  <span className="mt-0.5 flex h-4 w-4 shrink-0 items-center justify-center rounded-full bg-emerald-500/20 text-[10px] font-bold text-emerald-300">
                                    {hIdx + 1}
                                  </span>
                                  <span>{hl}</span>
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>
                      )}

                      <div className="space-y-3">
                        {Array.from({ length: rowCount }).map((_, idx) => {
                          const batter = topBatters[idx];
                          const bowler = topBowlers[idx];
                          return (
                            <div
                              key={idx}
                              className="grid grid-cols-1 gap-3 border-t border-slate-800/60 pt-3 first:border-t-0 first:pt-0 sm:grid-cols-2"
                            >
                              {batter ? (
                                <div className="flex items-center gap-3">
                                  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-800 text-xs font-bold text-slate-200">
                                    {getInitials(batter.name)}
                                  </span>
                                  <div>
                                    <p className="text-sm font-medium text-white">
                                      {batter.name}
                                      {batter.isCurrent ? ' *' : ''}
                                    </p>
                                    <p className="text-xs text-slate-400">
                                      {batter.runs} ({batter.ballsFaced})
                                    </p>
                                  </div>
                                </div>
                              ) : (
                                <div />
                              )}

                              {bowler ? (
                                <div className="flex items-center justify-between gap-3 sm:justify-end">
                                  <div className="sm:text-right">
                                    <p className="text-sm font-medium text-white">
                                      {bowler.name}
                                      {bowler.isCurrent ? ' *' : ''}
                                    </p>
                                    <p className="text-xs text-slate-400">
                                      {bowler.wickets}/{bowler.runsConceded} ({bowler.overs})
                                    </p>
                                  </div>
                                  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-800 text-xs font-bold text-slate-200">
                                    {getInitials(bowler.name)}
                                  </span>
                                </div>
                              ) : (
                                <div />
                              )}
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          )}

          {/* SCORECARD TAB */}
          {activeTab === 'scorecard' && (
            <div className="space-y-4">
              {deliveries.length === 0 ? (
                <div className="rounded-xl border border-dashed border-slate-800 bg-slate-950/40 px-4 py-8 text-center text-sm text-slate-400">
                  No deliveries recorded yet for this match.
                </div>
              ) : (
                <div className="overflow-hidden rounded-xl border border-slate-800 bg-slate-950/60">
                  {/* Top Team / Innings Switcher */}
                  <div
                    className="grid border-b border-slate-800 bg-slate-950/80"
                    style={{
                      gridTemplateColumns: `repeat(${Math.max(1, summary.availableInnings.length)}, minmax(0, 1fr))`,
                    }}
                    role="tablist"
                    aria-label="Select innings scorecard"
                  >
                    {summary.availableInnings.map((inn) => {
                      const teamLabel = inn % 2 === 1 ? match.teamA : match.teamB;
                      const label =
                        summary.availableInnings.length > 2
                          ? `${teamLabel} (Inn ${inn})`
                          : teamLabel;
                      const active = summary.innings === inn;
                      return (
                        <button
                          key={inn}
                          type="button"
                          role="tab"
                          aria-selected={active}
                          onClick={() => setSelectedInnings(inn)}
                          className={`border-b-2 py-3 text-center text-xs font-semibold transition sm:text-sm ${
                            active
                              ? 'border-white bg-slate-900/60 text-white'
                              : 'border-transparent text-slate-400 hover:text-slate-200'
                          }`}
                        >
                          {label}
                        </button>
                      );
                    })}
                  </div>

                  {/* Batting Table */}
                  <div className="overflow-x-auto px-4 pt-3">
                    <table className="w-full text-left text-xs sm:text-sm">
                      <thead>
                        <tr className="border-b border-slate-800/80 text-xs text-slate-400">
                          <th className="pb-2.5 pr-3 font-medium">Batting</th>
                          <th className="pb-2.5 px-2 text-right font-medium">R</th>
                          <th className="pb-2.5 px-2 text-right font-medium">B</th>
                          <th className="pb-2.5 px-2 text-right font-medium">4s</th>
                          <th className="pb-2.5 px-2 text-right font-medium">6s</th>
                          <th className="pb-2.5 pl-2 text-right font-medium">S/R</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800/70">
                        {summary.batsmen.map((batter) => (
                          <tr key={batter.name}>
                            <td className="py-3 pr-3">
                              <div className="flex items-center gap-3">
                                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-800 text-xs font-bold text-slate-200">
                                  {getInitials(batter.name)}
                                </span>
                                <div>
                                  <span className="font-semibold text-white">
                                    {batter.name}
                                    {getPlayerRoleSuffix(summary.battingTeam, batter.name) && (
                                      <span className="font-normal text-slate-400">
                                        {getPlayerRoleSuffix(summary.battingTeam, batter.name)}
                                      </span>
                                    )}
                                    {batter.isCurrent ? ' *' : ''}
                                  </span>
                                  <span className="block text-[11px] text-slate-400">
                                    {batter.isOut
                                      ? batter.dismissalText ?? `out (${batter.wicketType ?? 'WICKET'})`
                                      : 'not out'}
                                  </span>
                                </div>
                              </div>
                            </td>
                            <td className="px-2 py-3 text-right font-mono font-bold text-white">
                              {batter.runs}
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {batter.ballsFaced}
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {batter.fours}
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {batter.sixes}
                            </td>
                            <td className="py-3 pl-2 text-right font-mono text-slate-300">
                              {batter.strikeRate.toFixed(2)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  {/* Extras & Total Runs Rows */}
                  <div className="divide-y divide-slate-800/70 border-t border-slate-800/80 px-4 text-xs sm:text-sm">
                    <div className="flex items-center justify-between py-3">
                      <span className="text-slate-300">Extras</span>
                      <span className="font-mono text-slate-200">
                        <strong className="font-bold text-white">{summary.extras.total}</strong>{' '}
                        <span className="text-xs text-slate-400">
                          (W {summary.extras.wides}, NB {summary.extras.noBalls}, B{' '}
                          {summary.extras.byes}, LB {summary.extras.legByes})
                        </span>
                      </span>
                    </div>
                    <div className="flex items-center justify-between py-3">
                      <span className="text-slate-300">Total runs</span>
                      <span className="font-mono text-slate-200">
                        <strong className="font-bold text-white">{summary.totalRuns}</strong>{' '}
                        <span className="text-xs text-slate-400">
                          ({summary.totalWickets} wkts, {summary.totalOvers} ov)
                        </span>
                      </span>
                    </div>
                  </div>

                  {/* Yet to Bat */}
                  {summary.yetToBat.length > 0 && (
                    <div className="border-t border-slate-800/80 px-4 py-3.5">
                      <h4 className="text-xs font-semibold text-white">Yet to bat</h4>
                      <p className="mt-1.5 text-xs leading-relaxed text-slate-400">
                        {summary.yetToBat
                          .map((p) => `${p}${getPlayerRoleSuffix(summary.battingTeam, p)}`)
                          .join(', ')}
                      </p>
                    </div>
                  )}

                  {/* Fall of Wickets */}
                  {summary.fallOfWickets.length > 0 && (
                    <div className="border-t border-slate-800/80 px-4 py-3.5">
                      <h4 className="text-xs font-semibold text-white">Fall of wickets</h4>
                      <p className="mt-1.5 text-xs leading-relaxed text-slate-400">
                        {summary.fallOfWickets.map((fow, idx) => (
                          <span key={fow.wicketNumber}>
                            {idx > 0 && ' · '}
                            <strong className="font-semibold text-slate-200">
                              {fow.score}/{fow.wicketNumber}
                            </strong>{' '}
                            ({fow.batsman}, {fow.overLabel})
                          </span>
                        ))}
                      </p>
                    </div>
                  )}

                  {/* Bowling Table */}
                  <div className="overflow-x-auto border-t border-slate-800/80 px-4 pt-3 pb-2">
                    <table className="w-full text-left text-xs sm:text-sm">
                      <thead>
                        <tr className="border-b border-slate-800/80 text-xs text-slate-400">
                          <th className="pb-2.5 pr-3 font-medium">Bowling</th>
                          <th className="pb-2.5 px-2 text-right font-medium">O</th>
                          <th className="pb-2.5 px-2 text-right font-medium">M</th>
                          <th className="pb-2.5 px-2 text-right font-medium">R</th>
                          <th className="pb-2.5 px-2 text-right font-medium">W</th>
                          <th className="pb-2.5 pl-2 text-right font-medium">Econ</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800/70">
                        {summary.bowlers.map((bowler) => (
                          <tr key={bowler.name}>
                            <td className="py-3 pr-3">
                              <div className="flex items-center gap-3">
                                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-slate-800 text-xs font-bold text-slate-200">
                                  {getInitials(bowler.name)}
                                </span>
                                <span className="font-medium text-white">
                                  {bowler.name}
                                  {getPlayerRoleSuffix(summary.bowlingTeam, bowler.name) && (
                                    <span className="font-normal text-slate-400">
                                      {getPlayerRoleSuffix(summary.bowlingTeam, bowler.name)}
                                    </span>
                                  )}
                                  {bowler.isCurrent ? ' *' : ''}
                                </span>
                              </div>
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {bowler.overs}
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {bowler.maidens}
                            </td>
                            <td className="px-2 py-3 text-right font-mono text-slate-300">
                              {bowler.runsConceded}
                            </td>
                            <td className="px-2 py-3 text-right font-mono font-bold text-white">
                              {bowler.wickets}
                            </td>
                            <td className="py-3 pl-2 text-right font-mono text-slate-300">
                              {bowler.economy.toFixed(2)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* COMMENTARY TAB */}
          {activeTab === 'commentary' && (
            <section className="rounded-xl border border-slate-800 bg-slate-950/50 p-4">
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <h4 className="text-sm font-semibold text-white">
                  Ball-by-Ball Commentary (Innings {summary.innings})
                </h4>
                {summary.availableInnings.length > 1 && (
                  <div className="flex gap-1.5">
                    {summary.availableInnings.map((inn) => (
                      <button
                        key={inn}
                        type="button"
                        onClick={() => setSelectedInnings(inn)}
                        className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold transition ${
                          summary.innings === inn
                            ? 'bg-emerald-500 text-slate-950'
                            : 'border border-slate-800 bg-slate-950 text-slate-300 hover:text-white'
                        }`}
                      >
                        Inn {inn}
                      </button>
                    ))}
                  </div>
                )}
              </div>

              {inningsDeliveriesDesc.length === 0 ? (
                <p className="py-8 text-center text-xs text-slate-500">
                  No ball-by-ball commentary recorded yet.
                </p>
              ) : (
                <ul className="max-h-80 space-y-2 overflow-y-auto pr-1">
                  {inningsDeliveriesDesc.map((d) => {
                    const badge = formatDeliveryBadge(d);
                    const liveComm = commentaryByDeliveryId.get(d.id);
                    return (
                      <li
                        key={d.id}
                        className="flex items-start gap-3 rounded-lg border border-slate-800/70 bg-slate-900/60 px-3 py-2.5 text-xs"
                      >
                        <span className="mt-0.5 w-10 shrink-0 font-mono text-slate-400">
                          {d.overNumber}.{d.ballNumber}
                        </span>
                        <span
                          className={`inline-flex h-6 min-w-8 shrink-0 items-center justify-center rounded-md px-1.5 font-mono text-xs font-bold ring-1 ${badge.style}`}
                        >
                          {badge.label}
                        </span>
                        <div className="min-w-0 flex-1 space-y-1">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <p className="font-medium text-slate-200">
                              {d.bowler} to {d.batsman}
                            </p>
                            {liveComm && (
                              <span
                                className={`inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[10px] font-semibold ${
                                  liveComm.aiGenerated
                                    ? 'bg-emerald-500/15 text-emerald-300'
                                    : 'bg-slate-800 text-slate-400'
                                }`}
                              >
                                {liveComm.aiGenerated && <Sparkles className="h-2.5 w-2.5" />}
                                {liveComm.aiGenerated ? 'AI Commentary' : 'Fallback'}
                              </span>
                            )}
                          </div>
                          {liveComm ? (
                            <p className="text-slate-300">{liveComm.commentaryText}</p>
                          ) : d.commentary ? (
                            <p className="text-slate-400">{d.commentary}</p>
                          ) : null}
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>
          )}

          {/* PREDICTIONS TAB */}
          {activeTab === 'predictions' && <PredictionsPanel match={match} />}

          {/* FAN CHAT TAB */}
          {activeTab === 'chat' && (
            <FanChat
              messages={chatMessages}
              loading={loadingChat}
              error={chatError}
              socketState={socketState}
              currentUser={currentUser}
              onSendMessage={onSendChatMessage}
              onRequireLogin={onRequireLogin}
            />
          )}

          {/* ASK AI TAB */}
          {activeTab === 'ask' && <AskMatchPanel matchId={match.id} />}
        </div>
      </div>
    </div>
  );
}
