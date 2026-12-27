export const LOGIN_PATH = '/giris';

export interface LoginState {
  from?: string;
  sessionEnded?: boolean;
}

export function safeReturnPath(from: unknown): string {
  if (typeof from !== 'string') return '/';
  const target = new URL(from, window.location.origin);
  const isOwnPage = target.origin === window.location.origin && !target.pathname.startsWith('//');
  return isOwnPage && target.pathname !== LOGIN_PATH ? `${target.pathname}${target.search}` : '/';
}
