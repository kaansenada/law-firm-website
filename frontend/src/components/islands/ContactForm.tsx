import { useEffect, useId, useLayoutEffect, useRef, useState, type ChangeEvent, type SubmitEvent } from 'react';
import { createContactRequest, type ContactResult, type FieldError } from '../../lib/api/client';
import {
  CONTACT_FIELDS,
  LIMITS,
  PHONE_INPUT_MAX_LENGTH,
  SERVER_FALLBACK_MESSAGES,
  formatWait,
  isContactField,
  normalizedPhone,
  validateContactForm,
  type ContactField,
  type ContactFormValues,
  type FieldErrors,
} from '../../lib/contact/validation';
import { PRIVACY_NOTICE_PATH, PRIVACY_NOTICE_VERSION } from '../../lib/kvkk/notice';

type FocusTarget = 'firstInvalid' | 'status';

type Status =
  | { kind: 'idle' }
  | { kind: 'submitting' }
  | { kind: 'success' }
  | { kind: 'invalid' }
  | { kind: 'outdatedNotice' }
  | { kind: 'rateLimited'; retryAfterSeconds: number | null }
  | { kind: 'failed' };

const EMPTY_VALUES: ContactFormValues = {
  fullName: '',
  email: '',
  phone: '',
  message: '',
  privacyNoticeRead: false,
};

function readFormValues(form: HTMLFormElement): ContactFormValues {
  const data = new FormData(form);
  const text = (field: ContactField) => String(data.get(field) ?? '');
  return {
    fullName: text('fullName'),
    email: text('email'),
    phone: text('phone'),
    message: text('message'),
    privacyNoticeRead: data.has('privacyNoticeRead'),
  };
}

function serverErrorsToFields(errors: FieldError[]): FieldErrors {
  const mapped: FieldErrors = {};
  for (const error of errors) {
    if (isContactField(error.field) && mapped[error.field] === undefined) {
      mapped[error.field] = error.message?.trim() || SERVER_FALLBACK_MESSAGES[error.field];
    }
  }
  return mapped;
}

function statusFromResult(result: Exclude<ContactResult, { kind: 'validation' }>): Status {
  switch (result.kind) {
    case 'accepted':
      return { kind: 'success' };
    case 'outdatedNotice':
      return { kind: 'outdatedNotice' };
    case 'rateLimited':
      return { kind: 'rateLimited', retryAfterSeconds: result.retryAfterSeconds };
    case 'serverError':
    case 'networkError':
      return { kind: 'failed' };
  }
}

