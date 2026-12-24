export interface ChatMessage {
  id: string;
  matchId: string;
  senderId: string;
  username: string;
  content: string;
  createdAt: string;
}

export interface ChatWebSocketEvent {
  eventType: 'CHAT_MESSAGE';
  message: ChatMessage;
}
