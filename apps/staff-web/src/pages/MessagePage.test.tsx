import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { currentAddress, messageDetail, messagePage, messageRow, renderApp } from '../testing/renderApp';

const ID = '6766a1b2c3d4e5f601234567';
const ADDRESS = `/mesajlar/${ID}`;
const MARK = 'Yanıtlandı olarak işaretle';
const UNMARK = 'Yeni olarak işaretle';

type Answer = () => Response | Promise<Response>;

let detail: (id: string) => Response | Promise<Response>;
let change: Answer;
let changes: { url: string; body: unknown }[];
let loads: number;
let isLoggedIn: boolean;

const status = (code: number) => new Response(code === 204 ? null : '{}', { status: code });
const button = (name: string) => screen.findByRole<HTMLButtonElement>('button', { name });
const shown = (text: string | RegExp) => screen.findByText(text);
const linkHref = (name: string) => screen.queryByRole('link', { name })?.getAttribute('href');

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token; path=/';
  detail = () => messageDetail();
  change = () => status(204);
  changes = [];
  loads = 0;
  isLoggedIn = true;
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string, init: RequestInit) => {
      if (url === '/api/v1/session') {
        return new Response('{"authenticated":true}', { status: isLoggedIn ? 200 : 401 });
      }
      if (init.method === 'PUT') {
        changes.push({ url, body: JSON.parse(String(init.body)) });
        return change();
      }
      if (url.startsWith('/api/v1/messages?')) {
        return messagePage([messageRow('Birinci', { id: 'a' }), messageRow('İkinci', { id: 'b' })], 23, 2);
      }
      loads += 1;
      return detail(url.split('/').pop()!);
    }),
  );
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('a message', () => {
  it('shows the contact data as text and links, and the text with its line breaks', async () => {
    renderApp(ADDRESS);

    const name = await screen.findByRole('heading', { name: 'Örnek Kişi' });
    await waitFor(() => expect(document.activeElement).toBe(name));
    expect(screen.getByText('ornek.kisi@example.com')).toBeTruthy();
    expect(screen.getByText('+90 (232) 000-00 00')).toBeTruthy();
    expect(linkHref('E-posta gönder')).toBe('mailto:ornek.kisi@example.com');
    expect(linkHref('Telefonla ara')).toBe('tel:+902320000000');
    expect(screen.getByText(/Birinci paragraf/).textContent).toBe('Birinci paragraf.\n\nİkinci paragraf.');
    expect(screen.getByText('21 Aralık 2026 13:15')).toBeTruthy();
    expect(document.title).toBe('Mesajlar - Büro paneli');
  });

  it('has no call link without a phone number and shows HTML as text', async () => {
    detail = () => messageDetail({ phone: null, message: '<img src=x>' });
    const { container } = renderApp(ADDRESS);

    await shown('<img src=x>');
    expect(linkHref('Telefonla ara')).toBeUndefined();
    expect(container.querySelector('img')).toBeNull();
  });

  it.each([
    ['new', { status: 'NEW' as const }, true],
    ['new without any contact link', { status: 'NEW' as const, phone: null, email: 'a@b@example.com' }, true],
    ['answered', { status: 'ANSWERED' as const }, false],
  ])('reminds to mark a %s message only while it is not answered', async (_case, overrides, reminded) => {
    detail = () => messageDetail(overrides);
    renderApp(ADDRESS);
    await screen.findByRole('heading', { name: 'Örnek Kişi' });

    expect(screen.queryByText('Yanıtladıktan sonra mesajı işaretlemeyi unutmayınız.') !== null).toBe(reminded);
  });

  it('goes back to the tab and page the user came from', async () => {
    renderApp('/?durum=yanitlandi&sayfa=2');
    fireEvent.click(await screen.findByRole('link', { name: /Birinci/ }));
    await shown('ornek.kisi@example.com');

    fireEvent.click(screen.getByRole('link', { name: '‹ Mesajlar' }));

    expect(currentAddress()).toBe('/?durum=yanitlandi&sayfa=2');
  });

  it('goes back to the new messages after a direct visit', async () => {
    renderApp(ADDRESS);
    await shown('ornek.kisi@example.com');

    expect(linkHref('‹ Mesajlar')).toBe('/');
  });

  it('never shows the answer for another id', async () => {
    let answerFirst: (response: Response) => void = () => {};
    detail = (id) =>
      id === 'a' ? new Promise<Response>((resolve) => (answerFirst = resolve)) : messageDetail({ id, fullName: 'Yeni kişi' });
    renderApp('/');
    fireEvent.click(await screen.findByRole('link', { name: /Birinci/ }));
    fireEvent.click(screen.getByRole('button', { name: 'browser back' }));
    fireEvent.click(await screen.findByRole('link', { name: /İkinci/ }));
    await shown('Yeni kişi');

    answerFirst(messageDetail({ fullName: 'Eski kişi' }));
    await new Promise((resolve) => setTimeout(resolve));

    expect(screen.queryByText('Eski kişi')).toBeNull();
  });
});

