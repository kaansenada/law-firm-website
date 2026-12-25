import { describe, expect, it } from 'vitest';
import { newestFirst, relatedTo, type ArticleLike } from './articles';

function article(title: string, publishedAt: string, practiceArea = 'kira-hukuku'): ArticleLike {
  return { data: { title, publishedAt: new Date(publishedAt), practiceArea: { id: practiceArea } } };
}

function titles(articles: ArticleLike[]): string[] {
  return articles.map(({ data }) => data.title);
}

describe('newestFirst', () => {
  it('puts the latest publication date first', () => {
    const articles = [article('Eski', '2026-01-01'), article('Yeni', '2026-03-01'), article('Orta', '2026-02-01')];
    expect(titles(newestFirst(articles))).toEqual(['Yeni', 'Orta', 'Eski']);
  });

  it('orders articles with the same date by Turkish title order, whatever the input order', () => {
    const cedilla = article('Çek', '2026-01-01');
    const plain = article('Ceza', '2026-01-01');
    const later = article('Dava', '2026-01-01');
    expect(titles(newestFirst([later, cedilla, plain]))).toEqual(['Ceza', 'Çek', 'Dava']);
    expect(titles(newestFirst([plain, later, cedilla]))).toEqual(['Ceza', 'Çek', 'Dava']);
  });

  it('does not change its input', () => {
    const articles = [article('Eski', '2026-01-01'), article('Yeni', '2026-03-01')];
    newestFirst(articles);
    expect(titles(articles)).toEqual(['Eski', 'Yeni']);
  });
});

describe('relatedTo', () => {
  const articles = [
    article('Eski kira', '2026-01-01'),
    article('Sigorta', '2026-02-01', 'sigorta-hukuku'),
    article('Yeni kira', '2026-03-01'),
  ];

  it('returns only the articles of the practice area, newest first', () => {
    expect(titles(relatedTo(articles, 'kira-hukuku'))).toEqual(['Yeni kira', 'Eski kira']);
  });

  it('returns an empty list for an area without articles, so the page can hide the block', () => {
    expect(relatedTo(articles, 'ceza-hukuku')).toEqual([]);
  });

  it('does not change its input', () => {
    relatedTo(articles, 'kira-hukuku');
    expect(titles(articles)).toEqual(['Eski kira', 'Sigorta', 'Yeni kira']);
  });
});
