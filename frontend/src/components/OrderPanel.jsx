// P-11.6 – Varlık detayındaki emir bölümü: form, emir gidince yerine sonucu, P-11.7 – sonuçtan portföye ve emirlere geçiş
import { useEffect, useId, useRef, useState } from 'react';
import { Link } from 'react-router';
import { formatDateTime, formatMoney, formatPrice, formatQuantity } from '../lib/format.js';
import { portfolioName } from '../lib/usePortfolioChoice.js';
import Button from './Button.jsx';
import ErrorView from './ErrorView.jsx';
import Icon from './Icon.jsx';
import Loading from './Loading.jsx';
import OrderForm from './OrderForm.jsx';
import './OrderPanel.css';

// markets ve portfolio sayfanın okuduğu verilerdir, aynı istek iki kez gitmesin diye buraya verilir.
// ref: bölümün kendisi. Başlıktaki "Emir ver" düğmesi odağı buraya getirir.
export default function OrderPanel({ instrument, markets, portfolio, ref }) {
  const titleId = useId();
  const [sent, setSent] = useState(null); // { order, portfolio: adı }

  function onSent(order) {
    setSent({ order, portfolio: portfolioName(portfolio.selected) });
    // Piyasa bu arada açılmış ya da kapanmış olabilir: sayfanın başlığı da sonuçla aynı şeyi yazsın.
    markets.reload();
  }

  function startNew() {
    setSent(null);
    ref.current.focus(); // basılan düğme kalktı, klavyeyle gezen yerini kaybetmesin
  }

  return (
    <section className="order" aria-labelledby={titleId} ref={ref} tabIndex={-1}>
      <h2 id={titleId}>Emir ver</h2>
      {sent ? (
        <OrderResult {...sent} onNew={startNew} />
      ) : (
        <OrderEntry instrument={instrument} markets={markets} portfolio={portfolio} onSent={onSent} />
      )}
    </section>
  );
}

// Form ya da formun neden gelmediği
function OrderEntry({ instrument, markets, portfolio, onSent }) {
  const market = markets.data?.find(({ code }) => code === instrument.marketCode);

  if (!instrument.active) return <Unavailable>Bu varlık pasif, emir verilemez.</Unavailable>;
  // Pasif piyasa listede gelmez (FR-MKT-01).
  if (markets.data && !market) return <Unavailable>Bu varlığın piyasası pasif, emir verilemez.</Unavailable>;
  if (market && portfolio.selected) {
    return <OrderForm instrument={instrument} market={market} portfolio={portfolio} onSent={onSent} />;
  }

  const missing = market ? portfolio : markets;
  if (missing.loading) return <Loading rows={4} />;
  if (missing.error) return <ErrorView error={missing.error} onRetry={missing.reload} />;
  return <Unavailable>Emir verebileceğin bir portföyün yok.</Unavailable>;
}

function Unavailable({ children }) {
  return (
    <p className="order-unavailable" data-testid="order-unavailable">
      {children}
    </p>
  );
}

// Buradaki sayıların hepsi backend'in cevabıdır, tarayıcıda hesaplanmaz.
function OrderResult({ order, portfolio, onNew }) {
  const filled = order.status === 'FILLED'; // değilse PENDING: piyasa kapalıydı, emir kuyrukta
  const buying = order.side === 'BUY';
  const amount = `${formatQuantity(order.quantity)} adet ${order.symbol}`;

  // Odak sonuca verilir: ekran okuyucu sonucu okur, telefonda sonuç görünür yere kayar.
  const heading = useRef(null);
  useEffect(() => heading.current.focus(), []);

  return (
    <div data-testid="order-result">
      <div className={filled ? 'order-outcome' : 'order-outcome order-outcome-pending'}>
        <h3 ref={heading} tabIndex={-1}>
          {filled && <Icon name="check" />}
          {filled ? 'Emir gerçekleşti' : 'Emrin kuyruğa alındı'}
        </h3>
        <p>
          {filled
            ? `${amount} ${buying ? 'aldın' : 'sattın'}.`
            : `${amount} ${buying ? 'alım' : 'satım'} emri, piyasa açılınca açılış fiyatından gerçekleşir.`}
        </p>
      </div>
      <dl className="order-facts">
        {filled ? (
          <>
            <Fact name="Fiyat">{formatPrice(order.price)}</Fact>
            <Fact name="Komisyon">{formatMoney(order.commission)}</Fact>
          </>
        ) : (
          <Fact name={buying ? 'Bloke tutar' : 'Bloke adet'}>
            {buying ? formatMoney(order.reservedAmount) : formatQuantity(order.reservedQuantity)}
          </Fact>
        )}
        <Fact name="Portföy">{portfolio}</Fact>
        <Fact name={filled ? 'Gerçekleşme' : 'Verilme'}>
          {formatDateTime(filled ? order.executedAt : order.createdAt)}
        </Fact>
      </dl>
      <div className="order-next">
        <Link className="button button-secondary" to="/emirler" data-testid="go-orders">
          Emirlerim
        </Link>
        <Link className="button button-primary" to="/portfoy" data-testid="go-portfolio">
          Portföye git
        </Link>
        <Button variant="secondary" data-testid="order-new" onClick={onNew}>
          Yeni emir ver
        </Button>
      </div>
    </div>
  );
}

function Fact({ name, children }) {
  return (
    <div>
      <dt>{name}</dt>
      <dd>{children}</dd>
    </div>
  );
}
