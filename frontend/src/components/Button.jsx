// P-11.2 – Buton: primary (dolu), secondary (çerçeveli), danger (kırmızı çerçeveli)
import './Button.css';

// busy: istek sürüyor, disabled: şu an yapılamaz (son sayfada "Sonraki"). İkisinde de tıklama yok sayılır.
// Tarayıcının disabled'ı yerine aria-disabled yazılır: kapanan buton klavye odağını kaybeder, kullanıcı yerini kaybederdi.
export default function Button({
  variant = 'primary',
  type = 'button',
  busy = false,
  disabled = false,
  onClick,
  children,
  ...rest
}) {
  const off = busy || disabled;

  return (
    <button
      type={type}
      className={`button button-${variant}`}
      aria-disabled={off}
      onClick={off ? undefined : onClick}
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
