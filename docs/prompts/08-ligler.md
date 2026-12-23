---
tags: [borsalig, ydg, pdd, prompts, lig]
---

# 08 – Ligler

**Amaç:** Yatırımcının lig kurması, arkadaşlarının davet koduyla katılması, üyelerin toplam varlığa göre sıralanması ve süre dolunca kazananın kendiliğinden belirlenmesi. Herkes aynı bakiyeyle başlar, biten ligde işlem yapılamaz ve sıralama bir daha değişmez.

**Bağlam:** Faz 0–6 bitti. `League`, `LeagueMember`, `Notification` entity'leri ve tabloları hazır (P-4.1, P-4.2), yeni migration gerekmez. `League.statusAt(now)` durumu saatten hesaplıyor (P-7.1). Emir servisi lig kurallarını zaten denetliyor: başlamamış, bitmiş, ayrılınmış lig ve izinsiz piyasa (P-7.3). Portföy listesi `leagueStatus` ve `leftAt` veriyor (P-7.2). `LEAGUE_CREATE` ve `LEAGUE_JOIN` seed'de sadece Yatırımcıda, `LEAGUE_READ` dört rolde de var.

**Gereksinimler:** FR-LGE-01 … FR-LGE-25 · FR-TRD-21 (değişti), FR-TRD-24 · FR-NTF-05 (lig bitişi kısmı) · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-04, 05 · INV-04, 05, 06 (biten lig kısmı), 08 · Mobil B5, B17 (lig kısmı)

**Referans dokümanlar:** `AGENTS.md` · `docs/requirements.md` "Ortak kabul kuralları", LGE, FR-TRD-13…15, 21, 24, INV-04…06 · `docs/PLAN.md` B5, B17 · `06-piyasa-ve-simulator.md` P-6.1 (sayfalama), P-6.6 (test adresleri) · `07-emir-ve-portfoy.md` P-7.2, P-7.3, P-7.5 · `borsalig-mobile: docs/prompts/04-database-design.md` §4 (tablo 9–12), §5 (silme davranışı), §9 (transaction sınırları) · `borsalig-mobile: docs/prompts/06-authentication-authorization.md` §8 (lig içi roller), §10 (adres → yetki kodu) · `borsalig-mobile: docs/prompts/02-functional-requirements.md` LGE ve ekran 9–11

> [!note] Bu dosyayla `requirements.md`'de değişenler
> **Kullanıcının 23 Ara kararları (işlendi):**
> - FR-LGE-09: üye çıkarılınca davet kodu yenilenir, eski kod 404 verir. Yoksa çıkarılan üye aynı kodla hemen geri girerdi.
> - FR-LGE-10, 11, 15, FR-NTF-05: süren ligden ayrılan üye, üye listesinde ve üye sayısında yer almaz, bitiş bildirimi almaz.
> - FR-TRD-21: süresi dolmuş ligin bekleyen emri kuyrukta reddedilmez, lig bitişinde iptal edilir (FR-TRD-24). Eskiden sonuç hangi görevin önce çalıştığına göre `REJECTED` ya da `CANCELLED` oluyordu.
> - INV-05 denetim 3: sıralama ile portföy eşitliği sadece bitmemiş ligde aranır. Biten ligin portföyü canlı fiyatla hesaplanmaya devam eder, sıralaması ise sabittir.
>
> **Dosyanın onayıyla işlenenler (23 Ara):**
> - FR-LGE-01, 03: kodda karışan karakterler (0, O, 1, I, L) yok, küçük harfle yazılan kod da kabul edilir.
> - FR-LGE-02: lig en geç bir yıl içinde başlar ve en fazla bir yıl sürer; pasif piyasa eklenemez (422); `Z` veya ofset içeren zaman 400.
> - FR-LGE-11: cevaba `myRole` ve `leftAt` eklenir. Mobil 06 §7'deki buton koşulları bunları okuyor.
> - FR-LGE-19: başlamamış lig test adresiyle bitirilemez (422).
> - "(öneri)" işareti kalkar: FR-LGE-01, 02, 07, 10, 11, 16, 23, 24.

## Bu dosyadaki kararlar

"Denendi" yazanlar 23 Ara'da projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi.

