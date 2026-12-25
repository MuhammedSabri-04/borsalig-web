// P-11.5 – Büyük yazılan tutar. ₺ iki yazı tipinde de yok ve başka yazı tipinden iri gelir, bu yüzden ayrı ve küçük çizilir.
import './Money.css';

// text: format.js'ten gelen, ₺ ile biten metin. <Money text={formatPrice(318.4)} />
export default function Money({ text, ...rest }) {
  return (
    <span className="money" {...rest}>
      {text.slice(0, -1)}
      <span>₺</span>
    </span>
  );
}
