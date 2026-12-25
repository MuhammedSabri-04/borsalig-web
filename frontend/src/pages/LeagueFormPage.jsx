// P-11.8 – Lig kurma ve başlamamış ligi düzenleme (FR-LGE-01, 02, 07, 08)
import { useId, useRef } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router';
import { createLeague, getLeague, updateLeague } from '../api/leagues.js';
import { getMarkets } from '../api/markets.js';
import Button from '../components/Button.jsx';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Field from '../components/Field.jsx';
import FormError from '../components/FormError.jsx';
import LeagueNotFound from '../components/LeagueNotFound.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { useToast } from '../components/Toast.jsx';
import { formatAmount, parseAmount } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import './LeagueFormPage.css';

export default function LeagueFormPage() {
  const { id } = useParams(); // yeni ligde yoktur
  const league = useApi(async () => (id ? getLeague(id) : null), [id]);

  if ([400, 404].includes(league.error?.status)) return <LeagueNotFound />;
  return (
    <>
      <PageHeader title={id ? 'Ligi düzenle' : 'Lig oluştur'} />
      <LeagueFormBody league={league} />
    </>
  );
}

function LeagueFormBody({ league }) {
  const markets = useApi(getMarkets);

  if (league.loading || markets.loading) return <Loading rows={6} />;
  const failed = [league, markets].find(({ error }) => error);
  if (failed) return <ErrorView error={failed.error} onRetry={failed.reload} />;

  const blocked = league.data && blockedText(league.data);
  if (blocked) {
    return (
      <EmptyState title={blocked}>
        <Link className="button button-primary" to={`/ligler/${league.data.id}`} data-testid="back-to-league">
          Lige dön
        </Link>
      </EmptyState>
    );
  }
  return <LeagueForm league={league.data} markets={markets.data} />;
}

// Formu doldurup reddedilmek yerine nedeni baştan yazar. Asıl kontrol backend'dedir.
function blockedText({ myRole, status }) {
  if (myRole !== 'OWNER') return 'Bu ligi sadece kurucusu düzenleyebilir';
  return status === 'PENDING' ? null : 'Lig başladı, ayarları değiştirilemez';
}

// league: düzenlenen lig, yeni ligde null
function LeagueForm({ league, markets }) {
  const navigate = useNavigate();
  const { state } = useLocation();
  const showToast = useToast();
  const element = useRef(null);

  const form = useForm({
    initialValues: league ? valuesOf(league) : newLeagueValues(markets),
    validate,
    submit: save,
    fieldNames: { startAt: 'startDate', endAt: 'endDate' },
  });

  async function save(values) {
    const request = toRequest(values);
    // Bakiye sadece kurarken gider, sonradan değişmez (FR-LGE-07).
    const { id } = league
      ? await updateLeague(league.id, request)
      : await createLeague({ ...request, startingBalance: parseAmount(values.startingBalance) });

    showToast(league ? 'Değişiklikler kaydedildi' : 'Lig kuruldu');
    if (!element.current) return; // istek sürerken başka sayfaya geçilmiş
    // replace: geri tuşu az önce doldurulan forma dönmesin.
    if (league) goBack();
    else navigate(`/ligler/${id}`, { replace: true });
  }

  // Forma sitenin içinden gelindiyse geldiği sayfaya döner: liste aynı sekmede ve aynı yerde açılır.
  function goBack() {
    if (state?.canGoBack) navigate(-1);
    else navigate(league ? `/ligler/${league.id}` : '/ligler', { replace: true });
  }

  return (
    <form className="league-form" ref={element} onSubmit={form.onSubmit} noValidate>
      <Field label="Lig adı" autoComplete="off" data-testid="league-name" {...form.field('name')} />
      <Field
        label="Başlangıç bakiyesi (₺)"
        hint={
          league
            ? 'Lig kurulduktan sonra değiştirilemez.'
            : 'Herkes aynı parayla başlar. 1.000 ile 10.000.000 ₺ arası.'
        }
        inputMode="decimal"
        autoComplete="off"
        readOnly={league !== null}
        data-testid="league-balance"
        {...form.field('startingBalance')}
      />
      <div className="league-form-time">
        <DateField label="Başlangıç günü" data-testid="league-start-date" {...form.field('startDate')} />
        <Field label="Saat" type="time" data-testid="league-start-time" {...form.field('startTime')} />
      </div>
      <div className="league-form-time">
        <DateField label="Bitiş günü" data-testid="league-end-date" {...form.field('endDate')} />
        <Field label="Saat" type="time" data-testid="league-end-time" {...form.field('endTime')} />
      </div>
      <MarketChoice
        markets={marketOptions(markets, league)}
        {...form.field('marketCodes')}
        onChange={(codes) => form.setValue('marketCodes', codes)}
      />
      <FormError message={form.formError} testid="league-error" />
      <div className="league-form-buttons">
        <Button variant="secondary" disabled={form.busy} data-testid="league-cancel" onClick={goBack}>
          Vazgeç
        </Button>
        <Button type="submit" busy={form.busy} data-testid="league-submit">
          {league ? 'Kaydet' : 'Ligi kur'}
        </Button>
      </div>
    </form>
  );
}

