// P-11.11 – Duyuru yazma ve düzenleme (FR-ANN-02, 03)
import { useRef } from 'react';
import { useParams } from 'react-router';
import { createAnnouncement, findAnnouncement, updateAnnouncement } from '../api/announcements.js';
import ErrorView from '../components/ErrorView.jsx';
import Field from '../components/Field.jsx';
import Form from '../components/Form.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RecordNotFound from '../components/RecordNotFound.jsx';
import { useToast } from '../components/Toast.jsx';
import { formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import { useGoBack } from '../lib/useGoBack.js';

const LIST = '/yonetim/piyasa?tab=announcements';
const BODY_LIMIT = 2000;

export default function AnnouncementFormPage() {
  const { id } = useParams(); // yeni duyuruda yoktur
  const announcement = useApi(async () => (id ? findAnnouncement(id) : null), [id]);

  if (id && announcement.data === null) {
    return (
      <RecordNotFound
        title="Duyuru bulunamadı"
        back={{ to: LIST, text: 'Duyurulara dön', testid: 'back-to-list' }}
        testid="record-not-found"
      />
    );
  }
  return (
    <>
      <PageHeader title={id ? 'Duyuruyu düzenle' : 'Yeni duyuru'} />
      {announcement.loading && <Loading rows={5} />}
      {announcement.error && <ErrorView error={announcement.error} onRetry={announcement.reload} />}
      {announcement.data !== undefined && <AnnouncementForm announcement={announcement.data} />}
    </>
  );
}

// announcement: düzenlenen duyuru, yeni duyuruda null
function AnnouncementForm({ announcement }) {
  const goBack = useGoBack(LIST);
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: { title: announcement?.title ?? '', body: announcement?.body ?? '' },
    validate,
    submit: async ({ title, body }) => {
      const request = { title: title.trim(), body: body.trim() };
      await (announcement ? updateAnnouncement(announcement.id, request) : createAnnouncement(request));
      showToast(announcement ? 'Değişiklikler kaydedildi' : 'Duyuru yayınlandı');
      if (element.current) goBack(); // istek sürerken sayfadan çıkılmışsa yerinde kalır
    },
  });

  return (
    <Form
      ref={element}
      form={form}
      submitText={announcement ? 'Kaydet' : 'Yayınla'}
      onCancel={goBack}
      testid="announcement-form"
    >
      <Field label="Başlık" autoComplete="off" data-testid="announcement-form-title" {...form.field('title')} />
      <Field
        label="Metin"
        hint={`${formatQuantity(form.values.body.trim().length)} / ${formatQuantity(BODY_LIMIT)} karakter`}
        multiline
        data-testid="announcement-form-body"
        {...form.field('body')}
      />
    </Form>
  );
}

function validate({ title, body }) {
  const errors = {};
  const { length } = title.trim();
  if (length < 3 || length > 100) errors.title = 'Başlık 3–100 karakter olmalı';
  const bodyLength = body.trim().length;
  if (bodyLength === 0) errors.body = 'Duyurunun metnini yaz';
  if (bodyLength > BODY_LIMIT) {
    errors.body = `Metin en fazla ${formatQuantity(BODY_LIMIT)} karakter olabilir, şu an ${formatQuantity(bodyLength)}`;
  }
  return errors;
}
