// P-11.8, P-11.11 – ortak oldu. Satırdaki küçük işlem: altı çizili metin, basılacak alanı 44 px
import './TextButton.css';

// danger: silme gibi geri alınamayan işlem, kırmızı
export default function TextButton({ danger = false, children, ...rest }) {
  return (
    <button type="button" className={danger ? 'text-button text-button-danger' : 'text-button'} {...rest}>
      {children}
    </button>
  );
}
