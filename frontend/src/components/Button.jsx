// P-11.2 – Buton: primary (dolu), secondary (çerçeveli), danger (kırmızı çerçeveli)
import './Button.css';

// busy: istek sürüyor. Buton kapanır, aynı istek iki kez gitmez.
export default function Button({ variant = 'primary', type = 'button', busy = false, disabled, children, ...rest }) {
  return (
    <button
      type={type}
      className={`button button-${variant}`}
      disabled={busy || disabled}
      aria-busy={busy}
      {...rest}
    >
      {busy && (
        <span className="button-mark" aria-hidden="true">
          <i />
          <i />
          <i />
        </span>
      )}
      {children}
    </button>
  );
}
