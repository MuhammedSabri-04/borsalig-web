// P-11.12 – Bildirimler: güne göre liste, okundu yapma ve ilgili sayfaya geçiş (FR-NTF-01…06)
// P-11.13 – silme (FR-NTF-07, 08)
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import {
  deleteNotification,
  deleteReadNotifications,
  getNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from '../api/notifications.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import EmptyState from '../components/EmptyState.jsx';
import Icon from '../components/Icon.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import TextButton from '../components/TextButton.jsx';
import { useToast } from '../components/Toast.jsx';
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
  const [confirming, setConfirming] = useState(false); // "Okunmuşları sil" soruluyor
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
  const { totalElements: total = 0, totalPages, content } = notifications.data ?? {};

  // Sayfanın son bildirimi silindi, önceki sayfalarda bildirim var: boş sayfada kalınmaz, son dolu sayfa açılır.
  const pastEnd = content?.length === 0 && totalPages > 0;
  useEffect(() => {
    if (pastEnd) goToPage(totalPages, { replace: true });
  }, [pastEnd, totalPages]);

  const markAll = useAction(async () => {
    await markAllNotificationsRead();
    list.current?.focus({ preventScroll: true }); // düğme kalkacak, klavyeyle gezen yerini kaybetmesin
    await notifications.reload();
  });

  async function removeRead() {
    try {
      await deleteReadNotifications();
    } finally {
      await notifications.reload();
    }
  }

  return (
    <div className="notifications">
      <PageHeader title="Bildirimler" />
      {/* Liste gelene kadar görünmez ama yerini tutar: geri dönünce liste aşağı itilmez */}
      {(notifications.loading || total > 0) && (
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
          {total > unread.count && (
            <TextButton danger data-testid="notification-delete-read" onClick={() => setConfirming(true)}>
              Okunmuşları sil
            </TextButton>
          )}
        </div>
      )}
      <div className="notification-list" ref={list} tabIndex={-1} aria-busy={notifications.stale}>
        <PagedList
          list={pastEnd ? { loading: true } : notifications}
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
                      <Row notification={notification} list={list} onReload={notifications.reload} />
                    </li>
                  ))}
                </ul>
              </section>
            ))
          }
        </PagedList>
      </div>
      {confirming && (
        <ConfirmDialog
          title="Okunmuş bildirimler silinsin mi?"
          confirmText="Okunmuşları sil"
          doneText="Okunmuş bildirimler silindi"
          onConfirm={removeRead}
          onClose={() => setConfirming(false)}
          fallbackFocus={list}
        >
          <p>Bütün sayfalardaki okunmuş bildirimlerin silinir, geri getirilemez. Okunmamış olanlar kalır.</p>
        </ConfirmDialog>
      )}
    </div>
  );
}

// Sıra backend'den gelir (yeniden eskiye), burada sadece gün başlıkları araya girer.
function byDay(rows) {
  return [...Map.groupBy(rows, ({ createdAt }) => formatDate(createdAt))];
}

// list: silinen satırın düğmesi de kalkar, klavye odağı listeye geçer
function Row({ notification, list, onReload }) {
  const { can } = useAuth();
  const showToast = useToast();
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

  const removal = useAction(async () => {
    try {
      await deleteNotification(id);
      showToast('Bildirim silindi');
    } finally {
      list.current?.focus({ preventScroll: true });
      await onReload(); // hata olsa da: bildirim başka cihazda silinmiş olabilir
    }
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

  return (
    <>
      {/* Açılacak sayfası olmayan bildirim sadece okundu olur. */}
      {hasPage ? (
        <Link to={to} {...row}>
          {content}
        </Link>
      ) : (
        <button type="button" {...row}>
          {content}
        </button>
      )}
      {/* Satırın içinde değil yanında: silmek bildirimi okundu yapmaz, sayfasını da açmaz. */}
      <TextButton
        danger
        aria-label={`${title} bildirimini sil`}
        aria-disabled={removal.busy}
        data-testid={`notification-delete-${id}`}
        onClick={() => removal.run()}
      >
        Sil
      </TextButton>
    </>
  );
}