| Konu | Karar | Neden |
|---|---|---|
| Aynı anda gelen lig işlemleri | Lig satırı kilitlenir. Ligi veya üyeliği değiştiren işlem `FOR UPDATE`, lig portföyüyle emir ve iptal `FOR SHARE` alır. Önce kilit alınır, kayıtlar ondan sonra okunur | Denendi: kilit yokken lig bitişiyle aynı anda verilen emir, bitmiş ligde `PENDING` kalıyor ve blokajı hiç çözülmüyor (INV-06). Kilitle emir bitişi bekliyor ve "Lig bitti" ile 422 alıyor. Emirler birbirini bekletmez, `FOR SHARE` ortaktır |
| İki kez katılma, yenilenen kod | Ayrı kontrol yazılmaz, aynı kilit yeter | İkinci istek kilidi bekler, sonra üyeliği görür ve 409 alır. Denendi: beklerken kod yenilenirse sorgu ligi bulmuyor, istek 404 alır |
| Saat dilimli tarih | `startAt` ve `endAt` alanlarında `@JsonFormat(lenient = OptBoolean.FALSE)` | Denendi: bu olmadan `2026-12-25T07:00:00Z` değerindeki `Z` sessizce atılıyor ve lig 3 saat erken başlıyor. JavaScript'in `toISOString()` metodu tam bu biçimi üretir. Ayarla 400 |
| Tarih üst sınırı | En geç bir yıl içinde başlar, en fazla bir yıl sürer | Denendi: 300000 yılı JSON'dan okunuyor ama veritabanı reddediyor, istek 500 olurdu |
| Toplam değer | Tek yerde hesaplanır: `IPortfolioService.totalValues`. Portföy listesi, sıralama ve lig bitişi bunu çağırır | Sıralamadaki değer portföydekiyle kuruşu kuruşuna aynı olur (INV-05 denetim 3) |
| Hangi değerle bitiyor | Görevin çalıştığı andaki fiyat. `endAt` ile görev arasında (en fazla 5 saniye) sıralama canlı hesaplanır | Fiyat geçmişi dakikada bir yazılıyor, `endAt` anındaki fiyatı aramak daha doğru sonuç vermez. Render uygulamayı uyutursa simülatör de durur, lig uyanınca biter |
| Bitiş görevi | Her lig kendi transaction'ında, ayrı ayar (`league-finish.enabled`), `test` ve `ci`'da kapalı | P-7.5 ile aynı kalıp: birinin hatası diğerlerini geri almaz, ligi ne zaman bitireceğini test belirler |
| Bildirim | Kayıt bu fazda `INotificationService.notify` ile oluşur, okuma adresleri Faz 8'de | FR-LGE-15 bitişle aynı transaction'da ister. Faz 8 aynı servise ekleme yapar |
| Ligi silme | `leagueRepository.delete`, gerisini veritabanı siler | Denendi: üyelikler, lig portföyleri, `REJECTED` emirler ve izinli piyasalar CASCADE ile gidiyor |
| Piyasa kodları | Bütün piyasalar okunur, kodlar Java'da eşleştirilir | Kullanıcının metni sorguya hiç gitmez, kontrol karakteri kuralı gerekmez. Tabloda birkaç satır var |
| Sıralama tek anlık görüntüden | `ranking` `REPEATABLE_READ` ile okur | Denendi: nakit ile pozisyonların okunması arasına bir alım girince 50.000'lik üye 60.000 ile 1. sırada görünüyor. Bu ayarla bütün sorgular aynı anı görür. Lig bitişinde gerekmez, orada lig kilidi emirleri zaten bekletir |
| Sıralama sayfasız | `GET /ranking` düz liste döner | FR-LGE-12 sayfa istemiyor, `GET /portfolios` da böyle |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her prompt'a `requirements.md` LGE bölümü referans olarak verilir. Bir adımın testleri P-8.6 ve P-8.7'deki listeden o adımla birlikte yazılır.

### P-8.1 – Ortak altyapı: lig kilidi, toplam değer, bekleyen emirler, bildirim
```text
Liglerin kullanacağı parçalar. /api/v1 cevapları değişmez.
- LeagueRepository:
  findByIdForUpdate(Long id): @Lock(PESSIMISTIC_WRITE), "select l from League l where l.id = :id"
  findByIdForShare(Long id): @Lock(PESSIMISTIC_READ), aynı sorgu
  findByInviteCodeForUpdate(String inviteCode): @Lock(PESSIMISTIC_WRITE)
- PortfolioRepository: Optional<Long> findLeagueId(Long portfolioId) (kişisel veya olmayan portföyde boş); List<Portfolio> findByLeagueId(Long leagueId); Optional<Portfolio> findByUserIdAndLeagueId(Long userId, Long leagueId).
- OrderRepository: Optional<Long> findLeagueId(Long orderId); List<Order> findByPortfolioIdInAndStatus(Collection<Long> portfolioIds, OrderStatus status).
- OrderServiceImpl: createOrder, cancel ve processPendingOrder'ın İLK işi, portföyün ligi varsa findByIdForShare ile kilitlemektir. Portföy, emir ve üyelik kilitten SONRA okunur: beklerken lig bitmiş, silinmiş ya da kullanıcı ayrılmış olabilir.
- OrderServiceImpl.processPendingOrder: ligin statusAt(şimdi) değeri FINISHED ise hiçbir şey yapmadan döner; emri lig bitişi iptal eder (FR-TRD-21, 24). createOrder'daki "Lig bitti, emir verilemez" kuralı değişmez (FR-TRD-13).
- IOrderService: void cancelPendingOrders(Collection<Long> portfolioIds). Bu portföylerin PENDING emirlerini CANCELLED yapar ve her birinin blokajını mevcut releaseReservation ile çözer. Çağıranın transaction'ına katılır.
- IPortfolioService: Map<Long, BigDecimal> totalValues(Collection<Portfolio> portfolios). Portföy id'si → nakit (bloke dahil) + yuvarlanmış pozisyon değerleri. Pozisyonlar tek sorguda okunur. Mevcut list metodu da bunu kullanır, hesap ikinci kez yazılmaz.
- INotificationService + impl: void notify(User user, NotificationType type, String title, String body). createdAt = şimdi, saniyeye yuvarlanmış. Çağıranın transaction'ına katılır. Okuma metotları Faz 8'de eklenir, şimdi yazma.
```

