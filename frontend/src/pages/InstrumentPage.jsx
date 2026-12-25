// P-11.5 – Varlık detayı: fiyat, piyasa saatleri ve fiyat grafiği (FR-MKT-04, 05), P-11.6 – sağında emir formu,
// P-11.12 – takip listesine ekleme ve alarm
import { useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { getInstrument, getPrices } from '../api/instruments.js';
import { getMarkets } from '../api/markets.js';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import Can from '../components/Can.jsx';
import DetailHeader from '../components/DetailHeader.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Facts, { Fact } from '../components/Facts.jsx';
import InstrumentActions from '../components/InstrumentActions.jsx';
import Loading from '../components/Loading.jsx';
import Money from '../components/Money.jsx';
import OrderPanel from '../components/OrderPanel.jsx';
import RecordNotFound from '../components/RecordNotFound.jsx';
import PriceChart from '../components/PriceChart.jsx';
import RefreshError from '../components/RefreshError.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatMarketHours, formatPrice, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { usePageTitle } from '../lib/usePageTitle.js';
import { useOrderPortfolio } from '../lib/usePortfolioChoice.js';
import './InstrumentPage.css';

const PRICE_RANGES = [60, 240, 1000].map((limit) => ({
  value: limit,
  text: `Son ${formatQuantity(limit)} kayıt`,
  testid: `price-range-${limit}`,
}));

export default function InstrumentPage() {
  const { id } = useParams();
  const instrument = useApi(() => getInstrument(id), [id], { interval: 5_000 });
  const markets = useApi(getMarkets, [], { interval: 60_000 });
  const portfolio = useOrderPortfolio();
  const orderPanel = useRef(null);

  if (instrument.loading) return <Loading />;
  if (!instrument.data) {
    // 400: adresteki id sayı değil. Kullanıcı için ikisi de "böyle bir varlık yok" demektir.
    if ([400, 404].includes(instrument.error.status)) return <InstrumentNotFound />;
    return <ErrorView error={instrument.error} onRetry={instrument.reload} />;
  }

  const { data } = instrument;
  const market = markets.data?.find(({ code }) => code === data.marketCode);
  return (
    <>
      <InstrumentHeader
        instrument={data}
        market={market}
        marketsLoaded={Boolean(markets.data)}
        onOrder={() => orderPanel.current.focus()}
      />
      {instrument.error && <RefreshError />}
      <div className="instrument-body">
        <div>
          <PriceHistory instrument={data} />
          <Facts>
            <Fact name="Sektör" testid="instrument-sector">
              {data.sectorName}
            </Fact>
            <Can permission="PORTFOLIO_READ">
              <Holding instrumentId={data.id} portfolio={portfolio} />
            </Can>
          </Facts>
          <InstrumentActions instrument={data} market={market} />
        </div>
        <Can permission="ORDER_CREATE">
          <OrderPanel ref={orderPanel} instrument={data} markets={markets} portfolio={portfolio} />
        </Can>
      </div>
    </>
  );
}

function InstrumentHeader({ instrument, market, marketsLoaded, onOrder }) {
  usePageTitle(instrument.symbol);
  // Listeden gelindiyse süzgeçleri taşır, başka yerden gelindiyse boştur.
  const from = useLocation().state?.from ?? '';

  return (
    <DetailHeader back={{ to: `/piyasalar${from}`, text: 'Piyasalar', testid: 'back-to-markets' }}>
      <div className="detail-name">
        <h1 data-testid="instrument-symbol">{instrument.symbol}</h1>
        {!instrument.active && <Badge data-testid="instrument-passive">Pasif</Badge>}
        <p>{instrument.name}</p>
      </div>
      <div className="detail-now">
        <Money text={formatPrice(instrument.currentPrice)} data-testid="instrument-price" />
        {marketsLoaded && <MarketStatus code={instrument.marketCode} market={market} />}
        {/* Sadece dar ekranda görünür: orada form grafiğin altındadır. */}
        {instrument.active && market && (
          <Can permission="ORDER_CREATE">
            <Button variant="secondary" data-testid="order-jump" onClick={onOrder}>
              Emir ver
            </Button>
          </Can>
        )}
      </div>
    </DetailHeader>
  );
}

// Pasif piyasa listede gelmez (FR-MKT-01), işlem yapılamadığı için kapalı yazılır.
function MarketStatus({ code, market }) {
  return (
    <p data-testid="market-status">
      <strong>
        {code} {market?.open ? 'açık' : 'kapalı'}
      </strong>
      {market && <span>{formatMarketHours(market)}</span>}
    </p>
  );
}

function PriceHistory({ instrument }) {
  const [limit, setLimit] = useState(60);
  const prices = useApi(() => getPrices(instrument.id, limit), [instrument.id, limit], {
    interval: 5_000,
    keepPrevious: true,
  });

  return (
    <section className="price-history" aria-busy={prices.stale}>
      <div className="price-history-top">
        <h2>Fiyat geçmişi</h2>
        <p>Dakikada bir kayıt</p>
        <Tabs look="box" label="Grafiğin aralığı" options={PRICE_RANGES} value={limit} onChange={setLimit} />
      </div>
      <PriceHistoryBody symbol={instrument.symbol} {...prices} />
    </section>
  );
}

function PriceHistoryBody({ symbol, data, error, loading, reload }) {
  if (loading) return <div className="price-chart price-chart-loading" role="status" aria-label="Yükleniyor" />;
  if (!data) return <ErrorView error={error} onRetry={reload} />;
  if (data.length === 0) return <p className="price-history-empty">Henüz fiyat geçmişi yok</p>;
  return <PriceChart symbol={symbol} prices={data} />;
}

// Emir formunda seçili portföydeki adet. Okunamadıysa eski sayı yerine bu yazılır.
function Holding({ instrumentId, portfolio: { selected, detail, error } }) {
  const holding = detail.data?.holdings.find((item) => item.instrumentId === instrumentId);
  const quantity = detail.data && `${formatQuantity(holding?.quantity ?? 0)} adet`;

  return (
    <Fact
      name={selected?.leagueName ? `${selected.leagueName} portföyünde` : 'Kişisel portföyünde'}
      testid="instrument-holding"
    >
      {error || detail.error ? 'Okunamadı' : quantity}
    </Fact>
  );
}

function InstrumentNotFound() {
  return (
    <RecordNotFound
      title="Varlık bulunamadı"
      back={{ to: '/piyasalar', text: 'Piyasalara dön', testid: 'back-to-markets' }}
      testid="instrument-not-found"
    />
  );
}
