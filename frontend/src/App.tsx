import { useCallback, useEffect, useRef, useState } from 'react';
import { Loader2, RefreshCw } from 'lucide-react';
import { CreateMatchForm } from './components/CreateMatchForm';
import { DashboardStats } from './components/DashboardStats';
import { MatchCard } from './components/MatchCard';
import { MatchDetailsModal } from './components/MatchDetailsModal';
import { Navbar, type NavSection } from './components/Navbar';
import { NotificationBanner, type NotificationState } from './components/NotificationBanner';
import {
  checkHealth,
  createMatch,
  getMatchById,
  getMatchDeliveries,
  getMatches,
  getMatchesByStatus,
} from './services/matchApi';
import { subscribeToMatchUpdates } from './services/matchSocket';
import type {
  CreateMatchRequest,
  Delivery,
  HealthCheckResult,
  Match,
  MatchStatus,
  MatchUpdateEvent,
  SocketConnectionState,
} from './types/match';

type StatusFilter = 'ALL' | MatchStatus;

const FILTER_OPTIONS: { label: string; value: StatusFilter }[] = [
  { label: 'All', value: 'ALL' },
  { label: 'Live', value: 'LIVE' },
  { label: 'Upcoming', value: 'UPCOMING' },
  { label: 'Completed', value: 'COMPLETED' },
];

