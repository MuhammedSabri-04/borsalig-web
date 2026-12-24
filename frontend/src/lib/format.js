// P-11.2 – Sayı ve zaman yazımı: 1.234,56 ₺ · +%2,35 · 24.12.2026 14:05
const amountDigits = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const priceDigits = new Intl.NumberFormat('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 4 });
const integerDigits = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 0 });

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

// Kâr/zarar: +1.234,56 ₺ · −689,80 ₺ · 0,00 ₺
export function formatProfit(value) {
  const text = amountDigits.format(Math.abs(value));
  return plusOrMinusFor(value, text) + text + LIRA;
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

// "2026-12-24T14:05:33" → "24.12.2026 14:05". Backend İstanbul saatini ofsetsiz gönderir (NFR-API-08).
// new Date() kullanılmaz: başka saat diliminde açılan tarayıcıda gün ve saat kayardı.
export function formatDateTime(text) {
  const [date, time] = text.split('T');
  return `${date.split('-').reverse().join('.')} ${time.slice(0, 5)}`;
}
