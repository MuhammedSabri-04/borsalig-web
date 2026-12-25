// P-11.3 – Girişten sonraki sayfaların kabuğu: solda menü, sağda açık olan sayfa, P-11.9 – Profil bağlantısı,
// P-11.10 – menü öğeleri lib/menu.js'te, P-11.12 – okunmamış bildirim rozeti ve dar ekranda zil
import { useEffect, useState } from 'react';
import { Link, Outlet, ScrollRestoration, useLocation, useNavigation } from 'react-router';
import { useAuth } from '../auth/AuthContext.jsx';
import { label } from '../lib/labels.js';
import { useMenu } from '../lib/menu.js';
import Icon from './Icon.jsx';
import Logo from './Logo.jsx';
import UnreadBadge from './UnreadBadge.jsx';
import './AppLayout.css';

// Adres öğenin sayfası ya da onun alt sayfası mı
function isCurrent({ to, detail }, pathname) {
  if (pathname === to) return true;
  // Bütün adresler "/" ile başlar, ana sayfa sadece tam eşleşince açıktır.
  return [to, detail].some((path) => path && path !== '/' && `${pathname}/`.startsWith(`${path}/`));
}

export default function AppLayout() {
  const { user, logout } = useAuth();
  const groups = useMenu();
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

  return (
    <div className="layout">
      <a className="skip-link" href="#content" data-testid="skip-link" onClick={skipToContent}>
        İçeriğe geç
      </a>
      <header className="sidebar">
        <div className="sidebar-top">
          <Logo />
          {/* Sadece dar ekranda: menü kapalıyken de yeni bildirim olduğu görünür */}
          <Link
            className="sidebar-bell"
            to="/bildirimler"
            aria-current={pathname === '/bildirimler' ? 'page' : undefined}
            data-testid="nav-bell"
          >
            <Icon name="bell" />
            <span className="visually-hidden">Bildirimler</span>
            <UnreadBadge testid="bell-badge" />
          </Link>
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
              <div key={group.name}>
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
                        {item.name === 'notifications' && <UnreadBadge testid="notification-badge" />}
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
