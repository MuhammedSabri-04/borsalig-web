# AGENTS.md – borsalig-web

Bu repoda çalışan her yapay zekâ ajanı için kurallar. Claude Code'a özel ekler `CLAUDE.md`'de.

## Proje

**BorsaLig:** Sanal bakiyeyle hisse alım-satımı ve arkadaşlar arası yatırım ligleri. Bu repo Spring Boot backend'i, web arayüzünü ve CI/CD pipeline'ını içerir (YDG dersi). Aynı backend'i ayrı bir repodaki Flutter uygulaması da kullanır (Mobil dersi).

```
Code Commit → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy
```

Herhangi bir aşama kırılırsa pipeline durur ve deploy yapılmaz. Projenin asıl amacı bu akışın sorunsuz çalışmasıdır.

## Belgeler

| Dosya | İçerik |
|---|---|
| `docs/PLAN.md` | Fazlar, görevler, açık kararlar. **Sıradaki iş buradan seçilir.** |
| `BorsaLig.md` | Bütün kararlar: veri modeli, roller, API taslağı, iş kuralları, pipeline taslağı. Uzun bir dosya, sadece ilgili bölümü oku. |
| `YDG.txt` | Hocanın ödev metni |
| `docs/requirements.md` | Numaralı gereksinimler ve invariant'lar |
| `docs/ai-agent.md` | AI test ajanı: kararlar, tasarım, demo sırası |
| `docs/prompts/` | PDD prompt dokümanları. Kurallar, şablon ve izlenebilirlik tablosu `docs/prompts/README.md`'de |

`BorsaLig.md`'deki bir kararı değiştirmen gerekiyorsa önce kullanıcıya sor. Sonradan verilen kararlar `PLAN.md`'deki "Kararlar" tablosundadır. İki dosya çelişirse `PLAN.md` geçerlidir (ör. web arayüzü React oldu).

## Teknoloji

Java 21 · Spring Boot 4.2 · Spring Security 7.2 · Maven (wrapper) · PostgreSQL 16 · JWT (JJWT) · springdoc-openapi · JUnit 5 + Mockito · Testcontainers 2 · Selenium (headless Chrome) · GitHub Actions · Docker

Web arayüzü: React (Vite, JavaScript, react-router, Recharts). `frontend/` klasöründe durur. `frontend-maven-plugin` Maven build'i sırasında derleyip Spring Boot'un `static/` klasörüne koyar: tek uygulama, tek deploy, CORS yok.

## Paket yapısı ve adlandırma

Kullanıcının stili: **her controller ve service için bir arayüz (`I` ön ekli) ve `impl` altında implementasyonu.**

```
com.muhammedsabri
├── starter/      BorsaligWebApplication
├── config/       AppConfig, SecurityConfig, OpenApiConfig
├── jwt/          JwtService, JwtAuthenticationFilter
├── controller/   IOrderController, RestBaseController, RootEntity
│   └── impl/     OrderControllerImpl
├── service/      IOrderService
│   └── impl/     OrderServiceImpl
├── repository/   OrderRepository   (Spring Data arayüzü, impl yazılmaz)
├── model/        JPA entity'leri
├── dto/          İstek/cevap nesneleri (adlandırma: PLAN.md K6)
├── exception/    BaseException, ErrorMessage, MessageType
├── handler/      GlobalExceptionHandler, ApiError, Exception
└── scheduled/    PriceSimulatorJob, LeagueFinishJob

frontend/                React uygulaması (Faz 9)
├── src/api/             tek API katmanı: token ekleme, 401'de girişe yönlendirme
├── src/auth/            oturum ve sayfa kapıları
├── src/pages/           sayfalar
├── src/components/      ortak bileşenler
├── src/lib/             ortak yardımcılar: form, veri okuma, biçimler
└── src/styles/          renkler ve temel stiller

ai-agent/                AI test ajanı (Faz 10). Ayrı Maven projesi, Spring yok, canlıya çıkan jar'a girmez
└── src/main/java/com/muhammedsabri/agent/
    ├── api/             uygulamaya giden istekler, gizli değerleri maskeleme
    ├── referee/         hakem: INV denetimi
    ├── scenario/        LLM'siz 10 sabit senaryo, EndpointTable (yetki tablosu)
    ├── explore/         ajan döngüsü ve araçlar
    ├── llm/             Gemini → Groq geçişi, LLM'e giden metinler (Prompts)
    ├── analysis/        eksik test ve log analizi
    ├── testwriter/      test yazarı ve Java sınavı
    ├── repair/          kırılan test: durumu ayırma ve onarım
    └── report/          raporlar
```

