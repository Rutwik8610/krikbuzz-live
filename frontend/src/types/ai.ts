export interface AskMatchRequest {
  question: string;
}

export interface AskMatchResponse {
  matchId: string;
  question: string;
  answer: string;
  provider: string;
  model: string;
  answeredAt: string;
}
