import { afterEach, describe, expect, it, vi } from 'vitest';
import { REQUEST_TIMEOUT_MS, getSession, logIn, logOut, onSessionEnded } from './client';

const CREDENTIALS = { username: 'ornek-kullanici', password: 'ornek-sifre-degil' };

function setCsrfCookie(value: string) {
  document.cookie = `XSRF-TOKEN=${value}; path=/`;
}

function answer(status: number, headers: Record<string, string> = {}) {
  return new Response(status === 204 ? null : '{}', { status, headers });
}

function stubFetch(handle: (url: string, init: RequestInit) => Response | Promise<Response>) {
  const fetchMock = vi.fn(async (url: string, init: RequestInit) => handle(url, init));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function calls(fetchMock: ReturnType<typeof stubFetch>) {
  return fetchMock.mock.calls.map(([url, init]) => ({
    call: `${init.method} ${url}`,
    token: (init.headers as Record<string, string>)['X-XSRF-TOKEN'],
  }));
}

afterEach(() => {
  document.cookie = 'XSRF-TOKEN=; path=/; max-age=0';
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('CSRF token', () => {
  it('sends the value the cookie has at the moment of each changing call', async () => {
    const fetchMock = stubFetch(() => answer(204));

    setCsrfCookie('first');
    await logIn(CREDENTIALS);
    setCsrfCookie('second');
    await logOut();

    expect(calls(fetchMock)).toEqual([
      { call: 'POST /api/v1/session', token: 'first' },
      { call: 'DELETE /api/v1/session', token: 'second' },
    ]);
  });

  it('asks for the session first when the cookie is missing', async () => {
    const fetchMock = stubFetch((_url, init) => {
      if (init.method !== 'GET') return answer(204);
      setCsrfCookie('fresh');
      return answer(401);
    });

    expect((await logIn(CREDENTIALS)).kind).toBe('ok');

    expect(calls(fetchMock)).toEqual([
      { call: 'GET /api/v1/session', token: undefined },
      { call: 'POST /api/v1/session', token: 'fresh' },
    ]);
  });

  it('does not send the change when no cookie can be had', async () => {
    const fetchMock = stubFetch(() => Promise.reject(new TypeError('fetch failed')));

    expect(await logIn(CREDENTIALS)).toEqual({ kind: 'noAnswer' });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});

describe('answers', () => {
  it.each([
    [400, 'invalid'],
    [401, 'unauthorized'],
    [403, 'forbidden'],
    [500, 'serverError'],
    [502, 'serverError'],
  ])('turns %i into %s without trying again', async (status, kind) => {
    setCsrfCookie('token');
    const fetchMock = stubFetch(() => answer(status));

    expect(await logIn(CREDENTIALS)).toEqual({ kind });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('reads the waiting time of a 429', async () => {
    setCsrfCookie('token');
    stubFetch(() => answer(429, { 'Retry-After': '540' }));

    expect(await logIn(CREDENTIALS)).toEqual({ kind: 'rateLimited', retryAfterSeconds: 540 });
  });

  it('stops waiting after the timeout', async () => {
    const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(AbortSignal.abort());
    stubFetch((_url, init) => Promise.reject(init.signal?.reason));

    expect(await getSession()).toEqual({ kind: 'noAnswer' });
    expect(timeout).toHaveBeenCalledWith(REQUEST_TIMEOUT_MS);
  });

  it('does not take an unreadable 200 for a session', async () => {
    stubFetch(() => new Response('<!doctype html>', { status: 200 }));

    expect(await getSession()).toEqual({ kind: 'serverError' });
  });
});

describe('ended session', () => {
  it('is reported for a protected call, not for the session check or a wrong login', async () => {
    setCsrfCookie('token');
    stubFetch(() => answer(401));
    const listener = vi.fn();
    const unsubscribe = onSessionEnded(listener);

    await getSession();
    await logIn(CREDENTIALS);
    expect(listener).not.toHaveBeenCalled();
    await logOut();
    expect(listener).toHaveBeenCalledTimes(1);
    unsubscribe();
  });
});
