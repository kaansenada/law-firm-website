import { inspect } from 'node:util';
import { afterEach, beforeEach, describe, expect, it, vi, type MockInstance } from 'vitest';
import type { Office } from './api/client';
import { FALLBACK_SITE_NAME } from './site';

const OFFICE: Office = {
  name: 'Örnek Hukuk Bürosu',
  address: 'Örnek Mahallesi, Deneme Caddesi No: 1, İstanbul',
  phone: '+90 (212) 000 00 00',
  embedUrl: 'https://www.google.com/maps/embed/v1/place?q=example',
  directionsUrl: 'https://www.google.com/maps/dir/?api=1&destination=example',
  openingHours: ['Pazartesi: 09:00–18:00'],
  openingPeriods: [{ days: ['MONDAY'], opens: '09:00', closes: '18:00' }],
  latitude: 38.42,
  longitude: 27.14,
};

const ERROR_BODY_TEXT = 'internal detail that must not be logged';

let warn: MockInstance<typeof console.warn>;

async function freshOfficeModule() {
  vi.resetModules();
  return import('./office');
}

function okResponse() {
  return new Response(JSON.stringify(OFFICE), { status: 200, headers: { 'Content-Type': 'application/json' } });
}

function loggedText(): string {
  return warn.mock.calls.map((call) => call.join(' ')).join('\n');
}

beforeEach(() => {
  warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

describe('loadOffice', () => {
  it('returns the office and requests it from the build-time base URL with a timeout signal', async () => {
    vi.stubEnv('BFF_BUILD_BASE_URL', '');
    const fetchMock = vi.fn(async (_url: string, _init?: RequestInit) => okResponse());
    vi.stubGlobal('fetch', fetchMock);
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toEqual(OFFICE);
    expect(fetchMock).toHaveBeenCalledWith('http://localhost:8080/api/v1/office', expect.anything());
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toBeInstanceOf(AbortSignal);
    expect(warn).not.toHaveBeenCalled();
  });

  it('logs the HTTP status but never the response body on a 500', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(ERROR_BODY_TEXT, { status: 500 })));
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toBeNull();
    expect(loggedText()).toContain('HTTP 500');
    expect(loggedText()).not.toContain(ERROR_BODY_TEXT);
  });

  it('reports a timeout when the BFF does not answer in time', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new DOMException('timed out', 'TimeoutError'))));
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toBeNull();
    expect(loggedText()).toContain('no answer within 5000 ms');
  });

  it('reports an unreachable BFF when fetch rejects with a network error', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('fetch failed'))));
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toBeNull();
    expect(loggedText()).toContain('BFF unreachable');
  });

  it('shares one request between callers after a success', async () => {
    const fetchMock = vi.fn(async () => okResponse());
    vi.stubGlobal('fetch', fetchMock);
    const { loadOffice } = await freshOfficeModule();

    await Promise.all([loadOffice(), loadOffice()]);
    await loadOffice();
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['HTTP 500', async () => new Response(ERROR_BODY_TEXT, { status: 500 })],
    ['not valid JSON', async () => new Response(ERROR_BODY_TEXT, { status: 200 })],
    ['BFF unreachable', async () => Promise.reject(new TypeError('fetch failed'))],
  ])('stops a build on "%s", says how to fix it and never shows the response body', async (reason, answer) => {
    vi.stubEnv('DEV', false);
    vi.stubEnv('ALLOW_MISSING_OFFICE', '');
    vi.stubGlobal('fetch', vi.fn(answer));
    const { loadOffice, loadSiteName } = await freshOfficeModule();

    const error = await loadOffice().catch((failure: unknown) => failure);

    expect(error).toBeInstanceOf(Error);
    expect(String(error)).toContain(reason);
    expect(String(error)).toContain('BFF_BUILD_BASE_URL');
    expect(String(error)).toContain('ALLOW_MISSING_OFFICE=true');
    expect(inspect(error)).not.toContain(ERROR_BODY_TEXT);
    await expect(loadSiteName()).rejects.toBe(error);
  });

  it('with ALLOW_MISSING_OFFICE=true a build warns once and later pages do not wait again', async () => {
    vi.stubEnv('DEV', false);
    vi.stubEnv('ALLOW_MISSING_OFFICE', 'true');
    const fetchMock = vi.fn(async () => Promise.reject(new TypeError('fetch failed')));
    vi.stubGlobal('fetch', fetchMock);
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toBeNull();
    expect(await loadOffice()).toBeNull();
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(warn).toHaveBeenCalledTimes(1);
  });

  it('does not cache a failure in dev, so the next call retries', async () => {
    vi.stubEnv('DEV', true);
    const fetchMock = vi
      .fn<() => Promise<Response>>()
      .mockRejectedValueOnce(new TypeError('fetch failed'))
      .mockResolvedValueOnce(okResponse());
    vi.stubGlobal('fetch', fetchMock);
    const { loadOffice } = await freshOfficeModule();

    expect(await loadOffice()).toBeNull();
    expect(await loadOffice()).toEqual(OFFICE);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});

describe('loadSiteName', () => {
  it('uses the office name from the BFF', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => okResponse()));
    const { loadSiteName } = await freshOfficeModule();
    expect(await loadSiteName()).toBe(OFFICE.name);
  });

  it('falls back to the fictional name when the office is not available', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('fetch failed'))));
    const { loadSiteName } = await freshOfficeModule();
    expect(await loadSiteName()).toBe(FALLBACK_SITE_NAME);
  });
});

describe('buildTimeBaseUrl', () => {
  it('falls back to the local BFF when no override is set', async () => {
    vi.stubEnv('BFF_BUILD_BASE_URL', '');
    const { buildTimeBaseUrl } = await freshOfficeModule();
    expect(buildTimeBaseUrl()).toBe('http://localhost:8080/api/v1');
  });

  it('trims whitespace and trailing slashes from the override', async () => {
    vi.stubEnv('BFF_BUILD_BASE_URL', '  http://bff.test:9000/api/v1///  ');
    const { buildTimeBaseUrl } = await freshOfficeModule();
    expect(buildTimeBaseUrl()).toBe('http://bff.test:9000/api/v1');
  });
});

describe('telHref', () => {
  it('keeps only digits and the plus sign', async () => {
    const { telHref } = await freshOfficeModule();
    expect(telHref('+90 (212) 000-00 00')).toBe('tel:+902120000000');
  });
});
