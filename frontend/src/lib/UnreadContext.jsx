// P-11.12 – Okunmamış bildirim sayısı (FR-NTF-04). Menü, üst çubuktaki zil ve Bildirimler sayfası aynı sayıyı okur.
import { createContext, useContext } from 'react';
import { getUnreadCount } from '../api/notifications.js';
import { useApi } from './useApi.js';

const UnreadContext = createContext(null);

// { count, reload }
export function useUnread() {
  return useContext(UnreadContext);
}

export function UnreadProvider({ children }) {
  const { data, reload } = useApi(getUnreadCount, [], { interval: 30_000 });

  return <UnreadContext value={{ count: data?.count ?? 0, reload }}>{children}</UnreadContext>;
}