describe('the status change', () => {
  it('marks answered and back, showing and announcing what the server confirmed', async () => {
    let confirm: (response: Response) => void = () => {};
    change = () => new Promise<Response>((resolve) => (confirm = resolve));
    renderApp(ADDRESS);

    fireEvent.click(await button(MARK));
    const saving = await button('Kaydediliyor…');
    fireEvent.click(saving);
    expect(saving.disabled).toBe(true);
    expect(screen.getByText('Durum: Yeni')).toBeTruthy();
    await waitFor(() => expect(changes).toHaveLength(1));
    confirm(status(204));

    const notice = await shown('Mesaj yanıtlandı olarak işaretlendi.');
    await waitFor(() => expect(document.activeElement).toBe(notice));
    expect(screen.getByText('Durum: Yanıtlandı')).toBeTruthy();
    expect(changes).toEqual([{ url: `/api/v1/messages/${ID}/status`, body: { status: 'ANSWERED' } }]);

    change = () => status(204);
    fireEvent.click(await button(UNMARK));
    await shown('Mesaj yeni olarak işaretlendi.');
    expect(screen.getByText('Durum: Yeni')).toBeTruthy();
    expect(changes[1]?.body).toEqual({ status: 'NEW' });
  });

  it.each([
    ['the service fails', () => status(502)],
    ['no answer comes', () => Promise.reject(new TypeError('fetch failed'))],
  ])('loads the message again, without repeating the change, when %s', async (_case, failure) => {
    change = failure;
    renderApp(ADDRESS);
    const mark = await button(MARK);
    detail = () => messageDetail({ status: 'ANSWERED' });

    fireEvent.click(mark);

    const notice = await shown(/kaydedilmiş olabilir\. Aşağıda/);
    await waitFor(() => expect(document.activeElement).toBe(notice));
    expect(screen.getByText('Durum: Yanıtlandı')).toBeTruthy();
    expect(changes).toHaveLength(1);
    expect(loads).toBe(2);
  });

  it('shows no status it cannot confirm when the reload fails too', async () => {
    change = () => status(502);
    renderApp(ADDRESS);
    const mark = await button(MARK);
    detail = () => status(502);

    fireEvent.click(mark);

    expect((await screen.findByRole('alert')).textContent).toContain('ulaşılamıyor');
    expect(screen.getByText(/kaydedilmiş olabilir/)).toBeTruthy();
    expect(screen.queryByText(/^Durum:/)).toBeNull();

    detail = () => messageDetail();
    fireEvent.click(screen.getByRole('button', { name: 'Tekrar dene' }));
    await shown('Durum: Yeni');
    expect(changes).toHaveLength(1);
  });

  it('says why a refused change did not happen', async () => {
    change = () => status(403);
    renderApp(ADDRESS);

    fireEvent.click(await button(MARK));

    await shown(/Güvenlik doğrulaması başarısız oldu, durum değiştirilmedi/);
    expect(screen.getByText('Durum: Yeni')).toBeTruthy();
    expect(loads).toBe(1);
  });
});

describe('problems', () => {
  it.each(['opening', 'changing'])('says the message no longer exists when %s gets 404', async (moment) => {
    if (moment === 'opening') detail = () => status(404);
    change = () => status(404);
    renderApp(ADDRESS);
    if (moment === 'changing') fireEvent.click(await button(MARK));

    await shown(/Bu mesaj artık yok/);
    expect(linkHref('‹ Mesajlar')).toBe('/');
    expect(screen.queryByText('ornek.kisi@example.com')).toBeNull();
  });

  it('offers another try when loading fails', async () => {
    detail = () => status(500);
    renderApp(ADDRESS);
    await screen.findByRole('alert');

    detail = () => messageDetail();
    fireEvent.click(screen.getByRole('button', { name: 'Tekrar dene' }));

    await shown('ornek.kisi@example.com');
  });

  it.each(['opening', 'changing'])('returns to login when %s gets 401', async (moment) => {
    const ended = () => {
      isLoggedIn = false;
      return status(401);
    };
    if (moment === 'opening') detail = ended;
    change = ended;
    renderApp(ADDRESS);
    if (moment === 'changing') fireEvent.click(await button(MARK));

    await shown(/Oturumunuz sona erdi/);
    expect(currentAddress()).toBe('/giris');
  });
});
