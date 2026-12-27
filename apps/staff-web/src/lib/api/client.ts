import { parseRetryAfter, readJson } from '../../../../public-web/src/lib/api/response';
import type { components } from './schema';

export type Credentials = components['schemas']['Credentials'];
export type Session = components['schemas']['Session'];
export type Message = components['schemas']['Message'];
export type MessagePage = components['schemas']['MessagePage'];
export type MessageRow = components['schemas']['MessageRow'];
export type MessageStatus = components['schemas']['MessageStatus'];

export const REQUEST_TIMEOUT_MS = 15_000;

const BASE_URL = '/api/v1';
const SESSION_PATH = '/session';
const CSRF_COOKIE = 'XSRF-TOKEN';

export type Failure =
  | { kind: 'invalid' }
  | { kind: 'unauthorized' }
  | { kind: 'forbidden' }
  | { kind: 'notFound' }
  | { kind: 'rateLimited'; retryAfterSeconds: number | null }
  | { kind: 'serverError' }
  // WHY: after a timeout or a lost connection a changing call may still have been carried out.
  | { kind: 'noAnswer' };

export type Result<T = undefined> = { kind: 'ok'; data: T } | Failure;

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE';

let sessionEndedListener: (() => void) | null = null;

export function onSessionEnded(listener: () => void): () => void {
  sessionEndedListener = listener;
  return () => {
    if (sessionEndedListener === listener) sessionEndedListener = null;
  };
}

function csrfToken(): string | null {
  const prefix = `${CSRF_COOKIE}=`;
  const cookie = document.cookie.split('; ').find((entry) => entry.startsWith(prefix));
  return cookie?.slice(prefix.length) || null;
}

function failureFor(response: Response): Failure {
  switch (response.status) {
    case 400:
      return { kind: 'invalid' };
    case 401:
      return { kind: 'unauthorized' };
    case 403:
      return { kind: 'forbidden' };
    case 404:
      return { kind: 'notFound' };
    case 429:
      return { kind: 'rateLimited', retryAfterSeconds: parseRetryAfter(response.headers.get('Retry-After')) };
    default:
      return { kind: 'serverError' };
  }
}

async function send(method: Method, path: string, body?: unknown): Promise<Result<Response>> {
  const headers: Record<string, string> = { Accept: 'application/json, application/problem+json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = csrfToken() ?? '';

  let response: Response;
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
  } catch {
    // WHY: the caller tells the user that no answer came; there is nothing more to learn from the error.
    return { kind: 'noAnswer' };
  }
  return response.ok ? { kind: 'ok', data: response } : failureFor(response);
}

export async function getSession(): Promise<Result<Session>> {
  const result = await send('GET', SESSION_PATH);
  if (result.kind !== 'ok') return result;
  const session = await readJson<Session>(result.data);
  return session?.authenticated ? { kind: 'ok', data: session } : { kind: 'serverError' };
}

// WHY: sent once only; repeating a failed change could apply it twice or burn a login attempt.
async function change(method: Exclude<Method, 'GET'>, path: string, body?: unknown): Promise<Result> {
  if (csrfToken() === null) {
    const session = await getSession();
    // WHY: GET /session hands out the cookie also with its 401; without one the change could only get 403.
    if (csrfToken() === null) {
      return session.kind === 'ok' || session.kind === 'unauthorized' ? { kind: 'forbidden' } : session;
    }
  }
  const result = await send(method, path, body);
  return result.kind === 'ok' ? { kind: 'ok', data: undefined } : result;
}

export async function listMessages(status: MessageStatus, page: number): Promise<Result<MessagePage>> {
  const result = await send('GET', `/messages?${new URLSearchParams({ status, page: String(page) })}`);
  if (result.kind !== 'ok') return reportEndedSession(result);
  const messages = await readJson<MessagePage>(result.data);
  return Array.isArray(messages?.items) ? { kind: 'ok', data: messages } : { kind: 'serverError' };
}

function messagePath(id: string): string {
  return `/messages/${encodeURIComponent(id)}`;
}

export async function getMessage(id: string): Promise<Result<Message>> {
  const result = await send('GET', messagePath(id));
  if (result.kind !== 'ok') return reportEndedSession(result);
  const message = await readJson<Message>(result.data);
  return message?.status ? { kind: 'ok', data: message } : { kind: 'serverError' };
}

export async function setMessageStatus(id: string, status: MessageStatus): Promise<Result> {
  return reportEndedSession(await change('PUT', `${messagePath(id)}/status`, { status }));
}

export function logIn(credentials: Credentials): Promise<Result> {
  return change('POST', SESSION_PATH, credentials);
}

export async function logOut(): Promise<Result> {
  return reportEndedSession(await change('DELETE', SESSION_PATH));
}

// WHY: every call that needs a session passes through here; on GET and POST /session a 401 means something else.
function reportEndedSession<T>(result: Result<T>): Result<T> {
  if (result.kind === 'unauthorized') sessionEndedListener?.();
  return result;
}
