export type ContactField = 'fullName' | 'email' | 'phone' | 'message' | 'privacyNoticeRead';

export interface ContactFormValues {
  fullName: string;
  email: string;
  phone: string;
  message: string;
  privacyNoticeRead: boolean;
}

export type FieldErrors = Partial<Record<ContactField, string>>;

export const LIMITS = {
  fullName: { min: 2, max: 100 },
  email: { max: 254 },
  phone: { min: 7, max: 20 },
  message: { min: 10, max: 2000 },
} as const;

const PHONE_PATTERN = new RegExp(`^\\+?[0-9 ()-]{${LIMITS.phone.min},${LIMITS.phone.max}}$`);
// WHY: the contract pattern does not count the optional leading "+", so the input allows one character more.
export const PHONE_INPUT_MAX_LENGTH = LIMITS.phone.max + 1;
// WHY: deliberately loose; the BFF is the authority on email format and its 400 is mapped back onto the field.
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const CONTACT_FIELDS: readonly ContactField[] = ['fullName', 'email', 'phone', 'message', 'privacyNoticeRead'];

export function isContactField(value: string): value is ContactField {
  return (CONTACT_FIELDS as readonly string[]).includes(value);
}

export function normalizedPhone(phone: string): string | null {
  const trimmed = phone.trim();
  return trimmed === '' ? null : trimmed;
}

export function validateContactForm(values: ContactFormValues): FieldErrors {
  const errors: FieldErrors = {};

  const fullName = values.fullName.trim();
  if (fullName.length === 0) {
    errors.fullName = 'Lütfen adınızı ve soyadınızı yazınız.';
  } else if (fullName.length < LIMITS.fullName.min) {
    errors.fullName = `Ad soyad en az ${LIMITS.fullName.min} karakter olmalıdır.`;
  } else if (fullName.length > LIMITS.fullName.max) {
    errors.fullName = `Ad soyad en fazla ${LIMITS.fullName.max} karakter olabilir.`;
  }

  const email = values.email.trim();
  if (email.length === 0) {
    errors.email = 'Lütfen e-posta adresinizi yazınız.';
  } else if (email.length > LIMITS.email.max) {
    errors.email = `E-posta adresi en fazla ${LIMITS.email.max} karakter olabilir.`;
  } else if (!EMAIL_PATTERN.test(email)) {
    errors.email = 'Lütfen geçerli bir e-posta adresi yazınız (örnek: ad@ornek.com).';
  }

  const phone = normalizedPhone(values.phone);
  if (phone !== null && !PHONE_PATTERN.test(phone)) {
    errors.phone = `Telefon numarası ${LIMITS.phone.min} ile ${LIMITS.phone.max} karakter arasında olmalı; yalnızca rakam, boşluk, +, ( ) ve - içerebilir.`;
  }

  const message = values.message.trim();
  if (message.length === 0) {
    errors.message = 'Lütfen mesajınızı yazınız.';
  } else if (message.length < LIMITS.message.min) {
    errors.message = `Mesajınız en az ${LIMITS.message.min} karakter olmalıdır.`;
  } else if (message.length > LIMITS.message.max) {
    errors.message = `Mesajınız en fazla ${LIMITS.message.max} karakter olabilir.`;
  }

  if (!values.privacyNoticeRead) {
    errors.privacyNoticeRead = "Formu gönderebilmek için Aydınlatma Metni'ni okuduğunuzu işaretleyiniz.";
  }

  return errors;
}

export const SERVER_FALLBACK_MESSAGES: Record<ContactField, string> = {
  fullName: 'Lütfen ad soyad alanını kontrol ediniz.',
  email: 'Lütfen e-posta adresinizi kontrol ediniz.',
  phone: 'Lütfen telefon numaranızı kontrol ediniz.',
  message: 'Lütfen mesajınızı kontrol ediniz.',
  privacyNoticeRead: "Formu gönderebilmek için Aydınlatma Metni'ni okuduğunuzu işaretleyiniz.",
};

export function formatWait(seconds: number): string {
  if (seconds < 60) return `${Math.max(seconds, 1)} saniye`;
  const minutes = Math.ceil(seconds / 60);
  if (minutes < 60) return `${minutes} dakika`;
  return `${Math.ceil(minutes / 60)} saat`;
}
