// P-11.3 – Ana sayfa. Şimdilik karşılama, bölümleri P-11.9'da gelir.
import { useAuth } from '../auth/AuthContext.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { label } from '../lib/labels.js';

export default function HomePage() {
  const { user } = useAuth();

  return (
    <>
      <PageHeader title={`Hoş geldin, ${user.displayName}`} />
      <p>Rolün: {label('role', user.role)}</p>
    </>
  );
}
