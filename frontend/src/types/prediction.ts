export type PredictionCategory =
  | 'MATCH_WINNER'
  | 'TOP_BATSMAN'
  | 'HIGHEST_WICKET_TAKER'
  | 'TOTAL_MATCH_RUNS'
  | 'NEXT_BALL_RUNS'
  | 'NEXT_BALL_WICKET'
  | 'NEXT_BALL_BOUNDARY'
  | 'NEXT_BALL_SIX'
  | 'NEXT_OVER_RUNS'
  | 'NEXT_OVER_SIX'
  | 'NEXT_OVER_FOUR'
  | 'NEXT_OVER_WICKET'
  | 'NEXT_OVER_WICKET_COUNT'
  | 'NEXT_OVER_EXTRAS'
  | 'INNINGS_POWERPLAY_RUNS'
  | 'INNINGS_TOTAL_RUNS'
  | 'INNINGS_TOTAL_WICKETS';

export type PredictionStatus = 'PENDING' | 'WON' | 'PARTIAL' | 'LOST' | 'VOID';

export interface Prediction {
  id: string;
  matchId: string;
  userId: string;
  username: string;
  category: PredictionCategory;
  targetInnings: number | null;
  targetOverNumber: number | null;
  targetSequenceNumber: number | null;
  predictedValue: string;
  status: PredictionStatus;
  pointsAwarded: number;
  actualOutcome: string | null;
  evaluated: boolean;
  createdAt: string;
  evaluatedAt: string | null;
}

export interface PredictionOptions {
  matchId: string;
  teamA: string;
  teamB: string;
  players: string[];
  matchStatus: string;
  predictionDeadline: string | null;
  predictionsLocked: boolean;
  currentInnings: number;
  nextPredictableSequence: number | null;
  nextPredictableOver: number | null;
  nextPredictableOverInnings: number | null;
  nextPredictableInnings: number | null;
  powerplayOvers: number;
  pointsConfig: Record<string, number>;
}

export interface SubmitPredictionRequest {
  category: PredictionCategory;
  predictedValue: string;
  targetInnings?: number;
  targetOverNumber?: number;
  targetSequenceNumber?: number;
}

export interface LeaderboardEntry {
  rank: number;
  userId: string;
  username: string;
  points: number;
  correctPredictions: number;
  totalPredictions: number;
}

export interface LeaderboardPage {
  scope: 'GLOBAL' | 'MATCH';
  matchId: string | null;
  content: LeaderboardEntry[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
