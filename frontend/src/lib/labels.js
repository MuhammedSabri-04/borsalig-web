// P-11.2 – Backend'in sabit değerlerinin ekrandaki karşılığı. Mobil uygulama aynı metinleri kullanır.
const LABELS = {
  role: {
    ADMIN: 'Admin',
    MARKET_MANAGER: 'Piyasa Yöneticisi',
    INVESTOR: 'Yatırımcı',
    VIEWER: 'İzleyici',
  },
  side: {
    BUY: 'Alım',
    SELL: 'Satım',
  },
  orderStatus: {
    PENDING: 'Bekliyor',
    FILLED: 'Gerçekleşti',
    REJECTED: 'Reddedildi',
    CANCELLED: 'İptal edildi',
  },
  leagueStatus: {
    PENDING: 'Başlamadı',
    ACTIVE: 'Devam ediyor',
    FINISHED: 'Bitti',
  },
  leagueRole: {
    OWNER: 'Kurucu',
    MEMBER: 'Üye',
  },
  alertCondition: {
    ABOVE: 'Fiyat üstüne çıkınca',
    BELOW: 'Fiyat altına inince',
  },
  notificationType: {
    PRICE_ALERT: 'Fiyat alarmı',
    LEAGUE_FINISHED: 'Lig bitti',
    ORDER_FILLED: 'Emir gerçekleşti',
    ORDER_REJECTED: 'Emir reddedildi',
  },
};

// label('role', 'VIEWER') → "İzleyici". Bilinmeyen değer olduğu gibi yazılır: backend'e yeni değer
// eklenirse ekran boş kalmaz.
export function label(kind, value) {
  return LABELS[kind][value] ?? value;
}
