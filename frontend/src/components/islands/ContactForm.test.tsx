import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { renderToString } from 'react-dom/server';
import { afterEach, describe, expect, it, vi } from 'vitest';
import ContactForm from './ContactForm';

function respondWith(status: number, body?: unknown) {
  const fetchMock = vi.fn(async () => new Response(body === undefined ? null : JSON.stringify(body), { status }));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

function field(name: RegExp): HTMLInputElement | HTMLTextAreaElement {
  return screen.getByLabelText(name);
}

function type(element: HTMLElement, value: string) {
  fireEvent.change(element, { target: { value } });
}

function fillValidForm() {
  type(field(/Ad Soyad/), 'Deneme Kişi');
  type(field(/E-posta/), 'deneme@example.com');
  type(field(/Mesaj/), 'Bu bir deneme mesajıdır.');
  fireEvent.click(field(/okudum/));
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: 'Gönder' }));
}

function mountServerMarkup() {
  const container = document.createElement('div');
  container.innerHTML = renderToString(<ContactForm phone={null} />);
  document.body.append(container);
  return container;
}

function submitButton(): HTMLButtonElement {
  return screen.getByRole('button', { name: 'Gönder' });
}

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  document.body.replaceChildren();
  vi.unstubAllGlobals();
});

describe('ContactForm focus and status', () => {
  it('focuses the first invalid field after an invalid submit', async () => {
    const fetchMock = respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm phone={null} />);
    type(field(/Ad Soyad/), 'Deneme Kişi');

    submit();

    await waitFor(() => expect(document.activeElement).toBe(field(/E-posta/)));
    expect(field(/E-posta/).getAttribute('aria-invalid')).toBe('true');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('moves focus to the status box after a 202', async () => {
    respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('Mesajınız alınmıştır.'));
    await waitFor(() => expect(document.activeElement).toBe(status));
  });

  it('says after a timeout that the message may have arrived, and keeps the typed values', async () => {
    vi.spyOn(AbortSignal, 'timeout').mockReturnValue(AbortSignal.abort());
    vi.stubGlobal('fetch', vi.fn(async (_url: string, init: RequestInit) => init.signal?.throwIfAborted()));
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('Mesajınız bize ulaşmış olabilir'));
    expect(status.textContent).not.toContain('gönderilemedi');
    await waitFor(() => expect(document.activeElement).toBe(status));
    expect(field(/Mesaj/).value).toBe('Bu bir deneme mesajıdır.');
    expect(submitButton().disabled).toBe(false);
  });

  it('says after a lost connection that the result is unknown and asks to resend, keeping the typed values', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('Failed to fetch'))));
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('sonucu doğrulanamadı'));
    expect(status.textContent).toContain('Mesajınız bize ulaşmamış olabilir.');
    expect(status.textContent).toContain('yeniden gönderiniz');
    expect(status.textContent).not.toContain('gönderilemedi');
    expect(status.textContent).not.toContain('gerekmez');
    await waitFor(() => expect(document.activeElement).toBe(status));
    expect(field(/Mesaj/).value).toBe('Bu bir deneme mesajıdır.');
    expect(submitButton().disabled).toBe(false);
  });

  it('says after a server error that the message was not sent', async () => {
    respondWith(500);
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('Mesajınız şu anda gönderilemedi.'));
  });

  it('removes the status message once every error is fixed', async () => {
    respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm phone={null} />);
    const status = screen.getByRole('status');

    submit();
    await waitFor(() => expect(status.textContent).toContain('Form gönderilemedi.'));

    fillValidForm();

    expect(status.childElementCount).toBe(0);
    expect(status.textContent).toBe('');
  });
});

