import type { CommentaryEntry } from '../types/commentary';
import type { Delivery, Match } from '../types/match';
import type { InningsSummary } from '../types/summary';

const MATCHES_CACHE_KEY = 'krikbuzz_offline_matches_v1';
const SNAPSHOT_PREFIX = 'krikbuzz_offline_match_snapshot_v1_';

export interface CachedMatchSnapshot {
  match: Match;
  deliveries: Delivery[];
  commentaries: CommentaryEntry[];
  summaries: InningsSummary[];
  cachedAt: string;
}

export function cacheMatches(matches: Match[]): void {
  if (typeof window === 'undefined') return;
  try {
    window.localStorage.setItem(MATCHES_CACHE_KEY, JSON.stringify(matches));
  } catch {
    // Ignore quota errors
  }
}

export function getCachedMatches(): Match[] | null {
  if (typeof window === 'undefined') return null;
  try {
    const raw = window.localStorage.getItem(MATCHES_CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as unknown;
    return Array.isArray(parsed) ? (parsed as Match[]) : null;
  } catch {
    return null;
  }
}

export function cacheMatchSnapshot(
  matchId: string,
  snapshot: Omit<CachedMatchSnapshot, 'cachedAt'>,
): void {
  if (typeof window === 'undefined') return;
  try {
    const payload: CachedMatchSnapshot = {
      ...snapshot,
      cachedAt: new Date().toISOString(),
    };
    window.localStorage.setItem(`${SNAPSHOT_PREFIX}${matchId}`, JSON.stringify(payload));
  } catch {
    // Ignore quota errors
  }
}

export function getCachedMatchSnapshot(matchId: string): CachedMatchSnapshot | null {
  if (typeof window === 'undefined') return null;
  try {
    const raw = window.localStorage.getItem(`${SNAPSHOT_PREFIX}${matchId}`);
    if (!raw) return null;
    return JSON.parse(raw) as CachedMatchSnapshot;
  } catch {
    return null;
  }
}
