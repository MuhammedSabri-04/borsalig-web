// P-11.3 – Girişten sonraki sayfaların kabuğu: solda menü, sağda açık olan sayfa, P-11.9 – Profil bağlantısı
import { useEffect, useState } from 'react';
import { Link, Outlet, ScrollRestoration, useLocation, useNavigation } from 'react-router';
import { useAuth } from '../auth/AuthContext.jsx';
import { label } from '../lib/labels.js';
import Icon from './Icon.jsx';
import Logo from './Logo.jsx';
import './AppLayout.css';

// permission: öğeyi görmek için gereken yetki kodu. Yazılmamışsa giriş yapan herkes görür.
// detail: öğenin alt sayfaları. Varlık detayındayken de menüde Piyasalar açık görünür.
// Sadece sayfası hazır olan öğe eklenir, boş sayfaya giden bağlantı olmaz.
const MENU = [
  {
    items: [
      { name: 'home', to: '/', detail: '/duyurular', text: 'Ana sayfa', icon: 'home' },
      { name: 'markets', to: '/piyasalar', detail: '/varliklar', text: 'Piyasalar', icon: 'markets' },
      { name: 'portfolio', to: '/portfoy', text: 'Portföy', icon: 'portfolio', permission: 'PORTFOLIO_READ' },
      { name: 'orders', to: '/emirler', text: 'Emirlerim', icon: 'orders', permission: 'PORTFOLIO_READ' },
      { name: 'leagues', to: '/ligler', text: 'Ligler', icon: 'leagues', permission: 'LEAGUE_READ' },
    ],
  },
];

// Adres öğenin sayfası ya da onun alt sayfası mı
function isCurrent({ to, detail }, pathname) {
  if (pathname === to) return true;
  // Bütün adresler "/" ile başlar, ana sayfa sadece tam eşleşince açıktır.
  return [to, detail].some((path) => path && path !== '/' && `${pathname}/`.startsWith(`${path}/`));
}

export default function AppLayout() {
  const { user, can, logout } = useAuth();
  const { pathname, key } = useLocation();
  const { state: navigationState } = useNavigation();
  const [menuOpen, setMenuOpen] = useState(false); // sadece dar ekranda, menü düğmesiyle

  // Dar ekranda bir sayfaya gidilince menü kapanır. key her tıklamada değişir, adres değişmese de: menüden
  // açık olan sayfaya basılınca da menü kapanır.
  useEffect(() => {
    setMenuOpen(false);
  }, [key]);

  // Adres #content olmaz: geçmişe fazladan bir kayıt eklenir, varlık detayı da listeye dönüşte süzgeçleri kaybederdi.
  function skipToContent(event) {
    event.preventDefault();
    document.getElementById('content').focus();
  }

  // Yetkisi olmayan öğe görünmez, öğesi kalmayan grubun başlığı da görünmez.
  const groups = MENU.map((group) => ({
    ...group,
    items: group.items.filter((item) => !item.permission || can(item.permission)),
  })).filter((group) => group.items.length > 0);

  return (
    <div className="layout">
      <a className="skip-link" href="#content" data-testid="skip-link" onClick={skipToContent}>
        İçeriğe geç
      </a>
      <header className="sidebar">
        <div className="sidebar-top">
          <Logo />
          <button
            type="button"
            className="sidebar-toggle"
            aria-label="Menü"
            aria-expanded={menuOpen}
            aria-controls="menu"
            data-testid="nav-toggle"
            onClick={() => setMenuOpen(!menuOpen)}
          >
            <Icon name="menu" />
          </button>
        </div>

        <div id="menu" className={menuOpen ? 'sidebar-menu sidebar-menu-open' : 'sidebar-menu'}>
          <nav aria-label="Ana menü">
            {groups.map((group) => (
              <div key={group.title ?? 'main'}>
                {group.title && <p className="sidebar-title">{group.title}</p>}
                <ul aria-label={group.title}>
                  {group.items.map((item) => (
                    <li key={item.name}>
                      <Link
                        to={item.to}
                        aria-current={isCurrent(item, pathname) ? 'page' : undefined}
                        data-testid={`nav-${item.name}`}
                      >
                        <Icon name={item.icon} />
                        {item.text}
                      </Link>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </nav>

          <div className="sidebar-user">
            <strong data-testid="current-user">{user.displayName}</strong>
            <span>{label('role', user.role)}</span>
            <Link
              to="/profil"
              aria-current={pathname === '/profil' ? 'page' : undefined}
              data-testid="nav-profile"
            >
              <Icon name="profile" />
              Profil
            </Link>
            <button type="button" data-testid="logout" onClick={logout}>
              Çıkış yap
            </button>
          </div>
        </div>
      </header>

      {/* aria-busy: gidilen sayfanın kodu iniyor (lazy), o sırada açık olan sayfa soluklaşır */}
      <main id="content" className="content" tabIndex={-1} aria-busy={navigationState === 'loading'}>
        <Outlet />
      </main>
      <ScrollRestoration />
    </div>
  );
}
