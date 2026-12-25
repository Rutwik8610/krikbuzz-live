export type MatchType = 'T20' | 'ODI' | 'TEST';

export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED' | 'CANCELLED';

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
  currentStriker: string | null;
  currentNonStriker: string | null;
  currentBowler: string | null;
  lastCompletedOverBowler: string | null;
  targetScore: number | null;
  result: string | null;
  predictionDeadline?: string | null;
  predictionsLocked?: boolean;
  teamAPlayers?: string[];
  teamBPlayers?: string[];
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
  nonStriker: string | null;
  bowler: string;
  runsScored: number;
  extras: number;
  extraType: ExtraType;
  isWicket: boolean;
  wicketType: string | null;
  dismissedBatsman: string | null;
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
  dismissalText?: string | null;
  isCurrent: boolean;
  isNonStriker: boolean;
}

export interface BowlerStats {
  name: string;
  overs: string;
  legalBalls: number;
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

export interface MatchUpdateEvent {
  matchId: string;
  innings: number;
  status: MatchStatus;
  delivery: Delivery;
  teamAScore: number;
  teamAWickets: number;
  teamAOvers: number;
  teamBScore: number;
  teamBWickets: number;
  teamBOvers: number;
  currentStriker: string | null;
  currentNonStriker: string | null;
  currentBowler: string | null;
  lastCompletedOverBowler: string | null;
  targetScore: number | null;
  result: string | null;
  timestamp: string;
}

export interface UpdateMatchRequest {
  teamA: string;
  teamB: string;
  venue: string;
  matchType: MatchType;
  tossWinner?: string;
  tossDecision?: TossDecision;
}

export interface AdminOverview {
  totalMatches: number;
  liveMatches: number;
  upcomingMatches: number;
  completedMatches: number;
  cancelledMatches: number;
  totalUsers: number;
  recentMatches: Match[];
}

export type SocketConnectionState = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';
