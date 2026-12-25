// P-11.7 – Kâr yeşil, zarar kırmızı. İşaret metnin içindedir, anlam sadece renge kalmaz.
import './Profit.css';

// value: rengi belirleyen sayı. children: ekranda yazan metin
export default function Profit({ value, children, ...rest }) {
  return (
    <span className={colorOf(value)} {...rest}>
      {children}
    </span>
  );
}

function colorOf(value) {
  if (value > 0) return 'profit';
  if (value < 0) return 'loss';
  return undefined;
}
