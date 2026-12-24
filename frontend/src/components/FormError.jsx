// P-11.3 – Formun altındaki kırmızı kutu: tek bir alana ait olmayan hata
import Icon from './Icon.jsx';
import './FormError.css';

export default function FormError({ message, testid }) {
  if (!message) return null;

  return (
    <p className="form-error" role="alert" data-testid={testid}>
      <Icon name="warning" size={20} />
      {message}
    </p>
  );
}
