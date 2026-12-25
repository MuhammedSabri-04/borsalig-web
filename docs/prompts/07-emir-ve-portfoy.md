---
tags: [borsalig, ydg, pdd, prompts, emir, portfoy]
---

# 07 – Emir ve portföy

**Amaç:** Yatırımcının kişisel veya lig portföyünden hisse alıp satması; piyasa kapalıyken emrin tutarını bloke ederek kuyrukta beklemesi; portföyün, kâr/zararın ve işlem geçmişinin gösterilmesi. Hangi istek hangi sırayla gelirse gelsin nakit ve adet eksiye düşmez.

**Bağlam:** Faz 0–5 bitti. `Portfolio`, `Holding`, `Order`, `Trade`, `League`, `LeagueMember` entity'leri var; ilk üçünde `@Version` duruyor (P-4.2). Tablolardaki CHECK'ler ikinci kilittir: `cash_balance >= 0`, `reserved_cash <= cash_balance`, `quantity >= 1` (P-4.1). Bu fazda yeni migration gerekmez. Kayıtta 100.000 nakitli kişisel portföy açılıyor (P-5.6). `IMarketService.isOpen` piyasanın açık olup olmadığını söylüyor (P-6.2), `DtoPage` ve `DtoPageIU` hazır (P-6.1), test saati ve test fiyatı var (P-6.6). `ORDER_CREATE`, `ORDER_CANCEL` ve `PORTFOLIO_READ` seed'de sadece Yatırımcıdadır.