export default function ContactForm() {
  const idPrefix = useId();
  const [values, setValues] = useState<ContactFormValues>(EMPTY_VALUES);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [status, setStatus] = useState<Status>({ kind: 'idle' });
  const [isHydrated, setIsHydrated] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);
  const submittingRef = useRef(false);
  const fieldRefs = useRef<Partial<Record<ContactField, HTMLInputElement | HTMLTextAreaElement | null>>>({});
  const statusRef = useRef<HTMLDivElement>(null);
  const pendingFocus = useRef<FocusTarget | null>(null);

  const isSubmitting = status.kind === 'submitting';
  const ids = (field: ContactField) => ({
    input: `${idPrefix}-${field}`,
    error: `${idPrefix}-${field}-error`,
    hint: `${idPrefix}-${field}-hint`,
  });

  // WHY: React keeps text typed before hydration in the DOM but not in state, and the next render would erase it.
  useLayoutEffect(() => {
    if (formRef.current) setValues(readFormValues(formRef.current));
    setIsHydrated(true);
  }, []);

  // WHY: focusing after the commit lets screen readers hear the error text that aria-describedby points to.
  useEffect(() => {
    const target = pendingFocus.current;
    if (target === null) return;
    pendingFocus.current = null;
    if (target === 'status') {
      statusRef.current?.focus();
      return;
    }
    const first = CONTACT_FIELDS.find((field) => errors[field] !== undefined);
    if (first) fieldRefs.current[first]?.focus();
  }, [errors, status]);

  function requestFocus(target: FocusTarget) {
    pendingFocus.current = target;
  }

  function handleChange(field: Exclude<ContactField, 'privacyNoticeRead'>) {
    return (event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
      const { value } = event.target;
      setValues((previous) => ({ ...previous, [field]: value }));
      if (errors[field]) setErrors((previous) => ({ ...previous, [field]: undefined }));
    };
  }

  function handleNoticeChange(event: ChangeEvent<HTMLInputElement>) {
    const { checked } = event.target;
    setValues((previous) => ({ ...previous, privacyNoticeRead: checked }));
    if (errors.privacyNoticeRead) setErrors((previous) => ({ ...previous, privacyNoticeRead: undefined }));
  }

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submittingRef.current) return;

    const clientErrors = validateContactForm(values);
    if (Object.keys(clientErrors).length > 0) {
      setErrors(clientErrors);
      setStatus({ kind: 'invalid' });
      requestFocus('firstInvalid');
      return;
    }

    const honeypot = new FormData(event.currentTarget).get('website');

    submittingRef.current = true;
    setErrors({});
    setStatus({ kind: 'submitting' });

    try {
      const result = await createContactRequest({
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phone: normalizedPhone(values.phone),
        message: values.message.trim(),
        privacyNoticeRead: true,
        privacyNoticeVersion: PRIVACY_NOTICE_VERSION,
        website: typeof honeypot === 'string' ? honeypot : '',
      });

      if (result.kind === 'validation') {
        const serverErrors = serverErrorsToFields(result.errors);
        if (Object.keys(serverErrors).length > 0) {
          setErrors(serverErrors);
          setStatus({ kind: 'invalid' });
          requestFocus('firstInvalid');
        } else {
          setStatus({ kind: 'failed' });
          requestFocus('status');
        }
        return;
      }

      if (result.kind === 'accepted') setValues(EMPTY_VALUES);
      setStatus(statusFromResult(result));
      requestFocus('status');
    } finally {
      submittingRef.current = false;
    }
  }

  const errorCount = Object.values(errors).filter(Boolean).length;
  const visibleStatus: Status = status.kind === 'invalid' && errorCount === 0 ? { kind: 'idle' } : status;

  function describedBy(field: ContactField, hasHint = false): string | undefined {
    const parts = [hasHint ? ids(field).hint : null, errors[field] ? ids(field).error : null].filter(Boolean);
    return parts.length > 0 ? parts.join(' ') : undefined;
  }

  function renderStatus() {
    switch (visibleStatus.kind) {
      case 'idle':
        return null;
      case 'submitting':
        return <p>Mesajınız gönderiliyor. Bu işlem birkaç saniye sürebilir, lütfen sayfadan ayrılmayınız.</p>;
      case 'success':
        return (
          <p>
            Mesajınız alınmıştır. Teşekkür ederiz. Talebiniz incelendikten sonra size dönüş yapılır.
          </p>
        );
      case 'invalid':
        return (
          <p>
            Form gönderilemedi. Lütfen işaretlenen {errorCount > 1 ? `${errorCount} alanı` : 'alanı'} kontrol ediniz.
          </p>
        );
      case 'outdatedNotice':
        return (
          <>
            <p>
              Aydınlatma Metni güncellenmiştir. Lütfen sayfayı yenileyip metni tekrar okuduktan sonra formu yeniden
              gönderiniz.
            </p>
            <p>
              <button type="button" className="button" onClick={() => window.location.reload()}>
                Sayfayı yenile
              </button>
            </p>
          </>
        );
      case 'rateLimited':
        return (
          <p>
            Kısa sürede çok sayıda gönderim yapıldı.{' '}
            {visibleStatus.retryAfterSeconds !== null
              ? `Lütfen yaklaşık ${formatWait(visibleStatus.retryAfterSeconds)} sonra tekrar deneyiniz.`
              : 'Lütfen bir süre sonra tekrar deneyiniz.'}
          </p>
        );
      case 'failed':
        return (
          <p>
            Mesajınız şu anda gönderilemedi. Lütfen bir süre sonra tekrar deneyiniz. Yazdığınız bilgiler bu sayfada
            korunmaktadır.
          </p>
        );
    }
  }

  const statusTone =
    visibleStatus.kind === 'success'
      ? 'status--success'
      : visibleStatus.kind === 'submitting' || visibleStatus.kind === 'rateLimited' || visibleStatus.kind === 'outdatedNotice'
        ? 'status--info'
        : 'status--error';

  return (
    // WHY: post keeps personal data out of the URL if the browser ever submits this form without React.
    <form
      ref={formRef}
      className="form"
      method="post"
      noValidate
      onSubmit={handleSubmit}
      aria-busy={isSubmitting}
    >
      <noscript>
        <p className="status status--info">
          Bu formu kullanabilmek için tarayıcınızda JavaScript'in açık olması gerekir. Lütfen JavaScript'i açıp sayfayı
          yenileyiniz.
        </p>
      </noscript>

      <div
        ref={statusRef}
        className={visibleStatus.kind === 'idle' ? 'status' : `status ${statusTone}`}
        role="status"
        aria-live="polite"
        tabIndex={-1}
      >
        {renderStatus()}
      </div>

      <div className="form__field">
        <label className="form__label" htmlFor={ids('fullName').input}>
          Ad Soyad
        </label>
        <input
          ref={(element) => {
            fieldRefs.current.fullName = element;
          }}
          id={ids('fullName').input}
          className="form__input"
          type="text"
          name="fullName"
          autoComplete="name"
          maxLength={LIMITS.fullName.max}
          required
          aria-required="true"
          aria-invalid={errors.fullName ? true : undefined}
          aria-describedby={describedBy('fullName')}
          value={values.fullName}
          onChange={handleChange('fullName')}
        />
        {errors.fullName && (
          <p id={ids('fullName').error} className="form__error">
            {errors.fullName}
          </p>
        )}
      </div>

      <div className="form__field">
        <label className="form__label" htmlFor={ids('email').input}>
          E-posta
        </label>
        <input
          ref={(element) => {
            fieldRefs.current.email = element;
          }}
          id={ids('email').input}
          className="form__input"
          type="email"
          name="email"
          autoComplete="email"
          inputMode="email"
          maxLength={LIMITS.email.max}
          required
          aria-required="true"
          aria-invalid={errors.email ? true : undefined}
          aria-describedby={describedBy('email')}
          value={values.email}
          onChange={handleChange('email')}
        />
        {errors.email && (
          <p id={ids('email').error} className="form__error">
            {errors.email}
          </p>
        )}
      </div>

      <div className="form__field">
        <label className="form__label" htmlFor={ids('phone').input}>
          Telefon <span className="form__optional">(isteğe bağlı)</span>
        </label>
        <input
          ref={(element) => {
            fieldRefs.current.phone = element;
          }}
          id={ids('phone').input}
          className="form__input"
          type="tel"
          name="phone"
          autoComplete="tel"
          inputMode="tel"
          maxLength={PHONE_INPUT_MAX_LENGTH}
          aria-invalid={errors.phone ? true : undefined}
          aria-describedby={describedBy('phone')}
          value={values.phone}
          onChange={handleChange('phone')}
        />
        {errors.phone && (
          <p id={ids('phone').error} className="form__error">
            {errors.phone}
          </p>
        )}
      </div>

      <div className="form__field">
        <label className="form__label" htmlFor={ids('message').input}>
          Mesaj
        </label>
        <textarea
          ref={(element) => {
            fieldRefs.current.message = element;
          }}
          id={ids('message').input}
          className="form__input"
          name="message"
          rows={7}
          maxLength={LIMITS.message.max}
          required
          aria-required="true"
          aria-invalid={errors.message ? true : undefined}
          aria-describedby={describedBy('message', true)}
          value={values.message}
          onChange={handleChange('message')}
        />
        <p id={ids('message').hint} className="form__hint">
          Lütfen özel nitelikli kişisel veri (sağlık, ceza mahkûmiyeti vb.) paylaşmayınız.
        </p>
        {errors.message && (
          <p id={ids('message').error} className="form__error">
            {errors.message}
          </p>
        )}
      </div>

      <div className="honeypot" aria-hidden="true">
        <label htmlFor={`${idPrefix}-website`}>Web sitesi</label>
        <input id={`${idPrefix}-website`} type="text" name="website" tabIndex={-1} autoComplete="off" defaultValue="" />
      </div>

      <div className="form__field">
        <div className="form__check">
          <input
            ref={(element) => {
              fieldRefs.current.privacyNoticeRead = element;
            }}
            id={ids('privacyNoticeRead').input}
            type="checkbox"
            name="privacyNoticeRead"
            required
            aria-required="true"
            aria-invalid={errors.privacyNoticeRead ? true : undefined}
            aria-describedby={describedBy('privacyNoticeRead')}
            checked={values.privacyNoticeRead}
            onChange={handleNoticeChange}
          />
          <label htmlFor={ids('privacyNoticeRead').input}>
            <a href={PRIVACY_NOTICE_PATH} target="_blank" rel="noopener">
              Aydınlatma Metni<span className="visually-hidden"> (yeni sekmede açılır)</span>
            </a>
            'ni okudum.
          </label>
        </div>
        {errors.privacyNoticeRead && (
          <p id={ids('privacyNoticeRead').error} className="form__error">
            {errors.privacyNoticeRead}
          </p>
        )}
      </div>

      <button type="submit" className="button" disabled={!isHydrated || isSubmitting}>
        {isSubmitting ? 'Gönderiliyor…' : 'Gönder'}
      </button>
    </form>
  );
}
