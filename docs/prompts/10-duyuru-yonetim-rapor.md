---
tags: [borsalig, ydg, pdd, prompts, duyuru, admin, rapor]
---

# 10 – Duyuru, yönetim ve raporlar

**Amaç:** Yöneticilerin duyuru yayınlaması ve günlük özeti görmesi; Admin'in kullanıcıları ve rollerin yetkilerini API'den yönetmesi. Yapılan yetki değişikliği açık oturumlarda hemen etkilidir ve sistem hiçbir zaman yöneticisiz kalmaz.

**Bağlam:** Faz 0–7 ve `09-izleme-alarm-bildirim.md` bitti. `Announcement`, `User`, `Role`, `Permission` entity'leri ve seed (4 rol, 22 yetki kodu) hazır (P-4.2, P-4.4), yeni migration gerekmez. Yetkiler her istekte veritabanından okunuyor (P-5.4), `IUserService.createUser` kullanıcıyı kişisel portföyüyle açıyor (P-5.6). Yetki ve rol değişikliğinin etkisi Faz 4'te SQL ile değiştirilerek denendi (`AuthorizationTest`), bu fazda gerçek adreslerle denenir. `League.statusAt` durumu saatten hesaplıyor (P-7.1).

**Gereksinimler:** FR-ANN-01 … FR-ANN-05 · FR-USR-01 … FR-USR-08 · FR-ROLE-01 … FR-ROLE-06 · FR-RPT-01 … FR-RPT-04 · FR-AUTH-07, 11 (pasif hesap) · FR-PRT-01 · NFR-SEC-01, 05, 08 · NFR-API-02, 04, 05, 06, 07, 08 · INV-08 · Mobil B3, B6, B7, B9

**Referans dokümanlar:** `AGENTS.md` · `docs/requirements.md` "Roller ve varsayılan yetkiler", "Ortak kabul kuralları", USR, ROLE, ANN, RPT · `docs/PLAN.md` B3, B6, B7 · `05-kimlik-dogrulama-ve-yetki.md` P-5.4, P-5.5, P-5.6 · `06-piyasa-ve-simulator.md` P-6.1, P-6.4 (arama) · `08-ligler.md` P-8.1 (önce kilitle, sonra oku) · `borsalig-mobile: docs/prompts/04-database-design.md` §5 (silme davranışı) · `borsalig-mobile: docs/prompts/06-authentication-authorization.md` §9 (yetki değişikliğinin etkisi), §10 · `borsalig-mobile: docs/prompts/02-functional-requirements.md` USR, ROLE, ANN, RPT ve ekran 3, 14, 15, 16, 20

> [!note] Kullanıcının 24 Ara kararları
> **S16:** Son aktif Admin pasifleştirilemez, rolü değiştirilemez ve silinemez, 422. FR-USR-06 sadece Admin'in kendisini koruyordu; iki Admin aynı anda birbirini pasifleştirebilir ya da `USER_UPDATE` verilen başka bir rol tek Admin'i pasifleştirebilirdi.
> **S17:** Canlıda ilk Admin veritabanında sorguyla yapılır, bunun için kod yazılmaz. Hesap normal kayıtla açılır, kullanıcı Neon'un SQL ekranında rolünü bir kez `ADMIN` yapar (sorgu "Doğrulama" bölümünde). Diğer rollerin hesaplarını o Admin API'den açar.

> [!note] Bu dosyanın onayıyla `requirements.md`'de değişenler (24 Ara, işlendi)
> - FR-USR-06: son aktif Admin pasifleştirilemez, rolü değiştirilemez, silinemez; 422 (S16).
> - FR-USR-01: liste yeniden eskiye; `role` süzgecinde bilinmeyen değer 400.
> - FR-USR-07: emrin durumu fark etmez, reddedilmiş veya iptal edilmiş emri olan da silinemez.
> - FR-RPT-02: her piyasanın hacmi 2 haneye yuvarlanır, `todayVolume` bunların toplamıdır; `volumeByMarket` piyasa koduna göre sıralıdır ve sadece bugün işlem gören piyasaları içerir.
> - "(öneri)" işareti kalkar: FR-ANN-02, FR-ANN-03, FR-RPT-02.

