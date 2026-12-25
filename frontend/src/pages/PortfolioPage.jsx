// P-11.7 – Portföy: toplam varlık, hesap özeti ve pozisyonlar (FR-PRT-02, 03, 04, 05)
import { Link } from 'react-router';
import { getPortfolio } from '../api/portfolios.js';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import LivePrice from '../components/LivePrice.jsx';
import Loading from '../components/Loading.jsx';
import Money from '../components/Money.jsx';
import PageHeader from '../components/PageHeader.jsx';
import PortfolioSelect from '../components/PortfolioSelect.jsx';
import Profit from '../components/Profit.jsx';
import RefreshError from '../components/RefreshError.jsx';
import { formatMoney, formatPercent, formatPrice, formatProfit, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { canTrade, usePortfolioChoice } from '../lib/usePortfolioChoice.js';
import './PortfolioPage.css';

export default function PortfolioPage() {
  const portfolio = usePortfolioChoice();
  const { selected, loading, error, reload } = portfolio;

  return (
    <>
      <PageHeader title="Portföy">
        <PortfolioSelect {...portfolio} />
      </PageHeader>
      {loading && <Loading rows={8} />}
      {!selected && error && <ErrorView error={error} onRetry={reload} />}
      {selected && <PortfolioDetail portfolio={selected} />}
    </>
  );
}

function PortfolioDetail({ portfolio }) {
  const detail = useApi(() => getPortfolio(portfolio.id), [portfolio.id], { interval: 5_000, keepPrevious: true });
  const { data, error, loading, stale, reload } = detail;

  if (loading) return <Loading rows={8} />;
  if (!data) return <ErrorView error={error} onRetry={reload} />;

  return (
    <>
      {error && <RefreshError>Değerler yenilenemiyor. Son okunan değerleri görüyorsun.</RefreshError>}
      <Summary portfolio={portfolio} detail={data} stale={stale} />
      {data.holdings.length > 0 ? (
        <DataTable
          name="holdings"
          label="Pozisyonlar"
          columns={HOLDING_COLUMNS}
          rows={data.holdings}
          rowTestid={(holding) => `holding-row-${holding.symbol}`}
          stale={stale}
        />
      ) : (
        <NoHoldings tradable={canTrade(portfolio)} />
      )}
    </>
  );
}

// Sayılar birbirini tamamlar: toplam varlık = hisse değeri + nakit, nakit = bloke + kullanılabilir nakit.
// Hepsi cevaptan okunur, burada toplanmaz (B11).
function Summary({ portfolio, detail, stale }) {
  return (
    <section className="portfolio-summary" aria-label="Hesap özeti" aria-busy={stale}>
      <div className="portfolio-total">
        <p className="portfolio-soft">Toplam varlık</p>
        <Money text={formatMoney(detail.totalValue)} data-testid="portfolio-total" />
        <p>
          <strong data-testid="portfolio-profit">{profitText(detail.profitLoss)}</strong>
          <span className="portfolio-soft">
            Başlangıç bakiyesi{' '}
            <span data-testid="portfolio-starting-balance">{formatMoney(detail.startingBalance)}</span>
          </span>
        </p>
        {!canTrade(portfolio) && (
          <p className="portfolio-soft" data-testid="portfolio-note">
            {blockedText(portfolio)}
          </p>
        )}
      </div>
      <dl className="portfolio-parts">
        <div>
          <dt>Hisse değeri</dt>
          <dd data-testid="portfolio-holdings-value">{formatMoney(detail.holdingsValue)}</dd>
        </div>
        <div>
          <dt>Nakit</dt>
          <dd data-testid="portfolio-cash">{formatMoney(detail.cashBalance)}</dd>
        </div>
        <div className="portfolio-cash-part">
          <dt>Bloke</dt>
          <dd data-testid="portfolio-reserved-cash">{formatMoney(detail.reservedCash)}</dd>
        </div>
        <div className="portfolio-cash-part">
          <dt>Kullanılabilir nakit</dt>
          <dd data-testid="portfolio-available-cash">{formatMoney(detail.availableCash)}</dd>
        </div>
      </dl>
    </section>
  );
}

// Petrol zeminde yeşil ve kırmızı okunmaz, yönü kelime söyler: "Kâr +976,02 ₺" · "Zarar −689,80 ₺"
function profitText(value) {
  const name = value > 0 ? 'Kâr' : 'Zarar';
  return `${value === 0 ? 'Kâr/zarar' : name} ${formatProfit(value)}`;
}

// Bu portföyle neden emir verilemediği
function blockedText({ leagueStatus, leftAt }) {
  if (leftAt) return 'Bu ligden ayrıldın, bu portföyle emir verilemez.';
  if (leagueStatus === 'PENDING') return 'Lig henüz başlamadı. Başlayınca bu portföyle emir verebilirsin.';
  return (
    'Lig bitti, bu portföyle emir verilemez. Buradaki değer fiyatlarla değişmeye devam eder, ' +
    'lig sonucun sıralamada sabittir.'
  );
}

const HOLDING_COLUMNS = [
  {
    name: 'symbol',
    title: 'Varlık',
    cell: ({ instrumentId, symbol, name }) => (
      <>
        <Link className="row-link" to={`/varliklar/${instrumentId}`} data-testid={`holding-link-${symbol}`}>
          {symbol}
        </Link>
        <small>{name}</small>
      </>
    ),
  },
  {
    name: 'quantity',
    title: 'Adet',
    number: true,
    cell: ({ symbol, quantity, reservedQuantity }) => (
      <>
        <span data-testid={`holding-quantity-${symbol}`}>{formatQuantity(quantity)}</span>
        <span className="cell-label"> adet{reservedQuantity > 0 && ', '}</span>
        {reservedQuantity > 0 && <small>{formatQuantity(reservedQuantity)} bloke</small>}
      </>
    ),
  },
  {
    name: 'cost',
    title: 'Ortalama maliyet',
    number: true,
    cell: ({ avgCost }) => (
      <>
        <span className="cell-label">Maliyet </span>
        {formatPrice(avgCost)}
      </>
    ),
  },
  {
    name: 'price',
    title: 'Güncel fiyat',
    number: true,
    cell: ({ currentPrice }) => (
      <>
        <span className="cell-label">Şimdi </span>
        <LivePrice value={currentPrice} />
      </>
    ),
  },
  { name: 'value', title: 'Değer', number: true, cell: ({ marketValue }) => formatMoney(marketValue) },
  {
    name: 'profit',
    title: 'Kâr/zarar',
    number: true,
    cell: ({ profitLoss, profitLossPercent }) => (
      <Profit value={profitLoss}>
        {formatProfit(profitLoss)} <small>{formatPercent(profitLossPercent)}</small>
      </Profit>
    ),
  },
];

function NoHoldings({ tradable }) {
  return (
    <EmptyState title="Bu portföyde pozisyon yok">
      {tradable && (
        <Link className="button button-primary" to="/piyasalar" data-testid="go-markets">
          Piyasalara git
        </Link>
      )}
    </EmptyState>
  );
}
