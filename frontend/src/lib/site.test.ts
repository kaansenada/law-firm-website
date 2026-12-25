import { describe, expect, it } from 'vitest';
import { cleanPath, isInSection, pageTitle } from './site';

describe('isInSection', () => {
  it('matches the page itself and its children', () => {
    expect(isInSection('/calisma-alanlari', '/calisma-alanlari')).toBe(true);
    expect(isInSection('/calisma-alanlari/kira-hukuku', '/calisma-alanlari')).toBe(true);
  });

  it('does not match a sibling that only shares the prefix', () => {
    expect(isInSection('/makaleler-eski', '/makaleler')).toBe(false);
  });

  it('matches the home page only on the home page', () => {
    expect(isInSection('/', '/')).toBe(true);
    expect(isInSection('/makaleler', '/')).toBe(false);
  });
});

describe('pageTitle', () => {
  it('adds the site name', () => {
    expect(pageTitle('Makaleler', 'Örnek Hukuk')).toBe('Makaleler | Örnek Hukuk');
  });

  it('keeps only the page name when the full title would pass 60 characters', () => {
    expect(pageTitle('Makaleler', 'a'.repeat(48))).toHaveLength(60);
    expect(pageTitle('Makaleler', 'a'.repeat(49))).toBe('Makaleler');
  });
});

describe('cleanPath', () => {
  it.each([
    ['/index.html', '/'],
    ['/makaleler.html', '/makaleler'],
    ['/makaleler/index.html', '/makaleler'],
    ['/makaleler/kira-artis-orani.html', '/makaleler/kira-artis-orani'],
    ['/makaleler/', '/makaleler'],
  ])('turns %s into %s', (pathname, expected) => {
    expect(cleanPath(pathname)).toBe(expected);
  });
});
