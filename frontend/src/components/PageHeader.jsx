// P-11.3 – Sayfa başlığı. children: başlığın sağındaki butonlar
import { usePageTitle } from '../lib/usePageTitle.js';
import './PageHeader.css';

export default function PageHeader({ title, children }) {
  usePageTitle(title);

  return (
    <header className="page-header">
      <h1>{title}</h1>
      {children}
    </header>
  );
}
