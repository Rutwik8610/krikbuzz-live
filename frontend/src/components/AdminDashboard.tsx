import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  Ban,
  CalendarClock,
  CheckCircle2,
  Edit3,
  Eye,
  LayoutDashboard,
  Loader2,
  Play,
  Radio,
  RefreshCw,
  Trophy,
  Users,
} from 'lucide-react';
import {
  cancelMatch,
  getAdminOverview,
  getAdminUsers,
  startMatch,
  updateUpcomingMatch,
  updateUserRole,
} from '../services/adminApi';
import { getMatches, getMatchesByStatus } from '../services/matchApi';
import type { AuthUser, UserRole } from '../types/auth';
import type {
  AdminOverview,
  CreateMatchRequest,
  Match,
  MatchStatus,
  MatchType,
  TossDecision,
} from '../types/match';
import { CreateMatchForm } from './CreateMatchForm';

type AdminTab = 'overview' | 'matches' | 'users';
type MatchFilter = 'ALL' | MatchStatus;

interface AdminDashboardProps {
  currentUser: AuthUser | null;
  onCreateMatch: (payload: CreateMatchRequest) => Promise<void>;
  onSelectMatch: (match: Match) => void;
  onNotify: (type: 'success' | 'error' | 'info', message: string) => void;
  onMatchesChanged: () => Promise<void>;
}

const MATCH_FILTERS: { label: string; value: MatchFilter }[] = [
  { label: 'All', value: 'ALL' },
  { label: 'Upcoming', value: 'UPCOMING' },
  { label: 'Live', value: 'LIVE' },
  { label: 'Completed', value: 'COMPLETED' },
  { label: 'Cancelled', value: 'CANCELLED' },
];

