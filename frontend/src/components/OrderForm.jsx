// P-11.6 – Emir formu: yön, portföy, adet, yaklaşık tutar (FR-TRD-01, 05, 07, 08, 10, 25, 26)
import { useState } from 'react';
import { Link } from 'react-router';
import { ApiException } from '../api/client.js';
import { createOrder } from '../api/orders.js';
import {
  formatCommissionRate,
  formatMoney,
  formatPrice,
  formatQuantity,
  parseQuantity,
} from '../lib/format.js';
import { label } from '../lib/labels.js';
import { useForm } from '../lib/useForm.js';
import { portfolioName } from '../lib/usePortfolioChoice.js';
import Button from './Button.jsx';
import Field from './Field.jsx';
import FormError from './FormError.jsx';
import Money from './Money.jsx';
import QuantityField from './QuantityField.jsx';
import Tabs from './Tabs.jsx';
import { useToast } from './Toast.jsx';

const SIDES = [
  { value: 'BUY', text: label('side', 'BUY'), testid: 'order-side-buy' },
  { value: 'SELL', text: label('side', 'SELL'), testid: 'order-side-sell' },
];

// portfolio: useOrderPortfolio'nun cevabı. onSent(emir): backend emri kabul etti (gerçekleşti ya da kuyruğa girdi).
export default function OrderForm({ instrument, market, portfolio, onSent }) {
  const showToast = useToast();
  const { portfolios, selected, choose, detail } = portfolio;
  const [recorded, setRecorded] = useState(false); // hataya rağmen emir listesine yazılmış olabilir mi

  // Okunamadıysa eski sayı gösterilmez, satışta sınır olarak da kullanılmaz: kararı backend verir.
  const current = detail.error ? undefined : detail.data;
  const holding = current?.holdings.find(({ instrumentId }) => instrumentId === instrument.id);
  const sellable = current && (holding?.availableQuantity ?? 0);

  const form = useForm({
    initialValues: { side: 'BUY', quantity: '1' },
    validate({ side, quantity }) {
      const number = parseQuantity(quantity);
      if (!(number >= 1)) return { quantity: 'Adet en az 1 olan bir tam sayı olmalı' };
      // Alımda nakde bakılmaz: gerçekleşme fiyatını ve komisyonu backend bilir.
      if (side === 'BUY' || sellable === undefined || number <= sellable) return {};
      if (sellable === 0) return { quantity: `Bu portföyde satabileceğin ${instrument.symbol} yok` };
      return { quantity: `En fazla ${formatQuantity(sellable)} adet satabilirsin` };
    },
    async submit({ side, quantity }) {
      choose(selected.id); // emirden sonra açılan Portföy ve Emirlerim bu portföyü göstersin
      try {
        const order = await createOrder({
          portfolioId: selected.id,
          instrumentId: instrument.id,
          side,
          type: 'MARKET',
          quantity: parseQuantity(quantity),
        });
        onSent(order);
      } catch (error) {
        // Reddedilen emir de nedeniyle listeye yazılır. Cevap gelmediyse emrin alınıp alınmadığı oradan anlaşılır.
        setRecorded([422, 0].includes(error.status));
        // Yetki alındıysa form ekrandan kalkar, formun içine yazılan mesaj okunamazdı.
        if (error.status !== 403) throw error.status === 0 ? unknownResult(side) : error;
        showToast(error.message);
      } finally {
        detail.reload();
      }
    },
  });
  const { side, quantity } = form.values;
  const selling = side === 'SELL';

  // Önceki denemenin hatası, değişen formun yanında kalmasın.
  function change(name, value) {
    form.clearErrors();
    form.setValue(name, value);
  }

  function changePortfolio(event) {
    form.clearErrors();
    choose(Number(event.target.value));
  }

  return (
    <form className="order-form" onSubmit={form.onSubmit} noValidate>
      <Tabs
        look="box"
        label="İşlem yönü"
        options={SIDES}
        value={side}
        onChange={(value) => change('side', value)}
      />
      {!market.open && (
        <p className="order-queue-note" data-testid="order-queue-note">
          <strong>Emrin kuyruğa alınır.</strong> Piyasa açılınca açılış fiyatından gerçekleşir, şimdiki fiyattan
          değil. O zamana kadar {selling ? 'satacağın adet' : 'tutar'} bloke edilir.
        </p>
      )}
      <Field
        label="Portföy"
        options={portfolios.map((item) => ({ value: item.id, text: portfolioName(item) }))}
        value={selected.id}
        onChange={changePortfolio}
        data-testid="order-portfolio"
      />
      <div>
        <QuantityField
          label="Kaç adet?"
          {...form.field('quantity')}
          onChange={(value) => change('quantity', value)}
          enterKeyHint="send" // telefon klavyesindeki tuş "Gönder" yazar: basınca emrin gideceği belli olur
          data-testid="order-quantity"
        />
        <div className="order-available">
          <span data-testid="order-available">
            {selling ? 'Kullanılabilir adet' : 'Kullanılabilir nakit'}
            {detail.error && ' okunamadı'}
            {current && `: ${selling ? formatQuantity(sellable) : formatMoney(current.availableCash)}`}
          </span>
          {selling && sellable > 0 && (
            <button
              type="button"
              data-testid="order-sell-all"
              onClick={() => change('quantity', String(sellable))}
            >
              Tümünü sat
            </button>
          )}
        </div>
      </div>
      <div className="order-total">
        <p>
          Yaklaşık tutar
          <Money
            text={formatMoney((parseQuantity(quantity) || 0) * instrument.currentPrice)}
            data-testid="order-total"
          />
        </p>
        <small>
          Son fiyat {formatPrice(instrument.currentPrice)}, komisyon hariç. {market.code} komisyonu{' '}
          {formatCommissionRate(market.commissionRate)}.
        </small>
      </div>
      <FormError message={form.formError} testid="order-error">
        {recorded && (
          <Link to="/emirler" data-testid="go-orders">
            Emirlerim'de gör
          </Link>
        )}
      </FormError>
      <Button type="submit" busy={form.busy} data-testid="order-submit">
        {submitText(form.busy, market.open)}
      </Button>
    </form>
  );
}

// İstek sunucuya ulaşmış, sadece cevabı kaybolmuş olabilir. Hemen yeniden gönderilirse iki emir olur.
function unknownResult(side) {
  const available = side === 'BUY' ? 'nakdine' : 'adedine';
  return new ApiException(
    0,
    null,
    `Sunucudan cevap gelmedi, emrin alınmış olabilir. Yeniden göndermeden önce kullanılabilir ${available} bak.`,
  );
}

function submitText(busy, open) {
  if (busy) return 'Gönderiliyor';
  return open ? 'Emri gönder' : 'Emri kuyruğa gönder';
}
