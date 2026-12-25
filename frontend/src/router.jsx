// P-11.1 – Sayfa adresleri: hangi adres hangi sayfayı açar, P-11.3 – giriş, kayıt ve kabuk, P-11.5 – piyasalar,
// P-11.7 – portföy ve emirler, P-11.8 – ligler, P-11.9 – duyurular ve profil, P-11.10 – yönetim,
// P-11.11 – piyasa yönetimi ve raporlar, P-11.12 – takip, alarm ve bildirimler
import { createBrowserRouter } from 'react-router';
import RequireAuth, { GuestOnly, SessionGate } from './auth/RequireAuth.jsx';
import AppLayout from './components/AppLayout.jsx';
import Loading from './components/Loading.jsx';
import { MARKET_ADMIN_PERMISSIONS } from './lib/marketAdminTabs.js';
import { UnreadProvider } from './lib/UnreadContext.jsx';
import AlertsPage from './pages/AlertsPage.jsx';
import AnnouncementFormPage from './pages/AnnouncementFormPage.jsx';
import AnnouncementsPage from './pages/AnnouncementsPage.jsx';
import CrashPage from './pages/CrashPage.jsx';
import HomePage from './pages/HomePage.jsx';
import InstrumentFormPage from './pages/InstrumentFormPage.jsx';
import LeagueFormPage from './pages/LeagueFormPage.jsx';
import LeaguePage from './pages/LeaguePage.jsx';
import LeaguesPage from './pages/LeaguesPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import MarketAdminPage from './pages/MarketAdminPage.jsx';
import MarketFormPage from './pages/MarketFormPage.jsx';
import MarketsPage from './pages/MarketsPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import NotificationsPage from './pages/NotificationsPage.jsx';
import OrdersPage from './pages/OrdersPage.jsx';
import PortfolioPage from './pages/PortfolioPage.jsx';
import ProfilePage from './pages/ProfilePage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import RolesPage from './pages/RolesPage.jsx';
import UserFormPage from './pages/UserFormPage.jsx';
import UserPage from './pages/UserPage.jsx';
import UsersPage from './pages/UsersPage.jsx';
import WatchlistPage from './pages/WatchlistPage.jsx';

// Piyasa yönetiminin sayfaları. Kod birden çoksa biri yeter.
const MARKET_ADMIN = '/yonetim/piyasa';
const marketAdminPages = [
  [MARKET_ADMIN, MARKET_ADMIN_PERMISSIONS, <MarketAdminPage />],
  [`${MARKET_ADMIN}/varliklar/yeni`, 'INSTRUMENT_CREATE', <InstrumentFormPage />],
  [`${MARKET_ADMIN}/varliklar/:id`, ['INSTRUMENT_UPDATE', 'INSTRUMENT_DELETE'], <InstrumentFormPage />],
  [`${MARKET_ADMIN}/piyasalar/yeni`, 'MARKET_MANAGE', <MarketFormPage />],
  [`${MARKET_ADMIN}/piyasalar/:id`, 'MARKET_MANAGE', <MarketFormPage />],
  [`${MARKET_ADMIN}/duyurular/yeni`, 'ANNOUNCEMENT_CREATE', <AnnouncementFormPage />],
  [`${MARKET_ADMIN}/duyurular/:id`, 'ANNOUNCEMENT_UPDATE', <AnnouncementFormPage />],
].map(([path, permission, page]) => ({ path, element: <RequireAuth permission={permission}>{page}</RequireAuth> }));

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
  { path: '/ligler', element: <RequireAuth permission="LEAGUE_READ"><LeaguesPage /></RequireAuth> },
  { path: '/ligler/yeni', element: <RequireAuth permission="LEAGUE_CREATE"><LeagueFormPage /></RequireAuth> },
  { path: '/ligler/:id', element: <RequireAuth permission="LEAGUE_READ"><LeaguePage /></RequireAuth> },
  { path: '/ligler/:id/duzenle', element: <RequireAuth permission="LEAGUE_CREATE"><LeagueFormPage /></RequireAuth> },
  { path: '/takip', element: <RequireAuth permission="WATCHLIST_MANAGE"><WatchlistPage /></RequireAuth> },
  { path: '/alarmlar', element: <RequireAuth permission="ALERT_MANAGE"><AlertsPage /></RequireAuth> },
  { path: '/bildirimler', element: <NotificationsPage /> },
  { path: '/duyurular', element: <AnnouncementsPage /> },
  { path: '/profil', element: <ProfilePage /> },
  { path: '/yonetim/kullanicilar', element: <RequireAuth permission="USER_READ"><UsersPage /></RequireAuth> },
  { path: '/yonetim/kullanicilar/yeni', element: <RequireAuth permission="USER_CREATE"><UserFormPage /></RequireAuth> },
  { path: '/yonetim/kullanicilar/:id', element: <RequireAuth permission="USER_READ"><UserPage /></RequireAuth> },
  { path: '/yonetim/roller', element: <RequireAuth permission="ROLE_MANAGE"><RolesPage /></RequireAuth> },
  ...marketAdminPages,
  // Grafikli olduğu için varlık detayı gibi sonradan indirilir.
  {
    path: '/yonetim/raporlar',
    lazy: async () => {
      const { default: ReportsPage } = await import('./pages/ReportsPage.jsx');
      return { element: <RequireAuth permission="REPORT_READ"><ReportsPage /></RequireAuth> };
    },
  },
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
        element: <RequireAuth><UnreadProvider><AppLayout /></UnreadProvider></RequireAuth>,
        // İkinci errorElement: bir sayfa çökerse menü yerinde kalır, kullanıcı başka sayfaya geçebilir.
        children: [{ errorElement: <CrashPage />, children: pages }],
      },
    ],
  },
]);
