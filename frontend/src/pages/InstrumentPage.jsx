// P-11.5 – Varlık detayı: fiyat, piyasa saatleri ve fiyat grafiği (FR-MKT-04, 05)
import { useState } from 'react';
import { Link, useLocation, useParams } from 'react-router';
import { getInstrument, getPrices } from '../api/instruments.js';
import { getMarkets } from '../api/markets.js';
import { getPortfolio, getPortfolios } from '../api/portfolios.js';
import Badge from '../components/Badge.jsx';
import Can from '../components/Can.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Icon from '../components/Icon.jsx';
import Loading from '../components/Loading.jsx';
import Money from '../components/Money.jsx';
import PageHeader from '../components/PageHeader.jsx';
import PriceChart from '../components/PriceChart.jsx';
import RefreshError from '../components/RefreshError.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatMarketHours, formatPrice, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { usePageTitle } from '../lib/usePageTitle.js';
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

  if (instrument.loading) return <Loading />;
  if (!instrument.data) {
    // 400: adresteki id sayı değil. Kullanıcı için ikisi de "böyle bir varlık yok" demektir.
    if ([400, 404].includes(instrument.error.status)) return <InstrumentNotFound />;
    return <ErrorView error={instrument.error} onRetry={instrument.reload} />;
  }

  const { data } = instrument;
  return (
    <>
      <InstrumentHeader instrument={data} markets={markets.data} />
      {instrument.error && <RefreshError />}
      <PriceHistory instrument={data} />
      <dl className="instrument-facts">
        <div>
          <dt>Sektör</dt>
          <dd data-testid="instrument-sector">{data.sectorName}</dd>
        </div>
        <Can permission="PORTFOLIO_READ">
          <PersonalHolding instrumentId={data.id} />
        </Can>
      </dl>
    </>
  );
}

function InstrumentHeader({ instrument, markets }) {
  usePageTitle(instrument.symbol);
  // Listeden gelindiyse süzgeçleri taşır, başka yerden gelindiyse boştur.
  const from = useLocation().state?.from ?? '';

  return (
    <header className="instrument-header">
      <Link to={`/piyasalar${from}`} data-testid="back-to-markets">
        <Icon name="back" />
        Piyasalar
      </Link>
      <div className="instrument-name">
        <h1 data-testid="instrument-symbol">{instrument.symbol}</h1>
        {!instrument.active && <Badge data-testid="instrument-passive">Pasif</Badge>}
        <p>{instrument.name}</p>
      </div>
      <div className="instrument-now">
        <Money text={formatPrice(instrument.currentPrice)} data-testid="instrument-price" />
        {markets && (
          <MarketStatus
            code={instrument.marketCode}
            market={markets.find(({ code }) => code === instrument.marketCode)}
          />
        )}
      </div>
    </header>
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

function PersonalHolding({ instrumentId }) {
  const { data, error } = useApi(async () => {
    const portfolios = await getPortfolios();
    const personal = portfolios.find(({ leagueId }) => leagueId === null); // ligi olmayan portföy kişiseldir
    const { holdings } = await getPortfolio(personal.id);
    return holdings.find((holding) => holding.instrumentId === instrumentId)?.quantity ?? 0;
  }, [instrumentId]);

  return (
    <div>
      <dt>Kişisel portföyünde</dt>
      <dd data-testid="instrument-holding">
        {data !== undefined && `${formatQuantity(data)} adet`}
        {error && 'Okunamadı'}
      </dd>
    </div>
  );
}

function InstrumentNotFound() {
  return (
    <div data-testid="instrument-not-found">
      <PageHeader title="Varlık bulunamadı" />
      <Link className="button button-primary" to="/piyasalar" data-testid="back-to-markets">
        Piyasalara dön
      </Link>
    </div>
  );
}