### P-8.2 – Lig kurma, listeleme, detay, düzenleme, silme
```text
DTO'lar (dto paketi, record):
- DtoLeagueCreateIU(name, startingBalance, startAt, endAt, marketCodes):
  name: record'un kurucusunda strip edilir, sonra @NotNull, @Size(3–50), kontrol karakteri reddi
  startingBalance: @NotNull, 1.000–10.000.000, @Digits(integer = 19, fraction = 2); çok büyük tutar sadece aralık mesajını alır
  startAt, endAt: LocalDateTime, @NotNull, @JsonFormat(lenient = OptBoolean.FALSE)
  marketCodes: @NotEmpty List<String>
- DtoLeagueUpdateIU: aynı alanlar ve kurallar; startingBalance isteğe bağlıdır ve anotasyonsuzdur.
- DtoLeagueQueryIU(scope): "mine" veya "all", gönderilmezse "mine", başka değer 400.
- DtoLeagueSummary(id, name, status, startAt, endAt, startingBalance, memberCount, leftAt).
- DtoLeague(id, name, status, startAt, endAt, startingBalance, inviteCode, ownerId, ownerName, markets, members, memberCount, myRole, leftAt).
  markets: DtoLeagueMarket(code, name) · members: DtoLeagueMember(userId, displayName, role, joinedAt)
status her zaman league.statusAt(şimdi) değeridir, kayıtlı status değil (FR-LGE-25). memberCount ve members sadece leftAt'i boş üyelerdir. leftAt ve myRole isteği yapan kullanıcınındır, üye değilse null. inviteCode sadece ayrılmamış üyeye dolu gelir (FR-LGE-11).

ILeagueService + impl/LeagueServiceImpl. Ligi değiştiren her metot @Transactional'dır ve önce ligi FOR UPDATE ile kilitler.
- create(userId, request): lig PENDING kaydedilir; kuran kişi OWNER olarak üye olur; startingBalance nakitli lig portföyü açılır (FR-LGE-01). Üçü tek transaction'da.
  Davet kodu: SecureRandom ile 8 karakter, alfabe ABCDEFGHJKMNPQRSTUVWXYZ23456789. Kod kayıtlıysa yenisi üretilir.
- list(userId, scope, page): yeniden eskiye (id azalan). mine: kullanıcının üyelik kaydı olan ligler, ayrıldıkları dahil. Üye sayıları ve leftAt sayfadaki bütün ligler için birer sorguda okunur.
- get(userId, leagueId): lig yoksa 404 "Lig bulunamadı". Üyeler joinedAt, sonra id sırasıyla.
- update(userId, leagueId, request) ve delete(userId, leagueId): sırayla lig yoksa 404 → OWNER değilse 403 → statusAt PENDING değilse 422. startingBalance istekte varsa ve kayıtlıdan farklıysa 422 (compareTo: 50000 ile 50000.00 aynıdır).

Zaman kuralları serviste, FieldValidationException ile (400). Saniyenin altı atılır:
  startAt şimdiden sonra değilse → startAt "Başlangıç zamanı gelecekte olmalı"
  startAt şimdi + 1 yıldan sonraysa → startAt "Lig en geç bir yıl içinde başlamalı"
  endAt startAt'tan sonra değilse → endAt "Bitiş zamanı başlangıçtan sonra olmalı"
  endAt startAt + 1 yıldan sonraysa → endAt "Lig en fazla bir yıl sürebilir"
Piyasalar: bütün piyasalar okunup kodla eşleştirilir. Bilinmeyen kod 404 "Seçilen piyasa bulunamadı". Pasif piyasa 422; düzenlemede sadece yeni eklenen piyasalara bakılır, ligde zaten olan piyasa sonradan pasifleştiyse kalabilir. Aynı kod iki kez yazılırsa bir sayılır.

ILeagueController + impl, /api/v1/leagues:
  GET "" (scope, page, size) LEAGUE_READ → DtoPage<DtoLeagueSummary>
  GET "/{id}" LEAGUE_READ → DtoLeague
  POST "" LEAGUE_CREATE → DtoLeague
  PUT "/{id}" LEAGUE_CREATE → DtoLeague
  DELETE "/{id}" LEAGUE_CREATE → Void
```

### P-8.3 – Katılma, üye çıkarma, ayrılma
```text
- DtoLeagueJoinIU(inviteCode): record'un kurucusunda strip edilir (mesajdan kopyalanan kodun sonunda boşluk veya satır sonu olabilir), sonra @NotBlank, kontrol karakteri reddi. Uzunluk denetlenmez: 7 veya 9 karakterlik kod da hiçbir lige ait değildir ve 404 alır (FR-LGE-04).
- join(userId, request): kod büyük harfe çevrilir (Locale.ROOT), findByInviteCodeForUpdate.
  Lig yok → 404 "Bu davet koduyla bir lig bulunamadı"
  Ayrılmamış üyeliği var (OWNER dahil) → 409 "Zaten bu ligin üyesisiniz"
  statusAt PENDING değil → 422 "Lig başladı, artık katılamazsınız". Süren ligden ayrılmış kişi de bunu alır (FR-LGE-23 → FR-LGE-05)
  Yoksa MEMBER üyelik (joinedAt = şimdi, saniyeye yuvarlanmış) ve lig portföyü. Portföy açan kod create ile ortaktır: nakit her zaman league.startingBalance (INV-04). DtoLeague döner.
- removeMember(userId, leagueId, memberUserId): 404 → OWNER değilse 403 → statusAt PENDING değilse 422 → kendisiyse 422 → o kullanıcı üye değilse 404. Üyelik ve lig portföyü silinir, davet kodu yenilenir (FR-LGE-09).
- leave(userId, leagueId): lig yok 404 → üye değil ya da leftAt dolu 404 "Bu ligin üyesi değilsiniz" → OWNER 422 "Ligi kuran ayrılamaz, ligi silebilirsiniz" → statusAt:
  PENDING: üyelik ve portföy silinir, kod yenilenmez (FR-LGE-22).
  ACTIVE: leftAt = şimdi, orderService.cancelPendingOrders ile bekleyen emirleri iptal edilir. Portföy kalır (FR-LGE-23).
  FINISHED: 422 "Biten ligden ayrılamazsınız" (FR-LGE-24).

  POST "/join" LEAGUE_JOIN → DtoLeague
  DELETE "/{id}/members/{userId}" LEAGUE_CREATE → Void
  POST "/{id}/leave" LEAGUE_JOIN → Void
```

