# 01 – İskelet düzeltmeleri

> [!warning] Sonradan yazıldı (21 Ara 2026)
> Bu iş 16–17 Aralık'ta prompt dokümanı olmadan yapıldı. PDD kuralları (`README.md`) 21 Aralık'ta kondu. Aşağıdaki prompt'lar o günkü prompt'ların birebir kopyası değil: `docs/PLAN.md` Faz 0 görevlerinden, commit'lerden ve ortaya çıkan koddan **geriye dönük yeniden yazıldı**. Gerçek sıra Git geçmişinde görünür: kod `9cf5c45`'te, bu dosya ondan sonra geldi.

**Amaç:** Spring Initializr'dan gelen boş projeyi, kurallara (`AGENTS.md`) uyan ve testleri ayrılmış, çalışır bir iskelete dönüştürmek.

**Bağlam:** `f47f54c` ile gelen proje: `starter` paketinde uygulama sınıfı, `exception` ve `handler` paketlerinde temel hata sınıfları, tek bir `contextLoads` testi. Plan dosyaları `2a48e9c` ile eklendi.

**Gereksinimler:** Bu iş gereksinimlerden (Faz 2) önce yapıldı. Sonradan karşılık gelenler: NFR-API-01 (`RootEntity`), NFR-API-02 (`ApiError` ve `code`), NFR-TST-05 (PostgreSQL 16), NFR-SEC-02 (secret'lar ortam değişkeninde).

**Referans dokümanlar:** `AGENTS.md` (paket yapısı, bilinen tuzaklar), `docs/PLAN.md` Faz 0, `BorsaLig.md` §7, §14

## Promptlar

### P-1.1 – Paket taraması ve test sınıfları
```text
Uygulama sınıfı com.muhammedsabri.starter paketinde ve @SpringBootApplication sadece kendi paketini tarıyor. BorsaligWebApplication'a @ComponentScan("com.muhammedsabri"), @EntityScan ve @EnableJpaRepositories ekle (Boot 4.2'deki paketleri ~/.m2'deki jar'dan doğrula). Testleri com.muhammedsabri altına taşı, @SpringBootTest(classes = BorsaligWebApplication.class) ver. contextLoads Docker istediği için @Tag("integration") ekle. Testcontainers imajını postgres:latest yerine postgres:16 yap.
```

### P-1.2 – pom.xml ve profiller
```text
pom.xml: groupId com.muhammedsabri, name/description, <finalName>borsalig</finalName>. Bağımlılık ekle: jjwt (api, impl, jackson), springdoc-openapi (Boot 4 uyumlu sürüm), selenium-java (test).
application.properties yerine application.yml ve profiller: local (Docker Compose PostgreSQL, değerler .env'den), test (Testcontainers, simülatör kapalı), ci (simülatör kapalı). Canlı değerler ortam değişkeninden okunur, hiçbir şifre yml'e yazılmaz. .env.example şablonu ve yerel PostgreSQL 16 için docker-compose.yml ekle.
```

### P-1.3 – Hata yapısı #birlikte
```text
MessageType'a HTTP durum kodu ekle: NO_RECORD_EXIST 404, VALIDATION_ERROR 400, CONFLICT 409, BUSINESS_RULE 422, UNAUTHORIZED 401, FORBIDDEN 403, GENERAL_EXCEPTION 500. GlobalExceptionHandler her hatada 400 dönmesin, MessageType'ın kodunu dönsün. ApiError'daki Exception nesnesine MessageType kodunu (code) ekle; testler ve AI ajanı hatayı Türkçe mesajla değil bununla ayırt edecek. Her şeyi yakalayan handler AccessDeniedException'ı 500'e çevirmesin. Unit testlerini yaz.
```

### P-1.4 – Cevap formatı ve ortak bean'ler
```text
controller paketinde RootEntity<T> ({ "result": true, "data": … }) ve RestBaseController (ok(data)) yaz. Bu format mobil istemciyle sözleşmedir, değişmez. config/AppConfig: Clock bean (testte sabit zaman için) ve PasswordEncoder (BCrypt). Unit testlerini yaz. .gitignore'a .obsidian/ ekle.
```

## Kabul kriterleri

- **AC-1.1** `./mvnw test "-DexcludedGroups=integration,e2e"` Docker olmadan yeşil.
- **AC-1.2** `./mvnw test "-Dgroups=integration"` Docker açıkken yeşil.
- **AC-1.3** Uygulama `local` profiliyle ayağa kalkar.
- **AC-1.4** Bir `BaseException(BUSINESS_RULE)` 422 ve `ApiError` gövdesiyle döner, `exception.code` "1004".
- **AC-1.5** Kodda ve yml'de şifre yoktur.

## Kapsam dışı

- Entity, güvenlik zinciri, JWT (Faz 3–4)

## Çıktılar

`starter/BorsaligWebApplication`, `config/AppConfig`, `controller/RootEntity`, `controller/RestBaseController`, `exception/MessageType`, `handler/GlobalExceptionHandler`, `handler/Exception`, `application*.yml`, `docker-compose.yml`, `.env.example`, `pom.xml` · Testler: `unit/config/AppConfigTest`, `unit/controller/RootEntityTest`, `unit/handler/GlobalExceptionHandlerTest`, `integration/BorsaligWebApplicationTests`

## Doğrulama

| Komut | Sonuç |
|---|---|
| Unit ve integration komutları | Faz 0 sonunda yeşil (`PLAN.md` Faz 0 notu, 17 Ara). Bu dosya yazılırken yeniden çalıştırılmadı |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 17 Ara | P-1.1…1.4 (asıl metinleri kaydedilmedi) | Claude Code (model adı kaydedilmedi) | Faz 0'ın bütün görevleri | Kaydedilmedi | `9cf5c45` |
| 21 Ara | — | Claude Opus 5.5 (Claude Code, VS Code) | Bu dosya geriye dönük yazıldı | — | |
