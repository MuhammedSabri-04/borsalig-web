// P-11.3 – Form: değerler, alan hataları ve gönderim, P-11.8 – adı farklı alanlar ve onay kutuları,
// P-11.9 – errorFields, reset, P-11.12 – ekrandan kalkmış formun hatası
import { useState } from 'react';
import { ApiException } from '../api/client.js';
import { useToast } from '../components/Toast.jsx';

// validate(values)  hatalı alanların mesajları: { email: 'E-postanı yaz' }. Mesaj yoksa istek gider.
// submit(values)    API isteği. Fırlattığı ApiException ilgili alanın ya da formun altında görünür.
// errorFields       tek bir alanı ilgilendiren HTTP hataları: { 409: 'email' }, "zaten kayıtlı" e-postanın altında görünür
// fieldNames        backend'de adı farklı olan alanlar: { startAt: 'startDate' }
export function useForm({ initialValues, validate, submit, errorFields = {}, fieldNames = {} }) {
  const showToast = useToast();
  const [values, setValues] = useState(initialValues);
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState(null);
  const [busy, setBusy] = useState(false);

  // Kullanıcı düzeltmeye başlayınca o alanın hatası kalkar.
  function setValue(name, value) {
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  }

  // Bir seçim değişince önceki denemenin hataları anlamını yitirir (alıştan satışa geçmek gibi).
  function clearErrors() {
    setErrors({});
    setFormError(null);
  }

  // Gönderilen değerler formda kalmasın (şifreler gibi)
  function reset() {
    setValues(initialValues);
    clearErrors();
  }

  // <Field label="E-posta" {...form.field('email')} />
  function field(name) {
    return {
      name,
      value: values[name],
      error: errors[name],
      onChange: (event) => setValue(name, event.target.value),
    };
  }

  // Odak ilk hatalı alana gider: klavye ya da ekran okuyucu kullanan da neyi düzelteceğini hemen bulur.
  function showFieldErrors(found, form) {
    setErrors(found);
    const first = Object.keys(values).find((name) => found[name]);
    if (!first) return;
    const control = form.elements[first];
    // Aynı adlı onay kutuları liste olarak gelir, odak ilkine gider.
    (control instanceof RadioNodeList ? control[0] : control).focus();
  }

  function showError(error, form) {
    // API'den gelmeyen hata kod hatasıdır, kullanıcı mesajı gibi gösterilmez: konsola düşer.
    if (!(error instanceof ApiException)) throw error;

    // İstek sürerken pencere kapandıysa ya da sayfadan çıkıldıysa hata formda okunamaz, kısa mesaj olur.
    // (Chrome ikinci Esc'te pencereyi yine de kapatır.) 401'de giriş sayfası nedenini yazar.
    if (!form.isConnected) {
      if (error.status !== 401) showToast(error.message);
      return;
    }

    const errorField = errorFields[error.status];
    const fieldErrors = errorField
      ? [{ field: errorField, message: error.message }]
      : error.fieldErrors.map((item) => ({ ...item, field: fieldNames[item.field] ?? item.field }));
    const inForm = fieldErrors.filter((item) => item.field in values);
    const others = fieldErrors.filter((item) => !(item.field in values));

    showFieldErrors(Object.fromEntries(inForm.map((item) => [item.field, item.message])), form);
    // Bu formda alanı olmayan hata da kaybolmaz, formun altına yazılır.
    setFormError(inForm.length === 0 ? error.message : others.map((item) => item.message).join('. '));
  }

  async function onSubmit(event) {
    event.preventDefault();
    if (busy) return;

    const form = event.currentTarget;
    const found = validate(values);
    showFieldErrors(found, form);
    setFormError(null);
    if (Object.values(found).some(Boolean)) return;

    setBusy(true);
    try {
      await submit(values);
    } catch (error) {
      showError(error, form);
    } finally {
      setBusy(false);
    }
  }

  return { values, setValue, clearErrors, reset, field, formError, busy, onSubmit };
}
