// P-11.11 – Varlık ekleme, düzenleme ve silme (FR-MKT-10, 11, 12)
import { useRef } from 'react';
import { useParams } from 'react-router';
import { getInstrument, getSectors } from '../api/instruments.js';
import { createInstrument, deleteInstrument, updateInstrument } from '../api/marketAdmin.js';
import { getAllMarkets } from '../api/markets.js';
import { useAuth } from '../auth/AuthContext.jsx';
import CheckField from '../components/CheckField.jsx';
import DeleteRecord from '../components/DeleteRecord.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Facts, { Fact } from '../components/Facts.jsx';
import Field from '../components/Field.jsx';
import Form from '../components/Form.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RecordNotFound from '../components/RecordNotFound.jsx';
import { useToast } from '../components/Toast.jsx';
import { formatPrice, parseAmount } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import { useGoBack } from '../lib/useGoBack.js';
import './InstrumentFormPage.css';

const LIST = '/yonetim/piyasa?tab=instruments';

export default function InstrumentFormPage() {
  const { id } = useParams(); // yeni varlıkta yoktur
  const { can } = useAuth();
  const instrument = useApi(async () => (id ? getInstrument(id) : null), [id]);

  if ([400, 404].includes(instrument.error?.status)) {
    return (
      <RecordNotFound
        title="Varlık bulunamadı"
        back={{ to: LIST, text: 'Varlıklara dön', testid: 'back-to-list' }}
        testid="record-not-found"
      />
    );
  }

  const editTitle = can('INSTRUMENT_UPDATE') ? 'Varlığı düzenle' : 'Varlığı sil';
  return (
    <>
      <PageHeader title={id ? editTitle : 'Varlık ekle'} />
      <Body instrument={instrument} />
    </>
  );
}

function Body({ instrument }) {
  const { can } = useAuth();
  const markets = useApi(getAllMarkets);
  const sectors = useApi(getSectors);
  const sources = [instrument, markets, sectors];

  if (sources.some(({ loading }) => loading)) return <Loading rows={6} />;
  const failed = sources.find(({ error }) => error);
  if (failed) return <ErrorView error={failed.error} onRetry={failed.reload} />;

  if (!instrument.data) return <CreateForm markets={markets.data} sectors={sectors.data} />;
  return (
    <>
      <FixedFacts instrument={instrument.data} />
      {can('INSTRUMENT_UPDATE') && <EditForm instrument={instrument.data} sectors={sectors.data} />}
      {can('INSTRUMENT_DELETE') && <Delete instrument={instrument.data} />}
    </>
  );
}

function CreateForm({ markets, sectors }) {
  const goBack = useGoBack(LIST);
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: { marketId: '', sectorId: '', symbol: '', name: '', initialPrice: '' },
    validate: ({ marketId, sectorId, symbol, name, initialPrice }) => ({
      marketId: marketId ? undefined : 'Piyasa seç',
      sectorId: sectorId ? undefined : 'Sektör seç',
      symbol: symbol.trim() ? undefined : 'Sembolü yaz',
      name: nameError(name),
      initialPrice: Number.isNaN(parseAmount(initialPrice)) ? 'Fiyatı rakamla yaz, örneğin 72,50' : undefined,
    }),
    submit: async ({ marketId, sectorId, symbol, name, initialPrice }) => {
      const created = await createInstrument({
        marketId: Number(marketId),
        sectorId: Number(sectorId),
        symbol: symbol.trim(),
        name: name.trim(),
        initialPrice: parseAmount(initialPrice),
      });
      showToast(`${created.symbol} eklendi`);
      if (element.current) goBack(); // istek sürerken sayfadan çıkılmışsa yerinde kalır
    },
    errorFields: { 409: 'symbol' }, // bu sembol zaten kayıtlı
  });

  return (
    <Form ref={element} form={form} submitText="Varlığı ekle" onCancel={goBack} testid="instrument-form">
      <Field
        label="Piyasa"
        options={[
          { value: '', text: 'Piyasa seç' },
          ...markets.map(({ id, code, active }) => ({ value: id, text: active ? code : `${code} (pasif)` })),
        ]}
        data-testid="instrument-form-market"
        {...form.field('marketId')}
      />
      <SectorField sectors={sectors} placeholder="Sektör seç" {...form.field('sectorId')} />
      <Field
        label="Sembol"
        hint="Harf ve rakam, büyük harfe çevrilir. Sonradan değiştirilemez."
        autoComplete="off"
        data-testid="instrument-form-symbol"
        {...form.field('symbol')}
      />
      <Field label="Ad" autoComplete="off" data-testid="instrument-form-name" {...form.field('name')} />
      <Field
        label="Başlangıç fiyatı (₺)"
        hint="En fazla 4 ondalık hane. Sonra fiyatı simülatör ve piyasa olayları değiştirir."
        inputMode="decimal"
        autoComplete="off"
        data-testid="instrument-form-price"
        {...form.field('initialPrice')}
      />
    </Form>
  );
}

