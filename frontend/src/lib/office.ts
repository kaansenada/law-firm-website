import { ApiError, getOffice, type Office } from './api/client';
import { FALLBACK_SITE_NAME } from './site';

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
  if (error instanceof SyntaxError) return 'the answer is not valid JSON';
  return 'unknown error';
}

async function fetchOffice(): Promise<Office | null> {
  try {
    return await getOffice(buildTimeBaseUrl(), AbortSignal.timeout(BUILD_FETCH_TIMEOUT_MS));
  } catch (error) {
    // WHY: only the failure kind is reported, never the original error, because a JSON error quotes the response body.
    const failure = `[office] GET /office failed (${failureReason(error)})`;
    if (!import.meta.env.DEV && import.meta.env.ALLOW_MISSING_OFFICE !== 'true') {
      throw new Error(
        `${failure}. The build stops because the pages would name a fictional office. Start the BFF, check BFF_BUILD_BASE_URL, or set ALLOW_MISSING_OFFICE=true to build without office data.`,
      );
    }
    console.warn(`${failure}; the office block is left out and the fictional name "${FALLBACK_SITE_NAME}" is used.`);
    // WHY: dev recovers once the BFF is up; a build keeps the failure, so later pages do not wait again.
    if (import.meta.env.DEV) officePromise = undefined;
    return null;
  }
}

export function loadOffice(): Promise<Office | null> {
  officePromise ??= fetchOffice();
  return officePromise;
}

export async function loadSiteName(): Promise<string> {
  const office = await loadOffice();
  return office?.name.trim() || FALLBACK_SITE_NAME;
}

export function telHref(phone: string): string {
  return `tel:${phone.replace(/[^0-9+]/g, '')}`;
}
