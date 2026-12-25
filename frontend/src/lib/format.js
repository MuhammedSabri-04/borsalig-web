// P-11.2 – Sayı ve zaman yazımı: 1.234,56 ₺ · +%2,35 · 24.12.2026 14:05, P-11.5 – grafik ve piyasa saatleri,
// P-11.6 – yazılan adedi okuma ve komisyon oranı, P-11.8 – gün ve yazılan tutarı okuma,
// P-11.9 – adıyla kâr/zarar, P-11.11 – binde, yazılan yüzde ve pay, P-11.12 – saat
const amountDigits = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const priceDigits = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 4 });
const integerDigits = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 0 });
const shareDigits = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const rateDigits = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 1 });

const MINUS = '−'; // Klavyedeki tire değil, eksi işareti: "+" ile aynı genişlikte
const LIRA = '\u00a0₺'; // Bölünmez boşluk: ₺ tek başına alt satıra düşmez

// Yuvarlanınca sıfır kalan küçük değer işaret almaz (−0,00 yazılmaz).
function minusFor(value, text) {
  return value < 0 && /[1-9]/.test(text) ? MINUS : '';
}

function plusOrMinusFor(value, text) {
  if (!/[1-9]/.test(text)) return '';
  return value < 0 ? MINUS : '+';
}

// 1.234,56 (₺ ayrı çizilecekse)
export function formatAmount(value) {
  const text = amountDigits.format(Math.abs(value));
  return minusFor(value, text) + text;
}

// 1.234,56 ₺
export function formatMoney(value) {
  return formatAmount(value) + LIRA;
}

// Fiyat en az 2, en fazla 4 hane: 72,50 ₺ · 0,1234 ₺
export function formatPrice(value) {
  return priceDigits.format(value) + LIRA;
}

// Grafiğin fiyat ekseni: 72,50. Her çizgide ₺ tekrarlanmaz.
export function formatAxisPrice(value) {
  return priceDigits.format(value);
}

// Kâr/zarar: +1.234,56 ₺ · −689,80 ₺ · 0,00 ₺
export function formatProfit(value) {
  const text = amountDigits.format(Math.abs(value));
  return plusOrMinusFor(value, text) + text + LIRA;
}

// Adıyla: "Kâr +976,02 ₺" · "Zarar −689,80 ₺" · "Kâr/zarar 0,00 ₺"
export function formatNamedProfit(value) {
  const name = value > 0 ? 'Kâr' : 'Zarar';
  return `${value === 0 ? 'Kâr/zarar' : name} ${formatProfit(value)}`;
}

// Kâr/zarar yüzdesi: +%2,35 · −%1,20 · %0,00
export function formatPercent(value) {
  const text = amountDigits.format(Math.abs(value));
  return `${plusOrMinusFor(value, text)}%${text}`;
}

// Adet: 1.250
export function formatQuantity(value) {
  return integerDigits.format(value);
}

// Kutuya yazılan adet: "1250" ve "1.250" aynı sayıdır. Anlaşılmayan metin NaN olur, "1,5" sessizce 15'e dönmez.
export function parseQuantity(text) {
  const trimmed = text.trim();
  return /^(\d+|\d{1,3}(\.\d{3})+)$/.test(trimmed) ? Number(trimmed.replaceAll('.', '')) : NaN;
}

// Kutuya yazılan tutar: "100000", "100.000" ve "100.000,00 ₺" aynı sayıdır. Anlaşılmayan metin NaN olur.
export function parseAmount(text) {
  const trimmed = text.replace(/[\s₺]/g, '');
  return /^(\d+|\d{1,3}(\.\d{3})+)(,\d+)?$/.test(trimmed)
    ? Number(trimmed.replaceAll('.', '').replace(',', '.'))
    : NaN;
}

// Kutuya yazılan yüzde: "5", "+5", "-2,5" ve "−2,50". Anlaşılmayan metin NaN olur.
export function parsePercent(text) {
  const trimmed = text.replace(/[\s%]/g, '').replace(MINUS, '-');
  return /^[+-]?\d{1,3}(,\d{1,2})?$/.test(trimmed) ? Number(trimmed.replace(',', '.')) : NaN;
}

// Bütünün içindeki pay: %53,1. Sıfıra yuvarlanan pay "%0,1'den az" olur.
export function formatShare(part, whole) {
  const percent = (part / whole) * 100;
  return percent < 0.05 ? '%0,1’den az' : `%${shareDigits.format(percent)}`;
}

// 0.0015 → "1,5"
export function formatPerMille(rate) {
  return rateDigits.format(rate * 1000);
}

// Komisyon oranı: 0.002 → "binde 2" · 0.0015 → "binde 1,5" · 0 → "yok"
export function formatCommissionRate(rate) {
  return rate === 0 ? 'yok' : `binde ${formatPerMille(rate)}`;
}

// "2026-12-24T14:05:33" → "24.12.2026 14:05". Backend İstanbul saatini ofsetsiz gönderir (NFR-API-08).
// new Date() kullanılmaz: başka saat diliminde açılan tarayıcıda gün ve saat kayardı.
export function formatDateTime(text) {
  const [date, time] = text.split('T');
  return `${date.split('-').reverse().join('.')} ${time.slice(0, 5)}`;
}

// Sadece saati: 14:05
export function formatTime(text) {
  return formatDateTime(text).split(' ')[1];
}

// Sadece günü: 24.12.2026
export function formatDate(text) {
  return formatDateTime(text).split(' ')[0];
}

// Grafikte yıl yazılmaz: 24.12 14:05
export function formatShortDateTime(text) {
  const [day, month, , time] = formatDateTime(text).split(/[. ]/);
  return `${day}.${month} ${time}`;
}

// Piyasa saatleri. Açılış ve kapanış aynıysa piyasa gün boyu açıktır (FR-SIM-01).
// "Hafta içi 10:00–18:00" · "Hafta içi gün boyu" · hafta sonu da açıksa "Gün boyu" ya da "Her gün 10:00–18:00"
export function formatMarketHours({ openTime, closeTime, weekendOpen }) {
  if (openTime === closeTime) return weekendOpen ? 'Gün boyu' : 'Hafta içi gün boyu';
  return `${weekendOpen ? 'Her gün' : 'Hafta içi'} ${openTime.slice(0, 5)}–${closeTime.slice(0, 5)}`;
}