**Gereksinimler:** FR-TRD-01 … FR-TRD-29 (24 hariç, Faz 7'de) · FR-PRT-02 … FR-PRT-08 · FR-MKT-07 (emir kısmı) · FR-LGE-18, 23, 25 (portföy ve emirdeki kısmı) · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-04, 05 · NFR-TST-03 · INV-01, 02, 03, 06 (kapalı piyasa kısmı), 07, 08

**Referans dokümanlar:** `AGENTS.md` · `docs/requirements.md` "Ortak kabul kuralları", TRD, PRT, INV-01…03, INV-06…08 · `docs/PLAN.md` K10, B9, B11, B17 · `06-piyasa-ve-simulator.md` P-6.1 (sayfalama), P-6.2 (`isOpen`), P-6.5 (zamanlanmış görev), P-6.6 (test adresleri) · `borsalig-mobile: docs/prompts/04-database-design.md` §9 (transaction sınırları), §11 madde 1

> [!note] Bu dosyayla `requirements.md`'de değişenler
> **Kullanıcının 23 Ara kararları (işlendi):**
> - FR-MKT-07, FR-TRD-20: pasifleştirilen piyasanın bekleyen emirleri reddedilmez, bekler.
> - FR-TRD-27: bloke tutar emir kaydında kalır, API'de sadece `PENDING` emirde görünür (mobil 04 §11 madde 1 kapanır).
> - FR-TRD-29 (yeni): tutarı 0,00'a yuvarlanan alım reddedilir. FR-TRD-21'in listesine de eklendi.
>
> **Dosyanın onayıyla "(öneri)" işareti kalkanlar (23 Ara):**
> - INV-01 denetim 4'e eklenen yuvarlama cümlesi. Yazılmazsa AI ajanı küsuratlı fiyatlarda yanlış alarm verir.
> - NFR-TST-03, FR-LGE-18, FR-LGE-25: bu fazda kodlanıyorlar, metinleri aynı kalır.

## Bu dosyadaki kararlar

"Denendi" yazanlar 23 Ara'da projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi.

| Konu | Karar | Neden |
|---|---|---|
| Reddedilen emri saklamak | Servis emri `REJECTED` kaydeder, sonra `OrderRejectedException` fırlatır. Transaction **sadece bu hatada** geri alınmaz: `noRollbackFor = OrderRejectedException.class` | Kullanıcı 422 alır, emir geçmişte görünür. Denendi: `noRollbackFor = BaseException.class` yazılırsa olmayan portföyle gelen istek 404 yerine 500 döner (`UnexpectedRollbackException`) |
| Aynı anda iki emir | Optimistic locking (`@Version`). Kaybeden 409 alır, kendiliğinden yeniden denenmez | `BorsaLig.md` §12. Denendi: bugünkü kod bu durumda 500 dönüyor, P-7.1 bunu 409'a çevirir |
| Yazma sırası | Gerçekleşmede önce portföyün nakdi yazılır ve `flush` edilir, pozisyon ondan sonra | Denendi: flush olmazsa aynı hissenin aynı anda iki **ilk** alımında ikincisi `version` yerine unique kısıta takılıyor ve 500 dönüyor. Flush ile 409 |
| Adedin tipi | İstekte `BigDecimal`, tam sayı olduğu `@Digits(fraction = 0)` ile denetlenir | Denendi: alan `Integer` olursa Jackson `1.5` adedi sessizce 1 yapıp emri kabul ediyor. FR-TRD-08 400 istiyor |
| Sayı olarak gelen enum | `spring.jackson.datatype.enum.fail-on-numbers-for-enums: true` | Denendi: ayar yokken `"side": 0` BUY, `"type": 0` MARKET sayılıyor. Ayarla 400. Faz 5'teki `targetType` için de geçerli olur; mobil metin gönderdiği için etkilenmez |
| Kuyruğun işlenmesi | Her emir kendi transaction'ında | Birinin hatası diğerlerini geri almaz |
| Kuyruk görevi | Simülatörden ayrı görev ve ayrı ayar (`order-queue.enabled`), `test` ve `ci`'da kapalı | Simülatör demoda durdurulunca bekleyen emirler takılmasın. Testte emri ne zaman işleteceğini test belirler |
| Lig kuralları | Emir servisinde şimdi yazılır (FR-TRD-13, 14, 15, FR-LGE-18) | `League` tablosu hazır, servis bir kez yazılır. Faz 7'de gerçek lig adresleriyle yeniden denenir |
| Lig durumu | `League.statusAt(now)` tek yerde hesaplar | Portföy listesi, emir ve Faz 7'deki lig adresleri aynı cevabı verir (FR-LGE-25) |
| Açılış fiyatı | Olduğu gibi kalır: kapalı piyasada simülatör durur (FR-SIM-05), gece farkını sadece piyasa olayı (FR-SIM-08) oluşturur. Bekleyen emir hangi fiyattan açılırsa ondan gerçekleşir | Kullanıcının kararı (23 Ara). Açılışta rastgele fark istenmedi; demoda fark, piyasa kapalıyken yöneticinin verdiği olayla gösterilir |
| Zaman | `createdAt` ve `executedAt` saniyeye yuvarlanır | NFR-API-08'in biçimi. Aynı saniyedeki emirlerin sırasını id belirler |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her prompt'a `requirements.md` TRD ve PRT bölümleri referans olarak verilir. Bir adımın testleri P-7.6 ve P-7.7'deki listeden o adımla birlikte yazılır.

### P-7.1 – Ortak altyapı: çakışma hatası, ret hatası, lig durumu
```text
Emir ve portföyün kullanacağı parçalar. Mevcut endpoint'lerin başarılı cevapları değişmez.
- handler/GlobalExceptionHandler: @ExceptionHandler(org.springframework.dao.ConcurrencyFailureException.class) → 409 CONFLICT (1003), mesaj "Bu kayıt aynı anda başka bir işlemle değişti, lütfen tekrar deneyin". Üst sınıf yakalanır: @Version çakışması (ObjectOptimisticLockingFailureException) da veritabanının çözdüğü karşılıklı kilitlenme (deadlock) de bunun alt sınıfıdır. Ayrı ele alınmazsa genel handler 500 döner.
- exception/OrderRejectedException extends BaseException: constructor (String reason), MessageType.BUSINESS_RULE. Ayrı sınıf olmasının tek nedeni, createOrder transaction'ının sadece bu hatada geri alınmamasıdır (P-7.3). Handler'a ek gerekmez, BaseException gibi 422 döner.
- application.yml: spring.jackson.datatype.enum.fail-on-numbers-for-enums: true, neden açıldığını söyleyen bir yorumla.
- model/League'e LeagueStatus statusAt(LocalDateTime now) (FR-LGE-25), bu sırayla: status FINISHED ise FINISHED → now endAt'ten önce değilse FINISHED → now startAt'ten önceyse PENDING → ACTIVE. İlk kural, zamanından önce bitirilen lig içindir (FR-LGE-19).
Yalnızca bu dosyalar değişir veya oluşur.
```

### P-7.2 – Portföy: liste, detay, işlem geçmişi
```text
DTO'lar (dto paketi, record):
- DtoPortfolioSummary(id, leagueId, leagueName, leagueStatus, leftAt, cashBalance, totalValue). Kişisel portföyde dört lig alanı null.
- DtoPortfolio(id, cashBalance, reservedCash, availableCash, holdingsValue, totalValue, startingBalance, profitLoss, List<DtoHolding> holdings).
- DtoHolding(instrumentId, symbol, name, marketCode, quantity, reservedQuantity, availableQuantity, avgCost, currentPrice, marketValue, profitLoss, profitLossPercent).
- DtoTrade(id, orderId, instrumentId, symbol, side, quantity, price, commission, executedAt).

Hesaplar (FR-PRT-04, FR-PRT-05, INV-03), hepsi HALF_UP:
- marketValue = adet × güncel fiyat, 2 hane.
- Pozisyon profitLoss = (güncel fiyat − avgCost) × adet, 2 hane. profitLossPercent = (güncel fiyat − avgCost) × 100 / avgCost, tek bölmede 2 hane.
- holdingsValue = yuvarlanmış marketValue'ların toplamı. Yuvarlanmamış değerler toplanırsa ekrandaki satırların toplamı alttaki toplamı tutmaz.
- totalValue = cashBalance + holdingsValue (bloke nakit dahil). Portföy profitLoss = totalValue − startingBalance.
- availableCash = cashBalance − reservedCash, availableQuantity = quantity − reservedQuantity.

Repository'ler:
- PortfolioRepository: kullanıcının portföyleri, league aynı sorguda (left join fetch), id sırasıyla; leagueId null değilse sadece o lig. Kişisel portföy kayıtta açıldığı için ilk sıradadır.
- HoldingRepository: List<Holding> findByPortfolioIdIn(Collection<Long>), instrument ve market @EntityGraph ile, sembole göre sıralı. Liste de detay da bunu kullanır: portföy başına ayrı sorgu atılmaz.
- LeagueMemberRepository: kullanıcının verilen liglerdeki üyelikleri (leftAt için).
- TradeRepository: Page<Trade>, order.portfolio.id ile; order ve instrument aynı sorguda.

IPortfolioService + impl/PortfolioServiceImpl, @Transactional(readOnly = true):
- Portfolio findOwned(Long portfolioId, Long userId): yoksa NO_RECORD_EXIST ("Portföy bulunamadı"), başkasınınsa FORBIDDEN. Sahiplik kuralı sadece burada yazılır, emir servisi de bunu çağırır (INV-07).
- List<DtoPortfolioSummary> list(Long userId, Long leagueId): leagueStatus = league.statusAt(şimdi). Üye olunmayan veya olmayan lig boş liste verir (FR-PRT-02). Üyelik kaydı bulunamazsa leftAt null kalır, liste 500 dönmez.
- DtoPortfolio get(Long userId, Long portfolioId) (FR-PRT-03).
- DtoPage<DtoTrade> trades(Long userId, Long portfolioId, DtoPageIU page): executedAt sonra id, yeniden eskiye (FR-PRT-07).
- list ve get tek bir anlık görüntüden okur: @Transactional(readOnly = true, isolation = REPEATABLE_READ). Yoksa nakit ile pozisyonların okunması arasına giren bir emir toplam değeri bir anlığına yanlış gösterir (eski nakit + yeni pozisyon, P-8.4 ile aynı neden).

IPortfolioController + impl/PortfolioControllerImpl (@RequestMapping("/api/v1/portfolios")), üçü de @PreAuthorize("hasAuthority('PORTFOLIO_READ')"):
- GET "" (?leagueId=, @RequestParam(required = false)) → RootEntity<List<DtoPortfolioSummary>>. Sayfalı değildir: FR-PRT-02 sayfa istemez.
- GET /{id} → RootEntity<DtoPortfolio> · GET /{id}/trades → RootEntity<DtoPage<DtoTrade>>.
Kullanıcı @AuthenticationPrincipal'dan alınır, servise id'si verilir.
```

### P-7.3 – Emir verme: alım, satım, ret, blokaj
```text
DTO'lar:
- DtoOrderIU(Long portfolioId, Long instrumentId, OrderSide side, OrderType type, BigDecimal quantity), hepsi @NotNull. quantity: @Min(1) "Adet en az 1 olmalı", @Max(2147483647) "Adet en fazla 2147483647 olabilir", @Digits(integer = 10, fraction = 0) "Adet en fazla 10 haneli bir tam sayı olmalı". Tip Integer OLMAZ: Jackson 1.5'i 1 yapar ve kullanıcı istemediği bir emir verir. Üst sınır yeni kural değildir, kolonun (integer) sınırıdır.
- DtoOrder(id, portfolioId, instrumentId, symbol, side, type, quantity, status, createdAt, price, commission, executedAt, rejectReason, reservedAmount, reservedQuantity) (FR-TRD-18). price, commission ve executedAt sadece FILLED'da; rejectReason sadece REJECTED'da; reservedAmount sadece PENDING alımda; reservedQuantity sadece PENDING satışta dolu. Diğer durumlarda null. static from(Order order, Trade trade), trade null olabilir.

HoldingRepository: Optional<Holding> findByPortfolioIdAndInstrumentId(Long portfolioId, Long instrumentId).
LeagueMemberRepository: boolean existsByLeagueIdAndUserIdAndLeftAtIsNotNull(Long leagueId, Long userId) (ligden ayrılmış mı).

IOrderService + impl/OrderServiceImpl:
DtoOrder createOrder(Long userId, DtoOrderIU request), @Transactional(noRollbackFor = OrderRejectedException.class):
1) portfolioService.findOwned (404, 403). Varlık yoksa NO_RECORD_EXIST ("Varlık bulunamadı"). Bu ikisi emir kaydı bırakmaz (FR-TRD-12, 16).
2) Pozisyonu oku. Bütün okumalar değişiklikten ÖNCE yapılır.
3) rejectReason(order, holding): kural tutmuyorsa nedeni, tutuyorsa null döner. Kuyruk da aynı metodu çağırır (P-7.5). Sıra:
   - varlık pasif → "Bu varlık pasif, emir verilemez" (FR-TRD-11)
   - piyasası pasif → "Bu varlığın piyasası pasif, emir verilemez" (FR-MKT-07)
   - lig portföyüyse: league.statusAt(şimdi) FINISHED → "Lig bitti, emir verilemez" (FR-TRD-13, FR-LGE-18); PENDING → "Lig henüz başlamadı, emir verilemez" (FR-TRD-14); üyenin leftAt'i dolu → "Bu ligden ayrıldınız, emir verilemez" (FR-LGE-23); piyasa league.getMarkets() içinde değil → "Bu ligde bu piyasada işlem yapılamaz" (FR-TRD-15)
   - alımda tutar 0,00 → "İşlem tutarı en az 0,01 TL olmalı" (FR-TRD-29)
   - alımda nakit − bloke nakit < tutar + komisyon → "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor" (FR-TRD-01, 25)
   - satışta pozisyon yok ya da adet − bloke adet < istenen → "Yetersiz adet: elinizde satılabilir bu kadar adet yok" (FR-TRD-07, 26)
4) Neden varsa: emir REJECTED ve rejectReason ile kaydedilir, throw new OrderRejectedException(neden). Bu noktaya kadar portföyde ve pozisyonda hiçbir şey değişmemiş olmalıdır: transaction commit edilecek.
5) marketService.isOpen(piyasa) ise fill, değilse reserve.

Tutarlar (NFR-API-07): tutar = fiyat × adet, 2 hane HALF_UP. Komisyon = fiyat × adet × oran, yuvarlanmamış çarpımdan, 2 hane HALF_UP. Gereken nakit = yuvarlanmış tutar + yuvarlanmış komisyon.

reserve (FR-TRD-10, 25, 26): emir PENDING. Alımda order.reservedAmount = tutar + komisyon ve portföyün reservedCash'i o kadar artar. Satışta pozisyonun reservedQuantity'si adet kadar artar, reservedAmount 0 kalır. Nakit ve adet değişmez.

fill (FR-TRD-02…06), sıra önemlidir:
   a) emir FILLED yapılır ve kaydedilir
   b) buy: nakit −= tutar + komisyon · sell: nakit += tutar − komisyon
   c) portfolioRepository.flush(): version çakışması BURADA çıkar. Flush olmazsa aynı varlığın aynı anda iki ilk alımında ikincisi uk_holdings_portfolio_instrument'a takılır, 409 yerine 500 döner.
   d) buy: toplam adet Math.addExact ile; yeni ortalama = (eski adet × eski ortalama + adet × fiyat) / toplam adet, 4 hane HALF_UP; pozisyon yoksa oluşturulur. Komisyon ortalamaya katılmaz. · sell: adet azalır, ortalama değişmez; tamamı satılıyorsa kayıt silinir. Silmeden önce adet 0 yapılmaz (CHECK quantity >= 1).
   e) trade kaydı: fiyat, adet, komisyon, executedAt = şimdi (saniyeye yuvarlanmış)
buy ve sell ayrı private metotlardır (mobilin izlenebilirlik tablosu OrderServiceImpl#buy yazıyor).

IOrderController + impl/OrderControllerImpl (@RequestMapping("/api/v1/orders")): POST "" → RootEntity<DtoOrder>, @PreAuthorize("hasAuthority('ORDER_CREATE')"). Gerçekleşen de kuyruğa giren de 200'dür, istemci status alanına bakar.
```

### P-7.4 – Emir listesi ve iptal
```text
- DtoOrderQueryIU(Long portfolioId): @NotNull "Portföy boş olamaz". Sorgu parametresi kuralı P-6.1. (Faz 9, P-11.7: isteğe bağlı OrderStatus status eklendi, sorgu search(portfolioId, status, Pageable) oldu.)
- OrderRepository: Page<Order> findByPortfolioId(Long portfolioId, Pageable), instrument @EntityGraph ile. TradeRepository: List<Trade> findByOrderIdIn(Collection<Long>). Sayfadaki emirlerin işlemleri tek sorguda okunur.
- IOrderService:
  - DtoPage<DtoOrder> list(Long userId, Long portfolioId, DtoPageIU page), @Transactional(readOnly = true): findOwned, sonra createdAt ve id ile yeniden eskiye. Dört durum da listededir (FR-TRD-18).
  - DtoOrder cancel(Long userId, Long orderId), @Transactional: emir yoksa NO_RECORD_EXIST ("Emir bulunamadı"); portföyü başkasınınsa 403 (findOwned); PENDING değilse BUSINESS_RULE ("Sadece bekleyen emir iptal edilebilir") (FR-TRD-23). Sonra blokaj çözülür, emir CANCELLED olur (FR-TRD-22).
- Blokajı çözen tek bir private metot (releaseReservation) vardır, iptal ve kuyruk onu çağırır: alımda reservedCash −= order.reservedAmount, satışta reservedQuantity −= quantity. order.reservedAmount sıfırlanmaz, geçmiş için kalır (FR-TRD-27).
- Controller: GET "" (?portfolioId=&page=&size=) PORTFOLIO_READ → RootEntity<DtoPage<DtoOrder>> · POST /{id}/cancel ORDER_CANCEL → RootEntity<DtoOrder>.
```

### P-7.5 – Bekleyen emir kuyruğu
```text
- OrderRepository: List<Long> findPendingIds(Collection<Long> marketIds): status PENDING, instrument.market.id listede; createdAt sonra id sırasıyla (FR-TRD-20).
- IOrderService: void processPendingOrder(Long orderId), @Transactional. Bir emri işler:
  1) Emri ve pozisyonu yeniden oku. Emir yoksa, artık PENDING değilse (kullanıcı iptal etti) ya da piyasa açık değilse hiçbir şey yapmadan dön. (Faz 7, P-8.1: portföyün ligi varsa önce lig satırı kilitlenir; ligin süresi dolmuşsa da dönülür, emri lig bitişi iptal eder.)
  2) releaseReservation: önce emrin KENDİ blokajı çözülür. Diğer bekleyen emirlerin blokajı durur, onların parasıyla işlem yapılmaz.
  3) rejectReason güncel fiyatla yeniden sorulur (FR-TRD-21). Emrin verildiği andaki fiyat hiçbir hesapta kullanılmaz: emir piyasa emridir, açılış fiyatı ne ise ondan gerçekleşir. Neden varsa emir REJECTED olur ve neden yazılır; hata FIRLATILMAZ, karşıda istek yapan kimse yoktur. Yoksa P-7.3'teki fill.
- IOrderQueueService + impl/OrderQueueServiceImpl: void processPending(). @Transactional YOK. Açık piyasaları bulur (aktif piyasalar + isOpen), açık piyasa yoksa döner, findPendingIds'teki her emir için orderService.processPendingOrder çağırır. Bir emirde hata olursa loglanır ve sıradakine geçilir; o emir PENDING kalır, sonraki turda yeniden denenir. Ayrı sınıf olması şart: aynı sınıf içinden çağrılan metotta @Transactional çalışmaz, bütün emirler tek transaction olurdu.
  Pasif piyasa açık sayılmadığı için emirleri kendiliğinden bekler (FR-TRD-20).
- scheduled/OrderQueueJob: @Component @ConditionalOnProperty(name = "order-queue.enabled", havingValue = "true"). @Scheduled(fixedDelayString = "${order-queue.interval-seconds}", timeUnit = TimeUnit.SECONDS), sadece orderQueueService.processPending() çağırır. Simülatörün durdurulmuş olmasına bakmaz.
- application.yml: order-queue.enabled: true, order-queue.interval-seconds: 5. application-test.yml ve application-ci.yml: enabled: false.
- ITestSupportController + impl: POST /api/test/orders/process-pending → processPending(), RootEntity<Void> (NFR-TST-03).
Bildirim (FR-NTF-06) Faz 8'de processPendingOrder'a eklenir, şimdi boş metot yazma.
```

### P-7.6 – Unit testler
```text
Spring context yok, repository'ler mock, zaman Clock.fixed. Beklenen değerler gereksinimden ve elle hesaptan gelir. Aksi yazmıyorsa komisyon oranı 0,002.
unit/service/OrderServiceImplTest:
- FR-TRD-01 nakit 1.000, 10 adet @100 → gereken 1.002 → OrderRejectedException; emir REJECTED ve nedeniyle kaydedilir, nakit 1.000, pozisyon ve işlem kaydı yok. Sınır: nakit 1.002,00 → gerçekleşir ve nakit 0,00; 1.001,99 → ret
- FR-TRD-02 nakit 10.000, 10 @100 → nakit 8.998,00, 10 adet, işlem (100, 10, 2,00)
- FR-TRD-03 oran 0,001 → komisyon 1,00. NFR-API-07: 3 @33,3333 → tutar 100,00, komisyon 0,20, nakit 1.000 → 899,80
- FR-TRD-04 10 @100 + 10 @120 → 20 adet, ortalama 110,0000. 1 @100 + 2 @100,01 → 100,0067
- FR-TRD-05 20 adet (ort. 110), 5 @130 satış → nakit +648,70, 15 adet, ortalama 110
- FR-TRD-06 15 adedin tamamı satılınca pozisyon silinir
- FR-TRD-07 15 varken 16 satış ve hiç pozisyon yokken satış ret; adet ve nakit değişmez
- FR-TRD-10 / FR-TRD-25 kapalı piyasada nakit 1.000, 5 @100 alım → PENDING, bloke 501,00, nakit 1.000, işlem yok. İkinci 5 @100 → ret
- FR-TRD-26 kapalı piyasada 10 adetten 6 satış → bloke adet 6, adet 10. Ardından 5 satış → ret, 4 satış → PENDING
- FR-TRD-11, FR-MKT-07 pasif varlık ve pasif piyasa ret
- FR-TRD-13 / FR-LGE-18 lig bitiş anında (endAt = şimdi) ret, bir saniye önce kabul · FR-TRD-14 başlamadan bir saniye önce ret, tam startAt'te kabul · FR-TRD-15 izinsiz piyasa ret, kişisel portföyde kabul · FR-LGE-23 leftAt doluysa ret
- FR-TRD-29 1 @0,0040 alım ret; 2 @0,0040 kabul, nakit 0,01 azalır; 1 @0,0040 satış kabul
- FR-TRD-20 kapalıyken 10 @100, açılışta fiyat 105 → FILLED, nakit 10.000 → 8.947,90, bloke 0
- FR-TRD-21 nakit 1.000, 10 @99 (bloke 991,98), açılışta 101 (gereken 1.012,02) → REJECTED, nakit 1.000, bloke 0, hata fırlatılmaz
- FR-TRD-21 diğer emrin blokajı korunur: nakit 1.000, A 5 @100 (501,00) ve B 4 @100 (400,80) bekliyor, açılışta 120. A: gereken 601,20 > 1.000 − 400,80 = 599,20 → REJECTED. B: gereken 480,96 → FILLED, nakit 519,04, bloke 0
- FR-TRD-22 iptal: bekleyen alımda bloke nakit, bekleyen satışta bloke adet 0 olur, emir CANCELLED · FR-TRD-23 FILLED, REJECTED ve CANCELLED emrin iptali BUSINESS_RULE
- FR-TRD-27 5 @100 bekleyen alım açılışta 98'den → nakit 1.000 → 509,02, bloke 0; order.reservedAmount 501,00 kalır ama DtoOrder.reservedAmount null
- FR-TRD-20 iptal edilmiş ya da piyasası kapanmış emir processPendingOrder'da değişmez
- FR-TRD-20 / FR-TRD-27 açılış fiyatı (kapanışta 100, 10 adet, nakit 10.000). Alım: açılış 102 → 1.022,04 ödenir, nakit 8.977,96; 98 → 981,96, nakit 9.018,04; 100 → 1.002,00, nakit 8.998,00. Satış: 102 → 1.017,96, 98 → 978,04, 100 → 998,00 gelir. Ortalama maliyet ve işlem fiyatı açılış fiyatıdır, bloke her durumda 0
- FR-TRD-21 sadece kapanış fiyatına yeten nakit (1.002,00) açılış 102 olunca yetmez → REJECTED, nakit 1.002,00
unit/service/PortfolioServiceImplTest:
- FR-PRT-04 başlangıç 10.000, nakit 8.998, 10 adet ort. 100, fiyat 110 → marketValue 1.100,00, pozisyon K/Z 100,00 ve %10,00, totalValue 10.098,00, portföy K/Z 98,00. Zarar: 15 adet ort. 110, fiyat 100 → −150,00 ve %−9,09
- INV-03 fiyatı 10,0050 olan 1'er adetlik üç ayrı varlık → her marketValue 10,01, holdingsValue 30,03 (yuvarlanmadan toplansaydı 30,02 olurdu)
- FR-PRT-05 nakit 1.000, bloke 501 → availableCash 499,00, totalValue 1.000,00
- FR-PRT-06 olmayan portföy NO_RECORD_EXIST, başkasınınki FORBIDDEN · FR-PRT-02 kişisel portföyde lig alanları null
unit/service/OrderQueueServiceImplTest: FR-TRD-20 sadece açık piyasaların emirleri verilen sırayla işlenir; ortadaki emir hata verince sonraki yine işlenir; açık piyasa yoksa emir sorgusu atılmaz.
unit/scheduled/OrderQueueJobTest: FR-TRD-20 görev kuyruk servisini çağırır.
unit/model/LeagueTest: FR-LGE-25 startAt'ten önce PENDING, tam startAt'te ACTIVE, tam endAt'te FINISHED; status FINISHED ise bitişten önce de FINISHED.
unit/dto/OrderDtoValidationTest (gerçek Validator): FR-TRD-08 1 ve 2147483647 geçerli; 0, −1, 1.5, 2147483648 ve null geçersiz.
Genişleyen: unit/handler/GlobalExceptionHandlerTest (FR-TRD-19 ObjectOptimisticLockingFailureException ve CannotAcquireLockException 409, 1003).
```

### P-7.7 – Integration testler
```text
API üzerinden (MockMvc), gerçek PostgreSQL ile. LiveProfileTest dışındakiler aynı context'i paylaşır.
Hazırlık: support/TradingIntegrationTest extends AuthIntegrationTest: nakdi (ve başlangıç bakiyesi) verilen yeni yatırımcı, açık veya kapalı piyasada fiyatı verilen varlık, emir gönderme, portföy okuma.
assertInvariants(portfolioId) INV-01 ve INV-02'nin "Denetim" maddelerini SQL ile uygular: 0 ≤ bloke ≤ nakit; bloke nakit = PENDING alımların toplamı; nakit = başlangıç − alımlar + satışlar; bloke adet = PENDING satışların toplamı; adet = alınan − satılan. Emir oluşturan, iptal eden veya işleyen testler sonda bunu çağırır. INV numarası da ilgili test adlarında geçer (FR numarası gibi).

integration/controller/OrderControllerTest:
- FR-TRD-01 / FR-TRD-02 yetersiz bakiye 422 (1004) ve listede REJECTED + neden; yeterli bakiye 200 FILLED, nakit 8.998
- FR-TRD-04, 05, 06 alım-alım-satım-tamamını satım zinciri: ortalama 110, nakit, pozisyonun kaybolması
- FR-TRD-07, 11, FR-MKT-07, FR-TRD-29 422 ve REJECTED kaydı
- FR-TRD-08 / FR-TRD-09 quantity 0, −1, 1.5 ve eksik; type LIMIT ve 0; side 0: 400, emir kaydı oluşmaz
- FR-TRD-12 olmayan varlık ve portföy 404, emir kaydı oluşmaz
- FR-TRD-13, 14, 15, FR-LGE-18 lig portföyüyle: başlamadan, bittikten sonra ve izinsiz piyasada 422; süren ligde izinli piyasada 200
- FR-TRD-18 / NFR-API-04 25 emir, size=20 → 2 sayfa, yeniden eskiye; dört durumun alanları (P-7.3'teki null kuralı); portfolioId'siz istek 400
- FR-TRD-22 / FR-TRD-23 iptal 200 ve blokaj 0; ikinci iptal 422; olmayan emir 404
integration/service/OrderQueueTest (saat ve kuyruk test adresleriyle):
- FR-TRD-10 / NFR-TST-03 09:00'da verilen emir PENDING; 10:00'a alınıp process-pending çağrılınca FILLED; 09:59:59'da çağrılınca hâlâ PENDING
- FR-TRD-20 / FR-SIM-08 piyasa kapalıyken yönetici piyasa olayıyla fiyatı %2 artırır ya da azaltır: 10 @100 bekleyen alım açılışta 102'den (nakit 8.977,96), 105'ten (8.947,90) ya da 98'den (9.018,04) gerçekleşir, işlem geçmişinde açılış fiyatı görünür
- FR-TRD-20 verilme sırası: nakit sadece birine yetecek kadar düşünce önce verilen gerçekleşir, ikinci REJECTED
- FR-TRD-21, 25, 26, 27 requirements'taki örnekler
- FR-TRD-20 / FR-MKT-07 piyasası pasifleştirilen emir PENDING kalır ve blokajı durur; piyasa yeniden aktif olunca FILLED. Piyasa pasifken iptal edilebilir (FR-TRD-22)
integration/service/OrderConcurrencyTest:
- FR-TRD-19 aynı anda iki adet-10 satış (10 adet var): tam biri 200, diğeri 409 ya da 422; adet 0, nakit 998,00 artar
- FR-TRD-19 nakit 1.000, aynı anda iki adet-6 @100 ilk alım: tam biri 200; nakit 398,80, 6 adet
- FR-TRD-19 çakışma kesin olarak kurulur: test transaction'ı ilk emri verip commit etmeden bekler, ikinci istek kilitte bekler (pg_stat_activity, Awaitility; Thread.sleep yok), commit'ten sonra 409 (1003). İlk alımda da (flush kuralı), kapalı piyasada bekleyen iki alımda da (blokaj version ile korunur, flush yolundan geçmez)
- FR-TRD-22 / FR-TRD-27 aynı emre aynı anda iki iptal: biri 200, geç kalan 409; blokaj bir kez çözülür
- FR-TRD-20 / FR-TRD-22 kuyruk işlerken gelen iptal: biri kazanır; emir FILLED ya da CANCELLED, blokaj 0
- FR-TRD-28 işlem kaydı yazılırken hata: trades tablosuna geçici CHECK (quantity <> 7) NOT VALID eklenir, 7 adetlik emir 500 alır; nakit, pozisyon ve emir listesi önceki hâlindedir. Kuyruktaki emirde de: PENDING kalır, blokajı durur. Kısıt finally'de kaldırılır
integration/controller/PortfolioControllerTest:
- FR-PRT-02 kişisel ve lig portföyü, leagueStatus saate göre, leftAt; leagueId süzgeci; üye olunmayan lig boş liste
- FR-PRT-03, 04, 05 / INV-03 alım sonrası fiyat test adresiyle 110 yapılınca bütün alanlar; currentPrice, GET /instruments/{id} ile aynı
- FR-PRT-07 işlem geçmişi yeniden eskiye; REJECTED ve PENDING emir işlem üretmez
- INV-03 liste ve detay okunurken gerçekleşen alım toplam değeri bozmaz
integration/security/OrderAuthorizationTest:
- INV-07 / FR-TRD-16, 18, 22 / FR-PRT-06 B'nin token'ıyla A'nın portföyüne emir, emir listesi, iptal, detay ve işlem geçmişi 403; A'nın portföyü ve emirleri aynı kalır, emir kaydı oluşmaz
- INV-08 / FR-TRD-17 / FR-PRT-08 Admin, Piyasa Yöneticisi ve İzleyici kendi portföyüyle geçerli istekte 6 adresin hepsinde 403 (1006); tokensız 401
Genişleyenler: SimulatorControllerTest (FR-SIM-08 sayı olarak yazılan targetType 400, P-7.1'in ayarı) · TestSupportControllerTest (NFR-TST-03 200, tokensız 401; test profilinde OrderQueueJob bean'i yok) · LiveProfileTest (NFR-SEC-04 process-pending 404; OrderQueueJob var; FR-TRD-20 SQL ile eklenen, piyasası her an açık (kripto) bekleyen emir kendiliğinden FILLED olur, order-queue.interval-seconds=1) · SecurityConfigTest (NFR-API-06 /v3/api-docs bu fazın 6 adresini içerir).
Her yeni test sınıfının ilk satırı: // P-7.6 veya P-7.7 – <kısa açıklama>
```

## Kabul kriterleri

- **AC-7.1** (FR-TRD-01, INV-01) Nakit 1.000 iken 10 adet @100 alım 422 (`1004`). Emir `REJECTED` ve nedeniyle listede, nakit 1.000, pozisyon yok.
- **AC-7.2** (FR-TRD-02, 03) Nakit 10.000 iken aynı alım 200 `FILLED`: nakit 8.998,00, 10 adet, komisyon 2,00, bir işlem kaydı.
- **AC-7.3** (FR-TRD-04, 05, 06) 10 @100 + 10 @120 → ortalama 110,0000. 5 @130 satış → nakit +648,70, ortalama aynı. Tamamı satılınca pozisyon listede yok.
- **AC-7.4** (FR-TRD-07, INV-02) Eldekinden fazla satış ve olmayan pozisyonun satışı 422, adet ve nakit değişmez.
- **AC-7.5** (FR-TRD-08, 09) Adet 0, −1, 1,5 veya eksik; tür `LIMIT`; sayı olarak yazılmış `side` veya `type`: 400, emir kaydı oluşmaz.
- **AC-7.6** (FR-TRD-11, 29, FR-MKT-07) Pasif varlık, pasif piyasa ve tutarı 0,00 olan alım 422, emir `REJECTED`.
- **AC-7.7** (FR-TRD-12, 16) Olmayan varlık veya portföy 404, başkasının portföyü 403; ikisinde de emir kaydı oluşmaz.
- **AC-7.8** (FR-TRD-13, 14, 15, FR-LGE-18) Lig portföyüyle emir, lig başlamadan, bitiş anından itibaren ve izinsiz piyasada 422.
- **AC-7.9** (FR-TRD-10, 25, 26) Kapalı piyasada emir 200 `PENDING`. 5 @100 alım 501,00'ı, 6 adetlik satış 6 adedi bloke eder; kullanılabilir tutarı aşan ikinci emir 422.
- **AC-7.10** (FR-TRD-20, NFR-TST-03) Saat 10:00'a alınıp `process-pending` çağrılınca bekleyen emirler verilme sırasıyla o anki fiyattan `FILLED` olur: 10 adet @105 → nakit 1.052,10 azalır.
- **AC-7.11** (FR-TRD-21, 27) Açılışta bakiyesi yetmeyen emir `REJECTED` olur, blokajı çözülür, nakit değişmez. Diğer bekleyen emrin blokajı kullanılmaz.
- **AC-7.12** (FR-TRD-20, FR-MKT-07) Pasifleştirilen piyasanın emri `PENDING` kalır, iptal edilebilir; piyasa aktif olunca gerçekleşir.
- **AC-7.13** (FR-TRD-22, 23) Bekleyen emir iptal edilince blokajı 0 olur. Bekleyen olmayan emrin iptali 422.
- **AC-7.14** (FR-TRD-19) Aynı anda gelen iki emirden tam olarak biri başarılıdır, diğeri 409 (`1003`) ya da 422 alır, hiçbiri 500 almaz. Nakit ve adet tek işlem kadar değişir.
- **AC-7.15** (FR-TRD-28) İşlem kaydı yazılamazsa nakit, pozisyon, blokaj ve emir önceki hâlindedir.
- **AC-7.16** (FR-TRD-18, NFR-API-04) Emir listesi sayfalı ve yeniden eskiye; dört durumun her birinde sadece kendi alanları dolu.
- **AC-7.17** (FR-PRT-02) Liste kişisel portföyü ve lig portföylerini `leagueStatus` ve `leftAt` ile verir, `leagueId` ile süzülür.
- **AC-7.18** (FR-PRT-03, 04, 05, INV-03) Başlangıç 10.000, nakit 8.998, 10 adet ort. 100, fiyat 110 → `marketValue` 1.100, `totalValue` 10.098, pozisyon K/Z 100 (%10,00), portföy K/Z 98.
- **AC-7.19** (FR-PRT-07) İşlem geçmişinde sadece gerçekleşen emirler var, yeniden eskiye ve sayfalı.
- **AC-7.20** (FR-PRT-06, INV-07) Başkasının portföyü, emirleri ve işlemleri 403; denemeden sonra o portföy aynıdır.
- **AC-7.21** (FR-TRD-17, FR-PRT-08, INV-08) Admin, Piyasa Yöneticisi ve İzleyici 6 adresin hepsinde 403 (`1006`), tokensız istek 401.
- **AC-7.22** (NFR-SEC-04, NFR-TST-03) `test` profilinde kuyruk görevi yoktur, `process-pending` 200 döner. Canlı ayarda görev vardır ve bekleyen emri kendisi işler, `process-pending` 404 döner.
- **AC-7.23** (NFR-API-06) `/v3/api-docs` bu fazın 6 adresini içerir.
- **AC-7.24** Unit ve integration komutları yeşil. Push sonrası canlıda BTC'den alım 200 `FILLED`, portföyde pozisyon ve kâr/zarar görünür; kapalı piyasada emir `PENDING` olur ve iptal edilir.

## Kapsam dışı

- Lig bitince bekleyen emirlerin iptali (FR-TRD-24), ligden ayrılınca iptal (FR-LGE-23) ve bütün lig adresleri (Faz 7). Bekleyen emir sonuçlanınca bildirim (FR-NTF-06, Faz 8). React sayfaları (Faz 9).
- Çakışan emri sunucunun kendiliğinden yeniden denemesi. Kullanıcı 409 mesajını görür ve kendisi karar verir, arada fiyat değişmiş olabilir.
- Limit emir, kısmi gerçekleşme, açığa satış, emre son geçerlilik tarihi, kur dönüşümü (S10).
- Tek pozisyonda 2.147.483.647'den fazla adet. Pratikte ulaşılamaz: 10.000.000 nakitle bile fiyatın 0,005 TL'nin altına inmesi gerekir. Ulaşılırsa toplama Math.addExact ile yapıldığı için istek hata alır ve hiçbir şey değişmez.

## Çıktılar

`dto/DtoPortfolioSummary`, `dto/DtoPortfolio`, `dto/DtoHolding`, `dto/DtoTrade`, `dto/DtoOrderIU`, `dto/DtoOrder`, `dto/DtoOrderQueryIU`, `exception/OrderRejectedException`, `handler/GlobalExceptionHandler`, `model/League`, `repository/PortfolioRepository`, `repository/HoldingRepository`, `repository/OrderRepository`, `repository/TradeRepository`, `repository/LeagueMemberRepository`, `service/IPortfolioService`, `service/IOrderService`, `service/IOrderQueueService` + impl, `controller/IPortfolioController`, `controller/IOrderController`, `controller/ITestSupportController` + impl, `scheduled/OrderQueueJob`, `application.yml`, `application-test.yml`, `application-ci.yml` · Testler: `unit/service/OrderServiceImplTest`, `unit/service/PortfolioServiceImplTest`, `unit/service/OrderQueueServiceImplTest`, `unit/scheduled/OrderQueueJobTest`, `unit/model/LeagueTest`, `unit/dto/OrderDtoValidationTest`, `unit/handler/GlobalExceptionHandlerTest`, `integration/controller/OrderControllerTest`, `integration/controller/PortfolioControllerTest`, `integration/service/OrderQueueTest`, `integration/service/OrderConcurrencyTest`, `integration/security/OrderAuthorizationTest`, `integration/controller/SimulatorControllerTest`, `integration/controller/TestSupportControllerTest`, `integration/config/LiveProfileTest`, `integration/config/SecurityConfigTest`, yardımcı `support/TradingIntegrationTest`

**Mobil etkisi 🔗:** 6 yeni endpoint, mevcut cevaplar değişmez. Mobilin bilmesi gerekenler: `quantity` JSON'da tam sayı yazılır (`10`; `10.0` 400 alır); emir cevabında 200 hem `FILLED` hem `PENDING` içindir; 409'da "tekrar deneyin" mesajı gösterilir; `reservedAmount` ve `reservedQuantity` sadece `PENDING` emirde doludur; `GET /portfolios` sayfasızdır. FR-TRD-29 yenidir ve FR-MKT-07, FR-TRD-20, 21, 27 değişti: mobil 02'ye işlenmesi, mobil 04 §11 madde 1'in kapatılması için faz bitince mobil oturuma ayrı bir prompt verilir.

## Doğrulama

> [!warning] Push'tan sonra
> Kuyruk görevi canlıda 5 saniyede bir çalışır, yeni ortam değişkeni ve migration gerekmez. Render uygulamayı uyutursa kuyruk da durur: bekleyen emir, uygulama uyanınca ve piyasa o an açıksa gerçekleşir. Demoda kapalı piyasa gösterilecekse BIST 10:00–18:00, NASDAQ 17:30–23:59 arasında açıktır.

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 23 Ara: 201 test, 0 hata |
| `./mvnw test "-Dgroups=integration"` | ✅ 23 Ara: 240 test, 0 hata (iki parça hâlinde, 118 + 122). OrderControllerTest 29, OrderQueueTest 15, OrderAuthorizationTest 14, OrderConcurrencyTest 10, PortfolioControllerTest 9, SecurityConfigTest 18, SimulatorControllerTest 9, TestSupportControllerTest 8, LiveProfileTest 4, önceki fazlardan 124 |
| `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`, Swagger'dan al, sat, kapalı piyasaya emir ver, iptal et, portföye bak | ✅ 23 Ara: aynı adımlar Swagger yerine HTTP istekleriyle, paketlenmiş jar canlıdaki gibi profilsiz ve geçici bir PostgreSQL 16 container'ıyla çalıştırılarak denendi. 2 ETH @3.500,7469 alım → nakit 92.991,51; 1 ETH satış → 96.488,76; 50 ETH satış 422; 1,5 adet 400; başkasının portföyüne emir 403. Kapalı piyasada 10 THYAO @100 → `PENDING`, 1.002,00 bloke; ikinci emir iptal edildi. Kapalıyken +%2 olay verildi, emir beklemeye devam etti; piyasa açılınca 2,1 saniyede 102'den `FILLED` oldu, 1.022,04 ödendi, bloke 0. `/api/test/orders/process-pending` 404 |
| AC-7.1…7.23 | ✅ 23 Ara: yukarıdaki testlerle karşılandı. Test listesi tek tek karşılaştırıldı; FR-TRD-24 dışında (Faz 7) bu fazın her FR numarası bir test adında geçiyor. Geçici kopyalarda emir kodunda denenen 31 bozmanın hepsini testler yakaladı |
| Pipeline ve canlı (AC-7.24, push sonrası) | ✅ 23 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51353825173) baştan sona yeşil, canlıdaki commit `48a6593`. Canlıda 1 BTC @93.372,4841 alım `FILLED`, nakit 6.534,15 (elle hesapla aynı); satış sonrası 99.735,68; olmayan pozisyonun satışı 422; başkasının portföyü, emirleri ve iptali 403, tokensız 401. NASDAQ kapalıyken 10 AAPL → `PENDING`, 2.509,47 bloke; iptal 200 ve bloke 0, ikinci iptal 422. Kuyruk: 17:25'te @250,6959 verilen emir, NASDAQ açılınca 17:30:02'de 250,5456'dan kendiliğinden `FILLED` oldu, nakit 97.492,03, bloke 0. `/api/test/orders/process-pending` geçerli token'la 404 |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 23 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Koddan önce riskli noktalar projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi: reddedilen emrin saklanması, geniş `noRollbackFor`, aynı anda iki alım ve iki satış, flush sırası, ondalık adet, sayı olarak gelen enum, işlem kaydı yazılamayınca rollback | Üç kural kullanıcının kararı (23 Ara): pasif piyasada bekleyen emir, bloke tutarın kaydı, 0,00 tutarlı alım. Dosyayı kullanıcı onayladı | `e380d19` |
| 23 Ara | P-7.1 (testleri P-7.6 ve P-7.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `GlobalExceptionHandler` (aynı anda değişen kayıt 409), `OrderRejectedException`, `League.statusAt`, `application.yml`'de sayı olarak yazılan enum'un reddi. Yeni testler: `LeagueTest` 3; `GlobalExceptionHandlerTest` 17 → 19, `SimulatorControllerTest` 8 → 9. Unit 142/142, integration 160/160 yeşil. Üç yeni hata testi düzeltmeden önce kırıldı (409 yerine 500, 400 yerine 200) | Koddan önce test listesine `SimulatorControllerTest` satırı eklendi: enum ayarını deneyecek emir adresi P-7.3'te geliyor | `05ee6d2` |
| 23 Ara | P-7.2 (testleri P-7.6 ve P-7.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoPortfolioSummary`, `DtoPortfolio`, `DtoHolding`, `DtoTrade`, portföy servisi ve controller'ı, dört repository'ye sorgular. Yeni testler: `PortfolioServiceImplTest` 8, `PortfolioControllerTest` 9, `OrderAuthorizationTest` 5 (portföy adresleri; emir adresleri P-7.3 ve P-7.4'te), yardımcı `TradingIntegrationTest`; `SecurityConfigTest` 17 → 18. Unit 150/150, integration 175/175 yeşil. Geçici bir kopyada sahiplik denetimi, `@PreAuthorize`, yuvarlanmış satırların toplanması ve işlem sırası bozulunca ilgili testler kırıldı | Üyelik kaydı bulunamazsa listenin 500 dönmemesi prompt'a sonradan eklendi. Emir adresi henüz olmadığı için testlerde pozisyon ve işlemler SQL ile kuruldu | `3a15354` |
| 23 Ara | P-7.3 (testleri P-7.6 ve P-7.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoOrderIU`, `DtoOrder`, `IOrderService` + `OrderServiceImpl` (alım, satım, ret, blokaj), `POST /api/v1/orders`. Yeni testler: `OrderServiceImplTest` 23, `OrderDtoValidationTest` 6, `OrderControllerTest` 24, `OrderConcurrencyTest` 6; `OrderAuthorizationTest` 5 → 10; `TradingIntegrationTest`'e emir gönderme ve `assertInvariants` (INV-01, INV-02 denetimi). Unit 179/179, integration 210/210 yeşil. Geçici bir kopyada 12 bozma denendi, hepsi yakalandı: komisyonun yuvarlanmış tutardan hesabı, ortalamaya katılması, bloke nakit ve bloke adedin sayılmaması, bakiye sınırı, 0,00 tutar, silmeden önce adedin 0 yapılması, ayrılan üye, flush'ın kaldırılması, `@PreAuthorize`, `noRollbackFor`'un kaldırılması ve genişletilmesi | Prompt'a ayrılan üye sorgusu ve kapalı piyasada çakışan iki alımın testi eklendi. Emir listesi P-7.4'te geleceği için REJECTED kaydı testlerde SQL ile okunuyor | `4811b90` |
| 23 Ara | P-7.4 (testleri P-7.6 ve P-7.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoOrderQueryIU`, `GET /api/v1/orders`, `POST /api/v1/orders/{id}/cancel`, `OrderServiceImpl`'e `list`, `cancel` ve `releaseReservation`. Testler: `OrderServiceImplTest` 23 → 30, `OrderControllerTest` 24 → 29, `OrderAuthorizationTest` 10 → 14, `OrderConcurrencyTest` 6 → 7. Unit 186/186, integration 220/220 yeşil. Geçici bir kopyada 10 bozma denendi, hepsi yakalandı: bütün blokajın sıfırlanması (nakit ve adet), durum denetimi, listede ve iptalde sahiplik, işlemin yanlış emirle eşleşmesi, sıralama, iki `@PreAuthorize`, kayıttaki bloke tutarın silinmesi | Prompt'un test listesine aynı emre aynı anda iki iptal eklendi | `105e2b2` |
| 23 Ara | P-7.5 (testleri P-7.6 ve P-7.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `OrderServiceImpl.processPendingOrder`, `IOrderQueueService` + impl, `OrderQueueJob`, `order-queue` ayarı, `POST /api/test/orders/process-pending`. Yeni testler: `OrderQueueTest` 12, `OrderQueueServiceImplTest` 2, `OrderQueueJobTest` 1; `OrderServiceImplTest` 30 → 42, `OrderConcurrencyTest` 7 → 10, `TestSupportControllerTest` ve `LiveProfileTest` birer test. Unit 201/201, integration 237/237 yeşil. Geçici kopyalarda 9 bozma denendi, hepsi yakalandı: açılış fiyatı yerine bloke tutarın ödenmesi, emrin kendi blokajının çözülmemesi, durum ve açık piyasa denetimi, işlenme sırası, bir emrin hatasının kuyruğu durdurması, test profilinde görevin açık kalması, `@Scheduled` ve `@Transactional`'ın kaldırılması | Kullanıcının sorusu üzerine test listesine açılış fiyatının artması, düşmesi ve aynı kalması eklendi (alım ve satış, piyasa olayıyla) | `0a5e9c6` |
| 23 Ara | P-7.6 ve P-7.7'nin son kontrolü | Claude Opus 5.6 (Claude Code, VS Code) | Test listesi yazılan testlerle karşılaştırıldı. `OrderQueueTest` 12 → 15 (pasif piyasada iptal, 105 ve 509,02 örnekleri); INV-01, 02, 06 ve NFR-SEC-05 numaraları ilgili test adlarına yazıldı. Unit 201/201, integration 240/240 yeşil. Uygulama geçici bir veritabanıyla çalıştırılıp uçtan uca denendi | Açılış fiyatı kararı tabloya eklendi (kullanıcı: olduğu gibi kalsın) | `48a6593` |
| 23 Ara | P-7.2 (düzeltme, Faz 7 sırasında) | Claude Opus 5.6 (Claude Code, VS Code) | Portföy listesi ve detayı tek anlık görüntüden okuyor (`REPEATABLE_READ`). Yeni test: `PortfolioControllerTest` 9 → 11, düzeltmeden önce ikisi de kırıldı (10.000 yerine 11.000). Unit 245/245, integration 297/297 yeşil | P-8.4 yazılırken bulundu: okuma sırasında gerçekleşen bir alım toplam değeri kısa süre yanlış gösteriyordu, kayıtlı para etkilenmiyordu | `abecf8e` |
