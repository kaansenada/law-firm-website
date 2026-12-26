import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  ApiError,
  CONTACT_TIMEOUT_MS,
  REVIEWS_TIMEOUT_MS,
  createContactRequest,
  getOffice,
  getReviews,
  type ContactRequest,
} from './client';

const REQUEST: ContactRequest = {
  fullName: 'Deneme Kişi',
  email: 'deneme@example.com',
  phone: null,
  message: 'Bu bir deneme mesajıdır.',
  privacyNoticeRead: true,
  privacyNoticeVersion: '2026-01',
  website: '',
};

function respondWith(status: number, body?: unknown, headers: Record<string, string> = {}) {
  const fetchMock = vi.fn(async () => new Response(body === undefined ? null : JSON.stringify(body), { status, headers }));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('createContactRequest status mapping', () => {
  it('maps 202 to accepted', async () => {
    respondWith(202, { status: 'RECEIVED' });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'accepted', body: { status: 'RECEIVED' } });
  });

  it('maps a 202 without a body to accepted', async () => {
    respondWith(202);
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'accepted', body: { status: 'RECEIVED' } });
  });

  it('maps 400 to validation with the field errors', async () => {
    const errors = [{ field: 'email', message: 'Geçersiz e-posta' }];
    respondWith(400, { status: 400, errors });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'validation', errors });
  });

  it('maps a 400 without errors to an empty list', async () => {
    respondWith(400, { status: 400 });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'validation', errors: [] });
  });

  it('maps 409 to outdatedNotice', async () => {
    respondWith(409, { status: 409 });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'outdatedNotice' });
  });

  it('maps 429 with Retry-After to rateLimited', async () => {
    respondWith(429, { status: 429 }, { 'Retry-After': '120' });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'rateLimited', retryAfterSeconds: 120 });
  });

  it('maps 429 with a missing or invalid Retry-After to an unknown wait', async () => {
    respondWith(429);
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'rateLimited', retryAfterSeconds: null });
    respondWith(429, undefined, { 'Retry-After': 'Wed, 21 Oct 2026 07:28:00 GMT' });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'rateLimited', retryAfterSeconds: null });
  });

  it('maps 500 and other statuses to serverError', async () => {
    respondWith(500, { status: 500 });
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'serverError' });
    respondWith(503);
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'serverError' });
  });

  it('maps a rejected fetch to networkError', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('fetch failed'))));
    expect(await createContactRequest(REQUEST)).toEqual({ kind: 'networkError' });
  });

  it('stops waiting after the timeout and maps it to timedOut, not to networkError', async () => {
    const timer = new AbortController();
    const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(timer.signal);
    vi.stubGlobal(
      'fetch',
      vi.fn((_url: string, init: RequestInit) => new Promise((_resolve, reject) => {
        init.signal?.addEventListener('abort', () => reject(init.signal?.reason));
      })),
    );

    const result = createContactRequest(REQUEST);
    timer.abort(new DOMException('timed out', 'TimeoutError'));

    expect(await result).toEqual({ kind: 'timedOut' });
    expect(timeout).toHaveBeenCalledWith(CONTACT_TIMEOUT_MS);
  });

  it('posts JSON to the same-origin contact endpoint', async () => {
    const fetchMock = respondWith(202, { status: 'RECEIVED' });
    await createContactRequest(REQUEST);
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/contact-requests',
      expect.objectContaining({ method: 'POST', body: JSON.stringify(REQUEST) }),
    );
  });
});

describe('getOffice', () => {
  it('throws an ApiError with the status on a non-2xx answer', async () => {
    respondWith(500, { status: 500 });
    await expect(getOffice('http://localhost:8080/api/v1')).rejects.toEqual(new ApiError('getOffice', 500));
  });

  it('passes its abort signal to fetch', async () => {
    const fetchMock = respondWith(200, {});
    const controller = new AbortController();
    await getOffice('http://localhost:8080/api/v1', controller.signal);
    expect(fetchMock).toHaveBeenCalledWith(
      'http://localhost:8080/api/v1/office',
      expect.objectContaining({ signal: controller.signal }),
    );
  });
});

describe('getReviews', () => {
  it('stops waiting for the BFF after the timeout', async () => {
    const signal = AbortSignal.abort();
    const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(signal);
    const fetchMock = respondWith(200, {});

    await getReviews();

    expect(timeout).toHaveBeenCalledWith(REVIEWS_TIMEOUT_MS);
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/reviews', expect.objectContaining({ signal }));
  });
});
