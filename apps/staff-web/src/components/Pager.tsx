import { Link } from 'react-router';
import { inboxPath, type InboxTab } from '../lib/inboxAddress';

interface PagerProps {
  tab: InboxTab;
  page: number;
  pageCount: number;
}

export default function Pager({ tab, page, pageCount }: PagerProps) {
  if (pageCount <= 1) return null;
  return (
    <nav aria-label="Sayfalar" className="pager">
      <span className="pager__side">
        {page > 1 && (
          <Link to={inboxPath(tab, page - 1)} className="more-link">
            ‹ Önceki
          </Link>
        )}
      </span>
      <span>
        Sayfa {page} / {pageCount}
      </span>
      <span className="pager__side pager__side--next">
        {page < pageCount && (
          <Link to={inboxPath(tab, page + 1)} className="more-link">
            Sonraki ›
          </Link>
        )}
      </span>
    </nav>
  );
}
