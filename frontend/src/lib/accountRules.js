// P-11.9 – Görünen ad ve şifre kuralları: kayıt ve profil sayfası aynı şeyi söyler (FR-AUTH-04)
// Belli hatalar istek gitmeden yazılır. Asıl kontrol backend'dedir, 72 bayt sınırı gibi kalan kuralları o söyler.

// Hata yoksa undefined
export function displayNameError(name) {
  if (!name.trim()) return 'Görünen adını yaz';
  return name.length > 50 ? 'Görünen ad en fazla 50 karakter olabilir' : undefined;
}

export function passwordError(password) {
  return password.length < 8 ? 'Şifre en az 8 karakter olmalı' : undefined;
}