export function App() {
  const [activeSection, setActiveSection] = useState<NavSection>('home');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');

  const [allMatches, setAllMatches] = useState<Match[]>([]);
  const [displayedMatches, setDisplayedMatches] = useState<Match[]>([]);
  const [loadingMatches, setLoadingMatches] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  const [selectedMatch, setSelectedMatch] = useState<Match | null>(null);
  const [selectedDeliveries, setSelectedDeliveries] = useState<Delivery[]>([]);
  const [loadingDetails, setLoadingDetails] = useState(false);
  const [deliveriesError, setDeliveriesError] = useState<string | null>(null);
  const [socketState, setSocketState] = useState<SocketConnectionState>('disconnected');

  const [health, setHealth] = useState<HealthCheckResult | null>(null);
  const [notification, setNotification] = useState<NotificationState | null>(null);

  const matchesSectionRef = useRef<HTMLElement | null>(null);

  const loadDashboardData = useCallback(async (filter: StatusFilter, silent = false) => {
    if (!silent) {
      setLoadingMatches(true);
    }
    setListError(null);

    try {
      const [all, filtered] = await Promise.all([
        getMatches(),
        filter === 'ALL' ? getMatches() : getMatchesByStatus(filter),
      ]);
      setAllMatches(all);
      setDisplayedMatches(filtered);
    } catch (error) {
      if (!silent) {
        const message =
          error instanceof Error ? error.message : 'Unable to load matches from backend.';
        setListError(message);
      }
    } finally {
      if (!silent) {
        setLoadingMatches(false);
      }
    }
  }, []);

  useEffect(() => {
    void loadDashboardData(statusFilter);
  }, [loadDashboardData, statusFilter]);

  useEffect(() => {
    void checkHealth().then(setHealth);
  }, []);

  const handleNavigate = (section: NavSection) => {
    setActiveSection(section);
    if (section === 'matches') {
      matchesSectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    } else {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  };

  const handleCreateMatch = async (payload: CreateMatchRequest) => {
    const created = await createMatch(payload);
    setNotification({
      type: 'success',
      message: `Match created: ${created.teamA} vs ${created.teamB}`,
    });
    await loadDashboardData(statusFilter);
  };

  const fetchMatchAndDeliveries = useCallback(async (id: string) => {
    const [freshMatch, deliveries] = await Promise.all([
      getMatchById(id),
      getMatchDeliveries(id),
    ]);
    setSelectedMatch(freshMatch);
    setSelectedDeliveries(deliveries);
    setDeliveriesError(null);
  }, []);

  const selectedMatchId = selectedMatch?.id;
  const selectedMatchStatus = selectedMatch?.status;

  const applyMatchUpdateEvent = useCallback((event: MatchUpdateEvent) => {
    const mergeMatch = (m: Match): Match =>
      m.id === event.matchId
        ? {
            ...m,
            status: event.status,
            currentInnings: event.innings,
            teamAScore: event.teamAScore,
            teamAWickets: event.teamAWickets,
            teamAOvers: event.teamAOvers,
            teamBScore: event.teamBScore,
            teamBWickets: event.teamBWickets,
            teamBOvers: event.teamBOvers,
            currentStriker: event.currentStriker,
            currentNonStriker: event.currentNonStriker,
            currentBowler: event.currentBowler,
            lastCompletedOverBowler: event.lastCompletedOverBowler,
            targetScore: event.targetScore,
            result: event.result,
          }
        : m;

    setSelectedMatch((prev) => (prev ? mergeMatch(prev) : prev));
    setAllMatches((prev) => prev.map(mergeMatch));
    setDisplayedMatches((prev) => prev.map(mergeMatch));

    setSelectedDeliveries((prev) => {
      const duplicate = prev.some(
        (d) => d.id === event.delivery.id || d.sequenceNumber === event.delivery.sequenceNumber,
      );
      if (duplicate) {
        return prev;
      }
      return [...prev, event.delivery].sort((a, b) => a.sequenceNumber - b.sequenceNumber);
    });
  }, []);

  useEffect(() => {
    if (!selectedMatchId || selectedMatchStatus === 'COMPLETED') {
      setSocketState('disconnected');
      return;
    }

    return subscribeToMatchUpdates(selectedMatchId, {
      onUpdate: applyMatchUpdateEvent,
      onStateChange: setSocketState,
    });
  }, [selectedMatchId, selectedMatchStatus, applyMatchUpdateEvent]);

  useEffect(() => {
    if (!selectedMatchId || selectedMatchStatus !== 'LIVE' || socketState === 'connected') {
      return;
    }

    const intervalId = window.setInterval(() => {
      void fetchMatchAndDeliveries(selectedMatchId)
        .then(() => loadDashboardData(statusFilter, true))
        .catch(() => {
          // Keep existing view if a background poll fails transiently
        });
    }, 3000);

    return () => window.clearInterval(intervalId);
  }, [
    selectedMatchId,
    selectedMatchStatus,
    socketState,
    fetchMatchAndDeliveries,
    loadDashboardData,
    statusFilter,
  ]);

  const handleSelectMatch = async (match: Match) => {
    setSelectedMatch(match);
    setSelectedDeliveries([]);
    setDeliveriesError(null);
    setLoadingDetails(true);
    try {
      await fetchMatchAndDeliveries(match.id);
    } catch (error) {
      const message =
        error instanceof Error ? error.message : 'Failed to load match details.';
      setDeliveriesError(message);
      setNotification({ type: 'error', message });
    } finally {
      setLoadingDetails(false);
    }
  };

  const handleRefreshMatch = async (id: string) => {
    setLoadingDetails(true);
    setDeliveriesError(null);
    try {
      await fetchMatchAndDeliveries(id);
      await loadDashboardData(statusFilter);
      setNotification({ type: 'success', message: 'Match details refreshed.' });
    } catch (error) {
      const message =
        error instanceof Error ? error.message : 'Failed to refresh match details.';
      setDeliveriesError(message);
      setNotification({ type: 'error', message });
    } finally {
      setLoadingDetails(false);
    }
  };

  const handleLoginClick = () => {
    setNotification({
      type: 'info',
      message: 'Authentication is not enabled yet. Fan & admin login will be added in a later step.',
    });
  };

  const liveCount = allMatches.filter((m) => m.status === 'LIVE').length;
  const upcomingCount = allMatches.filter((m) => m.status === 'UPCOMING').length;

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <Navbar
        activeSection={activeSection}
        onNavigate={handleNavigate}
        onLoginClick={handleLoginClick}
        health={health}
      />

      <main className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6 lg:px-8">
        <NotificationBanner
          notification={notification}
          onDismiss={() => setNotification(null)}
        />

        <DashboardStats
          totalMatches={allMatches.length}
          liveMatches={liveCount}
          upcomingMatches={upcomingCount}
        />

        <div className="grid grid-cols-1 gap-8 lg:grid-cols-12">
          <div className="lg:col-span-5">
            <CreateMatchForm onCreate={handleCreateMatch} />
          </div>

          <section
            ref={matchesSectionRef}
            aria-label="Matches"
            className="space-y-5 lg:col-span-7"
          >
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h1 className="text-xl font-bold text-white">Matches</h1>
                <p className="text-sm text-slate-400">
                  Select a match card to inspect live scores and match details.
                </p>
              </div>

              <button
                type="button"
                onClick={() => void loadDashboardData(statusFilter)}
                disabled={loadingMatches}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3.5 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-800 disabled:opacity-50"
              >
                <RefreshCw className={`h-3.5 w-3.5 ${loadingMatches ? 'animate-spin' : ''}`} />
                Refresh
              </button>
            </div>

            <div className="flex flex-wrap gap-2" role="tablist" aria-label="Filter matches by status">
              {FILTER_OPTIONS.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  role="tab"
                  aria-selected={statusFilter === option.value}
                  onClick={() => setStatusFilter(option.value)}
                  className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
                    statusFilter === option.value
                      ? 'bg-emerald-500 text-slate-950'
                      : 'border border-slate-800 bg-slate-900 text-slate-300 hover:border-slate-700 hover:text-white'
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>

            {listError && (
              <div
                role="alert"
                className="rounded-2xl border border-rose-500/30 bg-rose-500/10 p-5 text-sm text-rose-200"
              >
                {listError}
              </div>
            )}

            {loadingMatches ? (
              <div className="flex items-center justify-center rounded-2xl border border-slate-800 bg-slate-900/50 py-16">
                <Loader2 className="h-6 w-6 animate-spin text-emerald-400" />
                <span className="ml-3 text-sm text-slate-300">Loading matches...</span>
              </div>
            ) : displayedMatches.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-800 bg-slate-900/40 px-6 py-14 text-center">
                <p className="text-sm font-medium text-slate-300">No matches found</p>
                <p className="mt-1 text-xs text-slate-500">
                  Create a match using the form or switch the status filter.
                </p>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                {displayedMatches.map((match) => (
                  <MatchCard key={match.id} match={match} onSelect={handleSelectMatch} />
                ))}
              </div>
            )}
          </section>
        </div>
      </main>

      <MatchDetailsModal
        match={selectedMatch}
        deliveries={selectedDeliveries}
        loading={loadingDetails}
        deliveriesError={deliveriesError}
        socketState={socketState}
        onClose={() => {
          setSelectedMatch(null);
          setSelectedDeliveries([]);
          setDeliveriesError(null);
          setSocketState('disconnected');
        }}
        onRefresh={handleRefreshMatch}
      />
    </div>
  );
}

export default App;
