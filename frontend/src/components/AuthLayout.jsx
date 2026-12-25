// P-11.3 – Giriş ve kayıt sayfalarının ortak düzeni: solda örnek sıralama, sağda form
import { usePageTitle } from '../lib/usePageTitle.js';
import './AuthLayout.css';

export default function AuthLayout({ title, children }) {
  usePageTitle(title);

  return (
    <main className="auth" tabIndex={-1}>
      <section className="auth-panel">
        {/* Sadece süs: uygulamanın ne olduğunu anlatan örnek bir lig sıralaması */}
        <ol className="auth-ranking" aria-hidden="true">
          <li>1</li>
          <li>2</li>
          <li>
            3<span>Sen</span>
          </li>
          <li>4</li>
          <li>5</li>
        </ol>
        <div>
          <h1>BorsaLig</h1>
          <p>Sanal parayla al sat, arkadaşlarını geç.</p>
        </div>
      </section>

      <section className="auth-form">
        <h2>{title}</h2>
        {children}
      </section>
    </main>
  );
}
