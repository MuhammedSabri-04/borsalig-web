# 02 – Pipeline ve deploy

> [!warning] Sonradan yazıldı (21 Ara 2026)
> Bu iş 18–20 Aralık'ta prompt dokümanı olmadan, kullanıcıyla adım adım (`CLAUDE.md` "Docker ve pipeline adımları birlikte") yapıldı. Aşağıdaki prompt'lar o günkü prompt'ların birebir kopyası değil: `docs/PLAN.md` Faz 1 görevlerinden, commit'lerden ve ortaya çıkan dosyalardan **geriye dönük yeniden yazıldı**. Gerçek sıra Git geçmişinde görünür.

**Amaç:** Push'tan canlıya kadar altı aşamalı pipeline'ı baştan uca çalışır hâle getirmek: bir aşama kırılırsa deploy olmaz, deploy olursa canlıdaki commit doğrulanır.

**Bağlam:** P-1 iskeleti (profiller, testlerin etiketle ayrılması). Barındırma K3 (Render), canlı veritabanı K4 (Neon), imajda hazır jar K8.

**Gereksinimler:** Faz 2'den önce yapıldı. Sonradan karşılık gelenler: NFR-CI-01…05, NFR-SEC-03 (actuator `health` ve `info` açık), NFR-TST-04.

**Referans dokümanlar:** `YDG.txt`, `BorsaLig.md` §17, `docs/PLAN.md` Faz 1 ve K3, K4, K8, `AGENTS.md` kesin kurallar

## Promptlar

### P-2.1 – Dockerfile #birlikte
```text
Hazır jar'ı kopyalayan tek aşamalı bir Dockerfile yaz (K8): eclipse-temurin:21-jre, root olmayan kullanıcı, target/borsalig.jar → app.jar, GIT_COMMIT build argümanı APP_COMMIT ortam değişkenine. Render ücretsiz planı 512 MB olduğu için heap container belleğinin yarısı. .dockerignore sadece jar'ı geçirsin (.env imaja giremesin). Her satırı bana açıkla.
```

### P-2.2 – Actuator ve güvenlik
```text
Actuator'da sadece health ve info açık olsun; info APP_COMMIT'i göstersin. SecurityConfig: health ve info girişsiz, diğer her adres varsayılan olarak giriş istesin. Bunu koruyan integration testi yaz (health UP ve ayrıntısız, info commit'i gösterir, diğer actuator adresleri ve izin verilmeyen adresler 401).
```

### P-2.3 – Test klasörleri ve etiket ayrımı
```text
Testleri unit/, integration/, e2e/ ve support/ paketlerine taşı. Surefire etiketle ayırsın (unit: etiketsiz, integration ve e2e etiketli). Hiç test bulunmazsa aşama kırılsın (-DfailIfNoTests=true), etiket yanlış yazılırsa pipeline boşuna yeşil yanmasın.
```

### P-2.4 – Pipeline iskeleti #birlikte
```text
.github/workflows/pipeline.yml: main'e push ve PR'da tetiklensin. Job'lar needs ile zincirlensin: 1 Build (jar bir kez üretilir, artifact olarak saklanır) → 2 Unit Test → 3 Integration Test (Testcontainers) → 4 E2E (yer tutucu) → 5 AI Agent (yer tutucu) → 6 Deploy. Unit ve integration için JUnit rapor action'ı. Adım adım ilerle, her aşamanın neyi doğruladığını açıkla.
```

### P-2.5 – Otomatik deploy ve canlı doğrulama #birlikte
```text
Deploy job'ı sadece main'e push'ta çalışsın: Build'in jar'ını indir (yeniden derleme yok), Docker imajını commit numarasıyla etiketle, GHCR'a GitHub'ın geçici token'ıyla yükle, Render deploy hook'uyla (DEPLOY_HOOK_URL secret) bu imajı yayınlat. Sonra canlı /actuator/info'daki commit GITHUB_SHA'ya eşit ve health UP olana kadar 15 saniyede bir, en fazla 15 dakika bekle; olmazsa job kırmızı olsun.
```

### P-2.6 – Kırılma provası
```text
Bir unit testi bilerek boz, push et ve pipeline'ın Unit Test'te durduğunu, sonraki aşamaların atlandığını, canlıdaki sürümün değişmediğini göster. Sonra testi düzelt.
```

