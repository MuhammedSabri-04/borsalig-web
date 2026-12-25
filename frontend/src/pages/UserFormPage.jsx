// P-11.10 – Kullanıcı ekleme, istenen rolle (FR-USR-03)
import { useRef } from 'react';
import { useNavigate } from 'react-router';
import { createUser } from '../api/admin.js';
import Field from '../components/Field.jsx';
import Form from '../components/Form.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RoleChoice from '../components/RoleChoice.jsx';
import { useToast } from '../components/Toast.jsx';
import { displayNameError, emailError, passwordError } from '../lib/accountRules.js';
import { useForm } from '../lib/useForm.js';
import { useGoBack } from '../lib/useGoBack.js';

export default function UserFormPage() {
  const navigate = useNavigate();
  const goBack = useGoBack('/yonetim/kullanicilar');
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: { displayName: '', email: '', password: '', role: '' },
    validate: ({ displayName, email, password, role }) => ({
      displayName: displayNameError(displayName),
      email: emailError(email),
      password: passwordError(password),
      role: role ? undefined : 'Rol seç',
    }),
    submit: async (values) => {
      const { id } = await createUser(values);
      showToast('Kullanıcı eklendi');
      // replace: geri tuşu az önce doldurulan forma dönmesin.
      if (element.current) navigate(`/yonetim/kullanicilar/${id}`, { replace: true });
    },
    errorFields: { 409: 'email' }, // bu e-posta zaten kayıtlı
  });

  return (
    <>
      <PageHeader title="Kullanıcı ekle" />
      <Form ref={element} form={form} submitText="Kullanıcıyı ekle" onCancel={goBack} testid="user-form">
        <Field label="Görünen ad" autoComplete="off" data-testid="user-form-name" {...form.field('displayName')} />
        <Field
          label="E-posta"
          type="email"
          autoComplete="off"
          data-testid="user-form-email"
          {...form.field('email')}
        />
        {/* new-password: tarayıcı Admin'in kendi kayıtlı şifresini buraya yazmasın */}
        <Field
          label="Şifre"
          type="password"
          hint="En az 8 karakter"
          autoComplete="new-password"
          data-testid="user-form-password"
          {...form.field('password')}
        />
        <RoleChoice {...form.field('role')} />
      </Form>
    </>
  );
}
