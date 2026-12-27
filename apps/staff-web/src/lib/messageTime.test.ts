import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { waitingDays } from './messageTime';

describe('waitingDays on a computer in another zone', () => {
  beforeEach(() => {
    vi.stubEnv('TZ', 'America/Los_Angeles');
    expect(new Date('2026-12-26T21:00:00Z').getTimezoneOffset()).toBe(480);
  });

  afterEach(() => {
    vi.unstubAllEnvs();
  });

  it.each([
    ['one second before Istanbul midnight, seen at midnight', '2026-12-26T20:59:59Z', '2026-12-26T21:00:00Z', 1],
    ['the whole of one Istanbul day', '2026-12-26T21:00:00Z', '2026-12-27T20:59:59Z', 0],
    ['three calendar days, under three times 24 hours', '2026-12-24T20:00:00Z', '2026-12-26T21:30:00Z', 3],
    ['a clock slightly behind the server', '2026-12-26T21:00:30Z', '2026-12-26T20:59:00Z', 0],
  ])('counts %s', (_case, createdAt, now, days) => {
    expect(waitingDays(createdAt, new Date(now))).toBe(days);
  });
});
