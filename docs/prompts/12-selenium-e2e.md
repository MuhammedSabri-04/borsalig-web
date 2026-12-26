---
tags: [borsalig, ydg, pdd, prompts, selenium, e2e]
---

# 12 – Selenium E2E testleri

**Amaç:** Yatırımcının asıl yolculuğunu gerçek tarayıcıda baştan sona denemek: kayıt, giriş, lig kurma, davet koduyla katılma, hisse alma, sıralama. Testler pipeline'ın 4. aşamasında çalışır, biri kırılırsa deploy yapılmaz.

**Bağlam:** React sayfaları bitti (`11-react-arayuzu.md`, P-11.1…P-11.12), etkileşimli her elemanda `data-testid` var. Aynı kurallar unit ve integration testlerinde API düzeyinde denendi, burada sayfaların onlarla birlikte çalıştığı denenir. Selenium bağımlılığı `pom.xml`'de hazır (4.51.0, sürümü Boot yönetir). Pipeline'daki "4 - E2E Test" aşaması şu an yer tutucu.

**Gereksinimler:** FR-AUTH-01, 05, 06, 12, 15 · FR-LGE-01, 03, 11, 12, 13, 25 · FR-TRD-02, 17 · FR-PRT-01, 03, 04 · INV-08 · NFR-TST-01, 02, 04, 07, 08 · NFR-CI-02, 03, 04

