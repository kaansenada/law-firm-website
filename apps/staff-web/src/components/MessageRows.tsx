import { Link } from 'react-router';
import type { MessageRow } from '../lib/api/client';
import type { MessageLinkState } from '../lib/navigation';
import { formatMessageTime } from '../lib/messageTime';

interface MessageRowsProps {
  rows: MessageRow[];
  listPath: string;
}

export default function MessageRows({ rows, listPath }: MessageRowsProps) {
  const state: MessageLinkState = { list: listPath };
  return (
    <ul className="entry-list">
      {rows.map((row) => (
        <li key={row.id} className="entry-list__item">
          <Link to={`/mesajlar/${encodeURIComponent(row.id)}`} className="message-row" state={state}>
            <span className="message-row__name">{row.fullName}</span>
            <time className="message-row__time" dateTime={row.createdAt}>
              {formatMessageTime(row.createdAt)}
            </time>
            <span className="message-row__preview">{row.preview}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}
