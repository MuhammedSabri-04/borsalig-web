// P-11.11 – Özet rapor: dört sayı, bugün en çok işlem gören varlıklar ve hacmin piyasalara dağılımı (FR-RPT-01)
import { Bar, BarChart, Pie, PieChart, XAxis, YAxis } from 'recharts';
import { getReport } from '../api/reports.js';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Loading from '../components/Loading.jsx';
import Money from '../components/Money.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RefreshError from '../components/RefreshError.jsx';
import { formatMoney, formatQuantity, formatShare } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import './ReportsPage.css';

export default function ReportsPage() {
  const { data, error, loading, reload } = useApi(getReport, [], { interval: 60_000 });

  return (
    <>
      <PageHeader title="Raporlar" />
      {loading && <Loading rows={8} />}
      {!data && error && <ErrorView error={error} onRetry={reload} />}
      {data && error && <RefreshError>Rapor yenilenemiyor. Son okunan hâlini görüyorsun.</RefreshError>}
      {data && <Report report={data} />}
    </>
  );
}

function Report({ report }) {
  const { userCount, activeLeagueCount, todayTradeCount, todayVolume, topInstruments, volumeByMarket } = report;

  return (
    <>
      <dl className="report-numbers">
        <Figure name="Aktif kullanıcı" value={formatQuantity(userCount)} testid="report-users" />
        <Figure name="Devam eden lig" value={formatQuantity(activeLeagueCount)} testid="report-leagues" />
        <Figure name="Bugünkü işlem" value={formatQuantity(todayTradeCount)} testid="report-trades" />
        <Figure name="Bugünkü hacim" value={<Money text={formatMoney(todayVolume)} />} testid="report-volume" />
      </dl>
      {todayTradeCount === 0 ? (
        <div data-testid="report-empty">
          <EmptyState title="Bugün henüz işlem yok" />
        </div>
      ) : (
        <div className="report-charts">
          <section>
            <h2>Bugün en çok işlem gören varlıklar</h2>
            <TopInstruments instruments={topInstruments} />
          </section>
          <section>
            <h2>Bugünkü hacmin piyasalara dağılımı</h2>
            <VolumeByMarket markets={volumeByMarket} total={todayVolume} />
          </section>
        </div>
      )}
    </>
  );
}

function Figure({ name, value, testid }) {
  return (
    <div>
      <dt>{name}</dt>
      <dd data-testid={testid}>{value}</dd>
    </div>
  );
}

const NO_MARGIN = { top: 0, right: 0, bottom: 0, left: 0 };

// Her çubuğun adı ve sayısı yanında yazar: ayrıca eksen, açıklama ya da üstüne gelince açılan kutu gerekmez.
function TopInstruments({ instruments }) {
  const summary = instruments.map(({ symbol, tradeCount }) => `${symbol} ${formatQuantity(tradeCount)} işlem`);

  return (
    <div data-testid="report-top">
      <BarChart
        className="report-bars"
        responsive
        layout="vertical"
        data={instruments}
        style={{ height: `${instruments.length * 2.75}rem` }}
        margin={NO_MARGIN}
        role="img"
        accessibilityLayer={false}
        title={`Bugün en çok işlem gören varlıklar: ${summary.join(', ')}`}
      >
        <XAxis type="number" hide />
        <YAxis
          type="category"
          dataKey="symbol"
          width="auto"
          interval={0}
          tick={{ fill: 'var(--color-text)' }}
          tickLine={false}
          axisLine={false}
        />
        <YAxis
          yAxisId="count"
          orientation="right"
          type="category"
          dataKey="tradeCount"
          width="auto"
          interval={0}
          tick={{ fill: 'var(--color-text)' }}
          tickFormatter={formatQuantity}
          tickLine={false}
          axisLine={false}
        />
        <Bar
          dataKey="tradeCount"
          barSize={24}
          radius={[0, 4, 4, 0]}
          fill="var(--color-primary)"
          isAnimationActive={false}
        />
      </BarChart>
    </div>
  );
}

// Renk piyasanındır, sırası değişse de rengi değişmez. Ad, yüzde ve tutar yanında yazar.
function VolumeByMarket({ markets, total }) {
  const slices = markets
    .toSorted((one, other) => other.volume - one.volume)
    .map((market) => ({ ...market, fill: `var(--color-market-${market.marketCode}, var(--color-market-other))` }));

  return (
    <div className="report-volume">
      <PieChart className="report-pie" responsive margin={NO_MARGIN} aria-hidden="true" accessibilityLayer={false}>
        <Pie
          data={slices}
          dataKey="volume"
          nameKey="marketCode"
          outerRadius="100%"
          startAngle={90}
          endAngle={-270}
          stroke="var(--color-surface)"
          strokeWidth={slices.length > 1 ? 2 : 0}
          rootTabIndex={-1}
          isAnimationActive={false}
        />
      </PieChart>
      <ul>
        {slices.map(({ marketCode, volume, fill }) => (
          <li key={marketCode} data-testid={`report-volume-${marketCode}`}>
            <span className="report-swatch" style={{ background: fill }} />
            <strong>
              {marketCode}, {formatShare(volume, total)}
            </strong>
            <span>{formatMoney(volume)}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}
