// P-11.1 – Sayfa adresleri: hangi adres hangi sayfayı açar, P-11.3 – giriş, kayıt ve kabuk
import { createBrowserRouter } from 'react-router';
import RequireAuth, { GuestOnly, SessionGate } from './auth/RequireAuth.jsx';
import AppLayout from './components/AppLayout.jsx';
import CrashPage from './pages/CrashPage.jsx';
import HomePage from './pages/HomePage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';

// Menülü sayfalar. Yetki isteyen sayfa: <RequireAuth permission="KOD"><Sayfa /></RequireAuth>
const pages = [
  { path: '/', element: <HomePage /> },
  { path: '*', element: <NotFoundPage /> },
];

export const router = createBrowserRouter([
  {
    element: <SessionGate />,
    errorElement: <CrashPage />,
    children: [
      { path: '/giris', element: <GuestOnly><LoginPage /></GuestOnly> },
      { path: '/kayit', element: <GuestOnly><RegisterPage /></GuestOnly> },
      {
        element: <RequireAuth><AppLayout /></RequireAuth>,
        // İkinci errorElement: bir sayfa çökerse menü yerinde kalır, kullanıcı başka sayfaya geçebilir.
        children: [{ errorElement: <CrashPage />, children: pages }],
      },
    ],
  },
]);
