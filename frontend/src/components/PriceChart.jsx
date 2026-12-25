// P-11.5 – Fiyat grafiği (Recharts). Kütüphane büyüktür: bu dosyayı sadece ayrıca indirilen sayfalar kullanır (router.jsx).
import { CartesianGrid, Line, LineChart, Tooltip, XAxis, YAxis } from 'recharts';
import { formatAxisPrice, formatPrice, formatShortDateTime } from '../lib/format.js';
import './PriceChart.css';

const AXIS_TEXT = { fill: 'var(--color-text-soft)' }; // CSS'ten verilemez, kütüphane rengi satır içi yazar

// prices: eskiden yeniye [{ price, recordedAt }], en az bir kayıt
export default function PriceChart({ symbol, prices }) {
  const values = prices.map(({ price }) => price);
  const lowest = Math.min(...values);
  const highest = Math.max(...values);
  const summary =
    `${symbol} fiyat grafiği, son ${prices.length} kayıt, ` +
    `en düşük ${formatPrice(lowest)}, en yüksek ${formatPrice(highest)}`;
  // Fiyat hiç değişmediyse (kapalı piyasa, tek kayıt) eksene sadece o fiyat yazılır. Yoksa kütüphane
  // çevresine tam sayılar koyar ve ucuz varlıkta eksen eksi fiyata iner.
  const flat = lowest === highest;

  return (
    <div data-testid="price-chart">
      {/* 5 sn'de bir yenilenir, her seferinde baştan çizilme animasyonu oynamasın */}
      <LineChart className="price-chart" responsive data={prices} title={summary} margin={{ top: 8, bottom: 0 }}>
        <CartesianGrid vertical={false} stroke="var(--color-line)" />
        <XAxis
          dataKey="recordedAt"
          height="auto"
          tickFormatter={formatShortDateTime}
          interval="preserveStartEnd"
          minTickGap={48}
          tickLine={false}
          axisLine={false}
          tick={AXIS_TEXT}
          tickMargin={8}
        />
        <YAxis
          orientation="right"
          width="auto"
          domain={flat ? [lowest * 0.99, lowest * 1.01] : ['auto', 'auto']}
          ticks={flat ? [lowest] : undefined}
          tickFormatter={formatAxisPrice}
          tick={AXIS_TEXT}
          tickLine={false}
          axisLine={false}
        />
        <Tooltip content={<PriceTooltip />} cursor={{ stroke: 'var(--color-text)' }} isAnimationActive={false} />
        <Line
          type="linear"
          dataKey="price"
          stroke="var(--color-primary)"
          strokeWidth={2.5}
          strokeLinejoin="round"
          dot={<LastDot lastIndex={prices.length - 1} />}
          activeDot={{ r: 6, fill: 'var(--color-accent)', stroke: 'var(--color-text)', strokeWidth: 2 }}
          isAnimationActive={false}
        />
      </LineChart>
    </div>
  );
}

// Üstüne gelinen (ya da klavyeyle seçilen) kaydın fiyatı ve zamanı
function PriceTooltip({ active, payload }) {
  if (!active || !payload?.length) return null;
  const { price, recordedAt } = payload[0].payload;

  return (
    <p className="price-tooltip">
      <strong>{formatPrice(price)}</strong>
      {formatShortDateTime(recordedAt)}
    </p>
  );
}

// Çizginin sonu işaretlenir. Tek kayıt varken çizgi oluşmaz, o kayıt da böyle görünür.
function LastDot({ cx, cy, index, lastIndex }) {
  if (index !== lastIndex) return null;
  return <circle cx={cx} cy={cy} r={4.5} fill="var(--color-primary)" stroke="var(--color-surface)" strokeWidth={2} />;
}
