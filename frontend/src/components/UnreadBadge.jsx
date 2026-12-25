// P-11.12 – Okunmamış bildirim sayısı. Hepsi okunduysa görünmez.
import { useUnread } from '../lib/UnreadContext.jsx';
import './UnreadBadge.css';

export default function UnreadBadge({ testid }) {
  const { count } = useUnread();
  if (count === 0) return null;

  // Ekran okuyucu sayıyı ne olduğuyla birlikte okur: "Bildirimler, 3 okunmamış"
  return (
    <>
      <span className="unread-badge" aria-hidden="true" data-testid={testid}>
        {count > 99 ? '99+' : count}
      </span>
      <span className="visually-hidden">, {count} okunmamış</span>
    </>
  );
}
