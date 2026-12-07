import type {
  ApplicationDetail,
  ApplicationStatus,
  ApplicationSummary,
  Catalog,
  CreateApplicationRequest,
  CurrentUser,
  DecisionRequest,
  Page,
} from './types';

/** An error response from the API. The backend sends RFC 9457 Problem Details. */
export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

let authToken: string | null = null;
let onUnauthorized: () => void = () => {};

export function setAuthToken(token: string | null) {
  authToken = token;
}

/** Called when an authenticated request gets 401 (e.g. credentials changed), so the app can log out. */
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

/** Encodes "user:password" as UTF-8 base64 (plain btoa fails on non-Latin-1 characters). */
export function basicToken(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  return btoa(String.fromCharCode(...bytes));
}

async function request<T>(path: string, init: RequestInit = {}, token = authToken): Promise<T> {
  const headers = new Headers(init.headers);
  // Tells the backend not to send a WWW-Authenticate challenge (which opens the browser's own login dialog).
  headers.set('X-Requested-With', 'XMLHttpRequest');
  headers.set('Accept', 'application/json');
  if (init.body) headers.set('Content-Type', 'application/json');
  if (token) headers.set('Authorization', `Basic ${token}`);

  const response = await fetch(`/api/v1${path}`, { ...init, headers });

  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    if (response.status === 401 && token === authToken && authToken) onUnauthorized();
    throw new ApiError(
      response.status,
      problem.detail ?? problem.title ?? `Request failed (${response.status})`,
      problem.errors ?? {},
    );
  }
  return response.json() as Promise<T>;
}

export const api = {
  /** Checks credentials before they are stored. */
  me: (token?: string) => request<CurrentUser>('/me', {}, token),

  catalog: () => request<Catalog>('/catalog'),

  listApplications: (params: { status?: ApplicationStatus; page: number; size: number }) => {
    const query = new URLSearchParams({ page: String(params.page), size: String(params.size) });
    if (params.status) query.set('status', params.status);
    return request<Page<ApplicationSummary>>(`/applications?${query}`);
  },

  getApplication: (id: number) => request<ApplicationDetail>(`/applications/${id}`),

  createApplication: (body: CreateApplicationRequest) =>
    request<ApplicationDetail>('/applications', { method: 'POST', body: JSON.stringify(body) }),

  decide: (id: number, body: DecisionRequest) =>
    request<ApplicationDetail>(`/applications/${id}/decisions`, { method: 'POST', body: JSON.stringify(body) }),
};
