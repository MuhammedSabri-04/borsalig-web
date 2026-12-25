// P-11.10, P-11.12 – ortak oldu. Birkaç seçenekten biri, açıklamalarıyla: rol, alarm koşulu, takip listesi
import { useId } from 'react';
import './RadioGroup.css';

// options: [{ value, text, note, disabled, testid }], note ve disabled isteğe bağlı
// form.field('role') doğrudan verilebilir: name, value, error, onChange
export default function RadioGroup({ legend, name, options, value, error, errorTestid, onChange }) {
  const errorId = useId();

  return (
    <fieldset className="radio-group">
      <legend>{legend}</legend>
      {options.map((option) => (
        <label key={option.value}>
          <input
            type="radio"
            name={name}
            value={option.value}
            checked={option.value === value}
            disabled={option.disabled}
            aria-describedby={error && errorId}
            data-testid={option.testid}
            onChange={onChange}
          />
          <span>
            {option.text}
            {option.note && <small>{option.note}</small>}
          </span>
        </label>
      ))}
      {error && (
        <p id={errorId} className="field-error" data-testid={errorTestid}>
          {error}
        </p>
      )}
    </fieldset>
  );
}