// max olmasa Chrome yıl için altı hane bekler, "2026" yazılınca sıradaki bölüme geçmez.
function DateField(props) {
  return <Field type="date" max="9999-12-31" {...props} />;
}

function MarketChoice({ markets, name, value, error, onChange }) {
  const errorId = useId();

  return (
    <fieldset className="market-choice">
      <legend>Hangi piyasalarda işlem yapılsın?</legend>
      {markets.map(({ code, name: marketName, passive }) => (
        <label key={code}>
          <input
            type="checkbox"
            name={name}
            checked={value.includes(code)}
            aria-invalid={Boolean(error)}
            aria-describedby={error && errorId}
            data-testid={`league-market-${code}`}
            onChange={(event) =>
              onChange(event.target.checked ? [...value, code] : value.filter((other) => other !== code))
            }
          />
          <strong>{code}</strong>
          {/* NASDAQ'ın adı da kodu da aynıdır, iki kez yazılmaz. */}
          <span>{[marketName !== code && marketName, passive && 'Pasif'].filter(Boolean).join(', ')}</span>
        </label>
      ))}
      {error && (
        <p id={errorId} className="field-error" data-testid="league-markets-error">
          {error}
        </p>
      )}
    </fieldset>
  );
}

// GET /markets sadece aktif piyasaları döner. Ligde olup sonradan pasifleşen piyasa da görünür, yoksa her
// kaydedişte sessizce ligden çıkardı.
function marketOptions(markets, league) {
  const passive = (league?.markets ?? []).filter(({ code }) => !markets.some((market) => market.code === code));
  return [...markets, ...passive.map((market) => ({ ...market, passive: true }))];
}

// Günler boştur: bugünün tarihini tarayıcı değil sunucu bilir. Saatler BIST'in açılışı ve kapanışıdır.
function newLeagueValues(markets) {
  return {
    name: '',
    startingBalance: '100.000',
    startDate: '',
    startTime: '10:00',
    endDate: '',
    endTime: '18:00',
    marketCodes: markets.map(({ code }) => code),
  };
}

function valuesOf({ name, startingBalance, startAt, endAt, markets }) {
  const [startDate, startTime] = startAt.split('T');
  const [endDate, endTime] = endAt.split('T');
  return {
    name,
    startingBalance: formatAmount(startingBalance),
    startDate,
    startTime: startTime.slice(0, 5),
    endDate,
    endTime: endTime.slice(0, 5),
    marketCodes: markets.map(({ code }) => code),
  };
}

// Zaman ofsetsiz gider, backend İstanbul saati sayar (NFR-API-08).
function toRequest({ name, startDate, startTime, endDate, endTime, marketCodes }) {
  return {
    name,
    startAt: `${startDate}T${startTime}:00`,
    endAt: `${endDate}T${endTime}:00`,
    marketCodes,
  };
}

// Tutar ve tarih sınırlarını backend söyler: hepsi onun saatine ve kurallarına bağlıdır.
function validate({ name, startingBalance, startDate, startTime, endDate, endTime, marketCodes }) {
  const errors = {};
  const { length } = name.trim();
  if (length < 3 || length > 50) errors.name = 'Lig adı 3–50 karakter olmalı';
  if (Number.isNaN(parseAmount(startingBalance))) errors.startingBalance = 'Tutarı rakamla yaz, örneğin 100.000';
  if (!startDate) errors.startDate = 'Başlangıç gününü seç';
  if (!startTime) errors.startTime = 'Saati yaz';
  if (!endDate) errors.endDate = 'Bitiş gününü seç';
  if (!endTime) errors.endTime = 'Saati yaz';
  if (marketCodes.length === 0) errors.marketCodes = 'En az bir piyasa seç';
  return errors;
}
