import { checkedBffBaseUrl } from './baseUrl';
import type { components } from './schema';

export type ContactRequest = components['schemas']['ContactRequest'];
export type ContactAccepted = components['schemas']['ContactAccepted'];
export type Problem = components['schemas']['Problem'];
export type ValidationProblem = components['schemas']['ValidationProblem'];
export type FieldError = NonNullable<ValidationProblem['errors']>[number];
export type Office = components['schemas']['Office'];
export type ReviewsResponse = components['schemas']['ReviewsResponse'];

const DEFAULT_BASE_URL = '/api/v1';
export const CONTACT_TIMEOUT_MS = 15_000;
export const REVIEWS_TIMEOUT_MS = 10_000;

export function apiBaseUrl(): string {
  return checkedBffBaseUrl(import.meta.env.PUBLIC_BFF_BASE_URL) || DEFAULT_BASE_URL;
}

export type ContactResult =
  | { kind: 'accepted'; body: ContactAccepted }
  | { kind: 'validation'; errors: FieldError[] }
  | { kind: 'outdatedNotice' }
  | { kind: 'rateLimited'; retryAfterSeconds: number | null }
  | { kind: 'timedOut' }
  | { kind: 'serverError' }
  | { kind: 'networkError' };

async function readJson<T>(response: Response): Promise<T | null> {
  try {
    return (await response.json()) as T;
  } catch {
    // WHY: the status code already decides the result, so an unreadable body only loses optional detail.
    return null;
  }
}

function parseRetryAfter(value: string | null): number | null {
  if (value === null) return null;
  const seconds = Number.parseInt(value, 10);
  return Number.isFinite(seconds) && seconds >= 0 ? seconds : null;
}

export async function createContactRequest(request: ContactRequest): Promise<ContactResult> {
  const timeout = AbortSignal.timeout(CONTACT_TIMEOUT_MS);
  let response: Response;
  try {
    response = await fetch(`${apiBaseUrl()}/contact-requests`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json, application/problem+json' },
      body: JSON.stringify(request),
      signal: timeout,
    });
  } catch {
    // WHY: after a timeout or a lost connection the BFF may already have stored the message, so the visitor must not be told that it failed.
    return { kind: timeout.aborted ? 'timedOut' : 'networkError' };
  }

  switch (response.status) {
    case 202: {
      const body = await readJson<ContactAccepted>(response);
      return { kind: 'accepted', body: body ?? { status: 'RECEIVED' } };
    }
    case 400: {
      const body = await readJson<ValidationProblem>(response);
      return { kind: 'validation', errors: body?.errors ?? [] };
    }
    case 409:
      return { kind: 'outdatedNotice' };
    case 429:
      return { kind: 'rateLimited', retryAfterSeconds: parseRetryAfter(response.headers.get('Retry-After')) };
    default:
      return { kind: 'serverError' };
  }
}

export class ApiError extends Error {
  constructor(
    readonly operation: string,
    readonly status: number,
  ) {
    super(`${operation} failed with HTTP ${status}`);
  }
}

async function getJson<T>(operation: string, path: string, baseUrl: string, signal?: AbortSignal): Promise<T> {
  const response = await fetch(`${baseUrl}${path}`, { headers: { Accept: 'application/json' }, signal });
  if (!response.ok) throw new ApiError(operation, response.status);
  return (await response.json()) as T;
}

// WHY: build-time callers (office data) run in Node, where a relative URL has no origin, so they pass an absolute base.
export function getOffice(baseUrl: string = apiBaseUrl(), signal?: AbortSignal): Promise<Office> {
  return getJson<Office>('getOffice', '/office', baseUrl, signal);
}

export function getReviews(): Promise<ReviewsResponse> {
  return getJson<ReviewsResponse>('getReviews', '/reviews', apiBaseUrl(), AbortSignal.timeout(REVIEWS_TIMEOUT_MS));
}
