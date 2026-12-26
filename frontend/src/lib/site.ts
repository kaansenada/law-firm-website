export const MAX_TITLE_LENGTH = 60;

// WHY: fictional, because the repo is public; the displayed name comes from GET /office at build time.
export const FALLBACK_SITE_NAME = 'Av. Ayşe Örnek Hukuk Bürosu';

export function pageTitle(page: string, siteName: string): string {
  const title = `${page} | ${siteName}`;
  return title.length <= MAX_TITLE_LENGTH ? title : page;
}

export const NAV_ITEMS = [
  { href: '/', label: 'Ana Sayfa' },
  { href: '/hakkimda', label: 'Hakkımda' },
  { href: '/calisma-alanlari', label: 'Çalışma Alanları' },
  { href: '/makaleler', label: 'Makaleler' },
  { href: '/iletisim', label: 'İletişim' },
] as const;

// WHY: with build.format 'file' Astro.url.pathname ends in .html at build time, but the public URLs have no extension.
export function cleanPath(pathname: string): string {
  const withoutExtension = pathname.replace(/(\/index)?\.html$/, '').replace(/\/+$/, '');
  return withoutExtension === '' ? '/' : withoutExtension;
}

export function isInSection(currentPath: string, href: string): boolean {
  return currentPath === href || (href !== '/' && currentPath.startsWith(`${href}/`));
}
