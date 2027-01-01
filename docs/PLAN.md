---
tags: [borsalig, ydg, plan]
---

# BorsaLig Web – YDG Planı

> [!info] Bağlam
> Tüm kararlar: [[BorsaLig]] · Ödev metni: `YDG.txt` · Kod ve çalışma kuralları: [[AGENTS]]
> Bu plan sadece **borsalig-web** (Spring Boot backend + web arayüzü + CI/CD). Mobil tarafın planı `borsalig-mobile` klasöründe ayrı tutulur.

**Şu an:** Faz 11 (Faz 10 bitti 28 Ara; P-13.14 süre kalırsa)

**İşaretler:** `- [ ]` yapılacak · `- [x]` bitti · #birlikte = birlikte, adım adım yapılır · 🔗 = mobil projeyi etkiler

**Kural:** Bir faz bitmeden sonrakine geçilmez. Mobil projeye sadece 🔗 geçiş noktalarında geçilir.

**Önce çalışan uygulama, sonra test:** Proje sadece testten ibaret değil. Uygulama kendi başına eksiksiz ve kullanılabilir olmalı. Flutter uygulaması da bütün özellikleri buradan alacak. Her modül aynı sırayla yazılır:

```
prompt dokümanı (docs/prompts/) → entity → repository → DTO → IXService + XServiceImpl (iş kuralları) → IXController + XControllerImpl → unit + integration testleri → kullanım kaydı
```

Testler o modülün kodu çalışır hâle geldikten sonra, aynı fazın içinde yazılır. Prompt dokümanı koddan önce yazılır ve commit'lenir (K9).

---

## Hedef: pipeline

```
Code Commit → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy
```

Bir aşama kırılırsa sonrakiler çalışmaz, deploy yapılmaz ve hata GitHub'da raporlanır.

| Aşama | Hoca ne istiyor | Bizde nasıl | Faz |
|---|---|---|---|
| Code Commit | Git, push ile otomatik tetikleme | `main`'e push ve PR açılınca GitHub Actions | 1 |
| Build | Otomatik derleme ve paketleme | `mvnw package`, jar bir kez üretilir | 1 |
| Unit Test | JUnit, başarılı/başarısız raporu | JUnit 5 + Mockito, etiketsiz testler, JUnit rapor action'ı | 4–8 |
| Integration Test | Katmanlar, veritabanı, API, veri akışı | `@Tag("integration")`, MockMvc + Testcontainers PostgreSQL | 3–8 |
| E2E Test | Selenium ile web arayüzü | `@Tag("e2e")`, headless Chrome, `data-testid` | 9 |
| AI Agent Test | Senaryo üretme, eksik test bulma, çalıştırma, hata tespiti, rapor, log yorumlama | `ai-agent/` ayrı Java programı, **ayrıca konuşulacak** | 10 |
| Deploy | Paketleme, dağıtım, doğrulama | Docker → GHCR → barındırma; canlıdaki commit = test edilen commit | 1 |

> [!tip] Build için öneri
> Build ayrı bir job olur ve jar'ı artifact olarak saklar. AI ajanı ve Deploy aynı jar'ı kullanır. Böylece hocaya "test edilen jar canlıya çıkan jar'ın aynısı" diye gösterilebilir.

---

## Kararlar

