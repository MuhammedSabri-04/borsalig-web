// P-11.11 – Simülatör ve piyasa olayı (FR-SIM-08, 09, 10)
import { useState } from 'react';
import { ApiException } from '../api/client.js';
import { getSectors, searchInstruments } from '../api/instruments.js';
import { applyMarketEvent, getSimulator, pauseSimulator, resumeSimulator } from '../api/marketAdmin.js';
import { getAllMarkets } from '../api/markets.js';
import { formatAmount, formatQuantity, parsePercent } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import Button from './Button.jsx';
import ConfirmDialog from './ConfirmDialog.jsx';
import ErrorView from './ErrorView.jsx';
import Field from './Field.jsx';
import Loading from './Loading.jsx';
import { SectionBody } from './Section.jsx';
import Tabs from './Tabs.jsx';
import { useToast } from './Toast.jsx';
import './MarketEvent.css';

const SHOWN_SYMBOLS = 8;

export default function MarketEvent() {
  return (
    <div className="market-event">
      <Simulator />
      <h2>Piyasa olayı uygula</h2>
      <EventBody />
    </div>
  );
}

function Simulator() {
  const simulator = useApi(getSimulator, [], { interval: 15_000 }); // başka bir yönetici de değiştirebilir
  const showToast = useToast();
  const [busy, setBusy] = useState(false);

  async function toggle(running) {
    setBusy(true);
    try {
      await (running ? pauseSimulator() : resumeSimulator());
      showToast(running ? 'Simülatör durduruldu' : 'Simülatör başlatıldı');
    } catch (error) {
      if (!(error instanceof ApiException)) throw error;
      if (error.status !== 401) showToast(error.message);
    } finally {
      await simulator.reload();
      setBusy(false);
    }
  }

  return (
    <div className="simulator">
      <SectionBody source={simulator} rows={1} testid="simulator">
        {({ running, intervalSeconds }) => (
          <>
            <p data-testid="simulator-status">
              <strong>{running ? 'Simülatör çalışıyor' : 'Simülatör durdu'}</strong>
              {running
                ? `Fiyatlar ${intervalSeconds} saniyede bir değişiyor.`
                : 'Fiyatlar kendiliğinden değişmiyor. Piyasa olayı yine uygulanır.'}
            </p>
            <Button
              variant={running ? 'danger' : 'primary'}
              busy={busy}
              data-testid="simulator-toggle"
              onClick={() => toggle(running)}
            >
              {running ? 'Durdur' : 'Başlat'}
            </Button>
          </>
        )}
      </SectionBody>
    </div>
  );
}

function EventBody() {
  const markets = useApi(getAllMarkets);
  const sectors = useApi(getSectors);

  if (markets.loading || sectors.loading) return <Loading rows={4} />;
  const failed = [markets, sectors].find(({ error }) => error);
  if (failed) return <ErrorView error={failed.error} onRetry={failed.reload} />;
  return <EventForm markets={markets.data} sectors={sectors.data} />;
}

// Hedef türleri. phrase: hedefin cümledeki yazılışı
const TYPES = {
  MARKET: { text: 'Piyasa', phrase: (name) => `${name} piyasasındaki` },
  SECTOR: { text: 'Sektör', phrase: (name) => `${name} sektöründeki` },
};

