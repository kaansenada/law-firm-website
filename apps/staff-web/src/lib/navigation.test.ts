import { describe, expect, it } from 'vitest';
import { safeReturnPath } from './navigation';

describe('safeReturnPath', () => {
  it('keeps a page of this site with its query', () => {
    expect(safeReturnPath('/?durum=ANSWERED')).toBe('/?durum=ANSWERED');
  });

  it.each([undefined, 'https://example.com/', '//example.com', '/\\example.com', '/.//example.com', '//', '/giris'])(
    'answers the inbox for %s',
    (from) => {
      expect(safeReturnPath(from)).toBe('/');
    },
  );
});
