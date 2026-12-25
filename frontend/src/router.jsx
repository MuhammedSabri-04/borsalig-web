// P-11.1 – Sayfa adresleri: hangi adres hangi sayfayı açar, P-11.3 – giriş, kayıt ve kabuk, P-11.5 – piyasalar,
// P-11.7 – portföy ve emirler
import { createBrowserRouter } from 'react-router';
import RequireAuth, { GuestOnly, SessionGate } from './auth/RequireAuth.jsx';
import AppLayout from './components/AppLayout.jsx';
import Loading from './components/Loading.jsx';
import CrashPage from './pages/CrashPage.jsx';
import HomePage from './pages/HomePage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import MarketsPage from './pages/MarketsPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import OrdersPage from './pages/OrdersPage.jsx';
import PortfolioPage from './pages/PortfolioPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';

// Menülü sayfalar. Yetki isteyen sayfa: <RequireAuth permission="KOD"><Sayfa /></RequireAuth>
const pages = [
  { path: '/', element: <HomePage /> },
  { path: '/piyasalar', element: <MarketsPage /> },
  // Grafik kütüphanesi büyüktür. lazy: sayfanın kodu ilk açılışta değil, bu adrese gidilince indirilir.
  {
    path: '/varliklar/:id',
    lazy: async () => ({ Component: (await import('./pages/InstrumentPage.jsx')).default }),
  },
  { path: '/portfoy', element: <RequireAuth permission="PORTFOLIO_READ"><PortfolioPage /></RequireAuth> },
  { path: '/emirler', element: <RequireAuth permission="PORTFOLIO_READ"><OrdersPage /></RequireAuth> },
  { path: '*', element: <NotFoundPage /> },
];

export const router = createBrowserRouter([
  {
    element: <SessionGate />,
    errorElement: <CrashPage />,
    // Site doğrudan lazy bir sayfanın adresiyle açılırsa, sayfanın kodu inene kadar görünür.
    hydrateFallbackElement: <Loading />,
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
