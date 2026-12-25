// P-11.12 – Varlık detayında "Takip listesine ekle" ve "Alarm kur" (FR-WCH-05, FR-ALR-01)
import { useState } from 'react';
import AlertDialog from './AlertDialog.jsx';
import Button from './Button.jsx';
import Can from './Can.jsx';
import './InstrumentActions.css';
import WatchlistPicker from './WatchlistPicker.jsx';

// market: varlığın piyasası. Pasif piyasa ve henüz okunmamış piyasa boş gelir.
export default function InstrumentActions({ instrument, market }) {
  // Pencereler Can'in dışındadır: yetki bu arada alındıysa düğme kalkar, 403 mesajı pencerede okunur.
  const [open, setOpen] = useState(null); // 'watchlist' ya da 'alert'

  return (
    <div className="instrument-actions">
      <Can permission="WATCHLIST_MANAGE">
        <Button variant="secondary" data-testid="watchlist-add" onClick={() => setOpen('watchlist')}>
          Takip listesine ekle
        </Button>
      </Can>
      {/* Pasif varlığın fiyatı değişmez, alarmı hiç çalmazdı (S15) */}
      {instrument.active && market && (
        <Can permission="ALERT_MANAGE">
          <Button variant="secondary" data-testid="alert-create" onClick={() => setOpen('alert')}>
            Alarm kur
          </Button>
        </Can>
      )}
      {open === 'watchlist' && <WatchlistPicker instrument={instrument} onClose={() => setOpen(null)} />}
      {open === 'alert' && <AlertDialog instrument={instrument} market={market} onClose={() => setOpen(null)} />}
    </div>
  );
}
