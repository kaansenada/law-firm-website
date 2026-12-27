import type { RefObject } from 'react';
import { telHref } from '../../../public-web/src/lib/phone';
import type { Message } from '../lib/api/client';
import { mailtoHref } from '../lib/contactLinks';
import { formatMessageTime } from '../lib/messageTime';

interface MessageDetailsProps {
  message: Message;
  isChanging: boolean;
  onChangeStatus: () => void;
  headingRef: RefObject<HTMLHeadingElement | null>;
}

export default function MessageDetails({ message, isChanging, onChangeStatus, headingRef }: MessageDetailsProps) {
  const emailHref = mailtoHref(message.email);
  const isAnswered = message.status === 'ANSWERED';
  const changeLabel = isAnswered ? 'Yeni olarak işaretle' : 'Yanıtlandı olarak işaretle';

  return (
    <article className="message">
      <h2 ref={headingRef} tabIndex={-1}>
        {message.fullName}
      </h2>
      <p className="message__meta">
        <time dateTime={message.createdAt}>{formatMessageTime(message.createdAt)}</time>
        <span>Durum: {isAnswered ? 'Yanıtlandı' : 'Yeni'}</span>
      </p>
      <dl className="message__contact">
        <dt>E-posta</dt>
        <dd>{message.email}</dd>
        <dt>Telefon</dt>
        <dd>{message.phone ?? 'Belirtilmedi'}</dd>
      </dl>
      <p className="message__actions">
        {emailHref && (
          <a className="button" href={emailHref}>
            E-posta gönder
          </a>
        )}
        {message.phone !== null && (
          <a className="button" href={telHref(message.phone)}>
            Telefonla ara
          </a>
        )}
      </p>
      {!isAnswered && <p className="message__hint">Yanıtladıktan sonra mesajı işaretlemeyi unutmayınız.</p>}
      <p className="message__text">{message.message}</p>
      <button type="button" className="button button--outline" onClick={onChangeStatus} disabled={isChanging}>
        {isChanging ? 'Kaydediliyor…' : changeLabel}
      </button>
    </article>
  );
}
