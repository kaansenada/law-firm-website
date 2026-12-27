import { describe, expect, it } from 'vitest';
import { inDisplayOrder } from './practiceAreas';

describe('inDisplayOrder', () => {
  it('sorts by the order field without changing its input', () => {
    const areas = [{ data: { order: 3 } }, { data: { order: 1 } }, { data: { order: 2 } }];
    expect(inDisplayOrder(areas).map(({ data }) => data.order)).toEqual([1, 2, 3]);
    expect(areas.map(({ data }) => data.order)).toEqual([3, 1, 2]);
  });
});
