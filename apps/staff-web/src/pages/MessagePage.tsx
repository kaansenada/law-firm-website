import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import LoadFailure from '../components/LoadFailure';
import MessageDetails from '../components/MessageDetails';
import { getMessage, setMessageStatus, type Message, type MessageStatus } from '../lib/api/client';
import { NO_ANSWER, SERVICE_FAILURE } from '../lib/messages';
import { safeListPath, type MessageLinkState } from '../lib/navigation';

type View =
  | { kind: 'loading' }
  | { kind: 'shown'; message: Message }
  | { kind: 'gone' }
  | { kind: 'failed'; text: string };

interface Notice {
  tone: 'success' | 'error' | 'info';
  text: string;
}

const GONE = 'Bu mesaj artık yok. Saklama süresi dolduğu için silinmiş olabilir.';
const UNSURE = 'Değişikliğin sonucu alınamadı, kaydedilmiş olabilir.';
const FORBIDDEN = 'Güvenlik doğrulaması başarısız oldu, durum değiştirilmedi. Lütfen sayfayı yenileyip tekrar deneyiniz.';
const REFUSED = 'Durum değiştirilemedi. Lütfen daha sonra tekrar deneyiniz.';
const CHANGED: Record<MessageStatus, string> = {
  ANSWERED: 'Mesaj yanıtlandı olarak işaretlendi.',
  NEW: 'Mesaj yeni olarak işaretlendi.',
};

function MessageView({ id }: { id: string }) {
  const [view, setView] = useState<View>({ kind: 'loading' });
  const [notice, setNotice] = useState<Notice | null>(null);
  const [isChanging, setIsChanging] = useState(false);
  const latestLoad = useRef(0);
  const changingRef = useRef(false);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const noticeRef = useRef<HTMLParagraphElement>(null);

  const load = useCallback(async () => {
    const ticket = ++latestLoad.current;
    setView({ kind: 'loading' });
    const result = await getMessage(id);
    if (ticket !== latestLoad.current) return false;
    if (result.kind === 'ok') setView({ kind: 'shown', message: result.data });
    else if (result.kind === 'notFound') {
      setNotice(null);
      setView({ kind: 'gone' });
    } else if (result.kind !== 'unauthorized') {
      setView({ kind: 'failed', text: result.kind === 'noAnswer' ? NO_ANSWER : SERVICE_FAILURE });
    }
    return result.kind === 'ok';
  }, [id]);

  useEffect(() => {
    void load();
    return () => {
      latestLoad.current += 1;
    };
  }, [load]);

  const shownId = view.kind === 'shown' ? view.message.id : null;

  // WHY: the list row that had focus is gone; after a status change the notice keeps the focus instead.
  useEffect(() => {
    if (shownId !== null && noticeRef.current?.textContent === '') headingRef.current?.focus();
  }, [shownId]);

  useEffect(() => {
    if (notice) noticeRef.current?.focus();
  }, [notice]);

  async function changeStatus(message: Message) {
    if (changingRef.current) return;
    changingRef.current = true;
    setIsChanging(true);
    setNotice(null);
    const ticket = latestLoad.current;
    const status: MessageStatus = message.status === 'NEW' ? 'ANSWERED' : 'NEW';
    const result = await setMessageStatus(id, status);
    if (ticket !== latestLoad.current) return;
    changingRef.current = false;
    setIsChanging(false);

    switch (result.kind) {
      case 'ok':
        setView({ kind: 'shown', message: { ...message, status } });
        setNotice({ tone: 'success', text: CHANGED[status] });
        break;
      case 'notFound':
        setView({ kind: 'gone' });
        break;
      case 'forbidden':
        setNotice({ tone: 'error', text: FORBIDDEN });
        break;
      case 'serverError':
      case 'noAnswer': {
        setNotice({ tone: 'info', text: UNSURE });
        if (await load()) setNotice({ tone: 'info', text: `${UNSURE} Aşağıda mesajın güncel durumu gösteriliyor.` });
        break;
      }
      case 'invalid':
      case 'rateLimited':
        setNotice({ tone: 'error', text: REFUSED });
        break;
      case 'unauthorized':
        break;
    }
  }

  function retry() {
    setNotice(null);
    void load();
  }

  return (
    <>
      <p ref={noticeRef} role="status" tabIndex={-1} className={`status status--${notice?.tone ?? 'info'}`}>
        {notice?.text}
      </p>
      {view.kind === 'loading' && <p role="status">Yükleniyor…</p>}
      {view.kind === 'gone' && (
        <p className="status status--info" role="alert">
          {GONE}
        </p>
      )}
      {view.kind === 'failed' && <LoadFailure message={view.text} onRetry={retry} />}
      {view.kind === 'shown' && (
        <MessageDetails
          message={view.message}
          isChanging={isChanging}
          onChangeStatus={() => void changeStatus(view.message)}
          headingRef={headingRef}
        />
      )}
    </>
  );
}

export default function MessagePage() {
  const { id = '' } = useParams();
  const state = useLocation().state as MessageLinkState | null;

  return (
    <>
      <p>
        <Link to={safeListPath(state?.list)} className="more-link">
          ‹ Mesajlar
        </Link>
      </p>
      <MessageView key={id} id={id} />
    </>
  );
}
