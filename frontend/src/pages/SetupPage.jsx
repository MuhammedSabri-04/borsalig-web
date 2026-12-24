// P-11.1 – Geçici sayfa: tema doğru mu, istek backend'e ulaşıyor mu? P-11.3'te kalkar.
import { useEffect, useState } from 'react';
import Logo from '../components/Logo.jsx';
import './SetupPage.css';

const COLORS = [
  ['--color-primary', 'Menü, başlık, ana buton'],
  ['--color-accent', 'Kendi satırın, seçili sekme'],
  ['--color-surface-soft', 'Soluk zemin'],
  ['--color-profit', 'Kâr'],
  ['--color-loss', 'Zarar'],
  ['--color-text-soft', 'İkincil metin'],
];

export default function SetupPage() {
  const [status, setStatus] = useState(null);

  useEffect(() => {
    async function checkBackend() {
      try {
        const response = await fetch('/api/v1/users/me');
        // Gövde okunmazsa tarayıcı isteği bitmemiş sayar, Network sekmesinde "bekliyor" kalır.
        await response.text();
        setStatus(response.status);
      } catch {
        setStatus('cevap yok');
      }
    }
    checkBackend();
  }, []);

  return (
    <>
      <header className="setup-header">
        <Logo />
        <p>Sanal parayla al sat, arkadaşlarını geç.</p>
      </header>

      <main className="setup-main">
        <section>
          <h2>Backend bağlantısı</h2>
          <p className="setup-status" data-testid="backend-status">
            {status === null ? '…' : status}
          </p>
          <p>
            {status === null && 'GET /api/v1/users/me isteğinin cevabı bekleniyor.'}
            {status === 401 && '401 beklenen cevap: istek backend’e ulaştı, ama giriş yapılmadığı için veri vermedi.'}
            {status !== null && status !== 401 && 'Beklenen cevap 401’di. Backend 8080’de çalışıyor mu?'}
          </p>
        </section>

        <section>
          <h2>Renkler</h2>
          <ul className="setup-colors">
            {COLORS.map(([name, use]) => (
              <li key={name}>
                <span style={{ background: `var(${name})` }} />
                <strong>{use}</strong>
                <code>{name}</code>
              </li>
            ))}
          </ul>
        </section>

        <section>
          <h2>Yazı tipi</h2>
          <p className="setup-number">104.285,40</p>
          <p>Işık, ağaç, çiğdem, üzüm, İzmir, gözlük, 1.234,56</p>
        </section>
      </main>
    </>
  );
}