- Arayüz sade bir sözleşmedir. Spring anotasyonları (`@RestController`, `@RequestMapping`, `@PreAuthorize`, `@Service`, `@Transactional`) impl sınıfında durur.
- Bağımlılıklar her zaman arayüz tipinden ve constructor ile alınır (`private final IOrderService orderService;`). Unit testte mock vermek böyle kolay olur.
- Controller REST cevabını `RootEntity<T>` ile sarar, `RestBaseController`'ı extend eder.
- İş kuralı hatası `throw new BaseException(new ErrorMessage(MessageType.X, detay))` ile verilir. Yeni hata türleri `MessageType`'a eklenir.
- Entity'de para ve fiyat `BigDecimal`, zaman `LocalDateTime.now(clock)` (`Clock` bean'i).

Örnek (DTO adları K6'ya göre değişebilir):

```java
public interface IOrderController {
    RootEntity<DtoOrder> createOrder(DtoOrderIU request);
}

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderControllerImpl extends RestBaseController implements IOrderController {

    private final IOrderService orderService;

    @Override
    @PostMapping
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    public RootEntity<DtoOrder> createOrder(@Valid @RequestBody DtoOrderIU request) {
        return ok(orderService.createOrder(request));
    }
}
```

## Komutlar

```bash
# Bash: ./mvnw   PowerShell: .\mvnw.cmd   (PowerShell'de -D argümanlarını tırnak içine al)
./mvnw test "-DexcludedGroups=integration,e2e"   # unit, Docker gerekmez
./mvnw test "-Dgroups=integration"               # integration, Docker açık olmalı
./mvnw test "-Dgroups=e2e"                       # Selenium, Docker + Chrome. Önce package: React test sırasında derlenmez
./mvnw test "-Dgroups=e2e" "-De2e.show=true"     # izleme modu: Chrome görünür açılır, her adımda 1 sn bekler
./mvnw package -DskipTests                       # jar, React'i de derleyip içine koyar
# Kapsam (JaCoCo): her test komutu target/site/jacoco/index.html'i günceller, art arda çalışanlar toplanır. Yeni ölçümden önce clean
docker compose up -d                             # yerel PostgreSQL
./mvnw spring-boot:run "-Dspring-boot.run.profiles=local"
cd frontend && npm run dev                       # React geliştirme, Vite proxy /api → localhost:8080

# AI test ajanı. Çalıştırırken ortam değişkenleri: GEMINI_API_KEY, GROQ_API_KEY (.env), ilk komutta TEST_USER_PASSWORD da
./mvnw -f ai-agent/pom.xml package               # ajanın testleri ve jar'ı
java -jar ai-agent/target/ai-agent.jar --target=http://localhost:8080   # hata arar, uygulama ci profiliyle açık olmalı
java -jar ai-agent/target/ai-agent.jar write-tests    # eksik testleri yazar
java -jar ai-agent/target/ai-agent.jar repair-tests   # kırılan testlerin raporlarını okur
```

**PostgreSQL sürümü her yerde `16`'dır** (Testcontainers, `docker-compose.yml`, CI servisi, canlı). `latest` etiketi kullanılmaz: test ortamı canlıdan farklı sürümde çalışırsa "testte geçti, canlıda patladı" olur. Sürüm değişirse hepsi birlikte değişir.

| Profil | Veritabanı | Not |
|---|---|---|
| `local` | Docker Compose PostgreSQL | Geliştirme. `DB_*` ve `JWT_SECRET` proje kökündeki `.env`'den okunur (Git'e girmez, şablon: `.env.example`) |
| `test` | Testcontainers | Integration ve E2E testleri. Simülatör kapalı. |
| `ci` | GitHub Actions PostgreSQL servisi | AI ajanı burada çalışır. Simülatör kapalı, her rolden hazır test kullanıcısı var. |
| (canlı) | Ortam değişkenleri | Test endpoint'leri yok |

## Test kuralları