### P-2.7 – Kod kapsamı raporu: JaCoCo
```text
Hoca testlerin kodun neresini çalıştırdığını görmek istiyor (NFR-CI-11). pom.xml'e jacoco-maven-plugin 0.8.16 ekle:
- prepare-agent (varsayılan aşaması initialize): test JVM'ine JaCoCo ajanını takar, kayıt target/jacoco.exec'e yazılır.
- report, kimliği "rapor", test aşamasına bağlı: her "mvnw test" sonunda target/site/jacoco/index.html güncellenir.
- merge, kimliği "birlestir", aşaması none (sadece adıyla çağrılır): target/kapsam/${kapsam.tur}/*.exec dosyalarını target/jacoco.exec'te birleştirir. kapsam.tur özelliğinin varsayılanı * (hepsi).
Kurallar:
- Surefire'a argLine yazma. JaCoCo argLine özelliğini kendisi doldurur. AI ajanı testleri "surefire:test" ile doğrudan çalıştırır, orada prepare-agent çalışmaz ve @{argLine} boş kalıp testi düşürür.
- mutasyon profiline jacoco.skip=true koy. PIT ${argLine} özelliğini okur, yoksa JaCoCo ajanı PIT'in JVM'ine de takılır.
- Hiçbir paket rapordan çıkarılmaz ve alt sınır (check) konmaz: rapor gösterir, build'i durdurmaz.
Her satırı bana açıkla. Yalnızca pom.xml'i değiştir.
```

### P-2.8 – Kapsam raporu pipeline'da #birlikte
```text
pipeline.yml'de her test parçası (unit, integration 1-2, e2e 1-2) target/jacoco.exec'i ayrı bir artifact olarak saklasın: kapsam-unit, kapsam-integration-1 … Adı test-raporlari-* ile başlamasın, o adları "AI - Kırılan Test" indirir. Saklama adımı continue-on-error.
Yeni iş "Kapsam Raporu", needs: e2e-test, 5a ve 5b ile aynı anda çalışır:
- Kayıtları target/kapsam altına indirir, kodu derler. Her kayıt artifact'inin adını taşıyan klasöre iner (kapsam-integration-1/jacoco.exec), test türü kapsam.tur ile seçilir (kapsam-integration-*).
- "jacoco:merge@birlestir jacoco:report@rapor" komutunu dört kez çalıştırır: unit, integration, e2e ve hepsi. Her birinin satır, dal ve metot yüzdesini jacoco.csv'den hesaplayıp çalışmanın özet sayfasına ($GITHUB_STEP_SUMMARY) tablo olarak yazar.
- Hepsinin HTML raporunu kapsam-raporu adıyla artifact olarak saklar.
- Logda "does not match" geçerse uyarı yazar: kayıt başka bir derlemeye aittir, yüzde eksik çıkar.
Deploy bu işi beklemez, işin hatası çalışmayı kırmızı yapmaz (continue-on-error). Yalnızca pipeline.yml'i değiştir.
```

## Kabul kriterleri

- **AC-2.1** (NFR-CI-02) Push sonrası altı aşama sırayla yeşil.
- **AC-2.2** (NFR-CI-03) Bozuk unit testte sonraki aşamalar atlanır, deploy olmaz.
- **AC-2.3** (NFR-CI-05) Canlı `/actuator/health` UP ve `/actuator/info`'daki commit, test edilen commit.
- **AC-2.4** (NFR-CI-04) Unit ve integration sonuçları GitHub'da rapor olarak görünür.
- **AC-2.5** (NFR-SEC-02) Canlı veritabanı şifresi pipeline'da yok.
- **AC-2.6** (NFR-CI-11) `./mvnw test "-DexcludedGroups=integration,e2e"` sonunda `target/site/jacoco/index.html` oluşur, test sayısı JaCoCo'dan öncekiyle aynıdır (341).
- **AC-2.7** (NFR-CI-11) Unit, integration ve E2E art arda çalışınca rapor üçünün toplamını gösterir. `controller.impl` paketi sadece unit ile %0'dır, integration eklenince yükselir.
- **AC-2.8** (NFR-CI-09) `-Pmutasyon` ile JaCoCo atlanır (`Skipping JaCoCo execution`), PIT'in yakaladığı bozma sayısı JaCoCo'dan öncekiyle aynıdır.
- **AC-2.9** (NFR-CI-11) Push sonrası çalışmanın özet sayfasında unit, integration, e2e ve toplam satırları görünür, `kapsam-raporu` indirilebilir. Deploy bu işi beklemez.

## Kapsam dışı

- E2E ve AI ajanı aşamalarının içi (Faz 9, 10), `JWT_SECRET_CI` ve `LLM_API_KEY` secret'ları (Faz 10)
- Kapsam raporunda (P-2.7, P-2.8): React kodu ve `ai-agent` projesi, kapsam için alt sınır, hangi satırı hangi tek testin çalıştırdığı (JaCoCo bunu kaydetmez, ayrım test türüne göredir)

## Çıktılar

`Dockerfile`, `.dockerignore`, `.github/workflows/pipeline.yml`, `config/SecurityConfig`, `application.yml` (actuator) · Test: `integration/config/SecurityConfigTest`

