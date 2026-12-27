import { describe, expect, it } from 'vitest';
import { mailtoHref } from './contactLinks';

describe('mailtoHref', () => {
  it('encodes what could add a subject, a copy or another header', () => {
    expect(mailtoHref('a@example.com?bcc=x&subject=y')).toBe('mailto:a@example.com%3Fbcc%3Dx%26subject%3Dy');
    expect(mailtoHref('ornek.kisi+a#b%0d@example.com')).toBe('mailto:ornek.kisi%2Ba%23b%250d@example.com');
  });

  it.each(['a@example.com,b@example.com', 'a@example.com;b', 'a@b@example.com', 'a @example.com', 'a', '@x', 'a@'])(
    'gives no link for %s',
    (email) => {
      expect(mailtoHref(email)).toBeNull();
    },
  );
});
