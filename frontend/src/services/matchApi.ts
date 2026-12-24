import { getStoredToken } from './authApi';
import type {
  ApiErrorResponse,
  CreateMatchRequest,
  Delivery,
  HealthCheckResult,
  Match,
  MatchStatus,
} from '../types/match';

const rawBaseUrl = import.meta.env.VITE_API_BASE_URL as string | undefined;
export const API_BASE_URL = (rawBaseUrl?.trim() || 'http://localhost:8080').replace(/\/+$/, '');

export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors?: Record<string, string> | null;

  constructor(message: string, status: number, fieldErrors?: Record<string, string> | null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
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

export function getMatches(): Promise<Match[]> {
  return request<Match[]>('/api/matches');
}

export function getMatchesByStatus(status: MatchStatus): Promise<Match[]> {
  return request<Match[]>(`/api/matches/status/${encodeURIComponent(status)}`);
}

export function getMatchById(id: string): Promise<Match> {
  return request<Match>(`/api/matches/${encodeURIComponent(id)}`);
}

export function getMatchDeliveries(matchId: string): Promise<Delivery[]> {
  return request<Delivery[]>(`/api/matches/${encodeURIComponent(matchId)}/deliveries`);
}

export function createMatch(payload: CreateMatchRequest): Promise<Match> {
  return request<Match>('/api/matches', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export async function checkHealth(): Promise<HealthCheckResult> {
  try {
    const response = await fetch(`${API_BASE_URL}/api/health`);
    if (response.ok) {
      return { ok: true, statusCode: response.status, message: 'Backend Online' };
    }
    return {
      ok: false,
      statusCode: response.status,
      message: `Health endpoint returned ${response.status}`,
    };
  } catch {
    return { ok: false, message: 'Backend unreachable' };
  }
}
