// P-11.5 – Sayfa kendini yenileyemiyorsa: ekrandaki sayılar eski olabilir. Yenileme düzelince kendiliğinden kalkar.
import Icon from './Icon.jsx';
import './RefreshError.css';

export default function RefreshError() {
  return (
    <p className="refresh-error" role="status" data-testid="refresh-error">
      <Icon name="warning" size={20} />
      Fiyatlar yenilenemiyor. Son okunan fiyatları görüyorsun.
    </p>
  );
}
