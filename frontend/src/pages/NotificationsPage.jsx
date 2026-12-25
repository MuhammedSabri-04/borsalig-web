// P-11.12 – Bildirimler: güne göre liste, okundu yapma ve ilgili sayfaya geçiş (FR-NTF-01…06)
import { useRef } from 'react';
import { Link } from 'react-router';
import { getNotifications, markAllNotificationsRead, markNotificationRead } from '../api/notifications.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import EmptyState from '../components/EmptyState.jsx';
import Icon from '../components/Icon.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { formatDate, formatQuantity, formatTime } from '../lib/format.js';
import { useUnread } from '../lib/UnreadContext.jsx';
import { useAction } from '../lib/useAction.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './NotificationsPage.css';

const PAGE_SIZE = 20;

// Bildirimde ilgili kaydın id'si yoktur, türünün listesi açılır.
const TYPES = {
  PRICE_ALERT: { icon: 'bell', to: '/alarmlar', permission: 'ALERT_MANAGE' },
  LEAGUE_FINISHED: { icon: 'trophy', to: '/ligler', permission: 'LEAGUE_READ' },
  ORDER_FILLED: { icon: 'check', tone: 'good', to: '/emirler', permission: 'PORTFOLIO_READ' },
  ORDER_REJECTED: { icon: 'warning', tone: 'bad', to: '/emirler', permission: 'PORTFOLIO_READ' },
};
const OTHER_TYPE = { icon: 'bell' }; // backend'e sonradan eklenen tür

export default function NotificationsPage() {
  const { page, goToPage } = useListParams();
  const unread = useUnread();
  const list = useRef(null);
  const notifications = useApi(
    async () => {
      const [rows] = await Promise.all([
        getNotifications({ page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
        unread.reload(), // rozet listeyle aynı anda okunur, ikisi çelişmesin
      ]);
      return rows;
    },
    [page],
    { interval: 15_000, keepPrevious: true },
  );

  const markAll = useAction(async () => {
    await markAllNotificationsRead();
    list.current?.focus({ preventScroll: true }); // düğme kalkacak, klavyeyle gezen yerini kaybetmesin
    await notifications.reload();
  });

  return (
    <div className="notifications">
      <PageHeader title="Bildirimler" />
      {/* Liste gelene kadar görünmez ama yerini tutar: geri dönünce liste aşağı itilmez */}
      {(notifications.loading || notifications.data?.totalElements > 0) && (
        <div className="notifications-bar" aria-busy={notifications.loading}>
          <p role="status" data-testid="notification-unread">
            {unread.count > 0 ? `${formatQuantity(unread.count)} okunmamış` : 'Hepsini okudun'}
          </p>
          {unread.count > 0 && (
            <Button
              variant="secondary"
              busy={markAll.busy}
              data-testid="notification-read-all"
              onClick={() => markAll.run()}
            >
              Tümünü okundu yap
            </Button>
          )}
        </div>
      )}
      <div className="notification-list" ref={list} tabIndex={-1} aria-busy={notifications.stale}>
        <PagedList
          list={notifications}
          noun="bildirim"
          empty={
            <EmptyState title="Henüz bildirimin yok">
              <p>Fiyat alarmın çalınca, bekleyen emrin sonuçlanınca ya da ligin bitince burada yazar.</p>
            </EmptyState>
          }
          refreshError="Bildirimler yenilenemiyor. Son okunan hâlini görüyorsun."
          loadingRows={PAGE_SIZE * 2} // bildirim satırdan uzundur
          onPageChange={goToPage}
        >
          {(rows) =>
            byDay(rows).map(([day, items]) => (
              <section key={day}>
                <h2>{day}</h2>
                <ul>
                  {items.map((notification) => (
                    <li key={notification.id}>
                      <Row notification={notification} onReload={notifications.reload} />
                    </li>
                  ))}
                </ul>
              </section>
            ))
          }
        </PagedList>
      </div>
    </div>
  );
}

// Sıra backend'den gelir (yeniden eskiye), burada sadece gün başlıkları araya girer.
function byDay(rows) {
  return [...Map.groupBy(rows, ({ createdAt }) => formatDate(createdAt))];
}

function Row({ notification, onReload }) {
  const { can } = useAuth();
  const { reload: reloadCount } = useUnread();
  const { id, type, title, body, read, createdAt } = notification;
  const { icon, tone, to, permission } = TYPES[type] ?? OTHER_TYPE;
  const hasPage = to && can(permission);

  // Cevap beklenmez, sayfa hemen açılır. İstek ulaşmazsa bildirim okunmamış kalır.
  const markRead = useAction(async () => {
    if (read) return;
    await markNotificationRead(id);
    await (hasPage ? reloadCount() : onReload());
  });

  const row = {
    className: read ? 'notification' : 'notification notification-new',
    'data-testid': `notification-row-${id}`,
    onClick: () => markRead.run(),
  };
  const content = (
    <>
      <span className={tone && `notification-${tone}`}>
        <Icon name={icon} />
      </span>
      <span className="notification-text">
        <strong>{title}</strong>
        <span>{body}</span>
      </span>
      <span className="notification-side">
        {formatTime(createdAt)}
        {!read && <i role="img" aria-label="Okunmadı" data-testid={`notification-dot-${id}`} />}
      </span>
    </>
  );

  // Açılacak sayfası olmayan bildirim sadece okundu olur.
  if (hasPage) {
    return (
      <Link to={to} {...row}>
        {content}
      </Link>
    );
  }
  return (
    <button type="button" {...row}>
      {content}
    </button>
  );
}
