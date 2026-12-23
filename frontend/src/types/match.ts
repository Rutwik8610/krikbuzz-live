export type MatchType = 'T20' | 'ODI' | 'TEST';

export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED';

export type TossDecision = 'BAT' | 'BOWL';

export type ExtraType = 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';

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

export interface Delivery {
  id: string;
  matchId: string;
  innings: number;
  overNumber: number;
  ballNumber: number;
  sequenceNumber: number;
  batsman: string;
  bowler: string;
  runsScored: number;
  extras: number;
  extraType: ExtraType;
  isWicket: boolean;
  wicketType: string | null;
  commentary: string | null;
  createdAt: string;
}

export interface BatsmanStats {
  name: string;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  strikeRate: number;
  isOut: boolean;
  wicketType: string | null;
  isCurrent: boolean;
}

export interface BowlerStats {
  name: string;
  overs: string;
  maidens: number;
  runsConceded: number;
  wickets: number;
  economy: number;
  isCurrent: boolean;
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
