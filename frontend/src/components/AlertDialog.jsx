// P-11.12 – "Alarm kur" penceresi (FR-ALR-01, 05)
import { useRef } from 'react';
import { createAlert } from '../api/alerts.js';
import { formatPrice, parseAmount } from '../lib/format.js';
import { label } from '../lib/labels.js';
import { useForm } from '../lib/useForm.js';
import './AlertDialog.css';
import Dialog from './Dialog.jsx';
import Field from './Field.jsx';
import Form from './Form.jsx';
import RadioGroup from './RadioGroup.jsx';
import { useToast } from './Toast.jsx';

const CONDITIONS = ['ABOVE', 'BELOW'].map((value) => ({
  value,
  text: label('alertCondition', value),
  testid: `alert-condition-${value}`,
}));

export default function AlertDialog({ instrument, market, onClose }) {
  const showToast = useToast();
  const dialog = useRef(null);

  const form = useForm({
    initialValues: { condition: 'ABOVE', targetPrice: '' },
    validate: ({ targetPrice }) => ({ targetPrice: priceError(parseAmount(targetPrice)) }),
    submit: async ({ condition, targetPrice }) => {
      await createAlert({ instrumentId: instrument.id, condition, targetPrice: parseAmount(targetPrice) });
      dialog.current?.close();
      showToast('Alarm kuruldu');
    },
  });

  return (
    <Dialog ref={dialog} title="Alarm kur" busy={form.busy} onClose={onClose} data-testid="alert-dialog">
      <p className="alert-now">
        <span>
          {instrument.symbol}, {instrument.name}
        </span>
        <strong>{formatPrice(instrument.currentPrice)}</strong>
      </p>
      <Form form={form} submitText="Alarm kur" onCancel={() => dialog.current.close()} testid="alert">
        <RadioGroup legend="Ne olunca haber verelim?" options={CONDITIONS} {...form.field('condition')} />
        <Field
          label="Hedef fiyat (₺)"
          inputMode="decimal"
          autoComplete="off"
          data-testid="alert-price"
          {...form.field('targetPrice')}
        />
        <p className="alert-note">
          Fiyat bir sonraki değiştiğinde denetlenir. Alarm bir kez çalar ve bildirimlerine düşer.
          {market && !market.open && ` ${market.code} şu an kapalı, fiyat genelde açılışta değişir.`}
        </p>
      </Form>
    </Dialog>
  );
}

function priceError(price) {
  if (Number.isNaN(price)) return 'Hedef fiyatı rakamla yaz, örneğin 72,50';
  return price < 0.0001 ? 'Hedef fiyat en az 0,0001 olabilir' : undefined;
}
