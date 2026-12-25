// P-11.8 – Adresteki lig yok ya da silinmiş
import { Link } from 'react-router';
import PageHeader from './PageHeader.jsx';

export default function LeagueNotFound() {
  return (
    <div data-testid="league-not-found">
      <PageHeader title="Lig bulunamadı" />
      <Link className="button button-primary" to="/ligler" data-testid="back-to-leagues">
        Liglere dön
      </Link>
    </div>
  );
}
