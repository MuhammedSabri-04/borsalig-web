// P-11.2 – Kısa mesaj: sayfanın altında tek satır, birkaç saniye sonra kapanır
import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import './Toast.css';

const VISIBLE_MS = 4000;

const ToastContext = createContext(null);

// Kullanım: const showToast = useToast(); showToast('Emir iptal edildi');
export function useToast() {
  return useContext(ToastContext);
}

export function ToastProvider({ children }) {
  const [toast, setToast] = useState(null);

  // Her çağrı yeni bir nesne koyar: aynı metin tekrar gelse de süre baştan başlar.
  const showToast = useCallback((message) => setToast({ message }), []);

  useEffect(() => {
    if (!toast) return undefined;
    const timer = setTimeout(() => setToast(null), VISIBLE_MS);
    return () => clearTimeout(timer);
  }, [toast]);

  return (
    <ToastContext value={showToast}>
      {children}
      {/* Kutu hep sayfada durur, ekran okuyucular sadece var olan bir bölgedeki değişikliği okur. */}
      <div className="toast-region" role="status">
        {toast && (
          <p className="toast" data-testid="toast">
            {toast.message}
          </p>
        )}
      </div>
    </ToastContext>
  );
}
