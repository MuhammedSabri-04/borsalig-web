---
tags: [borsalig, ydg, pdd, prompts]
---

# Prompt dokümanları (PDD) – borsalig-web

Backend'i, web arayüzünü, testleri ve AI test ajanını yapay zekâya yazdırırken kullanılan prompt'lar bu klasörde durur. Yapı hocanın mobil örneğinden alındı (`C:\Projects\MobilGelistirme\flutter_pdd\flutter_pdd\prompts`): aynı başlıklar, aynı `P-x.y` / `AC-x.y` numaraları, koddan prompt'a atıf. Backend için gereken ekler: gereksinim numaraları, referans dokümanlar, API ve yetki ayrıntıları, doğrulama komutları ve kullanım kaydı.

**Kaynak sırası:** `docs/requirements.md` (ne yapılacak) → bu klasördeki prompt (nasıl yaptırılacak) → kod → test. Kod değişecekse önce ilgili prompt güncellenir, sonra kod. Prompt ile kodun gerçek durumu tutarlı kalır.

## Yöntem

1. **Gereksinim:** Modülün `FR-...` ve `INV-...` numaraları `docs/requirements.md`'de hazırdır.
2. **Prompt dosyasını yaz:** Kod yazılmadan önce. Kullanıcı inceler ve onaylar. Doküman commit'i kod commit'inden önce gider, Git geçmişi bunun kanıtıdır.
3. **Üret:** `P-x.y` prompt'ları sırayla yapay zekâya verilir. Her prompt tek bir sorumluluğa odaklanır (entity, repository, DTO, servis, controller, test).
4. **Doğrula:** "Doğrulama" bölümündeki komutlar çalıştırılır, kabul kriterleri tek tek kontrol edilir.
5. **Kaydet:** "Kullanım kaydı"na satır eklenir: hangi prompt, ne zaman, hangi model, ne çıktı, elle ne düzeltildi, hangi commit.
6. **İzlenebilirlik:** Aşağıdaki tablo, Java sınıflarının başındaki `// P-x.y` yorumu ve test adlarındaki `FR-...` numarası birlikte "gereksinim → prompt → kod → test" zincirini kurar.

## Dosya adı ve numaralar