| #   | Konu                                   | Durum                           | Not                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| --- | -------------------------------------- | ------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| K1  | Web arayüzü                            | ✅ React                         | Vite + JavaScript, `frontend/` klasörü, Maven build'inde derlenip Spring Boot'a gömülür. Tek uygulama, tek deploy, tek JWT zinciri.                                                                                                                                                                                                                                                                                                                                                                                                              |
| K2  | AI ajanı yapısı                        | ✅ Araç kullanan ajan            | LLM araçlarla API'yi kendisi dener, sonuca göre sonraki adımı seçer (Faz 10). LLM: K12, framework: K13.                                                                                                                                                                                                                                                                                                                                                                                                                                          |
| K3  | Barındırma servisi                     | ✅ Render                        | Canlı: `https://borsalig.onrender.com`. Ücretsiz plan (512 MB RAM), Frankfurt. 15 dk istek gelmezse uyur. Canlıda ölçülen açılış yaklaşık 2 dk (20 Ara); demodan en az 10 dk önce adres açılır, sürekli ping atan servis kurulmaz (Neon kotası).                                                                                                                                                                                                                                                                                                 |
| K4  | Canlı PostgreSQL nerede                | ✅ Neon                          | Postgres 16, Frankfurt, pooling kapalı (HikariCP var). Kota 100 CU-saat/ay, 0.25 CU ile yaklaşık 400 saat. Render Postgres elendi: ücretsiz veritabanının süresi 30 günde doluyor.                                                                                                                                                                                                                                                                                                                                                               |
| K5  | Şema yönetimi: Flyway mı `ddl-auto` mu | ✅ Flyway                        | 21 Ara. Canlı (Neon) veri korunur; her şema değişikliği Git'te bir SQL dosyası (`db/migration/V1__...sql`) olarak izlenir; testlerde `ddl-auto=validate`, entity ile şema uyuşmazsa test kırılır. Kişisel portföy için kısmi unique index gibi kısıtlar SQL'de açıkça yazılır.                                                                                                                                                                                                                                                                   |
| K6  | DTO adlandırması                       | ✅ `DtoX` / `DtoXIU`             | 22 Ara. Cevap `DtoUser`, istek `DtoRegisterIU`. Java `record` olarak yazılır (`docs/prompts/05-kimlik-dogrulama-ve-yetki.md`).                                                                                                                                                                                                                                                                                                                                                                                                                   |
| K7  | Demo tarihleri                         | ✅ Ocak'ın ilk haftası           | Kod dondurma yok (26 Ara): hoca demoda yanında push yaptırıp pipeline'ı canlı izleyecek. `BorsaLig.md` §6'daki dondurma kuralı geçersiz. Bu yüzden pipeline kısa kalmalı.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| K8  | Docker imajında jar                    | ✅ Hazır jar kopyalanır          | Jar pipeline'ın Build aşamasında bir kez üretilir, Dockerfile onu kopyalar. Test edilen jar = canlıdaki jar. `BorsaLig.md`'deki çok aşamalı taslak geçersiz.                                                                                                                                                                                                                                                                                                                                                                                     |
| K9  | Backend prompt dokümanları (PDD)       | ✅ Hocanın örneği + ekler        | `docs/prompts/`, kurallar `README.md`'de. Hocanın şablonu (`P-x.y`, `AC-x.y`) + gereksinim numaraları, referans dokümanlar, doğrulama, kullanım kaydı. Koddan prompt'a `// P-x.y` atfı. `BorsaLig.md` §19'daki prompt şablonunun yerine geçer (mobil M14'teki "aynı şablon" mobil tarafa G1'de bildirilecek). 🔗                                                                                                                                                                                                                                 |
| K10 | Kapalı piyasada emir                   | ✅ Kuyruğa alınır                | 21 Ara. Gerçek borsadaki gibi: emir `PENDING` bekler, piyasa açılınca verilme sırasına göre o anki fiyattan gerçekleşir, kurallar o anda yeniden denetlenir. Bekleyen emir iptal edilebilir (`ORDER_CANCEL`). İş kuralıyla reddedilen emir `REJECTED` olarak saklanır (Midas'taki gibi geçmişte görünür). INV-06'nın anlamı buna göre değişti. Bekleyen emir nakdi veya adedi bloke eder (bankalardaki gibi), yeni emirler kullanılabilir tutarla denetlenir. Lig bitince bekleyen emirler iptal edilir. Ayrıntı: `docs/requirements.md` TRD. 🔗 |
| K11 | Web ve mobil tasarımı                  | ✅ Tek dil, iki yerleşim         | 24 Ara. Renk, yazı tipi, etiket, para biçimi ve rozetler ortak; web'de sol menü ve tablo, mobilde alt menü ve satır listesi. Kaynak: kullanıcının mobil ekran tasarımı ([A Puan Durumu](https://claude.ai/artifact/ReQpQggME1qpWu5WB4ydyu)). Renk değerleri `docs/prompts/11-react-arayuzu.md` "Tasarım dili" bölümünde, mobil 05 aynı değerleri alır. 🔗                                                                                                                                                                                        |
| K12 | AI ajanının LLM'i                      | ✅ Gemini Flash-Lite, yedek Groq | 26 Ara. İkisi de ücretsiz katmanda kullanılır. Gemini'ye ulaşılamazsa veya kotası dolarsa ajan Groq'a geçer. Yerel model elendi: geliştirme bilgisayarında harici ekran kartı yok, küçük modeller araç çağırmada zayıf. Ayrıntı: `docs/ai-agent.md`.                                                                                                                                                                                                                                                                                             |
| K13 | AI ajanının framework'ü                | ✅ LangChain4j, döngü bizde      | 26 Ara. LangChain4j sadece modelle konuşur (Gemini ve Groq aynı arayüzle). Ajan döngüsünü kendimiz yazarız: her araç çağrısından sonra Java denetimi, adım ve kota sınırı, yedek modele geçiş, rapor kaydı. Ayrıntı: `docs/ai-agent.md`.                                                                                                                                                                                                                                                                                                         |
| K14 | AI aşamasında deploy'u ne durdurur     | ✅ Java'nın kesin bulguları      | 26 Ara. Durdurur: invariant ihlali, 500 cevabı, tutmayan sabit senaryo, uygulamanın açılmaması veya ajanın çökmesi. Durdurmaz, rapora yazılır: LLM'in şüphesi, eksik test listesi. NFR-CI-06 genişledi, NFR-API-09 eklendi 🔗.                                                                                                                                                                                                                                                                                                                   |
| K15 | LLM'e ulaşılamazsa | ✅ Kademeli geçiş | 26 Ara. Gemini (3 deneme) → Groq → LLM'siz mod: sabit senaryolar ve invariant denetimi deploy'a karar verir, çalışmada "AI keşfi yapılamadı" uyarısı çıkar. Eksik veya geçersiz anahtar deploy'u durdurur. NFR-CI-07 güncellendi, S14 kapandı 🔗. |
| K16 | Ajanın yazdığı testler | ✅ Java sınavı + PR | 26 Ara. Hocanın derste istediği kayıt. Test dört kontrolden geçer (derleniyor, sağlam kodda 3 kez geçiyor, bozulmuş kodda kırılıyor, adında gereksinim numarası var), geçenler PR olur, kullanıcı birleştirir. Ajan `main`'e doğrudan yazmaz. Ayrıntı: `docs/ai-agent.md`. |
| K17 | Kırılan teste ajan ne yapar | ✅ Dört durumlu kural, E2E dahil | 26 Ara. Hocanın derste istediği onarım. Gereksinim değişmediyse testin beklediği sonuç da değişemez, bunu Java denetler. Kod bozuksa teste dokunulmaz, neden raporlanır. Test koda ayak uyduramamışsa onarılır, gereksinim değişmişse yeniden yazılır. Unit, integration ve E2E testleri için geçerli, sonuç PR olur (K16). 28 Ara: beşinci durum "test değişmiş" eklendi. Testin kendisi düzenlenmişse rapor farkını gösterir, teste dokunulmaz. |
| K18 | Ajanın ekleri | ✅ Mutasyon testi, commit'e odaklanma | 26 Ara. İkisi de ilk sürümde. Mutasyon testi servis sınıflarında ve unit testlerle, test yazan ayrı işte çalışır, deploy'u bekletmez. Bulunan hatayı otomatik JUnit testine çevirmek en son, süre kalırsa. |
| K19 | Pipeline süresi | ✅ Hedef 12 dk civarı | 26 Ara. Hoca demoda canlı izleyecek. AI aşaması en fazla 3 dk; Integration ve E2E ikişer parçaya bölünüp aynı anda çalışır (testlerin hepsi yine çalışır); Render'daki açılışı hızlandırmak denenmedi (27 Ara, canlının açılışına dokunulmadı). Başlangıç: 11 dk 12 sn, AI aşaması yer tutucuyken. |
| K20 | Ajanın araçları ve sabit senaryoları | ✅ 12 araç, 10 senaryo | 26 Ara. Sabit senaryolar her çalışmada LLM olmadan önce çalışır, INV-01…08 ile NFR-API-09'u dener. Keşifte LLM 12 aracı kullanır; şifre ve token görmez, rol yetkilerini ve hazır kullanıcıları değiştiremez. Ayrıntı ve hocanın 6 maddesinin eşlemesi: `docs/ai-agent.md`. |
| K21 | `main`'e nasıl gidilir | ✅ Normal işler doğrudan push, PR sadece riskli işlere | 27 Ara. PR ve merge aynı dosyalar için pipeline'ı iki kez çalıştırıyor. Doğrudan push'ta da bir aşama kırılırsa Deploy başlamaz. PR: riskli deneme, demo hatası ve ajanın yazdığı testler. Her push'tan önce kullanıcının onayı alınır. |
| K22 | Test yazarı ne zaman ve nerede çalışır | ↪️ Yerine K23 geldi | 27 Ara. `pipeline.yml`'in içinde olsaydı deploy bitince de çalışma "sürüyor" görünür, hatası yeşil pipeline'ı kırmızı yapardı. `main`'deki pipeline yeşil bitince, `src/main` veya `requirements.md` değiştiyse ve açık ajan PR'ı yoksa başlar. Demo için elle de başlatılır. |
| K23 | Test yazarı deploy'dan önce | ✅ 5b, AI Agent Test'in (5a) yanında | 27 Ara, kullanıcının itirazı: şüphe canlıya çıktıktan sonra öğreniliyordu. Test yazarı `pipeline.yml`'in içinde, E2E geçince 5a ile aynı anda çalışır, Deploy ikisini de bekler. 5b'nin hatası ve şüphesi deploy'u durdurmaz (K14), şüphe sarı uyarı olur. PR, 5a da yeşilse açılır. Gemini'nin dakikada 15 isteği bölünür: 5a 10, 5b 5. Son yeşil çalışmadan beri sadece `src/test/` değiştiyse Deploy atlanır, böylece ajanın PR'ını birleştirmek canlıyı yeniden başlatmaz. Boşluklarda önce gereksinimler gelir. Elle başlatınca sadece test yazarı çalışır. |

---

## Takvim (hedef: demo 4–8 Ocak 2027)

| Tarih               | İş                                                                                      |
| ------------------- | --------------------------------------------------------------------------------------- |
| 16–17 Ara (Çar–Per) | Faz 0 – İskelet düzeltmeleri                                                            |
| 18 Ara (Cum)        | Faz 1 – Pipeline + ilk deploy                                                           |
| 19 Ara (Cmt)        | Faz 2 – Gereksinimler → 🔗 G1: mobil PDD 01–06                                          |
| 20 Ara (Paz)        | Faz 3 – Veri modeli                                                                     |
| 21 Ara (Pzt)        | Faz 4 – Auth, roller, yetkiler                                                          |
| 22 Ara (Sal)        | Faz 5 – Piyasa + simülatör                                                              |
| 23–24 Ara           | Faz 6 – Emir ve portföy                                                                 |
| 25 Ara              | Faz 7 – Ligler                                                                          |
| 26 Ara              | Faz 8 – İzleme, alarm, bildirim, admin (API tamam)                                      |
| 27–28 Ara           | Faz 9 – React arayüzü + Selenium E2E                                                    |
| 29–30 Ara           | Faz 10 – AI test ajanı                                                                  |
| 31 Ara              | Faz 11 – Web teslim hazırlığı → 🔗 G2: mobile geçiş                                     |
| 1–5 Oca             | Mobil ekranlar (`borsalig-mobile` planı). |

> [!warning] Takvim sıkı
> Mobile 5 gün kalıyor. Kayma olursa şu sırayla sadeleştirilir: raporlar → duyurular → izleme listesi. Pipeline, E2E ve AI ajanı kesilmez, çünkü YDG notu bunlardan gelir.
> **Mobil B14:** Sadeleştirme sadece web arayüzünü (React sayfaları) etkiler. Raporlar, duyurular ve izleme listesinin API'leri kesilmez, çünkü mobil ekranlar onları kullanıyor.

---

## 🔗 Mobil ile bağlantı

Flutter uygulaması (`borsalig-mobile`) bu backend'in `/api/v1` API'sine canlı HTTPS adresinden JWT ile istek atar. Mobil tarafı bozmamak için kurallar [[AGENTS]] içinde ("Mobil istemci" bölümü).

Geçiş noktaları (mobile sadece buralarda geçilir):
- **G1 – Faz 2 sonu:** Gereksinimler hazır. Mobil repoda PDD temel dokümanları yazılır. PDD "önce doküman, sonra kod" istediği için bu dokümanların backend modüllerinden önce commit'lenmesi iyi olur. **21 Ara kararı (takvim 2 gün geride):** G1'de 01, 02, 03, 04, 06 ve 08'in iskeleti yazılır; 04 ve 06 web Faz 3 ve 4'ün referansı olduğu için önce gelir. 05 (UI/UX) ve 07 (API) G2'nin başına kalır, mobil kod G2'de başladığı için kural bozulmaz.
- **G2 – Faz 11 sonu:** API Faz 8'de tamamlanır, ama bağlamın bir kez değişmesi için önce web tarafı (React, E2E, AI ajanı) bitirilir. Sonra mobil ekranlar ve servisler yazılır. Mobil çalışma demo gününe kadar sürebilir.

Mobilin bu projeden beklediği: canlı HTTPS adres, Swagger dokümanı, değişmeyen cevap/hata formatı, her rolden demo kullanıcısı, aynı gereksinim numaraları.

### Mobil backend istekleri (B1–B16)

Mobil repodaki `docs/PLAN.md` "Backend istekleri" tablosundan alındı (G1, 21 Ara). Her istek bir gereksinim numarasına bağlandı, iş ilgili fazda yapılır. Hepsi en geç Faz 8'de bitmeli. **Yeni istek akışı:** mobil oturum ihtiyacı mobil `PLAN.md` "Backend istekleri" listesine sıradaki B numarasıyla yazar → web oturumunda gereksinime işlenir (`requirements.md`, `03-gereksinimler.md` kullanım kaydı) ve bu tabloya satır eklenir → mobil tabloda "eşlendi" yapılır. Mobil web dosyalarına dokunmaz.

| #   | İstek (kısa)                                                                                                                                | Karşılayan gereksinim                                | Faz                      |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------- | ------------------------ |
| B1  | Login cevabı: `token`, `expiresAt`, `user{…, permissions[]}`, 24 saat                                                                       | FR-AUTH-01, 05                                       | 4                        |
| B2  | `GET/PUT /users/me`, `PUT /users/me/password`                                                                                               | FR-AUTH-12, 13, 14                                   | 4                        |
| B3  | Yetkiler her istekte veritabanından, değişiklik hemen etkili                                                                                | FR-AUTH-11, 12 · FR-USR-04 · FR-ROLE-04              | 4 (mekanizma), 8 (yönetim endpoint'leri) |
| B4  | Kayıtta rol her zaman Yatırımcı                                                                                                             | FR-AUTH-02                                           | 4                        |
| B5  | `GET /leagues?scope=all\|mine`                                                                                                              | FR-LGE-10                                            | 7                        |
| B6  | Duyuru `POST/PUT/DELETE`, `ANNOUNCEMENT_*` yetkileri                                                                                        | FR-ANN-02, 03, 04                                    | 8                        |
| B7  | `GET /admin/reports` alanları                                                                                                               | FR-RPT-01, 02                                        | 8                        |
| B8  | Bildirim okundu, hepsini okundu, okunmamış sayısı                                                                                           | FR-NTF-01…04                                         | 8                        |
| B9  | Sabit sayfa formatı                                                                                                                         | NFR-API-04                                           | 5 (ilk liste endpoint'i) |
| B10 | Validasyon hatasında alan bazlı liste                                                                                                       | NFR-API-05 · FR-AUTH-04                              | 4                        |
| B11 | Portföyde hesaplanmış alanlar                                                                                                               | FR-PRT-03, 04, 05                                    | 6                        |
| B12 | `GET /instruments/{id}/prices?limit=`                                                                                                       | FR-MKT-05 · FR-SIM-06                                | 5                        |
| B13 | `GET /admin/simulator`                                                                                                                      | FR-SIM-10                                            | 5                        |
| B14 | Kayma sırası mobil API'lerini kesmesin                                                                                                      | Süreç: yukarıdaki "Takvim sıkı" notu                 | —                        |
| B15 | Web `docs/prompts/` ve AGENTS.md kuralı                                                                                                     | Süreç: K9, `docs/prompts/README.md`                  | ✅ Faz 2                  |
| B16 | Faz 3 ve 4 prompt'ları mobil 04 ve 06'yı referans verir                                                                                     | Süreç: `docs/prompts/README.md` "Mobil ile bağlantı" | 3, 4                     |
| B17 | Portföy listesinde `leagueStatus` ve `leftAt` (emir verilebilir mi); ayrılan üyenin ligi ve portföyü listede kalır (G1'de mobilden, 21 Ara) | FR-PRT-02 · FR-LGE-10, 23, 25                        | 6, 7                     |
| B18 | Güvenlik taslağı (§15) düzeltmesi: adreste rol kuralı yok, yetki koduna bakılır; sadece register ve login açık; pasifleştirilen kullanıcının 401'inde "hesabınız pasif" mesajı (mobil 06'dan, 21 Ara) | NFR-SEC-03, 08 · FR-AUTH-11, 15 | 4 |
| B19 | Varlık yönetimi listesinde pasif varlıklar: `GET /instruments?includeInactive=true` (sadece `INSTRUMENT_UPDATE`/`INSTRUMENT_DELETE` olana etkili), cevapta `active` (mobil 16'dan, 21 Ara) | FR-MKT-03 | 5 |
| B20 | Mobil temel dokümanlar `docs/` altına taşındı, izlenebilirlik 10 numara oldu (mobil M35, 25 Ara). Web'deki atıflar güncellendi; V1 ve V2 migration yorumlarındaki eski yol bilerek kaldı | Süreç: `docs/prompts/README.md` "Mobil ile bağlantı" | ✅ Faz 9 |
| B21 | Bildirim silme: `DELETE /notifications/{id}` (sadece kendi bildirimi) ve `DELETE /notifications/read` (okunmuşların hepsi). Mobil P09 denemesinde çıktı, 31 Ara | FR-NTF-07, 08 · P-9.7, P-11.13 | 11 (kod bitti 31 Ara, push bekliyor) |

---

## Faz 0 – İskelet düzeltmeleri

> [!note] Faz 0 bitti (17 Ara)
> Unit (Docker'sız), integration (Docker ile) yeşil, uygulama `local` profiliyle ayağa kalkıyor.

- [x] Paket taraması: `@SpringBootApplication` sadece `starter` paketini tarıyor. `@ComponentScan("com.muhammedsabri")`, `@EntityScan`, `@EnableJpaRepositories` ekle. Yoksa `handler` ve ileride `controller`/`service` bean'leri hiç oluşmaz.
- [x] Testleri `com.muhammedsabri` altına taşı veya `@SpringBootTest(classes = BorsaligWebApplication.class)` ver
- [x] `contextLoads` Docker istiyor, ona `@Tag("integration")` ekle (unit aşamasında çalışmamalı)
- [x] Testcontainers imajı `postgres:latest` yerine sabit sürüm (`postgres:16`, CI ve canlı ile aynı)
- [x] `pom.xml`: groupId `com.muhammedsabri`, name/description, `<finalName>borsalig</finalName>`
- [x] `pom.xml`'e ekle: jjwt (api/impl/jackson), springdoc-openapi (Boot 4 uyumlu sürüm), selenium-java (test). React derleme eklentisi (`frontend-maven-plugin`) Faz 9'da eklenir.
- [x] `application.properties` yerine `application.yml` + profiller: `local`, `test`, `ci`, canlı için ortam değişkenleri
- [x] `docker-compose.yml`: yerel PostgreSQL
- [x] Hata yapısı #birlikte: `MessageType`'a HTTP durum kodu ekle. Handler şu an her hatada 400 dönüyor; 404/409/422 doğru dönmeli, çünkü testler ve AI ajanı doğru kodu bekler.
- [x] `RootEntity<T>` + `RestBaseController` (`ok(...)`). Cevap formatı bir kez belirlenir ve değişmez 🔗
- [x] `AppConfig`: `Clock` bean (testte sabit zaman için), `PasswordEncoder`
- [x] `.gitignore`'a `.obsidian/`

**Bitti sayılır:** unit komutu yeşil (Docker'sız), integration komutu yeşil (Docker ile), uygulama `local` profiliyle ayağa kalkıyor.

---

## Faz 1 – Pipeline iskeleti + ilk deploy #birlikte

Riskli altyapı başa alınır. Testler henüz az, ama 6 aşama baştan uca çalışır.

- [x] K3 + K4: barındırma ve canlı veritabanı seçimi, hesaplar
- [x] `Dockerfile` (hazır jar'ı kopyalar, K8) + `.dockerignore`
- [x] Surefire etiket ayrımı (unit / integration / e2e) + JUnit rapor action'ı
- [x] `.github/workflows/pipeline.yml`: build → unit → integration → e2e → ai-agent → deploy. E2E ve AI ajanı başta yer tutucu olur.
- [x] Actuator `/actuator/health` ve `/actuator/info` (commit bilgisi) açık
- [x] GitHub Secrets: `DEPLOY_HOOK_URL`, `APP_URL` (Faz 10'da `GEMINI_API_KEY` ve `GROQ_API_KEY` eklenecek, AI ajanı kullanacak)
- [x] Deploy doğrulama: canlıdaki commit, test edilen commit ile aynı mı
- [x] Kırılma provası: bir unit testi bilerek boz, pipeline o aşamada dursun ve deploy olmasın, sonra geri al

**Bitti sayılır:** push sonrası tüm aşamalar yeşil, canlı adreste `/actuator/health` UP ve commit eşleşiyor.

---

## Faz 2 – Gereksinimler 🔗

Kod yazmadan önce. AI ajanı ve testler bu dosyadan beslenir.

- [x] `docs/prompts/` açıldı, kurallar ve şablon `README.md`'de (K9, mobil B15)
- [x] `docs/prompts/03-gereksinimler.md`: `requirements.md`'yi yazdıran prompt, kullanım kaydıyla
- [x] `docs/prompts/01-iskelet.md`, `02-pipeline-ve-deploy.md`: Faz 0–1 için geriye dönük kayıt, başında "sonradan yazıldı" notu
- [x] `docs/hoca-sorulari.md`: Faz 2 soruları
- [x] `docs/requirements.md` #birlikte: numaralı gereksinimler (`FR-AUTH-01`, `FR-TRD-01` …), mobil `02-functional-requirements.md` ile aynı numaralar
- [x] Aynı dosyada 8 invariant: `INV-01` … `INV-08` ([[BorsaLig]] §12)
- [x] Veri modelinin (20 tablo) son kontrolü, K5 kararı (`BorsaLig.md` §9 ve §11 güncellendi)

**Bitti sayılır:** gereksinimler commit'lendi → 🔗 **G1**

> [!note] Faz 2 bitti (21 Ara)
> `docs/requirements.md`: 145 FR, 31 NFR, 8 invariant, 7 doküman kontrolü yeşil. Yeni kararlar: K5 Flyway, K9 prompt dokümanları, K10 emir kuyruğu ve blokaj. Takvimde 2 gün gerideyiz (Faz 2'nin hedefi 19 Ara'ydı).

---

## Faz 3 – Veri modeli

> [!note] Faz 3 bitti (21 Ara)
> Prompt: `docs/prompts/04-veri-modeli.md` (mobil 04'ü uygular). Unit 17, integration 32 test yeşil; `local` profilinde Flyway V1 ve V2 uygulandı. Push edildi, canlı bu sürümde (`8e5e760`, health UP; 22 Ara'da kontrol edildi).

- [x] 20 tablo + ilişkiler, unique kısıtlar, `portfolios`, `holdings` ve `orders` için `@Version` (17 entity + 3 `@ManyToMany` bağlantı tablosu)
- [x] Repository'ler
- [x] Şema (K5'e göre Flyway migration'ları)
- [x] Başlangıç verisi: roller, yetkiler, `role_permissions`, piyasalar, sektörler, örnek varlıklar
- [x] `ci` profilinde her rolden hazır test kullanıcısı (şifre `TEST_USER_PASSWORD`; pipeline'a Faz 10'da eklenir)
- [x] Integration: kısıtlar çalışıyor (aynı lige aynı kullanıcı iki kez eklenemez vb.)

---

## Faz 4 – Auth, roller, yetkiler #birlikte 🔗

Prompt: `docs/prompts/05-kimlik-dogrulama-ve-yetki.md` (mobil 06 §10'u uygular). `/admin/users` ve `/admin/roles` bu fazda değil, Faz 8'de (22 Ara kararı).

- [x] Prompt dokümanı (P-5.1 … P-5.10) kullanıcı onayladı ve commit'lendi
- [x] `JwtService`, `JwtAuthenticationFilter` (header yoksa isteği olduğu gibi geçirir)
- [x] `SecurityConfig`: tek JWT zinciri (`/api/**` korumalı, React'in statik dosyaları açık), `@EnableMethodSecurity`. Açık olan sadece `register` ve `login`; adreste rol kuralı yok, her endpoint yetki koduna bakar (B18)
- [x] `User.getAuthorities()` hem rolü hem yetki kodlarını döndürür
- [x] `IAuthController` / `IAuthService`: kayıt, giriş, çıkış
- [x] `IUserController` / `IUserService`: `GET/PUT /users/me`, `PUT /users/me/password` (B2)
- [x] 401 ve 403 cevapları JSON ve sabit formatta (mobil bunları okuyacak)
- [x] Validasyon hatası alan bazlı liste: `[{field, message}]` (B10)
- [x] springdoc: `/swagger-ui`, `/v3/api-docs`
- [x] Unit: `JwtService` (üretme, doğrulama, süresi dolmuş token, oynanmış token)
- [x] Integration: tokensız istekte 401, yetkisiz rolde 403, başarılı ve başarısız giriş; yetki ve rol değişikliği aynı token'la hemen geçerli (sadece testte var olan bir controller ile)
- [x] Push'tan önce: Render'da `JWT_SECRET` tanımlı ve en az 32 karakter (bu faza kadar hiçbir kod okumuyordu; kullanıcı 22 Ara'da kontrol etti)

**Bitti sayılır:** canlıda kayıt ve giriş çalışıyor.

> [!note] Faz 4 bitti (22 Ara)
> Canlıdaki commit `b39ed68`, kayıt + giriş + `/users/me` canlıda denendi. Unit 63, integration 74 test. Sonraki denetimde bulunan hata cevabı düzeltmeleri (unit 73, integration 78 test) henüz push edilmedi. Canlı veritabanında bir deneme kullanıcısı kaldı (`canli-deneme@borsalig.test`, şifresi saklanmadı); Faz 8'de kullanıcı silme gelince silinir.

---

## Faz 5 – Piyasalar, varlıklar, fiyat simülatörü

Prompt: `docs/prompts/06-piyasa-ve-simulator.md`. "Ligi bitirme" test adresi bu fazda değil, Faz 7'de (22 Ara kararı).

- [x] Prompt dokümanı (P-6.1 … P-6.8) kullanıcı onayladı ve commit'lendi
- [x] Piyasa, sektör ve varlık CRUD'u (Admin + Piyasa Yöneticisi), listeleme ve filtre (herkes)
- [x] `PriceSimulatorJob`: `simulator.enabled`, seed'li `Random`, fiyat sıfırın altına düşmez, `price_history`'ye dakikada bir yazılır
- [x] Piyasa saatleri (`Clock` ile), piyasa olayı, simülatörü durdurma/başlatma
- [x] `ITestSupportController`: fiyat ve saat ayarlama; sadece `@Profile({"test","ci"})`
- [x] Unit: simülatör kuralları (seed ile), piyasa açık/kapalı
- [x] Integration: CRUD yetkileri; test endpoint'i canlı profilinde yok

---

## Faz 6 – Emir ve portföy (çekirdek) #birlikte

Prompt: `docs/prompts/07-emir-ve-portfoy.md`. Lig portföyünün emir kuralları (FR-TRD-13, 14, 15, FR-LGE-18) bu fazda yazılır, Faz 7'de gerçek lig adresleriyle yeniden denenir.

- [x] Prompt dokümanı (P-7.1 … P-7.7) kullanıcı onayladı ve commit'lendi
- [x] `IOrderService`: alım/satım, komisyon, ortalama maliyet; tek transaction + optimistic locking
- [x] Portföy, pozisyonlar, işlem geçmişi, kâr/zarar; sahiplik kontrolü
- [x] Kapalı piyasa: emir kuyruğu, blokaj, iptal; `OrderQueueJob` ve `POST /api/test/orders/process-pending` (K10, NFR-TST-03)
- [x] Unit: yetersiz bakiye, fazla satış, komisyon, ortalama maliyet, 0/negatif miktar, kapalı piyasa. Beklenen değerler elle hesaplanır.
- [x] Integration: ortada hata olursa rollback, aynı anda iki satış, başkasının portföyüne erişim reddi, İzleyici emir veremez (403)
- [x] Push, yeşil pipeline ve canlı deneme (AC-7.24); ardından mobil oturuma verilecek prompt

**Bitti sayılır:** INV-01, 02, 03, 07, 08 testlerle korunuyor.

---

## Faz 7 – Ligler

Prompt: `docs/prompts/08-ligler.md`.

- [x] Prompt dokümanı (P-8.1 … P-8.7) kullanıcı onayladı ve commit'lendi
- [x] Lig oluşturma, davet koduyla katılma, üye çıkarma (OWNER), her üyeye ayrı portföy, izinli piyasalar
- [x] Sıralama (eşitlikte önce katılan önde); lig bitişi `@Scheduled` + kazanan + bildirim
- [x] Bekleyen emirlerin iptali: lig bitince (FR-TRD-24) ve üye ayrılınca (FR-LGE-23), blokajlarıyla birlikte (Faz 6'dan taşındı)
- [x] `ITestSupportController`'a ligi bitirme: `POST /api/test/leagues/{id}/finish` (FR-LGE-19, Faz 5'ten taşındı)
- [x] Unit: sıralama, lig durum kuralları
- [x] Integration: başlamış lige katılım yok, biten ligde emir yok, zamanlanmış bitiş
- [x] Push, yeşil pipeline ve canlı deneme (AC-8.18); ardından mobil oturuma verilecek prompt

**Bitti sayılır:** INV-04, 05, 06 testlerle korunuyor.

---

## Faz 8 – İzleme listesi, alarm, bildirim, duyuru, admin

Prompt: `docs/prompts/09-izleme-alarm-bildirim.md` ve `docs/prompts/10-duyuru-yonetim-rapor.md`. Sıra: P-9.1 → P-9.4, sonra P-10.1 → P-10.4; testler her adımla birlikte yazılır.

- [x] Prompt dokümanları (P-9.x, P-10.x) kullanıcı onayladı ve commit'lendi
- [x] İzleme listesi CRUD, fiyat alarmı (bir kez tetiklenir ve pasifleşir), bildirimler, duyurular
- [x] Admin: kullanıcı yönetimi (FR-USR-01…08), rol-yetki yönetimi (FR-ROLE-01…06), raporlar. Kullanıcı ekleme Faz 4'teki `IUserService.createUser`'ı kullanır
- [x] Integration: alarm tetiklenmesi, admin yetkileri. Faz 4'ten buraya kalanlar: yönetim endpoint'leri yetkisiz rolde 403 (FR-USR-08, FR-ROLE-06), Admin'in kendini kilitlemesi 422 (FR-USR-06, FR-ROLE-05), yetki ve rol değişikliği gerçek endpoint'lerle (FR-ROLE-04, FR-USR-04, NFR-SEC-08)
- [x] Push, yeşil pipeline ve canlı deneme (AC-9.14, AC-10.14; ilk Admin Neon'da sorguyla yapılır, S17); ardından mobil oturuma verilecek prompt

**Bitti sayılır:** tüm `/api/v1` endpoint'leri canlıda ve Swagger'da. API sözleşmesi bu noktadan sonra sadece genişler.

---

## Faz 9 – React arayüzü + Selenium E2E

- [x] Prompt dokümanı: `docs/prompts/11-react-arayuzu.md` (24 Ara onaylandı)
- [x] Prompt dokümanı: `docs/prompts/12-selenium-e2e.md` (26 Ara onaylandı)
- [x] `frontend/` iskeleti: Vite + React (JavaScript), react-router, grafik için Recharts; geliştirmede Vite proxy `/api` → `localhost:8080` (CORS gerekmez)
- [x] `frontend-maven-plugin`: Maven build'i React'i derleyip `static/` klasörüne koyar (P-11.4). `Dockerfile` değişmez, hazır jar'ı kopyalar (K8).
- [x] Sayfa yenileme için API dışı adresleri `index.html`'e yönlendiren ayar (`SpaConfig`, P-11.4)
- [x] Pipeline'ın Build aşaması React'i de derliyor (`-Dfrontend.install=ci`), jar yerelde denendi (P-11.4)
- [x] Ortak API katmanı: token ekleme, 401'de girişe yönlendirme. JWT `localStorage`'da tutulursa XSS riski raporda belirtilir.
	- [x] Sayfalar: giriş, kayıt, piyasalar, varlık detayı + emir, portföy, işlem geçmişi, liglerim, lig oluştur/katıl, lig detayı + sıralama, admin paneli
- [x] Backend: `GET /orders` için isteğe bağlı `status` süzgeci (FR-TRD-18, P-11.7) 🔗
- [x] Duyurular, profil, takip listesi, fiyat alarmı ve bildirim sayfaları (24 Ara kararı; takip, alarm ve bildirim yönetim sayfalarından sonra, API'leri hazır)
- [x] Rol bazlı menü ve butonlar (İzleyici "Al" butonunu görmez). Asıl kontrol yine backend'de.
- [x] Etkileşimli her elemana `data-testid`
- [x] E2E altyapısı: headless Chrome. Veri sonradan yüklendiği için her adımda `WebDriverWait` kullanılır. Test verisi API/SQL ile hazırlanır, fiyat test endpoint'iyle sabitlenir.
- [x] Senaryo: kayıt → giriş → lig oluştur → davet kodu
- [x] Senaryo: ikinci kullanıcı koduyla lige katılır
- [x] Senaryo: hisse al → portföyde görünür → bakiye düşer
- [x] Senaryo: fiyat değişir → sıralama güncellenir
- [x] Senaryo: İzleyici "Al" butonunu göremez
- [x] Push, yeşil pipeline ve canlı deneme (AC-11.16, AC-12.10); ardından mobil oturuma verilecek prompt 🔗

**Bitti sayılır:** pipeline'daki E2E aşaması gerçek testlerle yeşil.

---

## Faz 10 – AI test ajanı #birlikte

> [!important] Hocanın en çok baktığı aşama
> Tasarım ayrıca konuşulacak, sonuç `docs/ai-agent.md`'ye yazılacak.
>
> **Hatırlatma:** Bu faza gelince kod yazmadan önce aşağıdaki "Konuşulacaklar" listesi kullanıcıyla tek tek konuşulur. Özellikle şunlar: tool calling destekleyen LLM, framework, araç listesi, LLM'e ulaşılamazsa deploy durmalı mı, hocanın 6 maddesinin eşlemesi.

**Karar (K2): araç kullanan ajan.** LLM'e sadece "senaryo listesi yaz" denmez. Ajan uygulamayı kendisi kullanır, sonucu görür ve bir sonraki adımı buna göre seçer:

```
Gereksinimler + invariant'lar → LLM bir hedef seçer ("elde olandan fazla satmayı dene")
   → araç çağırır (girisYap, emirVer, portfoyOku, fiyatAyarla …)
   → API cevabını görür → Java invariant'ları denetler
   → LLM sonuca göre sonraki adımı seçer … (adım sınırına kadar)
   → ihlal varsa logu LLM yorumlar → rapor
```

- Ajan ayrı bir Java programıdır (`ai-agent/`) ve çalışan uygulamaya REST ile bağlanır.
- Araçlar ajanın "elleri"dir: her biri bir API çağrısıdır (her rolden giriş, emir ver/iptal et, portföy oku, lig kur/katıl/bitir, fiyat ayarla).
- **Hakem Java kodudur:** Her araç çağrısından sonra invariant'ları kod denetler. LLM yanılabilir, pipeline kararı deterministik kalır.
- Adım ve süre sınırı olur, böylece ajan sonsuza kadar dönmez.

**Konuşulacaklar:**
- [x] Hocanın 6 maddesi ajanın hangi parçasıyla karşılanıyor → eşleme tablosu `docs/ai-agent.md`'de
- [x] LLM: araç çağırmayı (tool calling) desteklemeli. Ücretsiz API mi, Ollama mı? → Ücretsiz API: Gemini Flash-Lite, yedek Groq (K12)
- [x] Framework: LangChain4j (`@Tool` desteği var), Spring AI ya da düz HTTP → LangChain4j, ajan döngüsü bizim kodumuz (K13)
- [x] Araç listesi ve her aracın döndürdüğü bilgi → 12 araç (K20)
- [x] Pipeline'ı ne durdurur? Sadece Java'nın bulduğu invariant ihlali mi? → Java'nın kesin bulguları (K14)
- [x] LLM'e ulaşılamazsa deploy engellensin mi? (S14) → Kademeli geçiş, sadece anahtar hatası durdurur (K15)
- [ ] Mobil oturuma bildir: yeni NFR-API-09, NFR-WEB-01, NFR-CI-09 ve NFR-CI-10; değişen NFR-SEC-02, NFR-CI-02, 05, 06 ve 07 🔗
- [x] Tekrarlanabilirlik: ajan her çalışmada farklı yol izler. → 10 sabit senaryo + serbest keşif, bütün adımlar rapora yazılır ve LLM olmadan yeniden çalıştırılabilir (K20)
- [x] Eksik test analizi: test adlarındaki `FR-...` numaraları gereksinimlerle karşılaştırılır → Tek başına yetmiyor (numaraların neredeyse hepsi testlerde var), kabul kriterleri ve mutasyon testi de kullanılır (K18)
- [x] Ajanın yazdığı testler nasıl kaydedilir → Java sınavından geçenler PR olur, kullanıcı birleştirir (K16)
- [x] Kırılan teste ajan ne yapar → Dört durumlu kural, E2E onarımı ilk sürümde (K17)
- [x] Adında gereksinim numarası olmayan 22 test metoduna numara ver (NFR-TST-07)
- [x] Demo: unit testlerin kaçırdığı bir hatayı bilerek ekleyip ajanın yakalaması → Hata PR ile gösterilir, PR'da deploy çalışmaz (`docs/ai-agent.md`)

**Görevler** (prompt'lar: `docs/prompts/13-ai-test-ajani.md`; süre yetmezse sondan kesilir):
- [x] Prompt dosyası onaylandı, NFR-CI-09 ve NFR-CI-10 `requirements.md`'ye eklendi 🔗
- [x] Ajan projesi ve API istemcisi (P-13.1)
- [x] Java hakemi: INV-01…06, INV-07 ve 08 senaryolarda (P-13.2)
- [x] On sabit senaryo (P-13.3)
- [x] LLM bağlantısı: Gemini → Groq → LLM'siz (P-13.4)
- [x] Ajan döngüsü ve 12 araç (P-13.5)
- [x] Eksik test analizi, log yorumu, rapor (P-13.6)
- [x] Pipeline'ın 5. aşaması #birlikte (P-13.7)
- [x] Pipeline süresi #birlikte (P-13.8)
- [x] Mutasyon testi ve test yazarı (P-13.9)
- [x] Test yazan iş ve PR #birlikte (P-13.10)
- [x] Kırılan test: ayırma ve onarım, unit ve integration (P-13.11)
- [x] E2E onarımı ve kırılan test işi #birlikte (P-13.12)
- [x] Demo hatası ve doküman kapanışı (P-13.13)
- [ ] Hatadan kalıcı teste, süre kalırsa (P-13.14)

---

## Faz 11 – Teslim ve demo

- [x] Kod kapsamı raporu: JaCoCo `pom.xml`'de, hoca istedi (NFR-CI-11, P-2.7)
- [ ] Kapsam raporu pipeline'da: özet sayfasında unit, integration, E2E ve toplam (P-2.8) #birlikte
- [ ] Demo verisi: her rolden kullanıcı, aktif bir lig, işlem geçmişi
- [ ] README: canlı adres, yerelde çalıştırma, pipeline şeması, rapor ekran görüntüleri
- [ ] Demo provası: sıra `docs/ai-agent.md` "Demo sırası"nda. Hazır örnekler PR #6 (ajanın yakaladığı hata) ve PR #7 (bozuk test), ikisi de birleştirilmez
- [ ] Yedek: Docker Compose ile yerelde tek komutla ayağa kalkma
- [ ] Ücretsiz sunucu uyumuş olabilir, demodan önce uygulamayı bir kez aç

**YDG şart kontrolü** ([[BorsaLig]] §20):
- [ ] Test sonuçları GitHub'da okunabilir rapor olarak
- [ ] `docs/requirements.md`, mobil ile aynı numaralar
- [ ] AI ajanı: senaryo üretme, çalıştırma, invariant kontrolü, eksik test analizi, log yorumlama
- [ ] AI raporu `$GITHUB_STEP_SUMMARY`'de
- [ ] Deploy doğrulaması commit karşılaştırmasıyla
- [ ] LLM erişim hatası için yeniden deneme ve açık hata mesajı
- [ ] Web arayüzünde yatırımcı akışı
