// P-11.5 – Sayfalama: önceki, "Sayfa 2 / 3", sonraki. Tek sayfa varsa görünmez.
import Button from './Button.jsx';
import './Pagination.css';

// page 1'den başlar
export default function Pagination({ page, totalPages, onChange }) {
  if (totalPages <= 1) return null;

  return (
    <nav className="pagination" aria-label="Sayfalar">
      <Button variant="secondary" disabled={page <= 1} data-testid="page-prev" onClick={() => onChange(page - 1)}>
        Önceki
      </Button>
      <span data-testid="page-status">
        Sayfa {page} / {totalPages}
      </span>
      <Button
        variant="secondary"
        disabled={page >= totalPages}
        data-testid="page-next"
        onClick={() => onChange(page + 1)}
      >
        Sonraki
      </Button>
    </nav>
  );
}
