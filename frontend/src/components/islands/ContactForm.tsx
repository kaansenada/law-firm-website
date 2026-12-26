import { useEffect, useId, useLayoutEffect, useRef, useState, type SubmitEvent } from 'react';
import { createContactRequest, type ContactResult, type FieldError } from '../../lib/api/client';
import {
  CONTACT_FIELDS,
  LIMITS,
  PHONE_INPUT_MAX_LENGTH,
  SERVER_FALLBACK_MESSAGES,
  isContactField,
  normalizedPhone,
  validateContactForm,
  type ContactField,
  type ContactFormValues,
  type FieldErrors,
} from '../../lib/contact/validation';
import { PRIVACY_NOTICE_PATH, PRIVACY_NOTICE_VERSION } from '../../lib/kvkk/notice';
import ContactFormStatus, { type Status } from './ContactFormStatus';
import FormField, { FieldErrorText } from './FormField';

type FocusTarget = 'firstInvalid' | 'status';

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
    case 'timedOut':
      return { kind: 'timedOut' };
    case 'networkError':
      return { kind: 'networkError' };
    case 'serverError':
      return { kind: 'failed' };
  }
}

interface ContactFormProps {
  phone: string | null;
}

export default function ContactForm({ phone }: ContactFormProps) {
  const idPrefix = useId();
  const [values, setValues] = useState<ContactFormValues>(EMPTY_VALUES);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [status, setStatus] = useState<Status>({ kind: 'idle' });
  const [isHydrated, setIsHydrated] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);
  const submittingRef = useRef(false);
  const statusRef = useRef<HTMLDivElement>(null);
  const pendingFocus = useRef<FocusTarget | null>(null);

  const isSubmitting = status.kind === 'submitting';
  const fieldId = (field: ContactField) => `${idPrefix}-${field}`;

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
    const control = first && formRef.current?.elements.namedItem(first);
    if (control instanceof HTMLElement) control.focus();
  }, [errors, status]);

  function requestFocus(target: FocusTarget) {
    pendingFocus.current = target;
  }

  function updateField<Field extends ContactField>(field: Field, value: ContactFormValues[Field]) {
    setValues((previous) => ({ ...previous, [field]: value }));
    if (errors[field]) setErrors((previous) => ({ ...previous, [field]: undefined }));
  }

  function textField(name: Exclude<ContactField, 'privacyNoticeRead'>) {
    return {
      name,
      id: fieldId(name),
      value: values[name],
      error: errors[name],
      onValueChange: (value: string) => updateField(name, value),
    };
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
  const noticeId = fieldId('privacyNoticeRead');
  const noticeErrorId = `${noticeId}-error`;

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

      <ContactFormStatus ref={statusRef} status={status} errorCount={errorCount} phone={phone} />

      <FormField
        {...textField('fullName')}
        label="Ad Soyad"
        autoComplete="name"
        maxLength={LIMITS.fullName.max}
        required
      />
      <FormField
        {...textField('email')}
        label="E-posta"
        type="email"
        autoComplete="email"
        inputMode="email"
        maxLength={LIMITS.email.max}
        required
      />
      <FormField
        {...textField('phone')}
        label={
          <>
            Telefon <span className="form__optional">(isteğe bağlı)</span>
          </>
        }
        type="tel"
        autoComplete="tel"
        inputMode="tel"
        maxLength={PHONE_INPUT_MAX_LENGTH}
      />
      <FormField
        {...textField('message')}
        label="Mesaj"
        hint="Lütfen olayın ayrıntılarını yazmayınız; “görüşme talebi” gibi genel bir konu yeterlidir. Sağlık bilgisi veya ceza mahkûmiyeti gibi hassas kişisel bilgileri paylaşmayınız."
        textareaRows={7}
        maxLength={LIMITS.message.max}
        required
      />

      <div className="honeypot" aria-hidden="true">
        <label htmlFor={`${idPrefix}-website`}>Web sitesi</label>
        <input id={`${idPrefix}-website`} type="text" name="website" tabIndex={-1} autoComplete="off" defaultValue="" />
      </div>

      <div className="form__field">
        <div className="form__check">
          <input
            id={noticeId}
            type="checkbox"
            name="privacyNoticeRead"
            required
            aria-required="true"
            aria-invalid={errors.privacyNoticeRead ? true : undefined}
            aria-describedby={errors.privacyNoticeRead ? noticeErrorId : undefined}
            checked={values.privacyNoticeRead}
            onChange={(event) => updateField('privacyNoticeRead', event.target.checked)}
          />
          <label htmlFor={noticeId}>
            <a href={PRIVACY_NOTICE_PATH} target="_blank" rel="noopener">
              Aydınlatma Metni<span className="visually-hidden"> (yeni sekmede açılır)</span>
            </a>
            'ni okudum.
          </label>
        </div>
        <FieldErrorText id={noticeErrorId} message={errors.privacyNoticeRead} />
      </div>

      <button type="submit" className="button" disabled={!isHydrated || isSubmitting}>
        {isSubmitting ? 'Gönderiliyor…' : 'Gönder'}
      </button>
    </form>
  );
}
