---
tags: [borsalig, ydg, pdd, prompts, piyasa, simulator]
---

# 06 – Piyasa, varlık ve fiyat simülatörü

**Amaç:** Piyasaları, sektörleri ve varlıkları listelemek ve yönetmek; fiyatları uygulamanın kendi simülatörüyle hareket ettirmek; piyasanın o an açık olup olmadığını saate göre hesaplamak; testlerin fiyatı ve zamanı kendisinin belirlemesini sağlamak.

**Bağlam:** Faz 0–4 bitti. `Market`, `Sector`, `Instrument`, `PriceHistory` entity'leri ve repository'leri var (P-4.2, P-4.3). Seed'de 4 piyasa, 7 sektör, 14 varlık ve her varlığın ilk fiyat kaydı duruyor (P-4.4), bu fazda yeni migration gerekmez. Yetki kodları da seed'de; yetkiyi her endpoint `@PreAuthorize` ile kendisi ister (P-5.4). Hata formatı ve alan bazlı 400 listesi hazır (P-5.1). `application.yml`'de `simulator.enabled: true`, `test` ve `ci`'da `false` yazıyor ama henüz hiçbir sınıf okumuyor, `@EnableScheduling` da yok.

**Gereksinimler:** FR-MKT-01 … FR-MKT-13 (07'nin emir kısmı Faz 6'da) · FR-SIM-01 … FR-SIM-11 · NFR-API-04, 05, 06, 07, 08 · NFR-SEC-04 · NFR-TST-01 (alarm kısmı Faz 8'de), NFR-TST-02 · INV-06 (sadece açık/kapalı hesabı), INV-08

**Referans dokümanlar:** `AGENTS.md` · `docs/requirements.md` "Ortak kabul kuralları", MKT, SIM, NFR-API, NFR-TST · `BorsaLig.md` §13 · `05-kimlik-dogrulama-ve-yetki.md` P-5.1 (hata formatı), P-5.6 (`createUser`'daki 409 kalıbı), P-5.10 (`AuthIntegrationTest`) · `borsalig-mobile: docs/prompts/04-database-design.md` §5 (silme kuralları) · `docs/PLAN.md` K6, B9, B12, B13, B19

> [!note] Bu dosyayla `requirements.md`'de değişenler (kullanıcı 22 Ara'da onayladı)
> - Şu satırlardaki "(öneri)" işaretleri kalktı, değerler aynı kaldı: FR-MKT-01, 03, 05, 06, 09, 11 · FR-SIM-01, 02, 05, 06, 08, 09 · NFR-API-04, 07 · NFR-TST-02.
> - FR-MKT-03'e eklendi: "Pasif piyasanın varlıkları da listelenmez."
> - FR-SIM-02'ye eklendi: "Adımdaki değişim 4 haneye sıfıra doğru yuvarlanır."

## Bu dosyadaki kararlar

| Konu | Karar | Neden |
|---|---|---|
| Simülatörün hareketi | Adımların çoğu ±%0,1 civarında (normal dağılım), hiçbiri ±%2'yi geçmez | −%2 ile +%2 arası eşit olasılık ölçüldü: 310 TL'lik hisse bir günde 95 TL'ye, beş günde 1 TL'nin altına iniyor. Seçilen dağılımda bir gün sonra 308, beş gün sonra 304 TL (binlerce denemenin ortancası) |
| Adımın yuvarlanması | Adımdaki değişim 4 haneye **sıfıra doğru** yuvarlanır. Fiyatın geri kalan her hesabı `HALF_UP` | %2 sınırı böyle hiçbir fiyatta aşılmaz. Örnek: 0,0040 × %2 = 0,00008; `HALF_UP` bunu 0,0001 yapar, fiyat %2,5 oynar |
| Zamanlama | `fixedDelay`: bir adım bitince 5 saniye beklenir. `simulator.enabled` ayarı yoksa görev oluşmaz | `BorsaLig.md` §13'teki taslaktan sapma: orada `fixedRate` ve `matchIfMissing = true` yazıyor. `fixedRate`'te veritabanı yavaşlarsa biriken adımlar art arda çalışır; ayar unutulursa simülatörün testte açılması yerine kapalı kalması daha güvenli |
| Fiyatı kim değiştirir | Sadece `IPriceService` | Simülatör, piyasa olayı ve test adresi aynı yerden geçer. Faz 8'de fiyat alarmı tek yere eklenir |
| Aynı anda yazma | `Instrument` `@DynamicUpdate` olur; adım ve olay satırları kilitleyerek okur | Denendi: `@DynamicUpdate` yokken yöneticinin pasifleştirdiği varlığı, o sırada çalışan fiyat adımı yeniden aktif yaptı. Kilitle, aynı anda gelen adım ve olayın ikisi de uygulandı |
| Pasif piyasa | Hiçbir saatte açık sayılmaz. Varlıkları listede görünmez ama detay adresleri 200 döner | Piyasası görünmeyen ve emir alınmayan varlık listede yanıltır. Detay, portföyünde o varlık olan kullanıcıya gerekir |
| Silme kuralı | Silme denenir, veritabanındaki FK engellerse 422 döner | Emir, pozisyon, alarm, izleme listesi ve lig için ayrı ayrı sorgu yazılmaz, sonradan eklenen tablo unutulmaz |
| Arama | `I, ı, İ, i` aynı harf sayılır, Türkçe harfleri sorgu kendisi küçültür | `YOLLARI` ve `yollari` aynı sonucu verir. Sadece veritabanının `lower`'ına güvenilirse sonuç sunucunun dil ayarına bağlı kalır (denendi: `TÜRK` bir ayarda bulundu, `C` ayarında bulunmadı) |
| Sorgu parametreleri | `@Valid` bir record ile alınır | Controller metodunun parametresine `@Min` yazılırsa arayüz + impl yapısında o controller'ın bütün istekleri 500 döner (denendi) |
| Test saati | `MutableClock` `src/main`'e taşınır, sadece `test` ve `ci`'da oluşur | AI ajanı `ci`'da jar'ı çalıştırır, `src/test` jar'a girmez |
| Ertelenen test adresleri | `leagues/{id}/finish` Faz 7'de, `orders/process-pending` Faz 6'da | Çağıracakları kod o fazlarda yazılıyor. `PLAN.md` Faz 5'teki "ligi bitirme" Faz 7'ye taşındı |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her prompt'a `requirements.md` MKT ve SIM bölümleri referans olarak verilir. Bir adımın testleri P-6.7 ve P-6.8'deki listeden o adımla birlikte yazılır.

### P-6.1 – Ortak altyapı: sayfalama, sorgu parametreleri, alan hatası
```text
Faz 5 ve sonrasının liste adresleri bu parçaları kullanır. Mevcut endpoint'lerin cevabı değişmez.
- dto/DtoPage<T>: record DtoPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) (NFR-API-04, mobil B9). static <E, D> DtoPage<D> from(Page<E> page, Function<E, D> mapper). Spring'in Page nesnesi cevaba doğrudan konmaz: JSON'unda fazladan alanlar vardır, sözleşme Spring sürümüne bağlanmış olur.
- dto/DtoPageIU: record DtoPageIU(Integer page, Integer size): page @Min(0) @Max(1000000), size @Min(1) @Max(100). Compact constructor eksik değeri doldurur: page 0, size 20. Pageable toPageable(Sort sort). page'in üst sınırı şart: page × size Integer.MAX_VALUE'yu aşarsa Spring Data hata fırlatır (denendi: page=21474837, size=100), istek de 500 olurdu.
- Sorgu parametresi kuralı (sonraki modüller de uyar): doğrulanacak sorgu parametreleri bir record'da toplanır, controller onu @Valid @ParameterObject (org.springdoc.core.annotations.ParameterObject) ile alır. Swagger'da alanlar yine ayrı ayrı parametre görünür. @Min, @Max, @NotNull gibi anotasyonlar controller metodunun parametresine YAZILMAZ: metot bir I... arayüzünü uyguladığı için Hibernate Validator HV000151 hatası verir ve o controller'ın BÜTÜN istekleri 500 döner. Anotasyonu arayüze yazmak da çözmez (ikisi de denendi).
- exception/FieldValidationException(String field, String message), RuntimeException: anotasyonla yazılamayan alan kuralları için (kapanış açılıştan önce, yüzde 0). Servis fırlatır.
- handler/GlobalExceptionHandler:
  - FieldValidationException → 400 (1002), exception.message = [{field, message}], tek satır (NFR-API-05).
  - @Valid hatasında error.isBindingFailure() ise o alanın mesajı "Geçersiz değer" olur. Yoksa page=abc isteğinde Spring'in İngilizce metni cevaba girer (NFR-API-08).
- model/User: boolean hasPermission(String code): rolün yetki kodları arasında var mı. Cevabı yetkiye göre değişen listelerde controller bunu sorar, servise sadece boolean verir.
- docs/prompts/README.md "Genel sistem bağlamı"na ve AGENTS.md "Bilinen tuzaklar"a sorgu parametresi kuralını tek satırla ekle.
Yalnızca bu dosyalar değişir veya oluşur.
```

### P-6.2 – Piyasa ve sektör
```text
DTO'lar (dto paketi, record, validasyon mesajları Türkçe):
- DtoMarket(id, code, name, currency, openTime, closeTime, commissionRate, weekendOpen, active, open). open saklanmaz, isOpen ile hesaplanır. id ve active FR-MKT-01'deki alanlara ektir: yönetim ekranı düzenleme ve silme için id'yi, pasif piyasayı ayırt etmek için active'i kullanır.
- DtoMarketIU(code, name, currency, openTime, closeTime, commissionRate, weekendOpen, active): ekleme ve düzenlemede aynı, hepsi zorunlu.
  code [A-Z0-9]{2,10} · name @NotBlank, en fazla 100, kontrol karakteri yok · currency [A-Z]{3} · openTime ve closeTime LocalTime · commissionRate 0 ile 0.05 arası, @Digits(integer = 1, fraction = 4) · weekendOpen ve active Boolean.
  Zorunlu alanlar sarmalayıcı tip ve @NotNull ile yazılır. İlkel boolean yazılırsa eksik alanda hata alan adı olmadan döner ("İstek gövdesi okunamadı").
- DtoSector(id, name) · DtoSectorIU(name): @NotBlank, en fazla 50, kontrol karakteri yok.

IMarketService + impl/MarketServiceImpl:
- boolean isOpen(Market market), bu sırayla (FR-SIM-01): piyasa pasifse kapalı → cumartesi veya pazar ve weekendOpen false ise kapalı → openTime = closeTime ise açık → openTime ≤ şimdi < closeTime ise açık, değilse kapalı. Şimdi LocalDateTime.now(clock); Clock zaten İstanbul saatindedir. Faz 6'da emir de bu metodu kullanır.
- List<DtoMarket> list(boolean includePassive): id sırasıyla.
- DtoMarket create(DtoMarketIU), DtoMarket update(Long id, DtoMarketIU), void delete(Long id), hepsi @Transactional:
  - closeTime openTime'dan önceyse FieldValidationException("closeTime", "Kapanış saati açılış saatinden önce olamaz"). Eşitlik serbesttir (gün boyu açık).
  - code başka bir piyasada varsa CONFLICT ("Bu piyasa kodu kayıtlı").
  - Kayıt yoksa NO_RECORD_EXIST ("Piyasa bulunamadı").
  - delete: sil ve hemen flush et. DataIntegrityViolationException gelirse BUSINESS_RULE ("Varlığı olan veya bir ligde kullanılan piyasa silinemez, pasifleştirebilirsiniz") (FR-MKT-08, mobil 04 §5).
ISectorService + impl/SectorServiceImpl: list() ada göre sıralı; create, update, delete aynı kalıpta (FR-MKT-09). Mesajlar: "Bu sektör kayıtlı" (409), "Sektör bulunamadı" (404), "Varlığı olan sektör silinemez" (422).
409 kalıbı createUser'daki gibidir (P-5.6): önce existsBy..., sonra saveAndFlush; oradan gelen DataIntegrityViolationException da CONFLICT'e çevrilir (aynı anda iki ekleme 500 olmasın). Adlar strip edilerek saklanır.

IMarketController + impl/MarketControllerImpl (@RequestMapping("/api/v1")):
- GET /markets → RootEntity<List<DtoMarket>>, giriş yapmış herkes. Pasif piyasalar sadece user.hasPermission("MARKET_MANAGE") ise listede.
- POST /admin/markets, PUT /admin/markets/{id} → RootEntity<DtoMarket>; DELETE /admin/markets/{id} → RootEntity<Void>. Üçü de @PreAuthorize("hasAuthority('MARKET_MANAGE')").
ISectorController + impl/SectorControllerImpl: GET /sectors → RootEntity<List<DtoSector>>, giriş yapmış herkes; POST /admin/sectors, PUT ve DELETE /admin/sectors/{id}, üçü de MARKET_MANAGE.
Bu iki liste sayfalı değildir: FR-MKT-01 ve 02 sayfa istemez, kayıt sayısı azdır.
```

### P-6.3 – Fiyat değişikliği tek yerde
```text
Fiyatı değiştiren tek sınıf PriceServiceImpl'dir. Tek istisna, yeni varlığın başlangıç fiyatıdır (P-6.4).
1) service/PriceGenerator: somut sınıf, arayüz ve @Component yok. Constructor java.util.Random alır. Bean'i config/AppConfig verir: new PriceGenerator(new Random()). Testler new Random(42) verir (FR-SIM-04).
   BigDecimal next(BigDecimal price):
   - oran = random.nextGaussian() × 0.001, sonra −0.02 ile +0.02 arasına kırpılır (FR-SIM-02). BigDecimal'e BigDecimal.valueOf ile çevrilir, new BigDecimal(double) ile değil.
   - değişim = price × oran, 4 haneye RoundingMode.DOWN (sıfıra doğru).
   - sonuç = price + değişim, en az MIN_PRICE = 0.0001 (FR-SIM-03).
2) model/Instrument'a @DynamicUpdate (org.hibernate.annotations). Şema değişmez. Hibernate normalde UPDATE'e bütün kolonları yazar: fiyat adımı, o sırada yöneticinin değiştirdiği active'i eski hâline döndürür. @DynamicUpdate ile sadece değişen kolon yazılır.
3) repository/InstrumentRepository'ye iki metot:
   @Lock(LockModeType.PESSIMISTIC_WRITE)
   @Query("""
       select i from Instrument i join fetch i.market m
       where i.active = true and (:marketId is null or m.id = :marketId) and (:sectorId is null or i.sector.id = :sectorId)
       order by i.id""")
   List<Instrument> lockActive(Long marketId, Long sectorId);
   List<Instrument> findByActiveTrueOrderById();
   Kilit sayesinde piyasa olayı, çalışan adımın bitmesini bekler ve onun yazdığı fiyatın üstüne uygulanır. order by i.id iki işlemin satırları aynı sırada kilitlemesini sağlar, karşılıklı kilitlenme (deadlock) olmaz. PostgreSQL'de bu kilit "for no key update"tir: sadece varlık satırlarını tutar, onlara emir eklenmesini engellemez.
4) dto: enum MarketEventTarget { MARKET, SECTOR } · DtoMarketEventIU(targetType, targetId, percent): hepsi @NotNull, percent −50 ile 50 arası, @Digits(integer = 2, fraction = 2) · DtoMarketEvent(int affectedInstruments).
5) IPriceService + impl/PriceServiceImpl, her metot @Transactional:
   - void simulateStep(): lockActive(null, null) ile okur, marketService.isOpen(market) olanlara generator.next uygular. Kapalı veya pasif piyasanın fiyatına dokunmaz (FR-SIM-05). Geçmişe yazmaz.
   - void recordHistory(): her aktif varlık için o anki fiyatla bir price_history satırı. Piyasa kapalı olsa da yazılır (FR-SIM-06).
   - DtoMarketEvent applyMarketEvent(DtoMarketEventIU request) (FR-SIM-08): percent 0 ise FieldValidationException("percent", "Yüzde 0 olamaz"). Hedef yoksa NO_RECORD_EXIST ("Piyasa bulunamadı" / "Sektör bulunamadı"). Hedefteki aktif varlıklar lockActive ile okunur; yeni fiyat = fiyat × (1 + percent / 100), 4 hane HALF_UP, en az 0.0001. Her biri geçmişe yazılır. Piyasanın açık olup olmadığına bakılmaz.
   - void setPrice(String symbol, BigDecimal price): sadece test adresi çağırır (P-6.6). Sembol yoksa NO_RECORD_EXIST ("Varlık bulunamadı"). Geçmişe yazar.
   - void recordPrice(Instrument instrument): varlığın o anki fiyatını geçmişe yazar.
   - setCurrentPrice tek bir private metottan çağrılır; Faz 8'de alarm denetimi oraya eklenir. recordedAt = LocalDateTime.now(clock).truncatedTo(SECONDS).
```

### P-6.4 – Varlık: arama, detay, fiyat geçmişi, yönetim
```text
DTO'lar:
- DtoInstrument(id, symbol, name, marketCode, sectorId, sectorName, currentPrice, active). currentPrice JSON'da sayıdır (NFR-API-07).
- DtoInstrumentFilterIU(String market, Long sector, String q, Boolean includeInactive): sorgu parametreleri (P-6.1 kuralı). market piyasa kodu, sector sektör id'sidir. Compact constructor: boş market null olur; q yoksa "" olur, varsa strip edilir; includeInactive yoksa false. market ve q kontrol karakteri içeremez.
- DtoPrice(price, recordedAt) · DtoPriceQueryIU(Integer limit): @Min(1) @Max(1000), verilmezse 100 (FR-MKT-05, mobil B12).
- DtoInstrumentCreateIU(marketId, sectorId, symbol, name, initialPrice), hepsi zorunlu: symbol [A-Za-z0-9]{1,20}; name @NotBlank, en fazla 100, kontrol karakteri yok; initialPrice @DecimalMin("0.0001") @Digits(integer = 10, fraction = 4).
- DtoInstrumentUpdateIU(name, sectorId, active), hepsi zorunlu. Fiyat, sembol ve piyasa alanı YOK; istekte gelirse Jackson yok sayar (FR-MKT-11).

repository/InstrumentRepository'ye arama, sorgu aynen:
   @EntityGraph(attributePaths = {"market", "sector"})
   @Query("""
       select i from Instrument i
       where (:market is null or i.market.code = :market)
         and (:sectorId is null or i.sector.id = :sectorId)
         and (:includeInactive = true or (i.active = true and i.market.active = true))
         and (locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(i.symbol, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0
           or locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(i.name, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0)""")
   Page<Instrument> search(String market, Long sectorId, String q, boolean includeInactive, Pageable pageable);
   like yerine locate: kullanıcının yazdığı % ve _ joker sayılmaz. translate Türkçe harfleri kendisi küçültür, sonuç veritabanının dil ayarına bağlı kalmaz.
repository/PriceHistoryRepository: List<PriceHistory> findByInstrumentIdOrderByRecordedAtDescIdDesc(Long instrumentId, Limit limit). id ikinci sıradadır: test saati durunca birden çok kaydın zamanı aynı olur.

IInstrumentService + impl/InstrumentServiceImpl (okuma @Transactional(readOnly = true), yazma @Transactional; open-in-view kapalı, piyasa ve sektör LAZY):
- DtoPage<DtoInstrument> search(DtoInstrumentFilterIU filter, DtoPageIU page, boolean canSeeInactive): sembole göre sıralı. Pasif varlıklar ve pasif piyasanın varlıkları sadece includeInactive ve canSeeInactive birlikte true ise gelir. Yetkisi olmayanda parametre yok sayılır, 403 dönmez (FR-MKT-03, mobil B19). Olmayan piyasa kodu veya sektör boş liste verir.
- DtoInstrument get(Long id): yoksa NO_RECORD_EXIST ("Varlık bulunamadı"). Pasif varlık da 200 döner, active false.
- List<DtoPrice> prices(Long id, int limit): son limit kayıt, eskiden yeniye (sorgudan gelen liste ters çevrilir). Varlık yoksa 404.
- DtoInstrument create(DtoInstrumentCreateIU) (FR-MKT-10): sembol toUpperCase(Locale.ROOT) ile büyütülür; Locale.ROOT yazılmazsa Türkçe Windows'ta "sise" "SİSE" olur. Kayıtlı sembol CONFLICT ("Bu sembol kayıtlı", 409 kalıbı P-6.2), olmayan piyasa veya sektör NO_RECORD_EXIST. Aynı transaction'da priceService.recordPrice ilk fiyat kaydını yazar.
- DtoInstrument update(Long id, DtoInstrumentUpdateIU): ad, sektör, aktiflik (FR-MKT-11).
- void delete(Long id): sil ve flush et. FK engellerse BUSINESS_RULE ("Emri, pozisyonu, alarmı veya izleme kaydı olan varlık silinemez, pasifleştirebilirsiniz") (FR-MKT-12). Fiyat geçmişini veritabanı varlıkla birlikte siler (ON DELETE CASCADE).

IInstrumentController + impl/InstrumentControllerImpl (@RequestMapping("/api/v1")):
- GET /instruments → RootEntity<DtoPage<DtoInstrument>>, GET /instruments/{id} → RootEntity<DtoInstrument>, GET /instruments/{id}/prices → RootEntity<List<DtoPrice>>: giriş yapmış herkes. canSeeInactive: kullanıcıda INSTRUMENT_UPDATE veya INSTRUMENT_DELETE var mı.
- POST /admin/instruments INSTRUMENT_CREATE · PUT /admin/instruments/{id} INSTRUMENT_UPDATE · DELETE /admin/instruments/{id} INSTRUMENT_DELETE.
```

### P-6.5 – Simülatör ve piyasa olayı
```text
- application.yml: simulator altına interval-seconds: 5 (FR-SIM-02, açıklama yorumuyla). config/AppConfig'e @EnableScheduling.
- dto/DtoSimulator(boolean running, int intervalSeconds) (FR-SIM-10, mobil B13).
- ISimulatorService + impl/SimulatorServiceImpl: DtoSimulator status(), DtoSimulator pause(), DtoSimulator resume(), boolean isRunning(). Durum bellekte tutulur: private volatile boolean running, ilk değeri simulator.enabled. volatile şart: durdurma isteği ile zamanlanmış görev farklı iş parçacıklarında çalışır. Durmuşken pause, çalışırken resume hata vermez (FR-SIM-09). Bu bean her profilde vardır.
- scheduled/PriceSimulatorJob: @Component @ConditionalOnProperty(name = "simulator.enabled", havingValue = "true"). test ve ci'da bean hiç oluşmaz; orada resume çağrılsa da fiyat oynamaz (FR-SIM-07). İş kuralı burada durmaz, job sadece servisi çağırır:
  - step(): @Scheduled(fixedDelayString = "${simulator.interval-seconds}", timeUnit = TimeUnit.SECONDS). simulatorService.isRunning() ise priceService.simulateStep(). fixedRate değil fixedDelay: veritabanı yavaşlarsa biriken adımlar art arda çalışmaz.
  - recordPrices(): @Scheduled(cron = "0 * * * * *", zone = "Europe/Istanbul"). priceService.recordHistory(). Simülatör durdurulmuşken de yazar, grafikte boşluk olmaz.
  - try/catch yazma: @Scheduled metodundan çıkan hata loglanır ve sonraki adım yine çalışır (denendi).
- ISimulatorController + impl/SimulatorControllerImpl (/api/v1/admin), dördü de @PreAuthorize("hasAuthority('MARKET_EVENT_TRIGGER')"):
  GET /simulator, POST /simulator/pause, POST /simulator/resume → RootEntity<DtoSimulator>
  POST /market-events (@Valid DtoMarketEventIU) → RootEntity<DtoMarketEvent>
```

### P-6.6 – Test adresleri ve test saati
```text
1) Test saati (NFR-TST-02): support/MutableClock src/main'e, config/MutableClock'a taşınır: @Component @Primary @Profile({"test","ci"}). Canlıda bean oluşmaz, AppConfig.clock() (gerçek saat) kullanılır.
   - Başta gerçek saati verir. set(LocalDateTime istanbulTime) çağrılınca o anda durur, reset() ile gerçek saate döner.
   - support/AuthIntegrationTest'teki ClockConfig silinir (iki @Primary Clock çakışır) ve import'lar güncellenir. Testlerin davranışı aynı kalır: her testten önce set(LOGIN).
   - 05-kimlik-dogrulama-ve-yetki.md P-5.10'daki MutableClock maddesine "P-6.6 ile config paketine taşındı" notu eklenir.
2) ITestSupportController + impl/TestSupportControllerImpl: @RequestMapping("/api/test") @Profile({"test","ci"}) (NFR-SEC-04). Yetki kodu istemez, giriş yapmış herkes çağırır; tokensız 401'i zincir verir.
   - POST /prices/{symbol}?price= → priceService.setPrice (NFR-TST-01). price DtoTestPriceIU(price) ile alınır, kuralları initialPrice ile aynıdır. Cevap RootEntity<Void>.
   - POST /clock?now= → now @RequestParam(required = false) @DateTimeFormat(iso = DATE_TIME) LocalDateTime. Verilirse clock.set, verilmezse clock.reset. Cevap DtoTestClock(now): saatin yeni değeri.
   - Saat ileri alınırsa 24 saati dolan token'lar 401 olur; test veya ajan yeniden giriş yapar.
Bu controller'a Faz 6'da orders/process-pending (NFR-TST-03), Faz 7'de leagues/{id}/finish (FR-LGE-19) eklenir. Şimdi boş metot yazma.
```

### P-6.7 – Unit testler
```text
Spring context yok, Docker gerekmez. Zaman Clock.fixed, Random sabit. Beklenen değerler gereksinimden ve elle hesaptan gelir. 21 Aralık 2026 pazartesi, 26 Aralık cumartesidir.
unit/service/PriceGeneratorTest:
- FR-SIM-02 seed 42 ile 310.0000'dan başlayan 10.000 adımın her birinde |yeni − eski| ≤ eski × 0,02 ve fiyat gerçekten değişiyor
- FR-SIM-02 nextGaussian'ı hep 100 veya −100 veren Random ile 100.0000 → 102.0000 ve 98.0000; 0.0040 → 0.0040 (HALF_UP olsaydı 0.0041, yani %2,5)
- FR-SIM-03 0.0001'den art arda 100 en kötü adım → yine 0.0001
- FR-SIM-04 aynı seed 100 adımda aynı diziyi, farklı seed farklı diziyi verir
unit/service/MarketServiceImplTest:
- FR-SIM-01 BIST (10:00–18:00) pazartesi 09:59:59 kapalı, 10:00:00 açık, 17:59:59 açık, 18:00:00 kapalı; cumartesi 12:00 kapalı
- FR-SIM-01 00:00–00:00 ve hafta sonu açık (CRYPTO): pazartesi 03:00 ve cumartesi 12:00 açık. Hafta sonu kapalı (FX): cuma 23:59:59 açık, cumartesi 00:00:00 kapalı, pazartesi 00:00:00 açık
- FR-SIM-01 saat aralığında olsa da pasif piyasa kapalı
- FR-SIM-01 kapanışı açılıştan önce olan piyasa FieldValidationException(closeTime) verir, kaydedilmez
- FR-MKT-06 kayıtlı kod ve saveAndFlush'taki unique ihlali CONFLICT; FR-MKT-08 silerken FK ihlali BUSINESS_RULE
unit/service/PriceServiceImplTest (repository'ler ve IMarketService mock, Random sabit):
- FR-SIM-05 açık piyasadaki varlık 100.0000 → 102.0000, kapalı piyasadaki 100.0000 kalır; adım geçmişe yazmaz
- FR-SIM-06 recordHistory her aktif varlık için bir satır, recordedAt saniyeye yuvarlı
- FR-SIM-08 −%5: 100.0000 → 95.0000; +%5: 33.3333 → 35.0000 (34,999965); −%50: 0.0001 → 0.0001. Hedefin piyasası kapalıyken de uygulanır, her varlık için bir geçmiş satırı ve doğru affectedInstruments
- FR-SIM-08 yüzde 0 FieldValidationException(percent), olmayan hedef NO_RECORD_EXIST
unit/service/SimulatorServiceImplTest: FR-SIM-09 başlangıç durumu ayardan gelir, iki kez pause → false, iki kez resume → true; FR-SIM-10 intervalSeconds ayardaki değer.
unit/scheduled/PriceSimulatorJobTest: FR-SIM-09 durmuşken simulateStep çağrılmaz, recordHistory çağrılır; FR-SIM-06 recordPrices'ın cron ifadesi 10:00:00'dan sonraki 5 dakikada 5 kez çalışır (CronExpression ile).
unit/service/InstrumentServiceImplTest: FR-MKT-10 varsayılan locale tr-TR iken "sise" SISE olur (locale @AfterEach'te geri alınır); ilk fiyat kaydı yazılır; kayıtlı sembol CONFLICT; olmayan piyasa ve sektör NO_RECORD_EXIST. FR-MKT-05 kayıtlar eskiden yeniye döner. FR-MKT-03 includeInactive yetkisizse repository'ye false gider.
unit/dto/MarketDtoValidationTest (gerçek Validator): FR-MKT-06 komisyon 0 ve 0.05 geçerli, −0.0001 ve 0.0501 geçersiz; kod "bist", "B" ve 11 karakter geçersiz; adında NUL olan piyasa, sektör ve varlık geçersiz. FR-MKT-10 sembol "THY AO", "İSCTR" ve 21 karakter geçersiz; fiyat 0, −1 ve 0.00001 geçersiz, 0.0001 geçerli. FR-SIM-08 yüzde ±50 geçerli, ±50.01 geçersiz. FR-MKT-05 limit 1 ve 1000 geçerli, 0 ve 1001 geçersiz, verilmezse 100. NFR-API-04 size 0 ve 101, page −1 ve 1000001 geçersiz, verilmezse 0 ve 20.
unit/dto/DtoPageTest: NFR-API-04 45 kaydın 3. sayfası (page 2, size 20) 5 kayıt, totalElements 45, totalPages 3 ile çevrilir, kayıtlar mapper'dan geçer; toPageable sayfa, boyut ve sıralamayı taşır.
unit/config/MutableClockTest: NFR-TST-02 başta gerçek saat, set'ten sonra sabit, reset'ten sonra yine gerçek saat.
Genişleyenler: unit/handler/GlobalExceptionHandlerTest (NFR-API-05 FieldValidationException 400 ve tek satır; NFR-API-08 record'daki yanlış tipte sorgu parametresi "Geçersiz değer") · unit/model/UserTest (NFR-SEC-08 hasPermission rol adına değil yetki koduna bakar).
```

### P-6.8 – Integration testler
```text
Testler API üzerinden (MockMvc), gerçek PostgreSQL ile; LiveProfileTest ve SecurityConfigTest dışındakiler AuthIntegrationTest'i extend eder ve aynı context'i paylaşır.
Hazırlık:
- AuthIntegrationTest: @Import'a TestData eklenir; registerAs(RoleName role) yeni kullanıcı kaydeder, rolünü JdbcTemplate ile değiştirir ve token'ını döner.
- Veriler kalıcıdır. Seed'deki kayıtlar değiştirilmez: her test kendi piyasasını, sektörünü ve varlığını benzersiz kodla ekler, listeyi kendi piyasa koduyla süzer.
- Yetki testlerinde gövde GEÇERLİ gönderilir: gövde denetimi yetki denetiminden önce çalışır, geçersiz gövde 403 yerine 400 verir (denendi).

integration/controller/MarketControllerTest:
- FR-MKT-01 / FR-SIM-01 BIST pazartesi 09:59:59 open false, 10:00:00 true, 18:00:00 false; cumartesi 12:00 BIST false, CRYPTO true. openTime "10:00:00", commissionRate sayı
- FR-MKT-01 pasif piyasa Yatırımcıda yok, Piyasa Yöneticisinde active false ve open false
- FR-MKT-06 ekleme ve düzenleme 200; aynı kod 409; komisyon 0.0501 400 (commissionRate); kapanış açılıştan önce 400 (closeTime); olmayan id 404
- FR-MKT-08 varlığı olmayan piyasa silinir, ikinci silme 404; varlığı olan 422; varlığı olmayan ama ligde kullanılan 422
- FR-MKT-02 / FR-MKT-09 sektör listelenir, eklenir, düzenlenir, silinir; aynı ad 409; varlığı olan sektör 422
integration/controller/InstrumentControllerTest:
- FR-MKT-03 market=BIST ile q=thy, TÜRK, YOLLARI ve yollari yalnız THYAO'yu bulur; q=% boş liste; market ve sector birlikte süzer; sembole göre sıralı; olmayan piyasa kodu 200 ve boş
- NFR-API-04 45 varlıklı piyasada size=20 → totalElements 45, totalPages 3, page=2'de 5 kayıt; parametresiz istekte page 0, size 20
- NFR-API-04 / NFR-API-05 page=-1, page=1000001, page=abc, size=0, size=101, sector=abc ve q'da NUL: 400, tek satır, alan adı doğru, mesaj Türkçe
- FR-MKT-03 pasif varlık includeInactive=true ile Yatırımcıda yok (200), Piyasa Yöneticisinde active false ile var; parametresiz istekte ikisinde de yok; pasif piyasanın varlığı da aynı
- FR-MKT-04 detay 200, pasif varlık 200 ve active false, olmayan 404, /instruments/abc 400
- FR-MKT-05 120 kayıtlı varlıkta parametresiz istek son 100 kaydı eskiden yeniye verir; limit=2 son iki kayıt; limit=0 ve 1001 400; olmayan varlık 404
- FR-MKT-10 küçük harfli sembol büyük saklanır, aynı sembol 409, fiyat 0 400, olmayan piyasa ve sektör 404; geçmişte tek kayıt, başlangıç fiyatı
- FR-MKT-11 ad, sektör ve aktiflik değişir; istekteki currentPrice ve initialPrice etkisiz
- FR-MKT-12 ilişkisiz varlık silinir (sonra 404, geçmiş satırı kalmaz); emri, pozisyonu, alarmı ve izleme kaydı olan dört varlık ayrı ayrı 422 ve yerinde durur
integration/service/PriceServiceTest:
- FR-SIM-05 kapalı ve pasif piyasadaki varlığın fiyatı simulateStep'ten sonra aynı. Açık piyasada değiştiği burada DENENMEZ (unit testte sabit Random ile): gerçek Random çok seyrek de olsa 0 değişim verebilir, test kararsız olur
- FR-SIM-06 saat 10:01, 10:02 … 10:05'e alınıp recordHistory beş kez çağrılır: açık ve kapalı piyasadaki varlıkların her birine 5 kayıt, pasif varlığa 0
- FR-MKT-11 varlık bir transaction'da okunur, REQUIRES_NEW ile pasifleştirilir, sonra dıştaki transaction fiyatını yazar: yeni fiyat da active=false da kalır
- FR-SIM-08 fiyatı 100.0000 olan varlığı kilitleyen transaction 101.0000 yazarken −%5 olayı gelir: olay bekler, sonuç 95.9500. Bekleme Thread.sleep ile değil, pg_stat_activity'de kilit bekleyen oturum görülünce sürdürülür (Awaitility)
integration/controller/SimulatorControllerTest:
- FR-SIM-08 kendi sektörüne −5: 100.0000 → 95.0000, affectedInstruments doğru, geçmişe satır; piyasa kapalıyken de; pasif varlık değişmez; percent 0, 50.01 ve eksik alan 400; olmayan hedef 404
- FR-SIM-09 / FR-SIM-10 pause ve resume ikişer kez 200, running buna göre; intervalSeconds 5. Durum @AfterEach'te geri alınır
- FR-SIM-07 test profilinde PriceSimulatorJob bean'i yok
integration/security/MarketAuthorizationTest (parametreli):
- FR-MKT-13 / FR-SIM-11 / INV-08 13 yönetim adresinin her biri Yatırımcı ve İzleyici token'ıyla 403 (1006)
- FR-MKT-01 … 05 beş okuma adresi İzleyici token'ıyla 200, tokensız 401
integration/controller/TestSupportControllerTest:
- NFR-TST-01 fiyat hemen değişir ve geçmişe yazılır; olmayan sembol 404; price=0 ve price=abc 400
- NFR-TST-02 now=2026-12-21T09:00:00 → BIST open false, 10:00:00 → true; now'sız istek gerçek saate döner; now=dun 400
- NFR-SEC-04 test profilinde adres var (200), tokensız 401
integration/config/LiveProfileTest (kendi context'i, profil YOK; jwt.secret=${random.uuid}${random.uuid} ve simulator.interval-seconds=1 test özelliğiyle; @DirtiesContext, yoksa simülatör diğer testler boyunca çalışır):
- NFR-SEC-04 geçerli token'la POST /api/test/prices/THYAO?price=1 ve /api/test/clock 404
- FR-SIM-07 / FR-SIM-10 PriceSimulatorJob var, running true; MutableClock bean'i yok
- FR-SIM-02 BTC'nin fiyatı 10 saniye içinde kendiliğinden değişir (Awaitility). Kripto piyasası her an açıktır, sonuç testin çalıştığı saate bağlı değildir. @EnableScheduling unutulursa bu test kırılır
integration/config/SecurityConfigTest: NFR-API-06 /v3/api-docs bu fazın 15 adresini de içerir.
Her yeni test sınıfının ilk satırı: // P-6.7 veya P-6.8 – <kısa açıklama>
```

## Kabul kriterleri

- **AC-6.1** (FR-MKT-01, FR-SIM-01) `GET /markets` 200. BIST pazartesi 09:59:59'da `open: false`, 10:00:00'da `true`, 18:00:00'da `false`. Cumartesi 12:00'de BIST `false`, CRYPTO `true`.
- **AC-6.2** (FR-MKT-01) Pasif piyasa Yatırımcının listesinde yok, Piyasa Yöneticisininkinde `active: false` ve `open: false`.
- **AC-6.3** (FR-MKT-02, FR-MKT-09) Sektörler `id` ve `name` ile listelenir; ekleme, düzenleme, silme 200. Aynı ad 409 (`1003`), varlığı olan sektörü silmek 422 (`1004`).
- **AC-6.4** (FR-MKT-03) BIST'te `q=thy`, `TÜRK`, `YOLLARI` ve `yollari` THYAO'yu bulur, `q=%` boş liste döner.
- **AC-6.5** (FR-MKT-03) Pasif varlık `includeInactive=true` ile Yatırımcının listesinde yok (200), Piyasa Yöneticisininkinde `active: false` ile var.
- **AC-6.6** (NFR-API-04) 45 kayıt, `size=20` → `totalPages` 3, `page=2`'de 5 kayıt. `page=-1`, `page=1000001`, `size=0` ve `size=101` 400.
- **AC-6.7** (FR-MKT-04) Varlık detayı 200, pasif varlıkta `active: false`, olmayan varlık 404 (`1001`).
- **AC-6.8** (FR-MKT-05) Fiyat geçmişi son `limit` kaydı eskiden yeniye verir. `limit` verilmezse 100; 0 ve 1001 400.
- **AC-6.9** (FR-MKT-06, FR-SIM-01) Piyasa eklenir ve düzenlenir. Aynı kod 409, komisyon 0,0501 400, kapanışı açılıştan önce olan saatler 400 (`closeTime`).
- **AC-6.10** (FR-MKT-08) Varlığı olmayan piyasa silinir. Varlığı olan veya bir ligde kullanılan piyasa 422 alır ve yerinde kalır.
- **AC-6.11** (FR-MKT-10) Küçük harfli sembol büyük harfle saklanır (`thyao` → THYAO), ikinci kez 409. Başlangıç fiyatı 0 ise 400. Fiyat geçmişindeki ilk kayıt başlangıç fiyatıdır.
- **AC-6.12** (FR-MKT-11) Ad, sektör ve aktiflik değişir, istekteki fiyat alanı etkisizdir.
- **AC-6.13** (FR-MKT-12) Emri, pozisyonu, alarmı veya izleme kaydı olan varlık 422 (`1004`), hiçbiri yoksa 200 ve sonra 404.
- **AC-6.14** (FR-MKT-13, FR-SIM-11, INV-08) 13 yönetim adresinin hepsi Yatırımcı ve İzleyici token'ıyla 403 (`1006`).
- **AC-6.15** (FR-SIM-02, 03, 04) 10.000 adımın hiçbiri %2'yi aşmaz, fiyat 0,0001'in altına inmez, aynı seed aynı diziyi verir.
- **AC-6.16** (FR-SIM-05) Kapalı veya pasif piyasadaki varlığın fiyatı simülatör adımından sonra aynıdır.
- **AC-6.17** (FR-SIM-06) Beş dakikada her aktif varlığa 5 fiyat kaydı eklenir, piyasası kapalı olana da.
- **AC-6.18** (FR-SIM-07, NFR-SEC-04) `test` profilinde simülatör görevi yoktur, `/api/test/**` 200 döner. Profilsiz (canlı) ayarda görev vardır, `/api/test/**` geçerli token'la 404 döner.
- **AC-6.19** (FR-SIM-08) Sektöre −%5 olayı 100,0000'ı 95,0000 yapar ve geçmişe yazılır, piyasa kapalıyken de. Yüzde 0 veya ±50 dışı 400, olmayan hedef 404.
- **AC-6.20** (FR-SIM-09, 10) Durdurma ve başlatma art arda iki kez çağrılınca da 200. `GET /admin/simulator` `running` ve `intervalSeconds` döner.
- **AC-6.21** (NFR-TST-01, 02) Test adresi fiyatı hemen değiştirir ve geçmişe yazar. Saat 21 Ara 09:00'a alınınca BIST kapalı, 10:00'a alınınca açıktır.
- **AC-6.22** (FR-MKT-11, FR-SIM-08) Aynı anda çalışan fiyat adımı, pasifleştirme ve piyasa olayı birbirinin değişikliğini silmez.
- **AC-6.23** (NFR-API-05, 08) `page=abc` 400 döner, mesaj `[{page, "Geçersiz değer"}]`; İngilizce metin yoktur.
- **AC-6.24** (NFR-API-06) `/v3/api-docs` bu fazın 15 adresini içerir; sorgu parametreleri tek tek görünür.
- **AC-6.25** Unit ve integration komutları yeşil. Push sonrası canlıda piyasalar listelenir, açık piyasadaki bir varlığın fiyatı kendiliğinden değişir, `q=TÜRK` THYAO'yu bulur, `/api/test/clock` 404 döner.

## Kapsam dışı

- Emir ve pasif/kapalı piyasada emrin sonucu: FR-MKT-07'nin emir kısmı, FR-TRD, `POST /api/test/orders/process-pending` (Faz 6).
- `POST /api/test/leagues/{id}/finish` (Faz 7). Fiyat değişince alarm denetimi (FR-ALR-02, Faz 8). React sayfaları (Faz 9).
- Eski fiyat geçmişini silmek. Uygulama hiç uyumasa günde 14 × 1.440 = 20.160 satır eklenir.
- Çok düşük fiyatların hareketi: fiyat 4 hane olduğu için 0,02 TL ve altındaki fiyat bu adımlarla pratikte yerinde kalır. Seed'deki en düşük fiyat 43 TL.
- Resmî tatiller, gece yarısını geçen piyasa saatleri, simülatör durumunu veritabanında saklamak, gerçek piyasa verisi (`BorsaLig.md` §21).

## Çıktılar

`dto/*` (18 yeni sınıf), `exception/FieldValidationException`, `handler/GlobalExceptionHandler`, `model/User`, `model/Instrument`, `repository/MarketRepository`, `repository/SectorRepository`, `repository/InstrumentRepository`, `repository/PriceHistoryRepository`, `service/PriceGenerator`, `service/IMarketService`, `service/ISectorService`, `service/IPriceService`, `service/IInstrumentService`, `service/ISimulatorService` + impl, `controller/IMarketController`, `controller/ISectorController`, `controller/IInstrumentController`, `controller/ISimulatorController`, `controller/ITestSupportController` + impl, `scheduled/PriceSimulatorJob`, `config/AppConfig`, `config/MutableClock`, `application.yml` · Testler: `unit/service/PriceGeneratorTest`, `unit/service/MarketServiceImplTest`, `unit/service/PriceServiceImplTest`, `unit/service/InstrumentServiceImplTest`, `unit/service/SimulatorServiceImplTest`, `unit/scheduled/PriceSimulatorJobTest`, `unit/dto/MarketDtoValidationTest`, `unit/dto/DtoPageTest`, `unit/config/MutableClockTest`, `unit/handler/GlobalExceptionHandlerTest`, `unit/model/UserTest`, `integration/controller/MarketControllerTest`, `integration/controller/InstrumentControllerTest`, `integration/controller/SimulatorControllerTest`, `integration/controller/TestSupportControllerTest`, `integration/service/PriceServiceTest`, `integration/security/MarketAuthorizationTest`, `integration/config/LiveProfileTest`, `integration/config/SecurityConfigTest`, yardımcı `support/AuthIntegrationTest`

**Mobil etkisi 🔗:** 18 yeni endpoint (5 okuma, 13 yönetim), mevcut cevaplar değişmez. Mobilin bilmesi gerekenler: `GET /markets` ve `GET /sectors` sayfasız liste, `GET /instruments` sayfalı; varlığın piyasası `marketCode` ile, saatler `"10:00:00"` biçiminde, fiyat ve komisyon sayı olarak gelir; `sector` parametresi sektör id'sidir. Alan adları faz bitince mobil oturuma ayrı bir prompt olarak verilir.

## Doğrulama

> [!warning] Push'tan sonra
> Bu fazın push'uyla simülatör canlıda ilk kez çalışır. Uygulama uyanık kaldığı sürece veritabanına 5 saniyede bir yazar, yani Neon da uyanık kalır ve kotadan yer. Sürekli ping atan servis kurulmaması kuralı (K3) bu yüzden daha da önemlidir. Yeni ortam değişkeni gerekmez.

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 22 Ara: 137 test, 0 hata |
| `./mvnw test "-Dgroups=integration"` | ✅ 22 Ara: 159 test, 0 hata. MarketControllerTest 14, InstrumentControllerTest 26, SimulatorControllerTest 8, TestSupportControllerTest 7, MarketAuthorizationTest 18, PriceServiceTest 4, LiveProfileTest 3, SecurityConfigTest 17, önceki fazlardan 62 |
| `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`, Swagger'da fiyatın değiştiğini izle, piyasa olayı tetikle, simülatörü durdur | ✅ 22 Ara: aynı adımlar Swagger yerine HTTP istekleriyle, yerel veritabanıyla denendi. BTC 12 saniyede 94.837,1086 → 95.013,3079; simülatör durdurulunca 12 saniye aynı kaldı; Bankacılık'a −%5 → 2 varlık, GARAN 130,0000 → 123,5000; yüzde 0 → 400; her dakikanın başında 14 kayıt; Yatırımcı token'ıyla `/admin/simulator` 403; `/api/test/**` 404 |
| AC-6.1…6.24 | ✅ 22 Ara: yukarıdaki testlerle karşılandı. Geçici bir kopyada kilit, `@DynamicUpdate`, sıfıra doğru yuvarlama ve `@EnableScheduling` kaldırılınca ilgili testler kırıldı, yani testler bu kuralları gerçekten koruyor |
| Pipeline ve canlı (AC-6.25, push sonrası) | ✅ 22 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51142145598) baştan sona yeşil, canlıdaki commit `0052d01`. Canlıda piyasalar ve 14 varlık listelendi, BTC 10 saniyede 94.263,8329 → 93.945,4120, geçmişe dakikada bir kayıt yazıldı, `q=TÜRK` ve `q=yollari` THYAO'yu buldu, `/api/test/clock` ve `/api/test/prices/THYAO` geçerli token'la 404, Yatırımcı token'ıyla `/admin/simulator` 403 |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 22 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Koddan önce riskli noktalar projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi: simülatörün dağılımı, eşzamanlı yazma ve kilit, iki farklı dil ayarında arama, sorgu parametreleri, test saati, canlı ayarda test adreslerinin olmaması | Kullanıcı onayladı | `c1eb516` |
| 22 Ara | P-6.1 (testleri P-6.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoPage`, `DtoPageIU`, `FieldValidationException`, `GlobalExceptionHandler` (servis alan hatası, record'daki tip hatası Türkçe), `User.hasPermission`; sorgu parametresi kuralı `README.md` ve `AGENTS.md`'de. `DtoPageTest` 2, `MarketDtoValidationTest` 2 (sadece sayfa kuralları), `GlobalExceptionHandlerTest` 14 → 17, `UserTest` 3 → 4 test. Unit 81/81, integration 78/78 yeşil | Koddan önce test listesine `DtoPageTest` eklendi: `DtoPage`'i kullanan ilk endpoint P-6.4'te. Hata işleyicinin iki yeni testi eski kodda kırıldı, düzeltmeden sonra yeşil | `9091c72` |
| 22 Ara | P-6.2 (testleri P-6.7 ve P-6.8'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoMarket`, `DtoMarketIU`, `DtoSector`, `DtoSectorIU`, piyasa ve sektör servisi ile controller'ı, iki repository'ye sorgular. `AuthIntegrationTest`'e rol seçerek kayıt ve test varlığı. Yeni testler: `MarketServiceImplTest` 19, `MarketControllerTest` 14, `MarketAuthorizationTest` 8; `MarketDtoValidationTest` 2 → 5, `SecurityConfigTest` 16 → 17. Unit 103/103, integration 101/101 yeşil | Yok | `8926e27` |
| 22 Ara | P-6.3 (testleri P-6.7 ve P-6.8'den) | Claude Opus 5.6 (Claude Code, VS Code) | `PriceGenerator`, `IPriceService` ve `PriceServiceImpl`, `MarketEventTarget`, `DtoMarketEventIU`, `DtoMarketEvent`; `Instrument`'a `@DynamicUpdate`, `InstrumentRepository`'ye kilitli okuma, `AppConfig`'e `PriceGenerator` bean'i. Yeni testler: `PriceGeneratorTest` 7, `PriceServiceImplTest` 10, `PriceServiceTest` 4; `MarketDtoValidationTest` 5 → 6. Unit 121/121, integration 105/105 yeşil. Geçici bir kopyada kilit, `@DynamicUpdate` ve sıfıra doğru yuvarlama kaldırılınca ilgili testler kırıldı | Yok | `951d784` |
| 22 Ara | P-6.4 (testleri P-6.7 ve P-6.8'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoInstrument`, `DtoInstrumentFilterIU`, `DtoInstrumentCreateIU`, `DtoInstrumentUpdateIU`, `DtoPrice`, `DtoPriceQueryIU`, varlık servisi ve controller'ı, iki repository'ye sorgular. Piyasa ve sektör ekleyen test yardımcıları `AuthIntegrationTest`'e taşındı. Yeni testler: `InstrumentServiceImplTest` 7, `InstrumentControllerTest` 26; `MarketDtoValidationTest` 6 → 9, `MarketAuthorizationTest` 8 → 14, `SecurityConfigTest`'in belge testi genişledi. Unit 131/131, integration 137/137 yeşil | Yok | `df5d677` |
| 22 Ara | P-6.5 (testleri P-6.7 ve P-6.8'den) | Claude Opus 5.6 (Claude Code, VS Code) | `DtoSimulator`, simülatör servisi ve controller'ı, `PriceSimulatorJob`, `AppConfig`'e `@EnableScheduling`, `application.yml`'e `interval-seconds`. Yeni testler: `SimulatorServiceImplTest` 2, `PriceSimulatorJobTest` 3, `SimulatorControllerTest` 8, `LiveProfileTest` 2 (simülatör kısmı; test adresleri ve test saati kısmı P-6.6'da); `MarketAuthorizationTest` 14 → 18, `SecurityConfigTest`'in belge testi 15 adresi de denetler. Unit 136/136, integration 151/151 yeşil. Geçici bir kopyada `@EnableScheduling` kaldırılınca `LiveProfileTest` kırıldı | Koddan önce test listesinde bir satır taşındı: "test profilinde `PriceSimulatorJob` yok" denetimi `TestSupportControllerTest`'ten `SimulatorControllerTest`'e | `7ea5924` |
| 22 Ara | P-6.6 (testleri P-6.7 ve P-6.8'den) | Claude Opus 5.6 (Claude Code, VS Code) | `MutableClock` `support`'tan `config`'e taşındı ve gerçek saate dönebiliyor, `ITestSupportController` ve impl'i, `DtoTestPriceIU`, `DtoTestClock`; `AuthIntegrationTest`'teki `ClockConfig` silindi. Yeni testler: `MutableClockTest` 1, `TestSupportControllerTest` 7; `LiveProfileTest` 2 → 3 (canlı ayarda test adresleri 404, test saati yok), `MarketDtoValidationTest`'in fiyat testi test fiyatını da denetler. Unit 137/137, integration 159/159 yeşil | Yok | `b62fd52` |
