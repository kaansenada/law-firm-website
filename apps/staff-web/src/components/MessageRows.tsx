import { Link } from 'react-router';
import type { MessageRow } from '../lib/api/client';
import type { MessageLinkState } from '../lib/navigation';
import { formatMessageTime, waitingDays } from '../lib/messageTime';

interface MessageRowsProps {
  rows: MessageRow[];
  listPath: string;
  showWaiting: boolean;
}

export default function MessageRows({ rows, listPath, showWaiting }: MessageRowsProps) {
  const state: MessageLinkState = { list: listPath };
  const now = new Date();
  const daysWaited = (row: MessageRow) => (showWaiting ? waitingDays(row.createdAt, now) : 0);
  return (
    <ul className="entry-list">
      {rows.map((row) => (
        <li key={row.id} className="entry-list__item">
          <Link to={`/mesajlar/${encodeURIComponent(row.id)}`} className="message-row" state={state}>
            <span className="message-row__name">{row.fullName}</span>
            <span className="message-row__when">
              <time dateTime={row.createdAt}>{formatMessageTime(row.createdAt)}</time>
              {daysWaited(row) > 0 && <span className="message-row__waiting">{daysWaited(row)} gündür bekliyor</span>}
            </span>
            <span className="message-row__preview">{row.preview}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}
