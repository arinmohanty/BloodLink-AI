import type { ProblemDetail, TokenResponse } from "@/types/api";

/**
 * Fetch wrapper for the BloodLink API.
 *  - injects the in-memory access token + a correlation id
 *  - parses application/problem+json into a typed ApiError
 *  - on 401, refreshes ONCE and replays; parallel 401s queue behind that one refresh
 *
 * The access token lives only in memory (XSS-resistant); the refresh token is an
 * HttpOnly cookie the browser sends to /auth/refresh automatically.
 */

let accessToken: string | null = null;
let onAuthLost: (() => void) | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}
export function getAccessToken(): string | null {
  return accessToken;
}
export function registerAuthLostHandler(handler: () => void) {
  onAuthLost = handler;
}

export class ApiError extends Error {
  constructor(
    public readonly problem: ProblemDetail,
    public readonly httpStatus: number,
  ) {
    super(problem.detail || problem.title);
    this.name = "ApiError";
  }
  /** First field error message, if this was a validation failure. */
  get fieldErrors() {
    return this.problem.errors ?? [];
  }
}

function requestId() {
  return crypto.randomUUID();
}

// Single in-flight refresh shared by all callers that hit 401 simultaneously.
let refreshInFlight: Promise<boolean> | null = null;

async function refreshAccessToken(): Promise<boolean> {
  if (!refreshInFlight) {
    refreshInFlight = fetch("/api/v1/auth/refresh", {
      method: "POST",
      credentials: "include",
      headers: { "X-Request-Id": requestId() },
    })
      .then(async (res) => {
        if (!res.ok) return false;
        const body = (await res.json()) as TokenResponse;
        accessToken = body.accessToken;
        return true;
      })
      .catch(() => false)
      .finally(() => {
        // allow the next 401 wave to trigger a fresh refresh
        setTimeout(() => (refreshInFlight = null), 0);
      });
  }
  return refreshInFlight;
}

interface RequestOptions {
  method?: string;
  body?: unknown;
  // set false for public endpoints so a missing token doesn't trigger refresh churn
  auth?: boolean;
  signal?: AbortSignal;
}

async function raw(path: string, opts: RequestOptions, isRetry = false): Promise<Response> {
  const headers: Record<string, string> = { "X-Request-Id": requestId() };
  if (opts.body !== undefined) headers["Content-Type"] = "application/json";
  if (opts.auth !== false && accessToken) headers["Authorization"] = `Bearer ${accessToken}`;

  const res = await fetch(`/api/v1${path}`, {
    method: opts.method ?? "GET",
    headers,
    credentials: "include",
    body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
    signal: opts.signal,
  });

  if (res.status === 401 && opts.auth !== false && !isRetry) {
    const refreshed = await refreshAccessToken();
    if (refreshed) return raw(path, opts, true);
    onAuthLost?.();
  }
  return res;
}

async function parse<T>(res: Response): Promise<T> {
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  const data = text ? JSON.parse(text) : undefined;
  if (!res.ok) {
    throw new ApiError((data as ProblemDetail) ?? { title: "Request failed", status: res.status }, res.status);
  }
  return data as T;
}

export const api = {
  get: <T>(path: string, opts: RequestOptions = {}) => raw(path, { ...opts, method: "GET" }).then(parse<T>),
  post: <T>(path: string, body?: unknown, opts: RequestOptions = {}) =>
    raw(path, { ...opts, method: "POST", body }).then(parse<T>),
  put: <T>(path: string, body?: unknown, opts: RequestOptions = {}) =>
    raw(path, { ...opts, method: "PUT", body }).then(parse<T>),
  del: <T>(path: string, opts: RequestOptions = {}) => raw(path, { ...opts, method: "DELETE" }).then(parse<T>),
};
