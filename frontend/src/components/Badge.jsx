// P-11.5 – Durum rozeti, P-11.7 – rengi
import './Badge.css';

// tone: green, yellow, red. Verilmezse gri.
export default function Badge({ tone = 'gray', children, ...rest }) {
  return (
    <span className={`badge badge-${tone}`} {...rest}>
      {children}
    </span>
  );
}