function EditForm({ instrument, sectors }) {
  const goBack = useGoBack(LIST);
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: { name: instrument.name, sectorId: instrument.sectorId, active: instrument.active },
    validate: ({ name }) => ({ name: nameError(name) }),
    submit: async ({ name, sectorId, active }) => {
      await updateInstrument(instrument.id, { name: name.trim(), sectorId: Number(sectorId), active });
      showToast('Değişiklikler kaydedildi');
      if (element.current) goBack();
    },
  });

  return (
    <Form ref={element} form={form} submitText="Kaydet" onCancel={goBack} testid="instrument-form">
      <Field label="Ad" autoComplete="off" data-testid="instrument-form-name" {...form.field('name')} />
      <SectorField sectors={sectors} {...form.field('sectorId')} />
      <CheckField
        label="Aktif"
        hint="Pasif varlık listelenmez, yeni emir almaz ve fiyatı değişmez. Portföyünde olan görmeye devam eder."
        name="active"
        checked={form.values.active}
        data-testid="instrument-form-active"
        onChange={(event) => form.setValue('active', event.target.checked)}
      />
    </Form>
  );
}

function SectorField({ sectors, placeholder, ...field }) {
  return (
    <Field
      label="Sektör"
      options={[
        ...(placeholder ? [{ value: '', text: placeholder }] : []),
        ...sectors.map(({ id, name }) => ({ value: id, text: name })),
      ]}
      data-testid="instrument-form-sector"
      {...field}
    />
  );
}

// Eklendikten sonra değişmeyenler
function FixedFacts({ instrument }) {
  return (
    <div className="instrument-fixed">
      <Facts>
        <Fact name="Sembol" testid="instrument-form-fixed-symbol">
          {instrument.symbol}
        </Fact>
        <Fact name="Piyasa" testid="instrument-form-fixed-market">
          {instrument.marketCode}
        </Fact>
        <Fact name="Fiyat" testid="instrument-form-fixed-price">
          {formatPrice(instrument.currentPrice)}
        </Fact>
      </Facts>
    </div>
  );
}

function Delete({ instrument }) {
  const { can } = useAuth();
  const goBack = useGoBack(LIST);
  const advice = can('INSTRUMENT_UPDATE') ? ' Kullanımdan kaldırmak için Aktif işaretini kaldırıp kaydet.' : '';

  return (
    <DeleteRecord
      text="Varlığı sil"
      note={`Emri, pozisyonu, alarmı ya da izleyeni olan varlık silinemez.${advice}`}
      question={`${instrument.symbol} silinsin mi?`}
      warning="Fiyat geçmişi de silinir. Geri alınamaz."
      doneText={`${instrument.symbol} silindi`}
      onDelete={async () => {
        await deleteInstrument(instrument.id);
        goBack();
      }}
    />
  );
}

function nameError(name) {
  const { length } = name.trim();
  if (length === 0) return 'Varlığın adını yaz';
  return length > 100 ? 'Varlık adı en fazla 100 karakter olabilir' : undefined;
}
