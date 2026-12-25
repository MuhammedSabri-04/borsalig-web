// P-11.7 – Onay penceresi: geri alınamayan işlemden önce ne olacağını söyler ve sorar
// P-11.10 – variant, disabled, cancelText
import { useId, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { ApiException } from '../api/client.js';
import Button from './Button.jsx';
import Dialog from './Dialog.jsx';
import FormError from './FormError.jsx';
import { useToast } from './Toast.jsx';

// onConfirm(): işlemi yapar. ApiException fırlatırsa pencere açık kalır ve mesajı yazar. doneText: başarıda kısa mesaj.
// variant: onay düğmesinin rengi, geri alınabilen işlemde 'primary'. disabled: pencerede henüz seçim yapılmadı.
// onClose(): pencere kapandı, sayfa bu bileşeni kaldırır. fallbackFocus: basılan düğme işlemden sonra sayfadan
// kalkarsa odağın gideceği elemanın ref'i.
export default function ConfirmDialog({
  title,
  confirmText,
  cancelText = 'Vazgeç',
  variant = 'danger',
  disabled = false,
  doneText,
  onConfirm,
  onClose,
  fallbackFocus,
  children,
}) {
  const textId = useId();
  const showToast = useToast();
  const dialog = useRef(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm();
      dialog.current?.close(); // istek sürerken başka sayfaya geçilmişse pencere artık yoktur
      if (doneText) showToast(doneText);
    } catch (failure) {
      if (!(failure instanceof ApiException)) throw failure;
      setError(failure.message);
      setBusy(false);
      // Chrome ikinci Esc'te pencereyi yine de kapatır, hata o zaman kısa mesaj olur. 401'de giriş sayfası nedenini yazar.
      if (!dialog.current && failure.status !== 401) showToast(failure.message);
    }
  }

  function close() {
    // Tarayıcı odağı basılan düğmeye geri verir. O düğme kalktıysa klavyeyle gezen yerini kaybetmesin.
    // flushSync: sayfa, odağa bakılmadan önce çizilsin.
    flushSync(onClose);
    if (document.activeElement === document.body) fallbackFocus?.current?.focus({ preventScroll: true });
  }

  return (
    <Dialog
      ref={dialog}
      title={title}
      busy={busy}
      onClose={close}
      aria-describedby={textId}
      data-testid="confirm-dialog"
    >
      <div id={textId}>{children}</div>
      <FormError message={error} testid="confirm-error" />
      {/* Odak ilk düğmede başlar: Enter'a yanlışlıkla basan işlemi yapmış olmaz. */}
      <div className="dialog-buttons">
        <Button variant="secondary" disabled={busy} data-testid="confirm-no" onClick={() => dialog.current.close()}>
          {cancelText}
        </Button>
        <Button variant={variant} disabled={disabled} busy={busy} data-testid="confirm-yes" onClick={confirm}>
          {confirmText}
        </Button>
      </div>
    </Dialog>
  );
}