### P-8.4 – Sıralama
```text
- DtoLeagueRank(rank, userId, displayName, totalValue, profitLoss, joinedAt).
- ranking(leagueId): lig yoksa 404. Sadece leftAt'i boş üyeler.
  Değer: kayıtlı status FINISHED ise üyenin finalValue'su (FR-LGE-16), değilse portfolioService.totalValues ile güncel fiyattan (FR-LGE-13). statusAt'e BAKILMAZ: endAt geçmiş ama henüz işlenmemiş ligde finalValue boştur.
  Sıra: değer azalan, joinedAt artan, üyelik id'si artan. rank 1'den başlar ve tekrarlanmaz (FR-LGE-12).
  profitLoss = totalValue − league.startingBalance.
  Portföyler tek sorguda okunur, üye başına sorgu atılmaz.
  Okuma tek bir anlık görüntüden yapılır: @Transactional(readOnly = true, isolation = REPEATABLE_READ). Yoksa nakit ile pozisyonların okunması arasına giren bir alım iki kez sayılır (eski nakit + yeni pozisyon) ve o üye bir anlığına yanlış sırada görünür.
- Sıralayan kod private bir metottur, P-8.5'teki bitiş de onu kullanır: kazanan her zaman sıralamanın 1.'sidir.
  GET "/{id}/ranking" LEAGUE_READ → List<DtoLeagueRank>. Başka üyenin portföy id'si cevapta yer almaz (INV-07).
```

### P-8.5 – Lig bitişi: servis, görev, test adresi
```text
- ILeagueService.finish(leagueId), @Transactional, hepsi birlikte (mobil 04 §9):
  1) Ligi FOR UPDATE ile kilitle, yoksa 404.
  2) Kayıtlı status FINISHED ise dön (FR-LGE-17). statusAt PENDING ise 422 "Başlamamış lig bitirilemez" (sadece test adresinden gelebilir).
  3) P-8.4'teki sıralamayı güncel fiyatla hesapla, her üyenin finalValue'suna yaz.
  4) status = FINISHED, winner = 1. sıradaki üye. endAt değişmez.
  5) Ligin bütün portföylerinin bekleyen emirlerini iptal et (FR-TRD-24). Toplam değer bloke nakdi zaten içerdiği için sıralamayı etkilemez.
  6) leftAt'i boş her üyeye LEAGUE_FINISHED bildirimi: başlık "Lig bitti", metin "<lig adı> ligi bitti. Kazanan: <görünen ad>" (FR-NTF-05).
- LeagueRepository: List<Long> findDueIds(LocalDateTime now): kayıtlı status FINISHED değil ve endAt <= now, endAt sonra id sırasıyla.
- ILeagueFinishService + impl: void finishDue(). @Transactional YOK. Her lig için leagueService.finish çağırır, hata loglanır ve sıradakine geçilir; o lig sonraki turda yeniden denenir. Ayrı sınıf olması şart (P-7.5 ile aynı neden).
- scheduled/LeagueFinishJob: @ConditionalOnProperty(name = "league-finish.enabled", havingValue = "true"), @Scheduled(fixedDelayString = "${league-finish.interval-seconds}", timeUnit = TimeUnit.SECONDS), sadece finishDue() çağırır.
- application.yml: league-finish.enabled: true, interval-seconds: 5. application-test.yml ve application-ci.yml: enabled: false.
- ITestSupportController + impl: POST /api/test/leagues/{id}/finish → leagueService.finish(id), RootEntity<Void> (FR-LGE-19).
```

### P-8.6 – Unit testler
```text
Etiketsiz, Mockito, Clock.fixed. Beklenen değerler elle hesaplanmıştır.

unit/service/LeagueServiceImplTest:
- FR-LGE-12 / INV-05 başlangıç 100.000: A 105.000 (katılım 10:00), B 105.000 (09:00), C 98.000 → 1. B (+5.000), 2. A (+5.000), 3. C (−2.000)
- FR-LGE-12 değer ve katılma zamanı aynıysa önce kaydolan öndedir, rank yine 1, 2
- FR-LGE-16 kayıtlı FINISHED ligde finalValue kullanılır, totalValues hiç çağrılmaz; endAt'i geçmiş ama işlenmemiş ligde canlı değer
- FR-LGE-02 startAt = şimdi ret, bir saniye sonrası kabul; tam bir yıl kabul, bir saniye fazlası ret; endAt = startAt ret; süre tam bir yıl kabul, fazlası ret; hatanın alan adı doğru
- FR-LGE-02 bilinmeyen piyasa 404, pasif piyasa 422; düzenlemede zaten ligde olan pasif piyasa kalabilir
- FR-LGE-01 kod 8 karakter ve sadece alfabeden; üretilen kod kayıtlıysa yenisi üretilir
- FR-LGE-05, 08, 09, 21 tam startAt anında katılma, düzenleme, çıkarma ve silme 422; bir saniye önce kabul
- FR-LGE-07 / INV-04 farklı startingBalance 422; 50000 (kayıtlı 50000.00) ve boş kabul
- FR-LGE-08, 09, 21 OWNER olmayan FORBIDDEN · FR-LGE-09 OWNER kendini çıkaramaz, çıkarılınca kod değişir
- FR-LGE-22, 23, 24 ayrılma: PENDING'de silinir ve kod aynı kalır; ACTIVE'de leftAt dolar ve emirler iptal edilir; tam endAt anında 422; OWNER 422; üye olmayan ve zaten ayrılmış 404
- FR-LGE-15 bitişte kazanan 1. sıradaki, her üyenin finalValue'su dolu, ayrılmamış üye başına bir bildirim, ayrılana yok
- FR-LGE-17 bitmiş lig için ikinci çağrı hiçbir şey yazmaz · FR-LGE-19 başlamamış lig 422

unit/service/LeagueFinishServiceImplTest: FR-LGE-15 bir ligin hatası sıradakini durdurmaz.
unit/scheduled/LeagueFinishJobTest: FR-LGE-15 görev servisi çağırır.
unit/service/NotificationServiceImplTest: FR-NTF-05 kayıt okunmamış ve doğru zamanla oluşur.
unit/service/PortfolioServiceImplTest: INV-03 totalValues bloke nakdi içerir, pozisyonsuz portföyde nakde eşittir.
unit/service/OrderServiceImplTest:
- FR-TRD-24 cancelPendingOrders alımın nakdini ve satışın adedini çözer, sadece PENDING emirler değişir
- FR-TRD-21 süresi dolmuş ligin bekleyen emrine kuyruk dokunmaz
- FR-TRD-24 / INV-06 emir, iptal ve kuyrukta önce lig kilitlenir, portföy ve emir ondan sonra okunur; kişisel portföyde kilit yok
unit/dto/LeagueDtoValidationTest: FR-LGE-02 ad boşluklar atılınca 2 karakterse ret, 3 ve 50 kabul, 51 ret; bakiye 999,99 ret, 1.000 ve 10.000.000 kabul, 10.000.000,01 ve 3 ondalık ret; piyasasız ret · FR-LGE-10 scope boşsa mine, bilinmeyen değer ret.
```

