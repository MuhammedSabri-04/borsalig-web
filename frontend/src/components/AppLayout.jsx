// P-11.3 – Girişten sonraki sayfaların kabuğu: solda menü, sağda açık olan sayfa
import { useEffect, useState } from 'react';
import { NavLink, Outlet, ScrollRestoration, useLocation } from 'react-router';
import { useAuth } from '../auth/AuthContext.jsx';
import { label } from '../lib/labels.js';
import Icon from './Icon.jsx';
import Logo from './Logo.jsx';
import './AppLayout.css';

// permission: öğeyi görmek için gereken yetki kodu. Yazılmamışsa giriş yapan herkes görür.
// Sadece sayfası hazır olan öğe eklenir, boş sayfaya giden bağlantı olmaz.
const MENU = [{ items: [{ name: 'home', to: '/', text: 'Ana sayfa', icon: 'home' }] }];

export default function AppLayout() {
  const { user, can, logout } = useAuth();
  const { pathname } = useLocation();
  const [menuOpen, setMenuOpen] = useState(false); // sadece dar ekranda, menü düğmesiyle

  // Dar ekranda bir sayfaya gidilince menü kapanır.
  useEffect(() => {
    setMenuOpen(false);
  }, [pathname]);

  // Yetkisi olmayan öğe görünmez, öğesi kalmayan grubun başlığı da görünmez.
  const groups = MENU.map((group) => ({
    ...group,
    items: group.items.filter((item) => !item.permission || can(item.permission)),
  })).filter((group) => group.items.length > 0);

  return (
    <div className="layout">
      <a className="skip-link" href="#content" data-testid="skip-link">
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
                      <NavLink to={item.to} end={item.to === '/'} data-testid={`nav-${item.name}`}>
                        <Icon name={item.icon} />
                        {item.text}
                      </NavLink>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </nav>

          <div className="sidebar-user">
            <strong data-testid="current-user">{user.displayName}</strong>
            <span>{label('role', user.role)}</span>
            <button type="button" data-testid="logout" onClick={logout}>
              Çıkış yap
            </button>
          </div>
        </div>
      </header>

      <main id="content" className="content" tabIndex={-1}>
        <Outlet />
      </main>
      <ScrollRestoration />
    </div>
  );
}
