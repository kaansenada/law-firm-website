import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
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

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('ContactForm focus and status', () => {
  it('focuses the first invalid field after an invalid submit', async () => {
    const fetchMock = respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm />);
    type(field(/Ad Soyad/), 'Deneme Kişi');

    submit();

    await waitFor(() => expect(document.activeElement).toBe(field(/E-posta/)));
    expect(field(/E-posta/).getAttribute('aria-invalid')).toBe('true');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('moves focus to the status box after a 202', async () => {
    respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm />);
    fillValidForm();

    submit();

    const status = screen.getByRole('status');
    await waitFor(() => expect(status.textContent).toContain('Mesajınız alınmıştır.'));
    expect(document.activeElement).toBe(status);
  });

  it('removes the status message once every error is fixed', async () => {
    respondWith(202, { status: 'RECEIVED' });
    render(<ContactForm />);
    const status = screen.getByRole('status');

    submit();
    await waitFor(() => expect(status.textContent).toContain('Form gönderilemedi.'));

    fillValidForm();

    expect(status.childElementCount).toBe(0);
    expect(status.textContent).toBe('');
  });
});
