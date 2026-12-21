import { useState, type FormEvent } from 'react';
import { Loader2, PlusCircle } from 'lucide-react';
import { ApiError } from '../services/matchApi';
import type { CreateMatchRequest, MatchType, TossDecision } from '../types/match';

interface CreateMatchFormProps {
  onCreate: (payload: CreateMatchRequest) => Promise<void>;
}

const MATCH_TYPES: MatchType[] = ['T20', 'ODI', 'TEST'];

export function CreateMatchForm({ onCreate }: CreateMatchFormProps) {
  const [teamA, setTeamA] = useState('');
  const [teamB, setTeamB] = useState('');
  const [venue, setVenue] = useState('');
  const [matchType, setMatchType] = useState<MatchType>('T20');
  const [tossWinner, setTossWinner] = useState('');
  const [tossDecision, setTossDecision] = useState<TossDecision | ''>('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setFieldErrors({});

    const trimmedA = teamA.trim();
    const trimmedB = teamB.trim();
    const trimmedVenue = venue.trim();
    const trimmedTossWinner = tossWinner.trim();

    if (trimmedA && trimmedB && trimmedA.toLowerCase() === trimmedB.toLowerCase()) {
      setFormError('Team A and Team B must be different.');
      return;
    }

    if (tossDecision && !trimmedTossWinner) {
      setFormError('Please specify the toss winner when selecting a toss decision.');
      return;
    }

    const payload: CreateMatchRequest = {
      teamA: trimmedA,
      teamB: trimmedB,
      venue: trimmedVenue,
      matchType,
      ...(trimmedTossWinner ? { tossWinner: trimmedTossWinner } : {}),
      ...(tossDecision ? { tossDecision } : {}),
    };

    setSubmitting(true);
    try {
      await onCreate(payload);
      setTeamA('');
      setTeamB('');
      setVenue('');
      setMatchType('T20');
      setTossWinner('');
      setTossDecision('');
    } catch (error) {
      if (error instanceof ApiError) {
        setFormError(error.message);
        if (error.fieldErrors) {
          setFieldErrors(error.fieldErrors);
        }
      } else if (error instanceof Error) {
        setFormError(error.message);
      } else {
        setFormError('Failed to create match.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
      <div className="mb-5 flex items-center gap-2.5">
        <PlusCircle className="h-5 w-5 text-emerald-400" />
        <h2 className="text-lg font-semibold text-white">Create New Match</h2>
      </div>

      {formError && (
        <div
          role="alert"
          className="mb-4 rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-sm text-rose-200"
        >
          {formError}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="teamA" className="mb-1.5 block text-xs font-medium text-slate-300">
              Team A *
            </label>
            <input
              id="teamA"
              type="text"
              required
              minLength={2}
              maxLength={100}
              placeholder="e.g. India"
              value={teamA}
              onChange={(e) => setTeamA(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
            />
            {fieldErrors.teamA && (
              <p className="mt-1 text-xs text-rose-400">{fieldErrors.teamA}</p>
            )}
          </div>

          <div>
            <label htmlFor="teamB" className="mb-1.5 block text-xs font-medium text-slate-300">
              Team B *
            </label>
            <input
              id="teamB"
              type="text"
              required
              minLength={2}
              maxLength={100}
              placeholder="e.g. Australia"
              value={teamB}
              onChange={(e) => setTeamB(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
            />
            {fieldErrors.teamB && (
              <p className="mt-1 text-xs text-rose-400">{fieldErrors.teamB}</p>
            )}
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="venue" className="mb-1.5 block text-xs font-medium text-slate-300">
              Venue *
            </label>
            <input
              id="venue"
              type="text"
              required
              minLength={2}
              maxLength={150}
              placeholder="e.g. Wankhede Stadium"
              value={venue}
              onChange={(e) => setVenue(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
            />
            {fieldErrors.venue && (
              <p className="mt-1 text-xs text-rose-400">{fieldErrors.venue}</p>
            )}
          </div>

          <div>
            <label htmlFor="matchType" className="mb-1.5 block text-xs font-medium text-slate-300">
              Match Type *
            </label>
            <select
              id="matchType"
              value={matchType}
              onChange={(e) => setMatchType(e.target.value as MatchType)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white focus:border-emerald-500 focus:outline-none"
            >
              {MATCH_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type}
                </option>
              ))}
            </select>
            {fieldErrors.matchType && (
              <p className="mt-1 text-xs text-rose-400">{fieldErrors.matchType}</p>
            )}
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="tossWinner" className="mb-1.5 block text-xs font-medium text-slate-300">
              Toss Winner (Optional)
            </label>
            <input
              id="tossWinner"
              type="text"
              maxLength={100}
              placeholder="Must match Team A or Team B"
              value={tossWinner}
              onChange={(e) => setTossWinner(e.target.value)}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none"
            />
            {fieldErrors.tossWinner && (
              <p className="mt-1 text-xs text-rose-400">{fieldErrors.tossWinner}</p>
            )}
          </div>

          <div>
            <label htmlFor="tossDecision" className="mb-1.5 block text-xs font-medium text-slate-300">
              Toss Decision (Optional)
            </label>
            <select
              id="tossDecision"
              value={tossDecision}
              onChange={(e) => setTossDecision(e.target.value as TossDecision | '')}
              className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white focus:border-emerald-500 focus:outline-none"
            >
              <option value="">Not decided</option>
              <option value="BAT">BAT</option>
              <option value="BOWL">BOWL</option>
            </select>
          </div>
        </div>

        <button
          type="submit"
          disabled={submitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-emerald-500 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {submitting ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" />
              Creating Match...
            </>
          ) : (
            <>
              <PlusCircle className="h-4 w-4" />
              Create Match
            </>
          )}
        </button>
      </form>
    </section>
  );
}