- **Klasörler:** testler türüne göre `src/test/java/com/muhammedsabri/` altında `unit/`, `integration/`, `e2e/` paketlerinde durur, içeride ana koddaki paket adı izlenir (`unit/service/OrderServiceImplTest`). Ortak yardımcılar (`TestcontainersConfiguration`) `support/` içindedir. Pipeline klasöre değil **etikete** bakar, bu yüzden `@Tag` yine zorunludur. Integration ve E2E testlerinde `@SpringBootTest(classes = BorsaligWebApplication.class)` yazılır.
- **`ai/` paketi:** AI ajanının yazdığı testler. Sınavdan geçip PR ile gelir, kullanıcı birleştirir (NFR-CI-09). Hangi aşamada çalışacağını yine etiketi belirler: unit etiketsiz, API testi `@Tag("integration")`. İlk satırı `// P-13.9 – AI ajanı yazdı: <kapattığı boşluk>` biçimindedir.
- **Unit:** etiketsiz, Spring context yok, Mockito ile.
- **Integration:** `@Tag("integration")`, `@SpringBootTest` + MockMvc + Testcontainers PostgreSQL.
- **E2E:** `@Tag("e2e")`, `RANDOM_PORT`, headless Chrome. React veriyi sonradan yüklediği için her adımda `WebDriverWait` kullanılır, elemanlar `data-testid` ile bulunur. `Thread.sleep` yok.
- Sınıf adı `Test` ile biter. `...IT` ile biten sınıfları Surefire çalıştırmaz.
- Test adı veya `@DisplayName` gereksinim numarasını içerir (`FR-TRD-01 yetersiz bakiyeyle alım reddedilir`). AI ajanının eksik test analizi ve mobilin izlenebilirlik tablosu buna dayanır.
- Beklenen değerler gereksinimden ve elle hesaptan gelir. Kodun bugün ne yaptığını kopyalayan test yazılmaz.
- Testler kararlı olmalı: test/ci'da simülatör kapalıdır, fiyatı testin kendisi belirler (`/api/test/prices` veya servis), zaman `Clock.fixed(...)` ile sabitlenir.

## React arayüzü

- React de Flutter gibi aynı `/api/v1` API'sini kullanır. Web için ayrı endpoint yazılmaz.
- Güvenlik tek zincirdir: `/api/**` JWT ile korunur, statik dosyalar açıktır.
- Sayfa yenilendiğinde 404 olmaması için API dışı adresler `index.html`'e yönlendirilir.
- Etkileşimli her elemanda `data-testid` bulunur (Selenium için).
- Rol bazlı menü ve buton gizleme sadece görünüş içindir. Asıl yetki kontrolü backend'dedir.
- JavaScript yeterli, TypeScript kullanılmaz. Sade bileşenler yazılır, gereksiz kütüphane eklenmez.

## Mobil istemci (Flutter) 🔗

`borsalig-mobile` reposundaki Flutter uygulaması bu backend'in canlı adresine `Authorization: Bearer <token>` ile istek atar. YDG pipeline'ı Flutter'ı test etmez. Bu yüzden backend'deki bir değişiklik bütün testlerden geçip mobil uygulamayı yine de bozabilir.

- `/api/v1/` altındaki mevcut endpoint'ler ve JSON alanları **değiştirilmez veya silinmez.** Değişiklik gerekiyorsa yeni alan ya da endpoint eklenir.
- Cevap formatı (`RootEntity`) ve hata formatı (`ApiError`) sabittir. 401 ve 403 de aynı JSON formatında döner.
- Yetki kontrolü backend'de yapılır (`@PreAuthorize`, sahiplik kontrolü). Mobilin butonu gizlemesi yetmez.
- Native mobil uygulama CORS'a takılmaz. Gerekmedikçe CORS açılmaz.
- Gereksinim numaraları mobil `02-functional-requirements.md` ile aynıdır. Mobilin izlenebilirlik tablosu `borsalig-web: OrderServiceImpl#buy` gibi sınıf ve metot adlarına atıf yapar. Bu adlar değişirse kullanıcıya söyle.

## PDD: prompt dokümanları 🔗

Mobil ders PDD istiyor ve mobil repo backend prompt'larına bu repodan atıf yapıyor. Bu yüzden backend de prompt dokümanlarıyla yazılır. Format hocanın örneğine göre seçildi, kurallar `docs/prompts/README.md`'de.

- Bir modülün kodundan önce `docs/prompts/NN-modul.md` yazılır ve kullanıcı onaylar. Kod o dosyadaki `P-x.y` prompt'larıyla üretilir.
- Kod değişecekse önce ilgili prompt güncellenir. Prompt dokümanı kodun gerçek durumuyla tutarlı kalır.
- Üretilen her Java sınıfının (ve React bileşeninin) ilk satırında `// P-x.y – kısa açıklama` yorumu bulunur.
- İş bitince dosyadaki "Doğrulama" ve "Kullanım kaydı" bölümleri, ayrıca `README.md`'deki izlenebilirlik tablosu doldurulur.
- Commit'lenmiş dosya adları ve `P` / `AC` numaraları değişmez. Yeni prompt sona eklenir.

