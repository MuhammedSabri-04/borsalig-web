# BorsaLig – Sanal Borsa ve Yatırım Ligi (YDG + Mobil Ortak Proje)

> Bu doküman, BorsaLig projesi hakkında yapılan planlama konuşmasının güncel özetidir ve başka bir yapay zekâ asistanına bağlam olarak verilmek üzere hazırlanmıştır. **Buradaki kararlara bağlı kal; bir kararı değiştirmen gerekiyorsa önce sor.** "Taslak" ve "isteğe bağlı" olarak işaretlenen kısımlar henüz kesinleşmemiştir.

---

## 1. Bağlam

- **Öğrencinin bildikleri:** Java, Spring Boot, Docker, HTML, CSS, PHP. JWT'yi kısa çaplı biliyor. Flutter, Dart ve test otomasyonu bu dönem yeni öğreniliyor.
- **Çalışma şekli:** Kodların büyük kısmını yapay zekâ yazacak. Öğrenci yönetecek, çalıştıracak, kontrol edecek ve kodu anlayacak (demoda soru gelebilir).
- **Öğrencinin backend kod stili (önceki projelerinden):**
  - `controller` + `controller/impl`, `service` + `service/impl` (arayüz + implementasyon)
  - `repository`, `model`, `dto`
  - `exception` (`BaseException`, `ErrorMessage`, `MessageType`) ve `handler` (`GlobalExceptionHandler`, `ApiError`)
  - Generic cevap sarmalayıcı `RootEntity`, `RestBaseController`
  - `scheduled`, `starter`, `config` (`AppConfig`, `SecurityConfig`), `jwt` (`JwtService`, `JwtAuthenticationFilter`)

### İki ders, tek proje
BorsaLig iki dersin ortak projesidir:

