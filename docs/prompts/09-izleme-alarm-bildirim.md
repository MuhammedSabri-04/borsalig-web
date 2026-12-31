---
tags: [borsalig, ydg, pdd, prompts, izleme, alarm, bildirim]
---

# 09 – İzleme listesi, fiyat alarmı, bildirim

**Amaç:** Yatırımcının takip ettiği varlıkları listelerde toplaması, hedef fiyata alarm kurması ve sistemin ürettiği bildirimleri okuması. Fiyat hangi yolla değişirse değişsin hedefe ulaşan alarm tam bir kez bildirim üretir ve pasifleşir.

**Bağlam:** Faz 0–7 bitti. `Watchlist`, `PriceAlert`, `Notification` entity'leri, tabloları ve index'leri hazır (P-4.1, P-4.2), yeni migration gerekmez. Fiyatı değiştiren tek yer `PriceServiceImpl`'dir: simülatör adımı, piyasa olayı ve test adresi buradan geçer (P-6.3). `INotificationService.notify` bildirimi kaydediyor, lig bitişi kullanıyor (P-8.1, P-8.5); okuma adresleri yok. Bekleyen emri `OrderServiceImpl.processPendingOrder` sonuçlandırıyor (P-7.5). `WATCHLIST_MANAGE` ve `ALERT_MANAGE` seed'de sadece Yatırımcıda.

**Gereksinimler:** FR-WCH-01 … FR-WCH-08 · FR-ALR-01 … FR-ALR-09 · FR-NTF-01 … FR-NTF-08 (05'in lig kısmı Faz 7'de yapıldı; 07 ve 08 sonradan, P-9.7) · NFR-TST-01 (alarm kısmı) · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-05 · INV-07, 08 · Mobil B8, B9, B21

**Referans dokümanlar:** `AGENTS.md` · `docs/requirements.md` "Ortak kabul kuralları", WCH, ALR, NTF, FR-TRD-20, 21 · `docs/PLAN.md` B8 · `06-piyasa-ve-simulator.md` P-6.1 (sayfalama), P-6.3 (fiyat) · `07-emir-ve-portfoy.md` P-7.5 (kuyruk) · `08-ligler.md` P-8.1 (kilit ve bildirim) · `borsalig-mobile: docs/04-database-design.md` §4 (tablo 16–19), §5 · `borsalig-mobile: docs/06-authentication-authorization.md` §8 (sahiplik), §10 (adres → yetki kodu) · `borsalig-mobile: docs/02-functional-requirements.md` WCH, ALR, NTF ve ekran 12, 17, 18

> [!note] Kullanıcının 24 Ara kararı
> **S15:** Pasif varlığa alarm kurulamaz, 422 (pasif varlığa emir de 422 alıyor ve simülatör onun fiyatını değiştirmediği için alarm hiç çalmazdı). İzleme listesine eklenebilir, cevaptaki `active` alanı durumu gösterir. Varlık sonradan pasifleşirse alarmı silinmez, varlık yeniden aktif olunca çalışmaya devam eder.

> [!note] Bu dosyanın onayıyla `requirements.md`'de değişenler (24 Ara, işlendi)
> - FR-ALR-01: pasif varlığa veya pasif piyasadaki varlığa alarm 422 (S15). Hedef fiyat en fazla 10 tam ve 4 ondalık hane.
> - FR-ALR-02: alarm denetimi fiyat değişikliğiyle aynı transaction'dadır.
> - FR-WCH-02: varlıklarda `instrumentId` ve `active` de döner.
> - FR-NTF-05, 06: bildirim metinleri aşağıdaki karar tablosundaki gibidir.
> - "(öneri)" işareti kalkar: FR-WCH-01, FR-ALR-04, FR-ALR-05, FR-NTF-06.

> [!note] Sonradan eklenen: bildirim silme (mobil B21, 31 Ara)
> Mobil P09 denemesinde çıktı. `requirements.md`'ye FR-NTF-07 (tek bildirim) ve FR-NTF-08 (okunmuşların hepsi) eklendi. Kodu P-9.7, web sayfası `11-react-arayuzu.md` P-11.13.

## Bu dosyadaki kararlar

"Denendi" yazanlar 24 Ara'da projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi.