function EventForm({ markets, sectors }) {
  const showToast = useToast();
  const [event, setEvent] = useState(null); // onay bekleyen olay

  const form = useForm({
    initialValues: { targetType: 'SECTOR', targetId: '', percent: '' },
    validate,
    submit: async ({ targetType, targetId, percent }) =>
      setEvent({ targetType, targetId: Number(targetId), percent: parsePercent(percent) }),
  });

  const { targetType, targetId, percent } = form.values;
  // filter: hedefin varlıklarını okuyan süzgeç
  const targets = {
    MARKET: markets.map(({ id, code }) => ({ id, name: code, filter: { market: code } })),
    SECTOR: sectors.map(({ id, name }) => ({ id, name, filter: { sector: id } })),
  };
  const target = targets[targetType].find(({ id }) => String(id) === targetId);
  const instruments = useApi(async () => target && activeSymbols(target.filter), [targetType, targetId]);

  const number = parsePercent(percent);
  const valid = !validate(form.values).percent;
  const effect =
    target && valid && `${TYPES[targetType].phrase(target.name)} bütün aktif varlıkların fiyatı ${changeText(number)}`;

  async function apply() {
    const { affectedInstruments } = await applyMarketEvent(event);
    form.setValue('percent', ''); // aynı olay yanlışlıkla ikinci kez uygulanmasın
    showToast(
      affectedInstruments > 0
        ? `${formatQuantity(affectedInstruments)} varlığın fiyatı değişti`
        : 'Hedefte aktif varlık yok, fiyat değişmedi',
    );
  }

  return (
    <>
      <form className="event-form" onSubmit={form.onSubmit} noValidate>
        <Tabs
          look="box"
          label="Hedef türü"
          options={Object.entries(TYPES).map(([value, { text }]) => ({ value, text, testid: `event-type-${value}` }))}
          value={targetType}
          onChange={(type) => {
            form.setValue('targetType', type);
            form.setValue('targetId', '');
          }}
        />
        <Field
          label={TYPES[targetType].text}
          options={[
            { value: '', text: `${TYPES[targetType].text} seç` },
            ...targets[targetType].map(({ id, name }) => ({ value: id, text: name })),
          ]}
          data-testid="event-target"
          {...form.field('targetId')}
        />
        <Field
          label="Yüzde değişim"
          hint="−50 ile +50 arası, 0 olamaz. Düşüş için başına eksi yaz: −5"
          autoComplete="off"
          data-testid="event-percent"
          {...form.field('percent')}
        />
        {effect && (
          <p className="event-summary" role="status" data-testid="event-summary">
            {effect}
            {symbolsText(instruments.data)}
          </p>
        )}
        <Button type="submit" data-testid="event-submit">
          Uygula
        </Button>
      </form>
      {event && (
        <ConfirmDialog
          title="Piyasa olayı uygulansın mı?"
          confirmText="Uygula"
          variant="primary"
          onConfirm={apply}
          onClose={() => setEvent(null)}
        >
          <p>
            {effect}. Fiyatlar hemen değişir, piyasa kapalıyken de. Geri almak için ters yönde yeni bir olay gerekir.
          </p>
        </ConfirmDialog>
      )}
    </>
  );
}

function validate({ targetType, targetId, percent }) {
  const errors = {};
  if (!targetId) errors.targetId = `${TYPES[targetType].text} seç`;
  const number = parsePercent(percent);
  if (Number.isNaN(number)) errors.percent = 'Yüzdeyi rakamla yaz, örneğin −5 ya da 2,5';
  else if (number === 0) errors.percent = 'Yüzde 0 olamaz';
  else if (Math.abs(number) > 50) errors.percent = 'Yüzde −50 ile 50 arasında olmalı';
  return errors;
}

// Pasif piyasadaki aktif varlığı da olay değiştirir, o yüzden pasifler dahil okunup ayıklanır.
async function activeSymbols(filter) {
  const { content } = await searchInstruments({ ...filter, includeInactive: true, size: 100 });
  return content.filter(({ active }) => active).map(({ symbol }) => symbol);
}

const changeText = (percent) => `%${formatAmount(Math.abs(percent))} ${percent > 0 ? 'artacak' : 'düşecek'}`;

// ": AKBNK, GARAN." Okunamadıysa ya da yoldaysa sadece nokta
function symbolsText(symbols) {
  if (!symbols) return '.';
  if (symbols.length === 0) return '. Şu an bu hedefte aktif varlık yok.';
  const more = symbols.length > SHOWN_SYMBOLS ? ' ve diğerleri' : '';
  return `: ${symbols.slice(0, SHOWN_SYMBOLS).join(', ')}${more}.`;
}