**Referans dokümanlar:** `YDG.txt` "E2E" · `docs/requirements.md` (ilgili FR'ler) · `11-react-arayuzu.md` (sayfalar ve `data-testid` adları) · `AGENTS.md` "Test kuralları" · Ders örnekleri `selenium` ve `selenium1` (`TheInternetTest`, `ToDoTest`; repo dışında)

> [!note] Kullanıcının 26 Ara kararı
> Testler derste yazılan Selenium örneklerinin düzeninde yazılır.

## Ders örneği ve buradaki karşılığı

| Derste | Burada |
|---|---|
| `WebDriver driver`, `WebDriverWait wait`, `@BeforeEach setUp()`, `@AfterEach tearDown()` | Aynı. Üç test sınıfı kullandığı için ortak `E2ETest` sınıfında durur |
| `ChromeOptions`: `--headless=new`, `--window-size=1920,1080`, `--disable-gpu`, `--no-sandbox`, `--disable-dev-shm-usage` | Aynı |
| `wait.until(ExpectedConditions.visibilityOfElementLocated(...))`, 10 saniye | Aynı |
| `assertEquals`, `assertTrue` (JUnit) | Aynı |
| `addTodo(...)` gibi yardımcı metotlar | `register(...)`, `login(...)`, `createLeague(...)` |
| `input.clear()` + `sendKeys(...)` | Ctrl+A + `sendKeys(...)`. Denendi: `clear()` sonrasında React kutuya eski yazıyı geri koyuyor |
| `new Select(...).selectByVisibleText(...)` | Aynı, emrin portföyünü seçerken |
| `driver.get("https://the-internet...")`, `deneme.html` | Testin başlattığı uygulama: `http://localhost:<port>` |
| `By.id("todoInput")` | `[data-testid='order-quantity']`. Sayfadaki `id`'leri React üretir, değişebilir |
| `implicitlyWait(10 saniye)` | Yok. Selenium belgeleri iki bekleme türünün karıştırılmamasını söylüyor, "buton yok" kontrolü de her seferinde 10 saniye beklerdi |
| `slowMotion(...)`: `selenium`'da boş, `selenium1`'de `Thread.sleep` | Aynı adla var. Normalde boştur, sadece izleme modunda yavaşlatır (`Actions.pause`, NFR-TST-08) |
| Headless satırını açıp kapatmak | `-De2e.show=true`: Chrome görünür açılır, adımlar yavaşlar |

Bir testin görünüşü:

```java
@Test
@DisplayName("FR-TRD-02 / FR-PRT-03 alınan hisse portföyde görünür, nakit 100.000 → 98.998")
void alinanHissePortfoydeGorunur() {
	setPrice("THYAO", "100");
	login(createUser("Ali", RoleName.INVESTOR));

	click("nav-markets");
	click("instrument-row-THYAO");
	type("order-quantity", "10");
	click("order-submit");

	assertTrue(text("order-result").contains("10 adet THYAO aldın"));
	click("go-portfolio");
	assertEquals("10", text("holding-quantity-THYAO"));
	assertEquals("98.998,00 ₺", text("portfolio-cash"));
}
```

## Bu dosyadaki kararlar

"Denendi" yazanlar 26 Ara'da projenin dışında, geçici bir klasörde denendi (Windows, Chrome 159).

| Konu | Karar | Neden |
|---|---|---|
| Testin açtığı arayüz | Pipeline'da Build aşamasının jar'ından çıkarılıp `target/classes/static`'e konur, sonra testler çalışır | Test edilen arayüz canlıya giden arayüzle aynı dosyalardır ve React ikinci kez derlenmez (NFR-CI-02). Denendi: 46 dosyanın hepsi geliyor, `./mvnw test` onları silmiyor |
| Jar'dan çıkarma | `jar -xf`, `unzip` değil | Denendi: `unzip 'static/*'` Windows'ta alt klasörü (`assets`) sessizce atladı. `jar` JDK ile gelir |
| Arayüz yoksa | Test "Önce `package` çalıştır" mesajıyla kırılır, atlanmaz | Atlanan test yeşil görünür ve hiçbir şey denemez |
| Hazırlık ve doğrulama | Kullanıcı, saat ve fiyat test başında servislerle hazırlanır. Kullanıcının yaptığı her şey tarayıcıda yapılır, sonuç da ekrandan okunur | Test veritabanına bakarak geçerse sayfanın bozuk olduğu görülmez |
| İkinci kullanıcı | Aynı tarayıcıda çıkış yapılıp diğer kullanıcıyla girilir | Tek `driver` yeter, test ders örneği kadar sade kalır |
| Saat | Her test 21 Ara 2026 Pazartesi 10:00'da başlar | BIST açık, sonuç testin çalıştığı güne bağlı değil (NFR-TST-02). Sayfalar tarayıcının saatini kullanmıyor |
| Lig başladıktan sonra | Saat, kullanıcı çıkış yaptıktan sonra ileri alınır, yeniden girilir | Token bu saatle 24 saat geçerli (FR-AUTH-05). 22 Ara 11:00'de önceki günün 10:00 token'ı 401 alır |
| Tarih kutusu | Değer betikle yazılır: `value` + `input` olayı | Denendi: `22122026` tuşları Türkçe tarayıcıda 22 Aralık, İngilizcede 21 Şubat oldu. Pipeline'daki Chrome İngilizce |
| Kırılan testin kanıtı | `target/e2e/<Sınıf>-<metot>.png` ve yanında `.txt`: adres, tarayıcı konsolu | Pipeline'da ekranı kimse görmüyor. Dosyalar aşamanın çıktısı olarak indirilir |
| Çalışma sırası | Testler tek tek çalışır, paralel değil | Saat ve fiyatlar bütün uygulamada ortak |

## Promptlar

### P-12.1 – Altyapı ve oturum testleri

```text
src/test/java/com/muhammedsabri/support/E2ETest (abstract, diğer E2E sınıfları extend eder):
- @Tag("e2e"), @ActiveProfiles("test"), @Import(TestcontainersConfiguration.class),
  @SpringBootTest(classes = BorsaligWebApplication.class, webEnvironment = RANDOM_PORT).
- Alanlar ve düzen ders örneğindeki gibi: WebDriver driver, WebDriverWait wait (10 sn), @BeforeEach setUp(),
  @AfterEach tearDown() (driver null değilse quit). Aynı ChromeOptions. implicitlyWait yok.
- setUp: saat 2026-12-21T10:00 (MutableClock), Chrome açılır, ana adrese gidilir.
- Test sınıfı başlarken classpath'te /static/index.html aranır. Yoksa test şu mesajla kırılır:
  React arayüzü yok, önce ./mvnw package "-DskipTests" çalıştır.
- Tarayıcı yardımcıları, hepsi data-testid ile ve WebDriverWait ile:
  open(adres), click(testId), type(testId, metin): kutudaki eski metni silip yazar, text(testId): görünmesini bekler
  ve yazısını döner, waitForText(testId, metin): yazı istenen değere gelene kadar bekler, setDate(testId, gün),
  exists(testId): beklemeden var mı yok mu.
- Hazırlık yardımcıları: createUser(ad, rol) IUserService ile benzersiz e-postalı kullanıcı açar,
  setPrice(sembol, fiyat) IPriceService ile. login(kullanıcı) ve logout() tarayıcıda yapar.
- slowMotion(): normalde boş. -De2e.show=true verilirse Chrome headless açılmaz ve her adımdan önce Actions.pause ile
  1 saniye beklenir. Hiçbir test sonucu buna dayanmaz.
- Test kırılırsa tarayıcı kapanmadan ekran görüntüsü, adres ve konsol kayıtları target/e2e altına yazılır
  (AfterTestExecutionCallback).

src/test/java/com/muhammedsabri/e2e/AuthE2ETest:
1. FR-AUTH-06: yanlış şifreyle girişte login-error "E-posta veya şifre hatalı" yazar, giriş sayfasında kalınır, şifre
   kutusu boşalır. Aynı sayfada doğru şifre yazılınca ana sayfa açılır.
2. FR-AUTH-12 / FR-AUTH-15: girişli kullanıcı /piyasalar sayfasındayken tarayıcıyı yeniler, aynı sayfada ve oturumu
   açık kalır (current-user aynı ad). Çıkış yapınca giriş sayfası açılır. Adres çubuğuna /portfoy yazınca yine giriş
   sayfası gelir.

Yalnızca bu iki dosyayı üret. Ana kod ve sayfalar değişmez.
```

### P-12.2 – Lig senaryoları

```text
src/test/java/com/muhammedsabri/e2e/LeagueE2ETest. Ortak yardımcı createLeague(ad): Ligler → Lig oluştur, bakiye 50.000,
başlangıç 2026-12-22 10:00, bitiş 2026-12-28 18:00, bütün piyasalar seçili; davet kodunu döner.

1. FR-AUTH-01 / FR-LGE-01 / FR-LGE-11, kayıttan davet koduna:
   Giriş sayfasından "Kayıt ol" → ad, e-posta, şifre → giriş sayfası "Hesabın açıldı" yazar ve e-posta dolu gelir →
   şifre → ana sayfada kullanıcının adı ve kişisel portföyü 100.000,00 ₺ (FR-PRT-01) → lig oluşturulur → lig sayfasında
   adı, "Başlamadı" durumu, "1 üye" ve davet kodu. Kod 8 karakterdir, büyük harf ve rakamdan oluşur, 0 O 1 I L içermez.

2. FR-LGE-03, ikinci kullanıcı koduyla katılır:
   Ali lig kurar ve çıkış yapar. Zeynep girer, Ligler → Koduyla katıl → kodu yazar → ligin sayfası açılır, "2 üye"
   yazar. Portföy sayfasında bu ligin portföyünü seçince nakit 50.000,00 ₺.

3. FR-LGE-12 / FR-LGE-13 / FR-LGE-25, fiyat değişince sıralama değişir:
   THYAO 100. Ali lig kurar, Zeynep katılır, çıkış yapılır. Saat 2026-12-22T11:00. Ali girer, THYAO'nun sayfasında
   portföy olarak ligi seçer, 100 adet alır. Ligin sıralaması (elle hesap, BIST komisyonu 0,0020):
     tutar 10.000 + komisyon 20 → nakit 39.980; toplam 39.980 + 100 × 100 = 49.980,00
     1. Zeynep 50.000,00 (0,00)      2. Sen 49.980,00 (−20,00)
   Sayfa açıkken fiyat 101 yapılır ve sayfa yenilenmeden beklenir (sayfa 5 sn'de bir okur):
     toplam 39.980 + 100 × 101 = 50.080,00
     1. Sen 50.080,00 (+80,00)       2. Zeynep 50.000,00 (0,00)

Yalnızca bu dosyayı üret. Yardımcı eksikse E2ETest'e eklenir.
```

### P-12.3 – Alım ve İzleyici

```text
src/test/java/com/muhammedsabri/e2e/TradingE2ETest:

1. FR-TRD-02 / FR-PRT-03 / FR-PRT-04, alınan hisse portföyde görünür ve nakit düşer:
   THYAO 100, yeni yatırımcı, kişisel portföy 100.000. Piyasalar → THYAO → adet 10. Göndermeden önce kullanılabilir nakit
   100.000,00 ₺ ve yaklaşık tutar 1.000,00 ₺. Gönderince "10 adet THYAO aldın." → Portföye git. Elle hesap:
     tutar 1.000 + komisyon 1.000 × 0,0020 = 2 → nakit 98.998,00
     hisse değeri 10 × 100 = 1.000,00 · toplam 99.998,00 · Zarar −2,00 · THYAO 10 adet

2. FR-TRD-17 / INV-08, İzleyici emir veremez:
   İzleyici girer. Menüde Piyasalar var, Portföy ve Emirlerim yok. THYAO'nun sayfası açılır, fiyatı görünür. Fiyat
   göründükten SONRA emir formunun olmadığına bakılır (order-quantity, order-submit): sayfa yüklenmeden bakılsaydı
   test her zaman geçerdi. Adres çubuğuna /portfoy yazınca ana sayfa açılır.
   Aynı testid'lerin yatırımcıda var olduğunu 1. test gösterir.

Yalnızca bu dosyayı üret.
```

### P-12.4 – Pipeline aşaması #birlikte

```text
.github/workflows/pipeline.yml içindeki "4 - E2E Test (yer tutucu)" aşaması gerçek aşama olur. Küçük adımlarla yazılır,
her adım açıklanır:
1. checkout ve setup-java (Integration ile aynı).
2. borsalig-jar indirilir, arayüz jar'dan çıkarılıp target/classes/static'e konur (jar -xf). React derlenmez.
3. ./mvnw -B test -Dgroups=e2e -DfailIfNoTests=true. PostgreSQL'i Testcontainers açar, Chrome ubuntu-latest'te kurulu
   gelir.
4. Test raporu: Integration'daki adımın aynısı, adı "E2E Test Raporu".
5. Test kırılırsa target/e2e (ekran görüntüleri) aşamanın çıktısı olarak yüklenir.
Aşamanın adı "4 - E2E Test" olur. Yer tutucu uyarısı kalkar. Diğer aşamalar değişmez.

AGENTS.md "Komutlar" bölümüne izleme modu eklenir. PLAN.md, README izlenebilirlik satırları (11 ve 12) ve
hoca-sorulari.md güncellenir.
```

## Kabul kriterleri

- **AC-12.1** (FR-AUTH-06, 12, 15) Yanlış şifre mesajı görünür, yenilemede oturum ve sayfa korunur, çıkıştan sonra `/portfoy` giriş sayfasına döner.
- **AC-12.2** (FR-AUTH-01, FR-PRT-01, FR-LGE-01, 11) Yeni kullanıcı kayıttan davet koduna tek akışta ulaşır, ana sayfada 100.000,00 ₺ görür, kod 8 karakterdir.
- **AC-12.3** (FR-LGE-03) İkinci kullanıcı koduyla katılınca lig "2 üye" yazar, lig portföyünün nakdi 50.000,00 ₺.
- **AC-12.4** (FR-LGE-12, 13) Fiyat 100 → 101 olunca sayfa yenilenmeden Ali 2. sıradan 1. sıraya geçer, toplamı 50.080,00 ₺.
- **AC-12.5** (FR-TRD-02, FR-PRT-03, 04) Alımdan sonra nakit 98.998,00 ₺, toplam 99.998,00 ₺, THYAO 10 adet.
- **AC-12.6** (FR-TRD-17, INV-08) İzleyici fiyatı görür, emir formunu ve Portföy/Emirlerim menülerini görmez.
- **AC-12.7** (NFR-TST-08) E2E kodunda `Thread.sleep` ve `implicitlyWait` geçmez. Yerelde art arda üç koşu aynı sonucu verir.
- **AC-12.8** Arayüz derlenmemişken testler ne yapılacağını söyleyen mesajla kırılır, atlanmaz.
- **AC-12.9** Emir formu bilerek İzleyiciye açılınca AC-12.6'nın testi kırılır ve `target/e2e` altında ekran görüntüsü oluşur. Geri alınınca test yeşildir.
- **AC-12.10** (NFR-CI-02, 03, 04) Pipeline'ın 4. aşaması 7 testle yeşil, rapor okunur, aşamada React derlenmez.

## Kapsam dışı

- Kapalı piyasada kuyruğa giren emir, satış, iptal, alarm ve bildirim, yönetim sayfaları: kuralları integration testlerinde deneniyor. E2E yavaş olduğu için asıl yatırımcı akışıyla sınırlı.
- Yetki kontrolünün kendisi: butonu gizlemek güvenlik değildir, 403 integration testlerinde denenir (NFR-SEC-05).
- Firefox, Safari ve telefon genişliği. Flutter uygulaması.
- Ekran görüntüsü karşılaştırması ve testleri paralel çalıştırma.

## Çıktılar

`support/E2ETest`, `e2e/AuthE2ETest` (2 test), `e2e/LeagueE2ETest` (3 test), `e2e/TradingE2ETest` (2 test), `.github/workflows/pipeline.yml`, `AGENTS.md`.

**Mobil etkisi 🔗:** Yok. API değişmez.

## Doğrulama

Yerelde Docker Desktop ve Chrome açık olmalı. `package`, `target/borsalig.jar`'ı yeniden yazar: uygulama o jar'dan çalışıyorsa önce kapatılır.

| Komut | Sonuç |
|---|---|
| `./mvnw package "-DskipTests"` | |
| `./mvnw test "-Dgroups=e2e"` | |
| `./mvnw test "-Dgroups=e2e" "-De2e.show=true"` (izleme modu) | |
| Pipeline, 4. aşama | |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 26 Ara | P-12.1 | Claude Opus 5.6 (Claude Code, VS Code) | `E2ETest` (Chrome, beklemeler, test verisi, izleme modu, kırılan testin ekran görüntüsü) ve `AuthE2ETest` (2 test). Denendi: iki koşuda da yeşil; izleme modunda yeşil; arayüz yokken "React arayüzü yok, önce ./mvnw package…" mesajıyla kırılıyor; bilerek kırılan testte `target/e2e` altında `.png` ve konsol kaydını içeren `.txt` oluştu | Yok | |
