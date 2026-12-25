// P-11.2 – Sayfa kapıları: oturum hazır mı, girişli mi, yetkisi var mı
// Hepsi sadece görünüş içindir. Asıl kontrolü her istekte backend yapar.
import { useEffect } from 'react';
import { Navigate, Outlet } from 'react-router';
import ErrorView from '../components/ErrorView.jsx';
import Loading from '../components/Loading.jsx';
import { useToast } from '../components/Toast.jsx';
import { usePageFocus } from '../lib/usePageFocus.js';
import { useAuth } from './AuthContext.jsx';

// Bütün sayfaların üstünde durur: kullanıcı okunana kadar hiçbir sayfa çizilmez.
export function SessionGate() {
  const { status, error, loadUser } = useAuth();
  usePageFocus();

  if (status === 'loading') return <Loading />;
  if (status === 'error') return <ErrorView error={error} onRetry={loadUser} />;
  return <Outlet />;
}

// Giriş ve kayıt: girişli kullanıcının burada işi yok.
export function GuestOnly({ children }) {
  const { status } = useAuth();

  return status === 'authenticated' ? <Navigate to="/" replace /> : children;
}

// permission verilmezse giriş yapmış olmak yeter.
export default function RequireAuth({ permission, children }) {
  const { status, can } = useAuth();

  if (status !== 'authenticated') return <Navigate to="/giris" replace />;
  if (permission && !can(permission)) return <NoPermission />;
  return children;
}

function NoPermission() {
  const showToast = useToast();

  useEffect(() => {
    showToast('Bu sayfaya erişim yetkin yok');
  }, [showToast]);

  return <Navigate to="/" replace />;
}