## Kesin kurallar

1. Testler canlı veritabanına asla bağlanmaz. Canlı veritabanının şifresi pipeline'a verilmez.
2. Test endpoint'leri (`/api/test/**`) sadece `@Profile({"test","ci"})` altında bulunur.
3. Şifre, JWT secret ve API anahtarı koda ya da yml dosyasına yazılmaz, ortam değişkeninden okunur.
4. **`main`'e push = canlıya deploy.** Push sadece kullanıcı onayıyla yapılır. (Sadece `src/test/` değiştiyse Deploy atlanır, K23.)
5. Kapsam dışı: WebSocket, Flutter web, gerçek piyasa verisi, limit emir, push bildirim (`BorsaLig.md` §21).

## Bilinen tuzaklar

- **`starter` paketi:** `@SpringBootApplication` sadece kendi paketini tarar. Uygulamanın `@ComponentScan("com.muhammedsabri")`, `@EntityScan`, `@EnableJpaRepositories` ile tüm projeyi taraması gerekir.
- **`handler/Exception.java`** `handler` paketinde `java.lang.Exception`'ı gölgeler. O pakette Java'nın sınıfı kastediliyorsa tam adı (`java.lang.Exception`) yazılır.
- Her şeyi yakalayan bir `@ExceptionHandler` yazılırsa `AccessDeniedException` da yakalanır ve 403 yerine 500 döner. 401 ve 403 ayrıca ele alınır.
- `JwtAuthenticationFilter` `Authorization` header'ı yoksa isteği olduğu gibi geçirir.
- **Controller metodunun parametresine `@Min`, `@Max`, `@NotNull` gibi anotasyon yazılmaz.** Arayüz + impl yapısında Hibernate Validator HV000151 verir ve o controller'ın bütün istekleri 500 döner. Sorgu parametreleri `@Valid @ParameterObject` bir record ile alınır (`DtoPageIU`, P-6.1).
- **Spring Boot 4.2'de değişenler** (eski örneklerden kopyalama, emin değilsen `~/.m2` altındaki jar'a bak):
  - `@MockBean` yok, yerine `@MockitoBean` (`org.springframework.test.context.bean.override.mockito`)
  - `@EntityScan` → `org.springframework.boot.persistence.autoconfigure.EntityScan`
  - `@AutoConfigureMockMvc` → `org.springframework.boot.webmvc.test.autoconfigure`
  - Testcontainers 2: `org.testcontainers.postgresql.PostgreSQLContainer`
  - Varsayılan Jackson 3 (`tools.jackson.*`). Anotasyonlar hâlâ `com.fasterxml.jackson.annotation` paketinde. `jjwt-jackson` Jackson 2 kullanır, sürümü Boot'un Jackson 2 BOM'u yönetir.
  - Selenium sürümünü Boot yönetir. springdoc'u yönetmez, Boot 4 uyumlu sürüm elle seçilir.

## Çalışma şekli

- Kullanıcı Java, Spring Boot ve Docker biliyor. Test otomasyonu ve Flutter'ı bu dönem öğreniyor. Kodun çoğunu yapay zekâ yazar; kullanıcı yönetir, çalıştırır ve kodu anlar (demoda soru gelebilir).
- **Proje sadece testten ibaret değil.** Uygulamanın Java kodu (iş kuralları, servisler, controller'lar, güvenlik, zamanlanmış görevler) eksiksiz ve çalışır olmalı. Flutter uygulaması bütün özellikleri bu backend'den alır, mobil ödev de 15+ tablo, CRUD ve rol bazlı yetki istiyor. Bir modülde önce kod çalışır hâle getirilir, testleri aynı fazda yazılır.
- `#birlikte` işaretli görevlerde: önce kısa plan ve kullanıcının onayı, sonra küçük adımlar. Kritik satırlar açıklanır, kullanıcı çalıştırıp doğrular.
- Bir faz bitmeden sonrakine geçilmez. Web projesinden mobile sadece `PLAN.md`'deki 🔗 geçiş noktalarında geçilir.
- Sade kod: gereksiz soyutlama ve istenmemiş özellik yok.
- Yeni endpoint eklenince ajanın `EndpointTable` sınıfına satırı da eklenir. Eklenmezse pipeline 5a'da durur.
- Görev bitince `docs/PLAN.md`'deki kutu işaretlenir.