| Konu | Karar | Neden |
|---|---|---|
| Alarm nerede denetlenir | `PriceServiceImpl`'in üç metodunun sonunda, fiyatla aynı transaction'da, tek sorguyla | Fiyat sadece orada değişiyor, denetim unutulamaz. Varlık başına değil adım başına tek sorgu atılır |
| Tetiklenen alarmın okunması | `FOR UPDATE` kilidiyle okunur, koşul sorgunun içindedir | Denendi: kilit yokken kullanıcı alarmını tam o anda silerse fiyat değişikliği de geri alınıyor (409). Canlıda bir kişinin silmesi bütün piyasanın adımını iptal ederdi. Kilitle silinen alarm atlanıyor, fiyat ve diğer kullanıcının bildirimi yazılıyor |
| Aynı anda iki fiyat değişikliği | Ek kontrol yazılmaz | Denendi: ikinci işlem birincinin bitmesini bekliyor, alarmı pasif bulup atlıyor. Tek bildirim oluşuyor (FR-ALR-04) |
| İzleme listesini değiştirme | Önce liste satırı kilitlenir, varlıklar sonra okunur (P-8.1'deki kalıp) | Aynı varlığı iki kez ekleyen iki istekten ikincisi 500 değil 409 alır |
| Liste adı | Büyük/küçük harf ayrı sayılır (`Favoriler` ≠ `favoriler`) | Veritabanındaki benzersizlik kuralı böyle, sektör adında da aynı |
| Sıralama | Listeler oluşturulma sırasıyla, içindeki varlıklar sembole göre. Alarm ve bildirim yeniden eskiye | Mobil liste seçicide listelerin yeri değişmesin |
| Sayfalama | Alarm ve bildirim sayfalı, izleme listeleri düz liste | FR-WCH-02 sayfa istemiyor, `GET /portfolios` da böyle |
| Bildirim metni | `PRICE_ALERT`: "Fiyat alarmı: THYAO" / "THYAO 110,00 TL hedefinize ulaştı. Şu anki fiyat: 112,35 TL" · `ORDER_FILLED`: "Emriniz gerçekleşti" / "THYAO: 5 adet alış, 101,20 TL fiyattan" · `ORDER_REJECTED`: "Emriniz reddedildi" / "THYAO: 5 adet alış. Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor" | Mobil başlığı ve metni olduğu gibi gösterir. Satışta "alış" yerine "satış" yazar |
| Lig bitince iptal edilen bekleyen emir | Ayrı bildirim üretmez | FR-NTF-06 sadece `FILLED` ve `REJECTED` diyor, üye zaten `LEAGUE_FINISHED` alıyor |
| Aynı bildirimi aynı anda silen iki istek (P-9.7) | Ek kilit yazılmaz, ikincisi 404 ya da 409 alır | Alarm silmeyle aynı (P-9.3). İki durumda da bildirim silinmiş olur, istemci listeyi yeniden okur |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her adımın testleri P-9.5 ve P-9.6'daki listeden o adımla birlikte yazılır.

### P-9.1 – İzleme listesi
```text
DTO'lar (dto paketi, record):
- DtoWatchlistIU(name): kurucuda strip edilir; @NotBlank, @Size(max = 50), kontrol karakteri reddi
- DtoWatchlistItemIU(instrumentId): @NotNull Long
- DtoWatchlist(id, name, items) · DtoWatchlistItem(instrumentId, symbol, name, currentPrice, active)

WatchlistRepository:
- List<Watchlist> findByUserIdOrderById(Long userId), @EntityGraph("instruments"): liste sayısından bağımsız tek sorgu
- findByIdForUpdate(Long id), @Lock(PESSIMISTIC_WRITE)
- existsByUserIdAndName, existsByUserIdAndNameAndIdNot

IWatchlistService + impl. Listeyi değiştiren her metot @Transactional'dır ve önce listeyi kilitler:
liste yok → 404 "İzleme listesi bulunamadı", başkasının → 403 (FORBIDDEN, detay null).
- list(userId): sadece kendi listeleri, içindeki varlıklar sembole göre
- create(userId, request), rename(userId, id, request): ad varsa 409 "Bu adla bir listeniz var".
  Aynı anda gelen iki istek için saveAndFlush + DataIntegrityViolationException → aynı 409 (SectorServiceImpl kalıbı)
- delete(userId, id): listedeki kayıtlar da silinir, varlıklara dokunulmaz
- addItem(userId, id, request): varlık yok → 404 "Varlık bulunamadı"; listede var → 409 "Bu varlık listede zaten var". Pasif varlık eklenebilir (S15)
- removeItem(userId, id, instrumentId): listede yok → 404 "Bu varlık listede yok"

IWatchlistController + impl, /api/v1/watchlists, hepsi @PreAuthorize("hasAuthority('WATCHLIST_MANAGE')"):
  GET ""                              → List<DtoWatchlist>
  POST ""                             → DtoWatchlist
  PUT "/{id}"                         → DtoWatchlist
  DELETE "/{id}"                      → Void
  POST "/{id}/items"                  → DtoWatchlist
  DELETE "/{id}/items/{instrumentId}" → Void
```

### P-9.2 – Bildirimleri okuma ve bekleyen emrin bildirimi
```text
DTO'lar: DtoNotification(id, type, title, body, read, createdAt) · DtoUnreadCount(count)

NotificationRepository:
- Page<Notification> findByUserId(Long userId, Pageable pageable)
- long countByUserIdAndReadFalse(Long userId)
- @Modifying markAllRead(Long userId): tek UPDATE, sadece okunmamış satırlar

INotificationService'e eklenir (notify değişmez):
- list(userId, page): createdAt, sonra id azalan
- markRead(userId, id): yok → 404 "Bildirim bulunamadı", başkasının → 403. Zaten okunmuşsa 200, değişiklik yok
- markAllRead(userId) · unreadCount(userId)

INotificationController + impl, /api/v1/notifications. Yetki kodu yok, giriş yapmış herkes:
  GET "" (page, size)    → DtoPage<DtoNotification>
  PUT "/{id}/read"       → DtoNotification
  PUT "/read-all"        → Void
  GET "/unread-count"    → DtoUnreadCount

FR-NTF-06, OrderServiceImpl.processPendingOrder: emir FILLED olunca ORDER_FILLED, REJECTED olunca ORDER_REJECTED bildirimi emir sahibine, emirle aynı transaction'da. Metinler karar tablosundadır, fiyat Trade kaydındaki fiyattır. createOrder bildirim üretmez: sonuç cevapta zaten döner.

service/PriceText (PriceGenerator gibi arayüzsüz, durumsuz sınıf): static String format(BigDecimal price). Türkçe biçim, en az 2 en fazla 4 ondalık: 1234.5000 → "1.234,50", 0.0001 → "0,0001". Locale açıkça tr-TR verilir, sunucunun diline bağlı kalmaz. DecimalFormat her çağrıda yeniden oluşturulur, paylaşılan nesnesi aynı anda kullanılamaz.
```

### P-9.3 – Fiyat alarmı: kurma, listeleme, silme
```text
DTO'lar:
- DtoAlertIU(instrumentId, condition, targetPrice): hepsi @NotNull; targetPrice @DecimalMin("0.0001"), @Digits(integer = 10, fraction = 4) (DtoInstrumentCreateIU.initialPrice ile aynı kurallar)
- DtoAlert(id, instrumentId, symbol, name, condition, targetPrice, active, createdAt, triggeredAt)

PriceAlertRepository: Page<PriceAlert> findByUserId(Long userId, Pageable pageable), @EntityGraph("instrument")

IPriceAlertService + impl:
- create(userId, request): varlık yok → 404 "Varlık bulunamadı"; varlık veya piyasası pasif → 422 "Bu varlık pasif, alarm kurulamaz" (S15). createdAt = şimdi, saniyeye yuvarlanmış.
  Koşul o anda sağlanıyor olsa da alarm aktif kurulur, burada denetlenmez (FR-ALR-05).
- list(userId, page): createdAt, sonra id azalan
- delete(userId, id): yok → 404 "Alarm bulunamadı", başkasının → 403. Tetiklenmiş alarm da silinir, bildirimi kalır

IPriceAlertController + impl, /api/v1/alerts, hepsi ALERT_MANAGE:
  GET "" (page, size) → DtoPage<DtoAlert>
  POST ""             → DtoAlert
  DELETE "/{id}"      → Void
Düzenleme ve yeniden etkinleştirme adresi yazılmaz (FR-ALR-04, mobil M25).
```

### P-9.4 – Alarmın tetiklenmesi
```text
- PriceAlertRepository.lockTriggered(Collection<Long> instrumentIds), @Lock(PESSIMISTIC_WRITE):
  select a from PriceAlert a
  where a.active = true and a.instrument.id in :instrumentIds
    and ((a.condition = ABOVE and a.targetPrice <= a.instrument.currentPrice)
      or (a.condition = BELOW and a.targetPrice >= a.instrument.currentPrice))
  order by a.id
  Eşitlik tetikler (FR-ALR-02). Hibernate sorgudan önce bekleyen fiyat değişikliğini kendiliğinden yazar, sorgu yeni fiyatı görür.
- IPriceAlertService.checkAlerts(Collection<Instrument> changed), @Transactional: çağıranın transaction'ına katılır. Liste boşsa sorgu atmaz. Tetiklenen her alarmda active = false, triggeredAt = şimdi (saniyeye yuvarlanmış; ikisi birlikte değişmezse veritabanı CHECK'i reddeder) ve sahibine PRICE_ALERT bildirimi.
- PriceServiceImpl: simulateStep fiyatı değişen varlıkları toplar ve sonda bir kez checkAlerts çağırır; applyMarketEvent ve setPrice da kendi değiştirdikleri varlıklarla çağırır. Kapalı piyasadaki varlık simülatör adımında listeye girmez. Fiyat artık doğrudan setCurrentPrice ile yazılır, changePrice kalkar; sınıfın üstüne "fiyatı değiştiren her metot sonunda checkAlerts çağırır" notu yazılır.
- recordHistory (dakikalık kayıt) ve yeni varlığın başlangıç fiyatı alarm denetlemez: fiyat değişmiyor.
```

### P-9.5 – Unit testler
```text
Etiketsiz, Mockito, Clock.fixed. Beklenen değerler elle hesaplanmıştır.

unit/service/WatchlistServiceImplTest:
- FR-WCH-02 varlıklar sembol sırasıyla döner
- FR-WCH-01, 03 aynı ad CONFLICT, listeye kendi adını yeniden vermek serbest
- FR-WCH-05 listedeki varlık CONFLICT, olmayan varlık NO_RECORD_EXIST · FR-WCH-06 listede olmayan varlık NO_RECORD_EXIST
- FR-WCH-07 / INV-07 başkasının listesinde her işlem FORBIDDEN ve hiçbir şey yazılmaz
unit/service/PriceAlertServiceImplTest:
- FR-ALR-01 alarm aktif ve doğru zamanla kurulur; pasif varlık ve pasif piyasa BUSINESS_RULE
- FR-ALR-03 tetiklenince active false, triggeredAt dolu, sahibine tek PRICE_ALERT; metin "THYAO 110,00 TL hedefinize ulaştı. Şu anki fiyat: 112,35 TL"
- FR-ALR-02 değişen varlık yoksa sorgu atılmaz · FR-ALR-08 / INV-07 başkasının alarmını silme FORBIDDEN
unit/service/PriceServiceImplTest:
- FR-ALR-02 simülatör adımı sadece açık piyasanın varlıklarını, piyasa olayı ve setPrice değiştirdiklerini denetletir; dakikalık kayıt denetletmez
unit/service/NotificationServiceImplTest:
- FR-NTF-02 okunmamış bildirim okundu olur, okunmuş olan değişmez, başkasınınki FORBIDDEN, olmayan NO_RECORD_EXIST
unit/service/OrderServiceImplTest:
- FR-NTF-06 kuyruktaki emir gerçekleşince ORDER_FILLED ("THYAO: 5 adet alış, 101,20 TL fiyattan"), reddedilince ORDER_REJECTED (nedeniyle); createOrder hiç bildirim üretmez
unit/service/PriceTextTest: NFR-API-07 1234.5000 → "1.234,50", 0.0001 → "0,0001", 110 → "110,00"
unit/dto/WatchlistAlertDtoValidationTest:
- FR-WCH-01 boş ve sadece boşluk ret, 50 kabul, 51 ret, kontrol karakteri ret
- FR-ALR-01 hedef 0 ve −1 ret, 0,0001 kabul, 5 ondalık ret; boş alanlar ret
```

### P-9.6 – Integration testler
```text
@Tag("integration"), TradingIntegrationTest'i extend eder. Fiyatı POST /api/test/prices/{symbol} değiştirir.

integration/controller/WatchlistControllerTest:
- FR-WCH-01, 02 liste oluşturma, varlıklarıyla okuma, sadece kendi listeleri; aynı ad 409, başka kullanıcının aynı adı 200
- FR-WCH-03, 04 ad değiştirme, silme (varlık duruyor), olmayan liste 404
- FR-WCH-05, 06 ekleme, ikinci ekleme 409, olmayan varlık 404, çıkarma, listede olmayan 404
- FR-WCH-07 / INV-07 başkasının listesine dört değiştirme isteği (ad, silme, ekleme, çıkarma) 403, liste değişmez
- FR-WCH-05 aynı varlığı aynı anda ekleyen iki istekten ikincisi 409 (late kalıbı)
- FR-WCH-01 aynı adla aynı anda oluşturulan iki listeden ikincisi 409; FR-WCH-05 liste silinirken eklenen varlık 404 (late)
integration/controller/PriceAlertControllerTest:
- FR-ALR-01 kurma; 0, negatif, 5 ondalık ve bilinmeyen condition 400; olmayan varlık 404; pasif varlık 422
- FR-ALR-06 sayfalı, yeniden eskiye, sadece kendi alarmları · FR-ALR-07, 08 / INV-07 silme, olmayan 404, başkasınınki 403
integration/service/PriceAlertTest:
- FR-ALR-02, 03, 04 / NFR-TST-01 ABOVE 110 ve BELOW 90: fiyat 109,99 → 0 bildirim, 110,00 → 1, 111 → 1, 90,0001 → 1, 90 → 2, 80 → 2
- FR-ALR-05 fiyat 120 iken kurulan ABOVE 110 kurulunca tetiklenmez, fiyat 119 olunca tetiklenir
- FR-ALR-02 piyasa olayı (100 → −%10, BELOW 95) ve simülatör adımı tetikler; kapalı piyasanın alarmı adımda tetiklenmez
- FR-ALR-03 alarm silinirken fiyat değişince fiyat yazılır, diğer kullanıcının bildirimi oluşur, silinenin oluşmaz (late)
- FR-ALR-04 aynı anda iki fiyat değişikliğinde tek bildirim (late)
integration/controller/NotificationControllerTest:
- FR-NTF-01 sayfalı, yeniden eskiye, sadece kendi bildirimleri · FR-NTF-02 okundu, ikinci kez 200, olmayan 404, başkasınınki 403 / INV-07
- FR-NTF-04 3 bildirimden 1'i okununca count 2 · FR-NTF-03 hepsi okununca 0, başka kullanıcınınki aynı
- FR-NTF-05 lig bitince LEAGUE_FINISHED listede görünür
integration/service/OrderQueueTest:
- FR-NTF-06 açılışta gerçekleşen emir ORDER_FILLED, reddedilen ORDER_REJECTED; piyasa açıkken verilen emir ve anında ret bildirim üretmez; lig bitince iptal edilen emir de üretmez
integration/security/WatchlistAlertAuthorizationTest:
- FR-WCH-08, FR-ALR-09 / INV-08 / NFR-SEC-05 9 adres İzleyici, Admin ve Piyasa Yöneticisinde 403 (1006); bildirim adresleri dört rolde 200; hepsi tokensız 401
integration/config/SecurityConfigTest: NFR-API-06 /v3/api-docs bu dosyanın 13 işlemini içerir.
```

### P-9.7 – Bildirim silme (mobil B21)
```text
Mobil Bildirimler ekranı istedi: liste sadece büyüyor, silme adresi yok. Mevcut adresler, JSON alanları ve notifications tablosu değişmez, migration yazılmaz.

NotificationRepository:
- @Modifying deleteRead(Long userId): tek DELETE sorgusu, sadece o kullanıcının okunmuş satırları (markAllRead'in kalıbı)

INotificationService'e eklenir:
- delete(userId, id): yok → 404 "Bildirim bulunamadı", başkasının → 403 (FORBIDDEN, detay null) ve kayıt kalır. Okunmamış bildirim de silinir (FR-NTF-07, örnek: PriceAlertServiceImpl#delete). Bildirimi bulma ve sahiplik kontrolü markRead ile ortak tek private metottur.
- deleteRead(userId): silinecek bir şey yoksa da hata vermez (FR-NTF-08)

INotificationController + impl. Yetki kodu yok, giriş yapmış herkes:
  DELETE "/{id}"   → Void, data null
  DELETE "/read"   → Void, data null
"/read" sabit bir adrestir, Spring onu "/{id}"den önce seçer. Karışsaydı "read" sayıya çevrilemez ve 400 dönerdi, testler 200 bekleyerek bunu gösterir.

AI ajanı (ai-agent/):
- EndpointTable: iki satır, ikisi de SIGNED_IN. Eksik kalırsa 9. senaryo pipeline'ı 5a'da durdurur.
- OwnershipScenario: Veli, Ali'nin bildirimini silmeyi dener → 403 (INV-07 / FR-NTF-07). Bildirimin yerinde kaldığını senaryonun sonundaki önce/sonra karşılaştırması zaten denetler. rules() listesine FR-NTF-07 eklenir.

Testler (beklenen değerler gereksinimden):
unit/service/NotificationServiceImplTest:
- FR-NTF-07 sahibi okunmuş ve okunmamış bildirimini siler
- FR-NTF-07 / INV-07 başkasınınki FORBIDDEN, olmayan NO_RECORD_EXIST, ikisinde de hiçbir şey silinmez
integration/controller/NotificationControllerTest:
- FR-NTF-07 / FR-NTF-04 3 okunmamış bildirimden biri silinince listede 2 kayıt kalır ve count 2 olur; ikinci silme 404 "Bildirim bulunamadı"
- FR-NTF-07 / INV-07 başkasının bildirimi 403 (1006) ve sahibinin listesinde kalır
- FR-NTF-08 2 okunmuş ve 1 okunmamış bildirimden sadece okunmamış olan kalır, count 1; başka kullanıcının okunmuş bildirimi kalır
- FR-NTF-08 hiç bildirim yokken ve hepsi okunmamışken 200, okunmamışlar kalır
integration/security/WatchlistAlertAuthorizationTest: bildirim adreslerine iki yeni istek eklenir (dört rolde 200, tokensız 401)
integration/config/SecurityConfigTest: NFR-API-06 /v3/api-docs iki yeni işlemi içerir

Yalnızca bu dosyalar değişir. React tarafı P-11.13'tedir.
```

## Kabul kriterleri

- **AC-9.1** (FR-WCH-01, 02) Liste oluşturulur, 200 ve boş `items`. Aynı kullanıcıda aynı ad 409, 0 veya 51 karakter 400. `GET /watchlists` sadece kendi listelerini, varlıkların güncel fiyatıyla döner.
- **AC-9.2** (FR-WCH-03…06) Ad değişir, liste silinir, varlık eklenir ve çıkarılır. Aynı varlık ikinci kez 409, olmayan liste veya varlık 404.
- **AC-9.3** (FR-WCH-07, FR-ALR-08, FR-NTF-02, INV-07) Başkasının listesi, alarmı veya bildirimi 403 ve kayıt değişmez.
- **AC-9.4** (FR-ALR-01) Alarm 200 ile aktif kurulur. Hedef ≤ 0 veya 4'ten fazla ondalık 400, olmayan varlık 404, pasif varlık 422.
- **AC-9.5** (FR-ALR-02, 04) ABOVE 110 alarmı 109,99'da tetiklenmez, 110,00'da tetiklenir, 111'de ikinci bildirim oluşmaz.
- **AC-9.6** (FR-ALR-02, 05, NFR-TST-01) Test adresi, piyasa olayı ve simülatör adımı alarmları denetler. Koşulu kurulurken sağlanan alarm ilk fiyat değişiminde tetiklenir.
- **AC-9.7** (FR-ALR-03, FR-NTF-05) Tetiklenen alarmda `active` false, `triggeredAt` dolu; sahibinde sembol, hedef ve o anki fiyatı içeren tek `PRICE_ALERT`.
- **AC-9.8** (FR-ALR-03) Alarm tam tetiklenirken silinirse fiyat değişikliği geri alınmaz ve diğer alarmlar çalışır.
- **AC-9.9** (FR-ALR-06, FR-NTF-01, NFR-API-04) Alarm ve bildirim listesi sabit sayfa formatında, yeniden eskiye.
- **AC-9.10** (FR-NTF-02…04) 3 bildirimden 1'i okununca `count` 2, `read-all` sonrası 0; başka kullanıcınınki değişmez.
- **AC-9.11** (FR-NTF-06) Kuyrukta gerçekleşen emir `ORDER_FILLED`, reddedilen `ORDER_REJECTED` üretir. Hemen sonuçlanan emir üretmez.
- **AC-9.12** (FR-WCH-08, FR-ALR-09, INV-08) Yetkisiz üç rolde 9 adres 403 (`1006`), tokensız 401.
- **AC-9.13** (NFR-API-06) `/v3/api-docs` bu dosyanın 13 işlemini içerir.
- **AC-9.14** Unit ve integration komutları yeşil. Push sonrası canlıda BTC'ye güncel fiyatın biraz üstüne ve altına iki alarm kurulur, simülatör birini tetikleyince bildirimi görünür ve okundu yapılır.
- **AC-9.15** (FR-NTF-07, FR-NTF-04) Kendi bildirimini silen 200 ve `data: null` alır, bildirim listeden kalkar. Silinen okunmamışsa `count` 1 azalır. İkinci silme ve olmayan id 404 "Bildirim bulunamadı".
- **AC-9.16** (FR-NTF-07, INV-07) Başkasının bildirimini silme isteği 403 (`1006`), bildirim sahibinin listesinde kalır.
- **AC-9.17** (FR-NTF-08) `DELETE /notifications/read` 200 döner ve sadece isteği yapanın okunmuş bildirimlerini siler. Silinecek bildirim yoksa da 200.
- **AC-9.18** (NFR-API-06, NFR-SEC-03, INV-08) İki yeni işlem `/v3/api-docs`'ta görünür, tokensız 401 alır. Ajanın 10 sabit senaryosu yeşildir.

## Kapsam dışı

- Push bildirim, WebSocket, e-posta. Alarm düzenleme ve yeniden etkinleştirme (mobil M25).
- Bildirimde hedef kaydın id'si (`targetId`): mobil 02 açık nokta 2 öneriyle kapalı. Gerekirse sonradan yeni alan olarak eklenir.
- Eski bildirimlerin kendiliğinden temizlenmesi (kullanıcı kendisi siler, P-9.7), silinen bildirimi geri getirme. Liste ve alarm sayısına üst sınır.
- React sayfaları (Faz 9).

## Çıktılar

`dto/DtoWatchlist`, `dto/DtoWatchlistItem`, `dto/DtoWatchlistIU`, `dto/DtoWatchlistItemIU`, `dto/DtoAlert`, `dto/DtoAlertIU`, `dto/DtoNotification`, `dto/DtoUnreadCount`, `repository/WatchlistRepository`, `repository/PriceAlertRepository`, `repository/NotificationRepository`, `service/IWatchlistService`, `service/IPriceAlertService`, `service/INotificationService` + impl, `service/PriceText`, `service/impl/PriceServiceImpl`, `service/impl/OrderServiceImpl`, `controller/IWatchlistController`, `controller/IPriceAlertController`, `controller/INotificationController` + impl · Testler: `unit/service/WatchlistServiceImplTest`, `unit/service/PriceAlertServiceImplTest`, `unit/service/PriceServiceImplTest`, `unit/service/NotificationServiceImplTest`, `unit/service/OrderServiceImplTest`, `unit/service/PriceTextTest`, `unit/dto/WatchlistAlertDtoValidationTest`, `integration/controller/WatchlistControllerTest`, `integration/controller/PriceAlertControllerTest`, `integration/controller/NotificationControllerTest`, `integration/service/PriceAlertTest`, `integration/service/OrderQueueTest`, `integration/security/WatchlistAlertAuthorizationTest`, `integration/config/SecurityConfigTest` · P-9.7: `ai-agent` `scenario/EndpointTable`, `scenario/OwnershipScenario`

**Mobil etkisi 🔗:** 13 yeni işlem, mevcut cevaplar değişmez. Mobilin bilmesi gerekenler: izleme listesi sayfasızdır; silme ve çıkarma `data: null` döner, ekleme listenin son hâlini döner; pasif varlığa alarm 422; alarm ve izleme cevaplarında varlığın id'si `instrumentId`'dir. Faz bitince mobil oturuma `10` ile birlikte tek prompt verilir. P-9.7 iki işlem daha ekler (B21): ikisi de `data: null` döner, gövde almaz.

## Doğrulama

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 288 test, 0 hata (24 Ara) |
| `./mvnw test "-Dgroups=integration"` | ✅ 362 test, 0 hata (24 Ara) |
| AC-9.1…9.13 | ✅ testlerle doğrulandı |
| Pipeline ve canlı (AC-9.14, push sonrası) | ✅ 24 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51593180406) baştan sona yeşil (E2E ve AI Agent aşamaları yer tutucu), canlıdaki commit `a684dcc`. Canlıda bir deneme kullanıcısıyla: BTC 92.524,9682 iken 92.571,2307 üstüne ve 92.478,7057 altına iki alarm kuruldu. Fiyat 92.432,6458'e inince alttaki yaklaşık 5 sn içinde tetiklendi, bildirimi göründü, okundu yapılınca okunmamış sayısı 1'den 0'a indi. Sonraki 12 sn'de ikinci bildirim gelmedi. İzleme listesinde ekleme, ad değiştirme, çıkarma ve silme çalıştı; aynı ad ve ikinci ekleme 409, hedef 0 400, tokensız 401, yönetim adresleri Yatırımcıda 403. Kuyruktaki emrin bildirimi canlıda denenmedi, integration testleriyle doğrulandı |
| P-9.7: unit, integration, ajanın kendi testleri (`./mvnw -f ai-agent/pom.xml package`) | ✅ 341 unit, 427 integration, 468 ajan testi, 0 hata (31 Ara) |
| P-9.7: ajanın 10 sabit senaryosu, yerelde `ci` profiliyle açılan jar'a karşı (LLM'siz) | ✅ 10/10 yeşil, uygulama logunda ERROR yok (31 Ara). Veli'nin Ali'nin bildirimini silme isteği 403; girişsiz iki istek 401; `/notifications/abc` 400 |
| AC-9.15…9.18 | ✅ testlerle ve senaryolarla doğrulandı. Canlıda henüz denenmedi (push yapılmadı) |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 24 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Koddan önce projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi: alarm silinirken fiyat değişimi (kilitli ve kilitsiz), aynı anda iki fiyat değişikliği, eşik değerleri | S15 kullanıcının kararı (24 Ara), dosyayı kullanıcı onayladı | `ec1d1c7` |
| 24 Ara | P-9.1 (P-9.5, P-9.6 izleme kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | İzleme listesi: 4 DTO, repository, servis, controller, 6 adres; 31 yeni test ve belge testi. Tam takım yeşil: unit 261, integration 329 | Yok. Prompt'a iki eşzamanlılık testi eklendi (aynı adla oluşturma, silinirken ekleme), silme satırı açıklandı | `d1349f1` |
| 24 Ara | P-9.2 (P-9.5, P-9.6 bildirim kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Bildirim listesi, okundu, hepsi okundu ve sayaç; kuyruktaki emrin `ORDER_FILLED` ve `ORDER_REJECTED` bildirimi; `PriceText` | Yok | `9a34bcf` |
| 24 Ara | P-9.3 (P-9.5, P-9.6 alarm kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Alarm kurma, listeleme, silme | Yok | `eae76bf` |
| 24 Ara | P-9.4 (P-9.5, P-9.6 tetikleme kısmı) | Claude Opus 5.6 (Claude Code, VS Code) | Alarm denetimi üç fiyat yolunun sonunda, kilitli tek sorguyla. Geçici kopyada kilitler kaldırılınca üç çakışma testi düştü, yani testler kilidi gerçekten koruyor | `changePrice` metodu kalktı: denetim adım başına bir kez yapıldığı için metoda gerek kalmadı | `4eb77f3` |
| 31 Ara | P-9.7 (doküman) | Claude Opus 5.6 (Claude Code) | FR-NTF-07, 08, P-9.7 ve AC-9.15…9.18 yazıldı | İstek mobilden (B21), dosyayı kullanıcı onayladı | `aa29db5` |
| 31 Ara | P-9.7 | Claude Opus 5.6 (Claude Code) | `DELETE /notifications/{id}` ve `DELETE /notifications/read`; 2 yeni unit, 4 yeni integration testi, yetki ve belge testlerine iki yeni adres; ajanın tablosuna iki satır, sahiplik senaryosuna silme denemesi | Yok | `d2db78a` |
