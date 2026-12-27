import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App';

interface Backend {
  isLoggedIn: boolean;
  loginAnswer: () => Response | Promise<Response>;
  logoutAnswer: () => Response;
}

const ENDED_NOTICE = /Oturumunuz sona erdi/;

let backend: Backend;
let fetchMock: ReturnType<typeof stubBackend>;

function stubBackend() {
  const mock = vi.fn(async (_url: string, init: RequestInit) => {
    if (init.method === 'POST') {
      const response = await backend.loginAnswer();
      if (response.ok) backend.isLoggedIn = true;
      return response;
    }
    if (init.method === 'DELETE') return backend.logoutAnswer();
    return backend.isLoggedIn
      ? new Response('{"authenticated":true}', { status: 200 })
      : new Response('{}', { status: 401 });
  });
  vi.stubGlobal('fetch', mock);
  return mock;
}

function CurrentAddress() {
  const { pathname, search } = useLocation();
  return <output aria-label="address">{`${pathname}${search}`}</output>;
}

function open(address: string) {
  render(
    <MemoryRouter initialEntries={[address]}>
      <App />
      <CurrentAddress />
    </MemoryRouter>,
  );
}

const address = () => screen.getByLabelText('address').textContent;
const passwordInput = () => screen.getByLabelText<HTMLInputElement>('Şifre');
const sentLogins = () => fetchMock.mock.calls.filter(([, init]) => init.method === 'POST').length;
const logoutButton = () => screen.findByRole('button', { name: 'Çıkış' });

async function submitLogin() {
  fireEvent.change(await screen.findByLabelText('Kullanıcı adı'), { target: { value: 'ornek-kullanici' } });
  fireEvent.change(passwordInput(), { target: { value: 'ornek-sifre-degil' } });
  fireEvent.click(screen.getByRole('button', { name: 'Giriş yap' }));
}

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token; path=/';
  backend = {
    isLoggedIn: false,
    loginAnswer: () => new Response(null, { status: 204 }),
    logoutAnswer: () => new Response(null, { status: 204 }),
  };
  fetchMock = stubBackend();
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('login', () => {
  it('shows one message for a wrong login and clears the password', async () => {
    backend.loginAnswer = () => new Response('{}', { status: 401 });
    open('/giris');

    await submitLogin();

    expect((await screen.findByRole('alert')).textContent).toBe('Kullanıcı adı veya şifre hatalı.');
    expect(passwordInput().value).toBe('');
    expect(screen.queryByText(ENDED_NOTICE)).toBeNull();
  });

  it('says how long to wait after too many attempts', async () => {
    backend.loginAnswer = () => new Response('{}', { status: 429, headers: { 'Retry-After': '540' } });
    open('/giris');

    await submitLogin();

    expect((await screen.findByRole('alert')).textContent).toContain('9 dakika sonra');
  });

  it('sends one request when submitted twice', async () => {
    backend.loginAnswer = () => new Promise(() => {});
    open('/giris');

    await submitLogin();
    fireEvent.submit(passwordInput().closest('form')!);

    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Giriş yapılıyor…' }).disabled).toBe(true);
    expect(sentLogins()).toBe(1);
  });

  it('sends a logged-in user on to the inbox', async () => {
    backend.isLoggedIn = true;
    open('/giris');

    await logoutButton();
    expect(address()).toBe('/');
  });

  it('returns to the wanted page after login', async () => {
    open('/?durum=ANSWERED&sayfa=2');
    expect(await screen.findByLabelText('Kullanıcı adı')).toBeTruthy();
    expect(address()).toBe('/giris');
    expect(screen.queryByText(ENDED_NOTICE)).toBeNull();

    await submitLogin();

    await logoutButton();
    expect(address()).toBe('/?durum=ANSWERED&sayfa=2');
  });
});

describe('logout', () => {
  beforeEach(() => {
    backend.isLoggedIn = true;
  });

  it('returns to login without the ended-session explanation', async () => {
    backend.logoutAnswer = () => {
      backend.isLoggedIn = false;
      return new Response(null, { status: 204 });
    };
    open('/');

    fireEvent.click(await logoutButton());

    await screen.findByLabelText('Kullanıcı adı');
    expect(screen.queryByText(ENDED_NOTICE)).toBeNull();
  });

  it('explains that the session had ended when a protected call gets 401', async () => {
    backend.logoutAnswer = () => {
      backend.isLoggedIn = false;
      return new Response('{}', { status: 401 });
    };
    open('/');

    fireEvent.click(await logoutButton());

    expect(await screen.findByText(ENDED_NOTICE)).toBeTruthy();
    expect(address()).toBe('/giris');
  });

  it('stays and says so when the logout fails', async () => {
    backend.logoutAnswer = () => new Response('{}', { status: 500 });
    open('/');

    fireEvent.click(await logoutButton());

    await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('Çıkış yapılamadı'));
    expect(address()).toBe('/');
  });
});
