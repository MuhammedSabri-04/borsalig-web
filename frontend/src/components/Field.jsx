// P-11.3 – Etiketli giriş kutusu: altında ipucu ya da hata, şifrede göster/gizle, P-11.6 – seçim kutusu (options),
// P-11.11 – çok satırlı metin (multiline)
import { useId, useState } from 'react';
import Icon from './Icon.jsx';
import Select from './Select.jsx';
import './Field.css';

export default function Field({ label, hint, error, type = 'text', options, multiline = false, ...input }) {
  const id = useId();
  const [passwordVisible, setPasswordVisible] = useState(false);
  const note = error ?? hint;
  const control = {
    id,
    'aria-invalid': Boolean(error),
    'aria-describedby': note && `${id}-note`,
    ...input,
  };

  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className="field-box">
        {options && <Select options={options} {...control} />}
        {multiline && <textarea rows={8} {...control} />}
        {!options && !multiline && <input type={passwordVisible ? 'text' : type} {...control} />}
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
