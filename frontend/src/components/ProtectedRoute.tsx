import type { ReactNode } from 'react';
import { Loader2, Lock, ShieldAlert } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import type { UserRole } from '../types/auth';

interface ProtectedRouteProps {
  allowedRoles?: UserRole[];
  onRequireLogin: () => void;
  children: ReactNode;
}

export function ProtectedRoute({
  allowedRoles,
  onRequireLogin,
  children,
}: ProtectedRouteProps) {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="flex items-center justify-center rounded-2xl border border-slate-800 bg-slate-900/60 py-14">
        <Loader2 className="h-5 w-5 animate-spin text-emerald-400" />
        <span className="ml-2.5 text-sm text-slate-300">Verifying session...</span>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="mx-auto max-w-md rounded-2xl border border-slate-800 bg-slate-900/70 p-6 text-center">
        <Lock className="mx-auto h-8 w-8 text-amber-400" />
        <h2 className="mt-3 text-lg font-semibold text-white">Authentication Required</h2>
        <p className="mt-1 text-sm text-slate-400">
          Please sign in to access this protected section.
        </p>
        <button
          type="button"
          onClick={onRequireLogin}
          className="mt-4 inline-flex items-center justify-center rounded-xl bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400"
        >
          Go to Login
        </button>
      </div>
    );
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <div className="mx-auto max-w-md rounded-2xl border border-rose-500/30 bg-rose-500/10 p-6 text-center">
        <ShieldAlert className="mx-auto h-8 w-8 text-rose-400" />
        <h2 className="mt-3 text-lg font-semibold text-white">Admin Access Required</h2>
        <p className="mt-1 text-sm text-rose-200">
          Your account ({user.role}) does not have permission to access the Admin Dashboard.
        </p>
      </div>
    );
  }

  return <>{children}</>;
}
