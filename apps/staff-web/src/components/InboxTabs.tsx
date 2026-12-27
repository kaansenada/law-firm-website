import { Link } from 'react-router';
import { INBOX_TABS, inboxPath, type InboxTab } from '../lib/inboxAddress';

interface InboxTabsProps {
  current: InboxTab;
  total: number | null;
}

export default function InboxTabs({ current, total }: InboxTabsProps) {
  return (
    <nav aria-label="Mesaj durumu">
      <ul className="tabs">
        {INBOX_TABS.map((tab) => (
          <li key={tab.status}>
            <Link to={inboxPath(tab)} className="tabs__link" aria-current={tab === current ? 'page' : undefined}>
              {tab.label}
              {tab === current && total !== null && ` (${total})`}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
