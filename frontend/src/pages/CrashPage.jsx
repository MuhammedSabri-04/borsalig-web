// P-11.3 – Bir sayfa çizilirken kod hatası çıkarsa. Ayrıntı tarayıcının konsoluna düşer.
import Button from '../components/Button.jsx';
import '../components/ErrorView.css';

export default function CrashPage() {
  return (
    <div className="error-view" role="alert" data-testid="crash">
      <h2>Bir şeyler ters gitti</h2>
      <Button data-testid="reload" onClick={() => window.location.reload()}>
        Sayfayı yenile
      </Button>
    </div>
  );
}
