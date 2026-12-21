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

## Kabul kriterleri

- **AC-2.1** (NFR-CI-02) Push sonrası altı aşama sırayla yeşil.
- **AC-2.2** (NFR-CI-03) Bozuk unit testte sonraki aşamalar atlanır, deploy olmaz.
- **AC-2.3** (NFR-CI-05) Canlı `/actuator/health` UP ve `/actuator/info`'daki commit, test edilen commit.
- **AC-2.4** (NFR-CI-04) Unit ve integration sonuçları GitHub'da rapor olarak görünür.
- **AC-2.5** (NFR-SEC-02) Canlı veritabanı şifresi pipeline'da yok.

## Kapsam dışı

- E2E ve AI ajanı aşamalarının içi (Faz 9, 10), `JWT_SECRET_CI` ve `LLM_API_KEY` secret'ları (Faz 10)

## Çıktılar

`Dockerfile`, `.dockerignore`, `.github/workflows/pipeline.yml`, `config/SecurityConfig`, `application.yml` (actuator) · Test: `integration/config/SecurityConfigTest`

## Doğrulama

| Kontrol | Sonuç |
|---|---|
| Baştan sona yeşil çalışma | [Faz 1'in son çalışması](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/50650497920) |
| Kırılma provası | [Kırmızı çalışma](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/50650074952): 17 testten 1'i kırıldı, sonraki 4 aşama atlandı |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 20 Ara | P-2.1…2.4 (asıl metinleri kaydedilmedi) | Claude Code (model adı kaydedilmedi) | Dockerfile, actuator, test klasörleri, pipeline | Kaydedilmedi | `a527ac3` |
| 20 Ara | P-2.5 | Claude Code (model adı kaydedilmedi) | Otomatik deploy ve canlı doğrulama. İlk deploy'da GHCR'a yüklemede `denied` hatası, aşama tekrar çalıştırılınca geçti | — | `272a7f5` |
| 20 Ara | P-2.6 | Claude Code (model adı kaydedilmedi) | Kırılma provası ve geri alma | — | `80fc4d5`, `61d07bf` |
| 21 Ara | — | Claude Opus 5.5 (Claude Code, VS Code) | Bu dosya geriye dönük yazıldı | — | |
