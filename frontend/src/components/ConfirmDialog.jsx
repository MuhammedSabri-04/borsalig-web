// P-11.7 – Onay penceresi: geri alınamayan işlemden önce ne olacağını söyler ve sorar
import { useEffect, useId, useRef, useState } from 'react';
import { ApiException } from '../api/client.js';
import Button from './Button.jsx';
import FormError from './FormError.jsx';
import { useToast } from './Toast.jsx';
import './ConfirmDialog.css';

// Tarayıcının kendi dialog elemanıdır: açıkken arkadaki sayfaya geçilmez, kapanınca odak basılan düğmeye döner.
// onConfirm(): işlemi yapar. ApiException fırlatırsa pencere açık kalır ve mesajı yazar. doneText: başarıda kısa mesaj.
// onClose(): pencere kapandı, sayfa bu bileşeni kaldırır.
export default function ConfirmDialog({ title, confirmText, doneText, onConfirm, onClose, children }) {
  const id = useId();
  const showToast = useToast();
  const dialog = useRef(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    // Geliştirme sırasında React bunu iki kez çalıştırır (StrictMode), açık pencere yeniden açılmaz.
    if (!dialog.current.open) dialog.current.showModal();
  }, []);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm();
      dialog.current?.close(); // istek sürerken başka sayfaya geçilmişse pencere artık yoktur
      showToast(doneText);
    } catch (failure) {
      if (!(failure instanceof ApiException)) throw failure;
      setError(failure.message);
      setBusy(false);
      // Chrome ikinci Esc'te pencereyi yine de kapatır, hata o zaman kısa mesaj olur. 401'de giriş sayfası nedenini yazar.
      if (!dialog.current && failure.status !== 401) showToast(failure.message);
    }
  }

  return (
    <dialog
      ref={dialog}
      className="confirm-dialog"
      aria-labelledby={`${id}-title`}
      aria-describedby={`${id}-text`}
      data-testid="confirm-dialog"
      onCancel={(event) => busy && event.preventDefault()} // Esc: istek sürerken kapanmaz, sonucu görülmezdi
      onClose={onClose}
    >
      <h2 id={`${id}-title`}>{title}</h2>
      <div id={`${id}-text`}>{children}</div>
      <FormError message={error} testid="confirm-error" />
      {/* Odak ilk düğmede başlar: Enter'a yanlışlıkla basan işlemi yapmış olmaz. */}
      <div className="confirm-dialog-buttons">
        <Button variant="secondary" disabled={busy} data-testid="confirm-no" onClick={() => dialog.current.close()}>
          Vazgeç
        </Button>
        <Button variant="danger" busy={busy} data-testid="confirm-yes" onClick={confirm}>
          {confirmText}
        </Button>
      </div>
    </dialog>
  );
}