### P-8.7 – Integration testler
```text
@Tag("integration"), TradingIntegrationTest'i extend eder. Lig bu testlerde gerçek adreslerle kurulur (TradingIntegrationTest.createLeague); SQL'li addLeague ve joinLeague Faz 6 testleri ve başlamış lig gibi API'nin kurdurmadığı durumlar için kalır; addLeague gerçekteki gibi OWNER'ın lig portföyünü de açar. Saat POST /api/test/clock veya MutableClock ile ilerletilir.

integration/controller/LeagueControllerTest:
- FR-LGE-01 kurma: durum PENDING, kuran OWNER, portföyde startingBalance nakit
- FR-LGE-02 her alan kuralı 400 ve doğru field; "Z" ve "+03:00" içeren zaman 400; 300000 yılı 400 (500 değil); bilinmeyen piyasa 404; aynı kurallar düzenlemede de geçerli
- FR-LGE-03, 04, 05, 06 katılma, küçük harfli ve boşluklu kod, yanlış kod 404, başlamış lig 422, ikinci katılma ve OWNER 409; ret sonrası üye ve portföy sayısı aynı
- FR-LGE-07, 08, 21 düzenleme ve silme; silinince detay 404 ve üyelerin kişisel portföyleri duruyor; içinde REJECTED emir olan lig de silinir
- FR-LGE-09 çıkarılan üyenin eski kodla katılması 404, yeni kodla 200
- FR-LGE-10 mine, all, sayfalama, ayrılan üyenin leftAt'i, ayrılınca memberCount'un azalması; İzleyicide mine boş
- FR-LGE-11 inviteCode üyede dolu, üye olmayanda ve ayrılanda boş; myRole
- FR-LGE-22, 23, 24 ayrılma; ACTIVE'de bekleyen emir CANCELLED ve bloke 0, portföy okunur, yeni emir 422
- FR-LGE-25 başlangıç ve bitiş anlarında durum, bitiş görevi çalışmadan
integration/service/LeagueRankingTest:
- FR-LGE-14 / INV-04 PENDING ligde herkes startingBalance'ta, sıra katılma zamanına göre
- FR-LGE-13 / INV-05 başlangıç 50.000. Ali 100 adet @100 alır: tutar 10.000, komisyon 20, nakit 39.980. Fiyat 100,20 → 39.980 + 10.020 = 50.000, Veli ile eşit, önce katılan Veli önde. Fiyat 101,20 → 50.100, Ali 1. ve K/Z +100
- INV-03 / INV-05 sıralamadaki totalValue portföy cevabındakiyle aynı; ayrılan üye listede yok, rank'lar boşluksuz; olmayan lig 404
- INV-03 / INV-05 sıralama okunurken gerçekleşen alım toplam değeri bozmaz (çakışma late kalıbıyla, holdings tablosu kilitlenerek kesin kurulur)
integration/service/LeagueFinishTest:
- FR-LGE-15, 16 / INV-05 endAt'te finishDue: FINISHED, kazanan, finalValue; sonra fiyat değişince sıralama aynı, portföyün totalValue'su değişir
- FR-LGE-17 ikinci çalıştırma kazananı ve bildirim sayısını değiştirmez
- FR-LGE-18, FR-TRD-13 / INV-06 endAt'ten sonra görev çalışmadan emir 422
- FR-TRD-24 / INV-06 bekleyen alım (5 @101,20, bloke 507,01) ve satış CANCELLED, blokajlar 0, nakit aynı
- FR-LGE-15 / FR-NTF-05 ayrılmamış her üyeye bir bildirim, metinde kazananın adı
- FR-LGE-19 test adresi süren ligi endAt'ten önce bitirir, başlamamış lig 422, bitmiş lig 200
- Bir adım hata verince (geçici CHECK kısıtı) hiçbir şey değişmez, sonraki turda lig biter
integration/service/LeagueConcurrencyTest (late kalıbıyla, çakışma kesin kurulur; kalıp OrderConcurrencyTest'ten TradingIntegrationTest'e taşınır. Bitiş P-8.5'e kadar kilit + toplu iptalle taklit edilir):
- FR-TRD-24 / INV-06 lig biterken verilen emir bekler ve 422 alır, bitmiş ligde PENDING emir kalmaz; aynı anda gelen iptal 422 alır, kuyruk emri gerçekleştirmez
- FR-TRD-02 aynı ligdeki iki üyenin emirleri birbirini bekletmez
- FR-LGE-06 aynı kullanıcının aynı anda iki katılması: biri 200, diğeri 409, tek üyelik ve tek portföy
- FR-LGE-09 kod yenilenirken eski kodla katılma 404; FR-LGE-21 lig silinirken katılma 404 (500 değil)
- FR-LGE-17 aynı anda iki bitirme: üye başına tek bildirim
- FR-LGE-15 / INV-05 emir gerçekleşirken gelen bitiş emri bekler, kaydedilen bitiş değeri o emri içerir
- FR-LGE-23 üye ayrılırken verdiği emir 422 alır; emir verilirken gelen ayrılma o emri de iptal eder
integration/security/LeagueAuthorizationTest: FR-LGE-20 / INV-08 / NFR-SEC-05 kurma, düzenleme, silme, katılma, çıkarma ve ayrılma Admin, Piyasa Yöneticisi ve İzleyicide 403; liste, detay ve sıralama dört rolde 200; tokensız 401.
integration/service/OrderQueueTest: "lig açılıştan önce biterse" testi FR-TRD-21'in yeni metnine göre değişir: kuyruk çalışınca emir PENDING kalır, lig bitirilince CANCELLED olur.
integration/controller/TestSupportControllerTest, integration/config/LiveProfileTest: FR-LGE-19 / NFR-SEC-04 adres testte var, canlı ayarda 404; canlı ayarda LeagueFinishJob vardır ve süresi dolan ligi kendisi bitirir, test profilinde bean yoktur.
integration/config/SecurityConfigTest: NFR-API-06 /v3/api-docs bu fazın adreslerini içerir.
```

