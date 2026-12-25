// P-11.3 – Kayıt (FR-AUTH-01, 02, 04)
import { Link, useNavigate } from 'react-router';
import { register } from '../api/auth.js';
import AuthLayout from '../components/AuthLayout.jsx';
import Button from '../components/Button.jsx';
import Field from '../components/Field.jsx';
import FormError from '../components/FormError.jsx';
import { useForm } from '../lib/useForm.js';

// Belli hatalar istek gitmeden söylenir. Asıl kontrol backend'dedir, o da aynı kuralları uygular.
function validate({ displayName, email, password }) {
  const errors = {};
  if (!displayName.trim()) errors.displayName = 'Görünen adını yaz';
  else if (displayName.length > 50) errors.displayName = 'Görünen ad en fazla 50 karakter olabilir';
  if (!/^\S+@\S+$/.test(email)) errors.email = 'Geçerli bir e-posta yaz, örneğin ad@ornek.com';
  if (password.length < 8) errors.password = 'Şifre en az 8 karakter olmalı';
  return errors;
}

export default function RegisterPage() {
  const navigate = useNavigate();

  const form = useForm({
    initialValues: { displayName: '', email: '', password: '' },
    validate,
    submit: async ({ displayName, email, password }) => {
      // Cevaptaki token kullanılmaz: kayıt oturum açmaz, kullanıcı giriş sayfasından girer.
      await register(displayName, email, password);
      // replace: geri tuşu az önce doldurulan kayıt formuna dönmesin.
      navigate('/giris', { replace: true, state: { registeredEmail: email } });
    },
    conflictField: 'email',
  });

  return (
    <AuthLayout title="Kayıt ol">
      <p>
        Hesabın 100.000 ₺ sanal parayla açılır.
        <br />
        Gerçek para yatırılmaz.
      </p>
      <form onSubmit={form.onSubmit} noValidate>
        <Field
          label="Görünen ad"
          hint="Lig arkadaşların seni bu adla görür."
          autoComplete="nickname"
          data-testid="register-name"
          {...form.field('displayName')}
        />
        <Field
          label="E-posta"
          type="email"
          autoComplete="username"
          data-testid="register-email"
          {...form.field('email')}
        />
        <Field
          label="Şifre"
          type="password"
          hint="En az 8 karakter"
          autoComplete="new-password"
          data-testid="register-password"
          {...form.field('password')}
        />
        <FormError message={form.formError} testid="register-error" />
        <Button type="submit" busy={form.busy} data-testid="register-submit">
          {form.busy ? 'Hesap açılıyor' : 'Kayıt ol'}
        </Button>
      </form>
      <p>
        Zaten hesabın var mı?{' '}
        <Link className="text-link" to="/giris" data-testid="go-login">
          Giriş yap
        </Link>
      </p>
    </AuthLayout>
  );
}
