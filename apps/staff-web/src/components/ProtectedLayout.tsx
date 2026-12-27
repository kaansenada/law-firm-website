import { useCallback, useEffect, useRef, useState } from 'react';
import { Navigate, Outlet, useLocation, useNavigate } from 'react-router';
import { getSession, logOut, onSessionEnded } from '../lib/api/client';
import LoadFailure from './LoadFailure';
import { LOGIN_PATH, type LoginState } from '../lib/navigation';
import { usePageTitle } from '../lib/usePageTitle';

type Access = 'checking' | 'granted' | 'denied' | 'unknown';

export default function ProtectedLayout() {
  const [access, setAccess] = useState<Access>('checking');
  const [isLeaving, setIsLeaving] = useState(false);
  const [logoutFailed, setLogoutFailed] = useState(false);
  const leavingRef = useRef(false);
  const location = useLocation();
  const navigate = useNavigate();
  const from = `${location.pathname}${location.search}`;
  usePageTitle('Mesajlar');

  const leaveAsEnded = useCallback(() => {
    const state: LoginState = { from, sessionEnded: true };
    void navigate(LOGIN_PATH, { replace: true, state });
  }, [from, navigate]);

  const checkSession = useCallback(async () => {
    setAccess('checking');
    const result = await getSession();
    setAccess(result.kind === 'ok' ? 'granted' : result.kind === 'unauthorized' ? 'denied' : 'unknown');
  }, []);

  useEffect(() => {
    void checkSession();
  }, [checkSession]);

  // WHY: during a logout another call can get 401 first, and that is not an expired session.
  useEffect(
    () =>
      onSessionEnded(() => {
        if (!leavingRef.current) leaveAsEnded();
      }),
    [leaveAsEnded],
  );

  async function handleLogOut() {
    if (leavingRef.current) return;
    leavingRef.current = true;
    setIsLeaving(true);
    setLogoutFailed(false);
    const result = await logOut();
    leavingRef.current = false;
    setIsLeaving(false);
    if (result.kind === 'ok') void navigate(LOGIN_PATH, { replace: true });
    else if (result.kind === 'unauthorized') leaveAsEnded();
    else setLogoutFailed(true);
  }

  if (access === 'denied') {
    const state: LoginState = { from };
    return <Navigate to={LOGIN_PATH} replace state={state} />;
  }

  if (access !== 'granted') {
    return (
      <main className="container">
        {access === 'checking' ? (
          <p role="status">Yükleniyor…</p>
        ) : (
          <LoadFailure
            message="Sunucudan yanıt alınamadı. Lütfen daha sonra tekrar deneyiniz."
            onRetry={() => void checkSession()}
          />
        )}
      </main>
    );
  }

  return (
    <>
      <header className="app-header">
        <div className="container app-header__row">
          <h1>Mesajlar</h1>
          <button type="button" className="button" onClick={() => void handleLogOut()} disabled={isLeaving}>
            {isLeaving ? 'Çıkılıyor…' : 'Çıkış'}
          </button>
        </div>
      </header>
      <main className="container">
        {logoutFailed && (
          <p className="status status--error" role="alert">
            Çıkış yapılamadı, oturumunuz hâlâ açık olabilir. Lütfen tekrar deneyiniz.
          </p>
        )}
        <Outlet />
      </main>
    </>
  );
}
