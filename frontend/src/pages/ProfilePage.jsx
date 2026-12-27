// P-11.9 – Profil: görünen ad, hesap bilgileri ve şifre değiştirme (FR-AUTH-12, 13, 14)
import { changePassword, updateMe } from '../api/users.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import Facts, { Fact } from '../components/Facts.jsx';
import Field from '../components/Field.jsx';
import FormError from '../components/FormError.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { useToast } from '../components/Toast.jsx';
import { displayNameError, passwordError } from '../lib/accountRules.js';
import { label } from '../lib/labels.js';
import { useForm } from '../lib/useForm.js';
import './ProfilePage.css';

export default function ProfilePage() {
  const { user } = useAuth();

  return (
    <>
      <PageHeader title="Profil" />
      <div className="profile">
        <section aria-labelledby="account-title">
          <h2 id="account-title">Hesabın</h2>
          <NameForm />
          <Facts>
            <Fact name="E-posta" testid="profile-email">
              {user.email}
            </Fact>
            <Fact name="Rol" testid="profile-role">
              {label('role', user.role)}
            </Fact>
          </Facts>
        </section>
        <section aria-labelledby="password-title">
          <h2 id="password-title">Şifre değiştir</h2>
          <PasswordForm email={user.email} />
        </section>
      </div>
    </>
  );
}

function NameForm() {
  const { user, refreshUser } = useAuth();
  const showToast = useToast();

  const form = useForm({
    initialValues: { displayName: user.displayName },
    validate: ({ displayName }) => ({ displayName: displayNameError(displayName) }),
    submit: async ({ displayName }) => {
      const saved = await updateMe(displayName);
      form.setValue('displayName', saved.displayName); // backend baştaki ve sondaki boşluğu siler
      await refreshUser(); // menüdeki ad da değişsin
      showToast('Adın güncellendi');
    },
  });

  return (
    <form onSubmit={form.onSubmit} noValidate>
      <Field
        label="Görünen ad"
        hint="Lig arkadaşların seni bu adla görür."
        autoComplete="nickname"
        data-testid="profile-name"
        {...form.field('displayName')}
      />
      <FormError message={form.formError} testid="profile-error" />
      <Button type="submit" busy={form.busy} data-testid="profile-submit">
        Kaydet
      </Button>
    </form>
  );
}

function PasswordForm({ email }) {
  const showToast = useToast();

  const form = useForm({
    initialValues: { oldPassword: '', newPassword: '', repeat: '' },
    validate: ({ oldPassword, newPassword, repeat }) => ({
      oldPassword: oldPassword ? undefined : 'Eski şifreni yaz',
      newPassword: passwordError(newPassword),
      repeat: repeat === newPassword ? undefined : 'İki şifre aynı değil',
    }),
    submit: async ({ oldPassword, newPassword }) => {
      await changePassword(oldPassword, newPassword);
      form.reset();
      showToast('Şifren değiştirildi');
    },
    errorFields: { 422: 'oldPassword' }, // eski şifre yanlış
  });

  return (
    <form onSubmit={form.onSubmit} noValidate>
      {/* Şifre yöneticisi yeni şifreyi hangi hesaba kaydedeceğini buradan anlar. */}
      <input type="email" name="username" autoComplete="username" value={email} readOnly hidden />
      <Field
        label="Eski şifre"
        type="password"
        autoComplete="current-password"
        data-testid="password-old"
        {...form.field('oldPassword')}
      />
      <Field
        label="Yeni şifre"
        type="password"
        hint="En az 8 karakter"
        autoComplete="new-password"
        data-testid="password-new"
        {...form.field('newPassword')}
      />
      <Field
        label="Yeni şifre (tekrar)"
        type="password"
        autoComplete="new-password"
        data-testid="password-repeat"
        {...form.field('repeat')}
      />
      <FormError message={form.formError} testid="password-error" />
      <Button type="submit" busy={form.busy} data-testid="password-submit">
        Şifreyi değiştir
      </Button>
    </form>
  );
}
