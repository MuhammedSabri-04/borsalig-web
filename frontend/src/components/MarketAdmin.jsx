// P-11.11 – Piyasa ve sektör yönetimi (FR-MKT-01, 02, 06, 08, 09)
import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { getSectors } from '../api/instruments.js';
import { createSector, deleteSector, updateSector } from '../api/marketAdmin.js';
import { getAllMarkets } from '../api/markets.js';
import { formatCommissionRate, formatMarketHours, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import Badge from './Badge.jsx';
import Button from './Button.jsx';
import ConfirmDialog from './ConfirmDialog.jsx';
import DataTable from './DataTable.jsx';
import Dialog from './Dialog.jsx';
import Field from './Field.jsx';
import FormError from './FormError.jsx';
import { SectionBody } from './Section.jsx';
import TextButton from './TextButton.jsx';
import { useToast } from './Toast.jsx';
import './MarketAdmin.css';

export default function MarketAdmin() {
  const markets = useApi(getAllMarkets, [], { interval: 60_000 }); // açık/kapalı durumu saatle değişir

  return (
    <>
      <div className="admin-bar">
        <p role="status">{markets.data && `${formatQuantity(markets.data.length)} piyasa`}</p>
        <Link
          className="button button-primary"
          to="/yonetim/piyasa/piyasalar/yeni"
          state={{ canGoBack: true }}
          data-testid="market-create"
        >
          Piyasa ekle
        </Link>
      </div>
      <SectionBody source={markets} rows={5} testid="admin-markets">
        {(rows) => (
          <DataTable
            name="admin-markets"
            label="Piyasalar"
            columns={COLUMNS}
            rows={rows}
            rowTestid={({ code }) => `admin-market-row-${code}`}
          />
        )}
      </SectionBody>
      <Sectors />
    </>
  );
}

const COLUMNS = [
  {
    name: 'code',
    title: 'Kod',
    cell: ({ id, code }) => (
      <Link
        className="row-link"
        to={`/yonetim/piyasa/piyasalar/${id}`}
        state={{ canGoBack: true }}
        data-testid={`admin-market-${code}`}
      >
        {code}
      </Link>
    ),
  },
  { name: 'name', title: 'Ad', cell: ({ name }) => name },
  { name: 'currency', title: 'Para birimi', cell: ({ currency }) => currency },
  { name: 'hours', title: 'Saatler', cell: (market) => formatMarketHours(market) },
  {
    name: 'commission',
    title: 'Komisyon',
    cell: ({ commissionRate }) => (
      <>
        <span className="cell-label">Komisyon </span>
        {formatCommissionRate(commissionRate)}
      </>
    ),
  },
  {
    name: 'status',
    title: 'Durum',
    cell: ({ active, open }) => {
      if (!active) return <Badge tone="red">Pasif</Badge>;
      return open ? <span className="admin-market-open">Açık</span> : 'Kapalı';
    },
  },
];

function Sectors() {
  const sectors = useApi(getSectors);
  const [editing, setEditing] = useState(null); // açık olan pencere: {} yeni sektör, { id, name } düzenlenen
  const [deleting, setDeleting] = useState(null);
  const section = useRef(null);

  return (
    <section className="admin-sectors" aria-label="Sektörler" ref={section} tabIndex={-1}>
      <div className="admin-bar">
        <h2>Sektörler</h2>
        <Button variant="secondary" data-testid="sector-create" onClick={() => setEditing({})}>
          Sektör ekle
        </Button>
      </div>
      <SectionBody source={sectors} rows={6} testid="sectors">
        {(rows) => (
          <ul>
            {rows.map((sector) => (
              <li key={sector.id} data-testid={`sector-${sector.id}`}>
                <span>{sector.name}</span>
                <TextButton
                  aria-label={`${sector.name} sektörünü yeniden adlandır`}
                  data-testid={`sector-edit-${sector.id}`}
                  onClick={() => setEditing(sector)}
                >
                  Adlandır
                </TextButton>
                <TextButton
                  danger
                  aria-label={`${sector.name} sektörünü sil`}
                  data-testid={`sector-delete-${sector.id}`}
                  onClick={() => setDeleting(sector)}
                >
                  Sil
                </TextButton>
              </li>
            ))}
          </ul>
        )}
      </SectionBody>
      {editing && <SectorDialog sector={editing} onSaved={sectors.reload} onClose={() => setEditing(null)} />}
      {deleting && (
        <ConfirmDialog
          title={`${deleting.name} silinsin mi?`}
          confirmText="Sektörü sil"
          doneText="Sektör silindi"
          onConfirm={async () => {
            try {
              await deleteSector(deleting.id);
            } finally {
              await sectors.reload(); // hata olsa da: bu arada başkası silmiş olabilir
            }
          }}
          onClose={() => setDeleting(null)}
          fallbackFocus={section}
        >
          <p>Varlığı olan sektör silinemez, önce varlıklarını başka sektöre al.</p>
        </ConfirmDialog>
      )}
    </section>
  );
}

// sector: { id, name }, yeni sektörde boş nesne
function SectorDialog({ sector, onSaved, onClose }) {
  const showToast = useToast();
  const dialog = useRef(null);

  const form = useForm({
    initialValues: { name: sector.name ?? '' },
    validate: ({ name }) => {
      if (!name.trim()) return { name: 'Sektörün adını yaz' };
      return name.length > 50 ? { name: 'Sektör adı en fazla 50 karakter olabilir' } : {};
    },
    submit: async ({ name }) => {
      if (sector.id) await updateSector(sector.id, name);
      else await createSector(name);
      await onSaved();
      dialog.current?.close();
      showToast(sector.id ? 'Sektör adı değiştirildi' : 'Sektör eklendi');
    },
    errorFields: { 409: 'name' }, // bu adla sektör var
  });

  return (
    <Dialog
      ref={dialog}
      title={sector.id ? 'Sektörü adlandır' : 'Sektör ekle'}
      busy={form.busy}
      onClose={onClose}
      data-testid="sector-dialog"
    >
      <form className="sector-form" onSubmit={form.onSubmit} noValidate>
        <Field label="Sektör adı" autoComplete="off" data-testid="sector-form-name" {...form.field('name')} />
        <FormError message={form.formError} testid="sector-form-error" />
        <div className="dialog-buttons">
          <Button
            variant="secondary"
            disabled={form.busy}
            data-testid="sector-form-cancel"
            onClick={() => dialog.current.close()}
          >
            Vazgeç
          </Button>
          <Button type="submit" busy={form.busy} data-testid="sector-form-submit">
            {sector.id ? 'Kaydet' : 'Ekle'}
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
