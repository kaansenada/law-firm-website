import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { currentAddress, messagePage, messageRow, renderApp } from '../testing/renderApp';

type ListAnswer = (status: string, page: number) => Response | Promise<Response>;

let listAnswer: ListAnswer;
let isLoggedIn: boolean;
let asked: string[];

const byView: ListAnswer = (status, page) => messagePage([messageRow(`${status} ${page}`)], 23, 2);

const link = (name: RegExp) => screen.getByRole('link', { name });
const row = (fullName: string) => screen.findByRole('link', { name: new RegExp(fullName) });
const click = (name: RegExp) => fireEvent.click(link(name));
const press = (name: string) => fireEvent.click(screen.getByRole('button', { name }));

beforeEach(() => {
  listAnswer = byView;
  asked = [];
  isLoggedIn = true;
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string) => {
      const { pathname, searchParams } = new URL(url, 'http://localhost');
      if (pathname === '/api/v1/session') return new Response('{"authenticated":true}', { status: isLoggedIn ? 200 : 401 });
      const [status, page] = [searchParams.get('status')!, Number(searchParams.get('page'))];
      asked.push(`${status} ${page}`);
      return listAnswer(status, page);
    }),
  );
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('the address', () => {
  it('decides the tab and page, and shows the total on the selected tab only', async () => {
    renderApp('/?durum=yanitlandi&sayfa=2');

    await row('ANSWERED 2');

    expect(link(/^Yanıtlandı/).textContent).toBe('Yanıtlandı (23)');
    expect(link(/^Yanıtlandı/).getAttribute('aria-current')).toBe('page');
    expect(link(/^Yeni/).textContent).toBe('Yeni');
    expect(link(/^Yeni/).getAttribute('aria-current')).toBeNull();
  });

  it.each(['/?durum=ANSWERED&sayfa=0', '/?durum=x&sayfa=-1', '/?sayfa=1e3', '/?sayfa=100001'])(
    'falls back to the first page of new messages for %s',
    async (address) => {
      renderApp(address);

      await row('NEW 1');
      expect(asked).toEqual(['NEW 1']);
    },
  );

  it('follows the tabs, the pages, back and forward, and says what is shown', async () => {
    renderApp('/');
    await row('NEW 1');
    expect(screen.queryByRole('link', { name: /Önceki/ })).toBeNull();

    click(/Sonraki/);
    await row('NEW 2');
    expect(currentAddress()).toBe('/?sayfa=2');
    expect(screen.queryByRole('link', { name: /Sonraki/ })).toBeNull();
    expect(document.activeElement?.textContent).toBe('Yeni mesajlar, sayfa 2');
    expect(screen.getByRole('status').textContent).toBe('Yeni mesajlar: 23 mesaj, sayfa 2 / 2');

    click(/^Yanıtlandı/);
    await row('ANSWERED 1');
    expect(currentAddress()).toBe('/?durum=yanitlandi');

    press('browser back');
    await row('NEW 2');
    press('browser forward');
    await row('ANSWERED 1');
  });

  it('goes to the last page that exists, without leaving the empty page in the history', async () => {
    listAnswer = (status, page) =>
      page > 2 ? messagePage([], 23, 2) : messagePage([messageRow(`${status} ${page}`)], 23, 2);
    renderApp('/?durum=yanitlandi');
    await row('ANSWERED 1');
    click(/^Yeni/);
    await row('NEW 1');
    listAnswer = (status, page) => (page > 1 ? messagePage([], 1, 1) : byView(status, page));
    click(/Sonraki/);

    await waitFor(() => expect(currentAddress()).toBe('/'));
    await row('NEW 1');

    press('browser back');
    await waitFor(() => expect(currentAddress()).toBe('/'));
    press('browser back');
    await waitFor(() => expect(currentAddress()).toBe('/?durum=yanitlandi'));
  });
});