## Doğrulama

| Kontrol | Sonuç |
|---|---|
| Baştan sona yeşil çalışma | [Faz 1'in son çalışması](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/50650497920) |
| Kırılma provası | [Kırmızı çalışma](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/50650074952): 17 testten 1'i kırıldı, sonraki 4 aşama atlandı |
| P-2.7: unit testler (AC-2.6) | ✅ 1 Oca: 341/341, rapor oluştu. Satır %80,9, dal %88,4 |
| P-2.7: integration, iki parça aynı anda, geçici kopyada | ✅ 1 Oca: 240 + 187 = 427/427. Satır %97,8, dal %89,8 |
| P-2.7: E2E, iki parça aynı anda, geçici kopyada | ✅ 1 Oca: 15 + 17 = 32/32. Satır %70,0, dal %53,4 |
| P-2.7: beş kaydın birleşimi (AC-2.7) | ✅ 1 Oca: satır %98,9 (1291/1305), dal %97,7 (344/352), metot %99,0 (483/488). `controller.impl` unit ile %0, integration ile %100. `clean` yapmadan unit'in üstüne tek bir integration sınıfı çalıştırılınca rapor ikisinin toplamını gösterdi |
| P-2.7: PIT, eski ve yeni `pom.xml` yan yana (AC-2.8) | ✅ 1 Oca: ikisi de 483 bozma, 411 yakalandı, 1 süre aşımı, 71 kaçtı. `jacoco.skip` kapatılınca PIT'in gerçekten JaCoCo ajanını aldığı logda görüldü |
| P-2.8: "Kapsam Raporu" işinin komutları, workflow'dan okunup geçici kopyada | ✅ 2 Oca: beş kayıtla tablo ve HTML rapor oluştu, tablodaki toplam HTML'deki toplamla aynı. E2E kaydı yokken adım kırmızı oldu. Başka derlemeden gelen kayıtta uyarı çıktı. Yüzde hesabı Linux'ta (mawk) da 1 Ocak'taki tam ölçümün sayılarını verdi |
| P-2.8: GitHub'da (AC-2.9) | Push bekliyor |

**Yerelde ölçmeden önce `clean` gerekir.** JaCoCo sınıfı derlenmiş dosyanın parmak iziyle tanır. Kayıt ile `target/classes` farklı derlemelerdense logda `does not match` çıkar ve o sınıf çalışmamış sayılır. 1 Ocak'ta `NotificationControllerImpl` böyle eksik sayıldı, aynı derlemeyle ölçünce düzeldi.

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 20 Ara | P-2.1…2.4 (asıl metinleri kaydedilmedi) | Claude Code (model adı kaydedilmedi) | Dockerfile, actuator, test klasörleri, pipeline | Kaydedilmedi | `a527ac3` |
| 20 Ara | P-2.5 | Claude Code (model adı kaydedilmedi) | Otomatik deploy ve canlı doğrulama. İlk deploy'da GHCR'a yüklemede `denied` hatası, aşama tekrar çalıştırılınca geçti | — | `272a7f5` |
| 20 Ara | P-2.6 | Claude Code (model adı kaydedilmedi) | Kırılma provası ve geri alma | — | `80fc4d5`, `61d07bf` |
| 21 Ara | — | Claude Opus 5.5 (Claude Code, VS Code) | Bu dosya geriye dönük yazıldı | — | |
| 1 Oca | P-2.7, P-2.8 (doküman) | Claude Opus 5.6 (Claude Code) | NFR-CI-11, P-2.7, P-2.8 ve AC-2.6…2.9 yazıldı. Koddan önce projenin geçici bir kopyasında unit testlerle denendi: iki parçaya bölünüp birleştirilen kayıt, tek seferde çalışan takımla aynı sonucu verdi (1056 satır) | İstek hocadan, dosyayı kullanıcı onayladı | `ed945ad` |
| 1 Oca | P-2.7 | Claude Opus 5.6 (Claude Code) | `pom.xml`'e JaCoCo: ajan, rapor ve birleştirme; `mutasyon` profilinde kapalı | Yok. Prompt'a rapor adımının kimliği eklendi, AC-2.8'in ölçütü logdaki atlama satırı oldu | `2d014b0` |
| 2 Oca | P-2.8 | Claude Opus 5.6 (Claude Code) | `pipeline.yml`: beş JaCoCo kaydı saklanıyor, yeni "Kapsam Raporu" işi birleştirip özet sayfasına tablo yazıyor | Yok. Prompt'ta klasör adları artifact adlarına göre düzeltildi, `pom.xml`'de `kapsam.tur` açıklaması buna uyduruldu | |
