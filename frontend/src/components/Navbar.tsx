import { useState } from 'react';
import {
  Activity,
  Download,
  LogIn,
  LogOut,
  Menu,
  ShieldCheck,
  Trophy,
  User,
  UserPlus,
  WifiOff,
  X,
} from 'lucide-react';
import type { AuthUser } from '../types/auth';
import type { HealthCheckResult } from '../types/match';

export type NavSection = 'home' | 'matches' | 'leaderboard' | 'admin' | 'login' | 'register';

interface NavbarProps {
  activeSection: NavSection;
  user: AuthUser | null;
  onNavigate: (section: NavSection) => void;
  onLogout: () => void;
  health: HealthCheckResult | null;
  isOffline?: boolean;
  canInstall?: boolean;
  onInstall?: () => void;
}

export function Navbar({
  activeSection,
  user,
  onNavigate,
  onLogout,
  health,
  isOffline = false,
  canInstall = false,
  onInstall,
}: NavbarProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  const handleNav = (section: NavSection) => {
    onNavigate(section);
    setMobileOpen(false);
  };

  return (
    <header className="sticky top-0 z-40 border-b border-slate-800/80 bg-slate-950/90 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3.5 sm:px-6 lg:px-8">
        <button
          type="button"
          onClick={() => handleNav('home')}
          className="flex items-center gap-2.5 text-left focus:outline-none"
        >
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-500/15 text-emerald-400 ring-1 ring-emerald-500/30">
            <Trophy className="h-5 w-5" />
          </span>
          <div>
            <span className="block text-lg font-bold tracking-tight text-white">
              Krikbuzz <span className="text-emerald-400">Live</span>
            </span>
            <span className="hidden text-[11px] text-slate-400 sm:block">
              Real-Time Cricket Match Centre
            </span>
          </div>
        </button>

        <nav className="hidden items-center gap-1 md:flex" aria-label="Primary">
          <button
            type="button"
            onClick={() => handleNav('home')}
            className={`rounded-lg px-3.5 py-2 text-sm font-medium transition ${
              activeSection === 'home'
                ? 'bg-emerald-500/15 text-emerald-300'
                : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
            }`}
          >
            Home
          </button>
          <button
            type="button"
            onClick={() => handleNav('matches')}
            className={`rounded-lg px-3.5 py-2 text-sm font-medium transition ${
              activeSection === 'matches'
                ? 'bg-emerald-500/15 text-emerald-300'
                : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
            }`}
          >
            Matches
          </button>
          <button
            type="button"
            onClick={() => handleNav('leaderboard')}
            className={`rounded-lg px-3.5 py-2 text-sm font-medium transition ${
              activeSection === 'leaderboard'
                ? 'bg-emerald-500/15 text-emerald-300'
                : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
            }`}
          >
            Leaderboard
          </button>
          {user?.role === 'ADMIN' && (
            <button
              type="button"
              onClick={() => handleNav('admin')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3.5 py-2 text-sm font-medium transition ${
                activeSection === 'admin'
                  ? 'bg-emerald-500/15 text-emerald-300'
                  : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
              }`}
            >
              <ShieldCheck className="h-4 w-4 text-emerald-400" />
              Admin
            </button>
          )}
        </nav>

        <div className="hidden items-center gap-2.5 md:flex">
          {isOffline ? (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/15 px-2.5 py-1 text-xs font-medium text-amber-300 ring-1 ring-amber-500/30">
              <WifiOff className="h-3.5 w-3.5" />
              Offline Cache
            </span>
          ) : (
            health && (
              <span
                title={health.message}
                className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium ring-1 ${
                  health.ok
                    ? 'bg-emerald-500/10 text-emerald-300 ring-emerald-500/30'
                    : 'bg-amber-500/10 text-amber-300 ring-amber-500/30'
                }`}
              >
                <Activity className="h-3.5 w-3.5" />
                {health.ok ? 'API Online' : 'API Status'}
              </span>
            )
          )}

          {canInstall && onInstall && (
            <button
              type="button"
              onClick={onInstall}
              className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-500/40 bg-emerald-500/10 px-2.5 py-1.5 text-xs font-semibold text-emerald-300 transition hover:bg-emerald-500/20"
            >
              <Download className="h-3.5 w-3.5" />
              Install
            </button>
          )}

          {user ? (
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-2 rounded-lg border border-slate-800 bg-slate-900 px-3 py-1.5 text-xs text-slate-200">
                <User className="h-3.5 w-3.5 text-emerald-400" />
                <span className="font-semibold">{user.username}</span>
                <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px] font-bold text-emerald-300">
                  {user.role}
                </span>
              </span>
              <button
                type="button"
                onClick={onLogout}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-xs font-medium text-slate-200 transition hover:border-rose-500/50 hover:text-white"
              >
                <LogOut className="h-3.5 w-3.5 text-rose-400" />
                Logout
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => handleNav('register')}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-sm font-medium text-slate-200 transition hover:border-emerald-500/50 hover:bg-slate-800 hover:text-white"
              >
                <UserPlus className="h-4 w-4 text-emerald-400" />
                Register
              </button>
              <button
                type="button"
                onClick={() => handleNav('login')}
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500 px-3.5 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400"
              >
                <LogIn className="h-4 w-4" />
                Login
              </button>
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={() => setMobileOpen((prev) => !prev)}
          className="rounded-lg p-2 text-slate-300 hover:bg-slate-800 md:hidden"
          aria-label="Toggle navigation menu"
        >
          {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {mobileOpen && (
        <div className="border-t border-slate-800 bg-slate-950 px-4 py-3 md:hidden">
          <div className="flex flex-col gap-2">
            <button
              type="button"
              onClick={() => handleNav('home')}
              className={`rounded-lg px-3 py-2 text-left text-sm font-medium ${
                activeSection === 'home'
                  ? 'bg-emerald-500/15 text-emerald-300'
                  : 'text-slate-300 hover:bg-slate-800'
              }`}
            >
              Home
            </button>
            <button
              type="button"
              onClick={() => handleNav('matches')}
              className={`rounded-lg px-3 py-2 text-left text-sm font-medium ${
                activeSection === 'matches'
                  ? 'bg-emerald-500/15 text-emerald-300'
                  : 'text-slate-300 hover:bg-slate-800'
              }`}
            >
              Matches
            </button>
            <button
              type="button"
              onClick={() => handleNav('leaderboard')}
              className={`rounded-lg px-3 py-2 text-left text-sm font-medium ${
                activeSection === 'leaderboard'
                  ? 'bg-emerald-500/15 text-emerald-300'
                  : 'text-slate-300 hover:bg-slate-800'
              }`}
            >
              Leaderboard
            </button>
            {user?.role === 'ADMIN' && (
              <button
                type="button"
                onClick={() => handleNav('admin')}
                className={`rounded-lg px-3 py-2 text-left text-sm font-medium ${
                  activeSection === 'admin'
                    ? 'bg-emerald-500/15 text-emerald-300'
                    : 'text-slate-300 hover:bg-slate-800'
                }`}
              >
                Admin Dashboard
              </button>
            )}
            {user ? (
              <button
                type="button"
                onClick={() => {
                  setMobileOpen(false);
                  onLogout();
                }}
                className="mt-1 inline-flex items-center justify-center gap-2 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-sm font-medium text-slate-200"
              >
                <LogOut className="h-4 w-4 text-rose-400" />
                Logout ({user.username})
              </button>
            ) : (
              <div className="mt-1 grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => handleNav('register')}
                  className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-sm font-medium text-slate-200"
                >
                  Register
                </button>
                <button
                  type="button"
                  onClick={() => handleNav('login')}
                  className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 text-sm font-semibold text-slate-950"
                >
                  Login
                </button>
              </div>
            )}
          </div>
        </div>
      )}
    </header>
  );
}