describe('the list', () => {
  it('shows a name with HTML in it as text, and the time as Istanbul time', async () => {
    const name = '<img src=x onerror=alert(1)>';
    listAnswer = () => messagePage([messageRow(name, { id: '6766a1b2c3d4e5f601234567' })]);
    const { container } = renderApp('/');

    expect(await screen.findByText(name)).toBeTruthy();
    expect(container.querySelector('img')).toBeNull();
    expect(screen.getByText('21 Aralık 2026 13:15')).toBeTruthy();

    fireEvent.click(screen.getByText(name));
    expect(currentAddress()).toBe('/mesajlar/6766a1b2c3d4e5f601234567');
  });

  it.each([
    ['/', 'Yeni mesaj yok.'],
    ['/?durum=yanitlandi', 'Yanıtlandı olarak işaretlenmiş mesaj yok.'],
  ])('says that %s is empty', async (address, text) => {
    listAnswer = () => messagePage([]);
    renderApp(address);

    expect(await screen.findByText(text)).toBeTruthy();
    expect(screen.queryByRole('navigation', { name: 'Sayfalar' })).toBeNull();
  });

  it('says how long a new message has waited, and nothing about an answered one', async () => {
    vi.useFakeTimers({ toFake: ['Date'], now: new Date('2026-12-24T09:00:00Z') });
    listAnswer = () => messagePage([messageRow('eski'), messageRow('bugünkü', { createdAt: '2026-12-24T08:00:00Z' })]);
    renderApp('/');

    expect((await row('eski')).textContent).toContain('3 gündür bekliyor');
    expect((await row('bugünkü')).textContent).not.toContain('bekliyor');

    click(/^Yanıtlandı/);
    await screen.findByText(/Yanıtlanan mesajlar: 2 mesaj/);
    expect(screen.queryByText(/bekliyor/)).toBeNull();
    vi.useRealTimers();
  });

  it.each([
    ['/', '/?sayfa=3'],
    ['/?sayfa=2', '/?sayfa=3'],
    ['/?sayfa=3', undefined],
    ['/?durum=yanitlandi', undefined],
  ])('on %s leads to the oldest new messages: %s', async (address, target) => {
    listAnswer = (status, page) => messagePage([messageRow(`${status} ${page}`)], 45, 3);
    renderApp(address);
    await screen.findByRole('navigation', { name: 'Sayfalar' });

    expect(screen.queryByRole('link', { name: 'En eski mesajlar' })?.getAttribute('href')).toBe(target);
  });

  it('shows neither pager nor oldest link for a single page', async () => {
    listAnswer = () => messagePage([messageRow('tek')]);
    renderApp('/');
    await row('tek');

    expect(screen.queryByRole('navigation', { name: 'Sayfalar' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'En eski mesajlar' })).toBeNull();
  });

  it('never lets a late answer or old rows stand for the current view', async () => {
    let answerNew: (response: Response) => void = () => {};
    listAnswer = (status, page) =>
      status === 'NEW' ? new Promise<Response>((resolve) => (answerNew = resolve)) : byView(status, page);
    renderApp('/');
    await screen.findByText('Yükleniyor…');

    click(/^Yanıtlandı/);
    await row('ANSWERED 1');
    answerNew(messagePage([messageRow('late row')]));
    await new Promise((resolve) => setTimeout(resolve));
    expect(screen.queryByText('late row')).toBeNull();

    click(/^Yeni/);
    expect(screen.queryByText('ANSWERED 1')).toBeNull();
    expect(screen.getByRole('status').textContent).toBe('Yükleniyor…');
  });

  it.each([
    ['the service fails', () => new Response('{}', { status: 502 }), /Mesajlara şu anda ulaşılamıyor/],
    ['no answer comes', () => Promise.reject(new TypeError('fetch failed')), /Sunucuya ulaşılamadı/],
  ])('offers another try when %s', async (_case, failure, text) => {
    listAnswer = failure;
    renderApp('/');
    expect((await screen.findByRole('alert')).textContent).toMatch(text);

    listAnswer = byView;
    press('Tekrar dene');

    await row('NEW 1');
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('returns to login with the explanation when the session has ended', async () => {
    listAnswer = () => {
      isLoggedIn = false;
      return new Response('{}', { status: 401 });
    };
    renderApp('/?durum=yanitlandi');

    await waitFor(() => expect(currentAddress()).toBe('/giris'));
    expect(await screen.findByText(/Oturumunuz sona erdi/)).toBeTruthy();
  });
});
