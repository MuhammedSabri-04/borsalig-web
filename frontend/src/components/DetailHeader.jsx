// P-11.8 – Detay sayfasının petrol başlık bandı: listeye dönüş, solda ad, sağda öne çıkan değer
import { Link } from 'react-router';
import Icon from './Icon.jsx';
import './DetailHeader.css';

// back: { to, text, testid }. children: önce .detail-name, sonra .detail-now
export default function DetailHeader({ back, children }) {
  return (
    <header className="detail-header">
      <Link to={back.to} data-testid={back.testid}>
        <Icon name="back" />
        {back.text}
      </Link>
      {children}
    </header>
  );
}
