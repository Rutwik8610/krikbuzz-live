import { API_BASE_URL } from './matchApi';
import type { ChatMessage, ChatWebSocketEvent } from '../types/chat';
import type { CommentaryEntry, CommentaryWebSocketEvent } from '../types/commentary';
import type { MatchUpdateEvent, SocketConnectionState } from '../types/match';
import type { InningsSummary, InningsSummaryWebSocketEvent } from '../types/summary';

export interface MatchSocketCallbacks {
  onUpdate: (event: MatchUpdateEvent) => void;
  onChatMessage?: (message: ChatMessage) => void;
  onCommentary?: (commentary: CommentaryEntry) => void;
  onInningsSummary?: (summary: InningsSummary) => void;
  onStateChange?: (state: SocketConnectionState) => void;
  onError?: (message: string) => void;
}

function buildMatchWebSocketUrl(matchId: string, lastSeq?: number): string {
  const wsBase = API_BASE_URL.replace(/^http:/i, 'ws:').replace(/^https:/i, 'wss:');
  const base = `${wsBase}/ws/matches/${encodeURIComponent(matchId)}`;
  if (typeof lastSeq === 'number' && Number.isInteger(lastSeq) && lastSeq >= 0) {
    return `${base}?lastSeq=${lastSeq}`;
  }
  return base;
}

/**
 * Subscribes to real-time updates for a single match with automatic exponential-backoff
 * reconnection and `lastSeq` replay. Returns a cleanup function that closes the socket.
 */
export function subscribeToMatchUpdates(
  matchId: string,
  callbacks: MatchSocketCallbacks,
): () => void {
  let socket: WebSocket | null = null;
  let reconnectTimer: number | null = null;
  let closedByCaller = false;
  let attempt = 0;
  let highestSeq: number | undefined;

  const clearReconnectTimer = () => {
    if (reconnectTimer !== null) {
      window.clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }
  };

  const connect = () => {
    if (closedByCaller) {
      return;
    }

    callbacks.onStateChange?.(attempt === 0 ? 'connecting' : 'reconnecting');

    try {
      socket = new WebSocket(buildMatchWebSocketUrl(matchId, highestSeq));
    } catch {
      scheduleReconnect('Unable to open live WebSocket connection.');
      return;
    }

    socket.onopen = () => {
      if (closedByCaller) {
        socket?.close();
        return;
      }
      attempt = 0;
      callbacks.onStateChange?.('connected');
    };

    socket.onmessage = (messageEvent) => {
      if (closedByCaller || typeof messageEvent.data !== 'string') {
        return;
      }
      try {
        const parsed = JSON.parse(messageEvent.data) as
          | MatchUpdateEvent
          | ChatWebSocketEvent
          | CommentaryWebSocketEvent
          | InningsSummaryWebSocketEvent;
        if ('eventType' in parsed && parsed.eventType === 'CHAT_MESSAGE' && parsed.message) {
          if (parsed.message.matchId === matchId) {
            callbacks.onChatMessage?.(parsed.message);
          }
          return;
        }
        if ('eventType' in parsed && parsed.eventType === 'COMMENTARY_UPDATE' && parsed.commentary) {
          if (parsed.commentary.matchId === matchId) {
            callbacks.onCommentary?.(parsed.commentary);
          }
          return;
        }
        if (
          'eventType' in parsed &&
          parsed.eventType === 'INNINGS_SUMMARY_UPDATE' &&
          parsed.summary
        ) {
          if (parsed.summary.matchId === matchId) {
            callbacks.onInningsSummary?.(parsed.summary);
          }
          return;
        }
        if ('matchId' in parsed && parsed.matchId === matchId && 'delivery' in parsed && parsed.delivery) {
          const seq = parsed.delivery.sequenceNumber;
          if (typeof seq === 'number' && Number.isFinite(seq)) {
            highestSeq = highestSeq === undefined ? seq : Math.max(highestSeq, seq);
          }
          callbacks.onUpdate(parsed);
        }
      } catch {
        callbacks.onError?.('Received malformed live update payload.');
      }
    };

    socket.onerror = () => {
      callbacks.onError?.('Live WebSocket connection encountered an error.');
    };

    socket.onclose = () => {
      if (closedByCaller) {
        callbacks.onStateChange?.('disconnected');
        return;
      }
      scheduleReconnect();
    };
  };

  const scheduleReconnect = (errorMessage?: string) => {
    if (closedByCaller) {
      return;
    }
    if (errorMessage) {
      callbacks.onError?.(errorMessage);
    }
    attempt += 1;
    const delayMs = Math.min(1000 * 2 ** (attempt - 1), 10000);
    callbacks.onStateChange?.('reconnecting');
    clearReconnectTimer();
    reconnectTimer = window.setTimeout(connect, delayMs);
  };

  connect();

  return () => {
    closedByCaller = true;
    clearReconnectTimer();
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
      socket.close(1000, 'Client closed match view');
    }
    callbacks.onStateChange?.('disconnected');
  };
}
