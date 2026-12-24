export interface InningsSummary {
  id: string;
  matchId: string;
  innings: number;
  battingTeam: string;
  summaryText: string;
  highlights: string[];
  aiGenerated: boolean;
  createdAt: string;
}

export interface InningsSummaryWebSocketEvent {
  eventType: 'INNINGS_SUMMARY_UPDATE';
  matchId: string;
  summary: InningsSummary;
  timestamp: string;
}
