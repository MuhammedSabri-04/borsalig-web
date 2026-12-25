// P-11.8 – Adresteki lig yok ya da silinmiş
import RecordNotFound from './RecordNotFound.jsx';

export default function LeagueNotFound() {
  return (
    <RecordNotFound
      title="Lig bulunamadı"
      back={{ to: '/ligler', text: 'Liglere dön', testid: 'back-to-leagues' }}
      testid="league-not-found"
    />
  );
}
