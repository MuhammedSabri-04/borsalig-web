// P-11.10 – Sayfa formu: alanlar alt alta, altında formun hatası, "Vazgeç" ve gönderme düğmesi
import Button from './Button.jsx';
import FormError from './FormError.jsx';
import './Form.css';

// form: useForm'un cevabı. testid: <testid>-error, -cancel ve -submit bundan türer.
// ref: istek sürerken sayfadan çıkılmışsa ref.current boştur, dönen cevap kullanıcıyı başka sayfaya götürmez.
export default function Form({ ref, form, submitText, onCancel, testid, children }) {
  return (
    <form className="form" ref={ref} onSubmit={form.onSubmit} noValidate>
      {children}
      <FormError message={form.formError} testid={`${testid}-error`} />
      <div className="form-buttons">
        <Button variant="secondary" disabled={form.busy} data-testid={`${testid}-cancel`} onClick={onCancel}>
          Vazgeç
        </Button>
        <Button type="submit" busy={form.busy} data-testid={`${testid}-submit`}>
          {submitText}
        </Button>
      </div>
    </form>
  );
}
