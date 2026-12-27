import type { RefObject } from 'react';
import { formatWait } from '../../lib/contact/validation';
import { telHref } from '../../lib/phone';

export type Status =
  | { kind: 'idle' }
  | { kind: 'submitting' }
  | { kind: 'success' }
  | { kind: 'invalid' }
  | { kind: 'outdatedNotice' }
  | { kind: 'rateLimited'; retryAfterSeconds: number | null }
  | { kind: 'timedOut' }
  | { kind: 'networkError' }
  | { kind: 'failed' };

const STATUS_CLASS: Record<Status['kind'], string> = {
  idle: 'status',
  submitting: 'status status--info',
  success: 'status status--success',
  invalid: 'status status--error',
  outdatedNotice: 'status status--info',
  rateLimited: 'status status--info',
  timedOut: 'status status--info',
  networkError: 'status status--info',
  failed: 'status status--error',
};

function PhoneLink({ phone }: { phone: string }) {
  return (
    <a className="phone-link" href={telHref(phone)}>
      {phone}
    </a>
  );
}

function PhoneAlternative({ phone }: { phone: string | null }) {
  if (phone === null) return null;
  return (
    <p>
      Dilerseniz büroya <PhoneLink phone={phone} /> numaralı telefondan da ulaşabilirsiniz.
    </p>
  );
}

interface StatusMessageProps {
  status: Status;
  errorCount: number;
  phone: string | null;
}

function StatusMessage({ status, errorCount, phone }: StatusMessageProps) {
  switch (status.kind) {
    case 'idle':
      return null;
    case 'submitting':
      return <p>Mesajınız gönderiliyor. Bu işlem birkaç saniye sürebilir, lütfen sayfadan ayrılmayınız.</p>;
    case 'success':
      return <p>Mesajınız alınmıştır. Teşekkür ederiz. Talebiniz incelendikten sonra size dönüş yapılır.</p>;
    case 'invalid':
      return (
        <p>Form gönderilemedi. Lütfen işaretlenen {errorCount > 1 ? `${errorCount} alanı` : 'alanı'} kontrol ediniz.</p>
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
          {status.retryAfterSeconds !== null
            ? `Lütfen yaklaşık ${formatWait(status.retryAfterSeconds)} sonra tekrar deneyiniz.`
            : 'Lütfen bir süre sonra tekrar deneyiniz.'}
        </p>
      );
    case 'timedOut':
      return (
        <>
          <p>
            Gönderimin sonucu doğrulanamadı. Mesajınız bize ulaşmış olabilir, hemen yeniden göndermeniz gerekmez.
            {phone === null && ' Size dönüş yapılmazsa mesajınızı yeniden gönderebilirsiniz.'} Yazdığınız bilgiler bu
            sayfada korunmaktadır.
          </p>
          {phone !== null && (
            <p>
              Mesajınızın ulaşıp ulaşmadığını <PhoneLink phone={phone} /> numaralı telefondan sorabilirsiniz.
            </p>
          )}
        </>
      );
    case 'networkError':
      return (
        <>
          <p>
            Bağlantı kesildi ve gönderimin sonucu doğrulanamadı. Mesajınız bize ulaşmamış olabilir. Lütfen internet
            bağlantınızı kontrol edip mesajınızı yeniden gönderiniz. Yazdığınız bilgiler bu sayfada korunmaktadır.
          </p>
          <PhoneAlternative phone={phone} />
        </>
      );
    case 'failed':
      return (
        <>
          <p>
            Mesajınız şu anda gönderilemedi. Lütfen bir süre sonra tekrar deneyiniz. Yazdığınız bilgiler bu sayfada
            korunmaktadır.
          </p>
          <PhoneAlternative phone={phone} />
        </>
      );
  }
}

interface ContactFormStatusProps {
  status: Status;
  errorCount: number;
  phone: string | null;
  ref: RefObject<HTMLDivElement | null>;
}

export default function ContactFormStatus({ status, errorCount, phone, ref }: ContactFormStatusProps) {
  const visibleStatus: Status = status.kind === 'invalid' && errorCount === 0 ? { kind: 'idle' } : status;
  return (
    <div ref={ref} className={STATUS_CLASS[visibleStatus.kind]} role="status" aria-live="polite" tabIndex={-1}>
      <StatusMessage status={visibleStatus} errorCount={errorCount} phone={phone} />
    </div>
  );
}
