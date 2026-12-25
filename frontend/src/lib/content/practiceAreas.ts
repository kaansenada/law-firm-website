interface Ordered {
  data: { order: number };
}

export function inDisplayOrder<T extends Ordered>(areas: readonly T[]): T[] {
  return [...areas].sort((a, b) => a.data.order - b.data.order);
}
