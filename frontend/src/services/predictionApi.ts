import { getStoredToken } from './authApi';
import { API_BASE_URL, ApiError } from './matchApi';
import type { ApiErrorResponse } from '../types/match';
import type {
  LeaderboardPage,
  Prediction,
  PredictionOptions,
  SubmitPredictionRequest,
} from '../types/prediction';

async function predictionRequest<T>(path: string, init?: RequestInit): Promise<T> {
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

export function getPredictionOptions(matchId: string): Promise<PredictionOptions> {
  return predictionRequest<PredictionOptions>(
    `/api/matches/${encodeURIComponent(matchId)}/predictions/options`,
  );
}

export function getMyMatchPredictions(matchId: string): Promise<Prediction[]> {
  return predictionRequest<Prediction[]>(
    `/api/matches/${encodeURIComponent(matchId)}/predictions/me`,
  );
}

export function submitPrediction(
  matchId: string,
  payload: SubmitPredictionRequest,
): Promise<Prediction> {
  return predictionRequest<Prediction>(
    `/api/matches/${encodeURIComponent(matchId)}/predictions`,
    {
      method: 'POST',
      body: JSON.stringify(payload),
    },
  );
}

export function getGlobalLeaderboard(page = 0, size = 10): Promise<LeaderboardPage> {
  return predictionRequest<LeaderboardPage>(`/api/leaderboard?page=${page}&size=${size}`);
}

export function getMatchLeaderboard(
  matchId: string,
  page = 0,
  size = 10,
): Promise<LeaderboardPage> {
  return predictionRequest<LeaderboardPage>(
    `/api/matches/${encodeURIComponent(matchId)}/leaderboard?page=${page}&size=${size}`,
  );
}
