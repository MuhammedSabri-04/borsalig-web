// P-11.7 – Emirlerim: emirler, bekleyen emrin iptali ve gerçekleşen işlemler (FR-TRD-18, 22, 23, FR-PRT-07)
import { useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { Link } from 'react-router';
import { cancelOrder, getOrders } from '../api/orders.js';
import { getTrades } from '../api/portfolios.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Loading from '../components/Loading.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import PortfolioSelect from '../components/PortfolioSelect.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatDateTime, formatMoney, formatPrice, formatQuantity } from '../lib/format.js';
import { label } from '../lib/labels.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import { canTrade, usePortfolioChoice } from '../lib/usePortfolioChoice.js';
import './OrdersPage.css';

const PAGE_SIZE = 20;
const LOADING_ROWS = PAGE_SIZE * 2; // dar ekranda satırlar yüksektir
const REFRESH_ERROR = 'Liste yenilenemiyor. Son okunan hâlini görüyorsun.';

const TABS = [
  { value: 'orders', text: 'Emirler', testid: 'orders-tab-orders' },
  { value: 'trades', text: 'İşlemler', testid: 'orders-tab-trades' },
];

const STATUS_FILTERS = [
  { value: '', text: 'Tümü', testid: 'order-filter-all' },
  { value: 'PENDING', text: 'Bekleyen', testid: 'order-filter-PENDING' },
  { value: 'FILLED', text: 'Gerçekleşen', testid: 'order-filter-FILLED' },
  { value: 'REJECTED', text: 'Red', testid: 'order-filter-REJECTED' },
  { value: 'CANCELLED', text: 'İptal', testid: 'order-filter-CANCELLED' },
];

const NO_ORDERS = {
  PENDING: 'Bekleyen emir yok',
  FILLED: 'Gerçekleşen emir yok',
  REJECTED: 'Reddedilen emir yok',
  CANCELLED: 'İptal edilen emir yok',
};

const STATUS_TONES = { PENDING: 'yellow', FILLED: 'green', REJECTED: 'red' };

export default function OrdersPage() {
  const portfolio = usePortfolioChoice();
  const { selected, choose, loading, error, reload } = portfolio;
  const { params, page, setFilters, goToPage } = useListParams();
  const tab = params.get('tab') === 'trades' ? 'trades' : 'orders';
  const List = tab === 'trades' ? Trades : Orders;

  function choosePortfolio(id) {
    choose(id);
    if (page > 1) goToPage(1, { replace: true });
  }

  return (
    <>
      <PageHeader title="Emirlerim">
        <PortfolioSelect {...portfolio} choose={choosePortfolio} />
      </PageHeader>
      <Tabs
        label="Liste"
        options={TABS}
        value={tab}
        onChange={(next) => setFilters(next === 'trades' ? { tab: next } : {})}
      />
      {loading && <Loading rows={LOADING_ROWS} />}
      {!selected && error && <ErrorView error={error} onRetry={reload} />}
      {selected && <List portfolio={selected} />}
    </>
  );
}

function Orders({ portfolio }) {
  const { can } = useAuth();
  const { params, page, changeFilter, goToPage } = useListParams();
  // Adresteki bilinmeyen durum yok sayılır, backend'e hatalı istek gitmez.
  const { value: status } = STATUS_FILTERS.find(({ value }) => value === params.get('status')) ?? STATUS_FILTERS[0];
  const [cancelling, setCancelling] = useState(null); // iptali sorulan emir
  const section = useRef(null);
  // Bekleyen emir sayfa açıkken gerçekleşebilir, liste bu yüzden yenilenir.
  const orders = useApi(
    () => getOrders({ portfolioId: portfolio.id, status, page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [portfolio.id, status, page],
    { interval: 5_000, keepPrevious: true },
  );

  // Hata olsa da liste yenilenir: emir bu arada gerçekleşmiş ya da iptal edilmiş olabilir.
  async function cancel() {
    try {
      await cancelOrder(cancelling.id);
    } finally {
      await orders.reload();
    }
  }

  function closeDialog() {
    // Tarayıcı odağı basılan düğmeye geri verir. Emir artık beklemiyorsa o düğme listeden kalkar:
    // klavyeyle gezen yerini kaybetmesin diye odak listeye geçer. flushSync: liste bakmadan önce çizilsin.
    flushSync(() => setCancelling(null));
    if (document.activeElement === document.body) section.current.focus({ preventScroll: true });
  }

  const columns = can('ORDER_CANCEL') ? [...ORDER_COLUMNS, cancelColumn(setCancelling)] : ORDER_COLUMNS;

  return (
    <section className="orders-list" aria-label="Emirler" ref={section} tabIndex={-1}>
      <div className="orders-bar">
        <Tabs
          look="box"
          label="Emir durumu"
          options={STATUS_FILTERS}
          value={status}
          onChange={(value) => changeFilter('status', value)}
        />
        <Count list={orders} noun="emir" testid="order-count" />
      </div>
      <PagedList
        list={orders}
        noun="emir"
        empty={
          <NoOrders status={status} tradable={canTrade(portfolio)} onShowAll={() => changeFilter('status', '')} />
        }
        refreshError={REFRESH_ERROR}
        loadingRows={LOADING_ROWS}
        onPageChange={goToPage}
      >
        {(rows) => (
          <DataTable
            name="orders"
            label="Emirler"
            columns={columns}
            rows={rows}
            rowTestid={(order) => `order-row-${order.id}`}
            stale={orders.stale}
          />
        )}
      </PagedList>
      {cancelling && (
        <ConfirmDialog
          title="Emir iptal edilsin mi?"
          confirmText="Emri iptal et"
          doneText="Emir iptal edildi"
          onConfirm={cancel}
          onClose={closeDialog}
        >
          <p>
            {cancelling.symbol}, {formatQuantity(cancelling.quantity)} adet{' '}
            {label('side', cancelling.side).toLocaleLowerCase('tr')}. {releaseText(cancelling)}
          </p>
        </ConfirmDialog>
      )}
    </section>
  );
}

function Trades({ portfolio }) {
  const { page, goToPage } = useListParams();
  const trades = useApi(
    () => getTrades(portfolio.id, { page: page - 1, size: PAGE_SIZE }),
    [portfolio.id, page],
    { interval: 5_000, keepPrevious: true },
  );

  return (
    <section className="orders-list" aria-label="İşlemler">
      <div className="orders-bar">
        <Count list={trades} noun="işlem" testid="trade-count" />
      </div>
      <PagedList
        list={trades}
        noun="işlem"
        empty={<EmptyState title="Henüz gerçekleşen işlem yok" />}
        refreshError={REFRESH_ERROR}
        loadingRows={LOADING_ROWS}
        onPageChange={goToPage}
      >
        {(rows) => (
          <DataTable
            name="trades"
            label="İşlemler"
            columns={TRADE_COLUMNS}
            rows={rows}
            rowTestid={(trade) => `trade-row-${trade.id}`}
            stale={trades.stale}
          />
        )}
      </PagedList>
    </section>
  );
}

function Count({ list, noun, testid }) {
  return (
    <p role="status" data-testid={testid}>
      {list.data && `${formatQuantity(list.data.totalElements)} ${noun}`}
    </p>
  );
}

function NoOrders({ status, tradable, onShowAll }) {
  if (status) {
    return (
      <EmptyState title={NO_ORDERS[status]}>
        <Button data-testid="orders-show-all" onClick={onShowAll}>
          Tüm emirleri göster
        </Button>
      </EmptyState>
    );
  }
  return (
    <EmptyState title="Bu portföyde henüz emir yok">
      {tradable && (
        <Link className="button button-primary" to="/piyasalar" data-testid="go-markets">
          Piyasalara git
        </Link>
      )}
    </EmptyState>
  );
}

// İki tablonun ortak sütunları
const SIDE_COLUMN = { name: 'side', title: 'Yön', cell: ({ side }) => label('side', side) };

const QUANTITY_COLUMN = {
  name: 'quantity',
  title: 'Adet',
  number: true,
  cell: ({ quantity }) => (
    <>
      {formatQuantity(quantity)}
      <span className="cell-label"> adet</span>
    </>
  ),
};

function symbolColumn(kind) {
  return {
    name: 'symbol',
    title: 'Varlık',
    cell: ({ id, instrumentId, symbol }) => (
      <Link className="symbol-link" to={`/varliklar/${instrumentId}`} data-testid={`${kind}-link-${id}`}>
        {symbol}
      </Link>
    ),
  };
}

const ORDER_COLUMNS = [
  symbolColumn('order'),
  SIDE_COLUMN,
  QUANTITY_COLUMN,
  {
    name: 'status',
    title: 'Durum',
    cell: ({ id, status }) => (
      <Badge tone={STATUS_TONES[status]} data-testid={`order-status-${id}`}>
        {label('orderStatus', status)}
      </Badge>
    ),
  },
  { name: 'detail', title: 'Ayrıntı', cell: (order) => <OrderDetail {...order} /> },
  { name: 'time', title: 'Verilme', cell: ({ createdAt }) => formatDateTime(createdAt) },
];

function cancelColumn(onCancel) {
  return {
    name: 'action',
    title: 'İptal',
    titleHidden: true,
    cell: (order) =>
      order.status === 'PENDING' && (
        <Button variant="danger" data-testid={`order-cancel-${order.id}`} onClick={() => onCancel(order)}>
          İptal et
        </Button>
      ),
  };
}

const TRADE_COLUMNS = [
  symbolColumn('trade'),
  SIDE_COLUMN,
  QUANTITY_COLUMN,
  { name: 'price', title: 'Fiyat', number: true, cell: ({ price }) => formatPrice(price) },
  {
    name: 'commission',
    title: 'Komisyon',
    number: true,
    cell: ({ commission }) => (
      <>
        <span className="cell-label">Komisyon </span>
        {formatMoney(commission)}
      </>
    ),
  },
  { name: 'time', title: 'Gerçekleşme', cell: ({ executedAt }) => formatDateTime(executedAt) },
];

// Emrin durumuna göre dolan alanlar. İptal edilen emirde söylenecek bir şey kalmaz.
function OrderDetail({ status, side, price, commission, createdAt, executedAt, rejectReason, ...order }) {
  if (status === 'REJECTED') return rejectReason;
  if (status === 'PENDING') return `Bloke ${side === 'BUY' ? formatMoney(order.reservedAmount) : reservedText(order)}`;
  if (status !== 'FILLED') return null;

  const filledAt = formatDateTime(executedAt);
  return (
    <>
      {formatPrice(price)}, komisyon&nbsp;{formatMoney(commission)}
      {/* Kuyrukta bekleyen emir verildiği anda değil, piyasa açılınca gerçekleşir. */}
      {filledAt !== formatDateTime(createdAt) && <small> Gerçekleşme {filledAt}</small>}
    </>
  );
}

function reservedText({ reservedQuantity }) {
  return `${formatQuantity(reservedQuantity)} adet`;
}

function releaseText(order) {
  return order.side === 'BUY'
    ? `Bloke edilen ${formatMoney(order.reservedAmount)} yeniden kullanılabilir olur.`
    : `Bloke edilen ${reservedText(order)} yeniden satılabilir olur.`;
}
