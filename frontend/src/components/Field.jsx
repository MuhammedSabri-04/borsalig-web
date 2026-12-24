// P-11.3 – Etiketli giriş kutusu: altında ipucu ya da hata, şifrede göster/gizle
import { useId, useState } from 'react';
import Icon from './Icon.jsx';
import './Field.css';

export default function Field({ label, hint, error, type = 'text', ...input }) {
  const id = useId();
  const [passwordVisible, setPasswordVisible] = useState(false);
  const note = error ?? hint;

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="field-box">
        <input
          id={id}
          type={passwordVisible ? 'text' : type}
          aria-invalid={Boolean(error)}
          aria-describedby={note && `${id}-note`}
          {...input}
        />
        {type === 'password' && (
          <button
            type="button"
            className="field-eye"
            aria-label={passwordVisible ? 'Şifreyi gizle' : 'Şifreyi göster'}
            data-testid={`${input['data-testid']}-toggle`}
            onClick={() => setPasswordVisible(!passwordVisible)}
          >
            <Icon name={passwordVisible ? 'eyeOff' : 'eye'} />
          </button>
        )}
      </div>
      {note && (
        <p
          id={`${id}-note`}
          className={error ? 'field-error' : 'field-hint'}
          data-testid={error && `${input['data-testid']}-error`}
        >
          {note}
        </p>
      )}
    </div>
  );
}
