import { describe, expect, it } from 'vitest';
import { telHref } from './phone';

describe('telHref', () => {
  it('keeps only digits and the plus sign', () => {
    expect(telHref('+90 (212) 000-00 00')).toBe('tel:+902120000000');
  });
});
