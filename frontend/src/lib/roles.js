// P-11.10 – Rollerin ekrandaki sırası ve açıklaması, yetkilerin grupları
import { label } from './labels.js';

// Açıklama rolün ne için olduğunu anlatır. Neye izni olduğu "Roller ve yetkiler" sayfasında değişebilir.
export const ROLES = [
  { value: 'INVESTOR', note: 'Emir verir, lig kurar ve katılır' },
  { value: 'VIEWER', note: 'Sadece görür, işlem yapamaz' },
  { value: 'MARKET_MANAGER', note: 'Varlık, piyasa olayı ve duyuru yönetir' },
  { value: 'ADMIN', note: 'Her şeyi yönetir, emir vermez' },
].map((role) => ({ ...role, text: label('role', role.value) }));

const GROUPS = [
  { title: 'Kullanıcı', codes: ['USER_READ', 'USER_CREATE', 'USER_UPDATE', 'USER_DELETE', 'ROLE_MANAGE'] },
  {
    title: 'Piyasa',
    codes: ['MARKET_MANAGE', 'INSTRUMENT_CREATE', 'INSTRUMENT_UPDATE', 'INSTRUMENT_DELETE', 'MARKET_EVENT_TRIGGER'],
  },
  { title: 'Emir ve portföy', codes: ['ORDER_CREATE', 'ORDER_CANCEL', 'PORTFOLIO_READ'] },
  { title: 'Lig', codes: ['LEAGUE_CREATE', 'LEAGUE_JOIN', 'LEAGUE_READ'] },
];

// permissions: backend'in listesi. Gruplarda olmayan kod "Diğer"dedir: yeni bir yetki eklenirse ekranda kaybolmaz.
export function groupPermissions(permissions) {
  const grouped = GROUPS.flatMap(({ codes }) => codes);

  return [
    ...GROUPS.map(({ title, codes }) => ({ title, items: permissions.filter(({ code }) => codes.includes(code)) })),
    { title: 'Diğer', items: permissions.filter(({ code }) => !grouped.includes(code)) },
  ];
}
