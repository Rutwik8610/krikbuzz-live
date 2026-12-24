import { API_BASE_URL } from './matchApi';
import type { MatchUpdateEvent, SocketConnectionState } from '../types/match';

export interface MatchSocketCallbacks {
  onUpdate: (event: MatchUpdateEvent) => void;
  onStateChange?: (state: SocketConnectionState) => void;
  onError?: (message: string) => void;
}

function buildMatchWebSocketUrl(matchId: string): string {
  const wsBase = API_BASE_URL.replace(/^http:/i, 'ws:').replace(/^https:/i, 'wss:');
  return `${wsBase}/ws/matches/${encodeURIComponent(matchId)}`;
}

/**
 * Subscribes to real-time updates for a single match with automatic exponential-backoff
 * reconnection. Returns a cleanup function that closes the socket and cancels retries.
 */
export function subscribeToMatchUpdates(
  matchId: string,
  callbacks: MatchSocketCallbacks,
): () => void {
  let socket: WebSocket | null = null;
  let reconnectTimer: number | null = null;
  let closedByCaller = false;
  let attempt = 0;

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
      socket = new WebSocket(buildMatchWebSocketUrl(matchId));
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
        const parsed = JSON.parse(messageEvent.data) as MatchUpdateEvent;
        if (parsed && parsed.matchId === matchId && parsed.delivery) {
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
