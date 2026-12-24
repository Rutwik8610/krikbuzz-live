import { getStoredToken } from './authApi';
import { API_BASE_URL, ApiError } from './matchApi';
import type { ChatMessage } from '../types/chat';
import type { ApiErrorResponse } from '../types/match';

async function chatRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const token = getStoredToken();
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(init?.headers ?? {}),
      },
    });
  } catch {
    throw new ApiError(
      `Unable to reach backend at ${API_BASE_URL}. Ensure the Spring Boot server is running.`,
      0,
    );
  }

  if (!response.ok) {
    let errorBody: ApiErrorResponse | null = null;
    try {
      errorBody = (await response.json()) as ApiErrorResponse;
    } catch {
      errorBody = null;
    }
    const message =
      errorBody?.message ||
      errorBody?.error ||
      `Request failed with status ${response.status}`;
    throw new ApiError(message, response.status, errorBody?.fieldErrors ?? null);
  }

  return (await response.json()) as T;
}

export function getChatHistory(matchId: string): Promise<ChatMessage[]> {
  return chatRequest<ChatMessage[]>(`/api/matches/${encodeURIComponent(matchId)}/chat`);
}

export function sendChatMessage(matchId: string, content: string): Promise<ChatMessage> {
  return chatRequest<ChatMessage>(`/api/matches/${encodeURIComponent(matchId)}/chat`, {
    method: 'POST',
    body: JSON.stringify({ content }),
  });
}