## Bu dosyadaki kararlar

"Denendi" yazanlar 24 Ara'da projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi.

| Konu | Karar | Neden |
|---|---|---|
| Kullanıcı satırının yazılması | `User`'a `@DynamicUpdate` (`Instrument`'taki gibi) | Denendi: Admin pasifleştirip rolünü İzleyici yaparken kullanıcı adını değiştirirse Hibernate bütün kolonları eski değerleriyle yazıyor, hesap yeniden aktif ve Yatırımcı oluyordu. Bu ayarla sadece ad yazılıyor |
| Emri olan kullanıcıyı silme | Emir kontrolü serviste açıkça yapılır | Denendi: reddedilmiş emri olan kullanıcıyı veritabanı itirazsız siliyor, emri de gidiyor. Sadece gerçekleşmiş işlem silmeyi durduruyor. Lig ve duyuru için veritabanı kuralı (RESTRICT) yeter |
| Silme ile alarmın çakışması | Kullanıcıdan önce alarmları silinir | Denendi: silme önce kullanıcıyı kilitlerse, o anda alarmını tetikleyen fiyat adımıyla birbirini bekliyor (deadlock) ve biri geri alınıyor. Fiyat adımı önce alarmı, sonra kullanıcıyı kilitliyor; silme de aynı sırayı izler |
| Son aktif Admin | Rol, aktiflik ve silme işlemlerinin ilk işi `ADMIN` rol satırını kilitlemek, sonra saymak | Aynı anda gelen iki istek sıraya girer, ikincisi güncel sayıyı görür (P-8.1'deki kalıp) |
| Rol yetkilerini güncelleme | Rol satırı kilitlenir, yetkiler sonra okunur | Aynı anda iki kaydetmede ikincisi 500 almaz, son kaydedilen liste geçerli olur |
| Rol istekte nasıl yazılır | Gövdede metin (`"VIEWER"`), Java'da `RoleName` ile eşleştirilir; süzgeçte enum | Gereksinim olmayan rol için 404 istiyor, enum olsaydı 400 dönerdi. Denendi: süzgeçte bilinmeyen rol 400 ve `field: role`, boş değer süzmüyor |
| Servis ayrımı | Yönetim `IUserAdminService`'te, kendi hesabı `IUserService`'te kalır | Kullanıcının kendi işlemi ile başkası üzerindeki işlem karışmaz. Oluşturma yine tek yerde: `createUser` |
| Kullanıcı cevabı | Yeni `DtoAdminUser`; `DtoUser` değişmez | `DtoUser` giriş cevabıdır (B1), `active` ve `createdAt` taşımaz |
| Rapor | Bugünün işlemleri varlığa göre gruplanan tek sorguyla okunur, dört alan Java'da hesaplanır | Sorgular arasına yeni işlem giremez, sayılar birbirini tutar. Denendi: gereksinimdeki örnek 2 satırda doğru geliyor, gece yarısı işlemi ertesi güne yazılıyor |
| Aktif lig sayısı | Saate göre: başlamış, bitmemiş, kayıtlı durumu `FINISHED` değil | Kayıtlı durum hiçbir zaman `ACTIVE` olmuyor (FR-LGE-25) |
| Pasifleştirilenin bekleyen emri | Dokunulmaz, piyasa açılınca işlenir | FR-USR-05 "emirleri silinmez" diyor |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her adımın testleri P-10.5 ve P-10.6'daki listeden o adımla birlikte yazılır.

### P-10.1 – Duyurular
```text
DTO'lar:
- DtoAnnouncementIU(title, body): kurucuda ikisi de strip edilir.
  title: @NotNull, @Size(3–100), kontrol karakteri reddi
  body: @NotBlank, @Size(max = 2000), @Pattern "[\\P{Cntrl}\\r\\n\\t]*" (satır sonu ve sekme serbest, NUL yasak)
- DtoAnnouncement(id, title, body, authorName, publishedAt, updatedAt)

AnnouncementRepository: sayfalı okuma @EntityGraph("author") ile.
IAnnouncementService + impl:
- list(page): publishedAt, sonra id azalan
- create(userId, request): yazar isteği yapan, publishedAt = şimdi, updatedAt boş
- update(id, request): başlık ve metin değişir, updatedAt = şimdi; publishedAt ve yazar değişmez. Yazar kontrolü yok
- delete(id)
Kayıt yok → 404 "Duyuru bulunamadı". Zamanlar saniyeye yuvarlanır.

IAnnouncementController + impl, /api/v1/announcements:
  GET "" (page, size)  giriş yapmış herkes  → DtoPage<DtoAnnouncement>
  POST ""              ANNOUNCEMENT_CREATE  → DtoAnnouncement
  PUT "/{id}"          ANNOUNCEMENT_UPDATE  → DtoAnnouncement
  DELETE "/{id}"       ANNOUNCEMENT_DELETE  → Void
```

### P-10.2 – Kullanıcı yönetimi
```text
- model/User: @DynamicUpdate (nedeni karar tablosunda, sınıfın üstüne kısa yorum).

DTO'lar:
- DtoAdminUser(id, email, displayName, role, active, createdAt): createdAt saniyeye yuvarlanır. Şifre alanı yok
- DtoUserFilterIU(q, role): q kontrol karakteri reddi, null → "", strip; role RoleName, boşsa süzmez
- DtoUserCreateIU(email, password, displayName, role): ilk üçü DtoRegisterIU ile aynı kurallar, role @NotBlank String
- DtoUserRoleIU(role): @NotBlank String · DtoUserActiveIU(active): @NotNull Boolean

Repository:
- UserRepository.search(q, role, pageable), @EntityGraph("role"): e-postada ve görünen adda arar, InstrumentRepository.search'teki locate + translate ifadesiyle (Türkçe harf, % ve _ güvenli)
- UserRepository.countByRoleNameAndActiveTrue(RoleName)
- RoleRepository.findByNameForUpdate(RoleName), findByIdForUpdate(Long): @Lock(PESSIMISTIC_WRITE)
- OrderRepository.existsByPortfolioUserId(Long userId) · PriceAlertRepository.deleteByUserId(Long userId)

IUserAdminService + impl:
- list(filter, page): id azalan · get(id): yok → 404 "Kullanıcı bulunamadı"
- create(request): rol eşleşmezse 404 "Rol bulunamadı", sonra IUserService.createUser (409 ve kişisel portföy oradan gelir)
- changeRole(currentUserId, id, request), setActive(currentUserId, id, request), delete(currentUserId, id), @Transactional, sırayla:
  1) Kendi id'si → 422 "Kendi hesabınızda bu işlemi yapamazsınız" (FR-USR-06, 07)
  2) ADMIN rol satırını kilitle, kullanıcıyı ONDAN SONRA oku; yok → 404
  3) Rol eşleşmiyorsa 404 "Rol bulunamadı" (changeRole)
  4) İşlem aktif bir Admin'i Admin olmaktan çıkarıyor, pasifleştiriyor veya siliyorsa ve aktif Admin sayısı 1 ise → 422 "Sistemde en az bir aktif Admin kalmalı" (S16)
  delete ayrıca: emri varsa 422; önce PriceAlertRepository.deleteByUserId (tek DELETE), sonra kullanıcıyı silme + flush, DataIntegrityViolationException (lig, duyuru) → aynı 422 "Emri, lig üyeliği veya duyurusu olan kullanıcı silinemez, pasifleştirebilirsiniz". Portföyü, izleme listelerini ve bildirimlerini veritabanı siler.
  Aynı değeri yeniden göndermek 200, değişiklik yok.

IUserAdminController + impl, /api/v1/admin/users:
  GET "" (q, role, page, size)  USER_READ    → DtoPage<DtoAdminUser>
  GET "/{id}"                   USER_READ    → DtoAdminUser
  POST ""                       USER_CREATE  → DtoAdminUser
  PUT "/{id}/role"              USER_UPDATE  → DtoAdminUser
  PUT "/{id}/active"            USER_UPDATE  → DtoAdminUser
  DELETE "/{id}"                USER_DELETE  → Void
```

### P-10.3 – Rol ve yetki yönetimi
```text
DTO'lar: DtoRole(id, name, permissions) (kodlar alfabetik, DtoUser'daki gibi) · DtoPermission(code, description) · DtoRolePermissionsIU(permissions): @NotNull List<@NotNull String>, boş liste geçerli

IRoleService + impl:
- listRoles(): id sırasıyla, yetkileriyle tek sorguda (@EntityGraph("permissions")) · listPermissions(): id sırasıyla
- updatePermissions(roleId, request), @Transactional:
  1) roleRepository.findByIdForUpdate, yok → 404 "Rol bulunamadı"
  2) Bütün yetkiler okunur, kodlar Java'da eşleştirilir (metin sorguya gitmez). Eşleşmeyen kod → FieldValidationException("permissions", "Listede bilinmeyen yetki kodu var"), 400. Tekrar eden kod bir sayılır
  3) Rol ADMIN ise ve listede ROLE_MANAGE yoksa → 422 "Admin rolünden ROLE_MANAGE yetkisi çıkarılamaz" (FR-ROLE-05)
  4) Rolün yetki kümesi gönderilen listeyle aynı yapılır
Rol ekleme ve silme yazılmaz (S9). Yetkiler her istekte veritabanından okunduğu için başka bir şey yapmak gerekmez (FR-ROLE-04).

IRoleController + impl, /api/v1/admin, hepsi ROLE_MANAGE:
  GET "/roles"                    → List<DtoRole>
  GET "/permissions"              → List<DtoPermission>
  PUT "/roles/{id}/permissions"   → DtoRole
```

### P-10.4 – Özet rapor
```text
DTO'lar: DtoReport(userCount, activeLeagueCount, todayTradeCount, todayVolume, topInstruments, volumeByMarket) · DtoInstrumentTradeCount(symbol, tradeCount) · DtoMarketVolume(marketCode, volume)
DtoTradeSummary(symbol, marketCode, tradeCount, volume): summarize sorgusunun satırı, cevapta yer almaz

Repository:
- TradeRepository.summarize(from, to): executedAt >= from ve < to olan işlemler, varlığa göre gruplu: symbol, marketCode, count, sum(price * quantity). İşlem kaydı sadece FILLED emirde olduğu için duruma bakmaya gerek yok (FR-RPT-03)
- UserRepository.countByActiveTrue()
- LeagueRepository.countActive(now): kayıtlı durum FINISHED değil, startAt <= now < endAt

IReportService + impl, get(), @Transactional(readOnly = true):
- Gün: LocalDate.now(clock), from = gün başı, to = ertesi gün başı (Clock İstanbul saatindedir)
- volumeByMarket: piyasanın kesin toplamı 2 haneye HALF_UP yuvarlanır, piyasa koduna göre sıralı; işlemi olmayan piyasa yok
- todayVolume: volumeByMarket'teki değerlerin toplamı, işlem yoksa 0,00
- todayTradeCount: grupların sayı toplamı
- topInstruments: tradeCount azalan, sonra symbol artan, ilk 5

IReportController + impl:
  GET "/api/v1/admin/reports"  REPORT_READ  → DtoReport
```

### P-10.5 – Unit testler
```text
Etiketsiz, Mockito, Clock.fixed. Beklenen değerler elle hesaplanmıştır.

unit/service/ReportServiceImplTest:
- FR-RPT-02 THYAO 2 işlem 1.550, BTC 1 işlem 2.000 → tradeCount 3, volume 3.550,00; topInstruments [THYAO 2, BTC 1]; volumeByMarket [BIST 1.550,00, CRYPTO 2.000,00]
- FR-RPT-02 sayılar D 2, A 3, F 1, B 2, C 1, E 1 → ilk beş A, B, D, C, E
- FR-RPT-02 / NFR-API-07 BIST 10,0040 ve CRYPTO 20,0040 → 10,00 ve 20,00, toplam 30,00 (30,01 değil)
- FR-RPT-02 21 Ara 14:30'da aralık 21 Ara 00:00 – 22 Ara 00:00 · işlem yoksa 0, 0,00 ve boş listeler
unit/service/UserAdminServiceImplTest:
- FR-USR-06 kendi rolü, aktifliği ve silme BUSINESS_RULE, hiçbir şey okunmaz
- FR-USR-06 tek aktif Admin'in rolü, aktifliği ve silinmesi BUSINESS_RULE; iki aktif Admin varken kabul; pasif Admin silinebilir; Admin'e yeniden ADMIN rolü vermek kabul
- FR-USR-06 rol satırı kullanıcı okunmadan ÖNCE kilitlenir (InOrder)
- FR-USR-03, 04 bilinmeyen rol NO_RECORD_EXIST ("viewer" ve "ROOT")
- FR-USR-07 emri olan BUSINESS_RULE ve delete çağrılmaz; veritabanı reddi BUSINESS_RULE
unit/service/RoleServiceImplTest:
- FR-ROLE-03 liste aynen uygulanır, çıkan ve eklenen kod; boş liste kabul; tekrar eden kod bir sayılır; bilinmeyen kod permissions alan hatası ve hiçbir şey değişmez; olmayan rol NO_RECORD_EXIST
- FR-ROLE-05 ADMIN'de ROLE_MANAGE'siz liste BUSINESS_RULE, başka rolde kabul
unit/service/AnnouncementServiceImplTest:
- FR-ANN-02 yazar ve publishedAt · FR-ANN-03 updatedAt dolar, publishedAt ve yazar aynı · FR-ANN-03, 04 olmayan NO_RECORD_EXIST
unit/dto/AdminDtoValidationTest:
- FR-ANN-02 başlık 2 ret, 3 ve 100 kabul, 101 ret; metin boş ret, 2.000 kabul, 2.001 ret; metinde satır sonu kabul, NUL ret
- FR-USR-03 DtoRegisterIU ile aynı kurallar, rolsüz istek ret · FR-USR-05 active boş ret · FR-ROLE-03 permissions null ret
```

### P-10.6 – Integration testler
```text
@Tag("integration"), TradingIntegrationTest'i extend eder. İlk Admin testte SQL ile açılır (registerAs), sonrası gerçek adreslerle yapılır. Rol yetkisini veya Admin sayısını değiştiren test bunu @AfterEach'te geri alır: veritabanı bütün testlerle ortaktır.

integration/controller/AnnouncementControllerTest:
- FR-ANN-01 dört rolde 200, yeniden eskiye, size=3, authorName · FR-ANN-02 kurallar 400 ve doğru field; çok satırlı metin aynen döner; NUL 400 (500 değil)
- FR-ANN-03 başka yöneticinin düzenlemesi 200, publishedAt aynı · FR-ANN-04 silinen listede yok, tekrar silme ve düzenleme 404
integration/controller/UserAdminControllerTest:
- FR-USR-01 q e-postada ve adda, Türkçe harf, "%" joker değil; role süzgeci, bilinmeyen rol 400; cevapta password ve hash geçmez (NFR-SEC-01) · FR-USR-02 olmayan 404
- FR-USR-03 dört rolle oluşturma, 100.000 nakitli portföy (FR-PRT-01), yeni kullanıcı giriş yapar; aynı e-posta 409, kötü alanlar 400, bilinmeyen rol 404
- FR-USR-05 / FR-AUTH-07, 11 pasifleştirilenin token'ı 401 (1007), girişi 401; yeniden aktif olunca giriş 200; portföyü ve emirleri duruyor
- FR-USR-06 kendi hesabı 422; USER_UPDATE verilen Piyasa Yöneticisi tek Admin'i pasifleştiremez 422; aynı anda birbirini pasifleştiren iki Admin'den biri 422 (late)
- FR-USR-07 geçmişi olmayan silinir (izleme listesi, alarmı ve bildirimi varken de), sonra 404 ve token'ı 401; FILLED, REJECTED, CANCELLED emri, lig üyeliği veya duyurusu olan 422 ve kayıtları duruyor
- FR-USR-07 / FR-ALR-03 alarmı o anda tetiklenen kullanıcı silinirken iki işlem de tamamlanır (late)
- FR-USR-05 kullanıcı adını değiştirirken pasifleştirilirse pasif kalır, yeni ad da yazılır (late)
integration/controller/RoleControllerTest:
- FR-ROLE-01, 02 4 rol (15 / 10 / 8 / 1 kod) ve 22 açıklamalı kod · FR-ROLE-03 aynı istek iki kez aynı sonuç, bilinmeyen kod 400, olmayan rol 404
- FR-ROLE-05 422 ve Admin'in listesi aynı · FR-ROLE-03 aynı anda iki kaydetme: ikisi de 200, son liste geçerli (late)
integration/security/AuthorizationTest: SQL ile yapılan rol ve yetki değişiklikleri gerçek adreslere, deneme adresleri POST /orders ve GET /admin/reports'a çevrilir:
- FR-ROLE-04 / INV-08 ORDER_CREATE çıkarılınca aynı token'la emir 403, /users/me'de kod yok, geri eklenince 200
- FR-USR-04 / INV-08 Yatırımcı İzleyici yapılınca aynı token'la emir 403
- NFR-SEC-08 Yatırımcıya REPORT_READ verilince GET /admin/reports 200, geri alınınca 403
  PermissionProbeController'da sadece /boom kalır.
integration/controller/ReportControllerTest (saat, başka testin kullanmadığı bir güne alınır, sayılar önceki değere göre farkla denetlenir):
- FR-RPT-01, 02, 03 gereksinimdeki örnek + bir REJECTED + bir PENDING → tradeCount 3, volume 3.550
- FR-RPT-02 23:59:59'daki işlem o güne, 00:00:00'daki ertesi güne yazılır; başlamamış ve bitmiş lig sayılmaz; pasifleştirilen kullanıcı sayıdan düşer
integration/security/AdminAuthorizationTest:
- FR-USR-08, FR-ROLE-06 / INV-08 / NFR-SEC-05 9 yönetim adresi Piyasa Yöneticisi, Yatırımcı ve İzleyicide 403
- FR-ANN-05, FR-RPT-04 duyuru değiştirme ve rapor Yatırımcı ve İzleyicide 403, Admin ve Piyasa Yöneticisinde 200; hepsi tokensız 401
integration/config/SecurityConfigTest: NFR-API-06 /v3/api-docs bu dosyanın 14 işlemini içerir, passwordHash geçmez.
```

## Kabul kriterleri

- **AC-10.1** (FR-ANN-01…04) Duyuru yayınlanır, herkes görür, yetkili herkes düzenler (`updatedAt` dolar, `publishedAt` aynı), silinen 404. Kural dışı başlık ve metin 400.
- **AC-10.2** (FR-USR-01, 02, NFR-SEC-01) Arama ve rol süzgeci sayfalı çalışır, hiçbir cevapta şifre veya hash yok, olmayan kullanıcı 404.
- **AC-10.3** (FR-USR-03, FR-PRT-01) Admin dört rolle kullanıcı açar, kullanıcı giriş yapar ve 100.000 nakitli portföyü vardır. Kayıtlı e-posta 409, bilinmeyen rol 404.
- **AC-10.4** (FR-USR-04, FR-ROLE-04, INV-08) Rol veya yetki değişince aynı token'la bir sonraki istek yeni yetkiye göre sonuçlanır.
- **AC-10.5** (FR-USR-05, FR-AUTH-11) Pasifleştirilenin token'ı 401 (`1007`). Aynı anda adını değiştirse de pasif kalır. Aktifleştirilince yeniden giriş yapar.
- **AC-10.6** (FR-USR-06) Admin kendi rolünü ve aktifliğini değiştiremez, 422. Son aktif Admin'i kimse pasifleştiremez, silemez, rolünü değiştiremez; aynı anda gelen isteklerde de en az bir aktif Admin kalır.
- **AC-10.7** (FR-USR-07) Geçmişi olmayan kullanıcı silinir. Herhangi bir durumda emri, lig üyeliği veya duyurusu olan 422 ve kayıtları aynen durur.
- **AC-10.8** (FR-ROLE-01…03, 05) 4 rol ve 22 kod listelenir. Yetki listesi gönderilenle aynı olur, bilinmeyen kod 400. Admin'den `ROLE_MANAGE` çıkarma 422.
- **AC-10.9** (FR-RPT-01…03) Gereksinimdeki örnek: işlem 3, hacim 3.550, `topInstruments` [THYAO 2, BTC 1], `volumeByMarket` [BIST 1.550, CRYPTO 2.000]. Bekleyen ve reddedilen emir sayılmaz.
- **AC-10.10** (FR-RPT-02) Gün sınırı İstanbul saatiyle 00:00:00'dır. `volumeByMarket` toplamı her zaman `todayVolume`'a eşittir.
- **AC-10.11** (FR-USR-08, FR-ROLE-06, FR-ANN-05, FR-RPT-04, INV-08) Yetkisiz rollerde 403 (`1006`), tokensız 401.
- **AC-10.12** (NFR-SEC-08) Yatırımcıya `REPORT_READ` verilince aynı token'la rapor 200, geri alınınca 403.
- **AC-10.13** (NFR-API-06) `/v3/api-docs` bu dosyanın 14 işlemini içerir. Böylece `requirements.md`'deki bütün `/api/v1` adresleri yayındadır.
- **AC-10.14** Unit ve integration komutları yeşil. Push sonrası canlıda ilk Admin sorguyla yapılır (S17); Yatırımcıdan `ORDER_CREATE` alınır, emir 403, geri verilir, emir 200; duyuru yayınlanır ve rapor okunur.

## Kapsam dışı

- Rol ekleme, silme ve adını değiştirme (S9). Admin'in başkasının şifresini veya adını değiştirmesi, şifre sıfırlama.
- Kim neyi değiştirdi kaydı (audit log). Tarih aralıklı veya dışa aktarılan rapor.
- Demo kullanıcıları ve demo verisi (Faz 11). React sayfaları (Faz 9).

## Çıktılar

`model/User`, `dto/DtoAnnouncement`, `dto/DtoAnnouncementIU`, `dto/DtoAdminUser`, `dto/DtoUserFilterIU`, `dto/DtoUserCreateIU`, `dto/DtoUserRoleIU`, `dto/DtoUserActiveIU`, `dto/DtoRole`, `dto/DtoPermission`, `dto/DtoRolePermissionsIU`, `dto/DtoReport`, `dto/DtoInstrumentTradeCount`, `dto/DtoMarketVolume`, `dto/DtoTradeSummary`, `repository/PriceAlertRepository`, `repository/AnnouncementRepository`, `repository/UserRepository`, `repository/RoleRepository`, `repository/OrderRepository`, `repository/TradeRepository`, `repository/LeagueRepository`, `service/IAnnouncementService`, `service/IUserAdminService`, `service/IRoleService`, `service/IReportService` + impl, `controller/IAnnouncementController`, `controller/IUserAdminController`, `controller/IRoleController`, `controller/IReportController` + impl · Testler: `unit/service/AnnouncementServiceImplTest`, `unit/service/UserAdminServiceImplTest`, `unit/service/RoleServiceImplTest`, `unit/service/ReportServiceImplTest`, `unit/dto/AdminDtoValidationTest`, `integration/controller/AnnouncementControllerTest`, `integration/controller/UserAdminControllerTest`, `integration/controller/RoleControllerTest`, `integration/controller/ReportControllerTest`, `integration/security/AuthorizationTest`, `integration/security/AdminAuthorizationTest`, `integration/config/SecurityConfigTest`, `support/PermissionProbeController`

**Mobil etkisi 🔗:** 14 yeni işlem, mevcut cevaplar değişmez. Mobilin bilmesi gerekenler: kullanıcı cevabı `permissions` içermez, `active` ve `createdAt` içerir; rol istekte metin olarak gider (`{"role": "VIEWER"}`); yetki listesi `{"permissions": ["LEAGUE_READ", …]}` biçiminde tam liste olarak gönderilir; son aktif Admin için 422 gelebilir; işlemi olmayan piyasa raporda yer almaz. Bu dosya bitince API tamamdır: mobil oturuma 09 ve 10 için tek prompt verilir.

## Doğrulama

> [!warning] Push'tan sonra
> Yeni ortam değişkeni ve migration gerekmez. Canlıda ilk Admin'i kullanıcı Neon'un SQL ekranında kendisi yapar (S17). Önce hesap normal kayıtla açılır, sonra bir kez çalıştırılır, sonuç `UPDATE 1` olmalıdır (e-posta küçük harfle yazılır):
> ```sql
> UPDATE users SET role_id = (SELECT id FROM roles WHERE name = 'ADMIN') WHERE email = '<hesabın e-postası>';
> ```
> Yeniden giriş gerekmez, yetkiler her istekte veritabanından okunur.

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 323 test, 0 hata (24 Ara) |
| `./mvnw test "-Dgroups=integration"` | ✅ 416 test, 0 hata (24 Ara) |
| AC-10.1…10.13 | ✅ testlerle doğrulandı; `requirements.md`'deki bütün `/api/v1` adresleri kodda var |
| Pipeline ve canlı (AC-10.14, push sonrası) | ✅ 24 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51593180406) baştan sona yeşil (E2E ve AI Agent aşamaları yer tutucu), canlıdaki commit `a684dcc`. İlk Admin'i kullanıcı sorguyla yaptı (S17) ve yönetim işlemlerini Swagger'dan kendisi çalıştırdı. Yatırımcı rolünden `ORDER_CREATE` alınınca deneme kullanıcısının aynı token'la emri 403 (1006) aldı, kayıt oluşmadı; geri verilince 1 BTC 91.824,0366'dan `FILLED`. Admin'in duyurusu deneme kullanıcısında da göründü. Rapor bu emri doğru gösterdi: 1 işlem, `BTC` 1, `CRYPTO` ve toplam hacim 91.824,04 (komisyon hariç). Yatırımcı yönetim adreslerinde 403, tokensız 401. Kullanıcı ekleme, rol değiştirme, pasifleştirme ve silme canlıda denenmedi, integration testleriyle doğrulandı |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 24 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Koddan önce projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi: pasifleştirme ile ad değişikliğinin çakışması (`@DynamicUpdate` ile ve onsuz), reddedilmiş emri olan kullanıcının silinmesi, rapor sorgusu ve gün sınırı, rol süzgecinin hata cevabı | S16 ve S17 kullanıcının kararı (24 Ara), dosyayı kullanıcı onayladı | `ec1d1c7` |
| 24 Ara | P-10.1 (P-10.5, P-10.6 duyuru kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Duyuru listesi, yayınlama, düzenleme, silme | Yok | `0175deb` |
| 24 Ara | P-10.2 (P-10.5, P-10.6 kullanıcı kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Kullanıcı arama, ekleme, rol, aktiflik, silme; son aktif Admin koruması; `User`'da `@DynamicUpdate` | Test, silme ile alarm tetiklenmesi arasında deadlock buldu. Önce prompt, sonra kod düzeltildi: alarmlar kullanıcıdan önce silinir | `40510e8` |
| 24 Ara | P-10.3 (P-10.5, P-10.6 rol kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Rol ve yetki listeleri, rolün yetki listesini değiştirme | Testte olmayan bir yetki kodu (`ORDER_READ`) yazılmıştı, `ORDER_CANCEL` yapıldı | `f56603a` |
| 24 Ara | P-10.4 (P-10.5, P-10.6 rapor kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Özet rapor; `AuthorizationTest` gerçek adreslere çevrildi, deneme adresleri kalktı. Geçici kopyada kilitler, `@DynamicUpdate`, emir kontrolü, gün sınırı ve süren lig koşulu bozulunca ilgili testler düştü | Sorgu satırı için `DtoTradeSummary` eklendi, prompt'a yazıldı | `4478e4e` |
