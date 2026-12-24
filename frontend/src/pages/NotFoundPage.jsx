// P-11.3 – Bilinmeyen adres
import { Link } from 'react-router';
import PageHeader from '../components/PageHeader.jsx';

export default function NotFoundPage() {
  return (
    <>
      <PageHeader title="Sayfa bulunamadı" />
      <p>
        Bu adreste bir sayfa yok.{' '}
        <Link className="text-link" to="/" data-testid="go-home">
          Ana sayfaya dön
        </Link>
      </p>
    </>
  );
}
