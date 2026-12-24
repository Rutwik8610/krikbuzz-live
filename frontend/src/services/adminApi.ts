import { getStoredToken } from './authApi';
import { API_BASE_URL, ApiError } from './matchApi';
import type { AuthUser, UserRole } from '../types/auth';
import type {
  AdminOverview,
  ApiErrorResponse,
  Match,
  UpdateMatchRequest,
} from '../types/match';

async function adminRequest<T>(path: string, init?: RequestInit): Promise<T> {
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

export function getAdminOverview(): Promise<AdminOverview> {
  return adminRequest<AdminOverview>('/api/admin/overview');
}

export function getAdminUsers(): Promise<AuthUser[]> {
  return adminRequest<AuthUser[]>('/api/admin/users');
}

export function updateUserRole(userId: string, role: UserRole): Promise<AuthUser> {
  return adminRequest<AuthUser>(`/api/admin/users/${encodeURIComponent(userId)}/role`, {
    method: 'PATCH',
    body: JSON.stringify({ role }),
  });
}

export function updateUpcomingMatch(id: string, payload: UpdateMatchRequest): Promise<Match> {
  return adminRequest<Match>(`/api/matches/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function startMatch(id: string): Promise<Match> {
  return adminRequest<Match>(`/api/matches/${encodeURIComponent(id)}/start`, {
    method: 'PATCH',
  });
}

export function cancelMatch(id: string): Promise<Match> {
  return adminRequest<Match>(`/api/matches/${encodeURIComponent(id)}/cancel`, {
    method: 'PATCH',
  });
}
