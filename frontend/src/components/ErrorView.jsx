// P-11.2 – Veri okunamadığında: ne oldu ve "Tekrar dene"
import Button from './Button.jsx';
import Icon from './Icon.jsx';
import './ErrorView.css';

export default function ErrorView({ error, onRetry }) {
  return (
    <div className="error-view" role="alert" data-testid="error-view">
      <Icon name="warning" size={44} />
      <h2>{error.message}</h2>
      {error.status === 0 && (
        <p>İnternet bağlantını kontrol et. Sunucu uyuyorsa açılması 1–2 dakika sürebilir.</p>
      )}
      <Button data-testid="retry" onClick={() => onRetry()}>
        Tekrar dene
      </Button>
    </div>
  );
}