## Kabul kriterleri

- **AC-8.1** (FR-LGE-01, INV-04) Yatırımcı lig kurunca 200: `status` `PENDING`, 8 karakterlik `inviteCode`, `myRole` `OWNER`, lig portföyünde `startingBalance` kadar nakit.
- **AC-8.2** (FR-LGE-02) Kural dışı her alan 400 ve kendi `field` adıyla. `Z` veya ofset içeren zaman ile bir yıldan uzak tarih 400, hiçbiri 500 değil. Bilinmeyen piyasa 404, pasif piyasa 422.
- **AC-8.3** (FR-LGE-03, 04, INV-04) Kodla katılan 200 alır, portföyünde `startingBalance` nakit var ve pozisyon yok. Yanlış kod 404.
- **AC-8.4** (FR-LGE-05, 06) Başlamış veya bitmiş lige katılma 422, ikinci kez katılma 409; üye ve portföy sayısı değişmez.
- **AC-8.5** (FR-LGE-07, 08) OWNER başlamamış ligi düzenler. OWNER olmayan 403, başlamış ligde 422, farklı `startingBalance` 422.
- **AC-8.6** (FR-LGE-09) Çıkarılan üyenin üyeliği ve portföyü silinir; eski davet kodu 404, yenisi 200.
- **AC-8.7** (FR-LGE-10, 11) `scope=mine` ve `scope=all` sayfalı. Ayrılan üye `memberCount` ve `members` içinde yok, kendi listesinde `leftAt` dolu. `inviteCode` sadece ayrılmamış üyeye görünür.
- **AC-8.8** (FR-LGE-12, INV-05) A 105.000 (10:00), B 105.000 (09:00), C 98.000 → 1. B, 2. A, 3. C.
- **AC-8.9** (FR-LGE-13, 14, INV-03) Fiyat 100,20 iken eşitlik (50.000), 101,20 olunca Ali 50.100 ile 1. sırada. Değerler portföy cevabıyla aynı.
- **AC-8.10** (FR-LGE-15, 16, 17) Süresi dolan lig `FINISHED` olur, kazanan 1. sıradakidir. Sonra fiyat değişse de sıralama aynı kalır, ikinci çalıştırma hiçbir şeyi değiştirmez.
- **AC-8.11** (FR-NTF-05) Ayrılmamış her üyeye kazananın adını içeren tek `LEAGUE_FINISHED` bildirimi oluşur.
- **AC-8.12** (FR-TRD-21, 24, FR-LGE-18, INV-06) Bitiş zamanından sonra emir 422. Lig bitince bekleyen emirler `CANCELLED`, blokajlar 0. Aynı anda verilen emir de bitmiş ligde `PENDING` kalmaz.
- **AC-8.13** (FR-LGE-21, 22) Silinen lig 404 döner. Başlamamış ligden ayrılanın üyeliği ve portföyü silinir.
- **AC-8.14** (FR-LGE-23, 24) Süren ligden ayrılan sıralamadan çıkar, bekleyen emirleri iptal olur, portföyünü okur ama emri 422 alır. OWNER'ın ve biten ligin üyesinin ayrılması 422.
- **AC-8.15** (FR-LGE-20, INV-08) Admin, Piyasa Yöneticisi ve İzleyici 6 değiştirme adresinde 403 (`1006`), 3 okuma adresinde 200; tokensız istek 401.
- **AC-8.16** (FR-LGE-19, NFR-SEC-04) `POST /api/test/leagues/{id}/finish` `test` profilinde çalışır, canlı ayarda 404. Bitiş görevi sadece canlı ayarda vardır.
- **AC-8.17** (NFR-API-06) `/v3/api-docs` bu fazın 9 işlemini içerir.
- **AC-8.18** Unit ve integration komutları yeşil. Push sonrası canlıda birkaç dakikalık lig kurulur, ikinci kullanıcı katılır, emir verilir, süre dolunca lig kendiliğinden `FINISHED` olur ve sıralama sabitlenir.

## Kapsam dışı

- Bildirim adresleri ve FR-NTF-06 (Faz 8). React sayfaları (Faz 9).
- OWNER'lığın devri, özel davet, herkese açık katılma, çıkarılan üyeye kalıcı yasak, lig süresini uzatma.
- Biten ligin portföy değerini sabitleme: portföy canlı fiyatla hesaplanır, sadece sıralama sabittir (kullanıcının kararı).
- Günlük sıralama geçmişi (`league_snapshots`). En az üye sayısı: tek üyeli lig de başlar ve biter, kazanan OWNER olur.

