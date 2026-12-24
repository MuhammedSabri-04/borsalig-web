// P-11.1 – Logo: giderek kısalan üç çubuk (ortadaki kehribar) ve uygulamanın adı
import './Logo.css';

export default function Logo() {
  return (
    <span className="logo">
      <svg className="logo-mark" viewBox="0 0 24 21" aria-hidden="true">
        <rect width="24" height="5" rx="1" />
        <rect className="logo-mark-accent" y="8" width="17.3" height="5" rx="1" />
        <rect y="16" width="10.6" height="5" rx="1" opacity="0.6" />
      </svg>
      BorsaLig
    </span>
  );
}
