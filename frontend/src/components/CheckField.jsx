// P-11.11 – Açıklamalı onay kutusu
import './CheckField.css';

export default function CheckField({ label, hint, ...input }) {
  return (
    <label className="check-field">
      <input type="checkbox" {...input} />
      <span>
        {label}
        {hint && <small>{hint}</small>}
      </span>
    </label>
  );
}
