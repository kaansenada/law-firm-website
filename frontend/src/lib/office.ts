import { ApiError, getOffice, type Office } from './api/client';

const DEFAULT_BUILD_BASE_URL = 'http://localhost:8080/api/v1';
const BUILD_FETCH_TIMEOUT_MS = 5000;

let officePromise: Promise<Office | null> | undefined;

export function buildTimeBaseUrl(): string {
  const override = import.meta.env.BFF_BUILD_BASE_URL?.trim();
  return (override ? override : DEFAULT_BUILD_BASE_URL).replace(/\/+$/, '');
}

function failureReason(error: unknown): string {
  if (error instanceof ApiError) return `HTTP ${error.status}`;
  if (error instanceof Error && error.name === 'TimeoutError') return `no answer within ${BUILD_FETCH_TIMEOUT_MS} ms`;
  if (error instanceof TypeError) return 'BFF unreachable';
  return 'unknown error';
}

async function fetchOfficeOnce(): Promise<Office | null> {
  try {
    return await getOffice(buildTimeBaseUrl(), AbortSignal.timeout(BUILD_FETCH_TIMEOUT_MS));
  } catch (error) {
    // WHY: only the failure kind is logged, never the response body, so no office or personal data reaches build logs.
    console.warn(`[office] GET /office failed at build time (${failureReason(error)}); the office block is left out.`);
    return null;
  }
}

// WHY: several components on several pages need the office data; caching the promise means one request and one warning per build.
export function loadOffice(): Promise<Office | null> {
  officePromise ??= fetchOfficeOnce();
  return officePromise;
}

export function telHref(phone: string): string {
  return `tel:${phone.replace(/[^0-9+]/g, '')}`;
}
