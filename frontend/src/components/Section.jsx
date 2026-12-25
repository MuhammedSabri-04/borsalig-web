// P-11.9 – Sayfanın bir bölümü: başlık, ilgili sayfanın bağlantısı, kendi yükleniyor ve hata hâli
import { useId } from 'react';
import Button from './Button.jsx';
import Loading from './Loading.jsx';
import './Section.css';

// action: başlığın sağındaki bağlantı. Kalanı SectionBody'ye gider.
export default function Section({ title, action, className = '', testid, ...body }) {
  const id = useId();

  return (
    <section className={`section ${className}`} aria-labelledby={id} data-testid={testid}>
      <div className="section-head">
        <h2 id={id}>{title}</h2>
        {action}
      </div>
      <SectionBody testid={testid} {...body} />
    </section>
  );
}

// Bir bölümün verisi okunamazsa sadece o bölümde yazar, sayfanın kalanı çalışır.
// source: useApi'nin cevabı. children(veri): içerik. rows: yüklenirken görünen gri satır sayısı.
export function SectionBody({ source, rows, testid, children }) {
  const { data, error, reload } = source;

  if (data === undefined && !error) return <Loading rows={rows} />;
  if (data === undefined) {
    return (
      <div className="section-error" role="status">
        <p data-testid={`${testid}-error`}>{error.message}</p>
        <Button variant="secondary" data-testid={`${testid}-retry`} onClick={() => reload()}>
          Tekrar dene
        </Button>
      </div>
    );
  }
  return (
    <>
      {error && (
        <p className="section-stale" role="status" data-testid={`${testid}-stale`}>
          Yenilenemiyor, son okunan hâlini görüyorsun.
        </p>
      )}
      {children(data)}
    </>
  );
}
