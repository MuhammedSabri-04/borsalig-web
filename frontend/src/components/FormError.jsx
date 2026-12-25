// P-11.3 – Formun altındaki kırmızı kutu: tek bir alana ait olmayan hata
import Icon from './Icon.jsx';
import './FormError.css';

// children: mesajın altında, hatanın ayrıntısına giden bağlantı
export default function FormError({ message, testid, children }) {
  if (!message) return null;

  return (
    <div className="form-error" role="alert">
      <Icon name="warning" size={20} />
      <div>
        <p data-testid={testid}>{message}</p>
        {children}
      </div>
    </div>
  );
}
