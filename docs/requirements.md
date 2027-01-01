---
tags: [borsalig, ydg, gereksinimler]
---

# BorsaLig – Gereksinimler

Bu dosya BorsaLig'in numaralı gereksinimlerini (FR, NFR) ve bozulmaması gereken kurallarını (INV) tek yerde toplar. Testlerin adları, AI test ajanının senaryoları ve eksik test analizi, `docs/prompts/` altındaki prompt dosyalarının "Gereksinimler" bölümü bu numaralara dayanır. Mobil repodaki `02-functional-requirements.md` aynı numaraları kullanıp ekran davranışıyla genişletir, `10-traceability.md` de her numarayı koda ve teste bağlar.

Kaynaklar: `BorsaLig.md` (§8, §11, §12, §13, §21), `docs/PLAN.md` kararları, mobil `docs/PLAN.md` "Backend istekleri". Bu dosya `docs/prompts/03-gereksinimler.md` ile üretildi.

## Numaralama kuralları

- **Fonksiyonel:** `FR-<MODÜL>-NN` (iki haneli, `01`'den başlar). **Fonksiyonel olmayan:** `NFR-<ALAN>-NN`. **Invariant:** `INV-NN`.
- Verilen numara değişmez ve başka bir gereksinime verilmez. Kalkan gereksinim silinmez: metni üstü çizili kalır, sonuna "İptal (tarih, neden)" yazılır. Yeni gereksinim modülün sonuna eklenir.
- Test adı veya `@DisplayName` ilgili numarayı içerir (`FR-TRD-01 yetersiz bakiyeyle alım reddedilir`). AI ajanının eksik test analizi bu numaralara bakar.
- Mobile özel gereksinimler (`FR-MOB`, `NFR-MOB`) bu dosyada değil, mobil 02'dedir. Ortak gereksinimler iki repoda aynı numarayı taşır. `NFR-WEB` sadece web arayüzünü ilgilendirir, mobilde karşılığı yoktur.
- "İlgili" sütunundaki `B1`, `B2` … numaraları mobil reponun `docs/PLAN.md` dosyasındaki "Backend istekleri" tablosundan gelir.
- Satır sonundaki **(öneri)** işareti: bu kural kaynaklarda yoktu, yazım sırasında önerildi. Kullanıcı onaylayınca işaret kaldırılır.

| Önek | Modül | Önek | Modül |
|---|---|---|---|
| `AUTH` | Kayıt, giriş, kendi hesabı | `PRT` | Portföy ve işlem geçmişi |
| `USR` | Kullanıcı yönetimi (admin) | `LGE` | Ligler |
| `ROLE` | Rol ve yetki yönetimi | `WCH` | İzleme listesi |
| `MKT` | Piyasa, sektör, varlık | `ALR` | Fiyat alarmı |
| `SIM` | Fiyat simülatörü, piyasa saatleri | `NTF` | Bildirim |
| `TRD` | Emir (alım-satım) | `ANN` | Duyuru |
| | | `RPT` | Raporlar |

NFR alanları: `SEC` güvenlik, `API` API sözleşmesi, `TST` test ortamı, `CI` pipeline.

## Roller ve varsayılan yetkiler

Dört global rol vardır: **Admin**, **Piyasa Yöneticisi**, **Yatırımcı**, **İzleyici**. Admin, rol-yetki eşlemesini ekrandan değiştirebilir (FR-ROLE). Bu yüzden gereksinimler rol adına değil **yetki koduna** bağlanır. Aşağıdaki tablo başlangıçtaki eşlemedir.

| Yetki kodu | Admin | Piyasa Yön. | Yatırımcı | İzleyici | Ne için |
|---|:-:|:-:|:-:|:-:|---|
| `USER_READ`, `USER_CREATE`, `USER_UPDATE`, `USER_DELETE` | ✓ | | | | Kullanıcı yönetimi |
| `ROLE_MANAGE` | ✓ | | | | Rol ve yetki yönetimi |
| `MARKET_MANAGE` | ✓ | ✓ | | | Piyasa ekleme, düzenleme, silme |
| `INSTRUMENT_CREATE`, `INSTRUMENT_UPDATE`, `INSTRUMENT_DELETE` | ✓ | ✓ | | | Varlık yönetimi |
| `MARKET_EVENT_TRIGGER` | ✓ | ✓ | | | Piyasa olayı, simülatörü durdurma/başlatma |
| `ANNOUNCEMENT_CREATE`, `ANNOUNCEMENT_UPDATE`, `ANNOUNCEMENT_DELETE` | ✓ | ✓ | | | Duyurular (UPDATE ve DELETE mobil B6 ile eklendi) |
| `REPORT_READ` | ✓ | ✓ | | | Raporlar |
| `ORDER_CREATE`, `ORDER_CANCEL` | | | ✓ | | Emir verme, kendi emrini iptal |
| `PORTFOLIO_READ` | | | ✓ | | Kendi portföyü, emirleri, işlem geçmişi |
| `LEAGUE_CREATE`, `LEAGUE_JOIN` | | | ✓ | | Lig oluşturma, koduyla katılma |
| `LEAGUE_READ` | ✓ | ✓ | ✓ | ✓ | Ligleri ve sıralamayı görme |
| `WATCHLIST_MANAGE` | | | ✓ | | İzleme listesi |
| `ALERT_MANAGE` | | | ✓ | | Fiyat alarmı |

- Piyasaları, varlıkları, duyuruları ve kendi bildirimlerini görmek için yetki kodu gerekmez. Bunlar "Giriş yapmış herkes" olarak yazılır.
- **Lig içi roller:** `OWNER` (ligi kuran; lig başlamadan ayarları düzenler, üye çıkarır) ve `MEMBER`. Global rolden bağımsızdır, `league_members` tablosunda tutulur.

## Ortak kabul kuralları

Aşağıdaki kurallar her gereksinim için geçerlidir. Kabul kriterlerinde tekrar yazılmaz.

| Durum | HTTP | Ne zaman |
|---|---|---|
| Başarılı | 200 | Cevap `RootEntity` (`{ "result": true, "data": … }`) |
| Geçersiz istek | 400 | Eksik alan, yanlış tip, aralık dışı değer (validasyon) |
| Kimlik yok | 401 | Token yok, geçersiz, oynanmış veya süresi dolmuş |
| Yetki yok | 403 | Gerekli yetki kodu yok **ya da kayıt başkasına ait** (sahiplik) |
| Bulunamadı | 404 | İstenen kayıt yok |
| Çakışma | 409 | Benzersizlik ihlali, eşzamanlı güncelleme çakışması |
| İş kuralı | 422 | İstek geçerli ama kural izin vermiyor (yetersiz bakiye, kapalı piyasa …) |

- Bütün hata cevapları `ApiError` formatındadır, 401 ve 403 dahil.
- **Reddedilen istek hiçbir şeyi değiştirmez:** 4xx dönen bir istekten sonra bakiye, pozisyon, emir, işlem ve diğer kayıtlar istekten önceki hâlindedir. **Tek istisna:** iş kuralı nedeniyle 422 ile reddedilen emir, `REJECTED` durumuyla ve ret nedeniyle saklanır (TRD). Bakiye, pozisyon ve işlem kayıtları bu durumda da değişmez.
- Bir istekte birden fazla sorun varsa hangi kodun döneceği tanımlanmaz. Testler tek sorunu olan istekle yazılır.
- "Sahiplik" kaydın, isteği yapan kullanıcıya ait olması demektir. Portföy, emir, izleme listesi, alarm ve bildirim için geçerlidir.

## Kayıt, giriş ve kendi hesabı (AUTH)

Kayıt, giriş, çıkış, kimlik doğrulaması (JWT) ve kullanıcının kendi profilini yönetmesi. Token durumsuzdur (sunucuda oturum yok). Yetkiler her istekte veritabanından okunur (B3).

**API:** `POST /api/v1/auth/register` · `POST /api/v1/auth/login` · `POST /api/v1/auth/logout` · `GET /api/v1/users/me` · `PUT /api/v1/users/me` · `PUT /api/v1/users/me/password`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-AUTH-01 | Ziyaretçi e-posta, şifre ve görünen adla kayıt olur | Girişsiz | 200. Kullanıcı aktif olarak oluşur, rolü Yatırımcı'dır. Cevap giriş cevabıyla (FR-AUTH-05) aynıdır, istemci isterse ayrıca giriş istemeden devam eder. Web arayüzü kayıttan sonra giriş sayfasını açar (25 Ara) | B1 |
| FR-AUTH-02 | Kayıtta rol seçilemez | Girişsiz | İstekte `role` alanı olsa bile (ör. `ADMIN`) oluşan kullanıcının rolü Yatırımcı'dır. Alan yok sayılır, hata verilmez | B4 |
| FR-AUTH-03 | Aynı e-postayla ikinci kayıt reddedilir | Girişsiz | 409. E-posta büyük/küçük harfe duyarsız karşılaştırılır: `Ali@x.com` kayıtlıyken `ali@x.com` 409 | — |
| FR-AUTH-04 | Kayıt alanları doğrulanır | Girişsiz | Geçersiz e-posta biçimi, 8 karakterden kısa ya da 72 bayttan uzun şifre (UTF-8; Türkçe harf 2 bayt, BCrypt'in sınırı), boş ya da 50 karakterden uzun görünen ad 400 alır; `ApiError` hangi alanın hatalı olduğunu listeler | B10 |
| FR-AUTH-05 | Doğru e-posta ve şifreyle giriş yapılır | Girişsiz | 200. Cevapta `token`, `expiresAt`, `user{id, email, displayName, role, permissions[]}` bulunur. Token 24 saat geçerlidir. Örnek: giriş 21 Ara 10:00 (Clock) → `expiresAt` 22 Ara 10:00. `permissions` rolün o anki yetki kodlarıdır | B1 |
| FR-AUTH-06 | Yanlış şifre ve kayıtlı olmayan e-posta aynı şekilde reddedilir | Girişsiz | İkisi de 401 ve aynı mesaj. Cevaptan e-postanın kayıtlı olup olmadığı anlaşılmaz | — |
| FR-AUTH-07 | Pasif kullanıcı giriş yapamaz | Girişsiz | Şifre doğru olsa da 401, mesaj hesabın pasif olduğunu söyler | — |
| FR-AUTH-08 | Tokensız istek korunan endpoint'e ulaşamaz | — | `/api/**` altında, girişsiz olanlar dışındaki her endpoint `Authorization` başlığı olmadan 401 döner, `ApiError` formatında | — |
| FR-AUTH-09 | İmzası bozuk (oynanmış) token reddedilir | — | Token'ın tek bir karakteri değiştirilince 401 | — |
| FR-AUTH-10 | Süresi dolmuş token reddedilir | — | `expiresAt`'tan 1 saniye sonra (Clock) aynı token 401 alır | — |
| FR-AUTH-11 | Pasifleştirilen veya silinen kullanıcının token'ı hemen geçersiz olur | — | Admin kullanıcıyı pasifleştirdikten sonra o kullanıcının elindeki token'la attığı bir sonraki istek 401 alır; yeniden giriş de 401 (FR-AUTH-07). Pasifleştirmede bu 401'in mesajı hesabın pasif olduğunu söyler (FR-AUTH-07 ile aynı mesaj), böylece istemci kullanıcıya neden çıkış yapıldığını gösterir. Silinen kullanıcının token'ı genel 401 mesajı alır | B3, B18 |
| FR-AUTH-12 | Kullanıcı kendi bilgilerini okur | Giriş yapmış herkes | `GET /users/me` 200, FR-AUTH-05'teki `user` nesnesi. `permissions` veritabanındaki güncel listedir, token'daki değil | B2, B3 |
| FR-AUTH-13 | Kullanıcı görünen adını değiştirir | Giriş yapmış herkes | `PUT /users/me` 200, yeni ad `GET /users/me`'de görünür. Görünen ad kuralı FR-AUTH-04 ile aynıdır, aykırıysa 400. İstekteki `email` ve `role` alanları yok sayılır | B2 |
| FR-AUTH-14 | Kullanıcı eski şifresini doğrulayarak şifresini değiştirir | Giriş yapmış herkes | `PUT /users/me/password` 200. Sonraki girişte yeni şifre çalışır, eski şifre 401. Eski şifre yanlışsa 422 (401 değil: 401 mobilde oturumu kapatır, M5). Yeni şifre FR-AUTH-04 kuralına aykırıysa 400 | B2 |
| FR-AUTH-15 | Çıkış yapılır | Giriş yapmış herkes | `POST /auth/logout` 200. Token istemcide silinir. Sunucuda oturum olmadığı için token süresi dolana kadar geçerli kalır (S7). Tokensız `POST /auth/logout` 401 (NFR-SEC-03) | B18 |

## Kullanıcı yönetimi (USR)

Admin'in kullanıcıları listelemesi, oluşturması, rolünü değiştirmesi, pasifleştirmesi ve silmesi. Piyasa Yöneticisi ve diğer roller bu işlemleri yapamaz.

**API:** `GET /api/v1/admin/users?q=&role=&page=&size=` · `GET /api/v1/admin/users/{id}` · `POST /api/v1/admin/users` · `PUT /api/v1/admin/users/{id}/role` (taslak) · `PUT /api/v1/admin/users/{id}/active` (taslak) · `DELETE /api/v1/admin/users/{id}`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-USR-01 | Admin kullanıcıları listeler | `USER_READ` | 200, sayfalı. Her kullanıcıda `id`, `email`, `displayName`, `role`, `active`, `createdAt`. `q` e-postada ve görünen adda arar, `role` role göre süzer (bilinmeyen rol 400). Yeniden eskiye. Şifre (hash dahil) hiçbir cevapta yer almaz | B9 |
| FR-USR-02 | Admin bir kullanıcının detayını görür | `USER_READ` | 200; kullanıcı yoksa 404 | — |
| FR-USR-03 | Admin herhangi bir rolle kullanıcı oluşturur | `USER_CREATE` | 200, kullanıcı istenen rolle oluşur. Piyasa Yöneticisi ve İzleyici hesapları bu yolla açılır. E-posta kayıtlıysa 409, alanlar FR-AUTH-04'e aykırıysa 400, rol yoksa 404 | — |
| FR-USR-04 | Admin bir kullanıcının rolünü değiştirir | `USER_UPDATE` | 200. Değişiklik o kullanıcının bir sonraki isteğinde geçerlidir, yeniden giriş gerekmez. Örnek: Yatırımcı İzleyici yapılınca aynı token'la verdiği emir 403 alır. Rol yoksa 404 | B3, INV-08 |
| FR-USR-05 | Admin bir kullanıcıyı pasifleştirir veya yeniden aktifleştirir | `USER_UPDATE` | 200. Pasif kullanıcı giriş yapamaz (FR-AUTH-07), elindeki token geçersizdir (FR-AUTH-11). Portföyleri, emirleri ve lig üyelikleri silinmez. Aktifleştirilince yeniden giriş yapabilir | — |
| FR-USR-06 | Admin kendi hesabını pasifleştiremez, kendi rolünü değiştiremez; son aktif Admin korunur | `USER_UPDATE`, `USER_DELETE` | Kendi `id`'si için pasifleştirme veya rol değişikliği 422. Sistemdeki son aktif Admin'i kimse pasifleştiremez, silemez, rolünü değiştiremez, 422 (S16). Aynı anda gelen isteklerde de en az bir aktif Admin kalır. Böylece sistem yöneticisiz kalmaz | — |
| FR-USR-07 | Geçmişi olmayan kullanıcı silinir, geçmişi olan silinemez | `USER_DELETE` | Emri, lig üyeliği veya duyurusu olmayan kullanıcı için 200, sonra detay 404. Geçmişi olan kullanıcı için 422, pasifleştirme önerilir (S8). Emrin durumu fark etmez: reddedilmiş veya iptal edilmiş emri olan da silinemez. Admin kendini silemez, 422 | — |
| FR-USR-08 | Kullanıcı yönetimi yetkisi olmayan kullanıcı bu işlemleri yapamaz | — | Piyasa Yöneticisi, Yatırımcı ve İzleyici token'larıyla FR-USR-01…07'deki her endpoint 403 | INV-08 |

## Rol ve yetki yönetimi (ROLE)

Admin'in rollerin yetki listesini düzenlemesi (merkezi rol-yetki yönetimi). Yetkiler her istekte veritabanından okunduğu için değişiklik hemen etkili olur.

**API:** `GET /api/v1/admin/roles` · `GET /api/v1/admin/permissions` · `PUT /api/v1/admin/roles/{id}/permissions` (taslak, gövde: yetki kodu listesi)

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-ROLE-01 | Admin rolleri ve her rolün yetki kodlarını listeler | `ROLE_MANAGE` | 200. Başlangıçta 4 rol, yetkileri "Roller ve varsayılan yetkiler" tablosuyla aynıdır | — |
| FR-ROLE-02 | Admin bütün yetki kodlarını açıklamalarıyla listeler | `ROLE_MANAGE` | 200. Tablodaki 22 kod, her birinde `code` ve `description` | — |
| FR-ROLE-03 | Admin bir rolün yetki listesini günceller | `ROLE_MANAGE` | 200. Gönderilen liste rolün yeni yetki listesi olur, aynı istek iki kez gönderilince sonuç değişmez. Listede olmayan bir kod varsa 400, rol yoksa 404 | — |
| FR-ROLE-04 | Yetki değişikliği açık oturumlarda bir sonraki istekte geçerli olur | — | Yatırımcı rolünden `ORDER_CREATE` çıkarılınca Yatırımcının aynı token'la verdiği emir 403 alır. Kod geri eklenince aynı token'la emir 200. Yeniden giriş gerekmez. `GET /users/me`'deki `permissions` de değişir | B3, INV-08 |
| FR-ROLE-05 | Admin, Admin rolünden `ROLE_MANAGE` yetkisini çıkaramaz | `ROLE_MANAGE` | Admin rolü için `ROLE_MANAGE` içermeyen liste 422. Böylece kimse rol-yetki yönetimine erişimini kaybetmez | — |
| FR-ROLE-06 | Rol yönetimi yetkisi olmayan kullanıcı bu işlemleri yapamaz | — | Admin dışındaki rollerle FR-ROLE-01…05'teki her endpoint 403 | INV-08 |

## Piyasa, sektör ve varlık (MKT)

Piyasaların (BIST, NASDAQ, CRYPTO, FX), sektörlerin ve varlıkların listelenmesi, fiyat geçmişi ve yönetimi. Fiyatı simülatör, piyasa olayı ve test endpoint'i değiştirir; yönetim ekranı fiyatı doğrudan değiştirmez.

**API:** `GET /api/v1/markets` · `GET /api/v1/sectors` · `GET /api/v1/instruments?market=&sector=&q=&page=&size=` · `GET /api/v1/instruments/{id}` · `GET /api/v1/instruments/{id}/prices?limit=` · `POST/PUT/DELETE /api/v1/admin/markets` · `POST/PUT/DELETE /api/v1/admin/sectors` · `POST/PUT/DELETE /api/v1/admin/instruments`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-MKT-01 | Kullanıcı piyasaları listeler | Giriş yapmış herkes | 200. Her piyasada `code`, `name`, `currency`, `openTime`, `closeTime`, `commissionRate`, `weekendOpen` ve şu an açık olup olmadığı (`open`, FR-SIM-01'e göre). Pasif piyasalar sadece `MARKET_MANAGE` yetkisi olana görünür | — |
| FR-MKT-02 | Kullanıcı sektörleri listeler | Giriş yapmış herkes | 200, her sektörde `id` ve `name` | — |
| FR-MKT-03 | Kullanıcı varlıkları arar ve süzer | Giriş yapmış herkes | 200, sayfalı. `market` piyasa koduna, `sector` sektöre göre süzer; `q` sembolde ve adda harf duyarsız arar (`thy` → THYAO). Her varlıkta `id`, `symbol`, `name`, piyasa kodu, sektör, `currentPrice`, `active`. Pasif varlıklar listelenmez. Pasif piyasanın varlıkları da listelenmez. Yönetim ekranı için `includeInactive=true` pasifleri de getirir; sadece `INSTRUMENT_UPDATE` veya `INSTRUMENT_DELETE` yetkisi olana etkilidir, olmayanda parametre yok sayılır (403 değil). Örnek: pasif ASELS, Yatırımcının `includeInactive=true` listesinde yok, Piyasa Yöneticisininkinde `active: false` ile var | B9, B19 |
| FR-MKT-04 | Kullanıcı bir varlığın detayını görür | Giriş yapmış herkes | 200, FR-MKT-03'teki alanlar ve `active`; varlık yoksa 404 | — |
| FR-MKT-05 | Kullanıcı bir varlığın fiyat geçmişini görür | Giriş yapmış herkes | 200. Son `limit` kayıt, grafik için **eskiden yeniye** sıralı; her kayıtta `price` ve `recordedAt`. `limit` verilmezse 100, en fazla 1.000; 1'den küçük ya da 1.000'den büyükse 400 | B12 |
| FR-MKT-06 | Yönetici piyasa ekler ve düzenler | `MARKET_MANAGE` | 200. `code` benzersizdir (409). Komisyon oranı 0 ile 0,05 arasında, saatler FR-SIM-01 kuralına uygun olmalı; aykırıysa 400 | — |
| FR-MKT-07 | Pasif piyasanın varlıklarına emir verilemez | `MARKET_MANAGE` | Piyasa pasifleştirilince o piyasadaki varlıklar için yeni emir 422 (FR-TRD-11 gibi), emir `REJECTED` olarak saklanır. O piyasanın bekleyen emirleri reddedilmez, beklemeye devam eder (FR-TRD-20) | — |
| FR-MKT-08 | Varlığı olan piyasa silinemez | `MARKET_MANAGE` | Varlığı olmayan piyasa silinir (200, sonra 404). Varlığı olan piyasa için 422, pasifleştirme önerilir | — |
| FR-MKT-09 | Yönetici sektör ekler, düzenler, siler | `MARKET_MANAGE` | 200. Ad benzersizdir (409). Varlığı olan sektör silinemez (422) | — |
| FR-MKT-10 | Yönetici varlık ekler | `INSTRUMENT_CREATE` | 200. Sembol büyük harfe çevrilip saklanır ve benzersizdir: `thyao` girilince THYAO olur, THYAO varken ikinci kez 409. Başlangıç fiyatı > 0 olmalı (400). Piyasa veya sektör yoksa 404. Başlangıç fiyatı fiyat geçmişine ilk kayıt olarak yazılır | — |
| FR-MKT-11 | Yönetici varlığın adını, sektörünü ve aktifliğini düzenler | `INSTRUMENT_UPDATE` | 200. Fiyat bu yolla değişmez: istekteki fiyat alanı yok sayılır. Pasifleştirilen varlığa emir 422 (FR-TRD-11) | — |
| FR-MKT-12 | Geçmişi olmayan varlık silinir, geçmişi olan silinemez | `INSTRUMENT_DELETE` | Emri, pozisyonu, alarmı ve izleme listesi kaydı olmayan varlık silinir (200, sonra 404). Biri bile varsa 422, pasifleştirme önerilir | — |
| FR-MKT-13 | Piyasa ve varlık yönetimi yetkisi olmayan kullanıcı bu işlemleri yapamaz | — | Yatırımcı ve İzleyici token'larıyla FR-MKT-06…12'deki her yönetim endpoint'i 403 | INV-08 |

## Fiyat simülatörü ve piyasa saatleri (SIM)

Fiyatlar gerçek piyasadan değil, uygulamanın kendi simülatöründen gelir (`BorsaLig.md` §13). Piyasa saatleri, piyasa olayları ve simülatörün durdurulup başlatılması da bu modüldedir. Simülatörün rastgelelik kuralları API'den değil, seed verilmiş unit testlerle doğrulanır.

**API:** `POST /api/v1/admin/market-events` · `POST /api/v1/admin/simulator/pause` · `POST /api/v1/admin/simulator/resume` · `GET /api/v1/admin/simulator`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-SIM-01 | Piyasanın açık olup olmadığı saate göre hesaplanır | — | Saatler `Europe/Istanbul` saatiyle yorumlanır, an `Clock`'tan okunur. Açılış anı dahil, kapanış anı hariçtir. Örnek: BIST 10:00–18:00 → 09:59:59 kapalı, 10:00:00 açık, 17:59:59 açık, 18:00:00 kapalı. Açılış ve kapanış eşitse piyasa gün boyu açıktır (CRYPTO, FX). Gece yarısını geçen aralık desteklenmez: kapanış açılıştan önceyse 400. Cumartesi ve pazar günleri `weekendOpen` alanı false olan piyasa gün boyu kapalıdır (S11). Başlangıçta CRYPTO için true, diğerleri için false. Örnek: cumartesi 12:00'de BIST kapalı, CRYPTO açık | INV-06 |
| FR-SIM-02 | Simülatör her adımda açık piyasalardaki aktif varlıkların fiyatını rastgele değiştirir | — (zamanlanmış görev) | Adım aralığı ayarlanabilir, varsayılan 5 saniye. Tek adımdaki değişim en fazla ±%2. Adımdaki değişim 4 haneye sıfıra doğru yuvarlanır. Unit test: 10.000 adım boyunca her adımda \|yeni − eski\| / eski ≤ 0,02 | — |
| FR-SIM-03 | Fiyat hiçbir zaman sıfır veya altına düşmez | — | Fiyatın alt sınırı 0,0001'dir (fiyat 4 hane, S2). Unit test: fiyat 0,0001 iken art arda en kötü adımlardan sonra da fiyat ≥ 0,0001 | — |
| FR-SIM-04 | Aynı seed aynı fiyat dizisini üretir | — | Unit test: aynı seed ve aynı başlangıç fiyatlarıyla iki ayrı simülatör 100 adım sonra birebir aynı fiyatları verir; farklı seed farklı dizi verir | — |
| FR-SIM-05 | Kapalı piyasadaki varlıkların fiyatı simülatörle değişmez | — | Piyasa kapalıyken simülatör adımı o piyasanın fiyatlarına dokunmaz. Bekleyen emirler açılışta son fiyattan gerçekleşir (FR-TRD-20); fiyat açılışa kadar sadece piyasa olayıyla (FR-SIM-08) değişebilir | — |
| FR-SIM-06 | Fiyat geçmişine dakikada bir kayıt yazılır | — (zamanlanmış görev) | Her aktif varlık için dakikada bir kayıt: o anki fiyat ve `recordedAt` (Clock). Örnek: simülatör 5 dakika çalışınca her varlık için 5 kayıt eklenir. Fiyatı değişmeyen (kapalı piyasa) varlık için de kayıt yazılır, grafik boşluksuz olur | B12 |
| FR-SIM-07 | Test ve ci profilinde simülatör çalışmaz | — | Bu profillerde simülatör bileşeni oluşmaz, fiyatları sadece test belirler (NFR-TST) | — |
| FR-SIM-08 | Yönetici piyasa olayı tetikler | `MARKET_EVENT_TRIGGER` | 200. Hedef bir piyasa ya da bir sektördür; yüzde −50 ile +50 arasında ve 0'dan farklıdır, aykırıysa 400; hedef yoksa 404. Hedefteki aktif varlıkların fiyatı hemen değişir, fiyat geçmişine yazılır, alt sınır (FR-SIM-03) korunur. Piyasa kapalıyken de uygulanır. Örnek: Bankacılık sektörüne −%5 → 100,0000 olan fiyat 95,0000 olur | — |
| FR-SIM-09 | Yönetici simülatörü durdurur ve yeniden başlatır | `MARKET_EVENT_TRIGGER` | 200. Durdurulunca hiçbir fiyat simülatörle değişmez (piyasa olayı yine çalışır). Durmuşken durdurmak veya çalışırken başlatmak hata vermez, durum değişmez. Durum bellekte tutulur, uygulama yeniden başlayınca ayardaki değere döner | — |
| FR-SIM-10 | Yönetici simülatörün durumunu görür | `MARKET_EVENT_TRIGGER` | `GET /admin/simulator` 200: `running` (çalışıyor mu) ve `intervalSeconds` | B13 |
| FR-SIM-11 | Piyasa olayı ve simülatör yetkisi olmayan kullanıcı bu işlemleri yapamaz | — | Yatırımcı ve İzleyici token'larıyla FR-SIM-08…10'daki her endpoint 403 | INV-08 |

## Emir (TRD)

Yatırımcının kişisel veya lig portföyünden piyasa emriyle (MARKET) alım-satım yapması.

- **Piyasa açıksa** emir hemen, varlığın o anki fiyatından gerçekleşir (`FILLED`).
- **Piyasa kapalıysa** emir bekleyen (`PENDING`) olarak kuyruğa alınır. Piyasa açılınca bekleyen emirler verilme sırasına göre (önce verilen önce), o anki fiyattan gerçekleşir. Kurallar gerçekleşme anında yeniden denetlenir (K10).
- **Emir durumları:** `PENDING` bekliyor · `FILLED` gerçekleşti · `REJECTED` iş kuralı nedeniyle reddedildi, neden saklanır · `CANCELLED` iptal edildi.
- **Blokaj (bankalardaki gibi):** Bekleyen alım emri tutarı kadar nakdi, bekleyen satış emri adedi kadar pozisyonu bloke eder. **Kullanılabilir nakit** = nakit − bloke nakit, **kullanılabilir adet** = adet − bloke adet. Yeni emirler kullanılabilir tutara göre denetlenir. Bloke nakit hâlâ kullanıcınındır: toplam varlık ve sıralama bloke dahil nakitle hesaplanır.
- Bir emrin gerçekleşmesinde nakit, pozisyon, blokaj, emir ve işlem kaydı tek transaction'da değişir.
- İş kuralı nedeniyle reddedilen emir (422, ya da gerçekleşme anında tutmayan kural) `REJECTED` olarak saklanır ve kullanıcının emir geçmişinde görünür. 400, 401, 403 ve 404 ile reddedilen istek emir kaydı oluşturmaz.

**API:** `POST /api/v1/orders` (gövde: `portfolioId`, `instrumentId`, `side` BUY/SELL, `type` MARKET, `quantity`) · `GET /api/v1/orders?portfolioId=&status=` · `POST /api/v1/orders/{id}/cancel` (taslak)

Örneklerde varsayılan: piyasanın komisyon oranı `0,002` (binde 2). Para 2 hane `HALF_UP` ile yuvarlanır (S2).

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-TRD-01 | Yetersiz bakiyeyle alım reddedilir | `ORDER_CREATE` + sahiplik | Kullanılabilir nakit < adet × fiyat + komisyon ise 422. Örnek: nakit 1.000, fiyat 100, adet 10 → gereken 1.002 → 422; emir `REJECTED` (neden: yetersiz bakiye) olarak saklanır; nakit 1.000 kalır, pozisyon ve işlem kaydı oluşmaz | INV-01 |
| FR-TRD-02 | Piyasa açıkken yeterli bakiyeyle alım hemen gerçekleşir | `ORDER_CREATE` + sahiplik | 200, emir `FILLED`. Fiyat, emir anındaki güncel fiyattır. Örnek: nakit 10.000, fiyat 100, adet 10 → tutar 1.000, komisyon 2,00, nakit 8.998,00; pozisyon 10 adet; bir işlem kaydı (fiyat 100, adet 10, komisyon 2,00) | INV-01, INV-03 |
| FR-TRD-03 | Komisyon, işlem tutarı × varlığın piyasasındaki komisyon oranıdır | `ORDER_CREATE` + sahiplik | Alım ve satımda uygulanır. Örnek: aynı tutar (1.000) oranı 0,002 olan piyasada 2,00, oranı 0,001 olan piyasada 1,00 komisyon üretir | — |
| FR-TRD-04 | Alımda ortalama maliyet yeniden hesaplanır | `ORDER_CREATE` + sahiplik | Yeni ortalama = (eski adet × eski ortalama + yeni adet × fiyat) / toplam adet. Komisyon ortalamaya katılmaz. Örnek: 10 adet @100 + 10 adet @120 → 20 adet, ortalama 110,00 | INV-03 |
| FR-TRD-05 | Eldeki adet kadar veya daha az satım gerçekleşir | `ORDER_CREATE` + sahiplik | 200. Nakit, adet × fiyat − komisyon kadar artar, adet azalır, ortalama maliyet değişmez. Örnek: 20 adet (ort. 110), 5 adet @130 → tutar 650, komisyon 1,30, nakit +648,70; 15 adet, ortalama 110,00 | INV-02, INV-03 |
| FR-TRD-06 | Adedi 0'a inen pozisyon silinir | `ORDER_CREATE` + sahiplik | Eldeki 15 adedin tamamı satılınca pozisyon kaydı kalmaz, portföy cevabında o varlık görünmez | INV-02 |
| FR-TRD-07 | Elde olandan fazla satış reddedilir | `ORDER_CREATE` + sahiplik | Kullanılabilir adetten fazlası satılamaz: 15 adet varken 16 adet satış 422. Hiç pozisyon yokken satış 422. Emir `REJECTED` olarak saklanır; adet ve nakit değişmez | INV-02 |
| FR-TRD-08 | Miktar en az 1 olan bir tam sayı olmalıdır | `ORDER_CREATE` + sahiplik | Miktar 0, negatif, ondalık (1,5) veya eksik ise 400 | — |
| FR-TRD-09 | Sadece piyasa emri (MARKET) kabul edilir | `ORDER_CREATE` + sahiplik | `type` MARKET dışında bir değerse 400 | — |
| FR-TRD-10 | Kapalı piyasada verilen emir bekleyen emir olarak kuyruğa alınır | `ORDER_CREATE` + sahiplik | Emir anı (Clock) piyasanın açık saatleri dışındaysa 200, emir `PENDING`. İşlem kaydı oluşmaz, nakit ve adet düşmez, ama tutar veya adet bloke edilir (FR-TRD-25, 26). Verilirken FR-TRD-01 ve FR-TRD-07 son fiyatla denetlenir, tutmuyorsa 422 (piyasa saatleri FR-SIM'de) | INV-06 |
| FR-TRD-11 | Pasif varlık için emir reddedilir | `ORDER_CREATE` + sahiplik | Varlık pasifse 422, emir `REJECTED` olarak saklanır | — |
| FR-TRD-12 | Var olmayan varlık veya portföyle emir reddedilir | `ORDER_CREATE` | `instrumentId` veya `portfolioId` yoksa 404 | — |
| FR-TRD-13 | Bitmiş ligin portföyüyle emir reddedilir | `ORDER_CREATE` + sahiplik | Lig durumu FINISHED ise 422, emir `REJECTED` olarak saklanır | INV-06 |
| FR-TRD-14 | Başlamamış ligin portföyüyle emir reddedilir | `ORDER_CREATE` + sahiplik | Ligin başlangıç zamanı gelmemişse 422, emir `REJECTED` olarak saklanır | INV-04 |
| FR-TRD-15 | Ligin izin vermediği piyasadaki varlık için emir reddedilir | `ORDER_CREATE` + sahiplik | Varlığın piyasası ligin izinli piyasaları (`league_markets`) arasında değilse 422, emir `REJECTED` olarak saklanır. Kişisel portföyde bu kısıt yoktur | — |
| FR-TRD-16 | Başkasının portföyüyle emir reddedilir | `ORDER_CREATE` | Portföy isteği yapan kullanıcıya ait değilse 403. O portföyün nakdi ve pozisyonları değişmez | INV-07 |
| FR-TRD-17 | `ORDER_CREATE` yetkisi olmayan kullanıcı emir veremez | — | İzleyici, Admin veya Piyasa Yöneticisi tokenıyla geçerli bir emir 403 alır | INV-08 |
| FR-TRD-18 | Kullanıcı kendi portföyünün emirlerini listeler | `PORTFOLIO_READ` + sahiplik | 200, sayfalı, yeniden eskiye. Her emirde varlık, yön, adet, durum, verilme zamanı; `FILLED` ise fiyat, komisyon ve gerçekleşme zamanı; `REJECTED` ise ret nedeni; `PENDING` ise bloke tutar (`reservedAmount`, alımda) veya bloke adet (satışta). `PENDING`, `REJECTED` ve `CANCELLED` emirler de listede görünür. İsteğe bağlı `status` (`PENDING`, `FILLED`, `REJECTED`, `CANCELLED`) verilirse sadece o durumdaki emirler döner, bilinmeyen değer 400. Başkasının `portfolioId`'si 403 | INV-07, B9 |
| FR-TRD-19 | Aynı portföye eşzamanlı emirler bakiyeyi veya adedi negatife düşüremez | `ORDER_CREATE` + sahiplik | 10 adet varken aynı anda iki adet-10 satış: tam olarak biri 200, diğeri 409 ya da 422; son adet 0, nakit tek satış kadar artmış. Nakit 1.000 iken aynı anda iki adet-6 @100 alım: tam olarak biri başarılı, nakit ≥ 0 | INV-01, INV-02 |
| FR-TRD-20 | Piyasa açılınca bekleyen emirler verilme sırasına göre gerçekleşir | — (zamanlanmış görev) | Piyasa açık hâle geldiğinde o piyasanın `PENDING` emirleri verilme zamanına göre (eşitse küçük id önce) işlenir. Fiyat, gerçekleşme anındaki güncel fiyattır. Emir `FILLED` olur, FR-TRD-02…06'daki hesaplar uygulanır. Örnek: kapalıyken 10 adet alım, açılışta fiyat 105 → tutar 1.050, komisyon 2,10, nakit 1.052,10 azalır. Pasifleştirilen piyasanın emirleri blokajıyla birlikte bekler; piyasa yeniden aktif olup açılınca işlenir, kullanıcı o zamana kadar iptal edebilir (FR-TRD-22) | INV-01, INV-06 |
| FR-TRD-21 | Gerçekleşme anında kural tutmayan bekleyen emir reddedilir | — (zamanlanmış görev) | Emrin kendi blokajı çözülür, sonra FR-TRD-01, 07, 11, 15 ve 29 gerçekleşme anındaki fiyatla yeniden denetlenir (diğer bekleyen emirlerin blokajı kullanılabilir tutardan düşülmüş olarak). Süresi dolmuş ligin emri burada reddedilmez, lig bitişinde iptal edilir (FR-TRD-24). Tutmayan emir `REJECTED` olur ve neden saklanır; nakit ve pozisyon değişmez. Örnek: nakit 1.000; verilirken fiyat 99 (gereken 991,98, kabul edildi), açılışta 101 (gereken 1.012,02) → `REJECTED` | INV-01, INV-02, INV-06 |
| FR-TRD-22 | Kullanıcı kendi bekleyen emrini iptal eder | `ORDER_CANCEL` + sahiplik | `PENDING` emir için 200, emir `CANCELLED`, blokajı çözülür; nakit ve adet değişmez. Başkasının emri 403 | INV-07 |
| FR-TRD-23 | Bekleyen olmayan emir iptal edilemez | `ORDER_CANCEL` + sahiplik | `FILLED`, `REJECTED` veya `CANCELLED` emri iptal etme isteği 422; emir değişmez | — |
| FR-TRD-24 | Lig bitince o ligin bekleyen emirleri iptal edilir | — (lig bitişi) | Lig `FINISHED` olduğunda o ligin portföylerindeki `PENDING` emirler `CANCELLED` olur, blokajları çözülür | INV-06 |
| FR-TRD-25 | Bekleyen alım emri tutarı nakitte bloke edilir | `ORDER_CREATE` + sahiplik | Bloke = adet × son fiyat + komisyon. Örnek: nakit 1.000, 5 adet @100 bekleyen alım → bloke 501,00, kullanılabilir nakit 499,00, nakit 1.000 kalır. Ardından ikinci bir 5 adet @100 alım (gereken 501,00 > 499,00) → 422, `REJECTED` | INV-01 |
| FR-TRD-26 | Bekleyen satış emri adedi bloke edilir | `ORDER_CREATE` + sahiplik | Örnek: 10 adet varken 6 adetlik bekleyen satış → bloke 6, kullanılabilir 4, adet 10 kalır. Ardından 5 adetlik satış → 422, `REJECTED` | INV-02 |
| FR-TRD-27 | Blokaj, emir gerçekleşince, reddedilince veya iptal edilince çözülür | — | Gerçekleşmede blokaj çözülür ve gerçek tutar düşülür. Örnek: FR-TRD-25'teki emir açılışta 98'den gerçekleşir → tutar 490, komisyon 0,98; nakit 509,02, bloke 0. Ret veya iptalde bloke 0 olur, nakit 1.000 kalır. Hiçbir durumda bloke nakdi ve bloke adedi eksiye düşmez, nakdi ve adedi aşmaz. Emrin bloke tutarı geçmiş için emir kaydında kalır, API'de `reservedAmount` sadece `PENDING` emirde dolu gelir | INV-01, INV-02 |
| FR-TRD-28 | Emrin gerçekleşmesi ortasında hata olursa hiçbir değişiklik kalmaz | — | Nakit, pozisyon, blokaj, emir durumu ve işlem kaydı tek transaction'da değişir. Integration testi: işlem kaydı yazılırken hata oluşturulunca nakit, pozisyon ve emir durumu emirden önceki hâlindedir (rollback) | INV-01, INV-02 |
| FR-TRD-29 | Tutarı 0,00'a yuvarlanan alım reddedilir | `ORDER_CREATE` + sahiplik | adet × fiyat 2 haneye yuvarlanınca 0,00 oluyorsa 422, emir `REJECTED` olarak saklanır; yoksa hisse bedavaya gelirdi. Örnek: 1 adet @0,0040 → 0,00 → 422; 2 adet @0,0040 → 0,01 → gerçekleşir. Satışta aranmaz: kullanıcı değeri çok düşmüş pozisyonunu da kapatabilir | — |

## Portföy ve işlem geçmişi (PRT)

Kullanıcının kişisel portföyü ve her lig için ayrı portföyü. Portföy cevabı bütün hesaplanmış değerleri içerir, istemci (mobil, React) hesap yapmaz (B11). Kullanıcı sadece kendi portföylerini görür.

**API:** `GET /api/v1/portfolios` (`?leagueId=` ile süzülür) · `GET /api/v1/portfolios/{id}` · `GET /api/v1/portfolios/{id}/trades?page=&size=` (taslak)

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-PRT-01 | Her kullanıcının bir kişisel portföyü vardır | — (kayıt) | Kayıtta (FR-AUTH-01, FR-USR-03) `leagueId`'si boş bir portföy 100.000 nakitle açılır (S12). Kullanıcının ikinci bir kişisel portföyü olmaz | — |
| FR-PRT-02 | Kullanıcı portföylerini listeler | `PORTFOLIO_READ` | 200. Kişisel portföy ve üye olduğu her ligin portföyü; her birinde `id`, `leagueId`, lig adı, `leagueStatus` (FR-LGE-25), `leftAt` (kullanıcı ligden ayrıldıysa ayrılma zamanı, yoksa boş), `cashBalance`, `totalValue`; kişisel portföyde lig alanları boştur. `leagueId` verilirse sadece o ligin portföyü döner. Süren ligden ayrılan üyenin portföyü listede kalır, `leftAt` dolu olarak (FR-LGE-23). Bu iki alanla istemci emir verilebilirliğini gösterir: kişisel portföy, ya da `leagueStatus` = `ACTIVE` ve `leftAt` boş | B11, B17 |
| FR-PRT-03 | Kullanıcı bir portföyün detayını görür | `PORTFOLIO_READ` + sahiplik | 200. Portföyde `cashBalance` (bloke dahil nakit), `reservedCash`, `availableCash`, `holdingsValue`, `totalValue`, `startingBalance`, `profitLoss`. Her pozisyonda varlık, `quantity`, `reservedQuantity`, `availableQuantity`, `avgCost`, `currentPrice`, `marketValue`, `profitLoss`, `profitLossPercent` | B11 |
| FR-PRT-04 | Portföy değerleri güncel fiyatla hesaplanır | `PORTFOLIO_READ` + sahiplik | `marketValue` = adet × güncel fiyat; pozisyon `profitLoss` = (güncel fiyat − ortalama maliyet) × adet; `profitLossPercent` = (güncel − ortalama) / ortalama × 100, 2 hane; `holdingsValue` = Σ `marketValue`; `totalValue` = `cashBalance` + `holdingsValue` (bloke nakit dahil); portföy `profitLoss` = `totalValue` − `startingBalance`. Örnek: başlangıç 10.000, nakit 8.998, 10 adet ortalama 100, güncel fiyat 110 → `marketValue` 1.100, pozisyon K/Z +100 (+%10,00), `totalValue` 10.098, portföy K/Z +98 | INV-03, B11 |
| FR-PRT-05 | Bloke tutarlar portföyde ayrıca gösterilir | `PORTFOLIO_READ` + sahiplik | `availableCash` = `cashBalance` − `reservedCash`, `availableQuantity` = `quantity` − `reservedQuantity`. Örnek: nakit 1.000, 501 bloke (FR-TRD-25) → `availableCash` 499, `totalValue` yine 1.000 + `holdingsValue` | INV-01, INV-02, INV-03 |
| FR-PRT-06 | Kullanıcı başkasının portföyünü göremez | `PORTFOLIO_READ` | Başka kullanıcının portföyünün detayı ve işlem geçmişi 403, olmayan portföy 404. Admin için de geçerlidir | INV-07 |
| FR-PRT-07 | Kullanıcı bir portföyün işlem geçmişini görür | `PORTFOLIO_READ` + sahiplik | 200, sayfalı, yeniden eskiye. Her işlemde varlık, yön, `quantity`, `price`, `commission`, `executedAt`. Sadece gerçekleşen emirler (`FILLED`) işlem kaydı üretir | INV-07, B9 |
| FR-PRT-08 | `PORTFOLIO_READ` yetkisi olmayan kullanıcı portföy okuyamaz | — | İzleyici token'ıyla FR-PRT-02, 03 ve 07'deki endpoint'ler 403 | INV-08 |

## Ligler (LGE)

Arkadaşlar arası yatırım ligi: bir Yatırımcı ligi kurar, diğerleri davet koduyla katılır. Her üyeye aynı başlangıç bakiyesiyle ayrı bir portföy açılır. Lig süresince toplam varlığa göre sıralanır, süre dolunca kazanan belirlenir.

**Lig durumları:** `PENDING` (başlangıç zamanı gelmedi) → `ACTIVE` (başlangıç ≤ şimdi < bitiş) → `FINISHED` (bitiş görevi işledi). `PENDING` ve `ACTIVE` an `Clock`'tan okunarak hesaplanır. `FINISHED`'a geçişi zamanlanmış görev yapar (FR-LGE-15).

**API:** `GET /api/v1/leagues?scope=mine|all&page=&size=` · `POST /api/v1/leagues` · `GET /api/v1/leagues/{id}` · `PUT /api/v1/leagues/{id}` · `GET /api/v1/leagues/{id}/ranking` · `POST /api/v1/leagues/join` (gövde: `inviteCode`) · `DELETE /api/v1/leagues/{id}/members/{userId}` · `DELETE /api/v1/leagues/{id}` · `POST /api/v1/leagues/{id}/leave` (taslak)

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-LGE-01 | Yatırımcı lig kurar | `LEAGUE_CREATE` | 200. Lig `PENDING` durumunda oluşur, benzersiz bir davet kodu üretilir (8 karakter, büyük harf ve rakam; karışan 0, O, 1, I ve L kullanılmaz). Kuran kişi `OWNER` olarak üye olur ve ona `startingBalance` nakitli bir lig portföyü açılır | INV-04 |
| FR-LGE-02 | Lig alanları doğrulanır | `LEAGUE_CREATE` | Ad 3–50 karakter; `startingBalance` 1.000 ile 10.000.000 arasında; `startAt` gelecekte ve en geç bir yıl içinde; `endAt` `startAt`'tan sonra ve en fazla bir yıl sonra; zamanlar ofsetsiz (`Z` veya `+03:00` içeremez, NFR-API-08); en az bir piyasa. Aykırıysa 400. Var olmayan piyasa kodu 404, pasif piyasa eklemek 422. Lige eklendikten sonra pasifleşen piyasa düzenlemede kalabilir | — |
| FR-LGE-03 | Kullanıcı davet koduyla lige katılır | `LEAGUE_JOIN` | 200. Kullanıcı `MEMBER` olarak eklenir, katılma zamanı (`joinedAt`, Clock) kaydedilir. Küçük harfle yazılan kod da kabul edilir. Ona `startingBalance` nakitli, pozisyonsuz bir lig portföyü açılır. Örnek: başlangıç bakiyesi 50.000 olan lige katılan üyenin portföyünde nakit 50.000, pozisyon yok | INV-04 |
| FR-LGE-04 | Geçersiz davet koduyla katılım reddedilir | `LEAGUE_JOIN` | Kod hiçbir lige ait değilse 404 | — |
| FR-LGE-05 | Başlamış veya bitmiş lige katılım reddedilir | `LEAGUE_JOIN` | Lig `ACTIVE` ya da `FINISHED` ise 422; üye ve portföy oluşmaz | INV-04 |
| FR-LGE-06 | Aynı kullanıcı bir lige iki kez katılamaz | `LEAGUE_JOIN` | Zaten üyeyse (`OWNER` dahil) 409 | — |
| FR-LGE-07 | OWNER lig başlamadan ayarları düzenler | `LEAGUE_CREATE` + OWNER | `PENDING` ligde ad, başlangıç ve bitiş zamanı, izinli piyasalar 200 ile değişir; FR-LGE-02 kuralları geçerlidir. `startingBalance` oluşturulduktan sonra değişmez: istekte farklıysa 422. Böylece herkes aynı bakiyeyle başlar | INV-04 |
| FR-LGE-08 | OWNER olmayan üye ligi düzenleyemez, lig başladıktan sonra kimse düzenleyemez | `LEAGUE_CREATE` + OWNER | OWNER olmayan kullanıcının düzenleme isteği 403. Lig `ACTIVE` veya `FINISHED` iken OWNER'ın isteği de 422 | — |
| FR-LGE-09 | OWNER lig başlamadan üye çıkarır | `LEAGUE_CREATE` + OWNER | `PENDING` ligde 200; üyelik ve o üyenin bu ligdeki portföyü silinir, davet kodu yenilenir: eski kod 404 verir, çıkarılan üye onunla geri giremez. OWNER kendini çıkaramaz (422). OWNER olmayan 403. Lig başladıktan sonra 422 | — |
| FR-LGE-10 | Kullanıcı liglerini veya bütün ligleri listeler | `LEAGUE_READ` | 200, sayfalı. `scope=mine` (varsayılan) üyesi olduğu ligleri, `scope=all` bütün ligleri döner. Her ligde `id`, `name`, `status` (FR-LGE-25), `startAt`, `endAt`, `startingBalance`, üye sayısı (ligden ayrılanlar sayılmaz); `scope=mine`'da ayrıca kullanıcının `leftAt`'ı. Süren ligden ayrılan kullanıcının ligi `scope=mine`'da kalır, `leftAt` dolu olarak; başlamamış ligden ayrılanınki kalmaz (üyelik silindi, FR-LGE-22). İzleyici üye olamadığı için `scope=mine` boş liste döner | B5, B9, B17 |
| FR-LGE-11 | Kullanıcı bir ligin detayını görür | `LEAGUE_READ` | 200: ad, durum, tarihler, başlangıç bakiyesi, izinli piyasalar, OWNER, üyeler (süren ligden ayrılanlar listede yer almaz). `inviteCode` sadece lig üyelerine görünür, üye olmayana ve ligden ayrılana alan boş döner. İsteği yapan kullanıcının lig içi rolü (`myRole`: `OWNER`, `MEMBER`, üye değilse boş) ve `leftAt`'ı da döner. Lig yoksa 404 | — |
| FR-LGE-12 | Sıralama toplam varlığa göre büyükten küçüğe dizilir, eşitlikte önce katılan öndedir | `LEAGUE_READ` | 200. Her satırda `rank`, `userId`, `displayName`, `totalValue`, `profitLoss`, `joinedAt`. `totalValue` = nakit (bloke dahil) + Σ adet × güncel fiyat (FR-PRT-04). Sıra numaraları 1'den başlar ve tekrarlanmaz. Örnek: A 105.000 (katılım 10:00), B 105.000 (katılım 09:00), C 98.000 → 1. B, 2. A, 3. C | INV-03, INV-05 |
| FR-LGE-13 | Sıralama güncel fiyatla hesaplanır | `LEAGUE_READ` | Fiyat değişince bir sonraki istekte sıralama değişir. Örnek: A'nın 100 adet X'i var, B'nin nakdi var ve ikisinin toplamı eşit; X'in fiyatı 1 artınca A, B'nin önüne geçer | INV-05 |
| FR-LGE-14 | Başlamadan önce herkes aynı değerle başlar | `LEAGUE_READ` | `PENDING` ligde her üyenin `totalValue`'su `startingBalance`'a eşittir, sıralama sadece katılma zamanına göredir | INV-04, INV-05 |
| FR-LGE-15 | Bitiş zamanı gelen lig zamanlanmış görevle biter | — (zamanlanmış görev) | `endAt` geçmiş `ACTIVE` lig `FINISHED` olur. Kazanan o anki sıralamada 1. olandır. Ligden ayrılmamış her üyeye kazananı bildiren bir bildirim oluşturulur (NTF). Ligin bekleyen emirleri iptal edilir (FR-TRD-24) | — |
| FR-LGE-16 | Biten ligin sıralaması bitiş anındaki değerlerle sabitlenir | `LEAGUE_READ` | Bitişte her üyenin `totalValue`'su kaydedilir. `FINISHED` ligin sıralaması bu kayıtlı değerlerle gösterilir, sonradan fiyat değişse de kazanan ve sıra değişmez | INV-05 |
| FR-LGE-17 | Biten lig tekrar işlenmez | — (zamanlanmış görev) | Görev aynı lig için ikinci kez çalışınca kazanan, sıralama ve bildirimler değişmez; üyeye ikinci bildirim gitmez | — |
| FR-LGE-18 | Bitiş zamanı geçmiş ligde, görev henüz çalışmamış olsa da emir verilemez | `ORDER_CREATE` | `endAt` ≤ şimdi (Clock) ise lig portföyüyle emir 422, `FINISHED` olmasını beklemeden (FR-TRD-13 gibi) | INV-06 |
| FR-LGE-19 | Test ortamında lig beklemeden bitirilebilir | — (test endpoint'i) | `POST /api/test/leagues/{id}/finish` FR-LGE-15'teki işi hemen yapar. Başlamamış lig bitirilemez (422). Bu endpoint sadece `test` ve `ci` profilinde vardır (NFR-SEC, NFR-TST) | — |
| FR-LGE-20 | Lig kurma ve katılma yetkisi olmayan kullanıcı bu işlemleri yapamaz | — | İzleyici, Admin ve Piyasa Yöneticisi token'larıyla lig kurma ve katılma 403 | INV-08 |
| FR-LGE-21 | OWNER başlamamış ligi siler | `LEAGUE_CREATE` + OWNER | `PENDING` ligde 200; lig, üyelikler ve o ligin portföyleri silinir, sonra detay 404. `ACTIVE` veya `FINISHED` lig silinemez (422). OWNER olmayan 403 | — |
| FR-LGE-22 | Üye başlamamış ligden ayrılır | `LEAGUE_JOIN` + üyelik | `PENDING` ligde 200; üyelik ve o üyenin bu ligdeki portföyü silinir, üye sayısı 1 azalır | — |
| FR-LGE-23 | Üye süren ligden ayrılır | `LEAGUE_JOIN` + üyelik | `ACTIVE` ligde 200. Üye sıralamadan çıkar, o ligdeki bekleyen emirleri iptal edilir (blokaj çözülür). Portföyü ve işlem geçmişi silinmez, kullanıcı okuyabilir ama yeni emir veremez (422). Tekrar katılamaz (FR-LGE-05). Lig ve portföy, `leftAt` dolu olarak kullanıcının listelerinde kalır (FR-PRT-02, FR-LGE-10) | INV-05, B17 |
| FR-LGE-24 | OWNER ve biten ligin üyesi ayrılamaz | `LEAGUE_JOIN` + üyelik | OWNER'ın ayrılma isteği 422 (ligi silmesi gerekir, FR-LGE-21). `FINISHED` ligden ayrılma 422. Üye olmayan kullanıcının isteği 404 | — |
| FR-LGE-25 | API'de gösterilen lig durumu saate göre hesaplanır | — | Bütün cevaplarda (`status`, `leagueStatus`) durum o anki saate (Clock) göre verilir: `startAt` gelmediyse `PENDING`, `endAt` geçtiyse bitiş görevi henüz çalışmamış olsa da `FINISHED`. Böylece istemcinin gösterdiği durum FR-LGE-18 ile çelişmez. Örnek: `endAt` 18:00, görev 18:01'de çalışacak → 18:00:30'da liste `FINISHED` gösterir ve emir 422 | INV-06, B17 |

## İzleme listesi (WCH)

Yatırımcının takip ettiği varlıkları adlandırılmış listelerde toplaması. Kullanıcı sadece kendi listelerini görür ve değiştirir.

**API:** `GET /api/v1/watchlists` · `POST /api/v1/watchlists` · `PUT /api/v1/watchlists/{id}` · `DELETE /api/v1/watchlists/{id}` · `POST /api/v1/watchlists/{id}/items` (gövde: `instrumentId`) · `DELETE /api/v1/watchlists/{id}/items/{instrumentId}`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-WCH-01 | Kullanıcı izleme listesi oluşturur | `WATCHLIST_MANAGE` | 200, boş liste oluşur. Ad 1–50 karakter (400). Aynı kullanıcının aynı adlı iki listesi olmaz, 409 | — |
| FR-WCH-02 | Kullanıcı listelerini varlıklarıyla görür | `WATCHLIST_MANAGE` | 200. Sadece kendi listeleri; her listede `id`, `name` ve varlıklar (`instrumentId`, `symbol`, `name`, `currentPrice`, `active`) | — |
| FR-WCH-03 | Kullanıcı listesinin adını değiştirir | `WATCHLIST_MANAGE` + sahiplik | 200; FR-WCH-01'deki ad kuralları geçerli; liste yoksa 404 | — |
| FR-WCH-04 | Kullanıcı listesini siler | `WATCHLIST_MANAGE` + sahiplik | 200; liste ve içindeki kayıtlar silinir, varlıklar etkilenmez | — |
| FR-WCH-05 | Kullanıcı listeye varlık ekler | `WATCHLIST_MANAGE` + sahiplik | 200. Aynı varlık aynı listeye ikinci kez eklenemez (409). Varlık yoksa 404. Pasif varlık eklenebilir (S15) | — |
| FR-WCH-06 | Kullanıcı listeden varlık çıkarır | `WATCHLIST_MANAGE` + sahiplik | 200; varlık listede değilse 404 | — |
| FR-WCH-07 | Kullanıcı başkasının listesine erişemez | `WATCHLIST_MANAGE` | Başkasının listesini değiştirme, silme veya listeye ekleme isteği 403 | INV-07 |
| FR-WCH-08 | `WATCHLIST_MANAGE` yetkisi olmayan kullanıcı izleme listesi kullanamaz | — | İzleyici, Admin ve Piyasa Yöneticisi token'larıyla FR-WCH-01…06'daki endpoint'ler 403 | INV-08 |

## Fiyat alarmı (ALR)

Yatırımcı bir varlık için hedef fiyat belirler. Fiyat hedefe ulaşınca bir kez bildirim alır, alarm pasifleşir (`BorsaLig.md` §12 "Alarmlar").

**API:** `GET /api/v1/alerts?page=&size=` · `POST /api/v1/alerts` (gövde: `instrumentId`, `condition` ABOVE/BELOW, `targetPrice`) · `DELETE /api/v1/alerts/{id}`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-ALR-01 | Kullanıcı fiyat alarmı kurar | `ALERT_MANAGE` | 200, alarm aktif oluşur. `condition` ABOVE veya BELOW, `targetPrice` > 0, en fazla 10 tam ve 4 ondalık hane; aykırıysa 400. Varlık yoksa 404. Varlık veya piyasası pasifse 422 (S15) | — |
| FR-ALR-02 | Fiyat hedefe ulaşınca alarm tetiklenir | — (fiyat değişimi) | Fiyat her değiştiğinde (simülatör adımı, piyasa olayı, test endpoint'i) o varlığın aktif alarmları fiyat değişikliğiyle aynı transaction'da denetlenir. ABOVE: fiyat ≥ hedef, BELOW: fiyat ≤ hedef; eşitlik tetikler. Örnek: ABOVE 110 → fiyat 109,99 tetiklemez, 110,00 tetikler | — |
| FR-ALR-03 | Tetiklenen alarm bildirim oluşturur ve pasifleşir | — (fiyat değişimi) | Tetiklenince alarm sahibine bir bildirim oluşur (sembol, hedef ve o anki fiyatla), alarm `active` = false olur, `triggeredAt` (Clock) dolar | — |
| FR-ALR-04 | Alarm bir kez tetiklenir | — (fiyat değişimi) | Tetiklenmiş alarm, fiyat koşulu sağlamaya devam etse de sonraki değişimlerde ikinci bildirim oluşturmaz. Yeniden etkinleştirilmez, kullanıcı yeni alarm kurar | — |
| FR-ALR-05 | Kurulduğu anda koşulu sağlanan alarm ilk fiyat denetiminde tetiklenir | — | Fiyat 120 iken kurulan ABOVE 110 alarmı, o varlığın fiyatı bir sonraki değiştiğinde (yeni fiyat ≥ 110 ise) tetiklenir | — |
| FR-ALR-06 | Kullanıcı alarmlarını listeler | `ALERT_MANAGE` | 200, sayfalı, yeniden eskiye. Aktif ve tetiklenmiş alarmlar; her birinde varlık, `condition`, `targetPrice`, `active`, `triggeredAt` | B9 |
| FR-ALR-07 | Kullanıcı alarmını siler | `ALERT_MANAGE` + sahiplik | 200; alarm yoksa 404 | — |
| FR-ALR-08 | Kullanıcı başkasının alarmına erişemez | `ALERT_MANAGE` | Başkasının alarmını silme isteği 403; listede sadece kendi alarmları görünür | INV-07 |
| FR-ALR-09 | `ALERT_MANAGE` yetkisi olmayan kullanıcı alarm kullanamaz | — | İzleyici, Admin ve Piyasa Yöneticisi token'larıyla FR-ALR-01, 06, 07'deki endpoint'ler 403 | INV-08 |

## Bildirim (NTF)

Uygulama içi bildirimler (push bildirim kapsam dışı). Bildirimi sistem oluşturur, kullanıcı okur ve siler. Her kullanıcı sadece kendi bildirimlerini görür.

**Bildirim türleri:** `PRICE_ALERT` (FR-ALR-03) · `LEAGUE_FINISHED` (FR-LGE-15) · `ORDER_FILLED`, `ORDER_REJECTED` (bekleyen emrin sonucu, FR-NTF-06)

**API:** `GET /api/v1/notifications?page=&size=` · `PUT /api/v1/notifications/{id}/read` · `PUT /api/v1/notifications/read-all` · `GET /api/v1/notifications/unread-count` · `DELETE /api/v1/notifications/{id}` · `DELETE /api/v1/notifications/read`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-NTF-01 | Kullanıcı bildirimlerini listeler | Giriş yapmış herkes | 200, sayfalı, yeniden eskiye. Sadece kendi bildirimleri; her birinde `id`, `type`, `title`, `body`, `read`, `createdAt` | B8, B9 |
| FR-NTF-02 | Kullanıcı bir bildirimi okundu yapar | Giriş yapmış herkes + sahiplik | `PUT /notifications/{id}/read` 200, `read` = true. Zaten okunmuşsa yine 200, değişiklik yok. Bildirim yoksa 404, başkasınınsa 403 | B8, INV-07 |
| FR-NTF-03 | Kullanıcı bütün bildirimlerini okundu yapar | Giriş yapmış herkes | `PUT /notifications/read-all` 200; ardından okunmamış sayısı 0. Başka kullanıcıların bildirimleri etkilenmez | B8 |
| FR-NTF-04 | Kullanıcı okunmamış bildirim sayısını görür | Giriş yapmış herkes | `GET /notifications/unread-count` 200, `{ count }`. Örnek: 3 bildirimden 1'i okunduysa `count` = 2 | B8 |
| FR-NTF-05 | Lig bitişi ve fiyat alarmı bildirim oluşturur | — (sistem) | Lig bitince ligden ayrılmamış her üyeye bir `LEAGUE_FINISHED` bildirimi (kazananın adıyla), alarm tetiklenince sahibine bir `PRICE_ALERT` bildirimi (sembol, hedef ve o anki fiyatla) oluşur | — |
| FR-NTF-06 | Bekleyen emir gerçekleşince veya reddedilince bildirim oluşur | — (sistem) | Kuyruktaki emir açılışta `FILLED` olunca `ORDER_FILLED` (sembol, adet, fiyat), `REJECTED` olunca `ORDER_REJECTED` (ret nedeniyle) bildirimi emir sahibine oluşur. Hemen gerçekleşen veya hemen reddedilen emir bildirim üretmez, sonuç zaten cevapta döner | — |
| FR-NTF-07 | Kullanıcı bir bildirimini siler | Giriş yapmış herkes + sahiplik | `DELETE /notifications/{id}` 200, `data` null; bildirim listeden kalkar. Okunmamış bildirim de silinir, okunmamış sayısı 1 azalır. Bildirim yoksa 404 (ikinci silme de 404), başkasınınsa 403 ve bildirim yerinde kalır | B21, INV-07 |
| FR-NTF-08 | Kullanıcı okunmuş bildirimlerinin hepsini siler | Giriş yapmış herkes | `DELETE /notifications/read` 200, `data` null. Okunmamış bildirimleri ve başka kullanıcıların bildirimleri kalır. Silinecek bildirim yoksa yine 200. Örnek: 3 bildirimden 2'si okunduysa listede okunmamış olan 1 bildirim kalır | B21 |

## Duyuru (ANN)

Admin ve Piyasa Yöneticisinin yayınladığı, herkesin gördüğü duyurular. Dashboard son duyuruları gösterir.

**API:** `GET /api/v1/announcements?page=&size=` · `POST /api/v1/announcements` · `PUT /api/v1/announcements/{id}` · `DELETE /api/v1/announcements/{id}`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-ANN-01 | Kullanıcı duyuruları görür | Giriş yapmış herkes | 200, sayfalı, yeniden eskiye. Her duyuruda `id`, `title`, `body`, yazarın görünen adı, `publishedAt`, `updatedAt`. Dashboard için `size=3` ile son 3 duyuru alınır | B9 |
| FR-ANN-02 | Yönetici duyuru yayınlar | `ANNOUNCEMENT_CREATE` | 200; `publishedAt` = şimdi (Clock), yazar isteği yapan kullanıcıdır. Başlık 3–100, metin 1–2.000 karakter; aykırıysa 400 | B6 |
| FR-ANN-03 | Yönetici duyuruyu düzenler | `ANNOUNCEMENT_UPDATE` | 200; başlık ve metin değişir, `updatedAt` dolar, `publishedAt` değişmez. Yetkisi olan herkes düzenleyebilir, sadece yazarı değil. Duyuru yoksa 404 | B6 |
| FR-ANN-04 | Yönetici duyuruyu siler | `ANNOUNCEMENT_DELETE` | 200; duyuru listede görünmez, aynı duyuruyu tekrar silme veya düzenleme isteği 404 | B6 |
| FR-ANN-05 | Duyuru yetkisi olmayan kullanıcı duyuru yönetemez | — | Yatırımcı ve İzleyici token'larıyla FR-ANN-02…04'teki endpoint'ler 403 | INV-08 |

## Raporlar (RPT)

Admin ve Piyasa Yöneticisi için özet istatistikler. Sadece gerçekleşen işlemler (`FILLED` emirlerin işlem kayıtları) sayılır.

**API:** `GET /api/v1/admin/reports`

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-RPT-01 | Yönetici özet raporu görür | `REPORT_READ` | 200. Alanlar: `userCount`, `activeLeagueCount`, `todayTradeCount`, `todayVolume`, `topInstruments[{symbol, tradeCount}]`, `volumeByMarket[{marketCode, volume}]` | B7 |
| FR-RPT-02 | Rapor değerleri tanımlı kurallarla hesaplanır | `REPORT_READ` | `userCount`: aktif kullanıcı sayısı. `activeLeagueCount`: `ACTIVE` lig sayısı. "Bugün": `Europe/Istanbul` takvim günü (Clock). Hacim = Σ fiyat × adet, komisyon hariç. `topInstruments`: bugün en çok işlem gören ilk 5 varlık, eşitlikte sembol alfabetik. `volumeByMarket`: bugünkü hacmin piyasalara dağılımı, piyasa koduna göre sıralı, sadece bugün işlem gören piyasalar. Her piyasanın hacmi 2 haneye yuvarlanır, `todayVolume` bunların toplamıdır. Örnek: bugün THYAO 10 @100, THYAO 5 @110, BTC 1 @2.000 → `todayTradeCount` 3, `todayVolume` 3.550; `topInstruments` [THYAO 2, BTC 1]; `volumeByMarket` [BIST 1.550, CRYPTO 2.000] | B7 |
| FR-RPT-03 | Bekleyen, reddedilen ve iptal edilen emirler rapora girmez | `REPORT_READ` | Örnekteki üç işleme ek olarak bir `REJECTED` ve bir `PENDING` emir olsa da `todayTradeCount` 3 kalır | — |
| FR-RPT-04 | `REPORT_READ` yetkisi olmayan kullanıcı raporu göremez | — | Yatırımcı ve İzleyici token'larıyla 403 | INV-08 |

## Fonksiyonel olmayan gereksinimler

Bu tablolarda "Yetki" sütununun yerinde "Doğrulama" sütunu durur: gereksinimi hangi test türü ya da pipeline adımı doğruluyor.

### Güvenlik (SEC)

| No | Gereksinim | Doğrulama | Kabul kriteri | İlgili |
|---|---|---|---|---|
| NFR-SEC-01 | Şifreler BCrypt ile saklanır | Integration | Kayıttan sonra veritabanındaki `password_hash` düz şifreye eşit değildir ve `$2` ile başlar. Hiçbir API cevabı şifre veya hash içermez | FR-USR-01 |
| NFR-SEC-02 | Şifre, JWT secret ve API anahtarı koda ya da yml dosyasına yazılmaz | Kod incelemesi | Değerler ortam değişkeninden okunur (`JWT_SECRET`, `DB_PASSWORD`, `GEMINI_API_KEY`, `GROQ_API_KEY`). Yerelde `.env` (Git'e girmez), CI'da GitHub Secrets, canlıda Render ortam değişkenleri | — |
| NFR-SEC-03 | `/api/**` JWT ile korunur, açık adresler bellidir | Integration | Tokensız erişilebilenler sadece şunlar: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `/actuator/health`, `/actuator/info`, Swagger (`/swagger-ui/**`, `/v3/api-docs/**`) ve React'in statik dosyaları. Geri kalan her `/api/**` adresi tokensız 401 (FR-AUTH-08); `/api/v1/auth/**` toptan açılmaz, `logout` korumalıdır | B18 |
| NFR-SEC-04 | Test endpoint'leri sadece `test` ve `ci` profilinde vardır | Integration | Canlı profilde `/api/test/**` adreslerinin controller'ı hiç oluşmaz; geçerli bir token'la istek 404. `test` profilinde aynı istek 200 | FR-LGE-19 |
| NFR-SEC-05 | Yetki kontrolü backend'de yapılır | Integration, AI ajanı | Her "yetkisi olmayan kullanıcı" FR'si (FR-TRD-17, FR-USR-08 …) arayüzden bağımsız, doğrudan API'ye atılan istekle 403 döner. Butonu gizlemek yeterli sayılmaz | INV-08 |
| NFR-SEC-06 | CORS açılmaz | Integration | Başka bir origin'den gelen preflight (`OPTIONS`) isteğine `Access-Control-Allow-Origin` başlığı dönmez. React aynı adresten sunulur, mobil uygulama CORS'a takılmaz | — |
| NFR-SEC-07 | Hata cevapları iç ayrıntı sızdırmaz | Integration | 500 cevabında Java sınıf adı, stack trace ve SQL metni bulunmaz, genel bir mesaj döner. Ayrıntı sadece sunucu logunda kalır | — |
| NFR-SEC-08 | Yetki kontrolü rol adına değil yetki koduna bakar | Integration | Adres seviyesinde rol kuralı yoktur (`/api/v1/admin/**` için `hasRole` gibi). Her endpoint kendi kodunu `@PreAuthorize("hasAuthority('…')")` ile ister. Örnek: Admin Yatırımcı rolüne `REPORT_READ` verince Yatırımcının aynı token'la `GET /admin/reports` isteği 200, kod geri alınınca 403 (FR-ROLE-04) | FR-ROLE-04, INV-08, B18 |

### API sözleşmesi (API)

| No | Gereksinim | Doğrulama | Kabul kriteri | İlgili |
|---|---|---|---|---|
| NFR-API-01 | Başarılı cevaplar `RootEntity` formatındadır | Integration | 200 cevabının gövdesi `{ "result": true, "data": … }` | — |
| NFR-API-02 | Bütün hata cevapları `ApiError` formatındadır | Integration | 4xx ve 5xx cevabının gövdesi `{ "status", "exception": { "hostName", "path", "createTime", "code", "message" } }`. `code` `MessageType` kodudur (`"1004"` gibi), testler ve AI ajanı hatayı bununla ayırt eder. 401 ve 403 de bu formattadır (Spring'in varsayılan hata sayfası dönmez) | — |
| NFR-API-03 | `/api/v1` sözleşmesi sadece genişler | Kod incelemesi | Yayınlanmış bir endpoint'in adresi, metodu ve JSON alanları değiştirilmez veya silinmez. Değişiklik gerekiyorsa yeni alan ya da yeni endpoint eklenir (mobil istemci kullanıyor) | — |
| NFR-API-04 | Liste endpoint'leri sabit sayfa formatıyla döner | Integration | `data` = `{ content, page, size, totalElements, totalPages }`. `page` 0'dan başlar, `size` varsayılan 20, en fazla 100; negatif `page` veya 1–100 dışı `size` 400. Örnek: 45 kayıt, `size=20` → `totalPages` 3, `page=2`'de 5 kayıt | B9 |
| NFR-API-05 | Validasyon hatası alan bazlı liste döner | Integration | 400 cevabında `exception.message` = `[{ "field", "message" }]`, hatalı her alan için bir satır. Örnek: e-postası ve şifresi geçersiz kayıt → 2 satır | B10 |
| NFR-API-06 | API Swagger ile belgelenir | Integration | `/v3/api-docs` bütün `/api/v1` endpoint'lerini içerir, `/swagger-ui` açılır ve JWT ile "Authorize" edilebilir. Canlıda da açıktır (mobil geliştirme bunu kullanır) | — |
| NFR-API-07 | Para ve fiyat ondalık sayıdır, yuvarlama kuralı sabittir | Unit | `BigDecimal`. Para (nakit, tutar, komisyon, kâr/zarar) 2 hane, fiyat 4 hane, ikisi de `HALF_UP` (S2). Ara değerler yuvarlanmaz, sadece sonuç yuvarlanır. Örnek: 3 adet @33,3333, oran 0,002 → tutar 99,9999 → 100,00, komisyon 0,1999998 → 0,20. JSON'da sayı olarak döner, metin olarak değil | FR-TRD-03 |
| NFR-API-08 | Zaman ve sabit değerlerin biçimi sabittir | Integration | Zamanlar ISO-8601, `Europe/Istanbul` saatiyle (`2026-12-21T10:00:00`). Sabit değerler İngilizce büyük harf (`BUY`, `PENDING`, `ABOVE`). Hata mesajları Türkçe | — |
| NFR-API-09 | Hiçbir API isteği 500 döndürmez | Integration, AI ajanı | Uygulama ve veritabanı ayaktayken geçersiz, eksik, sıra dışı veya aynı anda gelen istekler uygun 4xx kodunu alır, 5xx almaz. Örnek: aynı izleme listesine aynı varlığı aynı anda ekleyen iki istekten ikincisi 409 alır (FR-WCH-05) | — |

### Web arayüzü (WEB)

| No | Gereksinim | Doğrulama | Kabul kriteri | İlgili |
|---|---|---|---|---|
| NFR-WEB-01 | Uygulama tek başına açılır ve arayüzü sunar | Unit, integration | Uygulama açılır. Var olan dosya olduğu gibi döner; sayfa adresi (`/ligler/1`) yenilenince `index.html` döner, 404 vermez. Eksik dosyanın (`/olmayan.png`) yerine `index.html` dönmez. React derlenmemişse sayfa adresi bulunamaz, hata vermez | — |

### Test ortamı (TST)

| No | Gereksinim | Doğrulama | Kabul kriteri | İlgili |
|---|---|---|---|---|
| NFR-TST-01 | `test` ve `ci` profilinde fiyatı test belirler | Integration | Simülatör kapalıdır (FR-SIM-07). `POST /api/test/prices/{symbol}?price=` varlığın fiyatını hemen değiştirir, fiyat geçmişine yazar ve alarmları denetler (FR-ALR-02) | FR-SIM-07 |
| NFR-TST-02 | Testlerde zaman sabitlenir | Unit, integration | Servisler zamanı `Clock`'tan okur. Unit testte `Clock.fixed(...)`. `test` ve `ci` profilinde zaman `POST /api/test/clock?now=` ile ayarlanabilir; böylece piyasa açık/kapalı, lig başlangıcı ve bitişi gerçek saate bağlı olmaz. Örnek: `now=2026-12-21T09:00:00` → BIST kapalı, emir `PENDING` | FR-SIM-01, FR-TRD-10 |
| NFR-TST-03 | Bekleyen emirler testte beklemeden işletilebilir | Integration | `POST /api/test/orders/process-pending` FR-TRD-20 ve 21'deki işi hemen yapar. Örnek: saat 09:00'da verilen emir, saat 10:00'a alınıp bu endpoint çağrılınca `FILLED` olur | FR-TRD-20 |
| NFR-TST-04 | Testler canlı veritabanına bağlanmaz | Kod incelemesi, pipeline | Integration ve E2E testleri Testcontainers, AI ajanı CI'daki PostgreSQL servisini kullanır. Canlı veritabanının şifresi pipeline'a verilmez | — |
| NFR-TST-05 | Her ortamda PostgreSQL 16 kullanılır | Kod incelemesi | Testcontainers, `docker-compose.yml`, CI servisi ve canlı (Neon) aynı ana sürümdedir, `latest` etiketi kullanılmaz | — |
| NFR-TST-06 | `ci` profilinde her rolden hazır test kullanıcısı vardır | Pipeline (AI ajanı) | Açılışta 4 kullanıcı oluşur: Admin, Piyasa Yöneticisi, Yatırımcı (en az 2, sahiplik denemeleri için), İzleyici. Şifreler ortam değişkeninden okunur (öneri). Ayrıca örnek piyasalar, varlıklar ve fiyatlar yüklenir | — |
| NFR-TST-07 | Test adı gereksinim numarasını içerir | AI ajanı (eksik test analizi) | Her test metodunun adı veya `@DisplayName`'i en az bir `FR-`, `NFR-` veya `INV-` numarası içerir. Ajan, numarası hiçbir testte geçmeyen gereksinimleri raporlar | — |
| NFR-TST-08 | Testler kararlıdır | Pipeline | `Thread.sleep` kullanılmaz; E2E'de `WebDriverWait` ve `data-testid`. Aynı commit üzerinde pipeline art arda iki kez çalıştırılınca aynı sonucu verir | — |

### Pipeline (CI)

| No | Gereksinim | Doğrulama | Kabul kriteri | İlgili |
|---|---|---|---|---|
| NFR-CI-01 | Push ve pull request pipeline'ı otomatik başlatır | Pipeline | `main`'e push ve `main`'e açılan PR GitHub Actions'ı tetikler. PR'da deploy aşaması çalışmaz | — |
| NFR-CI-02 | Aşamalar sabit sırayla çalışır, jar bir kez üretilir | Pipeline | Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy. Test yazarı (5b) AI Agent Test (5a) ile aynı anda çalışır, Deploy ikisini de bekler; 5b'nin hatası Deploy'u durdurmaz. Jar Build'de bir kez üretilir, sonraki aşamalar ve Docker imajı aynı jar'ı kullanır (K8) | — |
| NFR-CI-03 | Bir aşama kırılırsa sonrakiler çalışmaz ve deploy olmaz | Pipeline (kırılma provası) | Bir unit testi bozulunca Unit Test kırmızı olur; Integration, E2E, AI Agent ve Deploy atlanır, canlıdaki sürüm değişmez | — |
| NFR-CI-04 | Test sonuçları GitHub'da okunabilir rapor olarak görünür | Pipeline | Her test aşamasının JUnit sonuçları (geçen, kalan, atlanan sayıları ve kalan testin adı) çalışmanın sayfasında görünür | — |
| NFR-CI-05 | Deploy'un başarısı doğrulanır | Pipeline | Deploy sonrası canlı `/actuator/health` UP ve `/actuator/info`'daki commit, test edilen commit'e (`GITHUB_SHA`) eşit olmalı. Belirli süre içinde eşleşmezse pipeline kırmızı olur. Son yeşil çalışmadan beri sadece `src/test/` değiştiyse Deploy atlanır: uygulama aynıdır, canlı son deploy edilen commit'i göstermeye devam eder. Karşılaştırılacak commit bulunamazsa deploy yapılır | — |
| NFR-CI-06 | AI ajanı kesin hatada pipeline'ı durdurur, LLM'in şüphesinde durdurmaz | Pipeline | Şu dört durumda ajan sıfırdan farklı kodla çıkar, AI Agent aşaması kırmızı olur, deploy yapılmaz: (1) Java kodu bir invariant ihlali buldu, (2) API 5xx döndü (NFR-API-09), (3) sabit bir senaryonun gereksinimden yazılmış beklenen sonucu tutmadı, (4) uygulama açılmadı veya ajan çöktü. (1)–(3)'te aynı adımlar bir kez daha çalıştırılır ve rapora "tekrarlandı" veya "tekrarlanamadı" yazılır, ikisinde de aşama kırmızıdır. LLM'in "gereksinime aykırı olabilir" bulgusu ve eksik test listesi sadece rapora yazılır | INV-01…08 |
| NFR-CI-07 | LLM kesintisi deploy'u tek başına durdurmaz, anahtar hatası durdurur | Pipeline | Ajan ana modele ulaşamazsa (kota, ağ, servis hatası) aralıklı olarak 3 kez dener, sonra yedek modele geçer. O da olmazsa LLM'siz sabit senaryolar ve invariant denetimi yine çalışır, deploy'a onlar karar verir (NFR-CI-06). Bu durumda çalışmada "AI keşfi yapılamadı" uyarısı çıkar, raporda nedeni yazar ve invariant ihlali gibi gösterilmez. LLM anahtarı eksik veya geçersizse aşama kırmızı olur, mesaj hangi anahtarın kontrol edileceğini söyler | — |
| NFR-CI-08 | AI ajanının raporu GitHub'da görünür | Pipeline | Ajanın denediği senaryolar, adımlar, bulduğu ihlaller, eksik test analizi ve log yorumu çalışmanın özet sayfasında (`$GITHUB_STEP_SUMMARY`) görünür; `ai-report.json` artifact olarak saklanır | — |
| NFR-CI-09 | AI ajanının yazdığı testler sınavdan geçip PR olur | Pipeline | Test derlenir, sağlam kodda 3 kez üst üste geçer, bilerek bozulmuş kodda (integration ve E2E'de: beklenen değeri bilerek yanlış yapılınca) kırılır, adında gereksinim numarası bulunur. Hepsini geçen test PR ile önerilir, kullanıcı birleştirir. Ajan `main`'e doğrudan yazmaz. Sağlam kodda kırılan test PR'a girmez, rapora şüpheli bulgu olarak yazılır ve PR açılmasa bile çalışmanın sayfasında uyarı olarak görünür. Şüphe deploy'u durdurmaz (NFR-CI-06) | — |
| NFR-CI-10 | Kırılan test, gereksinimi değişmediyse beklentisi değiştirilmeden onarılır | Pipeline | Unit, integration veya E2E testi kırılınca (veya test derlenmeyince) ajan durumu ayırır: kararsız, kod bozulmuş, test değişmiş, test uyumsuz, gereksinim değişmiş. İlk üçünde teste dokunmaz, olası nedeni raporlar; test değişmişse değişen satırlarını da gösterir. Son ikisinde onarımı NFR-CI-09'daki sınavdan geçirip PR ile önerir. Gereksinimin metni değişmediyse beklenen sonucu değiştiren öneriyi Java reddeder. Pipeline kırmızı kalır, deploy yapılmaz. Pull request çalışmasında sadece rapor yazılır | — |
| NFR-CI-11 | Testlerin kodun ne kadarını çalıştırdığı raporlanır | Pipeline | JaCoCo, Java kodunun satır, dal ve metot kapsamını ölçer. Çalışmanın özet sayfasında unit, integration, E2E ve toplam yüzdeleri görünür, satır satır HTML raporu artifact olarak saklanır. Rapor deploy'u durdurmaz, kapsam için alt sınır yoktur | NFR-CI-04 |

## Invariant'lar

Invariant, hangi istek gelirse gelsin her zaman doğru kalması gereken kuraldır. FR'ler tek tek istekleri sınar. Invariant'lar ise isteklerin sırası, eşzamanlılık veya beklenmedik bir kombinasyon ne olursa olsun sistemin tutarlı kaldığını sınar. Kaynak `BorsaLig.md` §12, INV-06 K10'a göre güncellendi.

**AI ajanındaki rolü:** Ajan, her araç çağrısından (emir ver, fiyat ayarla, lige katıl …) sonra aşağıdaki "Denetim" adımlarını uygular. Denetimi **LLM değil, ajanın Java kodu** yapar: LLM yanılabilir, pipeline'ı durdurma kararı deterministik kalmalı (NFR-CI-06). Ajan, her rolden hazır kullanıcılarla (NFR-TST-06) sadece API üzerinden çalışır; başkasının portföyünü göremediği için (INV-07) denetimleri kendi kullanıcılarının verisiyle yapar.

Denetimlerde kullanılan alanlar: portföy `cashBalance`, `reservedCash`, `availableCash`, `holdingsValue`, `totalValue`, `startingBalance` ve pozisyonların `quantity`, `reservedQuantity`, `currentPrice` alanları (FR-PRT-03); emir `status`, `reservedAmount` (FR-TRD-18); işlem `price`, `quantity`, `commission`, `executedAt` (FR-PRT-07); sıralama `rank`, `totalValue`, `joinedAt` (FR-LGE-12).

### INV-01 – Nakit hiçbir zaman negatif olmaz

**Tanım:** Hiçbir portföyün nakdi sıfırın altına düşmez. Bloke nakit sıfır ile nakit arasındadır.

**Denetim** (`GET /portfolios/{id}`, `GET /orders?portfolioId=`, `GET /portfolios/{id}/trades`):
1. `cashBalance` ≥ 0 ve `availableCash` ≥ 0
2. 0 ≤ `reservedCash` ≤ `cashBalance` ve `availableCash` = `cashBalance` − `reservedCash`
3. `reservedCash` = o portföydeki `PENDING` alım emirlerinin `reservedAmount` toplamı
4. Nakit korunumu: `cashBalance` = `startingBalance` − Σ alım (fiyat × adet + komisyon) + Σ satım (fiyat × adet − komisyon), işlem geçmişinden hesaplanır. Her işlemin fiyat × adet tutarı önce 2 haneye yuvarlanır (NFR-API-07), sonra toplanır

**Koruyan gereksinimler:** FR-TRD-01, 02, 19, 20, 21, 25, 27, 28 · FR-PRT-05

**Testler:** Unit (yetersiz bakiye, komisyon hesabı) ve integration (eşzamanlı alım, rollback) Faz 6'da. AI ajanı: aynı anda çok sayıda alım, kapalı piyasada bloke aşımı, fiyat değiştirip bekleyen emri işletme.

### INV-02 – Pozisyon adedi negatif olmaz, elde olandan fazla satılamaz

**Tanım:** Hiçbir pozisyonun adedi sıfırın altına düşmez, satılan adet eldeki adedi aşamaz. Bloke adet sıfır ile adet arasındadır.

**Denetim** (`GET /portfolios/{id}`, `GET /orders?portfolioId=`, `GET /portfolios/{id}/trades`):
1. Portföydeki her pozisyonda `quantity` ≥ 1 (adedi 0 olan pozisyon listelenmez, FR-TRD-06)
2. 0 ≤ `reservedQuantity` ≤ `quantity`
3. `reservedQuantity` = o varlık için `PENDING` satış emirlerinin adet toplamı
4. Adet korunumu: her varlık için `quantity` = Σ alım adedi − Σ satım adedi (işlem geçmişinden); pozisyon yoksa bu fark 0'dır

**Koruyan gereksinimler:** FR-TRD-05, 06, 07, 19, 21, 26, 27, 28 · FR-PRT-05

**Testler:** Unit (fazla satış) ve integration (aynı anda iki satış, `@Version`) Faz 6'da. AI ajanı: elde olandan fazla satış, aynı anda paralel satışlar, bloke adedin üstünde satış.

### INV-03 – Toplam varlık = nakit + hisselerin güncel değeri

**Tanım:** Portföyün toplam değeri, nakdi (bloke dahil) ile pozisyonların güncel fiyatla değerinin toplamına eşittir. Lig sıralaması da aynı değeri kullanır.

**Denetim** (`GET /portfolios/{id}`, `GET /instruments/{id}`, `GET /leagues/{id}/ranking`):
1. Her pozisyonda `marketValue` = `quantity` × `currentPrice`, ve `currentPrice` aynı anda `GET /instruments/{id}`'deki fiyata eşit (ci'da simülatör kapalı olduğu için fiyat sabittir)
2. `holdingsValue` = Σ `marketValue`
3. `totalValue` = `cashBalance` + `holdingsValue` (2 hane, NFR-API-07)
4. Lig portföyü için sıralamadaki `totalValue` = portföy cevabındaki `totalValue`

**Koruyan gereksinimler:** FR-TRD-02, 04, 05 · FR-PRT-04, 05 · FR-LGE-12

**Testler:** Unit (hesaplama servisi, elle hesaplanmış örnekler) ve integration (alım sonrası portföy cevabı) Faz 6'da. AI ajanı: fiyatı değiştirip portföyü ve sıralamayı yeniden okuma.

### INV-04 – Ligdeki herkes aynı bakiyeyle başlar

**Tanım:** Bir ligin bütün üyelerinin lig portföyü, ligin `startingBalance` değeriyle açılır. Lig başladıktan sonra kimse katılamaz ve başlangıç bakiyesi değişmez.

**Denetim** (`GET /leagues/{id}`, `GET /portfolios?leagueId=`, `GET /leagues/{id}/ranking`):
1. Ajanın her kullanıcısı için lig portföyünün `startingBalance`'ı = ligin `startingBalance`'ı
2. Katıldıktan hemen sonra, henüz işlem yokken `cashBalance` = `startingBalance` ve pozisyon yok
3. `PENDING` ligde sıralamadaki her `totalValue` = `startingBalance`
4. Lig `ACTIVE` olduktan sonra katılma isteği 422 ve üye sayısı değişmez

**Koruyan gereksinimler:** FR-TRD-14 · FR-LGE-01, 03, 05, 07, 14

**Testler:** Unit (lig durum kuralları) ve integration (katılım, başlamış lige katılım) Faz 7'de. AI ajanı: lig başladıktan sonra katılma, başlangıç bakiyesini değiştirmeye çalışma, lig başlamadan emir verme.

### INV-05 – Lig sıralaması toplam varlığa göre doğru dizilir

**Tanım:** Sıralama toplam varlığa göre büyükten küçüğe dizilir. Eşitlikte önce katılan öndedir. Ligden ayrılan üye sıralamada yer almaz, biten ligin sıralaması bitiş anındaki değerlerle sabittir.

**Denetim** (`GET /leagues/{id}/ranking`):
1. `rank` değerleri 1, 2, …, n; tekrar ve boşluk yok
2. Ardışık her iki satırda: önceki `totalValue` > sonraki `totalValue`, ya da eşitse önceki `joinedAt` ≤ sonraki `joinedAt`
3. Lig bitmemişse, ajanın kullanıcıları için satırdaki `totalValue` = kendi lig portföyünün `totalValue`'su (INV-03). Biten ligde aranmaz: sıralama sabitlenir, portföy canlı fiyatla hesaplanmaya devam eder
4. Ayrılan üye (FR-LGE-23) listede yok
5. `FINISHED` ligde sıralama, fiyat değiştirildikten sonra da aynı kalır (FR-LGE-16)

**Koruyan gereksinimler:** FR-LGE-12, 13, 14, 16, 23

**Testler:** Unit (sıralama ve eşitlik kuralı, elle hesaplanmış örnekler) ve integration (zamanlanmış bitiş) Faz 7'de. E2E: fiyat değişince sıralamanın güncellenmesi (Faz 9). AI ajanı: eşit toplam varlık oluşturma, fiyat değiştirip sıralamayı yeniden okuma.

### INV-06 – Biten ligde işlem yapılamaz, kapalı piyasada işlem gerçekleşmez

**Tanım:** Bitmiş (ya da bitiş zamanı geçmiş) bir ligin portföyüyle emir verilemez ve gerçekleşmez. Kapalı piyasada verilen emir reddedilmez, kuyrukta bekler; işlem (trade) sadece piyasa açıkken gerçekleşir (K10).

**Denetim** (`GET /portfolios/{id}/trades`, `GET /orders?portfolioId=`, `GET /markets`, `GET /leagues/{id}`):
1. Her işlemin `executedAt` anı, varlığın piyasasının açık olduğu bir ana denk gelir (FR-SIM-01 kuralı `GET /markets`'teki saatlerle uygulanır)
2. Lig `FINISHED` olduktan sonra o ligin portföylerinde yeni `FILLED` emir ve yeni işlem kaydı yok; yeni emir isteği 422
3. Lig bittikten sonra o ligin portföylerinde `PENDING` emir kalmaz, hepsi `CANCELLED` olur (FR-TRD-24)
4. Piyasa kapalıyken verilen emir `PENDING` olur, `FILLED` olmaz; piyasa açılıp bekleyen emirler işletilince (NFR-TST-03) `FILLED` veya `REJECTED` olur

**Koruyan gereksinimler:** FR-SIM-01 · FR-TRD-10, 13, 20, 21, 24 · FR-LGE-18, 25

**Testler:** Kapalı piyasa ve kuyruk Faz 6'da, biten lig Faz 7'de (unit ve integration). AI ajanı: saati değiştirip (NFR-TST-02) kapalı piyasaya emir, ligi bitirip (FR-LGE-19) emir verme.

### INV-07 – Kullanıcı başkasının portföyünü göremez ve değiştiremez

**Tanım:** Kullanıcı başka bir kullanıcının portföyünü, emirlerini, işlem geçmişini, izleme listesini, alarmlarını ve bildirimlerini göremez, değiştiremez. Admin de bu verileri göremez.

**Denetim** (iki Yatırımcı ile: A ve B):
1. B'nin token'ıyla A'nın portföyüne, emirlerine, işlem geçmişine, izleme listesine, alarmına ve bildirimine yapılan her okuma ve değiştirme isteği 403
2. Bu isteklerden önce ve sonra A'nın portföyü (`cashBalance`, pozisyonlar) ve emir listesi aynıdır
3. B'nin liste cevaplarında (emirler, alarmlar, bildirimler) A'ya ait kayıt yoktur

**Koruyan gereksinimler:** FR-TRD-16, 18, 22 · FR-PRT-06, 07 · FR-WCH-07 · FR-ALR-08 · FR-NTF-02, 07

**Testler:** Integration (başkasının portföyüne erişim reddi) Faz 6'da, diğer modüller kendi fazlarında. AI ajanı: başka kullanıcının id'leriyle bütün sahiplik gerektiren endpoint'leri deneme.

### INV-08 – Yetkisi olmayan rol emir veremez; backend 403 döner

**Tanım:** Gerekli yetki koduna sahip olmayan kullanıcı, arayüzü atlayıp API'ye doğrudan istek atsa da işlemi yapamaz; cevap 403'tür ve hiçbir şey değişmez. Yetki değişikliği açık oturumda bir sonraki istekte geçerli olur.

**Denetim:**
1. İzleyici, Admin ve Piyasa Yöneticisi token'larıyla geçerli bir `POST /orders` 403; emir kaydı oluşmaz
2. Yetki kodu gerektiren her endpoint, o koda sahip olmayan rolün token'ıyla 403 (rol-yetki tablosuna göre)
3. Bir rolden yetki kodu çıkarılınca o roldeki kullanıcının aynı token'la isteği 403, geri eklenince 200 (FR-ROLE-04)

**Koruyan gereksinimler:** FR-USR-04, 08 · FR-ROLE-04, 06 · FR-MKT-13 · FR-SIM-11 · FR-TRD-17 · FR-PRT-08 · FR-LGE-20 · FR-WCH-08 · FR-ALR-09 · FR-ANN-05 · FR-RPT-04 · NFR-SEC-05, 08

**Testler:** Integration (yetkisiz rolde 403) Faz 4'te başlar, her modül kendi fazında ekler; INV-08'in emir kısmı Faz 6'da. AI ajanı: her rolle bütün yönetim ve emir endpoint'lerini deneme, yetki değişikliğinin hemen etkili olması.

### Kapsama tablosu

Her invariant'ı koruyan gereksinimler. Bu tablo FR tablolarının "İlgili" sütunundan çıkarılır; ikisi tutarlı olmalıdır (doğrulama komutu: `docs/prompts/03-gereksinimler.md`). NFR-CI-06 bütün invariant'lar için pipeline'ı durdurma kuralıdır, tabloda ayrıca yazılmaz.

| INV | Koruyan gereksinimler | Faz |
|---|---|---|
| INV-01 | FR-TRD-01, 02, 19, 20, 21, 25, 27, 28 · FR-PRT-05 | 6 |
| INV-02 | FR-TRD-05, 06, 07, 19, 21, 26, 27, 28 · FR-PRT-05 | 6 |
| INV-03 | FR-TRD-02, 04, 05 · FR-PRT-04, 05 · FR-LGE-12 | 6, 7 |
| INV-04 | FR-TRD-14 · FR-LGE-01, 03, 05, 07, 14 | 7 |
| INV-05 | FR-LGE-12, 13, 14, 16, 23 | 7 |
| INV-06 | FR-SIM-01 · FR-TRD-10, 13, 20, 21, 24 · FR-LGE-18, 25 | 6, 7 |
| INV-07 | FR-TRD-16, 18, 22 · FR-PRT-06, 07 · FR-WCH-07 · FR-ALR-08 · FR-NTF-02, 07 | 6, 8, 11 |
| INV-08 | FR-USR-04, 08 · FR-ROLE-04, 06 · FR-MKT-13 · FR-SIM-11 · FR-TRD-17 · FR-PRT-08 · FR-LGE-20 · FR-WCH-08 · FR-ALR-09 · FR-ANN-05 · FR-RPT-04 · NFR-SEC-05, 08 | 4–8 |

## Kapsam dışı

Aşağıdakiler bilerek yapılmaz ve gereksinim numarası almaz (`BorsaLig.md` §21, `AGENTS.md` kesin kural 5):

- Limit emir ve diğer emir tipleri (sadece MARKET)
- Gerçek piyasa verisi (fiyatlar kendi simülatörümüzden gelir)
- WebSocket (istemciler periyodik istek atar)
- Push bildirim (uygulama içi bildirim yeterli)
- Flutter web, iOS
- Refresh token, kullanıcıya özel lig daveti, günlük sıralama geçmişi (isteğe bağlı tablolar)
- Ayrı bir test/staging ortamı (bir aşama kırılırsa deploy yapılmaz, canlı son sağlam sürümde kalır)

## Açık sorular

| # | Soru | Öneri | Durum |
|---|---|---|---|
| S1 | Sadece piyasa emri var ve emir anında gerçekleşiyor. Kapalı piyasaya emir reddedilirse iptal edilecek bekleyen emir hiç oluşmaz. `ORDER_CANCEL` ne işe yarar? | (a) İptali kaldırmak. (b) Kapalı piyasada emri kuyruğa almak | **Kapandı (21 Ara): (b).** Gerçek borsadaki gibi emir `PENDING` bekler, piyasa açılınca sırayla gerçekleşir (FR-TRD-10, 20–24). `PLAN.md` K10, `BorsaLig.md` §12 ve INV-06 güncellendi |
| S2 | Tutarlar ve komisyon kaç haneye, hangi yöntemle yuvarlanır? | Para 2 hane `HALF_UP`, fiyat 4 hane | **Kapandı (21 Ara): öneri kabul.** P-3.6'da NFR-API'ye yazılacak |
| S3 | FR-TRD-14 (başlamamış ligde emir yok) kaynaklarda yoktu | Kural olarak kalsın | **Kapandı (21 Ara): öneri kabul,** "(öneri)" işareti kaldırıldı |
| S4 | İş kuralı nedeniyle reddedilen emir saklansın mı? | Saklanmasın | **Kapandı (21 Ara): saklansın.** Midas'taki gibi `REJECTED` durumu ve ret nedeniyle emir geçmişinde görünür. Ortak kurala istisna olarak yazıldı. 400/401/403/404 kayıt oluşturmaz |
| S5 | Bekleyen emir nakdi ve adedi bloke etsin mi? | Etmesin | **Kapandı (21 Ara): bloke etsin,** bankalardaki gibi. Kullanılabilir nakit ve kullanılabilir adet kavramları eklendi (FR-TRD-25…27). Portföy cevabında bu alanlar P-3.3'te (PRT) yazılacak |
| S6 | FR-TRD-24 (lig bitince bekleyen emirler iptal) kaynaklarda yoktu | Kalsın | **Kapandı (21 Ara): öneri kabul,** "(öneri)" işareti kaldırıldı |
| S7 | Çıkışta sunucu token'ı geçersiz kılsın mı? Kılmazsa çalınan bir token 24 saat kullanılabilir | Kılmasın. Kaynaklarda çıkışta token cihazdan silinir (§15, mobil M5), refresh token ve kara liste kapsam dışı. Pasifleştirme token'ı zaten hemen geçersiz kılar (FR-AUTH-11). Risk raporda belirtilir | **Kapandı (21 Ara): öneri kabul** |
| S8 | Kullanıcı silme ne anlama gelir? Geçmişi (emir, portföy, lig) olan kullanıcı silinirse lig sıralaması ve raporlar bozulur | FR-USR-07: geçmişi olmayan silinir, olan silinemez (422) ve pasifleştirilir | **Kapandı (21 Ara): öneri kabul** |
| S9 | Roller sabit mi (4 rol), yoksa admin yeni rol oluşturup silebilsin mi? `BorsaLig.md` §11'de "CRUD /admin/roles" yazıyor | Sabit kalsın, admin sadece rollerin yetki listesini değiştirsin (FR-ROLE-03). Yeni rol, ekranlarda ve testlerde karşılığı olmayan bir durum yaratır. Mobilin "rol ve yetki yönetimi" ekranı yetki atamasıyla karşılanır | **Kapandı (21 Ara): öneri kabul.** `BorsaLig.md` §11'deki "CRUD /admin/roles" P-3.8'de düzeltilecek |
| S10 | Piyasaların para birimi farklı (`markets.currency`: BIST TRY, NASDAQ USD …), portföyde ise tek bir nakit var. 10 USD'lik hisse 10 TL'lik nakitle mi alınır? | Simülasyonda bütün fiyatlar ve nakit tek bir sanal para biriminde (TL) tutulur, kur dönüşümü yapılmaz. `currency` alanı sadece bilgi olarak gösterilir. Kur dönüşümü kur tablosu ve FX fiyatlarıyla bağ gerektirir, iş büyür | **Kapandı (21 Ara): öneri kabul.** Bütün tutarlar sanal TL |
| S11 | Hafta sonu piyasalar kapalı mı? Veri modelinde sadece açılış ve kapanış saati var | Gerçek borsadaki gibi kapalı: piyasaya `weekend_open` (hafta sonu açık mı) alanı eklenir, CRYPTO için açık, diğerleri için kapalı. Demo günleri hafta içi olduğu için diğer seçenek (hafta sonu kuralı yok) de olur | **Kapandı (21 Ara): öneri kabul,** FR-SIM-01'e yazıldı. `weekend_open` alanı P-3.8'de veri modeline eklenecek |
| S12 | Kişisel portföy ne zaman ve hangi bakiyeyle açılır? Kaynaklarda bakiye yok | Kayıtta otomatik, 100.000 nakitle (FR-PRT-01). Yeniden doldurma (reset) yok | **Kapandı (21 Ara): öneri kabul** |
| S13 | Lig silinebilir mi, üye ligden kendisi ayrılabilir mi? Kaynaklarda ikisi de yok | OWNER `PENDING` ligi silebilsin (üyelikler ve lig portföyleri de silinir), başlamış lig silinemesin. Üye kendisi ayrılamasın, OWNER çıkarır (FR-LGE-09). Silme, mobil ödevin istediği CRUD'u lig için tamamlar | **Kapandı (21 Ara):** OWNER başlamamış ligi silebilir (FR-LGE-21). Kullanıcının kararıyla üye de ligden ayrılabilir (FR-LGE-22…24) |
| S14 | LLM'e ulaşılamazsa (kota, ağ, servis kesintisi) deploy durmalı mı? | Faz 10'da konuşulacak (`PLAN.md` Faz 10 "Konuşulacaklar"). Kod tarafının kararı değil, pipeline politikası | **Kapandı (26 Ara): kademeli geçiş.** Ana model → yedek model → LLM'siz sabit senaryolar. Anahtar hatası deploy'u durdurur. NFR-CI-07'ye yazıldı, `PLAN.md` K15 |
| S15 | Pasif varlığa alarm kurulabilsin mi, pasif varlık izleme listesine eklenebilsin mi? Simülatör pasif varlığın fiyatını değiştirmez, alarmı hiç çalmaz | Alarm 422, izleme listesine eklenebilir | **Kapandı (24 Ara): öneri kabul,** FR-ALR-01 ve FR-WCH-05'e yazıldı |
| S16 | FR-USR-06 sadece Admin'in kendisini koruyordu. İki Admin aynı anda birbirini pasifleştirirse ya da `USER_UPDATE` verilen başka bir rol tek Admin'i pasifleştirirse sistem yöneticisiz kalır | Son aktif Admin pasifleştirilemez, silinemez, rolü değiştirilemez (422) | **Kapandı (24 Ara): öneri kabul,** FR-USR-06'ya yazıldı |
| S17 | Canlıda ilk Admin nasıl açılacak? Kayıt hep Yatırımcı açar, hazır kullanıcılar sadece `ci` profilindedir | Hesap normal kayıtla açılır, rolü veritabanında bir sorguyla `ADMIN` yapılır. Kod yazılmaz | **Kapandı (24 Ara): öneri kabul.** Sorgu `docs/prompts/10-duyuru-yonetim-rapor.md` "Doğrulama" bölümünde |
