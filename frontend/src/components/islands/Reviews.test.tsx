import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
import { renderToString } from 'react-dom/server';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { ReviewsResponse } from '../../lib/api/client';
import Reviews from './Reviews';

const REVIEW: ReviewsResponse['reviews'][number] = {
  authorName: 'Örnek Kişi A',
  authorUri: 'https://maps.example.com/contrib/1',
  profilePhotoUrl: 'https://photos.example.com/1.png',
  rating: 5,
  relativeTime: '2 ay önce',
  publishTime: '2026-10-12T09:30:00Z',
  text: 'Örnek yorum metni.',
};

const OK: ReviewsResponse = {
  status: 'OK',
  averageRating: 4.8,
  totalCount: 23,
  googleMapsUri: 'https://maps.example.com/?cid=1',
  reviews: [REVIEW, { ...REVIEW, authorName: 'Örnek Kişi B', rating: 3, relativeTime: '1 yıl önce' }],
};

function answerWith(body: ReviewsResponse, status = 200) {
  const fetchMock = vi.fn(async () => new Response(JSON.stringify(body), { status }));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

async function renderReviews(body: ReviewsResponse) {
  answerWith(body);
  render(<Reviews />);
  return screen.findByRole('region', { name: 'Google yorumları' });
}

async function expectNothingVisible(fetchMock: ReturnType<typeof vi.fn>) {
  const { container } = render(<Reviews />);
  await waitFor(() => expect(fetchMock).toHaveBeenCalledOnce());
  await new Promise((resolve) => setTimeout(resolve, 0));
  expect(container.textContent).toBe('');
  expect(container.querySelector('section')).toBeNull();
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('Reviews with an OK answer', () => {
  it('lists the reviews in the given order with author, rating, time and text', async () => {
    const section = await renderReviews(OK);

    const items = within(section).getAllByRole('listitem');
    expect(items.map((item) => within(item).getByRole('heading').textContent)).toEqual([
      'Örnek Kişi A (yeni sekmede açılır)',
      'Örnek Kişi B (yeni sekmede açılır)',
    ]);
    const first = within(items[0]!);
    expect(first.getByText('5/5')).toBeTruthy();
    expect(first.getByText('5 üzerinden 5 puan')).toBeTruthy();
    expect(first.getByText('2 ay önce').getAttribute('datetime')).toBe('2026-10-12T09:30:00Z');
    expect(first.getByText('Örnek yorum metni.')).toBeTruthy();
  });

  it('shows the summary with a Turkish decimal comma', async () => {
    const section = await renderReviews(OK);

    expect(section.textContent).toContain('4,8 / 5');
    expect(section.textContent).toContain('· 23 yorum');
  });

  it('opens the author and Google links safely in a new tab', async () => {
    const section = await renderReviews(OK);

    for (const [name, href] of [
      ['Örnek Kişi A', REVIEW.authorUri],
      ["Google'da tüm yorumları gör", OK.googleMapsUri],
    ] as const) {
      const link = within(section).getByRole('link', { name: `${name} (yeni sekmede açılır)` });
      expect(link.getAttribute('href')).toBe(href);
      expect(link.getAttribute('target')).toBe('_blank');
      expect(link.getAttribute('rel')).toBe('noopener noreferrer');
    }
  });

  it.each([{ averageRating: null }, { totalCount: null }])('hides the summary for %o', async (missing) => {
    const section = await renderReviews({ ...OK, ...missing });

    expect(section.textContent).not.toContain('23 yorum');
    expect(section.textContent).not.toContain('/ 5');
    expect(within(section).getAllByRole('listitem')).toHaveLength(2);
  });

  it('shows plain text where a link or a publish time is missing', async () => {
    const section = await renderReviews({
      ...OK,
      googleMapsUri: null,
      reviews: [{ ...REVIEW, authorUri: null, publishTime: null }],
    });

    expect(within(section).queryByRole('link')).toBeNull();
    expect(within(section).getByText('Örnek Kişi A')).toBeTruthy();
    expect(within(section).getByText('2 ay önce').tagName).not.toBe('TIME');
  });

  it('never renders profile photos or HTML from a review', async () => {
    const text = '<img src="x"> <b>Örnek</b>';
    const section = await renderReviews({ ...OK, reviews: [{ ...REVIEW, text }] });

    expect(section.querySelector('img, b')).toBeNull();
    expect(within(section).getByText(text)).toBeTruthy();
  });
});

describe('Reviews without anything to show', () => {
  it('leaves an empty element in the server markup for client:visible to observe', () => {
    expect(renderToString(<Reviews />)).toBe('<div></div>');
  });

  it('shows nothing while loading', async () => {
    const fetchMock = vi.fn(() => new Promise<Response>(() => {}));
    vi.stubGlobal('fetch', fetchMock);
    await expectNothingVisible(fetchMock);
  });

  it('shows nothing for UNAVAILABLE', async () => {
    await expectNothingVisible(
      answerWith({ status: 'UNAVAILABLE', averageRating: null, totalCount: null, googleMapsUri: null, reviews: [] }),
    );
  });

  it('shows nothing for OK without reviews', async () => {
    await expectNothingVisible(answerWith({ ...OK, reviews: [] }));
  });

  it('shows nothing for an HTTP error', async () => {
    await expectNothingVisible(answerWith(OK, 500));
  });

  it('shows nothing when the request fails', async () => {
    const fetchMock = vi.fn(async () => Promise.reject(new TypeError('fetch failed')));
    vi.stubGlobal('fetch', fetchMock);
    await expectNothingVisible(fetchMock);
  });
});
