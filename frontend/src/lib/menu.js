// P-11.10 – Menü öğeleri ve hangi yetkiyle göründükleri. Soldaki menü ve ana sayfadaki "Yönetim" bölümü kullanır.
// P-11.11 – piyasa yönetimi ve raporlar, P-11.12 – takip, alarm ve bildirimler
import { useAuth } from '../auth/AuthContext.jsx';
import { MARKET_ADMIN_PERMISSIONS } from './marketAdminTabs.js';

// permission: öğeyi görmek için gereken yetki kodu, listeyse biri yeter. Yazılmamışsa giriş yapan herkes görür.
// detail: öğenin alt sayfaları. Varlık detayındayken de menüde Piyasalar açık görünür.
// Sadece sayfası hazır olan öğe eklenir, boş sayfaya giden bağlantı olmaz.
const MENU = [
  {
    name: 'main',
    items: [
      { name: 'home', to: '/', detail: '/duyurular', text: 'Ana sayfa', icon: 'home' },
      { name: 'markets', to: '/piyasalar', detail: '/varliklar', text: 'Piyasalar', icon: 'markets' },
      { name: 'portfolio', to: '/portfoy', text: 'Portföy', icon: 'portfolio', permission: 'PORTFOLIO_READ' },
      { name: 'orders', to: '/emirler', text: 'Emirlerim', icon: 'orders', permission: 'PORTFOLIO_READ' },
      { name: 'leagues', to: '/ligler', text: 'Ligler', icon: 'leagues', permission: 'LEAGUE_READ' },
      { name: 'watchlist', to: '/takip', text: 'Takip ettiklerim', icon: 'eye', permission: 'WATCHLIST_MANAGE' },
      { name: 'alerts', to: '/alarmlar', text: 'Fiyat alarmları', icon: 'alarm', permission: 'ALERT_MANAGE' },
      { name: 'notifications', to: '/bildirimler', text: 'Bildirimler', icon: 'bell' },
    ],
  },
  {
    name: 'admin',
    title: 'Yönetim',
    items: [
      { name: 'users', to: '/yonetim/kullanicilar', text: 'Kullanıcılar', icon: 'users', permission: 'USER_READ' },
      { name: 'roles', to: '/yonetim/roller', text: 'Roller ve yetkiler', icon: 'roles', permission: 'ROLE_MANAGE' },
      {
        name: 'market-admin',
        to: '/yonetim/piyasa',
        text: 'Piyasa yönetimi',
        icon: 'marketAdmin',
        permission: MARKET_ADMIN_PERMISSIONS,
      },
      { name: 'reports', to: '/yonetim/raporlar', text: 'Raporlar', icon: 'reports', permission: 'REPORT_READ' },
    ],
  },
];

// Yetkisi olmayan öğe görünmez, öğesi kalmayan grup da görünmez.
export function useMenu() {
  const { can } = useAuth();

  return MENU.map((group) => ({
    ...group,
    items: group.items.filter((item) => !item.permission || can(item.permission)),
  })).filter((group) => group.items.length > 0);
}
