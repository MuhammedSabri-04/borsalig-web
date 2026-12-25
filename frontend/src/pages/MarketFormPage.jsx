// P-11.11 – Piyasa ekleme, düzenleme ve silme (FR-MKT-06, 07, 08)
import { useRef } from 'react';
import { useParams } from 'react-router';
import { createMarket, deleteMarket, updateMarket } from '../api/marketAdmin.js';
import { getAllMarkets } from '../api/markets.js';
import CheckField from '../components/CheckField.jsx';
import DeleteRecord from '../components/DeleteRecord.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Field from '../components/Field.jsx';
import Form from '../components/Form.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RecordNotFound from '../components/RecordNotFound.jsx';
import { useToast } from '../components/Toast.jsx';
import { formatPerMille, parseAmount } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import { useGoBack } from '../lib/useGoBack.js';
import './MarketFormPage.css';

const LIST = '/yonetim/piyasa?tab=markets';

export default function MarketFormPage() {
  const { id } = useParams(); // yeni piyasada yoktur
  // Backend'de tek piyasa okuma adresi yoktur, kayıt listede aranır. Bulunamazsa null.
  const market = useApi(
    async () => (id ? ((await getAllMarkets()).find((other) => String(other.id) === id) ?? null) : null),
    [id],
  );

  if (id && market.data === null) {
    return (
      <RecordNotFound
        title="Piyasa bulunamadı"
        back={{ to: LIST, text: 'Piyasalara dön', testid: 'back-to-list' }}
        testid="record-not-found"
      />
    );
  }
  return (
    <>
      <PageHeader title={id ? 'Piyasayı düzenle' : 'Piyasa ekle'} />
      {market.loading && <Loading rows={6} />}
      {market.error && <ErrorView error={market.error} onRetry={market.reload} />}
      {market.data !== undefined && <MarketForm market={market.data} />}
      {market.data && <Delete market={market.data} />}
    </>
  );
}

// market: düzenlenen piyasa, yeni piyasada null
function MarketForm({ market }) {
  const goBack = useGoBack(LIST);
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: market ? valuesOf(market) : NEW_MARKET,
    validate,
    submit: async (values) => {
      const request = toRequest(values);
      await (market ? updateMarket(market.id, request) : createMarket(request));
      showToast(market ? 'Değişiklikler kaydedildi' : `${request.code} eklendi`);
      if (element.current) goBack(); // istek sürerken sayfadan çıkılmışsa yerinde kalır
    },
    errorFields: { 409: 'code' }, // bu kod zaten kayıtlı
  });
  const check = (name) => ({
    name,
    checked: form.values[name],
    onChange: (event) => form.setValue(name, event.target.checked),
  });

  return (
    <Form
      ref={element}
      form={form}
      submitText={market ? 'Kaydet' : 'Piyasayı ekle'}
      onCancel={goBack}
      testid="market-form"
    >
      <Field
        label="Kod"
        hint="2–10 harf ve rakam, büyük harfe çevrilir"
        autoComplete="off"
        data-testid="market-form-code"
        {...form.field('code')}
      />
      <Field label="Ad" autoComplete="off" data-testid="market-form-name" {...form.field('name')} />
      <Field
        label="Para birimi"
        hint="Üç harf, örneğin TRY"
        autoComplete="off"
        data-testid="market-form-currency"
        {...form.field('currency')}
      />
      <div className="market-form-hours">
        <Field label="Açılış" type="time" data-testid="market-form-open" {...form.field('openTime')} />
        <Field label="Kapanış" type="time" data-testid="market-form-close" {...form.field('closeTime')} />
        <p>Kapanış açılışla aynıysa piyasa gün boyu açıktır.</p>
      </div>
      <Field
        label="Komisyon (binde)"
        hint="0 ile 50 arası. 2 yazarsan 1.000 ₺’lik işlemden 2 ₺ kesilir."
        inputMode="decimal"
        autoComplete="off"
        data-testid="market-form-commission"
        {...form.field('commissionRate')}
      />
      <CheckField label="Hafta sonu da açık" data-testid="market-form-weekend" {...check('weekendOpen')} />
      <CheckField
        label="Aktif"
        hint="Pasif piyasa ve varlıkları listelerde görünmez, yeni emir almaz. Bekleyen emirler beklemeye devam eder."
        data-testid="market-form-active"
        {...check('active')}
      />
    </Form>
  );
}

function Delete({ market }) {
  const goBack = useGoBack(LIST);

  return (
    <DeleteRecord
      text="Piyasayı sil"
      note={
        'Varlığı olan ya da bir ligde kullanılan piyasa silinemez. ' +
        'Kullanımdan kaldırmak için Aktif işaretini kaldırıp kaydet.'
      }
      question={`${market.code} silinsin mi?`}
      warning="Piyasa listeden kalkar. Geri alınamaz."
      doneText={`${market.code} silindi`}
      onDelete={async () => {
        await deleteMarket(market.id);
        goBack();
      }}
    />
  );
}

const NEW_MARKET = {
  code: '',
  name: '',
  currency: 'TRY',
  openTime: '10:00',
  closeTime: '18:00',
  commissionRate: '2',
  weekendOpen: false,
  active: true,
};

function valuesOf({ code, name, currency, openTime, closeTime, commissionRate, weekendOpen, active }) {
  return {
    code,
    name,
    currency,
    openTime: openTime.slice(0, 5),
    closeTime: closeTime.slice(0, 5),
    commissionRate: formatPerMille(commissionRate),
    weekendOpen,
    active,
  };
}

function toRequest({ code, name, currency, openTime, closeTime, commissionRate, weekendOpen, active }) {
  return {
    code: code.trim().toUpperCase(),
    name: name.trim(),
    currency: currency.trim().toUpperCase(),
    openTime,
    closeTime,
    commissionRate: Number((parseAmount(commissionRate) / 1000).toFixed(4)), // 1,5 → 0.0015
    weekendOpen,
    active,
  };
}

// Kodun biçimini ve saatlerin sırasını backend söyler.
function validate({ code, name, currency, openTime, closeTime, commissionRate }) {
  const errors = {};
  if (!code.trim()) errors.code = 'Piyasanın kodunu yaz';
  if (!name.trim()) errors.name = 'Piyasanın adını yaz';
  if (!currency.trim()) errors.currency = 'Para birimini yaz';
  if (!openTime) errors.openTime = 'Saati yaz';
  if (!closeTime) errors.closeTime = 'Saati yaz';

  // Backend'in sınırı orandır (0–0,05), kutuya binde yazıldığı için mesaj da binde konuşur.
  const perMille = parseAmount(commissionRate);
  if (Number.isNaN(perMille)) errors.commissionRate = 'Komisyonu rakamla yaz, örneğin 2 ya da 1,5';
  else if (perMille > 50) errors.commissionRate = 'Komisyon binde 0 ile 50 arasında olmalı';
  else if (!Number.isInteger(Math.round(perMille * 1e6) / 1e5)) {
    errors.commissionRate = 'En fazla bir ondalık hane yazılabilir';
  }
  return errors;
}
