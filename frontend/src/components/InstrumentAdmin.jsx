// P-11.11 – Varlık yönetimi: pasifler dahil arama, süzme ve liste (FR-MKT-03, 10, 11, 12)
import { Link } from 'react-router';
import { getSectors, searchInstruments } from '../api/instruments.js';
import { getAllMarkets } from '../api/markets.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { formatPrice, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { positiveNumber, useListParams } from '../lib/useListParams.js';
import Badge from './Badge.jsx';
import Button from './Button.jsx';
import Can from './Can.jsx';
import DataTable from './DataTable.jsx';
import EmptyState from './EmptyState.jsx';
import PagedList from './PagedList.jsx';
import SearchField from './SearchField.jsx';
import Select from './Select.jsx';
import './InstrumentAdmin.css';

const PAGE_SIZE = 20;

export default function InstrumentAdmin() {
  const { can } = useAuth();
  const { params, page, changeFilter, setFilters, goToPage } = useListParams();
  const market = params.get('market') ?? '';
  const sector = positiveNumber(params.get('sector'));
  const q = params.get('q') ?? '';

  const markets = useApi(getAllMarkets);
  const sectors = useApi(getSectors);
  const instruments = useApi(
    () => searchInstruments({ market, sector, q, includeInactive: true, page: page - 1, size: PAGE_SIZE }),
    [market, sector, q, page],
    { interval: 15_000, keepPrevious: true },
  );

  return (
    <>
      <div className="admin-bar">
        <SearchField
          label="Sembol veya ad ara"
          value={q}
          onSearch={(text) => changeFilter('q', text, { replace: true })}
          data-testid="admin-instrument-search"
        />
        <Select
          label="Piyasa"
          options={[
            { value: '', text: 'Tüm piyasalar' },
            ...(markets.data ?? []).map(({ code }) => ({ value: code, text: code })),
          ]}
          value={market}
          onChange={(event) => changeFilter('market', event.target.value)}
          data-testid="admin-instrument-market"
        />
        <Select
          label="Sektör"
          options={[
            { value: '', text: 'Tüm sektörler' },
            ...(sectors.data ?? []).map(({ id, name }) => ({ value: id, text: name })),
          ]}
          value={sector ?? ''}
          onChange={(event) => changeFilter('sector', event.target.value)}
          data-testid="admin-instrument-sector"
        />
        <p role="status" data-testid="admin-instrument-count">
          {instruments.data && `${formatQuantity(instruments.data.totalElements)} varlık`}
        </p>
        <Can permission="INSTRUMENT_CREATE">
          <Link
            className="button button-primary"
            to="/yonetim/piyasa/varliklar/yeni"
            state={{ canGoBack: true }}
            data-testid="instrument-create"
          >
            Varlık ekle
          </Link>
        </Can>
      </div>
      <PagedList
        list={instruments}
        noun="varlık"
        empty={
          <EmptyState title="Aramana uyan varlık yok">
            <Button data-testid="clear-filters" onClick={() => setFilters({ tab: 'instruments' })}>
              Süzgeçleri temizle
            </Button>
          </EmptyState>
        }
        refreshError="Liste yenilenemiyor. Son okunan hâlini görüyorsun."
        loadingRows={PAGE_SIZE + 4}
        onPageChange={goToPage}
      >
        {(rows) => (
          <DataTable
            name="admin-instruments"
            label="Varlıklar"
            columns={columnsFor(can(['INSTRUMENT_UPDATE', 'INSTRUMENT_DELETE']))}
            rows={rows}
            rowTestid={({ symbol }) => `admin-instrument-row-${symbol}`}
            stale={instruments.stale}
          />
        )}
      </PagedList>
    </>
  );
}

// Sadece ekleme yetkisi olanın düzenleme sayfası yoktur, satırı bağlantı olmaz.
function columnsFor(canOpen) {
  return [
    {
      name: 'symbol',
      title: 'Sembol',
      cell: ({ id, symbol }) =>
        canOpen ? (
          <Link
            className="row-link"
            to={`/yonetim/piyasa/varliklar/${id}`}
            state={{ canGoBack: true }}
            data-testid={`admin-instrument-${symbol}`}
          >
            {symbol}
          </Link>
        ) : (
          <strong>{symbol}</strong>
        ),
    },
    { name: 'name', title: 'Ad', cell: ({ name }) => name },
    { name: 'market', title: 'Piyasa', cell: ({ marketCode }) => marketCode },
    { name: 'sector', title: 'Sektör', cell: ({ sectorName }) => sectorName },
    { name: 'price', title: 'Fiyat', number: true, cell: ({ currentPrice }) => formatPrice(currentPrice) },
    {
      name: 'status',
      title: 'Durum',
      cell: ({ active }) =>
        active ? <span className="admin-active">Aktif</span> : <Badge tone="red">Pasif</Badge>,
    },
  ];
}
