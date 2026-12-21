export type MatchType = 'T20' | 'ODI' | 'TEST';

export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED';

export type TossDecision = 'BAT' | 'BOWL';

export interface Match {
  id: string;
  teamA: string;
  teamB: string;
  venue: string;
  matchType: MatchType;
  status: MatchStatus;
  teamAScore: number;
  teamAWickets: number;
  teamAOvers: number;
  teamBScore: number;
  teamBWickets: number;
  teamBOvers: number;
  currentInnings: number;
  tossWinner: string | null;
  tossDecision: TossDecision | null;
  createdAt: string;
}

export interface CreateMatchRequest {
  teamA: string;
  teamB: string;
  venue: string;
  matchType: MatchType;
  tossWinner?: string;
  tossDecision?: TossDecision;
}

export interface ApiErrorResponse {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  fieldErrors?: Record<string, string> | null;
}

export interface HealthCheckResult {
  ok: boolean;
  statusCode?: number;
  message: string;
}