| Ders | Bu derste değerlendirilecek kısım | Excel son tarihi |
|---|---|---|
| **YDG** – CI/CD ve Yapay Zekâ Destekli Yazılım Test Otomasyonu | Spring Boot backend + web arayüzü + CI/CD pipeline (unit, integration, Selenium E2E, AI ajan testi, deploy) | 9 Aralık 2026 Çarşamba 23:59 |
| **Mobil** – Flutter ile Mobil Uygulama Geliştirme (PDD) | Flutter uygulaması + PDD dokümantasyonu (aynı backend'i kullanır) | 10 Aralık 2026 Perşembe 23:59 |

- **Hoca izni:** İki hocadan da ortak proje için izin istenecek. Bir hoca izin vermezse **yedek plan:** YDG için ayrı bir proje olan "LotMatik – Halka Arz Talep ve Lot Dağıtım Simülatörü" (Spring Boot + Thymeleaf; sanal halka arzlara talep girilip lotların eşit/oransal yöntemle dağıtılması), mobil için BorsaLig tek başına (kendi Spring Boot backend'iyle).
- **Kontrol günleri:** Büyük ihtimalle iki dersin demo günleri farklı olacak.

### Karar geçmişi (kısaca)
- Önce iki ayrı proje planlandı (YDG: LotMatik, Mobil: BorsaLig).
- Ortak backend fikri, "bir taraftaki hata diğerine yansır" endişesiyle bir kez reddedildi.
- Sonra iş yükünü azaltmak için ortak projeye karar verildi. Riskler aşağıdaki "ortak projenin kuralları" ile yönetilecek.

---

## 2. Ödev şartları (özet)

### YDG
Teknolojiler: Java, web uygulaması, JUnit, Selenium, bir CI/CD platformu, ücretsiz veya yerel LLM. Listedeki teknolojiler öneridir, ihtiyaca göre farklı araçlar kullanılabilir.

```
Code Commit -> (Build) -> Unit Test -> Integration Test -> E2E Test -> AI Agent Test -> Deploy
```

Herhangi bir aşama başarısız olursa pipeline durmalı, deploy yapılmamalı ve hata raporlanmalı.

| Aşama | Beklenenler |
|---|---|
| Code Commit | Git ile yönetim, push ile pipeline'ın otomatik tetiklenmesi |
| Unit Test | JUnit ile sınıf/metot testleri, başarılı ve başarısız sonuçların raporlanması |
| Integration Test | Katmanlar arası etkileşim, veritabanı ve servis entegrasyonu, API çağrıları ve veri akışı |
| E2E Test | Selenium ile **web arayüzü** üzerinden kullanıcı senaryolarının baştan sona doğrulanması |
| AI Agent Test | Gereksinimlerden senaryo üretme, mevcut testlerdeki eksikleri bulma, senaryoları çalıştırma, beklenmeyen davranışları tespit etme, anlamlı rapor üretme, hata durumunda logları inceleyip olası nedeni yorumlama |
| Deploy | Otomatik build, paketleme, test veya canlı ortama dağıtım, deploy'un başarılı olduğunun doğrulanması |

### Mobil
- Flutter + Dart. Android veya iOS'tan en az biri (ikisi birden teşvik ediliyor).
- Online backend. Mock veya statik veri kabul edilmez.
- **En az 15 tablo:** anlamlı ilişkiler, veri bütünlüğü, CRUD, veri modelinin PDD'de tanımlanması
- **En az 15 ekran:** anlamlı navigasyon, backend entegrasyonu, Loading / Error / Empty durumları, responsive tasarım, UX
- **Authentication:** kayıt, giriş/çıkış, oturum yönetimi, kimlik bilgilerinin güvenli yönetimi, korumalı alanlara erişim engeli
- **Authorization:** rol bazlı, ekran/modül bazlı ve işlem bazlı (CRUD) yetki; **yetki kurallarının backend'de de uygulanması** (sadece buton gizlemek yetmez)
- **Çoklu rol:** birden fazla rol, role göre farklı ekran/menü, merkezi rol-yetki yönetimi
- **PDD (en önemli şart):** md/txt dokümanlar; genel bakış, gereksinimler, mimari, veritabanı, UI/UX, auth dokümanları; modül dokümanları; prompt dokümanları; prompt'ların hangi aşamada verildiğinin kaydı; gereksinim → prompt → kod → test izlenebilirliği; aynı dokümanlarla benzer çıktıların tekrar elde edilebilmesi; önce gereksinim, sonra kod; üretilen kodun incelenip test edilmesi

---

## 3. Proje fikri

Kullanıcılar sanal bakiyeyle farklı piyasalarda hisse alıp satar ve portföylerini takip eder. Asıl fark **yatırım ligleri:** Arkadaşlar bir lig kurar, herkes aynı başlangıç bakiyesiyle başlar ve örneğin bir hafta sonunda toplam varlığı en yüksek olan kazanır. Gerçek para ve yatırım tavsiyesi yoktur.

Temel özellikler:
- **Piyasalar:** BIST, ABD hisseleri, kripto, döviz gibi simüle piyasalar. Her piyasanın işlem saati ve komisyon oranı var.
- **Al-sat ve portföy:** emir verme, bakiye kontrolü, ortalama maliyet, kâr/zarar
- **Ligler:** aynı başlangıç bakiyesi, belirli süre, izin verilen piyasalar, **her lig için ayrı portföy**
- **Diğer:** izleme listesi, fiyat alarmı, uygulama içi bildirimler, duyurular

---

## 4. Excel bilgileri

**YDG**
- **Proje Adı:** BorsaLig – Sanal Borsa ve Yatırım Ligi (Web + API)
- **Açıklama:** Kullanıcıların sanal bakiyeyle farklı piyasalarda hisse alıp satabildiği, arkadaşlarıyla aynı başlangıç bakiyesiyle yatırım ligleri kurup yarışabildiği Spring Boot tabanlı web uygulaması ve REST API. Proje; JUnit ile birim, Testcontainers ile entegrasyon, Selenium ile uçtan uca testler ve portföy tutarlılığını denetleyen LLM tabanlı bir AI test ajanından oluşan GitHub Actions CI/CD pipeline'ı ile geliştirilecektir.
  - Web arayüzü React ile yapılırsa: "Spring Boot tabanlı web uygulaması" yerine "Spring Boot ve React tabanlı web uygulaması".
- **Repo:** `https://github.com/<kullanici-adi>/borsalig-web`

**Mobil**
- **Proje Adı:** BorsaLig Mobil – Sanal Borsa ve Yatırım Ligi
- **Açıklama:** Kullanıcıların sanal bakiyeyle hisse alıp satabildiği, portföyünü takip edebildiği ve arkadaşlarıyla haftalık yatırım liglerinde yarışabildiği Flutter tabanlı mobil uygulama. Uygulama; JWT ile korunan online bir REST API, 15'ten fazla ilişkili tablo, admin / piyasa yöneticisi / yatırımcı / izleyici rollerine dayalı ekran ve işlem bazında yetkilendirme ile PDD yaklaşımıyla hazırlanan kapsamlı dokümantasyon içerecektir.
- **Repo:** `https://github.com/<kullanici-adi>/borsalig-mobile`

---

## 5. Mimari

Tek backend, iki istemci:

```
REPO 1: borsalig-web  (YDG)
├─ Spring Boot backend
│   ├─ REST API (/api/v1/**, JWT)   ← Flutter, web (React seçilirse) ve AI ajanı buraya bağlanır
│   ├─ Web arayüzü                  ← tarayıcı ve Selenium buradan girer (Thymeleaf veya React, bkz. Bölüm 7)
│   └─ PostgreSQL
├─ docs/requirements.md             ← numaralı gereksinimler (AI ajanı okur)
├─ ai-agent/                        ← ayrı Maven projesi, çalıştırılabilir (fat) jar
├─ Dockerfile
└─ .github/workflows/pipeline.yml   → testler geçerse canlıya deploy

REPO 2: borsalig-mobile  (Mobil)
├─ Flutter uygulaması (lib/core, models, services, repositories, providers, screens, widgets)
├─ docs/                            ← PDD dokümanları (backend API'sini de kapsar)
└─ README.md                        ← backend reposunun linki ve canlı API adresi
```

- Backend'in canlıya çıkması YDG pipeline'ının **Deploy** aşamasıyla olur. Bu aynı zamanda mobil ödevin "online backend" şartını karşılar.
- Ayrı repolar sayesinde Flutter'daki değişiklikler Java pipeline'ını tetiklemez.

### Ortamlar
| Ortam | Veritabanı | Kullanan |
|---|---|---|
| Yerel | Docker Compose ile PostgreSQL | Geliştirme |
| CI | Her çalışmada sıfırdan açılan geçici PostgreSQL (Testcontainers / GitHub Actions servisi) | Testler, AI ajanı |
| Test ortamı (isteğe bağlı) | Ayrı veritabanı | Pipeline otomatik deploy eder, önce burada kontrol edilir |
| Canlı | Gerçek veritabanı | Flutter uygulaması, demolar |

Ortamı Spring profilleri seçer (`application-ci.yml`, canlıda ortam değişkenleri).

---

## 6. Ortak projenin kuralları

1. **API sözleşmesi:** `/api/v1/` altındaki mevcut alanlar ve endpoint'ler değiştirilmez. Değişiklik gerekirse yenisi eklenir. Sebep: YDG pipeline'ı Flutter'ı test etmez. Backend'deki bir alan adı değişikliği bütün testlerden geçip Flutter'ı bozabilir. API dokümantasyonu springdoc-openapi ile otomatik üretilir.
2. **Testler canlı veritabanına asla dokunmaz:** Testler veri oluşturur ve AI ajanı bilerek tuhaf senaryolar dener. Bunlar canlı veriyi kirletir, testlerin temiz bir başlangıca ihtiyacı vardır ve canlı şifrenin pipeline'a verilmesi güvenlik riski olur.
3. **Test endpoint'leri sadece `test` ve `ci` profillerinde açıktır:** `@Profile({"test", "ci"})`. Canlıda var olsalar herkes fiyatları değiştirip ligde birinci olabilirdi.
4. **Demodan önce kod dondurma:** Her iki demodan 1-2 gün önce `main`'e push yapılmaz, çünkü her push testlerden geçerse canlıya çıkar ve testler her hatayı yakalayamaz. Çalışmaya ayrı bir dalda (`gelistirme` gibi) devam edilir, demo sonrası `main`'e birleştirilir.

---

## 7. Teknoloji yığını

| Alan | Seçim |
|---|---|
| Backend | Java 21, Spring Boot (en güncel kararlı sürüm), Maven, YAML konfigürasyon |
| Veritabanı | PostgreSQL |
| Güvenlik | Spring Security + JWT (JJWT), BCrypt, `@EnableMethodSecurity` + `@PreAuthorize` |
| API dokümantasyonu | springdoc-openapi |
| Web arayüzü | **Thymeleaf veya React** (aşağıda) |
| Unit test | JUnit 5 + Mockito |
| Integration test | Spring Boot Test, MockMvc, Testcontainers (PostgreSQL) |
| E2E | Selenium, headless Chrome |
| AI ajanı | Java (LangChain4j veya Spring AI), ücretsiz bir LLM API'si veya Ollama |
| CI/CD | GitHub Actions |
| Deploy | Docker imajı → GitHub Container Registry → ücretsiz barındırma servisi (Render gibi), HTTPS |
| Mobil | Flutter, Riverpod, go_router, dio, flutter_secure_storage, bir grafik kütüphanesi (fl_chart gibi) |
| Anlık fiyat (web ve mobil) | 3-5 saniyede bir periyodik istek. WebSocket gerekmez. |

Backend Spring Boot olmak zorunda, çünkü YDG Java ve JUnit/integration testleri istiyor. Firebase/Supabase bu senaryoda kullanılamaz.

### Web arayüzü seçeneği: Thymeleaf veya React
İki seçenek de kabul. Karar öğrencinin. Flutter web kullanılmaz: Sayfayı HTML elemanları yerine çizim yüzeyiyle oluşturduğu için Selenium ile test etmek zor ve kararsız.

| | Thymeleaf | React |
|---|---|---|
| Öğrenme yükü | Düşük (HTML'e yakın) | Yüksek (JavaScript + React) |
| Güvenlik | İki zincir: `/api/**` için JWT, sayfalar için form login (session) | Tek zincir: her şey JWT |
| Mimari | Sayfalar sunucuda üretilir, service katmanını doğrudan kullanır | Web de Flutter gibi aynı REST API'yi kullanır |
| Anlık fiyat ve grafik | Sayfaya küçük bir JavaScript (fetch + Chart.js gibi) eklenir | Doğal (Recharts gibi) |
| Selenium | Sayfa hazır gelir, test basit | Veri sonradan yüklenir: `WebDriverWait` ve `data-testid` şart |
| Repo / build | Tek Spring Boot uygulaması | `frontend/` klasörü (Vite). `frontend-maven-plugin` ile Maven build sırasında derlenip Spring Boot'un `static` klasörüne gömülür. Tek uygulama, tek deploy, CORS gerekmez. |
| Ek dikkat | – | Sayfa yönlendirmesi için API dışı adresleri `index.html`'e yönlendiren controller ya da `HashRouter`. JWT `localStorage`'da tutulursa XSS riski olduğu raporda belirtilir. JavaScript yeterli, TypeScript şart değil. |

**Web arayüzü sayfaları** (her iki seçenekte de; Selenium'un test edeceği yatırımcı akışı mutlaka web'de olmalı):
giriş, kayıt, piyasalar, varlık detayı + emir verme, portföy, işlem geçmişi, liglerim, lig oluştur / koduyla katıl, lig detayı ve sıralama, admin/piyasa yöneticisi paneli (varlık yönetimi + demo kontrolleri).

---

## 8. Roller ve yetkiler

### Global roller
| Rol | Mobil ödevdeki karşılığı | Kısa tanım |
|---|---|---|
| Admin | Sistemin genel yönetimi | Kullanıcı, rol ve yetki yönetimi |
| Piyasa Yöneticisi | Belirli modülleri yöneten kullanıcı | Piyasa ve varlık yönetimi, piyasa olayları, simülatör kontrolü, duyurular, raporlar |
| Yatırımcı | Standart işlemleri yapan kullanıcı | Al-sat, portföy, lig, izleme listesi, alarm |
| İzleyici | Sadece görüntüleyen kullanıcı | Piyasaları, lig sıralamalarını ve duyuruları görür, işlem yapamaz |

### Yetki matrisi
| İşlem | Admin | Piyasa Yön. | Yatırımcı | İzleyici |
|---|---|---|---|---|
| Piyasa ve varlıkları görüntüleme | ✓ | ✓ | ✓ | ✓ |
| Lig sıralamasını görüntüleme | ✓ | ✓ | ✓ | ✓ |
| Emir verme / kendi emrini iptal | – | – | ✓ | – |
| Lig oluşturma / katılma | – | – | ✓ | – |
| İzleme listesi ve alarm | – | – | ✓ | – |
| Varlık ve piyasa ekleme/düzenleme/silme | ✓ | ✓ | – | – |
| Piyasa olayı, simülatörü durdurma | ✓ | ✓ | – | – |
| Duyuru yayınlama | ✓ | ✓ | – | – |
| Raporlar | ✓ | ✓ | – | – |
| Kullanıcı yönetimi | ✓ | – | – | – |
| Rol ve yetki yönetimi | ✓ | – | – | – |

### Uygulama şekli
- `User.getAuthorities()` hem rolü (`ROLE_ADMIN` gibi) hem de rolün yetki kodlarını döndürür.
- Kontroller yetki koduyla yapılır: `@PreAuthorize("hasAuthority('ORDER_CREATE')")`. Adres seviyesinde rol kuralı (`hasRole`) yazılmaz, yoksa admin'in rol yetkilerini değiştirmesi işe yaramaz (NFR-SEC-08, mobil B18).
- Yetki kodu örnekleri: `USER_READ`, `USER_CREATE`, `USER_UPDATE`, `USER_DELETE`, `ROLE_MANAGE`, `MARKET_MANAGE`, `INSTRUMENT_CREATE`, `INSTRUMENT_UPDATE`, `INSTRUMENT_DELETE`, `MARKET_EVENT_TRIGGER`, `ANNOUNCEMENT_CREATE`, `ORDER_CREATE`, `ORDER_CANCEL`, `PORTFOLIO_READ`, `LEAGUE_CREATE`, `LEAGUE_JOIN`, `LEAGUE_READ`, `WATCHLIST_MANAGE`, `ALERT_MANAGE`, `REPORT_READ`
- Roller `role_permissions` tablosuyla yetkilere bağlanır, admin bunu ekrandan değiştirir (merkezi rol-yetki yönetimi).
- **Sahiplik kontrolü:** Kullanıcı sadece kendi emrini iptal edebilir, sadece kendi portföyünü görebilir.
- **Lig içi roller:** `OWNER` (lig başlamadan ayarları düzenler, üye çıkarır) ve `MEMBER`.

---

## 9. Veri modeli (taslak)

> [!note] Kesin tipler ve kısıtlar: mobil `docs/04-database-design.md`
> Kolon tipleri, CHECK'ler, ON DELETE kuralları, index'ler ve başlangıç verisi orada. Web tarafı onu `docs/prompts/04-veri-modeli.md` ve `db/migration/` ile uyguluyor (21 Ara). Şema değişirse önce mobil 04 ve bu bölüm güncellenir.

### Çekirdek: 20 tablo
| # | Tablo | Amaç ve önemli alanlar |
|---|---|---|
| 1 | users | email, password_hash (BCrypt), display_name, role_id, active, created_at |
| 2 | roles | name |
| 3 | permissions | code, description |
| 4 | role_permissions | role_id, permission_id |
| 5 | markets | code (BIST, NASDAQ, CRYPTO, FX), name, currency (sadece bilgi, kur dönüşümü yok), open_time, close_time, commission_rate, weekend_open, active |
| 6 | sectors | name |
| 7 | instruments | market_id, sector_id, symbol, name, current_price, active |
| 8 | price_history | instrument_id, price, recorded_at |
| 9 | leagues | name, owner_id, starting_balance, start_at, end_at, status (PENDING/ACTIVE/FINISHED), invite_code, winner_id |
| 10 | league_markets | league_id, market_id (ligde izin verilen piyasalar) |
| 11 | league_members | league_id, user_id, role (OWNER/MEMBER), joined_at, final_value (bitişteki toplam varlık), left_at (süren ligden ayrıldıysa) |
| 12 | portfolios | user_id, league_id (null ise kişisel portföy), cash_balance, reserved_cash, starting_balance, version |
| 13 | holdings | portfolio_id, instrument_id, quantity, reserved_quantity, avg_cost, version |
| 14 | orders | portfolio_id, instrument_id, side (BUY/SELL), type (MARKET), quantity, status (PENDING/FILLED/REJECTED/CANCELLED), reserved_amount, reject_reason, created_at, version |
| 15 | trades | order_id, price, quantity, commission, executed_at |
| 16 | watchlists | user_id, name |
| 17 | watchlist_items | watchlist_id, instrument_id |
| 18 | price_alerts | user_id, instrument_id, condition (ABOVE/BELOW), target_price, active, created_at, triggered_at |
| 19 | notifications | user_id, type (PRICE_ALERT/LEAGUE_FINISHED/ORDER_FILLED/ORDER_REJECTED), title, body, is_read, created_at |
| 20 | announcements | author_id, title, body, published_at, updated_at |

### İsteğe bağlı (zaman kalırsa)
- `refresh_tokens` (refresh token ile oturum yenileme)
- `league_invitations` (kullanıcıya özel davet; çekirdekte davet kodu yeterli)
- `league_snapshots` (günlük sıralama geçmişi ve grafiği)

**Veri bütünlüğü:** foreign key'ler, unique kısıtlar (aynı ligde aynı kullanıcı bir kez, aynı izleme listesinde aynı varlık bir kez), al-sat işlemleri tek transaction'da, `version` alanlarıyla optimistic locking (`@Version`).

**Benzersizlik kuralları (21 Ara, `docs/requirements.md`):** `users.email` (büyük/küçük harf duyarsız), `markets.code`, `sectors.name`, `instruments.symbol`, `leagues.invite_code`, `league_members (league_id, user_id)`, `watchlists (user_id, name)`, `watchlist_items (watchlist_id, instrument_id)`, kullanıcı başına tek kişisel portföy (`portfolios (user_id)` için `league_id IS NULL` kısmi unique index; Flyway ile SQL'de yazılır, K5). Para 2 hane, fiyat 4 hane. Simülatör durumu ve test saati bellekte tutulur, tablo yoktur.

---

## 10. Mobil ekranlar (20, en az 15 şart)

| # | Ekran | Erişim |
|---|---|---|
| 1 | Login | Herkes |
| 2 | Register | Herkes |
| 3 | Dashboard (role göre içerik, son duyurular dahil) | Giriş yapmış herkes |
| 4 | Piyasalar (arama + piyasa/sektör filtresi) | Herkes |
| 5 | Varlık detayı (fiyat grafiği) | Herkes |
| 6 | Emir ver | Yatırımcı |
| 7 | Emirlerim / işlem geçmişi | Yatırımcı |
| 8 | Portföy (lig seçimli) | Yatırımcı |
| 9 | Liglerim (koduyla katılma dahil) | Yatırımcı, İzleyici |
| 10 | Lig oluştur / düzenle | Yatırımcı (düzenleme sadece OWNER) |
| 11 | Lig detayı ve sıralama | Herkes |
| 12 | İzleme listesi | Yatırımcı |
| 13 | Fiyat alarmları | Yatırımcı |
| 14 | Bildirimler | Herkes |
| 15 | Profil | Herkes |
| 16 | Ayarlar | Herkes |
| 17 | Kullanıcı yönetimi | Admin |
| 18 | Rol ve yetki yönetimi | Admin |
| 19 | Piyasa ve varlık yönetimi (piyasa olayı, simülatör kontrolü) | Admin, Piyasa Yöneticisi |
| 20 | İstatistikler ve raporlar | Admin, Piyasa Yöneticisi |

---

## 11. API taslağı

Kesin liste ve kabul kriterleri `docs/requirements.md`'de (her modülün "API:" satırı). Aşağıdaki özet 21 Ara kararlarıyla güncellendi.

```
POST   /api/v1/auth/register | /login | /logout
GET    /api/v1/users/me | PUT /api/v1/users/me | PUT /api/v1/users/me/password
GET    /api/v1/markets | /api/v1/sectors
GET    /api/v1/instruments?market=&sector=&q=&page=&size=
GET    /api/v1/instruments/{id} | /instruments/{id}/prices?limit=
GET    /api/v1/portfolios?leagueId= | /portfolios/{id} | /portfolios/{id}/trades
POST   /api/v1/orders                            (piyasa kapalıysa PENDING, K10)
POST   /api/v1/orders/{id}/cancel                (sadece PENDING emir)
GET    /api/v1/orders?portfolioId=
GET    /api/v1/leagues?scope=mine|all | POST /api/v1/leagues
GET    /api/v1/leagues/{id} | PUT /api/v1/leagues/{id} | DELETE /api/v1/leagues/{id}
GET    /api/v1/leagues/{id}/ranking
POST   /api/v1/leagues/join                      (davet kodu ile)
POST   /api/v1/leagues/{id}/leave
DELETE /api/v1/leagues/{id}/members/{userId}
CRUD   /api/v1/watchlists (+ /watchlists/{id}/items)
GET    /api/v1/alerts | POST /api/v1/alerts | DELETE /api/v1/alerts/{id}
GET    /api/v1/notifications | PUT /notifications/{id}/read | PUT /notifications/read-all | GET /notifications/unread-count
DELETE /api/v1/notifications/{id} | DELETE /notifications/read   (okunmuşların hepsi, B21)
GET    /api/v1/announcements | POST | PUT /{id} | DELETE /{id}
CRUD   /api/v1/admin/users                       (rol değiştirme, pasifleştirme dahil)
GET    /api/v1/admin/roles | /admin/permissions | PUT /admin/roles/{id}/permissions   (roller sabit, S9)
CRUD   /api/v1/admin/markets, /admin/sectors, /admin/instruments
POST   /api/v1/admin/market-events | /admin/simulator/pause | /admin/simulator/resume
GET    /api/v1/admin/simulator
GET    /api/v1/admin/reports

# Sadece test/ci profilinde:
POST   /api/test/prices/{symbol}?price=
POST   /api/test/leagues/{id}/finish
POST   /api/test/clock?now=                      (uygulamanın saatini ayarlar)
POST   /api/test/orders/process-pending          (bekleyen emirleri hemen işletir)
```

---

## 12. İş kuralları

### Emirler
- Miktar en az 1 ve tam sayı. Başlangıçta sadece piyasa emri (MARKET).
- Piyasa kapalıyken verilen emir bekler (PENDING). Piyasa açılınca bekleyen emirler verilme sırasına göre o anki fiyattan gerçekleşir, kurallar o anda yeniden denetlenir. Bekleyen emir iptal edilebilir. (Karar 21 Ara, `docs/PLAN.md` K10.)
- İş kuralı nedeniyle reddedilen emir `REJECTED` durumuyla ve ret nedeniyle saklanır, kullanıcı emir geçmişinde görür.
- Bekleyen alım emri tutarı kadar nakdi, bekleyen satış emri adedi kadar pozisyonu bloke eder (bankalardaki gibi). Yeni emirler kullanılabilir nakit (nakit − bloke) ve kullanılabilir adetle (adet − bloke) denetlenir. Blokaj emir gerçekleşince, reddedilince veya iptal edilince çözülür. Lig bitince o ligin bekleyen emirleri iptal edilir.
- **Alım:** kullanılabilir nakit ≥ adet × fiyat + komisyon
- **Satım:** kullanılabilir adet ≥ satılmak istenen adet
- Komisyon = işlem tutarı × piyasanın komisyon oranı
- Ortalama maliyet: yeni ortalama = (eski adet × eski ortalama + yeni adet × fiyat) / toplam adet. Satışta değişmez. Adet 0 olursa pozisyon silinir.
- Tüm adımlar tek transaction'da. Eşzamanlı emirlere karşı optimistic locking.

### Ligler
- Her üyeye `starting_balance` ile ayrı portföy açılır.
- Lig başladıktan sonra katılım olmaz. Lig bitince emir verilemez.
- Sadece `league_markets`'teki piyasalarda işlem yapılabilir.
- Sıralama: toplam varlık = nakit + Σ (adet × güncel fiyat). Eşitlikte önce katılan önde.
- Lig bitince kazanan belirlenir ve üyelere bildirim gönderilir (`@Scheduled`).
- Kullanıcının lig dışında kişisel portföyü de olabilir (`league_id` null).

### Alarmlar
Fiyat koşulu sağlanınca alarm bir kez tetiklenir, bildirim oluşturur ve pasifleşir.

### Bozulmaması gereken kurallar (invariant'lar)
1. Nakit bakiye hiçbir zaman negatif olmaz.
2. Pozisyon adedi hiçbir zaman negatif olmaz, elde olandan fazla satılamaz.
3. Toplam varlık = nakit + hisselerin güncel değeri.
4. Ligdeki herkes aynı bakiyeyle başlar.
5. Lig sıralaması toplam varlığa göre doğru dizilir.
6. Biten ligde işlem yapılamaz. Kapalı piyasada işlem gerçekleşmez: emir kuyrukta bekler, piyasa açılınca gerçekleşir (K10).
7. Kullanıcı başkasının portföyünü göremez ve değiştiremez.
8. Yetkisi olmayan rol (ör. İzleyici) emir veremez; backend 403 döner.

---

## 13. Fiyat simülatörü

- `@Scheduled` ile birkaç saniyede bir rastgele yürüyüş (random walk). Tek adımda en fazla belirli bir yüzde değişim, fiyat asla sıfır veya altına düşmez.
- `price_history`'ye her adımda değil, örneğin dakikada bir yazılır.
- Piyasa yöneticisi "piyasa olayı" tetikleyebilir (ör. bir sektörde %5 düşüş).
- **Demo modu:** simülatörü durdurma, fiyatı elle ayarlama, ligi şimdi bitirme.
- `Random` dışarıdan seed ile verilir (test edilebilirlik).
- Test ve CI profillerinde kapalıdır:

```java
@Component
@ConditionalOnProperty(name = "simulator.enabled", havingValue = "true", matchIfMissing = true)
public class PriceSimulatorJob {
    @Scheduled(fixedRate = 5000)
    public void updatePrices() { /* ... */ }
}
```

`application-test.yml` ve `application-ci.yml`: `simulator.enabled: false`

---

## 14. Test stratejisi (YDG)

Testler JUnit 5 etiketleriyle ayrılır. Sınıf adları `Test` ile bitmeli (Surefire `...IT` ile biten sınıfları varsayılan olarak çalıştırmaz).

```java
class OrderServiceTest { }                                 // etiketsiz → unit

@Tag("integration") @SpringBootTest @Testcontainers
class OrderControllerIntegrationTest { }

@Tag("e2e") @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TradingFlowE2ETest { }
```

Komutlar: `mvn test -DexcludedGroups=integration,e2e`, `mvn test -Dgroups=integration`, `mvn test -Dgroups=e2e`

**Unit (değerlendirme: çok yüksek):** alım/satım kuralları, komisyon, ortalama maliyet, kâr/zarar, lig sıralaması, piyasa saatleri, lig durum kuralları, simülatör kuralları (seed ile), `JwtService`.

**Integration (çok yüksek):**
- Emir akışı tek transaction'da: bakiye, pozisyon, işlem kaydı. Ortada hata → rollback.
- Eşzamanlılık: aynı anda iki satış emri elde olandan fazla satamaz (`@Version`).
- Zamanlanmış görevler: lig bitişi, sıralama, bildirim kaydı.
- Güvenlik: tokensız 401, yetkisiz rol 403, başkasının portföyüne erişim reddi.
- Piyasa kuralları: kapalı piyasaya emir girilemez, komisyon piyasaya göre doğru.
- Testcontainers ile gerçek PostgreSQL.

**E2E (yüksek; fiyat ve zaman sabitlenmeli):**
- Kayıt → giriş → lig oluştur → davet kodu al
- İkinci kullanıcı koduyla lige katılır
- Hisse al → portföyde görünür → bakiye düşer
- Test fiyatı değiştirir → sıralama güncellenir
- İzleyici rolündeki kullanıcı "Al" butonunu göremez
- Testten önce kullanıcılar ve veriler SQL/API ile hazır yüklenir.

**Flutter (mobil ödev için):** birkaç widget testi (login validasyonu, boş durum). İsteğe bağlı `integration_test`.

### Kararsız (flaky) testleri önleme
Sorun örneği: Test 100 TL'den 10 lot alır ve 1.000 TL bekler, ama arada simülatör fiyatı 103'e çekerse test kod doğru olduğu halde patlar.
- Test/CI'da simülatör kapalı; fiyatları testin kendisi belirler (`priceService.setPrice(...)`).
- Zaman: service'ler `LocalDateTime.now(clock)` kullanır, `Clock` bean olarak verilir; unit testte `Clock.fixed(...)`.
- Selenium ve AI ajanı için `/api/test/...` endpoint'leri (sadece test/ci profili):

```java
@RestController
@RequestMapping("/api/test")
@Profile({"test", "ci"})   // canlıda bu controller hiç oluşmaz
public class TestSupportController {

    @PostMapping("/prices/{symbol}")
    public void setPrice(@PathVariable String symbol, @RequestParam BigDecimal price) { }

    @PostMapping("/leagues/{id}/finish")
    public void finishLeague(@PathVariable Long id) { }
}
```

- Selenium'da `WebDriverWait` ve `data-testid` etiketleri kullanılır.
- Testler gereksinimlerden ve invariant listesinden yazılır; yapay zekâya "kod ne yapıyorsa onu doğrulayan" testler yazdırılmaz, beklenen değerler elle kontrol edilir.

---

## 15. Güvenlik yapılandırması

### Thymeleaf seçilirse: iki zincir (seçilmedi: PLAN.md K1 React; bu kod güncellenmedi)

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthenticationProvider authenticationProvider;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          AuthenticationProvider authenticationProvider) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationProvider = authenticationProvider;
    }

    @Bean
    @Order(1)
    public SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasAnyRole("ADMIN", "MARKET_MANAGER")
                .anyRequest().authenticated())
            .authenticationProvider(authenticationProvider)
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain webChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/css/**", "/js/**",
                                 "/actuator/health", "/actuator/info").permitAll()
                .requestMatchers("/admin/**").hasAnyRole("ADMIN", "MARKET_MANAGER")
                .anyRequest().authenticated())
            .authenticationProvider(authenticationProvider)
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/piyasalar", true)
                .permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/login?logout"));
        return http.build();
    }
}
```

### React seçilirse: tek zincir

```java
@Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
            .requestMatchers("/actuator/health", "/actuator/info",
                             "/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .requestMatchers("/api/**").authenticated()   // rol kuralı yok, yetki @PreAuthorize ile (NFR-SEC-08)
            .anyRequest().permitAll())   // React'in statik dosyaları
        .authenticationProvider(authenticationProvider)
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
}
```

### Ortak notlar
- Tokensız açık adresler sadece NFR-SEC-03'tekilerdir; `logout` korumalıdır (mobil B18).
- Pasifleştirilen kullanıcının token'ıyla gelen istek 401 alır ve mesaj hesabın pasif olduğunu söyler (FR-AUTH-11).
- JWT secret ve veritabanı şifresi koda yazılmaz, ortam değişkeninden okunur.
- `ci` profilinde açılışta her rolden hazır test kullanıcıları oluşturulur (`data.sql` veya `CommandLineRunner`).
- `JwtAuthenticationFilter` `@Component` olduğu için tüm isteklere de uygulanır; `Authorization` header yoksa isteği olduğu gibi geçirmeli.

### Mobil oturum yönetimi
- Süreli access token. dio interceptor her isteğe token ekler; 401 gelirse kullanıcıyı login ekranına atar.
- Çıkışta token cihazdan silinir. Token cihazda flutter_secure_storage ile tutulur.
- İsteğe bağlı: refresh token (`refresh_tokens` tablosu) ile sessiz yenileme.

---

## 16. AI test ajanı tasarımı (YDG)

Konsept: **Portföy tutarlılığı denetçisi.** Ajan ayrı bir Java programıdır (`ai-agent/`), çalışan uygulamaya REST API üzerinden bağlanır.

Girdiler: `docs/requirements.md`, `src/test/java` (mevcut testler), API dokümantasyonu, `app.log`.

Akış:
1. Her rolden test kullanıcısıyla `/api/v1/auth/login` üzerinden token alır.
2. Gereksinimleri LLM'e verip invariant'ları kırmaya çalışan senaryolar ürettirir. Örnekler: elde olandan fazla satış, aynı anda çok sayıda emir, eksi/sıfır miktar, kapalı piyasaya emir, biten ligde işlem, başkasının portföyüne erişim, İzleyici ile emir verme, oynanmış token. Çıktı sabit bir JSON şemasında istenir.
3. Fiyatları `/api/test/prices` ile sabitleyip senaryoları API üzerinden çalıştırır.
4. **Invariant kontrolünü LLM değil, Java kodu yapar** (LLM yanılabilir, kod deterministik).
5. **Eksik test analizi:** mevcut test isimleri + gereksinimler LLM'e verilir, "hangi gereksinimin testi yok?" sorulur. Pipeline'ı durdurmaz, raporda bilgi olarak yer alır.
6. Kural ihlalinde `app.log` LLM'e verilip olası neden yorumlatılır.
7. `ai-report.json` ve Markdown özet (`$GITHUB_STEP_SUMMARY`) yazılır.
8. Invariant ihlali varsa `System.exit(1)` → pipeline durur.
9. LLM'e ulaşılamazsa birkaç kez yeniden dener; olmazsa "AI servisine ulaşılamadı" diye açık hata verir (kural ihlaliyle karıştırılmaz).

`docs/requirements.md` gereksinimleri, mobil reposundaki `02-functional-requirements.md` ile **aynı numaralarla** tutulur (FR-TRD-01 gibi).

---

## 17. CI/CD pipeline (borsalig-web)

`.github/workflows/pipeline.yml` (Spring Boot kök dizinde, `pom.xml`'de `<finalName>borsalig</finalName>`):

```yaml
name: CI-CD Pipeline

on:
  push:
    branches: [ main ]
  pull_request:
    branches: [ main ]

permissions:
  contents: read
  checks: write

jobs:
  unit-test:
    name: 1 - Build & Unit Test
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      - name: Derle + unit testler
        run: mvn -B test -DexcludedGroups=integration,e2e
      - name: Unit test raporu
        if: always()
        uses: mikepenz/action-junit-report@v5   # güncel sürümü kontrol et
        with:
          report_paths: 'target/surefire-reports/TEST-*.xml'
          check_name: 'Unit Test Raporu'

  integration-test:
    name: 2 - Integration Test
    needs: unit-test
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      - name: Integration testleri (Testcontainers)
        run: mvn -B test -Dgroups=integration
      - name: Integration test raporu
        if: always()
        uses: mikepenz/action-junit-report@v5
        with:
          report_paths: 'target/surefire-reports/TEST-*.xml'
          check_name: 'Integration Test Raporu'

  e2e-test:
    name: 3 - E2E Test (Selenium)
    needs: integration-test
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      - name: Selenium E2E testleri
        run: mvn -B test -Dgroups=e2e
      - name: E2E test raporu
        if: always()
        uses: mikepenz/action-junit-report@v5
        with:
          report_paths: 'target/surefire-reports/TEST-*.xml'
          check_name: 'E2E Test Raporu'

  ai-agent-test:
    name: 4 - AI Agent Test
    needs: e2e-test
    runs-on: ubuntu-latest
    services:
      postgres:
        image: postgres:16
        env:
          POSTGRES_DB: borsalig
          POSTGRES_USER: borsalig
          POSTGRES_PASSWORD: borsalig
        ports:
          - 5432:5432
        options: >-
          --health-cmd "pg_isready -U borsalig"
          --health-interval 5s
          --health-timeout 5s
          --health-retries 10
    env:
      DB_URL: jdbc:postgresql://localhost:5432/borsalig
      DB_USERNAME: borsalig
      DB_PASSWORD: borsalig
      JWT_SECRET: ${{ secrets.JWT_SECRET_CI }}
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      - name: Uygulamayı paketle ve başlat
        run: |
          mvn -B package -DskipTests
          nohup java -jar target/borsalig.jar --spring.profiles.active=ci > app.log 2>&1 &
          for i in $(seq 1 30); do
            curl -sf http://localhost:8080/actuator/health && exit 0
            sleep 2
          done
          echo "Uygulama ayağa kalkmadı"; cat app.log; exit 1
      - name: AI test ajanını çalıştır
        env:
          LLM_API_KEY: ${{ secrets.LLM_API_KEY }}
        run: |
          mvn -B -f ai-agent/pom.xml package -DskipTests
          java -jar ai-agent/target/ai-agent.jar \
            --target=http://localhost:8080 \
            --requirements=docs/requirements.md \
            --tests-dir=src/test/java \
            --log=app.log \
            --report=ai-report.json \
            --summary="$GITHUB_STEP_SUMMARY"
      - name: AI raporu ve uygulama logu
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: ai-agent-raporu
          path: |
            ai-report.json
            app.log

  deploy:
    name: 5 - Deploy
    needs: ai-agent-test
    if: github.event_name == 'push' && github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    env:
      IMAGE: ghcr.io/kullanici-adin/borsalig-web   # küçük harfle yazılmalı
    steps:
      - uses: actions/checkout@v4
      - uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - name: Docker imajını build et ve push'la
        uses: docker/build-push-action@v6
        with:
          context: .
          push: true
          build-args: GIT_COMMIT=${{ github.sha }}
          tags: ${{ env.IMAGE }}:latest,${{ env.IMAGE }}:${{ github.sha }}
      - name: Deploy'u tetikle
        run: curl -sf -X POST "${{ secrets.DEPLOY_HOOK_URL }}"
      - name: Deploy doğrulama (canlıdaki sürüm test edilen commit mi?)
        run: |
          for i in $(seq 1 40); do
            LIVE=$(curl -sf "${{ secrets.APP_URL }}/actuator/info" | grep -o '"commit":"[^"]*"' | cut -d'"' -f4 || true)
            if [ "$LIVE" = "${{ github.sha }}" ]; then
              echo "Deploy doğrulandı: $LIVE"; exit 0
            fi
            sleep 15
          done
          echo "Canlıdaki sürüm beklenen commit değil"; exit 1
```

AI ajanının komut satırı parametreleri tasarım önerisidir. React seçilirse `frontend-maven-plugin` her Maven build'inde React'i de derler; pipeline adımları değişmez.

`Dockerfile`:

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
# React seçilirse: COPY frontend ./frontend
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre
ARG GIT_COMMIT=local
ENV APP_COMMIT=${GIT_COMMIT}
COPY --from=build /src/target/borsalig.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

`application.yml` ek ayarları:

```yaml
spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
jwt:
  secret: ${JWT_SECRET}
simulator:
  enabled: true
management:
  endpoints:
    web:
      exposure:
        include: health,info
  info:
    env:
      enabled: true
info:
  commit: ${APP_COMMIT:local}
```

GitHub Secrets: `LLM_API_KEY`, `JWT_SECRET_CI`, `DEPLOY_HOOK_URL`, `APP_URL`. `GITHUB_TOKEN` otomatik.

---

## 18. Mobil UX standartları

- **Loading / Error / Empty:** Her ekranda Riverpod `AsyncValue.when(loading, error, data)`. Ortak `ErrorView` ("Tekrar dene" butonlu) ve `EmptyState` widget'ları.
- **Responsive:** `LayoutBuilder` / `MediaQuery`. Telefon ve tablet emülatöründe denenmeli.
- **Navigasyon:** Alt menü; menü öğeleri role göre değişir (go_router yönlendirme koruması). Asıl yetki kontrolü backend'de.
- Fiyat güncellemesi sadece ilgili ekran açıkken (`Timer.periodic`, ekrandan çıkınca durur).
- Renk, tipografi ve bileşen kuralları `05-ui-ux-guidelines.md`'de.
- iOS zorunlu değil, Android yeterli. Ödev iki platformu teşvik ettiği için Mac erişimi varsa iOS simülatöründe de denemek artı puan.

---

## 19. PDD dokümantasyon planı (borsalig-mobile/docs)

> [!note] Güncel düzen mobil `docs/PLAN.md` M35 ve M36'da (25 Ara). Aşağıdaki "Prompt dosyası yapısı" ilk taslaktır: web'de K9, mobilde M36 geçerlidir.

```
docs/
├─ 01-project-overview.md
├─ 02-functional-requirements.md     → numaralı gereksinimler (FR-TRD-01 gibi)
├─ 03-technical-architecture.md      → backend + Flutter + iki repo yapısı
├─ 04-database-design.md
├─ 05-ui-ux-guidelines.md
├─ 06-authentication-authorization.md
├─ 07-coding-standards.md            → kodlama standartları
├─ 08-deployment.md                  → yayın
├─ 09-api-specification.md           → springdoc çıktısına referans
├─ 10-traceability.md
├─ modules/
│   ├─ user-management.md, role-management.md, dashboard.md
│   ├─ market.md, trading.md, portfolio.md, league.md
│   └─ watchlist-alerts.md, notification.md, reporting.md
└─ prompts/
    ├─ README.md                     → prompt standardı, şablonlar, indeks
    ├─ 01-project-setup.md, 02-documentation.md
    ├─ P03_mobile-skeleton.md … P16_release.md
    └─ raporlar/P<nn>_rapor.md       → bitiş raporları
```

**Modül dokümanı şablonu** (Mobil ödev dokümanındaki 11 başlık):

```
# <Modül Adı>
1. Amaç ve kapsam
2. Veri modelleri
3. Tablolar
4. Ekranlar: tasarım ve davranış
5. Kullanıcı işlemleri ve iş kuralları
6. API / backend iletişimi
7. Authentication ve authorization gereksinimleri
8. Hata yönetimi ve validasyon kuralları
9. Diğer modüllerle ilişkiler
10. Beklenen test senaryoları
11. Kodlama standartları ve mimari kurallar
```

**Prompt dosyası yapısı** (her `prompts/*.md`):

```
1. Amaç
2. Referans dokümanlar (prompt'a eklenecek modül ve gereksinim dosyaları)
3. Prompt'un tam metni (aynen tekrar kullanılabilecek şekilde)
4. Beklenen çıktı ve kabul kriterleri
5. Kullanım kaydı:
| Tarih | Amaç | Referans dokümanlar | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
```

**İzlenebilirlik tablosu** (`10-traceability.md`; backend kodu diğer repoda olduğu için repo adı belirtilir):

```
| Gereksinim | Modül dokümanı | Prompt | Kod | Test |
| FR-TRD-01 Yetersiz bakiyeyle alım yapılamaz | modules/trading.md | prompts/P06_trading.md | borsalig-web: OrderServiceImpl#buy | borsalig-web: OrderServiceTest#yetersizBakiye |
```

**Çalışma kuralları:** Önce dokümanlar, sonra kod commit'lenir (Git geçmişi kanıt olur). Mimariyi etkileyen her değişiklikte ilgili doküman güncellenir. Yapay zekânın ürettiği kod incelenir ve test edilir.

---

## 20. Şart kontrol listeleri: yapılacaklar

### YDG
- [ ] Test sonuçları GitHub arayüzünde okunabilir rapor olarak (JUnit rapor action'ı)
- [ ] `docs/requirements.md` – mobil dokümanlarla aynı numaralı gereksinimler
- [ ] AI ajanı: senaryo üretme, çalıştırma, invariant kontrolü, eksik test analizi, log yorumlama
- [ ] AI raporu Markdown olarak `$GITHUB_STEP_SUMMARY`'ye
- [ ] Deploy doğrulaması commit kimliği karşılaştırmasıyla
- [ ] LLM erişim hatası için yeniden deneme ve açık hata mesajı
- [ ] Web arayüzünde yatırımcı akışı (Selenium için)

### Mobil
- [ ] Backend'in HTTPS ile canlıda olması (YDG pipeline deploy'u)
- [ ] Rol + yetki kodu bazlı işlem yetkilendirmesi ve sahiplik kontrolleri
- [ ] Her ekranda Loading / Error / Empty (ortak widget'lar)
- [ ] Telefon ve tablette responsive kontrol
- [ ] Oturum yönetimi: token süresi, 401'de otomatik çıkış, çıkışta token silme
- [ ] Her modül dokümanında 11 başlık
- [ ] Prompt dosyalarında tam metin ve kullanım kayıtları
- [ ] İzlenebilirlik tablosu
- [ ] Backend (JUnit) ve Flutter (widget) testleri
- [ ] Commit sırası: önce dokümanlar, sonra kod
- [ ] README'de backend reposunun linki ve canlı API adresi

### Ortak
- [ ] API sözleşmesi kuralı (`/api/v1/`)
- [ ] Test endpoint'leri sadece test/ci profilinde
- [ ] Testler canlı veritabanına bağlanmıyor
- [ ] Her demodan 1-2 gün önce kod dondurma

---

## 21. Zorunlu olmayanlar

- Push bildirim (FCM); uygulama içi bildirim yeterli
- WebSocket; periyodik istek yeterli
- iOS; Android yeterli
- Gerçek piyasa verisi; kendi simülatörü yeterli ve daha güvenli
- Limit emirler; başlangıçta sadece piyasa emri
- İsteğe bağlı tablolar (`refresh_tokens`, `league_invitations`, `league_snapshots`)
- Ayrı test ortamı; kod dondurma kuralı yeterli
- Arayüz süslemesi; puanlama şartların eksiksiz ve çalışır olmasına bakar

---

## 22. Demo için

- Hazır veri: her rolden kullanıcı, aktif bir lig, işlem geçmişi
- Demo kontrolleri: simülatörü durdurma, fiyat ayarlama, ligi bitirme
- Canlı sunucu sorun çıkarırsa Docker Compose ile yerelde tek komutla ayağa kaldırma
- YDG: bir testi bilerek bozup pipeline'ın o aşamada durduğunu ve deploy'un engellendiğini göstermek
- Mobil: farklı rollerle giriş yapıp farklı menüleri göstermek; yetkisiz isteğin backend'de reddedildiğini göstermek
- Ücretsiz sunucu bir süre istek gelmezse uyuyabilir; demodan önce uygulamayı bir kez açmak

---

## 23. İş yükü ve takvim

- Kodu yapay zekâ yazarsa toplam tahmin: **~45-65 saat** (web arayüzü dahil). Zaman en çok kurulum, hata ayıklama, pipeline/deploy ayarları, PDD dokümanları ve kodu anlamaya gider.
- **Model kullanımı:** Zor işler (mimari, güvenlik, emir transaction'ı, AI ajanı, pipeline, inatçı hatalar) için güçlü model ve yüksek effort; rutin işler (entity, CRUD, sayfalar, Flutter ekranları, doküman taslakları) için daha hafif model veya düşük effort.
- **Kota verimliliği:** Her modül için yeni sohbet + bu md dosyası. Hata ayıklarken sadece hata mesajı ve ilgili dosya. Kota beklerken elle test ve doküman gözden geçirme.

Takvim (hedef: yılbaşı):

| Tarih | İş |
|---|---|
| 8-9 Ara | Hoca izinleri, repolar, Excel girişleri |
| 8-14 Ara | Backend iskeleti, entity'ler, auth/rol/yetki, piyasa + simülatör, emir/portföy + unit testler; basit testlerle pipeline iskeleti ve ilk deploy denemesi (riskli altyapı başa); PDD 01-06 |
| 15-21 Ara | Lig, izleme listesi, alarm, bildirim; integration testleri; web arayüzü; E2E; canlı deploy; Flutter iskeleti + auth ekranları |
| 22-28 Ara | AI ajanı; Flutter ekranları (piyasa, emir, portföy, lig, admin); PDD modül ve prompt dokümanları |
| 29-31 Ara | Testler, izlenebilirlik tablosu, demo verisi, README, tampon |

Demo günleri belli olunca her birinden 1-2 gün önce kod dondurma uygulanır.

---

## 24. Mevcut durum ve sonraki adımlar

**Mevcut durum:**
- Daha önce LotMatik için `C:\lotmatik` altında boş bir Spring Boot iskeleti oluşturulmuştu. Ortak projeye geçildiği için Initializr'da yeni proje oluşturulacak: Maven, Java 21, Jar, YAML, Group `com.<ad>`, Artifact `borsalig`.
- Bağımlılıklar: Spring Web, Spring Data JPA, PostgreSQL Driver, Spring Security, Lombok, Validation, Actuator, Testcontainers. Thymeleaf seçilirse Thymeleaf (+ `thymeleaf-extras-springsecurity6`). İsteğe bağlı: DevTools, Docker Compose Support.
- Elle eklenecek: `jjwt-api` / `jjwt-impl` / `jjwt-jackson`, `selenium-java` (test scope; sürümünü Spring Boot yönetir), `springdoc-openapi`.
- GitHub'da `lotmatik` reposu açıldıysa adı `borsalig-web` olarak değiştirilebilir.

**Sonraki adımlar:**
1. Hoca izinleri ve Excel girişleri
2. Web arayüzü kararı: Thymeleaf mi React mi
3. PDD temel dokümanları (gereksinimler önce)
4. Veritabanı tasarımı ve backend iskeleti
5. Pipeline iskeleti ve ilk deploy
6. Modüller: auth → piyasa/simülatör → emir/portföy → lig → izleme listesi/alarm/bildirim → admin
7. Testler (unit, integration, E2E) ve web arayüzü
8. Flutter uygulaması
9. AI ajanı
10. İzlenebilirlik, demo hazırlığı