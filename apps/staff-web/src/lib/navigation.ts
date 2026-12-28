export const LOGIN_PATH = '/giris';

export interface LoginState {
  from?: string;
  sessionEnded?: boolean;
}

export interface MessageLinkState {
  list: string;
}

export function safeListPath(list: unknown): string {
  const path = safeReturnPath(list);
  return path.startsWith('/?') ? path : '/';
}

export function safeReturnPath(from: unknown): string {
  if (typeof from !== 'string' || !URL.canParse(from, window.location.origin)) return '/';
  const target = new URL(from, window.location.origin);
  const isOwnPage = target.origin === window.location.origin && !target.pathname.startsWith('//');
  return isOwnPage && target.pathname !== LOGIN_PATH ? `${target.pathname}${target.search}` : '/';
}
