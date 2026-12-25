import { describe, expect, it } from 'vitest';
import {
  LIMITS,
  PHONE_INPUT_MAX_LENGTH,
  formatWait,
  isContactField,
  normalizedPhone,
  validateContactForm,
  type ContactFormValues,
} from './validation';

const VALID: ContactFormValues = {
  fullName: 'Deneme Kişi',
  email: 'deneme@example.com',
  phone: '',
  message: 'Bu bir deneme mesajıdır.',
  privacyNoticeRead: true,
};

describe('validateContactForm', () => {
  it('accepts a complete form', () => {
    expect(validateContactForm(VALID)).toEqual({});
  });

  it('reports every required field when the form is empty', () => {
    const errors = validateContactForm({ fullName: '', email: '', phone: '', message: '', privacyNoticeRead: false });
    expect(Object.keys(errors).sort()).toEqual(['email', 'fullName', 'message', 'privacyNoticeRead']);
  });

  it('trims the name before the length checks', () => {
    expect(validateContactForm({ ...VALID, fullName: '  A  ' }).fullName).toContain(`${LIMITS.fullName.min}`);
    expect(validateContactForm({ ...VALID, fullName: '  Ab  ' }).fullName).toBeUndefined();
  });

  it('rejects a name and a message over the maximum', () => {
    const errors = validateContactForm({
      ...VALID,
      fullName: 'a'.repeat(LIMITS.fullName.max + 1),
      message: 'a'.repeat(LIMITS.message.max + 1),
    });
    expect(errors.fullName).toBeDefined();
    expect(errors.message).toBeDefined();
  });

  it('rejects a short message', () => {
    expect(validateContactForm({ ...VALID, message: 'kısa' }).message).toBeDefined();
  });

  it('rejects a malformed or overlong email', () => {
    expect(validateContactForm({ ...VALID, email: 'deneme@' }).email).toBeDefined();
    const local = 'a'.repeat(LIMITS.email.max);
    expect(validateContactForm({ ...VALID, email: `${local}@example.com` }).email).toBeDefined();
  });

  it('treats a blank phone as no phone', () => {
    expect(validateContactForm({ ...VALID, phone: '   ' }).phone).toBeUndefined();
  });

  it('applies the contract phone pattern', () => {
    expect(validateContactForm({ ...VALID, phone: '+90 (232) 000-00-00' }).phone).toBeUndefined();
    expect(validateContactForm({ ...VALID, phone: '123456' }).phone).toBeDefined();
    expect(validateContactForm({ ...VALID, phone: '0232 000 00 0x' }).phone).toBeDefined();
    expect(validateContactForm({ ...VALID, phone: `+${'0'.repeat(LIMITS.phone.max)}` }).phone).toBeUndefined();
    expect(validateContactForm({ ...VALID, phone: '0'.repeat(LIMITS.phone.max + 1) }).phone).toBeDefined();
  });

  it('requires the privacy notice acknowledgement', () => {
    expect(validateContactForm({ ...VALID, privacyNoticeRead: false }).privacyNoticeRead).toBeDefined();
  });
});

describe('helpers', () => {
  it('lets the phone input hold a leading plus and the longest valid number', () => {
    expect(PHONE_INPUT_MAX_LENGTH).toBe(LIMITS.phone.max + 1);
  });

  it('normalizes the phone', () => {
    expect(normalizedPhone('  ')).toBeNull();
    expect(normalizedPhone(' 0232 000 00 00 ')).toBe('0232 000 00 00');
  });

  it('recognizes contact fields only', () => {
    expect(isContactField('email')).toBe(true);
    expect(isContactField('website')).toBe(false);
  });

  it('formats the wait in Turkish units', () => {
    expect(formatWait(0)).toBe('1 saniye');
    expect(formatWait(45)).toBe('45 saniye');
    expect(formatWait(61)).toBe('2 dakika');
    expect(formatWait(3600)).toBe('1 saat');
    expect(formatWait(3601)).toBe('2 saat');
  });
});
