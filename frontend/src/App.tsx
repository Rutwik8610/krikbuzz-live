import { useCallback, useEffect, useRef, useState } from 'react';
import { Loader2, RefreshCw } from 'lucide-react';
import { AdminDashboard } from './components/AdminDashboard';
import { DashboardStats } from './components/DashboardStats';
import { HomePage } from './components/HomePage';
import { LeaderboardPage } from './components/LeaderboardPage';
import { LoginPage } from './components/LoginPage';
import { MatchCard } from './components/MatchCard';
import { MatchDetailsModal } from './components/MatchDetailsModal';
import { Navbar, type NavSection } from './components/Navbar';
import { NotificationBanner, type NotificationState } from './components/NotificationBanner';
import { ProtectedRoute } from './components/ProtectedRoute';
import { RegisterPage } from './components/RegisterPage';
import { useAuth } from './context/AuthContext';
import { getChatHistory, sendChatMessage } from './services/chatApi';
import { getMatchCommentary } from './services/commentaryApi';
import { getMatchInningsSummaries } from './services/summaryApi';
import {
  cacheMatchSnapshot,
  cacheMatches,
  getCachedMatchSnapshot,
  getCachedMatches,
} from './utils/offlineCache';
import { sendWicketNotification } from './utils/wicketNotifications';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}
import {
  checkHealth,
  createMatch,
  getMatchById,
  getMatchDeliveries,
  getMatches,
  getMatchesByStatus,
} from './services/matchApi';
import { subscribeToMatchUpdates } from './services/matchSocket';
import type { ChatMessage } from './types/chat';
import type { CommentaryEntry } from './types/commentary';
import type { InningsSummary } from './types/summary';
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
  { label: 'Cancelled', value: 'CANCELLED' },
];

const SECTION_TO_PATH: Record<NavSection, string> = {
  home: '/',
  matches: '/matches',
  leaderboard: '/leaderboard',
  admin: '/admin',
  login: '/login',
  register: '/register',
};

function pathToSection(pathname: string): NavSection {
  const normalized = pathname.replace(/\/+$/, '') || '/';
  const entry = (Object.entries(SECTION_TO_PATH) as [NavSection, string][]).find(
    ([, path]) => path === normalized,
  );
  return entry ? entry[0] : 'home';
}

