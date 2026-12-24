import { API_BASE_URL, ApiError } from './matchApi';
import type { CommentaryEntry } from '../types/commentary';
import type { ApiErrorResponse } from '../types/match';

export async function getMatchCommentary(matchId: string): Promise<CommentaryEntry[]> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/matches/${encodeURIComponent(matchId)}/commentary`);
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

  return (await response.json()) as CommentaryEntry[];
}