## Çıktılar

`dto/DtoLeague`, `dto/DtoLeagueSummary`, `dto/DtoLeagueMember`, `dto/DtoLeagueMarket`, `dto/DtoLeagueRank`, `dto/DtoLeagueCreateIU`, `dto/DtoLeagueUpdateIU`, `dto/DtoLeagueJoinIU`, `dto/DtoLeagueQueryIU`, `repository/LeagueRepository`, `repository/LeagueMemberRepository`, `repository/PortfolioRepository`, `repository/OrderRepository`, `service/ILeagueService`, `service/ILeagueFinishService`, `service/INotificationService` + impl, `service/IOrderService`, `service/IPortfolioService` + impl, `controller/ILeagueController`, `controller/ITestSupportController` + impl, `scheduled/LeagueFinishJob`, `application.yml`, `application-test.yml`, `application-ci.yml` · Testler: `unit/service/LeagueServiceImplTest`, `unit/service/LeagueFinishServiceImplTest`, `unit/service/NotificationServiceImplTest`, `unit/service/PortfolioServiceImplTest`, `unit/service/OrderServiceImplTest`, `unit/scheduled/LeagueFinishJobTest`, `unit/dto/LeagueDtoValidationTest`, `integration/controller/LeagueControllerTest`, `integration/controller/TestSupportControllerTest`, `integration/service/LeagueRankingTest`, `integration/service/LeagueFinishTest`, `integration/service/LeagueConcurrencyTest`, `integration/service/OrderQueueTest`, `integration/security/LeagueAuthorizationTest`, `integration/config/LiveProfileTest`, `integration/config/SecurityConfigTest`

**Mobil etkisi 🔗:** 9 yeni işlem, mevcut cevaplar değişmez. Mobilin bilmesi gerekenler: buton koşulları `myRole`, `leftAt` ve `status` alanlarından okunur; zaman ofsetsiz gönderilir, `Z` 400 alır; üye çıkarılınca `inviteCode` değişir, detay yeniden okunmalıdır; `members` ve `memberCount` ayrılanları içermez; sıralama sayfasızdır; biten ligde sıralamadaki değer ile portföydeki `totalValue` farklı olabilir. FR-LGE-01, 02, 03, 09, 10, 11, 15, 19, FR-TRD-21 ve FR-NTF-05 değişti: faz bitince mobil oturuma ayrı bir prompt verilir.

## Doğrulama

