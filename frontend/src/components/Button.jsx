// P-11.2 – Buton: primary (dolu), secondary (çerçeveli), danger (kırmızı çerçeveli)
import './Button.css';

// busy: istek sürüyor, yeni tıklama yok sayılır. disabled yerine aria-disabled yazılır: tarayıcı kapanan butondan
// klavye odağını alır, kullanıcı formda yerini kaybederdi.
export default function Button({ variant = 'primary', type = 'button', busy = false, onClick, children, ...rest }) {
  return (
    <button
      type={type}
      className={`button button-${variant}`}
      aria-disabled={busy}
      onClick={busy ? undefined : onClick}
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
