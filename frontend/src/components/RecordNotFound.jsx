// P-11.8, P-11.11 – ortak oldu. Adresteki kayıt yok ya da silinmiş
import { Link } from 'react-router';
import PageHeader from './PageHeader.jsx';

// back: { to, text, testid }
export default function RecordNotFound({ title, back, testid }) {
  return (
    <div data-testid={testid}>
      <PageHeader title={title} />
      <Link className="button button-primary" to={back.to} data-testid={back.testid}>
        {back.text}
      </Link>
    </div>
  );
}