> [!warning] Push'tan sonra
> Bitiş görevi canlıda 5 saniyede bir çalışır, yeni ortam değişkeni ve migration gerekmez. Render uygulamayı uyutursa lig, uygulama uyanınca biter.

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 23 Ara: 250 test, 0 hata |
| `./mvnw test "-Dgroups=integration"` | ✅ 23 Ara: 308 test, 0 hata (307'si üç paralel parçada; sonradan eklenen 1 test `LeagueConcurrencyTest` ile ayrıca). LeagueControllerTest 31, LeagueConcurrencyTest 11, LeagueAuthorizationTest 8, LeagueFinishTest 7, LeagueRankingTest 6 |
| `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`, Swagger'dan lig kur, ikinci kullanıcıyla katıl, emir ver, bitişi bekle | ✅ 23 Ara: aynı adımlar Swagger yerine HTTP istekleriyle, paketlenmiş jar canlıdaki gibi profilsiz ve geçici bir PostgreSQL 16 container'ıyla çalıştırılarak denendi. 20 saniyelik ligde 10 ETH alındı, üçüncü üye ayrıldı. Bitiş anında emir 422 ve durum `FINISHED`, görev ligi 2,9 sn sonra bitirdi. Sıralama sabit kaldı (49.944,24), aynı anda portföy değişti (49.929,91 → 49.898,19). Kalan iki üyeye birer bildirim, ayrılana yok. `Z`'li tarih 400, çıkarılan üyenin eski kodu 404, test adresi 404 |
| AC-8.1…8.17 | ✅ 23 Ara: yukarıdaki testlerle karşılandı. Bu fazın her FR numarası bir test adında geçiyor. Geçici kopyalarda denenen 61 bozmanın hepsini testler yakaladı |
| Pipeline ve canlı (AC-8.18, push sonrası) | ✅ 23 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51393992441) baştan sona yeşil, canlıdaki commit `471654b`. Canlıda üç deneme kullanıcısıyla 40 saniyelik lig (AC'deki birkaç dakika yerine): katılma 200, ikinci katılma 409, başlamadan emir 422, süren ligde 10 ETH `FILLED`, ayrılanın emri 422, tokensız sıralama 401, bitişten sonra emir 422. Lig kendiliğinden bitti: sıralama sabit kaldı (49.901,64), portföy değişti (49.845,86 → 49.780,31). Çıkarılan üyenin eski kodu 404, silinen lig 404, `/api/test/leagues/{id}/finish` 404. Bildirimler canlıda görülemedi, okuma adresi Faz 8'de. İlk deneme yarıda kaldı: sunucu saati denemeyi yapan bilgisayardan yaklaşık 1 sn geri olduğu için tam başlangıç saniyesindeki emir 422 aldı, 3 sn payla gerçekleşti |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 23 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Koddan önce riskli noktalar projenin geçici bir kopyasında, gerçek PostgreSQL 16 ile denendi: lig biterken verilen emir (kilitli ve kilitsiz), kod yenilenirken katılma, ligi silme, saat dilimli ve çok uzak tarih | Dört kural kullanıcının kararı (23 Ara): çıkarılan üyede kodun yenilenmesi, biten ligde portföyün canlı kalması, bekleyen emrin hep `CANCELLED` olması, ayrılan üyenin listede ve sayıda yer almaması. Dosyayı kullanıcı onayladı | `2ccc286` |
| 23 Ara | P-8.1 (testleri P-8.6 ve P-8.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | Lig satırı kilidi (`LeagueRepository`), emir, iptal ve kuyrukta "önce kilit, sonra oku", `cancelPendingOrders`, `totalValues`, `INotificationService` + impl. Yeni testler: `LeagueConcurrencyTest` 4, `NotificationServiceImplTest` 1; `OrderServiceImplTest` 42 → 46, `PortfolioServiceImplTest` 8 → 9; `OrderQueueTest`'te biten lig testi yeni kurala göre değişti. Unit 207/207, integration 244/244 yeşil. Geçici kopyalarda 7 bozma denendi, hepsi yakalandı: kilidin kaldırılması (üç yerde), geç alınması, emirleri birbirine bekletmesi, kuyruğun biten ligin emrini reddetmesi, iptalde blokajın kalması | Test listesine kilit sırası, lig biterken gelen iptal ve kuyruk eklendi | `46bb07c` |
| 23 Ara | P-8.2 (testleri P-8.6 ve P-8.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `ILeagueService` + impl, `ILeagueController` + impl (5 işlem), 7 DTO, lig ve üyelik sorguları. Yeni testler: `LeagueServiceImplTest` 11, `LeagueDtoValidationTest` 13, `LeagueControllerTest` 22, `LeagueAuthorizationTest` 8, `SecurityConfigTest`'e lig adresleri 1. Unit 231/231, integration 275/275 yeşil. Geçici kopyalarda 21 bozma denendi, hepsi yakalandı (ör. kilidin ve sahiplik denetiminin kaldırılması, tarih sınırlarının bir saniye kayması, `Z`'nin kabul edilmesi, ayrılan üyenin kodu görmesi, yetki satırlarının silinmesi) | Ad ve bakiye anotasyonları tek hatada tek mesaj dönecek biçimde değişti (`@NotNull`, `integer = 19`). Düzenleme isteğinde tarih kuralının testi eksikti, eklendi. Katılma adresi P-8.3'te geleceği için bu adımda üyeler testte SQL ile eklendi | `468aadd` |
| 23 Ara | P-8.3 (testleri P-8.6 ve P-8.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `join`, `removeMember`, `leave` ve üç adres, `DtoLeagueJoinIU`. Yeni testler: `LeagueServiceImplTest` 11 → 19, `LeagueDtoValidationTest` 13 → 14, `LeagueControllerTest` 22 → 31, `LeagueConcurrencyTest` 4 → 9; `LeagueAuthorizationTest` ve API belgesi testi üç yeni adresi de deniyor. Unit 240/240, integration 289/289 yeşil. Geçici kopyalarda 16 bozma denendi, hepsi yakalandı. Katılma kilitsiz denendiğinde aynı anda gelen iki istekten biri 409 yerine 500 aldı | Prompt "üyelik kaydı varsa 409" diyordu. Süren ligden ayrılan kişi "Zaten bu ligin üyesisiniz" mesajını alırdı, FR-LGE-23'e göre 422 olacak biçimde önce prompt düzeltildi. P-8.2'de SQL ile eklenen üyeler artık gerçek adresle katılıyor. Çakışma listesine lig silinirken katılma ve emir verilirken ayrılma eklendi | `ecc359f` |
| 23 Ara | P-8.4 (testleri P-8.6 ve P-8.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `ranking`, `DtoLeagueRank` ve adresi; sıralayan `rank` metodunu P-8.5 de kullanacak. Yeni testler: `LeagueRankingTest` 6, `LeagueServiceImplTest` 19 → 24; `LeagueAuthorizationTest` ve API belgesi testi sıralama adresini de deniyor. Unit 245/245, integration 295/295 yeşil. Bir sıralama isteği üye sayısından bağımsız dört sorgu atıyor (SQL logundan). Geçici kopyalarda 6 bozma denendi, hepsi yakalandı | Prompt'a tek anlık görüntüden okuma kuralı ve testi eklendi, onsuz sıralama kısa süre yanlış görünebiliyordu | `f39b2d6` |
| 23 Ara | P-8.5 (testleri P-8.6 ve P-8.7'den) | Claude Opus 5.6 (Claude Code, VS Code) | `ILeagueService.finish`, `ILeagueFinishService` + impl, `LeagueFinishJob`, `league-finish` ayarı, `POST /api/test/leagues/{id}/finish`. Yeni testler: `LeagueFinishTest` 7, `LeagueFinishServiceImplTest` 1, `LeagueFinishJobTest` 1; `LeagueServiceImplTest` 24 → 27, `LeagueConcurrencyTest` 9 → 11, `TestSupportControllerTest` ve `LiveProfileTest` birer test. `LeagueConcurrencyTest` ve `OrderQueueTest` artık gerçek bitişi kullanıyor. Unit 250/250, integration 308/308 yeşil. Geçici kopyalarda 11 bozma denendi, hepsi yakalandı | Test listesine emir gerçekleşirken gelen bitiş eklendi: kilitsiz denendiğinde bitiş değeri 49.999 yerine 50.000 kaydedildi. SQL ile kurulan test ligleri artık OWNER'ın portföyünü de açıyor | `c237913` |
| 23 Ara | P-8.6 ve P-8.7'nin son kontrolü | Claude Fable 5.2 ve Claude Opus 5.6 (Claude Code, VS Code) | Gereksinim numaraları test adlarıyla karşılaştırıldı, eksik yok. Uygulama geçici bir veritabanıyla çalıştırılıp bir lig baştan sona denendi. Kod değişmedi | — | `471654b` |
