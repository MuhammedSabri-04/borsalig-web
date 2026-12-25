// P-11.5 – Piyasalar: varlıkları arama, süzme ve canlı fiyatları izleme (FR-MKT-01, 02, 03)
import { Link, useLocation } from 'react-router';
import { getSectors, searchInstruments } from '../api/instruments.js';
import { getMarkets } from '../api/markets.js';
import Button from '../components/Button.jsx';
import EmptyState from '../components/EmptyState.jsx';
import LivePrice from '../components/LivePrice.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import SearchField from '../components/SearchField.jsx';
import Select from '../components/Select.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatMarketHours, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { positiveNumber, useListParams } from '../lib/useListParams.js';
import './MarketsPage.css';

const PAGE_SIZE = 20;

export default function MarketsPage() {
  const { params, page, changeFilter, setFilters, goToPage } = useListParams();
  const market = params.get('market') ?? '';
  const sector = positiveNumber(params.get('sector'));
  const q = params.get('q') ?? '';

  const markets = useApi(getMarkets, [], { interval: 60_000 });
  const sectors = useApi(getSectors);
  const instruments = useApi(
    () => searchInstruments({ market, sector, q, page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [market, sector, q, page],
    { interval: 5_000, keepPrevious: true },
  );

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
      <PagedList
        list={instruments}
        noun="varlık"
        empty={<NoInstruments onClear={() => setFilters({})} />}
        loadingRows={PAGE_SIZE + 4}
        onPageChange={goToPage}
      >
        {(rows) => <InstrumentRows rows={rows} stale={instruments.stale} />}
      </PagedList>
    </>
  );
}

function NoInstruments({ onClear }) {
  return (
    <EmptyState title="Aramana uyan varlık yok">
      <Button data-testid="clear-filters" onClick={onClear}>
        Süzgeçleri temizle
      </Button>
    </EmptyState>
  );
}

function InstrumentRows({ rows, stale }) {
  const { search } = useLocation();

  return (
    <div className="instruments" aria-busy={stale}>
      <div className="instruments-head" aria-hidden="true">
        <span>Sembol</span>
        <span>Ad</span>
        <span className="instruments-wide">Piyasa</span>
        <span className="instruments-wide">Sektör</span>
        <span>Fiyat</span>
      </div>
      <ul>
        {rows.map((instrument) => (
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
  );
}