export function AdminDashboard({
  currentUser,
  onCreateMatch,
  onSelectMatch,
  onNotify,
  onMatchesChanged,
}: AdminDashboardProps) {
  const [activeTab, setActiveTab] = useState<AdminTab>('overview');

  const [overview, setOverview] = useState<AdminOverview | null>(null);
  const [loadingOverview, setLoadingOverview] = useState(true);
  const [overviewError, setOverviewError] = useState<string | null>(null);

  const [matchFilter, setMatchFilter] = useState<MatchFilter>('ALL');
  const [matches, setMatches] = useState<Match[]>([]);
  const [loadingMatches, setLoadingMatches] = useState(true);
  const [matchesError, setMatchesError] = useState<string | null>(null);
  const [busyMatchId, setBusyMatchId] = useState<string | null>(null);

  const [editingMatch, setEditingMatch] = useState<Match | null>(null);
  const [editTeamA, setEditTeamA] = useState('');
  const [editTeamB, setEditTeamB] = useState('');
  const [editVenue, setEditVenue] = useState('');
  const [editType, setEditType] = useState<MatchType>('T20');
  const [editTossWinner, setEditTossWinner] = useState('');
  const [editTossDecision, setEditTossDecision] = useState<TossDecision | ''>('');
  const [savingEdit, setSavingEdit] = useState(false);

  const [users, setUsers] = useState<AuthUser[]>([]);
  const [loadingUsers, setLoadingUsers] = useState(true);
  const [usersError, setUsersError] = useState<string | null>(null);
  const [busyUserId, setBusyUserId] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    setLoadingOverview(true);
    setOverviewError(null);
    try {
      const data = await getAdminOverview();
      setOverview(data);
    } catch (err) {
      setOverviewError(err instanceof Error ? err.message : 'Failed to load admin overview.');
    } finally {
      setLoadingOverview(false);
    }
  }, []);

  const loadMatches = useCallback(async (filter: MatchFilter) => {
    setLoadingMatches(true);
    setMatchesError(null);
    try {
      const data = filter === 'ALL' ? await getMatches() : await getMatchesByStatus(filter);
      setMatches(data);
    } catch (err) {
      setMatchesError(err instanceof Error ? err.message : 'Failed to load matches.');
    } finally {
      setLoadingMatches(false);
    }
  }, []);

  const loadUsers = useCallback(async () => {
    setLoadingUsers(true);
    setUsersError(null);
    try {
      const data = await getAdminUsers();
      setUsers(data);
    } catch (err) {
      setUsersError(err instanceof Error ? err.message : 'Failed to load users.');
    } finally {
      setLoadingUsers(false);
    }
  }, []);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  useEffect(() => {
    void loadMatches(matchFilter);
  }, [loadMatches, matchFilter]);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  const beginEdit = (match: Match) => {
    setEditingMatch(match);
    setEditTeamA(match.teamA);
    setEditTeamB(match.teamB);
    setEditVenue(match.venue);
    setEditType(match.matchType);
    setEditTossWinner(match.tossWinner ?? '');
    setEditTossDecision(match.tossDecision ?? '');
  };

  const handleSaveEdit = async (event: FormEvent) => {
    event.preventDefault();
    if (!editingMatch) {
      return;
    }
    setSavingEdit(true);
    try {
      await updateUpcomingMatch(editingMatch.id, {
        teamA: editTeamA.trim(),
        teamB: editTeamB.trim(),
        venue: editVenue.trim(),
        matchType: editType,
        ...(editTossWinner.trim() ? { tossWinner: editTossWinner.trim() } : {}),
        ...(editTossDecision ? { tossDecision: editTossDecision } : {}),
      });
      setEditingMatch(null);
      onNotify('success', 'Match updated.');
      await Promise.all([loadMatches(matchFilter), loadOverview(), onMatchesChanged()]);
    } catch (err) {
      onNotify('error', err instanceof Error ? err.message : 'Failed to update match.');
    } finally {
      setSavingEdit(false);
    }
  };

  const handleStartMatch = async (matchId: string) => {
    setBusyMatchId(matchId);
    try {
      await startMatch(matchId);
      onNotify('success', 'Match started and is now LIVE.');
      await Promise.all([loadMatches(matchFilter), loadOverview(), onMatchesChanged()]);
    } catch (err) {
      onNotify('error', err instanceof Error ? err.message : 'Failed to start match.');
    } finally {
      setBusyMatchId(null);
    }
  };

  const handleCancelMatch = async (matchId: string) => {
    setBusyMatchId(matchId);
    try {
      await cancelMatch(matchId);
      onNotify('info', 'Upcoming match cancelled.');
      await Promise.all([loadMatches(matchFilter), loadOverview(), onMatchesChanged()]);
    } catch (err) {
      onNotify('error', err instanceof Error ? err.message : 'Failed to cancel match.');
    } finally {
      setBusyMatchId(null);
    }
  };

  const handleRoleChange = async (userId: string, newRole: UserRole) => {
    setBusyUserId(userId);
    try {
      const updated = await updateUserRole(userId, newRole);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      onNotify('success', `Updated ${updated.username}'s role to ${updated.role}.`);
    } catch (err) {
      onNotify('error', err instanceof Error ? err.message : 'Failed to update user role.');
    } finally {
      setBusyUserId(null);
    }
  };

  const sidebarItems: { id: AdminTab; label: string; icon: typeof LayoutDashboard }[] = [
    { id: 'overview', label: 'Overview', icon: LayoutDashboard },
    { id: 'matches', label: 'Matches', icon: Trophy },
    { id: 'users', label: 'Users', icon: Users },
  ];

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
      <aside className="lg:col-span-3">
        <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
          <div className="mb-4 border-b border-slate-800 pb-3">
            <p className="text-xs font-semibold uppercase tracking-wider text-emerald-400">
              Admin Console
            </p>
            <p className="mt-1 truncate text-sm font-semibold text-white">
              {currentUser?.username}
            </p>
            <p className="truncate text-xs text-slate-400">{currentUser?.email}</p>
          </div>

          <nav className="flex flex-row gap-2 overflow-x-auto lg:flex-col" aria-label="Admin sections">
            {sidebarItems.map((item) => {
              const Icon = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveTab(item.id)}
                  className={`inline-flex shrink-0 items-center gap-2.5 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                    activeTab === item.id
                      ? 'bg-emerald-500/15 text-emerald-300 ring-1 ring-emerald-500/30'
                      : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
                  }`}
                >
                  <Icon className="h-4 w-4" />
                  {item.label}
                </button>
              );
            })}
          </nav>
        </div>
      </aside>

      <div className="space-y-6 lg:col-span-9">
        {activeTab === 'overview' && (
          <section className="space-y-6">
            <div className="flex items-center justify-between">
              <h1 className="text-xl font-bold text-white">Dashboard Overview</h1>
              <button
                type="button"
                onClick={() => void loadOverview()}
                disabled={loadingOverview}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs font-medium text-slate-200 hover:bg-slate-800 disabled:opacity-50"
              >
                <RefreshCw className={`h-3.5 w-3.5 ${loadingOverview ? 'animate-spin' : ''}`} />
                Refresh
              </button>
            </div>

            {overviewError && (
              <div role="alert" className="rounded-xl border border-rose-500/30 bg-rose-500/10 p-4 text-sm text-rose-200">
                {overviewError}
              </div>
            )}

            {loadingOverview && !overview ? (
              <div className="flex items-center justify-center rounded-2xl border border-slate-800 bg-slate-900/50 py-14">
                <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
                <span className="ml-2.5 text-sm text-slate-300">Loading overview...</span>
              </div>
            ) : overview ? (
              <>
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-3">
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Total Matches</span>
                      <Trophy className="h-4 w-4 text-sky-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.totalMatches}</p>
                  </div>
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Live Matches</span>
                      <Radio className="h-4 w-4 text-emerald-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.liveMatches}</p>
                  </div>
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Upcoming</span>
                      <CalendarClock className="h-4 w-4 text-amber-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.upcomingMatches}</p>
                  </div>
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Completed</span>
                      <CheckCircle2 className="h-4 w-4 text-emerald-300" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.completedMatches}</p>
                  </div>
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Cancelled</span>
                      <Ban className="h-4 w-4 text-rose-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.cancelledMatches}</p>
                  </div>
                  <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
                    <div className="flex items-center justify-between text-slate-400">
                      <span className="text-xs font-medium">Registered Users</span>
                      <Users className="h-4 w-4 text-violet-400" />
                    </div>
                    <p className="mt-2 text-2xl font-bold text-white">{overview.totalUsers}</p>
                  </div>
                </div>

                <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                  <h2 className="mb-3 text-base font-semibold text-white">Recent Match Activity</h2>
                  {overview.recentMatches.length === 0 ? (
                    <p className="text-sm text-slate-400">No matches recorded yet.</p>
                  ) : (
                    <ul className="divide-y divide-slate-800">
                      {overview.recentMatches.map((m) => (
                        <li key={m.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                          <div>
                            <p className="font-semibold text-white">
                              {m.teamA} vs {m.teamB}{' '}
                              <span className="ml-1.5 rounded bg-slate-800 px-2 py-0.5 text-xs text-slate-300">
                                {m.matchType}
                              </span>
                            </p>
                            <p className="text-xs text-slate-400">
                              {m.venue} • {m.status}
                              {m.result ? ` • ${m.result}` : ''}
                            </p>
                          </div>
                          <button
                            type="button"
                            onClick={() => onSelectMatch(m)}
                            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800"
                          >
                            <Eye className="h-3.5 w-3.5" />
                            Scorecard
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </>
            ) : null}
          </section>
        )}

        {activeTab === 'matches' && (
          <section className="space-y-6">
            <CreateMatchForm
              onCreate={async (payload) => {
                await onCreateMatch(payload);
                await Promise.all([loadMatches(matchFilter), loadOverview()]);
              }}
            />

            {editingMatch && (
              <form
                onSubmit={handleSaveEdit}
                className="space-y-4 rounded-2xl border border-emerald-500/40 bg-slate-900/90 p-5"
              >
                <div className="flex items-center justify-between">
                  <h2 className="text-base font-semibold text-white">
                    Edit Upcoming Match ({editingMatch.teamA} vs {editingMatch.teamB})
                  </h2>
                  <button
                    type="button"
                    onClick={() => setEditingMatch(null)}
                    className="text-xs text-slate-400 hover:text-white"
                  >
                    Cancel
                  </button>
                </div>

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  <input
                    type="text"
                    required
                    minLength={2}
                    value={editTeamA}
                    onChange={(e) => setEditTeamA(e.target.value)}
                    placeholder="Team A"
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  />
                  <input
                    type="text"
                    required
                    minLength={2}
                    value={editTeamB}
                    onChange={(e) => setEditTeamB(e.target.value)}
                    placeholder="Team B"
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  />
                  <input
                    type="text"
                    required
                    minLength={2}
                    value={editVenue}
                    onChange={(e) => setEditVenue(e.target.value)}
                    placeholder="Venue"
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  />
                  <select
                    value={editType}
                    onChange={(e) => setEditType(e.target.value as MatchType)}
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  >
                    <option value="T20">T20</option>
                    <option value="ODI">ODI</option>
                    <option value="TEST">TEST</option>
                  </select>
                  <input
                    type="text"
                    value={editTossWinner}
                    onChange={(e) => setEditTossWinner(e.target.value)}
                    placeholder="Toss Winner (optional)"
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  />
                  <select
                    value={editTossDecision}
                    onChange={(e) => setEditTossDecision(e.target.value as TossDecision | '')}
                    className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                  >
                    <option value="">Toss decision (optional)</option>
                    <option value="BAT">BAT</option>
                    <option value="BOWL">BOWL</option>
                  </select>
                </div>

                <button
                  type="submit"
                  disabled={savingEdit}
                  className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-60"
                >
                  {savingEdit ? 'Saving...' : 'Save Changes'}
                </button>
              </form>
            )}

            <div className="space-y-4 rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className="text-base font-semibold text-white">Manage Matches</h2>
                <div className="flex flex-wrap gap-1.5">
                  {MATCH_FILTERS.map((f) => (
                    <button
                      key={f.value}
                      type="button"
                      onClick={() => setMatchFilter(f.value)}
                      className={`rounded-full px-3 py-1 text-xs font-semibold transition ${
                        matchFilter === f.value
                          ? 'bg-emerald-500 text-slate-950'
                          : 'border border-slate-700 bg-slate-950 text-slate-300 hover:text-white'
                      }`}
                    >
                      {f.label}
                    </button>
                  ))}
                </div>
              </div>

              {matchesError && (
                <div role="alert" className="rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-sm text-rose-200">
                  {matchesError}
                </div>
              )}

              {loadingMatches ? (
                <div className="flex items-center justify-center py-10">
                  <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
                  <span className="ml-2 text-sm text-slate-300">Loading matches...</span>
                </div>
              ) : matches.length === 0 ? (
                <p className="py-8 text-center text-sm text-slate-400">
                  No matches found for this filter.
                </p>
              ) : (
                <div className="space-y-3">
                  {matches.map((m) => (
                    <div
                      key={m.id}
                      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-800 bg-slate-950/60 p-4"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="font-semibold text-white">
                            {m.teamA} vs {m.teamB}
                          </span>
                          <span className="rounded bg-slate-800 px-2 py-0.5 text-[11px] font-semibold text-slate-300">
                            {m.matchType}
                          </span>
                          <span className="rounded-full bg-slate-800 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-300">
                            {m.status}
                          </span>
                        </div>
                        <p className="mt-1 text-xs text-slate-400">
                          {m.venue} • {m.teamA} {m.teamAScore}/{m.teamAWickets} ({m.teamAOvers} ov) |{' '}
                          {m.teamB} {m.teamBScore}/{m.teamBWickets} ({m.teamBOvers} ov)
                        </p>
                        {m.result && (
                          <p className="mt-1 text-xs font-medium text-emerald-300">{m.result}</p>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() => onSelectMatch(m)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-700 px-2.5 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          Details
                        </button>
                        {m.status === 'UPCOMING' && (
                          <>
                            <button
                              type="button"
                              onClick={() => beginEdit(m)}
                              disabled={busyMatchId === m.id}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-700 px-2.5 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800 disabled:opacity-50"
                            >
                              <Edit3 className="h-3.5 w-3.5" />
                              Edit
                            </button>
                            <button
                              type="button"
                              onClick={() => void handleStartMatch(m.id)}
                              disabled={busyMatchId === m.id}
                              className="inline-flex items-center gap-1 rounded-lg bg-emerald-500/20 px-2.5 py-1.5 text-xs font-semibold text-emerald-300 ring-1 ring-emerald-500/40 hover:bg-emerald-500/30 disabled:opacity-50"
                            >
                              <Play className="h-3.5 w-3.5" />
                              Start
                            </button>
                            <button
                              type="button"
                              onClick={() => void handleCancelMatch(m.id)}
                              disabled={busyMatchId === m.id}
                              className="inline-flex items-center gap-1 rounded-lg bg-rose-500/15 px-2.5 py-1.5 text-xs font-semibold text-rose-300 ring-1 ring-rose-500/30 hover:bg-rose-500/25 disabled:opacity-50"
                            >
                              <Ban className="h-3.5 w-3.5" />
                              Cancel
                            </button>
                          </>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </section>
        )}

        {activeTab === 'users' && (
          <section className="space-y-4 rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <div className="flex items-center justify-between">
              <h1 className="text-xl font-bold text-white">Registered Users</h1>
              <button
                type="button"
                onClick={() => void loadUsers()}
                disabled={loadingUsers}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-xs font-medium text-slate-200 hover:bg-slate-800 disabled:opacity-50"
              >
                <RefreshCw className={`h-3.5 w-3.5 ${loadingUsers ? 'animate-spin' : ''}`} />
                Refresh
              </button>
            </div>

            {usersError && (
              <div role="alert" className="rounded-xl border border-rose-500/30 bg-rose-500/10 p-3 text-sm text-rose-200">
                {usersError}
              </div>
            )}

            {loadingUsers ? (
              <div className="flex items-center justify-center py-12">
                <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
                <span className="ml-2 text-sm text-slate-300">Loading users...</span>
              </div>
            ) : users.length === 0 ? (
              <p className="py-8 text-center text-sm text-slate-400">No users registered yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs sm:text-sm">
                  <thead>
                    <tr className="border-b border-slate-800 text-slate-400">
                      <th className="pb-2.5 pr-4 font-medium">Username</th>
                      <th className="pb-2.5 pr-4 font-medium">Email</th>
                      <th className="pb-2.5 pr-4 font-medium">Registered</th>
                      <th className="pb-2.5 font-medium">Role</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {(() => {
                      const primaryAdmin = [...users]
                        .filter((userItem) => userItem.role === 'ADMIN')
                        .sort(
                          (a, b) =>
                            new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime(),
                        )[0];
                      const primaryAdminId = primaryAdmin?.id;

                      return users.map((u) => {
                        const isPrimaryAdmin = u.id === primaryAdminId;
                        return (
                          <tr key={u.id}>
                            <td className="py-3 pr-4 font-medium text-white">
                              {u.username}
                              {isPrimaryAdmin && (
                                <span className="ml-2 rounded bg-emerald-500/15 px-1.5 py-0.5 text-[10px] font-semibold text-emerald-300 ring-1 ring-emerald-500/30">
                                  Primary
                                </span>
                              )}
                            </td>
                            <td className="py-3 pr-4 text-slate-300">{u.email}</td>
                            <td className="py-3 pr-4 text-slate-400">
                              {new Date(u.createdAt).toLocaleDateString()}
                            </td>
                            <td className="py-3">
                              <select
                                aria-label={`Role for ${u.username}`}
                                value={u.role}
                                disabled={busyUserId === u.id || isPrimaryAdmin}
                                title={
                                  isPrimaryAdmin
                                    ? 'Primary admin role cannot be changed'
                                    : undefined
                                }
                                onChange={(e) =>
                                  void handleRoleChange(u.id, e.target.value as UserRole)
                                }
                                className="rounded-lg border border-slate-700 bg-slate-950 px-2.5 py-1 text-xs font-semibold text-white focus:border-emerald-500 focus:outline-none disabled:opacity-50"
                              >
                                <option value="FAN">FAN</option>
                                <option value="ADMIN">ADMIN</option>
                              </select>
                            </td>
                          </tr>
                        );
                      });
                    })()}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}
      </div>
    </div>
  );
}
