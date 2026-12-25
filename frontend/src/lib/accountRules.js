// P-11.9 – Hesap kuralları: kayıt, profil ve kullanıcı ekleme aynı şeyi söyler (FR-AUTH-04), P-11.10 – e-posta
// Belli hatalar istek gitmeden yazılır. Asıl kontrol backend'dedir, 72 bayt sınırı gibi kalan kuralları o söyler.

// Hata yoksa undefined
export function displayNameError(name) {
  if (!name.trim()) return 'Görünen adını yaz';
  return name.length > 50 ? 'Görünen ad en fazla 50 karakter olabilir' : undefined;
}

export function emailError(email) {
  return /^\S+@\S+$/.test(email) ? undefined : 'Geçerli bir e-posta yaz, örneğin ad@ornek.com';
}

export function passwordError(password) {
  return password.length < 8 ? 'Şifre en az 8 karakter olmalı' : undefined;
}