describe('ContactForm phone alternative', () => {
  const PHONE = '+90 (212) 000 00 00';

  function loseConnection() {
    vi.stubGlobal('fetch', vi.fn(async () => Promise.reject(new TypeError('Failed to fetch'))));
  }

  function timeOut() {
    vi.spyOn(AbortSignal, 'timeout').mockReturnValue(AbortSignal.abort());
    loseConnection();
  }

  const cases = [
    ['a lost connection', loseConnection, 'Bağlantı kesildi', 'telefondan da ulaşabilirsiniz'],
    ['a timeout', timeOut, 'bize ulaşmış olabilir', 'ulaşıp ulaşmadığını'],
    ['a server error', () => respondWith(500), 'şu anda gönderilemedi', 'telefondan da ulaşabilirsiniz'],
  ] as const;

  it.each(cases)('offers the phone once after %s', async (_case, fail, message, phoneText) => {
    fail();
    render(<ContactForm phone={PHONE} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain(message));
    expect(status.textContent).toContain(phoneText);
    const links = within(status).getAllByRole('link');
    expect(links.map((link) => [link.textContent, link.getAttribute('href')])).toEqual([[PHONE, 'tel:+902120000000']]);
  });

  it.each(cases)('leaves the phone out after %s when the office has none', async (_case, fail, message) => {
    fail();
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain(message));
    expect(status.textContent).not.toContain('telefon');
    expect(within(status).queryByRole('link')).toBeNull();
  });

  it('says after a timeout without a phone when to send again', async () => {
    timeOut();
    render(<ContactForm phone={null} />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('Size dönüş yapılmazsa'));
    expect(status.textContent).not.toContain('daha sonra');
  });
});

describe('ContactForm message caution', () => {
  it('shows the caution above the message box and ties it to the box', () => {
    render(<ContactForm phone={null} />);
    const message = field(/Mesaj/);
    const caution = document.getElementById(message.getAttribute('aria-describedby') ?? '');

    expect(caution?.textContent).toContain('ayrıntılarını yazmayınız');
    expect(caution?.textContent).toContain('ceza mahkûmiyeti');
    expect(caution && message.compareDocumentPosition(caution)).toBe(Node.DOCUMENT_POSITION_PRECEDING);
  });
});

describe('ContactForm before and during hydration', () => {
  it('never puts field values in a URL when submitted natively', () => {
    const form = mountServerMarkup().querySelector('form');

    expect(form?.getAttribute('method')).toBe('post');
  });

  it('does not submit natively while the server markup is not hydrated', () => {
    const container = mountServerMarkup();
    const onNativeSubmit = vi.fn((event: Event) => event.preventDefault());
    container.addEventListener('submit', onNativeSubmit);

    submitButton().click();

    expect(submitButton().disabled).toBe(true);
    expect(onNativeSubmit).not.toHaveBeenCalled();
  });

  it('tells visitors without JavaScript that the form needs it', () => {
    const notice = mountServerMarkup().querySelector('noscript');

    expect(notice?.textContent).toContain('JavaScript');
  });

  it('enables the submit button once hydrated', () => {
    const container = mountServerMarkup();

    render(<ContactForm phone={null} />, { container, hydrate: true });

    expect(submitButton().disabled).toBe(false);
  });

  it('keeps and sends what was typed before hydration', async () => {
    const fetchMock = respondWith(202, { status: 'RECEIVED' });
    const container = mountServerMarkup();
    field(/Ad Soyad/).value = 'Deneme Kişi';
    field(/E-posta/).value = 'deneme@example.com';
    field(/Telefon/).value = '0212 000 00 00';
    field(/Mesaj/).value = 'Bu bir deneme mesajıdır.';
    (field(/okudum/) as HTMLInputElement).checked = true;

    render(<ContactForm phone={null} />, { container, hydrate: true });

    expect(field(/Ad Soyad/).value).toBe('Deneme Kişi');
    submit();
    await waitFor(() => expect(fetchMock).toHaveBeenCalledOnce());
    const [, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(JSON.parse(String(init.body))).toMatchObject({
      fullName: 'Deneme Kişi',
      email: 'deneme@example.com',
      phone: '0212 000 00 00',
      message: 'Bu bir deneme mesajıdır.',
      privacyNoticeRead: true,
    });
  });
});
