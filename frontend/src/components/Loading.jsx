// P-11.2 – Veri beklenirken, satırların geleceği yerde duran gri kutular
import './Loading.css';

export default function Loading({ rows = 5 }) {
  return (
    <div className="loading" role="status" aria-label="Yükleniyor" data-testid="loading">
      {Array.from({ length: rows }, (_, index) => (
        <span key={index} className="loading-row" />
      ))}
    </div>
  );
}
