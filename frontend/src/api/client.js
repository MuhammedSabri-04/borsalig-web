// P-11.2 – API'nin tek kapısı: token'ı ekler, cevabı açar, hataları tek biçime çevirir
const BASE_URL = '/api/v1';

// Backend'in "hesap pasif" kodu (MessageType). Bu 401'de backend'in kendi mesajı gösterilir.
const ACCOUNT_DISABLED = '1007';

export const TOKEN_KEY = 'borsalig.token';

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

// Ekranların gördüğü tek hata türü.
// status 0: cevap hiç gelmedi. fieldErrors sadece 400'de dolu olabilir: [{ field: 'email', message: '…' }]
export class ApiException extends Error {
  constructor(status, code, message, fieldErrors = []) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

// AuthContext açılışta kendini buraya bağlar. Bu dosya React'i ve sayfaları bilmek zorunda kalmaz.
let authEvents = { onSessionEnd() {}, onForbidden() {} };

export function connectAuth(events) {
  authEvents = events;
}

// anonymous: giriş ve kayıt. Token'sız gider, 401 cevabı "şifre hatalı" demektir ve oturumu bitirmez.
export async function request(method, path, { query, body, anonymous = false } = {}) {
  const token = anonymous ? null : getToken();
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body) headers['Content-Type'] = 'application/json';

  let response;
  let payload;
  try {
    response = await fetch(BASE_URL + path + toQueryString(query), {
      method,
      headers,
      body: body && JSON.stringify(body),
    });
    payload = await response.json();
  } catch {
    // Cevap gelmedi ya da JSON değil. Backend kapalıyken Vite 500 ile düz metin döner.
    throw new ApiException(0, null, 'Sunucuya ulaşılamadı');
  }

  // Başarılı cevap: RootEntity { result, data }. Hata: ApiError { status, exception }.
  if (response.ok) return payload.data;

  const error = toApiException(response.status, payload.exception);
  // Token karşılaştırması: eski token'la gidip geç dönen 401, bu arada açılan yeni oturumu kapatmasın.
  if (error.status === 401 && !anonymous && token === getToken()) {
    setToken(null);
    authEvents.onSessionEnd(
      error.code === ACCOUNT_DISABLED ? error.message : 'Oturumun sona erdi, yeniden giriş yap',
    );
  }
  // Rolün yetkisi değişmiş olabilir, menü ve butonlar güncel yetkiye göre yeniden çizilir (FR-ROLE-04).
  if (error.status === 403) authEvents.onForbidden();
  throw error;
}

// Boş değerler adrese yazılmaz: { q: '', page: 1 } → ?page=1
function toQueryString(query = {}) {
  const params = new URLSearchParams();
  Object.entries(query).forEach(([name, value]) => {
    if (value !== undefined && value !== null && value !== '') params.append(name, value);
  });
  return params.size > 0 ? `?${params}` : '';
}

function toApiException(status, exception) {
  const message = exception?.message;
  // Doğrulama hatasında message bir listedir. Alanı ekranda olmayan hata da kaybolmasın diye metne de yazılır.
  if (Array.isArray(message)) {
    return new ApiException(status, exception.code, message.map((item) => item.message).join('. '), message);
  }
  return new ApiException(status, exception?.code, message ?? 'Beklenmeyen bir hata oluştu');
}
