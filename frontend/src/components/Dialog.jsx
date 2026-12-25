// P-11.8 – Pencere: onay soruları ve kısa formlar
import { useEffect, useId } from 'react';
import './Dialog.css';

// Tarayıcının kendi dialog elemanıdır: açıkken arkadaki sayfaya geçilmez, kapanınca odak basılan düğmeye döner.
// ref: pencereyi açan bileşen ref.current.close() ile kapatır. busy: istek sürüyor.
// onClose(): pencere kapandı, sayfa bu bileşeni kaldırır.
export default function Dialog({ ref, title, busy = false, onClose, children, ...rest }) {
  const id = useId();

  useEffect(() => {
    // Geliştirme sırasında React bunu iki kez çalıştırır (StrictMode), açık pencere yeniden açılmaz.
    if (!ref.current.open) ref.current.showModal();
    // Tarayıcı odağı ilk seçeneğe koyar. Seçili olan varsa klavyeyle gezen oradan başlasın.
    ref.current.querySelector('input:checked')?.focus();
  }, [ref]);

  return (
    <dialog
      ref={ref}
      className="dialog"
      aria-labelledby={id}
      onCancel={(event) => busy && event.preventDefault()} // Esc: istek sürerken kapanmaz, sonucu görülmezdi
      onClose={onClose}
      {...rest}
    >
      <h2 id={id}>{title}</h2>
      {children}
    </dialog>
  );
}
