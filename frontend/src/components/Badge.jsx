// P-11.5 – Durum rozeti
import './Badge.css';

export default function Badge({ children, ...rest }) {
  return (
    <span className="badge" {...rest}>
      {children}
    </span>
  );
}
