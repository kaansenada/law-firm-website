import type { MessageStatus } from './api/client';

export interface InboxTab {
  status: MessageStatus;
  param: string;
  label: string;
  heading: string;
  emptyText: string;
}

const NEW_TAB: InboxTab = {
  status: 'NEW',
  param: 'yeni',
  label: 'Yeni',
  heading: 'Yeni mesajlar',
  emptyText: 'Yeni mesaj yok.',
};

export const INBOX_TABS: readonly InboxTab[] = [
  NEW_TAB,
  {
    status: 'ANSWERED',
    param: 'yanitlandi',
    label: 'Yanıtlandı',
    heading: 'Yanıtlanan mesajlar',
    emptyText: 'Yanıtlandı olarak işaretlenmiş mesaj yok.',
  },
];

const HIGHEST_PAGE = 100000;

export function readInboxAddress(params: URLSearchParams): { tab: InboxTab; page: number } {
  const tab = INBOX_TABS.find(({ param }) => param === params.get('durum')) ?? NEW_TAB;
  const text = params.get('sayfa') ?? '';
  const page = /^[1-9]\d*$/.test(text) && Number(text) <= HIGHEST_PAGE ? Number(text) : 1;
  return { tab, page };
}

export function inboxPath(tab: InboxTab, page = 1): string {
  const params = new URLSearchParams();
  if (tab !== NEW_TAB) params.set('durum', tab.param);
  if (page > 1) params.set('sayfa', String(page));
  const query = params.toString();
  return query ? `/?${query}` : '/';
}
