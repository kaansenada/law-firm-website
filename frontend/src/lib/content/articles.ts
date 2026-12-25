export interface ArticleLike {
  data: {
    title: string;
    publishedAt: Date;
    practiceArea: { id: string };
  };
}

export function newestFirst<T extends ArticleLike>(articles: readonly T[]): T[] {
  return [...articles].sort(
    (a, b) =>
      b.data.publishedAt.getTime() - a.data.publishedAt.getTime() || a.data.title.localeCompare(b.data.title, 'tr'),
  );
}

export function relatedTo<T extends ArticleLike>(articles: readonly T[], practiceAreaId: string): T[] {
  return newestFirst(articles.filter(({ data }) => data.practiceArea.id === practiceAreaId));
}