- Dosya: `NN-modul-adi.md`. `NN` yapım sırasıdır (aşağıdaki tablo).
- Prompt: `P-7.2` (07 numaralı dosyanın 2. prompt'u). Kabul kriteri: `AC-7.2`.
- Commit'lenmiş bir dosyanın adı ve içindeki `P` / `AC` numaraları **değişmez**. Mobil repo bunlara atıf yapar. Sonradan eklenen prompt sona eklenir (`P-7.5`), mantıken arada olsa bile. Kalkan prompt silinmez, başına "İptal:" yazılır.
- Numaralarda düz tire (`-`) kullanılır. Hocanın örneğindeki bölünmez tire (`‑`) `grep` ile aranamaz.

## Şablon

| Başlık | İçerik | Hocanın örneğinde |
|---|---|---|
| **Amaç** | Kümenin tek cümlelik hedefi | var |
| **Bağlam** | Önceki prompt kümelerinden ve mevcut koddan gelen bağımlılıklar | var |
| **Gereksinimler** | Bu kümenin karşıladığı `FR-...` ve `INV-...` numaraları | eklendi |
| **Referans dokümanlar** | Prompt'la birlikte yapay zekâya verilen dosyalar ve bölümler | eklendi |
| **Promptlar** | `P-x.y`, kopyala-yapıştır hazır `text` blokları | var |
| **Kabul kriterleri** | `AC-x.y`, ölçülebilir maddeler, her biri ilgili `FR` / `INV` ile | var, FR bağlantısı eklendi |
| **Kapsam dışı** | Bilerek yapılmayanlar | var |
| **Çıktılar** | Üretilen veya değişen dosyalar ve test sınıfları | var |
| **Doğrulama** | Çalıştırılan komutlar ve sonucu | örnekte ayrı dosyada (11) |
| **Kullanım kaydı** | Prompt'ların ne zaman, hangi modelle kullanıldığı ve sonucu | eklendi |

Boş şablon:

````markdown
# NN – Modül adı

**Amaç:** <tek cümle>

**Bağlam:** <önceki kümeler: P-4.x entity'leri, P-5.x güvenlik …>

**Gereksinimler:** FR-XXX-01 … FR-XXX-08 · INV-01, INV-02

**Referans dokümanlar:** `AGENTS.md`, `docs/requirements.md` (<bölüm>), `BorsaLig.md` §<n>, <mobil 04/06 gerekiyorsa>

## Promptlar

### P-N.1 – <tek sorumluluk>
```text
<yapay zekâya aynen verilecek metin>
```

## Kabul kriterleri
- **AC-N.1** (FR-XXX-01) <ölçülebilir sonuç: HTTP kodu, veritabanındaki durum, hesaplanan değer>

## Kapsam dışı
- <…>

## Çıktılar
<dosyalar ve test sınıfları>

## Doğrulama
| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | |

## Kullanım kaydı
| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
````

## Prompt yazma kuralları

Backend prompt'u örnekteki ekran prompt'larından daha fazla bilgi taşır. Bir `P-x.y` şunları açıkça söyler (ilgisiz olanlar atlanır):

- **Nereye:** paket ve sınıf adı; controller ve service için `I` ön ekli arayüz + `impl/` sınıfı.
- **Sözleşme:** endpoint, HTTP metodu, istek ve cevap DTO'larının alanları, yetki kodu (`@PreAuthorize("hasAuthority('ORDER_CREATE')")`), sahiplik kontrolü.
- **İş kuralları:** gereksinim numarasıyla. Kural kırılınca hangi `MessageType` ve HTTP kodu döner.
- **Teknik şartlar:** transaction sınırı, `@Version`, `Clock`, `BigDecimal` yuvarlama, profil (`@Profile`).
- **Test:** hangi `FR` / `INV`, hangi tür (unit / integration / e2e), elle hesaplanmış beklenen değerler.
- **Sınır:** "Yalnızca şu dosyaları üret veya değiştir." Mevcut davranışı bozmaz.
- **Mobil etkisi 🔗:** `/api/v1` cevabına alan ekleniyorsa yazılır. Mevcut alan değişmez.

Kabul kriterleri ölçülebilir olur. "Doğru çalışır" yazılmaz, "422 döner ve nakit değişmez" yazılır. Teknik kriterler (komut yeşil, Swagger'da görünür) `FR` numarası olmadan da yazılabilir.

Bir görevin ana prompt'u tam metin olarak yazılır. Sonradan verilen küçük düzeltme istekleri kullanım kaydında tek satırla geçer (mobil M15 ile aynı).

## Genel sistem bağlamı

Her prompt'un başına eklenir. Kısa bir özettir, çelişirse `AGENTS.md` geçerlidir.

```text
Sen deneyimli bir Java / Spring Boot geliştiricisisin. Proje: "BorsaLig" (sanal bakiyeyle hisse alım-satımı ve yatırım ligleri), repo: borsalig-web.
- Java 21, Spring Boot 4.2, Spring Security 7.2, PostgreSQL 16, Maven wrapper. Boot 4.2'de değişen API'ler için AGENTS.md "Bilinen tuzaklar" bölümüne uy; emin olmadığın import'u tahmin etme.
- Paketler com.muhammedsabri altında: config, jwt, controller, service, repository, model, dto, exception, handler, scheduled.
- Her controller ve service için I ön ekli arayüz ve impl/ altında implementasyon. Spring anotasyonları impl sınıfında. Bağımlılıklar arayüz tipinden, constructor ile alınır.
- Controller cevabı RootEntity<T> ile sarar ve RestBaseController'ı extend eder. İş kuralı hatası: throw new BaseException(new ErrorMessage(MessageType.X, detay)). detay kullanıcıya olduğu gibi gösterilir, tam cümle yazılır ("Bu e-posta kayıtlı").
- Veritabanına giden her metin alanı istek DTO'sunda kontrol karakterini reddeder (P-5.5'teki @Pattern). PostgreSQL NUL karakterini kabul etmez, kural unutulursa istek 500 döner. Çok satırlı metinlerde satır sonuna izin verilir.
- Doğrulanacak sorgu parametreleri @Valid @ParameterObject bir record ile alınır (P-6.1, örnek: DtoPageIU). Controller metodunun parametresine @Min, @NotNull gibi anotasyon yazılmaz: arayüz + impl yapısında o controller'ın bütün istekleri 500 döner.
- Para ve fiyat BigDecimal, zaman LocalDateTime.now(clock).
- /api/v1 altındaki mevcut endpoint'ler ve JSON alanları değiştirilmez veya silinmez (Flutter istemcisi kullanıyor), sadece yeni alan veya endpoint eklenir.
- Testler: unit etiketsiz ve Mockito ile; integration @Tag("integration") + Testcontainers PostgreSQL; e2e @Tag("e2e"). Test adı veya @DisplayName gereksinim numarasını içerir. Beklenen değerler gereksinimden ve elle hesaptan gelir, kodun bugünkü çıktısından kopyalanmaz.
- Şifre, JWT secret ve API anahtarı koda veya yml'e yazılmaz, ortam değişkeninden okunur.
- Kod İngilizce; hata mesajları, arayüz metinleri ve dokümanlar Türkçe.
- Yalnızca istenen dosyaları üret, mevcut davranışı bozma. Ürettiğin her sınıfın ilk satırına hangi prompt'tan geldiğini yaz: // P-x.y – kısa açıklama
```

## Koda ve teste atıf

- **Java sınıfı:** ilk satır `// P-7.3 – Emir servisi`. Sınıf birden çok prompt'tan geliyorsa hepsi yazılır (`// P-7.3 – Emir servisi, P-7.6 – iptal`). Gerekirse metodun üstüne de yazılır.
- **React bileşeni:** aynı şekilde ilk satırda `// P-11.x`.
- **Test:** adında `FR-...` numarası olur (`AGENTS.md` kuralı). `AC` numarası test adına yazılmaz, çünkü AI ajanının eksik test analizi ve mobilin izlenebilirlik tablosu `FR` numarasına bakar. `AC` ile `FR` arasındaki bağ prompt dosyasında durur.

## Kalite kapısı

Bir prompt kümesi şu koşullarda bitmiş sayılır:

1. `./mvnw test "-DexcludedGroups=integration,e2e"` yeşil
2. `./mvnw test "-Dgroups=integration"` yeşil (Docker açık)
3. Push sonrası pipeline baştan sona yeşil
4. Bütün `AC` maddeleri kontrol edildi, "Doğrulama" tablosu dolu
5. Kullanım kaydı ve aşağıdaki izlenebilirlik tablosu güncel

## Bu klasöre girmeyenler

- AI test ajanının çalışırken LLM'e gönderdiği prompt'lar (senaryo üretme, log yorumlama) ajanın kendi kodunda durur ve `docs/ai-agent.md`'de anlatılır. Bu klasör geliştirme prompt'larını tutar. Ajanı yazdıran prompt'lar `13-ai-test-ajani.md`'dedir.

## Mobil ile bağlantı 🔗

- Mobil `10-traceability.md` ve mobil prompt dosyaları bu klasöre `borsalig-web: docs/prompts/07-emir-ve-portfoy.md (P-7.3)` biçiminde atıf yapar. Dosya adları ve numaralar bu yüzden sabittir.
- `04-veri-modeli.md` ve `05-kimlik-dogrulama-ve-yetki.md` mobil `04-database-design.md` ile `06-authentication-authorization.md`'yi referans doküman olarak verir (mobil B16, M17).

## Prompt kümeleri ve izlenebilirlik

| # | Prompt kümesi | Faz | Gereksinimler | Üretilen dosyalar | Testler | Durum |
|---|---|---|---|---|---|---|
| [01](01-iskelet.md) | İskelet düzeltmeleri | 0 | NFR-API-01, 02 · NFR-TST-05 · NFR-SEC-02 | `starter`, `config/AppConfig`, `controller/RootEntity`, `handler/*`, profiller | `AppConfigTest`, `RootEntityTest`, `GlobalExceptionHandlerTest`, `BorsaligWebApplicationTests` | ✅ geriye dönük (21 Ara) |
| [02](02-pipeline-ve-deploy.md) | Pipeline ve deploy | 1 | NFR-CI-01…05, 11 · NFR-SEC-03 | `Dockerfile`, `pipeline.yml`, `config/SecurityConfig`, `pom.xml` (JaCoCo) | `SecurityConfigTest` | ✅ geriye dönük (21 Ara) · P-2.7 ✅ 1 Oca · P-2.8 ✅ 2 Oca, push bekliyor |
| [03](03-gereksinimler.md) | Gereksinimler | 2 | — (gereksinimleri üretir) | `docs/requirements.md`, `docs/PLAN.md`, `BorsaLig.md` §9, §11, §12 | — (7 doküman kontrolü) | ✅ 21 Ara |
| [04](04-veri-modeli.md) | Veri modeli | 3 | FR-AUTH-03 · FR-ROLE-01, 02 · FR-MKT-06, 10 · FR-PRT-01, 07 · FR-LGE-01, 06, 21 · FR-TRD-01, 19, 25 · FR-WCH-01, 05 · NFR-TST-05, 06 · INV-01, 02 | `db/migration/V1__schema.sql`, `V2__seed.sql`, `model/*`, `repository/*`, `config/CiTestUserInitializer` | `SeedDataTest`, `ConstraintTest`, `OptimisticLockTest`, `CiTestUserInitializerTest` | ✅ 21 Ara |
| [05](05-kimlik-dogrulama-ve-yetki.md) | Kimlik doğrulama ve yetki | 4 | FR-AUTH-01…15 · FR-PRT-01 · FR-ROLE-04, FR-USR-04 (mekanizma) · NFR-SEC-01, 02, 03, 06, 07, 08 · NFR-API-01, 02, 05, 06, 08 · INV-08 | `jwt/*`, `config/SecurityConfig`, `config/OpenApiConfig`, `handler/*`, `dto/*`, `service/*`, `controller/*` | `JwtServiceTest`, `JwtAuthenticationFilterTest`, `UserTest`, `PasswordValidatorTest`, `ControlCharacterTest`, `AuthServiceImplTest`, `UserServiceImplTest`, `GlobalExceptionHandlerTest`, `SecurityErrorHandlerTest`, `UserRepositoryTest`, `UserServiceTest`, `AuthControllerTest`, `UserControllerTest`, `AuthorizationTest`, `SecurityConfigTest` | ✅ 22 Ara |
| [06](06-piyasa-ve-simulator.md) | Piyasa, varlık ve fiyat simülatörü | 5 | FR-MKT-01…13 (07'nin emir kısmı Faz 6) · FR-SIM-01…11 · NFR-API-04, 05, 06, 07, 08 · NFR-SEC-04 · NFR-TST-01, 02 · INV-08 | `dto/*`, `service/*`, `controller/*`, `repository/*`, `scheduled/PriceSimulatorJob`, `config/AppConfig`, `config/MutableClock`, `model/Instrument`, `handler/GlobalExceptionHandler` | `PriceGeneratorTest`, `MarketServiceImplTest`, `PriceServiceImplTest`, `InstrumentServiceImplTest`, `SimulatorServiceImplTest`, `PriceSimulatorJobTest`, `MarketDtoValidationTest`, `DtoPageTest`, `MutableClockTest`, `MarketControllerTest`, `InstrumentControllerTest`, `SimulatorControllerTest`, `TestSupportControllerTest`, `PriceServiceTest`, `MarketAuthorizationTest`, `LiveProfileTest`, `SecurityConfigTest` | ✅ 22 Ara |
| [07](07-emir-ve-portfoy.md) | Emir ve portföy | 6 | FR-TRD-01…29 (24 Faz 7'de) · FR-PRT-02…08 · FR-MKT-07 (emir kısmı) · FR-LGE-18, 23, 25 (emir ve portföydeki kısmı) · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-04, 05 · NFR-TST-03 · INV-01, 02, 03, 06, 07, 08 | `dto/DtoPortfolio*`, `dto/DtoHolding`, `dto/DtoTrade`, `dto/DtoOrder*`, `service/PortfolioServiceImpl`, `service/OrderServiceImpl`, `service/OrderQueueServiceImpl`, `controller/PortfolioControllerImpl`, `controller/OrderControllerImpl`, `controller/TestSupportControllerImpl`, `scheduled/OrderQueueJob`, `exception/OrderRejectedException`, `handler/GlobalExceptionHandler`, `model/League`, `repository/*` | `OrderServiceImplTest`, `PortfolioServiceImplTest`, `OrderQueueServiceImplTest`, `OrderQueueJobTest`, `LeagueTest`, `OrderDtoValidationTest`, `GlobalExceptionHandlerTest`, `OrderControllerTest`, `PortfolioControllerTest`, `OrderQueueTest`, `OrderConcurrencyTest`, `OrderAuthorizationTest`, `TestSupportControllerTest`, `SimulatorControllerTest`, `LiveProfileTest`, `SecurityConfigTest` | ✅ 23 Ara |
| [08](08-ligler.md) | Ligler | 7 | FR-LGE-01…25 · FR-TRD-13, 21, 24 · FR-NTF-05 (lig kısmı) · NFR-API-02, 04, 05, 06, 08 · NFR-SEC-03, 04, 05 · INV-01, 03, 04, 05, 06, 07, 08 | `dto/DtoLeague*`, `service/LeagueServiceImpl`, `service/LeagueFinishServiceImpl`, `service/NotificationServiceImpl`, `service/OrderServiceImpl`, `service/PortfolioServiceImpl`, `controller/LeagueControllerImpl`, `controller/TestSupportControllerImpl`, `scheduled/LeagueFinishJob`, `repository/*` | `LeagueServiceImplTest`, `LeagueFinishServiceImplTest`, `NotificationServiceImplTest`, `PortfolioServiceImplTest`, `OrderServiceImplTest`, `LeagueFinishJobTest`, `LeagueDtoValidationTest`, `LeagueControllerTest`, `LeagueRankingTest`, `LeagueFinishTest`, `LeagueConcurrencyTest`, `LeagueAuthorizationTest`, `OrderQueueTest`, `TestSupportControllerTest`, `LiveProfileTest`, `SecurityConfigTest` | ✅ 23 Ara |
| [09](09-izleme-alarm-bildirim.md) | İzleme listesi, alarm, bildirim | 8 | FR-WCH-01…08 · FR-ALR-01…09 · FR-NTF-01…08 · NFR-TST-01 (alarm kısmı) · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-05 · INV-07, 08 | `dto/DtoWatchlist*`, `dto/DtoAlert*`, `dto/DtoNotification`, `dto/DtoUnreadCount`, `service/WatchlistServiceImpl`, `service/PriceAlertServiceImpl`, `service/NotificationServiceImpl`, `service/PriceText`, `service/PriceServiceImpl`, `service/OrderServiceImpl`, `controller/WatchlistControllerImpl`, `controller/PriceAlertControllerImpl`, `controller/NotificationControllerImpl`, `repository/*`, `ai-agent`: `EndpointTable`, `OwnershipScenario` (P-9.7) | `WatchlistServiceImplTest`, `PriceAlertServiceImplTest`, `NotificationServiceImplTest`, `PriceServiceImplTest`, `OrderServiceImplTest`, `PriceTextTest`, `WatchlistAlertDtoValidationTest`, `WatchlistControllerTest`, `PriceAlertControllerTest`, `NotificationControllerTest`, `PriceAlertTest`, `OrderQueueTest`, `WatchlistAlertAuthorizationTest`, `SecurityConfigTest` | ✅ 24 Ara · P-9.7 (B21) ✅ 31 Ara, push bekliyor |
| [10](10-duyuru-yonetim-rapor.md) | Duyuru, yönetim ve raporlar | 8 | FR-ANN-01…05 · FR-USR-01…08 · FR-ROLE-01…06 · FR-RPT-01…04 · FR-AUTH-07, 11 · FR-PRT-01 · NFR-API-02, 04, 05, 06, 07, 08 · NFR-SEC-01, 05, 08 · INV-08 | `dto/DtoAnnouncement*`, `dto/DtoAdminUser`, `dto/DtoUser*IU`, `dto/DtoRole*`, `dto/DtoPermission`, `dto/DtoReport`, `dto/DtoInstrumentTradeCount`, `dto/DtoMarketVolume`, `dto/DtoTradeSummary`, `service/AnnouncementServiceImpl`, `service/UserAdminServiceImpl`, `service/RoleServiceImpl`, `service/ReportServiceImpl`, `controller/AnnouncementControllerImpl`, `controller/UserAdminControllerImpl`, `controller/RoleControllerImpl`, `controller/ReportControllerImpl`, `model/User`, `repository/*` | `AnnouncementServiceImplTest`, `UserAdminServiceImplTest`, `RoleServiceImplTest`, `ReportServiceImplTest`, `AdminDtoValidationTest`, `AnnouncementControllerTest`, `UserAdminControllerTest`, `RoleControllerTest`, `ReportControllerTest`, `AuthorizationTest`, `AdminAuthorizationTest`, `SecurityConfigTest` | ✅ 24 Ara |
| [11](11-react-arayuzu.md) | React arayüzü | 9 | FR-AUTH-01, 02, 04…08, 11…15 · FR-MKT-01…13 · FR-SIM-01, 08, 09, 10 · FR-TRD-01, 02, 05, 07, 08, 10, 11, 17, 18, 22, 23, 25, 26, 29 · FR-PRT-02…05, 07 · FR-LGE-01…14, 16, 18, 21…25 · FR-ANN-01…04 · FR-USR-01…07 · FR-ROLE-01…05 · FR-RPT-01, 02 · FR-WCH-01…06 · FR-ALR-01, 03, 04, 06, 07 · FR-NTF-01…04, 07, 08 · NFR-API-04, 05, 07, 08 · NFR-SEC-03, 05, 06 · NFR-WEB-01 | `frontend/**`, `config/SpaConfig`, `dto/DtoOrderQueryIU`, `repository/OrderRepository`, `service/OrderServiceImpl`, `controller/OrderControllerImpl`, `pom.xml`, `pipeline.yml` | `SpaConfigTest`, `SecurityConfigTest`, `OrderServiceImplTest`, `OrderControllerTest`; sayfalar 12'nin E2E testleriyle | ✅ 26 Ara · P-11.13 (B21) ✅ 31 Ara, push bekliyor |
| [12](12-selenium-e2e.md) | Selenium E2E testleri | 9 | FR-AUTH-01, 03, 04, 05, 06, 07, 10, 12…15 · FR-LGE-01, 03…07, 09, 11…13, 15, 16, 21, 22, 25 · FR-TRD-01, 02, 05, 06, 10, 17, 20, 22, 25 · FR-PRT-01, 03, 04, 05 · FR-MKT-03, 04, 10 · FR-WCH-01, 05, 06 · FR-ALR-01, 02, 03 · FR-NTF-03…06 · FR-MKT-13 · FR-RPT-04 · FR-USR-03, 05, 08 · FR-ROLE-03, 04, 06 · FR-ANN-01, 02 · INV-08 · NFR-TST-01, 02, 04, 07, 08 · NFR-CI-02, 03, 04 | `support/E2ETest`, `e2e/*`, `pipeline.yml` | `AuthE2ETest`, `LeagueE2ETest`, `TradingE2ETest`, `MarketE2ETest`, `AdminE2ETest` | ✅ 26 Ara |
| [13](13-ai-test-ajani.md) | AI test ajanı | 10 | INV-01…08 · NFR-API-09 · NFR-SEC-02, 04, 05 · NFR-TST-01, 02, 03, 04, 06, 07 · NFR-CI-02, 03, 04, 06, 07, 08, 09, 10 | `ai-agent/**`, `pipeline.yml`, `pom.xml` (`mutasyon` profili) | `ai-agent/src/test/**` (468 test), ajanın yazdıkları: `ai/FrTrd03ApiTest`, `ai/MarketServiceImplSaveTest` | ✅ 28 Ara (P-13.14 isteğe bağlı) |

Liste büyürse yeni küme sona eklenir (`14-...`).
