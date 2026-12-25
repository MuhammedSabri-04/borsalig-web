// P-11.5 – Piyasalar: varlıkları arama, süzme ve canlı fiyatları izleme (FR-MKT-01, 02, 03)
import { Link, useLocation, useSearchParams } from 'react-router';
import { getSectors, searchInstruments } from '../api/instruments.js';
import { getMarkets } from '../api/markets.js';
import Button from '../components/Button.jsx';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import LivePrice from '../components/LivePrice.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Pagination from '../components/Pagination.jsx';
import RefreshError from '../components/RefreshError.jsx';
import SearchField from '../components/SearchField.jsx';
import Select from '../components/Select.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatMarketHours, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import './MarketsPage.css';

const PAGE_SIZE = 20;

// Adres elle de yazılabilir: 1, 2, 3… dışındaki değer yok sayılır, backend'e hatalı istek gitmez.
function positiveNumber(text) {
  return /^[1-9]\d{0,5}$/.test(text) ? Number(text) : undefined;
}

export default function MarketsPage() {
  // Süzgeçler state'te değil adreste durur: sayfa yenilenince ve geri tuşunda kaybolmaz.
  const [params, setParams] = useSearchParams();
  const market = params.get('market') ?? '';
  const sector = positiveNumber(params.get('sector'));
  const q = params.get('q') ?? '';
  const page = positiveNumber(params.get('page')) ?? 1;

  const markets = useApi(getMarkets, [], { interval: 60_000 });
  const sectors = useApi(getSectors);
  const instruments = useApi(
    () => searchInstruments({ market, sector, q, page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [market, sector, q, page],
    { interval: 5_000, keepPrevious: true },
  );

  function changeFilter(name, value, options) {
    // params yerine adresin o anki hâli: arka arkaya iki değişiklik birbirini ezmesin.
    const next = new URLSearchParams(window.location.search);
    next.delete('page');
    if (value) next.set(name, value);
    else next.delete(name);
    setParams(next, { preventScrollReset: true, ...options });
  }

  function goToPage(number) {
    const next = new URLSearchParams(window.location.search);
    if (number > 1) next.set('page', number);
    else next.delete('page');
    setParams(next);
  }

  const marketTabs = [
    { value: '', text: 'Tümü', note: markets.data && `${markets.data.length} piyasa`, testid: 'market-tab-all' },
    ...(markets.data ?? []).map(({ code, open }) => ({
      value: code,
      text: code,
      note: open ? <span className="market-open">Açık</span> : 'Kapalı',
      testid: `market-tab-${code}`,
    })),
  ];
  const selectedMarket = markets.data?.find(({ code }) => code === market);
  const sectorOptions = [
    { value: '', text: 'Tüm sektörler' },
    ...(sectors.data ?? []).map(({ id, name }) => ({ value: id, text: name })),
  ];

  return (
    <>
      <PageHeader title="Piyasalar">
        <SearchField
          label="Sembol veya ad ara"
          value={q}
          onSearch={(text) => changeFilter('q', text, { replace: true })}
          data-testid="instrument-search"
        />
      </PageHeader>
      <Tabs label="Piyasa" options={marketTabs} value={market} onChange={(code) => changeFilter('market', code)} />
      <div className="markets-bar">
        <p className={market ? 'markets-bar-selected' : undefined}>
          {selectedMarket && (
            <>
              <strong>{selectedMarket.name}</strong> {formatMarketHours(selectedMarket)}
            </>
          )}
          <span role="status" data-testid="instrument-count">
            {instruments.data && `${formatQuantity(instruments.data.totalElements)} varlık`}
          </span>
        </p>
        <Select
          label="Sektör"
          options={sectorOptions}
          value={sector ?? ''}
          onChange={(event) => changeFilter('sector', event.target.value)}
          data-testid="sector-filter"
        />
      </div>
      <InstrumentList
        {...instruments}
        onClear={() => setParams({}, { preventScrollReset: true })}
        onPageChange={goToPage}
      />
    </>
  );
}

function InstrumentList({ data, error, loading, stale, reload, onClear, onPageChange }) {
  const { search } = useLocation();

  // Dolu bir listeden kısa olmamalı: geri tuşunda kaydırma yeri liste gelmeden geri yüklenir, kısa sayfada kaybolur.
  if (loading) return <Loading rows={PAGE_SIZE + 4} />;
  if (!data) return <ErrorView error={error} onRetry={reload} />;
  if (data.totalElements === 0) {
    return (
      <EmptyState title="Aramana uyan varlık yok">
        <Button data-testid="clear-filters" onClick={onClear}>
          Süzgeçleri temizle
        </Button>
      </EmptyState>
    );
  }
  if (data.content.length === 0) {
    return (
      <EmptyState title="Bu sayfada varlık yok">
        <Button data-testid="first-page" onClick={() => onPageChange(1)}>
          İlk sayfaya dön
        </Button>
      </EmptyState>
    );
  }

  return (
    <>
      {error && <RefreshError />}
      <div className="instruments" aria-busy={stale}>
        <div className="instruments-head" aria-hidden="true">
          <span>Sembol</span>
          <span>Ad</span>
          <span className="instruments-wide">Piyasa</span>
          <span className="instruments-wide">Sektör</span>
          <span>Fiyat</span>
        </div>
        <ul>
          {data.content.map((instrument) => (
            <li key={instrument.id}>
              {/* Satırın tamamı bağlantıdır. from: detaydaki "Piyasalar" aynı süzgeçlere geri döner. */}
              <Link
                to={`/varliklar/${instrument.id}`}
                state={{ from: search }}
                data-testid={`instrument-row-${instrument.symbol}`}
              >
                <span className="instruments-symbol">{instrument.symbol}</span>
                <span>
                  {instrument.name}
                  <small className="instruments-narrow">{instrument.marketCode}</small>
                </span>
                <span className="instruments-wide">{instrument.marketCode}</span>
                <span className="instruments-wide">{instrument.sectorName}</span>
                <LivePrice value={instrument.currentPrice} />
              </Link>
            </li>
          ))}
        </ul>
      </div>
      <Pagination page={data.page + 1} totalPages={data.totalPages} onChange={onPageChange} />
    </>
  );
}
