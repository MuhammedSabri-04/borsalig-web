// P-11.10 – Dört rolden birini seçme: kullanıcı ekleme formu ve "Rolü değiştir" penceresi
import { useId } from 'react';
import { ROLES } from '../lib/roles.js';
import './RoleChoice.css';

// form.field('role') doğrudan verilebilir.
export default function RoleChoice({ name, value, error, onChange }) {
  const errorId = useId();

  return (
    <fieldset className="role-choice">
      <legend>Rol</legend>
      {ROLES.map((role) => (
        <label key={role.value}>
          <input
            type="radio"
            name={name}
            value={role.value}
            checked={role.value === value}
            aria-describedby={error && errorId}
            data-testid={`role-option-${role.value}`}
            onChange={onChange}
          />
          <span>
            {role.text}
            <small>{role.note}</small>
          </span>
        </label>
      ))}
      {error && (
        <p id={errorId} className="field-error" data-testid="user-form-role-error">
          {error}
        </p>
      )}
    </fieldset>
  );
}
