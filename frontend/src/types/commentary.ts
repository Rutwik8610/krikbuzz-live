export interface CommentaryEntry {
  id: string;
  matchId: string;
  deliveryId: string;
  sequenceNumber: number;
  innings: number;
  overNumber: number;
  ballNumber: number;
  commentaryText: string;
  aiGenerated: boolean;
  createdAt: string;
}

export interface CommentaryWebSocketEvent {
  eventType: 'COMMENTARY_UPDATE';
  commentary: CommentaryEntry;
}
