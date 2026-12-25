// WHY: fictional placeholder until the firm confirms its name; real office data comes from GET /office at build time.
export const SITE_NAME = 'Av. Ayşe Örnek Hukuk Bürosu';

export function pageTitle(page: string): string {
  return `${page} | ${SITE_NAME}`;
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
