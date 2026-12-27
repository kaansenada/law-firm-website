import { render, screen } from '@testing-library/react';
import { MemoryRouter, useLocation, useNavigate } from 'react-router';
import App from '../App';
import type { Message, MessagePage, MessageRow } from '../lib/api/client';

function CurrentAddress() {
  const { pathname, search } = useLocation();
  const navigate = useNavigate();
  return (
    <>
      <span aria-label="address">{`${pathname}${search}`}</span>
      <button type="button" onClick={() => void navigate(-1)}>
        browser back
      </button>
      <button type="button" onClick={() => void navigate(1)}>
        browser forward
      </button>
    </>
  );
}

export function renderApp(address: string) {
  return render(
    <MemoryRouter initialEntries={[address]}>
      <App />
      <CurrentAddress />
    </MemoryRouter>,
  );
}

export const currentAddress = () => screen.getByLabelText('address').textContent;

export function messageRow(fullName: string, overrides: Partial<MessageRow> = {}): MessageRow {
  return {
    id: fullName,
    fullName,
    createdAt: '2026-12-21T10:15:30.123Z',
    preview: 'Örnek mesaj',
    ...overrides,
  };
}

export function messagePage(items: MessageRow[], total = items.length, pageCount = total === 0 ? 0 : 1): Response {
  const body: MessagePage = { items, total, pageCount };
  return new Response(JSON.stringify(body), { status: 200 });
}

export function messageDetail(overrides: Partial<Message> = {}): Response {
  const body: Message = {
    id: '6766a1b2c3d4e5f601234567',
    fullName: 'Örnek Kişi',
    email: 'ornek.kisi@example.com',
    phone: '+90 (232) 000-00 00',
    message: 'Birinci paragraf.\n\nİkinci paragraf.',
    createdAt: '2026-12-21T10:15:30.123Z',
    status: 'NEW',
    ...overrides,
  };
  return new Response(JSON.stringify(body), { status: 200 });
}
