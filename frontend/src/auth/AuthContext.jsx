// P-11.2 – Oturum: kim girişli, hangi yetkileri var. Sayfalar useAuth() ile buradan okur.
import { createContext, useContext, useEffect, useState } from 'react';
import * as authApi from '../api/auth.js';
import { connectAuth, getToken, setToken, TOKEN_KEY } from '../api/client.js';
import * as usersApi from '../api/users.js';

const AuthContext = createContext(null);

export function useAuth() {
  return useContext(AuthContext);
}

// Oturumun dört hâli
const loading = () => ({ status: 'loading' }); // token var, kullanıcı okunuyor
const authenticated = (user) => ({ status: 'authenticated', user });
const anonymous = (notice) => ({ status: 'anonymous', notice }); // notice giriş sayfasında görünür
const failed = (error) => ({ status: 'error', error }); // token var ama sunucuya ulaşılamadı

// Oturumu değiştiren işlemler. Bir kez kurulur: sadece setSession'ı kullanırlar, o da hiç değişmez.
function createActions(setSession) {
  // keepScreen: ekrandaki sayfa kapanmadan arkada okunur, hata olursa eldeki bilgi kalır.
  async function loadUser({ keepScreen = false } = {}) {
    const token = getToken();
    if (!token) {
      setSession(anonymous());
      return;
    }
    if (!keepScreen) setSession(loading());

    let next;
    try {
      next = authenticated(await usersApi.getMe());
    } catch (error) {
      if (keepScreen) return;
      next = failed(error);
    }
    // Cevap gelene kadar oturum bitmiş ya da hesap değişmiş olabilir, o zaman bu cevap geçersizdir.
    if (token === getToken()) setSession(next);
  }

  function startSession({ token, user }) {
    setToken(token);
    setSession(authenticated(user));
  }

  return {
    loadUser,
    refreshUser: () => loadUser({ keepScreen: true }),
    login: async (email, password) => startSession(await authApi.login(email, password)),
    register: async (displayName, email, password) =>
      startSession(await authApi.register(displayName, email, password)),
    logout: () => {
      // Sunucuda silinecek oturum yok (JWT), asıl çıkış token'ı silmektir. Bu yüzden cevap beklenmez.
      authApi.logout().catch(() => {});
      setToken(null);
      setSession(anonymous());
    },
  };
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => (getToken() ? loading() : anonymous()));
  const [actions] = useState(() => createActions(setSession));

  useEffect(() => {
    connectAuth({
      onSessionEnd: (notice) => setSession(anonymous(notice)),
      onForbidden: actions.refreshUser,
    });
    if (getToken()) actions.loadUser();

    // localStorage sekmeler arasında ortaktır: başka sekmedeki giriş ve çıkış bu sekmeye de yansır.
    function onStorage(event) {
      if (event.key === TOKEN_KEY || event.key === null) actions.loadUser();
    }
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, [actions]);

  const can = (permission) => session.user?.permissions.includes(permission) ?? false;

  return <AuthContext value={{ ...session, ...actions, can }}>{children}</AuthContext>;
}
