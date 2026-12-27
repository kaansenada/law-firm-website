import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router';
import InboxTabs from '../components/InboxTabs';
import LoadFailure from '../components/LoadFailure';
import MessageRows from '../components/MessageRows';
import Pager from '../components/Pager';
import { listMessages, type MessagePage, type Result } from '../lib/api/client';
import { inboxPath, readInboxAddress } from '../lib/inboxAddress';
import { NO_ANSWER, SERVICE_FAILURE } from '../lib/messages';

interface Loaded {
  request: string;
  result: Result<MessagePage>;
}

export default function InboxPage() {
  const [params] = useSearchParams();
  const { tab, page } = readInboxAddress(params);
  const { key: visit } = useLocation();
  const navigate = useNavigate();
  const [attempt, setAttempt] = useState(0);
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const focusedVisit = useRef(visit);

  const request = `${visit} ${attempt} ${tab.status} ${page}`;

  useEffect(() => {
    let isCurrent = true;
    setLoaded(null);
    void listMessages(tab.status, page).then((result) => {
      if (isCurrent) setLoaded({ request, result });
    });
    return () => {
      isCurrent = false;
    };
  }, [request, tab.status, page]);

  // WHY: the clicked link may be gone after a page change, so focus moves to the heading that names the new view.
  useEffect(() => {
    if (focusedVisit.current === visit) return;
    focusedVisit.current = visit;
    headingRef.current?.focus();
  }, [visit]);

  const result = loaded?.request === request ? loaded.result : null;
  const messages = result?.kind === 'ok' ? result.data : null;
  const lastPage = messages && Math.max(messages.pageCount, 1);
  const isPastEnd = lastPage !== null && page > lastPage;
  const shown = isPastEnd ? null : messages;

  useEffect(() => {
    if (isPastEnd) void navigate(inboxPath(tab, lastPage), { replace: true });
  }, [isPastEnd, lastPage, tab, navigate]);

  function retry() {
    setAttempt((previous) => previous + 1);
    headingRef.current?.focus();
  }

  const isLoading = result === null || isPastEnd;
  const isEmpty = shown?.pageCount === 0;
  const isWaitingList = tab.status === 'NEW';

  return (
    <>
      <InboxTabs current={tab} total={shown?.total ?? null} />
      <h2 ref={headingRef} tabIndex={-1} className="visually-hidden">
        {tab.heading}, sayfa {page}
      </h2>
      <p role="status" className={shown && !isEmpty ? 'visually-hidden' : undefined}>
        {isLoading && 'Yükleniyor…'}
        {isEmpty && tab.emptyText}
        {shown && !isEmpty && `${tab.heading}: ${shown.total} mesaj, sayfa ${page} / ${shown.pageCount}`}
      </p>
      {result && result.kind !== 'ok' && result.kind !== 'unauthorized' && (
        <LoadFailure message={result.kind === 'noAnswer' ? NO_ANSWER : SERVICE_FAILURE} onRetry={retry} />
      )}
      {shown && !isEmpty && (
        <>
          {isWaitingList && page < shown.pageCount && (
            <p>
              <Link to={inboxPath(tab, shown.pageCount)} className="more-link">
                En eski mesajlar
              </Link>
            </p>
          )}
          <MessageRows rows={shown.items} listPath={inboxPath(tab, page)} showWaiting={isWaitingList} />
          <Pager tab={tab} page={page} pageCount={shown.pageCount} />
        </>
      )}
    </>
  );
}
