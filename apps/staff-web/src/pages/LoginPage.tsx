import { useEffect, useRef, useState, type SubmitEvent } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { formatWait } from '../../../public-web/src/lib/contact/validation';
import LoginField from '../components/LoginField';
import { getSession, logIn, type Failure } from '../lib/api/client';
import { NO_ANSWER } from '../lib/messages';
import { safeReturnPath, type LoginState } from '../lib/navigation';
import { usePageTitle } from '../lib/usePageTitle';

const SERVER_ERROR = 'Giriş şu anda yapılamıyor. Lütfen daha sonra tekrar deneyiniz.';

function failureMessage(failure: Failure): string {
  switch (failure.kind) {
    // WHY: an over-long name or password gets 400, and it is as wrong as any other.
    case 'invalid':
    case 'unauthorized':
      return 'Kullanıcı adı veya şifre hatalı.';
    case 'forbidden':
      return 'Güvenlik doğrulaması başarısız oldu. Lütfen sayfayı yenileyip tekrar deneyiniz.';
    case 'rateLimited': {
      const wait =
        failure.retryAfterSeconds === null ? 'bir süre' : `yaklaşık ${formatWait(failure.retryAfterSeconds)}`;
      return `Kısa sürede çok fazla giriş denemesi yapıldı. Lütfen ${wait} sonra tekrar deneyiniz.`;
    }
    case 'notFound':
    case 'serverError':
      return SERVER_ERROR;
    case 'noAnswer':
      return NO_ANSWER;
  }
}

export default function LoginPage() {
  const state = useLocation().state as LoginState | null;
  const navigate = useNavigate();
  const returnPath = safeReturnPath(state?.from);
  const [isChecking, setIsChecking] = useState(true);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);
  const passwordRef = useRef<HTMLInputElement>(null);
  usePageTitle('Giriş');

  // WHY: this also fetches the CSRF cookie, so the form appears only after it and two answers cannot race.
  useEffect(() => {
    let isCurrent = true;
    void getSession().then((result) => {
      if (!isCurrent) return;
      if (result.kind === 'ok') {
        void navigate(returnPath, { replace: true });
        return;
      }
      if (result.kind !== 'unauthorized') setError(failureMessage(result));
      setIsChecking(false);
    });
    return () => {
      isCurrent = false;
    };
  }, [navigate, returnPath]);

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submittingRef.current) return;
    if (username === '' || password === '') {
      setError('Lütfen kullanıcı adınızı ve şifrenizi yazınız.');
      return;
    }

    submittingRef.current = true;
    setIsSubmitting(true);
    setError(null);
    const result = await logIn({ username, password });
    submittingRef.current = false;
    setIsSubmitting(false);

    if (result.kind === 'ok') {
      void navigate(returnPath, { replace: true });
      return;
    }
    setPassword('');
    setError(failureMessage(result));
    passwordRef.current?.focus();
  }

  if (isChecking) {
    return (
      <main className="container login">
        <p role="status">Yükleniyor…</p>
      </main>
    );
  }

  return (
    <main className="container login">
      <h1>Giriş</h1>
      <p className="lead">Büro mesaj kutusu</p>
      {state?.sessionEnded && !error && (
        <p className="status status--info" role="status">
          Oturumunuz sona erdi. Devam etmek için tekrar giriş yapınız.
        </p>
      )}
      {error && (
        <p className="status status--error" role="alert">
          {error}
        </p>
      )}
      {/* WHY: post keeps the password out of the address if the browser ever submits this form without React. */}
      <form method="post" noValidate onSubmit={handleSubmit} aria-busy={isSubmitting}>
        <LoginField label="Kullanıcı adı" name="username" autoComplete="username" value={username} onChange={setUsername} />
        <LoginField
          ref={passwordRef}
          label="Şifre"
          name="password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={setPassword}
        />
        <button type="submit" className="button" disabled={isSubmitting}>
          {isSubmitting ? 'Giriş yapılıyor…' : 'Giriş yap'}
        </button>
      </form>
      <p className="login__help">Şifrenizi unuttuysanız sistemi kuran kişiye başvurunuz.</p>
    </main>
  );
}
