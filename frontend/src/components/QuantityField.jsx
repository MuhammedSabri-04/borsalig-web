// P-11.6 – Adet kutusu: elle yazılır, − ve + ile birer birer değişir
import { useId } from 'react';
import { parseQuantity } from '../lib/format.js';
import Icon from './Icon.jsx';
import './Field.css';
import './QuantityField.css';

// value: yazılan metin. onChange(metin): kutu ve düğmeler aynı yoldan haber verir.
export default function QuantityField({ label, value, error, onChange, ...input }) {
  const id = useId();
  const testid = input['data-testid'];
  const quantity = parseQuantity(value) || 0; // boş ya da hatalı metinde düğmeler 1'den başlar

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="quantity">
        <button
          type="button"
          aria-label="Bir azalt"
          aria-disabled={quantity === 1}
          data-testid={`${testid}-minus`}
          onClick={() => onChange(String(Math.max(quantity - 1, 1)))}
        >
          <Icon name="minus" size={28} />
        </button>
        <input
          id={id}
          inputMode="numeric"
          autoComplete="off"
          maxLength={13} // en büyük adet 2.147.483.647
          value={value}
          aria-invalid={Boolean(error)}
          aria-describedby={error && `${id}-error`}
          onChange={(event) => onChange(event.target.value)}
          onFocus={(event) => event.target.select()}
          {...input}
        />
        <button
          type="button"
          aria-label="Bir artır"
          data-testid={`${testid}-plus`}
          onClick={() => onChange(String(quantity + 1))}
        >
          <Icon name="plus" size={28} />
        </button>
      </div>
      {error && (
        <p id={`${id}-error`} className="field-error" data-testid={`${testid}-error`}>
          {error}
        </p>
      )}
    </div>
  );
}
