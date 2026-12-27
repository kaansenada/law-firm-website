import { useEffect, useState, type ReactNode } from 'react';
import { getReviews, type ReviewsResponse } from '../../lib/api/client';

type Review = ReviewsResponse['reviews'][number];

const HEADING_ID = 'google-yorumlari';
const MAX_RATING = 5;
const turkishAverage = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const turkishCount = new Intl.NumberFormat('tr-TR');

async function loadReviewsToShow(): Promise<ReviewsResponse | null> {
  try {
    const response = await getReviews();
    return response.status === 'OK' && response.reviews.length > 0 ? response : null;
  } catch {
    // WHY: reviews are optional, so a failure hides the section instead of showing visitors an error.
    return null;
  }
}

function ExternalLink({ href, className, children }: { href: string; className?: string; children: ReactNode }) {
  return (
    <a href={href} className={className} target="_blank" rel="noopener noreferrer">
      {children} <span className="visually-hidden">(yeni sekmede açılır)</span>
    </a>
  );
}

function Rating({ visible, value }: { visible: string; value: string }) {
  return (
    <>
      <span aria-hidden="true">{visible}</span>
      <span className="visually-hidden">{`${MAX_RATING} üzerinden ${value} puan`}</span>
    </>
  );
}

function Summary({ averageRating, totalCount }: Pick<ReviewsResponse, 'averageRating' | 'totalCount'>) {
  if (averageRating === null || totalCount === null) return null;
  const average = turkishAverage.format(averageRating);
  return (
    <p>
      <Rating visible={`${average} / ${MAX_RATING}`} value={average} />
      {` · ${turkishCount.format(totalCount)} yorum`}
    </p>
  );
}

function ReviewItem({ review }: { review: Review }) {
  const { authorName, authorUri, rating, relativeTime, publishTime, text } = review;
  return (
    <li className="entry-list__item">
      <h3 className="entry-list__title">
        {authorUri === null ? authorName : <ExternalLink href={authorUri}>{authorName}</ExternalLink>}
      </h3>
      <p className="entry-list__meta">
        <Rating visible={`${rating}/${MAX_RATING}`} value={String(rating)} />
        {' · '}
        {publishTime === null ? <span>{relativeTime}</span> : <time dateTime={publishTime}>{relativeTime}</time>}
      </p>
      <p className="entry-list__text reviews__text">{text}</p>
    </li>
  );
}

export default function Reviews() {
  const [response, setResponse] = useState<ReviewsResponse | null>(null);

  useEffect(() => {
    void loadReviewsToShow().then(setResponse);
  }, []);

  // WHY: client:visible observes this element, so it must be rendered even when there is nothing to show.
  return (
    <div>
      {response && (
        <section className="home-section reviews" aria-labelledby={HEADING_ID}>
          <div className="home-section__head">
            <h2 id={HEADING_ID}>Google yorumları</h2>
            <Summary averageRating={response.averageRating} totalCount={response.totalCount} />
            {response.googleMapsUri !== null && (
              <p>
                <ExternalLink className="more-link" href={response.googleMapsUri}>
                  Google'da tüm yorumları gör
                </ExternalLink>
              </p>
            )}
          </div>
          <ul className="entry-list">
            {response.reviews.map((review, index) => (
              <ReviewItem key={index} review={review} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
