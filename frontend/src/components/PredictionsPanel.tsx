import { useCallback, useEffect, useState } from 'react';
import {
  Award,
  CheckCircle2,
  Clock,
  Flame,
  Loader2,
  Lock,
  Send,
  Target,
  Trophy,
  Zap,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import {
  getMatchLeaderboard,
  getMyMatchPredictions,
  getPredictionOptions,
  submitPrediction,
} from '../services/predictionApi';
import type { Match } from '../types/match';
import type {
  LeaderboardEntry,
  Prediction,
  PredictionCategory,
  PredictionOptions,
  PredictionStatus,
  SubmitPredictionRequest,
} from '../types/prediction';

interface PredictionsPanelProps {
  match: Match;
}

type PredictionScopeTab = 'next_ball' | 'next_over' | 'innings' | 'match';

const CATEGORY_LABELS: Record<PredictionCategory, string> = {
  MATCH_WINNER: 'Match Winner',
  TOP_BATSMAN: 'Top-Scoring Batsman',
  HIGHEST_WICKET_TAKER: 'Highest Wicket-Taker',
  TOTAL_MATCH_RUNS: 'Total Match Runs',
  NEXT_BALL_RUNS: 'Next Ball Runs',
  NEXT_BALL_WICKET: 'Wicket on Next Ball',
  NEXT_BALL_BOUNDARY: 'Boundary on Next Ball',
  NEXT_BALL_SIX: 'Six on Next Ball',
  NEXT_OVER_RUNS: 'Next Over Total Runs',
  NEXT_OVER_SIX: 'Six in Next Over',
  NEXT_OVER_FOUR: 'Four in Next Over',
  NEXT_OVER_WICKET: 'Wicket in Next Over',
  NEXT_OVER_WICKET_COUNT: 'Wickets in Next Over',
  NEXT_OVER_EXTRAS: 'Extras in Next Over',
  INNINGS_POWERPLAY_RUNS: 'Powerplay Total Runs',
  INNINGS_TOTAL_RUNS: 'Innings Total Runs',
  INNINGS_TOTAL_WICKETS: 'Innings Total Wickets',
};

const STATUS_BADGE: Record<PredictionStatus, string> = {
  PENDING: 'bg-amber-500/15 text-amber-300 ring-amber-500/30',
  WON: 'bg-emerald-500/15 text-emerald-300 ring-emerald-500/30',
  PARTIAL: 'bg-sky-500/15 text-sky-300 ring-sky-500/30',
  LOST: 'bg-rose-500/15 text-rose-300 ring-rose-500/30',
  VOID: 'bg-slate-500/15 text-slate-300 ring-slate-500/30',
};

function formatTargetLabel(pred: Prediction): string {
  if (pred.targetSequenceNumber != null) {
    return `Ball #${pred.targetSequenceNumber}`;
  }
  if (pred.targetOverNumber != null) {
    return `Innings ${pred.targetInnings ?? 1} • Over ${pred.targetOverNumber + 1}`;
  }
  if (pred.targetInnings != null) {
    return `Innings ${pred.targetInnings}`;
  }
  return 'Full Match';
}

export function PredictionsPanel({ match }: PredictionsPanelProps) {
  const { user } = useAuth();
  const [scopeTab, setScopeTab] = useState<PredictionScopeTab>(
    match.status === 'LIVE' ? 'next_ball' : 'match',
  );
  const [options, setOptions] = useState<PredictionOptions | null>(null);
  const [myPredictions, setMyPredictions] = useState<Prediction[]>([]);
  const [matchLeaderboard, setMatchLeaderboard] = useState<LeaderboardEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [submittingCategory, setSubmittingCategory] = useState<PredictionCategory | null>(null);
  const [submitMessage, setSubmitMessage] = useState<string | null>(null);

  // Match-level picks
  const [winnerPick, setWinnerPick] = useState('');
  const [batsmanPick, setBatsmanPick] = useState('');
  const [bowlerPick, setBowlerPick] = useState('');
  const [totalRunsPick, setTotalRunsPick] = useState('');

  // Next-ball picks
  const [nextBallRuns, setNextBallRuns] = useState('1');

  // Next-over picks
  const [nextOverRuns, setNextOverRuns] = useState('6-10');
  const [nextOverExtras, setNextOverExtras] = useState('0');

  // Innings picks
  const [powerplayRuns, setPowerplayRuns] = useState('');
  const [inningsRuns, setInningsRuns] = useState('');
  const [inningsWickets, setInningsWickets] = useState('');

  const loadData = useCallback(
    async (silent = false) => {
      if (!silent) {
        setLoading(true);
      }
      setError(null);
      try {
        const [opts, leaderboard] = await Promise.all([
          getPredictionOptions(match.id),
          getMatchLeaderboard(match.id, 0, 5),
        ]);
        setOptions(opts);
        setMatchLeaderboard(leaderboard.content);

        if (user) {
          const mine = await getMyMatchPredictions(match.id);
          setMyPredictions(mine);
        } else {
          setMyPredictions([]);
        }
      } catch (err) {
        if (!silent) {
          setError(err instanceof Error ? err.message : 'Unable to load predictions.');
        }
      } finally {
        if (!silent) {
          setLoading(false);
        }
      }
    },
    [match.id, user],
  );

  useEffect(() => {
    void loadData(false);
  }, [loadData]);

  // Refresh options, settled results, and leaderboard when live match state updates
  useEffect(() => {
    void loadData(true);
  }, [
    loadData,
    match.status,
    match.currentInnings,
    match.teamAScore,
    match.teamBScore,
    match.teamAOvers,
    match.teamBOvers,
  ]);

  const isMatchLocked = options?.predictionsLocked ?? match.status !== 'UPCOMING';
  const isLiveOrUpcoming = match.status === 'UPCOMING' || match.status === 'LIVE';
  const isFan = user?.role === 'FAN';

  const hasSubmittedForCurrentTarget = (category: PredictionCategory): boolean => {
    return myPredictions.some((p) => {
      if (p.category !== category) return false;
      if (p.targetSequenceNumber != null) {
        return p.targetSequenceNumber === options?.nextPredictableSequence;
      }
      if (p.targetOverNumber != null) {
        return (
          p.targetOverNumber === options?.nextPredictableOver &&
          p.targetInnings === options?.nextPredictableOverInnings
        );
      }
      if (p.targetInnings != null) {
        return p.targetInnings === options?.nextPredictableInnings;
      }
      return true;
    });
  };

  const handleSubmit = async (payload: SubmitPredictionRequest) => {
    const trimmed = payload.predictedValue.trim();
    if (!trimmed) {
      setError('Please select or enter a prediction value first.');
      return;
    }

    setSubmittingCategory(payload.category);
    setError(null);
    setSubmitMessage(null);
    try {
      const created = await submitPrediction(match.id, { ...payload, predictedValue: trimmed });
      setMyPredictions((prev) => [created, ...prev]);
      setSubmitMessage(
        `Locked ${CATEGORY_LABELS[payload.category]} (${formatTargetLabel(created)}): ${created.predictedValue}`,
      );
      const leaderboard = await getMatchLeaderboard(match.id, 0, 5);
      setMatchLeaderboard(leaderboard.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit prediction.');
    } finally {
      setSubmittingCategory(null);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center gap-2 py-12 text-sm text-slate-400">
        <Loader2 className="h-4 w-4 animate-spin text-emerald-400" />
        Loading match predictions...
      </div>
    );
  }

  const pts = options?.pointsConfig ?? {};
  const totalEarnedHere = myPredictions.reduce((sum, p) => sum + p.pointsAwarded, 0);

  return (
    <div className="space-y-5">
      {/* Header Summary Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-800 bg-slate-950/60 px-4 py-3 text-xs">
        <div className="flex items-center gap-2 text-slate-200">
          {isLiveOrUpcoming ? (
            <>
              <Clock className="h-4 w-4 text-emerald-400" />
              <span>
                {match.status === 'LIVE'
                  ? `Live Ball #${options?.nextPredictableSequence ?? '-'} • Over ${
                      options?.nextPredictableOver != null ? options.nextPredictableOver + 1 : '-'
                    }`
                  : 'Pre-match & live predictions open'}
              </span>
            </>
          ) : (
            <>
              <Lock className="h-4 w-4 text-amber-400" />
              <span>Match {match.status.toLowerCase()} — all prediction windows closed.</span>
            </>
          )}
        </div>
        {user && (
          <span className="rounded-full bg-emerald-500/15 px-3 py-1 font-mono font-semibold text-emerald-300 ring-1 ring-emerald-500/30">
            Earned: {totalEarnedHere} pts ({myPredictions.length} picks)
          </span>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-xs text-rose-200"
        >
          {error}
        </div>
      )}

      {submitMessage && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-xs text-emerald-200">
          <CheckCircle2 className="h-4 w-4 text-emerald-400" />
          {submitMessage}
        </div>
      )}

      {!user && (
        <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-300">
          Sign in with a <strong>FAN</strong> account to submit ball-by-ball, over, and match predictions.
        </div>
      )}

      {user && user.role !== 'FAN' && (
        <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-300">
          Predictions are reserved for <strong>FAN</strong> accounts. Signed in as {user.role}.
        </div>
      )}

      {/* Scope Sub-Tabs */}
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-4" role="tablist" aria-label="Prediction categories">
        {(
          [
            { id: 'next_ball', label: 'Next Ball' },
            { id: 'next_over', label: 'Next Over' },
            { id: 'innings', label: 'Innings' },
            { id: 'match', label: 'Full Match' },
          ] as const
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            role="tab"
            aria-selected={scopeTab === tab.id}
            onClick={() => setScopeTab(tab.id)}
            className={`rounded-xl border px-3 py-2 text-xs font-semibold transition ${
              scopeTab === tab.id
                ? 'border-emerald-500 bg-emerald-500/20 text-emerald-200'
                : 'border-slate-800 bg-slate-900/70 text-slate-400 hover:text-white'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* NEXT BALL SECTION */}
      {scopeTab === 'next_ball' && (
        <div className="space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-300">
            <span className="flex items-center gap-1.5 font-semibold text-white">
              <Zap className="h-4 w-4 text-amber-400" />
              Next Delivery {options?.nextPredictableSequence ? `(#${options.nextPredictableSequence})` : ''}
            </span>
            <span className="text-slate-400">Locks automatically when delivery is recorded</span>
          </div>

          {isFan && isLiveOrUpcoming && options?.nextPredictableSequence != null ? (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Runs on Next Ball ({pts.NEXT_BALL_RUNS ?? 25} pts)
                </h4>
                <div className="mt-3 grid grid-cols-6 gap-1.5">
                  {['0', '1', '2', '3', '4', '6'].map((r) => (
                    <button
                      key={r}
                      type="button"
                      disabled={hasSubmittedForCurrentTarget('NEXT_BALL_RUNS')}
                      onClick={() => setNextBallRuns(r)}
                      className={`rounded-lg border py-2 text-xs font-bold transition ${
                        nextBallRuns === r
                          ? 'border-emerald-500 bg-emerald-500/20 text-emerald-200'
                          : 'border-slate-700 bg-slate-900 text-slate-300'
                      } disabled:opacity-50`}
                    >
                      {r}
                    </button>
                  ))}
                </div>
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('NEXT_BALL_RUNS') ||
                    submittingCategory === 'NEXT_BALL_RUNS'
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'NEXT_BALL_RUNS',
                      predictedValue: nextBallRuns,
                      targetSequenceNumber: options.nextPredictableSequence ?? undefined,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('NEXT_BALL_RUNS') ? 'Locked' : 'Predict Runs'}
                </button>
              </div>

              {(
                [
                  {
                    cat: 'NEXT_BALL_WICKET' as const,
                    title: `Wicket on Next Ball (${pts.NEXT_BALL_WICKET ?? 30} pts)`,
                  },
                  {
                    cat: 'NEXT_BALL_BOUNDARY' as const,
                    title: `Boundary (4 or 6) (${pts.NEXT_BALL_BOUNDARY ?? 20} pts)`,
                  },
                  {
                    cat: 'NEXT_BALL_SIX' as const,
                    title: `Six on Next Ball (${pts.NEXT_BALL_SIX ?? 30} pts)`,
                  },
                ]
              ).map((item) => {
                const locked = hasSubmittedForCurrentTarget(item.cat);
                return (
                  <div key={item.cat} className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                    <h4 className="text-xs font-semibold text-slate-200">{item.title}</h4>
                    <div className="mt-3 flex gap-2">
                      {(['YES', 'NO'] as const).map((ans) => (
                        <button
                          key={ans}
                          type="button"
                          disabled={locked || submittingCategory === item.cat}
                          onClick={() =>
                            void handleSubmit({
                              category: item.cat,
                              predictedValue: ans,
                              targetSequenceNumber: options.nextPredictableSequence ?? undefined,
                            })
                          }
                          className="flex-1 rounded-lg border border-slate-700 bg-slate-900 py-2 text-xs font-semibold text-slate-200 transition hover:border-emerald-500/60 hover:bg-emerald-500/15 disabled:opacity-50"
                        >
                          {ans}
                        </button>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          ) : (
            <p className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
              Next-ball predictions are unavailable{!isFan && user ? ' for your role' : ''}.
            </p>
          )}
        </div>
      )}

      {/* NEXT OVER SECTION */}
      {scopeTab === 'next_over' && (
        <div className="space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-300">
            <span className="flex items-center gap-1.5 font-semibold text-white">
              <Flame className="h-4 w-4 text-orange-400" />
              Next Over{' '}
              {options?.nextPredictableOver != null
                ? `(Innings ${options.nextPredictableOverInnings} • Over ${options.nextPredictableOver + 1})`
                : ''}
            </span>
            <span className="text-slate-400">Locks on the first delivery of that over</span>
          </div>

          {isFan && isLiveOrUpcoming && options?.nextPredictableOver != null ? (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {/* Total Runs in Over */}
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Over Runs ({pts.NEXT_OVER_RUNS_EXACT ?? 35} exact / {pts.NEXT_OVER_RUNS_RANGE ?? 20} range)
                </h4>
                <div className="mt-2.5 flex flex-wrap gap-1.5">
                  {['0-5', '6-10', '11-15', '16+'].map((range) => (
                    <button
                      key={range}
                      type="button"
                      disabled={hasSubmittedForCurrentTarget('NEXT_OVER_RUNS')}
                      onClick={() => setNextOverRuns(range)}
                      className={`rounded-lg border px-2.5 py-1.5 text-xs font-semibold ${
                        nextOverRuns === range
                          ? 'border-emerald-500 bg-emerald-500/20 text-emerald-200'
                          : 'border-slate-700 bg-slate-900 text-slate-300'
                      } disabled:opacity-50`}
                    >
                      {range}
                    </button>
                  ))}
                </div>
                <input
                  type="text"
                  disabled={hasSubmittedForCurrentTarget('NEXT_OVER_RUNS')}
                  value={nextOverRuns}
                  onChange={(e) => setNextOverRuns(e.target.value)}
                  placeholder="Exact (e.g. 9) or range (6-10)"
                  className="mt-2 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('NEXT_OVER_RUNS') ||
                    submittingCategory === 'NEXT_OVER_RUNS'
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'NEXT_OVER_RUNS',
                      predictedValue: nextOverRuns,
                      targetInnings: options.nextPredictableOverInnings ?? undefined,
                      targetOverNumber: options.nextPredictableOver ?? undefined,
                    })
                  }
                  className="mt-2.5 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('NEXT_OVER_RUNS') ? 'Locked' : 'Predict Over Runs'}
                </button>
              </div>

              {/* Extras in Over */}
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Over Extras ({pts.NEXT_OVER_EXTRAS_EXACT ?? 25} exact / {pts.NEXT_OVER_EXTRAS_RANGE ?? 15} range)
                </h4>
                <div className="mt-2.5 flex gap-1.5">
                  {['0', '1-2', '3+'].map((ex) => (
                    <button
                      key={ex}
                      type="button"
                      disabled={hasSubmittedForCurrentTarget('NEXT_OVER_EXTRAS')}
                      onClick={() => setNextOverExtras(ex)}
                      className={`flex-1 rounded-lg border py-1.5 text-xs font-semibold ${
                        nextOverExtras === ex
                          ? 'border-emerald-500 bg-emerald-500/20 text-emerald-200'
                          : 'border-slate-700 bg-slate-900 text-slate-300'
                      } disabled:opacity-50`}
                    >
                      {ex}
                    </button>
                  ))}
                </div>
                <input
                  type="text"
                  disabled={hasSubmittedForCurrentTarget('NEXT_OVER_EXTRAS')}
                  value={nextOverExtras}
                  onChange={(e) => setNextOverExtras(e.target.value)}
                  placeholder="Exact extras (e.g. 1) or range"
                  className="mt-2 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('NEXT_OVER_EXTRAS') ||
                    submittingCategory === 'NEXT_OVER_EXTRAS'
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'NEXT_OVER_EXTRAS',
                      predictedValue: nextOverExtras,
                      targetInnings: options.nextPredictableOverInnings ?? undefined,
                      targetOverNumber: options.nextPredictableOver ?? undefined,
                    })
                  }
                  className="mt-2.5 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('NEXT_OVER_EXTRAS') ? 'Locked' : 'Predict Extras'}
                </button>
              </div>

              {/* Wickets Count 0, 1, 2+ */}
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Wickets in Over ({pts.NEXT_OVER_WICKET_COUNT ?? 25} pts)
                </h4>
                <div className="mt-3 flex gap-2">
                  {['0', '1', '2+'].map((cnt) => (
                    <button
                      key={cnt}
                      type="button"
                      disabled={
                        hasSubmittedForCurrentTarget('NEXT_OVER_WICKET_COUNT') ||
                        submittingCategory === 'NEXT_OVER_WICKET_COUNT'
                      }
                      onClick={() =>
                        void handleSubmit({
                          category: 'NEXT_OVER_WICKET_COUNT',
                          predictedValue: cnt,
                          targetInnings: options.nextPredictableOverInnings ?? undefined,
                          targetOverNumber: options.nextPredictableOver ?? undefined,
                        })
                      }
                      className="flex-1 rounded-lg border border-slate-700 bg-slate-900 py-2 text-xs font-semibold text-slate-200 hover:border-emerald-500/60 hover:bg-emerald-500/15 disabled:opacity-50"
                    >
                      {cnt}
                    </button>
                  ))}
                </div>
              </div>

              {/* Yes/No Over Props */}
              {(
                [
                  { cat: 'NEXT_OVER_SIX' as const, title: `Six in Over (${pts.NEXT_OVER_SIX ?? 20} pts)` },
                  { cat: 'NEXT_OVER_FOUR' as const, title: `Four in Over (${pts.NEXT_OVER_FOUR ?? 15} pts)` },
                  {
                    cat: 'NEXT_OVER_WICKET' as const,
                    title: `At Least 1 Wicket (${pts.NEXT_OVER_WICKET ?? 20} pts)`,
                  },
                ]
              ).map((item) => {
                const locked = hasSubmittedForCurrentTarget(item.cat);
                return (
                  <div key={item.cat} className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                    <h4 className="text-xs font-semibold text-slate-200">{item.title}</h4>
                    <div className="mt-3 flex gap-2">
                      {(['YES', 'NO'] as const).map((ans) => (
                        <button
                          key={ans}
                          type="button"
                          disabled={locked || submittingCategory === item.cat}
                          onClick={() =>
                            void handleSubmit({
                              category: item.cat,
                              predictedValue: ans,
                              targetInnings: options.nextPredictableOverInnings ?? undefined,
                              targetOverNumber: options.nextPredictableOver ?? undefined,
                            })
                          }
                          className="flex-1 rounded-lg border border-slate-700 bg-slate-900 py-2 text-xs font-semibold text-slate-200 hover:border-emerald-500/60 hover:bg-emerald-500/15 disabled:opacity-50"
                        >
                          {ans}
                        </button>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          ) : (
            <p className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
              No upcoming over available for prediction.
            </p>
          )}
        </div>
      )}

      {/* INNINGS SECTION */}
      {scopeTab === 'innings' && (
        <div className="space-y-4">
          <div className="flex items-center justify-between text-xs text-slate-300">
            <span className="flex items-center gap-1.5 font-semibold text-white">
              <Target className="h-4 w-4 text-sky-400" />
              Innings Predictions{' '}
              {options?.nextPredictableInnings != null
                ? `(Innings ${options.nextPredictableInnings} • Powerplay ${options.powerplayOvers} overs)`
                : '(Locked once innings begins)'}
            </span>
          </div>

          {isFan && isLiveOrUpcoming && options?.nextPredictableInnings != null ? (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Powerplay Runs ({pts.INNINGS_POWERPLAY_RUNS_EXACT ?? 45} exact /{' '}
                  {pts.INNINGS_POWERPLAY_RUNS_CLOSE ?? 25} close)
                </h4>
                <input
                  type="text"
                  disabled={hasSubmittedForCurrentTarget('INNINGS_POWERPLAY_RUNS')}
                  value={powerplayRuns}
                  onChange={(e) => setPowerplayRuns(e.target.value)}
                  placeholder="e.g. 48 or 45-55"
                  className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('INNINGS_POWERPLAY_RUNS') ||
                    submittingCategory === 'INNINGS_POWERPLAY_RUNS' ||
                    !powerplayRuns
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'INNINGS_POWERPLAY_RUNS',
                      predictedValue: powerplayRuns,
                      targetInnings: options.nextPredictableInnings ?? undefined,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('INNINGS_POWERPLAY_RUNS') ? 'Locked' : 'Submit'}
                </button>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Innings Total Runs ({pts.INNINGS_TOTAL_RUNS_EXACT ?? 60} exact /{' '}
                  {pts.INNINGS_TOTAL_RUNS_CLOSE ?? 30} close)
                </h4>
                <input
                  type="text"
                  disabled={hasSubmittedForCurrentTarget('INNINGS_TOTAL_RUNS')}
                  value={inningsRuns}
                  onChange={(e) => setInningsRuns(e.target.value)}
                  placeholder="e.g. 175 or 165-180"
                  className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('INNINGS_TOTAL_RUNS') ||
                    submittingCategory === 'INNINGS_TOTAL_RUNS' ||
                    !inningsRuns
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'INNINGS_TOTAL_RUNS',
                      predictedValue: inningsRuns,
                      targetInnings: options.nextPredictableInnings ?? undefined,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('INNINGS_TOTAL_RUNS') ? 'Locked' : 'Submit'}
                </button>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="text-xs font-semibold text-slate-200">
                  Innings Wickets ({pts.INNINGS_TOTAL_WICKETS ?? 35} pts)
                </h4>
                <input
                  type="number"
                  min={0}
                  max={10}
                  disabled={hasSubmittedForCurrentTarget('INNINGS_TOTAL_WICKETS')}
                  value={inningsWickets}
                  onChange={(e) => setInningsWickets(e.target.value)}
                  placeholder="0 - 10"
                  className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('INNINGS_TOTAL_WICKETS') ||
                    submittingCategory === 'INNINGS_TOTAL_WICKETS' ||
                    !inningsWickets
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'INNINGS_TOTAL_WICKETS',
                      predictedValue: inningsWickets,
                      targetInnings: options.nextPredictableInnings ?? undefined,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('INNINGS_TOTAL_WICKETS') ? 'Locked' : 'Submit'}
                </button>
              </div>
            </div>
          ) : (
            <p className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
              Innings predictions are locked once the innings has started.
            </p>
          )}
        </div>
      )}

      {/* FULL MATCH SECTION */}
      {scopeTab === 'match' && (
        <div className="space-y-4">
          {isFan && !isMatchLocked ? (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                  <Trophy className="h-3.5 w-3.5 text-emerald-400" />
                  Match Winner ({pts.MATCH_WINNER ?? 50} pts)
                </h4>
                <div className="mt-3 flex gap-2">
                  {[match.teamA, match.teamB].map((team) => (
                    <button
                      key={team}
                      type="button"
                      disabled={hasSubmittedForCurrentTarget('MATCH_WINNER')}
                      onClick={() => setWinnerPick(team)}
                      className={`flex-1 rounded-lg border px-3 py-2 text-xs font-semibold transition ${
                        winnerPick === team
                          ? 'border-emerald-500 bg-emerald-500/20 text-emerald-200'
                          : 'border-slate-700 bg-slate-900 text-slate-300'
                      } disabled:opacity-50`}
                    >
                      {team}
                    </button>
                  ))}
                </div>
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('MATCH_WINNER') ||
                    submittingCategory === 'MATCH_WINNER' ||
                    !winnerPick
                  }
                  onClick={() =>
                    void handleSubmit({ category: 'MATCH_WINNER', predictedValue: winnerPick })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('MATCH_WINNER') ? 'Submitted' : 'Lock Winner Pick'}
                </button>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                  <Target className="h-3.5 w-3.5 text-sky-400" />
                  Total Match Runs (up to {pts.TOTAL_MATCH_RUNS ?? 60} pts)
                </h4>
                <input
                  type="number"
                  min={0}
                  max={5000}
                  disabled={hasSubmittedForCurrentTarget('TOTAL_MATCH_RUNS')}
                  value={totalRunsPick}
                  onChange={(e) => setTotalRunsPick(e.target.value)}
                  placeholder="e.g. 340"
                  className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                />
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('TOTAL_MATCH_RUNS') ||
                    submittingCategory === 'TOTAL_MATCH_RUNS' ||
                    !totalRunsPick
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'TOTAL_MATCH_RUNS',
                      predictedValue: totalRunsPick,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('TOTAL_MATCH_RUNS')
                    ? 'Submitted'
                    : 'Lock Total Runs'}
                </button>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                  <Award className="h-3.5 w-3.5 text-amber-400" />
                  Top Batsman ({pts.TOP_BATSMAN ?? 40} pts)
                </h4>
                {options && options.players.length > 0 ? (
                  <select
                    disabled={hasSubmittedForCurrentTarget('TOP_BATSMAN')}
                    value={batsmanPick}
                    onChange={(e) => setBatsmanPick(e.target.value)}
                    className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                  >
                    <option value="">Select batsman...</option>
                    {options.players.map((player) => (
                      <option key={player} value={player}>
                        {player}
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    type="text"
                    disabled={hasSubmittedForCurrentTarget('TOP_BATSMAN')}
                    value={batsmanPick}
                    onChange={(e) => setBatsmanPick(e.target.value)}
                    placeholder="Enter batsman name"
                    className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                  />
                )}
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('TOP_BATSMAN') ||
                    submittingCategory === 'TOP_BATSMAN' ||
                    !batsmanPick
                  }
                  onClick={() =>
                    void handleSubmit({ category: 'TOP_BATSMAN', predictedValue: batsmanPick })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('TOP_BATSMAN') ? 'Submitted' : 'Lock Top Batsman'}
                </button>
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
                <h4 className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                  <Award className="h-3.5 w-3.5 text-rose-400" />
                  Highest Wicket-Taker ({pts.HIGHEST_WICKET_TAKER ?? 40} pts)
                </h4>
                {options && options.players.length > 0 ? (
                  <select
                    disabled={hasSubmittedForCurrentTarget('HIGHEST_WICKET_TAKER')}
                    value={bowlerPick}
                    onChange={(e) => setBowlerPick(e.target.value)}
                    className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                  >
                    <option value="">Select bowler...</option>
                    {options.players.map((player) => (
                      <option key={player} value={player}>
                        {player}
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    type="text"
                    disabled={hasSubmittedForCurrentTarget('HIGHEST_WICKET_TAKER')}
                    value={bowlerPick}
                    onChange={(e) => setBowlerPick(e.target.value)}
                    placeholder="Enter bowler name"
                    className="mt-3 w-full rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                  />
                )}
                <button
                  type="button"
                  disabled={
                    hasSubmittedForCurrentTarget('HIGHEST_WICKET_TAKER') ||
                    submittingCategory === 'HIGHEST_WICKET_TAKER' ||
                    !bowlerPick
                  }
                  onClick={() =>
                    void handleSubmit({
                      category: 'HIGHEST_WICKET_TAKER',
                      predictedValue: bowlerPick,
                    })
                  }
                  className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
                >
                  <Send className="h-3.5 w-3.5" />
                  {hasSubmittedForCurrentTarget('HIGHEST_WICKET_TAKER')
                    ? 'Submitted'
                    : 'Lock Wicket-Taker'}
                </button>
              </div>
            </div>
          ) : (
            <p className="rounded-xl border border-slate-800 bg-slate-950/60 p-4 text-xs text-slate-400">
              Full-match predictions are locked once the match starts or its deadline passes.
            </p>
          )}
        </div>
      )}

      {/* User Submitted Predictions */}
      {user && (
        <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
          <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
            Your Predictions & Results
          </h4>
          {myPredictions.length === 0 ? (
            <p className="mt-2 text-xs text-slate-400">
              You have not submitted any predictions for this match yet.
            </p>
          ) : (
            <div className="mt-3 max-h-64 divide-y divide-slate-800 overflow-y-auto pr-1">
              {myPredictions.map((pred) => (
                <div
                  key={pred.id}
                  className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-xs"
                >
                  <div>
                    <p className="font-semibold text-white">
                      {CATEGORY_LABELS[pred.category]}{' '}
                      <span className="font-normal text-slate-400">
                        ({formatTargetLabel(pred)})
                      </span>
                    </p>
                    <p className="text-slate-300">
                      Pick: <span className="font-medium text-emerald-300">{pred.predictedValue}</span>
                      {pred.actualOutcome ? ` • Actual: ${pred.actualOutcome}` : ''}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ring-1 ${STATUS_BADGE[pred.status]}`}
                    >
                      {pred.status}
                    </span>
                    <span className="font-mono font-semibold text-white">
                      +{pred.pointsAwarded} pts
                    </span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Match Leaderboard Preview */}
      <div className="rounded-xl border border-slate-800 bg-slate-950/60 p-4">
        <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
          Match Prediction Leaders
        </h4>
        {matchLeaderboard.length === 0 ? (
          <p className="mt-2 text-xs text-slate-400">
            No predictions recorded for this match yet.
          </p>
        ) : (
          <div className="mt-3 space-y-2">
            {matchLeaderboard.map((entry) => (
              <div
                key={entry.userId}
                className="flex items-center justify-between rounded-lg bg-slate-900/70 px-3 py-2 text-xs"
              >
                <div className="flex items-center gap-2.5">
                  <span className="font-mono font-bold text-emerald-400">#{entry.rank}</span>
                  <span className="font-semibold text-white">{entry.username}</span>
                </div>
                <div className="flex items-center gap-3 text-slate-300">
                  <span>
                    {entry.correctPredictions}/{entry.totalPredictions} correct
                  </span>
                  <span className="font-mono font-bold text-emerald-300">{entry.points} pts</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
