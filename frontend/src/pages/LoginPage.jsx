// P-11.3 – Giriş (FR-AUTH-05…08)
import { useRef } from 'react';
import { Link, useLocation } from 'react-router';
import { useAuth } from '../auth/AuthContext.jsx';
import AuthLayout from '../components/AuthLayout.jsx';
import Button from '../components/Button.jsx';
import Field from '../components/Field.jsx';
import FormError from '../components/FormError.jsx';
import Icon from '../components/Icon.jsx';
import { useForm } from '../lib/useForm.js';

// Şifrenin uzunluğuna burada bakılmaz: kısa yazılan şifre de yanlış şifredir, cevabı backend verir.
function validate({ email, password }) {
  const errors = {};
  if (!email) errors.email = 'E-postanı yaz';
  if (!password) errors.password = 'Şifreni yaz';
  return errors;
}

export default function LoginPage() {
  const { login, notice } = useAuth();
  const passwordInput = useRef(null);
  // Kayıttan yeni gelindiyse e-posta dolu gelir, kullanıcı sadece şifresini yazar.
  const registeredEmail = useLocation().state?.registeredEmail;

  // Başarılı girişte yönlendirme yazılmaz: oturum açılınca GuestOnly ana sayfaya gönderir.
  const form = useForm({
    initialValues: { email: registeredEmail ?? '', password: '' },
    validate,
    submit: async ({ email, password }) => {
      try {
        await login(email, password);
      } catch (error) {
        // Şifre yanlışsa hemen yeniden yazılabilsin. E-posta kalır.
        if (error.status === 401) {
          form.setValue('password', '');
          passwordInput.current.focus();
        }
        throw error;
      }
    },
  });

  return (
    <AuthLayout title="Giriş yap">
      {registeredEmail && (
        <p className="auth-done" role="status" data-testid="login-registered">
          <Icon name="check" size={20} />
          Hesabın açıldı. Şifrenle giriş yap.
        </p>
      )}
      <form onSubmit={form.onSubmit} noValidate>
        <Field
          label="E-posta"
          type="email"
          autoComplete="username"
          data-testid="login-email"
          {...form.field('email')}
        />
        <Field
          label="Şifre"
          type="password"
          autoComplete="current-password"
          ref={passwordInput}
          autoFocus={Boolean(registeredEmail)}
          data-testid="login-password"
          {...form.field('password')}
        />
        {/* notice: oturum neden kapandı. Yeni bir hata çıkınca onun yerini alır, yeni kayıtta gösterilmez. */}
        <FormError message={form.formError ?? (registeredEmail ? null : notice)} testid="login-error" />
        <Button type="submit" busy={form.busy} data-testid="login-submit">
          {form.busy ? 'Giriş yapılıyor' : 'Giriş yap'}
        </Button>
      </form>
      <p>
        Hesabın yok mu?{' '}
        <Link className="text-link" to="/kayit" data-testid="go-register">
          Kayıt ol
        </Link>
      </p>
    </AuthLayout>
  );
}
