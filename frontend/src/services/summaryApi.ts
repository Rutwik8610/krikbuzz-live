import { API_BASE_URL, ApiError } from './matchApi';
import type { ApiErrorResponse } from '../types/match';
import type { InningsSummary } from '../types/summary';

export async function getMatchInningsSummaries(matchId: string): Promise<InningsSummary[]> {
  let response: Response;
  try {
    response = await fetch(
      `${API_BASE_URL}/api/matches/${encodeURIComponent(matchId)}/summaries`,
      {
        headers: { 'Content-Type': 'application/json' },
      },
    );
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
    throw new ApiError(
      errorBody?.message || errorBody?.error || `Request failed with status ${response.status}`,
      response.status,
      errorBody?.fieldErrors ?? null,
    );
  }

  return (await response.json()) as InningsSummary[];
}
