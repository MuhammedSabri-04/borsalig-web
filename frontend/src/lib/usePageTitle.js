// P-11.3 – Tarayıcı sekmesinin başlığı
import { useEffect } from 'react';

export function usePageTitle(title) {
  useEffect(() => {
    document.title = `${title} · BorsaLig`;
  }, [title]);
}
