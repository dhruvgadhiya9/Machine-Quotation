import { saveSession, type StoredSession } from '../auth/session';

export interface FieldError { field: string; message: string }

export class ApiError extends Error {
  constructor(public status: number, message: string, public fieldErrors: FieldError[] = []) {
    super(message);
  }
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

interface Envelope<T> {
  success: boolean;
  data: T;
  message?: string;
  errors?: FieldError[];
}

let session: StoredSession = { server: '' };
let onExpired: () => void = () => {};
let refreshing: Promise<boolean> | null = null;

export function setSession(s: StoredSession) {
  session = s;
}
export function getSession(): StoredSession {
  return session;
}
export function setSessionExpiredHandler(handler: () => void) {
  onExpired = handler;
}

export function normalizeServer(url: string): string {
  return url.trim().replace(/\/+$/, '');
}

function base(): string {
  return `${normalizeServer(session.server)}/api/v1`;
}

type Params = Record<string, string | number | boolean | undefined | null>;

function query(params?: Params): string {
  if (!params) return '';
  const parts = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`);
  return parts.length ? `?${parts.join('&')}` : '';
}

async function refresh(): Promise<boolean> {
  if (!session.refreshToken) return false;
  try {
    const res = await fetch(`${base()}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ refreshToken: session.refreshToken }),
    });
    if (!res.ok) return false;
    const body = (await res.json()) as Envelope<{ accessToken: string; refreshToken: string }>;
    session = { ...session, accessToken: body.data.accessToken, refreshToken: body.data.refreshToken };
    await saveSession(session);
    return true;
  } catch {
    return false;
  }
}

async function request<T>(method: string, path: string, body?: unknown, params?: Params, retried = false): Promise<T> {
  const isForm = typeof FormData !== 'undefined' && body instanceof FormData;
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (!isForm && body !== undefined) headers['Content-Type'] = 'application/json';
  if (session.accessToken) headers.Authorization = `Bearer ${session.accessToken}`;
  let res: Response;
  try {
    res = await fetch(`${base()}${path}${query(params)}`, {
      method,
      headers,
      body: body === undefined ? undefined : isForm ? (body as FormData) : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Check your connection and the server address.');
  }
  if (res.status === 401 && !retried && !path.startsWith('/auth/login')) {
    refreshing ??= refresh().finally(() => {
      refreshing = null;
    });
    if (await refreshing) return request<T>(method, path, body, params, true);
    onExpired();
    throw new ApiError(401, 'Your session has expired. Please sign in again.');
  }
  let parsed: Envelope<T> | null = null;
  try {
    parsed = (await res.json()) as Envelope<T>;
  } catch {
    parsed = null;
  }
  if (!res.ok) {
    const message = parsed?.message ?? (res.status === 403 ? 'You do not have permission for this action.' : `Request failed (${res.status})`);
    throw new ApiError(res.status, message, parsed?.errors ?? []);
  }
  return (parsed?.data ?? undefined) as T;
}

export const api = {
  get: <T>(path: string, params?: Params) => request<T>('GET', path, undefined, params),
  post: <T>(path: string, body?: unknown, params?: Params) => request<T>('POST', path, body ?? {}, params),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body ?? {}),
  delete: <T>(path: string) => request<T>('DELETE', path),
  upload: <T>(path: string, form: FormData) => request<T>('POST', path, form),
};

export function errorMessage(e: unknown): string {
  if (e instanceof ApiError) {
    if (e.fieldErrors.length) return `${e.message}\n${e.fieldErrors.map((f) => `• ${f.message}`).join('\n')}`;
    return e.message;
  }
  return e instanceof Error ? e.message : 'Something went wrong';
}
