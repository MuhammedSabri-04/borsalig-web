// P-11.11 – Piyasa yönetiminin sekmeleri ve kodları. Bir sekmeyi görmek için kodlarından biri yeter.
export const MARKET_ADMIN_TABS = [
  {
    value: 'instruments',
    text: 'Varlıklar',
    permission: ['INSTRUMENT_CREATE', 'INSTRUMENT_UPDATE', 'INSTRUMENT_DELETE'],
  },
  { value: 'markets', text: 'Piyasalar', permission: ['MARKET_MANAGE'] },
  { value: 'event', text: 'Piyasa olayı', permission: ['MARKET_EVENT_TRIGGER'] },
  {
    value: 'announcements',
    text: 'Duyurular',
    permission: ['ANNOUNCEMENT_CREATE', 'ANNOUNCEMENT_UPDATE', 'ANNOUNCEMENT_DELETE'],
  },
];

export const MARKET_ADMIN_PERMISSIONS = MARKET_ADMIN_TABS.flatMap(({ permission }) => permission);
