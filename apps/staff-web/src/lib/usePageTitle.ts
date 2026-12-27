import { useEffect } from 'react';

// WHY: tab titles end up in the browser history, so callers pass fixed words only, never anything from a message.
export function usePageTitle(title: string): void {
  useEffect(() => {
    document.title = `${title} - Büro paneli`;
  }, [title]);
}
