import { describe, expect, it } from 'vitest';
import { checkedBffBaseUrl } from './baseUrl';

describe('checkedBffBaseUrl', () => {
  it.each([
    [undefined, ''],
    ['  ', ''],
    ['/api/v1', '/api/v1'],
    [' https://bff.example.com/api/v1/ ', 'https://bff.example.com/api/v1'],
  ])('accepts %j as %j', (value, expected) => {
    expect(checkedBffBaseUrl(value)).toBe(expected);
  });

  it.each(['http://localhost:8080', 'http://localhost:8080/api', 'http://localhost:8080/api/v1/office'])(
    'rejects %s with a full example',
    (value) => {
      expect(() => checkedBffBaseUrl(value)).toThrow(/PUBLIC_BFF_BASE_URL.*http:\/\/localhost:8080\/api\/v1/);
    },
  );
});
