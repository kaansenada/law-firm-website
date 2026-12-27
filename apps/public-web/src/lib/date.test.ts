import { describe, expect, it } from 'vitest';
import { formatDate, isoDate } from './date';

const FIRST_OF_DECEMBER = new Date('2026-12-01');

describe('dates', () => {
  it('formats a date in Turkish without a time-zone shift', () => {
    expect(formatDate(FIRST_OF_DECEMBER)).toBe('1 Aralık 2026');
  });

  it('gives the machine-readable date', () => {
    expect(isoDate(FIRST_OF_DECEMBER)).toBe('2026-12-01');
  });
});