export function App() {
  const { user, logout } = useAuth();
  const [activeSection, setActiveSection] = useState<NavSection>(() =>
    pathToSection(window.location.pathname),
  );
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');

  const [allMatches, setAllMatches] = useState<Match[]>([]);
  const [displayedMatches, setDisplayedMatches] = useState<Match[]>([]);
  const [loadingMatches, setLoadingMatches] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  const [selectedMatch, setSelectedMatch] = useState<Match | null>(null);
  const [selectedDeliveries, setSelectedDeliveries] = useState<Delivery[]>([]);
  const [loadingDetails, setLoadingDetails] = useState(false);
  const [deliveriesError, setDeliveriesError] = useState<string | null>(null);
  const [commentaries, setCommentaries] = useState<CommentaryEntry[]>([]);
  const [inningsSummaries, setInningsSummaries] = useState<InningsSummary[]>([]);
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>([]);
  const [loadingChat, setLoadingChat] = useState(false);
  const [chatError, setChatError] = useState<string | null>(null);
  const [socketState, setSocketState] = useState<SocketConnectionState>('disconnected');

  const [health, setHealth] = useState<HealthCheckResult | null>(null);
  const [notification, setNotification] = useState<NotificationState | null>(null);
  const [isOffline, setIsOffline] = useState<boolean>(() =>
    typeof navigator !== 'undefined' ? !navigator.onLine : false,
  );
  const [installPromptEvent, setInstallPromptEvent] =
    useState<BeforeInstallPromptEvent | null>(null);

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
      cacheMatches(all);
    } catch (error) {
      const cached = getCachedMatches();
      if (cached && cached.length > 0) {
        setAllMatches(cached);
        setDisplayedMatches(
          filter === 'ALL' ? cached : cached.filter((m) => m.status === filter),
        );
        if (!silent) {
          setNotification({
            type: 'info',
            message: 'Offline mode: showing cached match data.',
          });
        }
      } else if (!silent) {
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

  useEffect(() => {
    const handlePopState = () => {
      setActiveSection(pathToSection(window.location.pathname));
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const handleNavigate = useCallback((section: NavSection) => {
    setActiveSection(section);
    const targetPath = SECTION_TO_PATH[section];
    if (window.location.pathname !== targetPath) {
      window.history.pushState({ section }, '', targetPath);
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  const handleCreateMatch = async (payload: CreateMatchRequest) => {
    const created = await createMatch(payload);
    setNotification({
      type: 'success',
      message: `Match created: ${created.teamA} vs ${created.teamB}`,
    });
    await loadDashboardData(statusFilter);
  };

  const fetchMatchAndDeliveries = useCallback(async (id: string) => {
    try {
      const [freshMatch, deliveries, matchCommentary, matchSummaries] = await Promise.all([
        getMatchById(id),
        getMatchDeliveries(id),
        getMatchCommentary(id).catch(() => [] as CommentaryEntry[]),
        getMatchInningsSummaries(id).catch(() => [] as InningsSummary[]),
      ]);
      setSelectedMatch(freshMatch);
      setSelectedDeliveries(deliveries);
      setCommentaries(matchCommentary);
      setInningsSummaries(matchSummaries);
      setDeliveriesError(null);
      cacheMatchSnapshot(id, {
        match: freshMatch,
        deliveries,
        commentaries: matchCommentary,
        summaries: matchSummaries,
      });
    } catch (error) {
      const cached = getCachedMatchSnapshot(id);
      if (cached) {
        setSelectedMatch(cached.match);
        setSelectedDeliveries(cached.deliveries);
        setCommentaries(cached.commentaries);
        setInningsSummaries(cached.summaries);
        setDeliveriesError(null);
        setNotification({
          type: 'info',
          message: 'Offline mode: showing cached scorecard. Updates will sync when online.',
        });
      } else {
        throw error;
      }
    }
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

    setSelectedMatch((prev) => {
      if (!prev) return prev;
      const merged = mergeMatch(prev);
      if (event.delivery.isWicket) {
        sendWicketNotification(merged, event.delivery);
      }
      return merged;
    });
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

  const appendChatMessage = useCallback((incoming: ChatMessage) => {
    setChatMessages((prev) => {
      if (prev.some((m) => m.id === incoming.id)) {
        return prev;
      }
      return [...prev, incoming];
    });
  }, []);

  const appendCommentary = useCallback((incoming: CommentaryEntry) => {
    setCommentaries((prev) => {
      if (prev.some((c) => c.id === incoming.id || c.deliveryId === incoming.deliveryId)) {
        return prev;
      }
      return [...prev, incoming].sort((a, b) => a.sequenceNumber - b.sequenceNumber);
    });
  }, []);

  const appendInningsSummary = useCallback((incoming: InningsSummary) => {
    setInningsSummaries((prev) => {
      if (prev.some((s) => s.id === incoming.id || s.innings === incoming.innings)) {
        return prev;
      }
      return [...prev, incoming].sort((a, b) => a.innings - b.innings);
    });
  }, []);

  useEffect(() => {
    if (!selectedMatchId) {
      setSocketState('disconnected');
      return;
    }

    return subscribeToMatchUpdates(selectedMatchId, {
      onUpdate: applyMatchUpdateEvent,
      onChatMessage: appendChatMessage,
      onCommentary: appendCommentary,
      onInningsSummary: appendInningsSummary,
      onStateChange: setSocketState,
    });
  }, [
    selectedMatchId,
    applyMatchUpdateEvent,
    appendChatMessage,
    appendCommentary,
    appendInningsSummary,
  ]);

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
    setCommentaries([]);
    setInningsSummaries([]);
    setDeliveriesError(null);
    setChatMessages([]);
    setChatError(null);
    setLoadingDetails(true);
    setLoadingChat(true);
    try {
      await Promise.all([
        fetchMatchAndDeliveries(match.id),
        getChatHistory(match.id)
          .then(setChatMessages)
          .catch((err) => {
            setChatError(err instanceof Error ? err.message : 'Failed to load chat history.');
          }),
      ]);
    } catch (error) {
      const message =
        error instanceof Error ? error.message : 'Failed to load match details.';
      setDeliveriesError(message);
      setNotification({ type: 'error', message });
    } finally {
      setLoadingDetails(false);
      setLoadingChat(false);
    }
  };

  const handleSendChatMessage = async (content: string) => {
    if (!selectedMatch) {
      return;
    }
    const created = await sendChatMessage(selectedMatch.id, content);
    appendChatMessage(created);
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

  const handleLogout = () => {
    logout();
    if (activeSection === 'admin') {
      handleNavigate('home');
    }
    setNotification({ type: 'info', message: 'You have been logged out.' });
  };

  useEffect(() => {
    const handleOnline = () => {
      setIsOffline(false);
      void checkHealth().then(setHealth);
      void loadDashboardData(statusFilter, true);
      if (selectedMatchId) {
        void fetchMatchAndDeliveries(selectedMatchId).catch(() => undefined);
      }
      setNotification({
        type: 'success',
        message: 'Back online — synced latest match updates.',
      });
    };
    const handleOffline = () => {
      setIsOffline(true);
      setNotification({
        type: 'info',
        message: 'You are offline. Cached scorecards remain available.',
      });
    };
    const handleBeforeInstallPrompt = (event: Event) => {
      event.preventDefault();
      setInstallPromptEvent(event as BeforeInstallPromptEvent);
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    window.addEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
      window.removeEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
    };
  }, [fetchMatchAndDeliveries, loadDashboardData, selectedMatchId, statusFilter]);

  const handleInstallPwa = async () => {
    if (!installPromptEvent) return;
    await installPromptEvent.prompt();
    const choice = await installPromptEvent.userChoice;
    if (choice.outcome === 'accepted') {
      setInstallPromptEvent(null);
    }
  };

  const liveCount = allMatches.filter((m) => m.status === 'LIVE').length;
  const upcomingCount = allMatches.filter((m) => m.status === 'UPCOMING').length;

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <Navbar
        activeSection={activeSection}
        user={user}
        onNavigate={handleNavigate}
        onLogout={handleLogout}
        health={health}
        isOffline={isOffline}
        canInstall={installPromptEvent !== null}
        onInstall={() => void handleInstallPwa()}
      />

      <main className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6 lg:px-8">
        <NotificationBanner
          notification={notification}
          onDismiss={() => setNotification(null)}
        />

        {activeSection === 'login' && (
          <LoginPage
            onSuccess={() => {
              setNotification({ type: 'success', message: 'Welcome back to Krikbuzz Live!' });
              handleNavigate('matches');
            }}
            onSwitchToRegister={() => handleNavigate('register')}
          />
        )}

        {activeSection === 'register' && (
          <RegisterPage
            onSuccess={() => {
              setNotification({
                type: 'success',
                message: 'Registration successful! Please sign in with your credentials.',
              });
              handleNavigate('login');
            }}
            onSwitchToLogin={() => handleNavigate('login')}
          />
        )}

        {activeSection === 'admin' && (
          <ProtectedRoute
            allowedRoles={['ADMIN']}
            onRequireLogin={() => handleNavigate('login')}
          >
            <AdminDashboard
              currentUser={user}
              onCreateMatch={handleCreateMatch}
              onSelectMatch={handleSelectMatch}
              onNotify={(type, message) => setNotification({ type, message })}
              onMatchesChanged={() => loadDashboardData(statusFilter, true)}
            />
          </ProtectedRoute>
        )}

        {activeSection === 'leaderboard' && <LeaderboardPage matches={allMatches} />}

        {activeSection === 'home' && <HomePage user={user} onNavigate={handleNavigate} />}

        {activeSection === 'matches' && (
          <>
            <DashboardStats
              totalMatches={allMatches.length}
              liveMatches={liveCount}
              upcomingMatches={upcomingCount}
            />

            <div className="grid grid-cols-1 gap-8 lg:grid-cols-12">
              <section
                ref={matchesSectionRef}
                aria-label="Matches"
                className="space-y-5 lg:col-span-12"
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
                      Switch the status filter or sign in as an admin to create a match.
                    </p>
                  </div>
                ) : (
                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    {displayedMatches.map((match) => (
                      <MatchCard key={match.id} match={match} onSelect={handleSelectMatch} />
                    ))}
                  </div>
                )}
              </section>
            </div>
          </>
        )}
      </main>

      <MatchDetailsModal
        match={selectedMatch}
        deliveries={selectedDeliveries}
        commentaries={commentaries}
        inningsSummaries={inningsSummaries}
        loading={loadingDetails}
        deliveriesError={deliveriesError}
        socketState={socketState}
        chatMessages={chatMessages}
        loadingChat={loadingChat}
        chatError={chatError}
        currentUser={user}
        onSendChatMessage={handleSendChatMessage}
        onRequireLogin={() => {
          setSelectedMatch(null);
          handleNavigate('login');
        }}
        onClose={() => {
          setSelectedMatch(null);
          setSelectedDeliveries([]);
          setCommentaries([]);
          setInningsSummaries([]);
          setDeliveriesError(null);
          setChatMessages([]);
          setChatError(null);
          setSocketState('disconnected');
        }}
        onRefresh={handleRefreshMatch}
      />
    </div>
  );
}

export default App;
