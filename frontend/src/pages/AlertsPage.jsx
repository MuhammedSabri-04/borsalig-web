// P-11.12 – Fiyat alarmları: liste ve silme (FR-ALR-03, 04, 06, 07)
import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { deleteAlert, getAlerts } from '../api/alerts.js';
import Badge from '../components/Badge.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import TextButton from '../components/TextButton.jsx';
import { formatDateTime, formatPrice, formatQuantity } from '../lib/format.js';
import { label } from '../lib/labels.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './AlertsPage.css';

const PAGE_SIZE = 20;

const marketsLink = (look) => (
  <Link className={`button button-${look}`} to="/piyasalar" data-testid="go-markets">
    Piyasalara git
  </Link>
);

export default function AlertsPage() {
  const { page, goToPage } = useListParams();
  const [deleting, setDeleting] = useState(null); // silinmesi sorulan alarm
  const list = useRef(null);
  // Sayfa açıkken çalan alarm kendiliğinden "Tetiklendi" olur.
  const alerts = useApi(
    () => getAlerts({ page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [page],
    { interval: 5_000, keepPrevious: true },
  );
  const total = alerts.data?.totalElements;

  async function remove() {
    try {
      await deleteAlert(deleting.id);
    } finally {
      await alerts.reload(); // hata olsa da: alarm başka sekmede silinmiş olabilir
    }
  }

  return (
    <>
      <PageHeader title="Fiyat alarmları" />
      {/* Liste gelene kadar görünmez ama yerini tutar: geri dönünce liste aşağı itilmez */}
      {(alerts.loading || total > 0) && (
        <div className="alerts-bar" aria-busy={alerts.loading}>
          <p role="status" data-testid="alert-count">
            {formatQuantity(total ?? 0)} alarm
          </p>
          <p>Her alarm bir kez çalar. Yenisini varlığın sayfasından kurarsın.</p>
          {marketsLink('secondary')}
        </div>
      )}
      <div className="alerts-list" ref={list} tabIndex={-1}>
        <PagedList
          list={alerts}
          noun="alarm"
          empty={
            <EmptyState title="Henüz alarmın yok">
              <p>Bir varlığın sayfasını aç, “Alarm kur” düğmesine bas. Fiyat hedefine ulaşınca bildirim gelir.</p>
              {marketsLink('primary')}
            </EmptyState>
          }
          refreshError="Alarmlar yenilenemiyor. Son okunan hâlini görüyorsun."
          loadingRows={PAGE_SIZE * 2} // dar ekranda satırlar yüksektir
          onPageChange={goToPage}
        >
          {(rows) => (
            <DataTable
              name="alerts"
              label="Fiyat alarmları"
              columns={columnsFor(setDeleting)}
              rows={rows}
              rowTestid={({ id }) => `alert-row-${id}`}
              stale={alerts.stale}
            />
          )}
        </PagedList>
      </div>
      {deleting && (
        <ConfirmDialog
          title="Alarm silinsin mi?"
          confirmText="Alarmı sil"
          doneText="Alarm silindi"
          onConfirm={remove}
          onClose={() => setDeleting(null)}
          fallbackFocus={list}
        >
          <p>
            {deleting.symbol}, {conditionText(deleting).toLocaleLowerCase('tr')}{' '}
            {formatPrice(deleting.targetPrice)}.{' '}
            {deleting.active ? 'Silinen alarm çalmaz.' : 'Gönderdiği bildirim silinmez.'}
          </p>
        </ConfirmDialog>
      )}
    </>
  );
}

const conditionText = ({ condition }) => label('alertCondition', condition);

function columnsFor(onDelete) {
  return [
    {
      name: 'symbol',
      title: 'Varlık',
      cell: ({ id, instrumentId, symbol }) => (
        <Link className="symbol-link" to={`/varliklar/${instrumentId}`} data-testid={`alert-link-${id}`}>
          {symbol}
        </Link>
      ),
    },
    { name: 'condition', title: 'Koşul', cell: conditionText },
    { name: 'price', title: 'Hedef fiyat', number: true, cell: ({ targetPrice }) => formatPrice(targetPrice) },
    {
      name: 'status',
      title: 'Durum',
      cell: ({ id, active }) => (
        <Badge tone={active ? 'green' : 'gray'} data-testid={`alert-status-${id}`}>
          {active ? 'Aktif' : 'Tetiklendi'}
        </Badge>
      ),
    },
    {
      name: 'created',
      title: 'Kurulma',
      cell: ({ createdAt }) => (
        <>
          <span className="cell-label">Kuruldu </span>
          {formatDateTime(createdAt)}
        </>
      ),
    },
    {
      name: 'triggered',
      title: 'Tetiklenme',
      cell: ({ triggeredAt }) =>
        triggeredAt && (
          <>
            <span className="cell-label">Tetiklendi </span>
            {formatDateTime(triggeredAt)}
          </>
        ),
    },
    {
      name: 'action',
      title: 'Sil',
      titleHidden: true,
      cell: (alert) => (
        <TextButton
          danger
          aria-label={`${alert.symbol} alarmını sil`}
          data-testid={`alert-delete-${alert.id}`}
          onClick={() => onDelete(alert)}
        >
          Sil
        </TextButton>
      ),
    },
  ];
}
