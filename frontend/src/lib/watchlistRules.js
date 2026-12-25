// P-11.12 – Takip listesinin adı (FR-WCH-01). Aynı kuralları backend de denetler.
export function watchlistNameError(name) {
  const { length } = name.trim();
  if (length === 0) return 'Listenin adını yaz';
  return length > 50 ? 'Liste adı en fazla 50 karakter olabilir' : undefined;
}
