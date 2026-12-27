---
tags: [borsalig, ydg, pdd, prompts, selenium, e2e]
---

# 12 – Selenium E2E testleri

**Amaç:** Yatırımcının asıl yolculuğunu gerçek tarayıcıda baştan sona denemek: kayıt, giriş, lig kurma, davet koduyla katılma, hisse alma, sıralama. Testler pipeline'ın 4. aşamasında çalışır, biri kırılırsa deploy yapılmaz.

**Bağlam:** React sayfaları bitti (`11-react-arayuzu.md`, P-11.1…P-11.12), etkileşimli her elemanda `data-testid` var. Aynı kurallar unit ve integration testlerinde API düzeyinde denendi, burada sayfaların onlarla birlikte çalıştığı denenir. Selenium bağımlılığı `pom.xml`'de hazır (4.51.0, sürümü Boot yönetir). Pipeline'daki "4 - E2E Test" aşaması şu an yer tutucu.

**Gereksinimler:** FR-AUTH-01, 03, 04, 05, 06, 07, 10, 12…15 · FR-LGE-01, 03…07, 09, 11…13, 15, 16, 21, 22, 25 · FR-TRD-01, 02, 05, 06, 10, 17, 20, 22, 25 · FR-PRT-01, 03, 04, 05 · FR-MKT-03, 04, 10 · FR-WCH-01, 05, 06 · FR-ALR-01, 02, 03 · FR-NTF-03…06 · FR-MKT-13 · FR-RPT-04 · FR-USR-03, 05, 08 · FR-ROLE-03, 04, 06 · FR-ANN-01, 02 · INV-08 · NFR-TST-01, 02, 04, 07, 08 · NFR-CI-02, 03, 04

**Referans dokümanlar:** `YDG.txt` "E2E" · `docs/requirements.md` (ilgili FR'ler) · `11-react-arayuzu.md` (sayfalar ve `data-testid` adları) · `AGENTS.md` "Test kuralları" · Ders örnekleri `selenium` ve `selenium1` (`TheInternetTest`, `ToDoTest`; repo dışında)

> [!note] Kullanıcının 26 Ara kararı
> Testler derste yazılan Selenium örneklerinin düzeninde yazılır.
> Senaryolar çoğaltılır: ilk plandaki 7 test, beş sınıfta 32 teste çıktı.

## Ders örneği ve buradaki karşılığı

| Derste | Burada |
|---|---|
| `WebDriver driver`, `WebDriverWait wait`, `@BeforeEach setUp()`, `@AfterEach tearDown()` | Aynı. Bütün test sınıfları kullandığı için ortak `E2ETest` sınıfında durur |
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
| Açılır seçim kutusu | Seçmeden önce aranan seçenek beklenir | Kutu, seçenekleri API'den gelmeden görünüyor. Hemen seçen test bazen geçer bazen kırılırdı |
| Tarih kutusu | Değer betikle yazılır: `value` + `input` olayı | Denendi: `22122026` tuşları Türkçe tarayıcıda 22 Aralık, İngilizcede 21 Şubat oldu. Pipeline'daki Chrome İngilizce |
| Kırılan testin kanıtı | `target/e2e/<Sınıf>-<metot>.png` ve yanında `.txt`: adres, tarayıcı konsolu | Pipeline'da ekranı kimse görmüyor. Dosyalar aşamanın çıktısı olarak indirilir |
| Çalışma sırası | Testler tek tek çalışır, paralel değil | Saat ve fiyatlar bütün uygulamada ortak |

## Promptlar

Yapılış sırası: P-12.1, P-12.2, P-12.3, P-12.5, P-12.6, en son P-12.4 (pipeline).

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
  select(testId, seçenek): seçeneğin yüklenmesini bekler, exists(testId): beklemeden var mı yok mu.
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
3. FR-AUTH-04: kayıt formu boş ad, "ali" e-postası ve 7 karakterlik şifreyle gönderilir. Üç alanın altında da kendi
   hatası yazar, kayıt sayfasında kalınır. Düzeltilince kayıt olur.
4. FR-AUTH-03: kayıtlı e-posta büyük harfle yazılıp kayıt olunmaya çalışılır, hata e-posta kutusunun altında çıkar.
5. FR-AUTH-10: girişten 24 saat 1 saniye sonra (saat testte ileri alınır) başka sayfaya geçince giriş sayfası açılır ve
   "Oturumun sona erdi, yeniden giriş yap" yazar. Yeniden girilebilir.
6. FR-AUTH-13: profilde ad değişince menüdeki ad da değişir, sayfa yenilenince yeni ad kalır.
7. FR-AUTH-14: profilde eski şifre yanlış yazılınca hata eski şifre kutusunun altında çıkar ve oturum açık kalır. Doğru
   yazılınca şifre değişir. Çıkıştan sonra eski şifreyle girilemez, yenisiyle girilir.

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
   yazar. Portföy sayfasında "<lig adı> (Başlamadı)" seçilince nakit 50.000,00 ₺.

3. FR-LGE-12 / FR-LGE-13 / FR-LGE-25, fiyat değişince sıralama değişir:
   THYAO 100. Ali lig kurar, Zeynep katılır, çıkış yapılır. Saat 2026-12-22T11:00. Ali girer, THYAO'nun sayfasında
   portföy olarak ligi seçer, 100 adet alır. Ligin sıralaması (elle hesap, BIST komisyonu 0,0020):
     tutar 10.000 + komisyon 20 → nakit 39.980; toplam 39.980 + 100 × 100 = 49.980,00
     1. Zeynep 50.000,00 (0,00)      2. Sen 49.980,00 (−20,00)
   Sayfa açıkken fiyat 101 yapılır ve sayfa yenilenmeden beklenir (sayfa 5 sn'de bir okur):
     toplam 39.980 + 100 × 101 = 50.080,00
     1. Sen 50.080,00 (+80,00)       2. Zeynep 50.000,00 (0,00)

4. FR-LGE-04 / FR-LGE-06, kodla katılmanın reddi:
   Ali kendi liginin koduyla katılmaya çalışır, pencerede "Zaten bu ligin üyesisiniz" yazar ve pencere açık kalır. Aynı
   pencerede hiçbir lige ait olmayan bir kod dener, "bulunamadı" mesajı görünür. Lig 1 üyeli kalır.

5. FR-LGE-05, başlamış lige katılınamaz:
   Ali lig kurar. Saat 2026-12-22T11:00. Zeynep koduyla katılmaya çalışır, ligin başladığını söyleyen mesajı görür ve
   Ligler sayfasında kendi ligi yoktur.

6. FR-LGE-07 / FR-LGE-21, kurucu ligi düzenler ve siler:
   Lig adı değişir, lig sayfasında yeni ad görünür, başlangıç bakiyesi kutusu değiştirilemez (readonly). Ligi sil → önce
   Vazgeç, lig durur. Yeniden Ligi sil → onay → Ligler sayfası açılır, lig listede yoktur.

7. FR-LGE-09, kurucu üye çıkarır:
   Zeynep katılmıştır. Ali onu çıkarır → "1 üye" ve davet kodu değişir. Zeynep eski kodla giremez, yeni kodla girer.

8. FR-LGE-22, üye başlamamış ligden ayrılır:
   Zeynep katılır, Ligden ayrıl → onay → "1 üye" olur ve davet kodu artık ona görünmez.

9. FR-LGE-15 / FR-LGE-16 / FR-NTF-05, biten ligin kazananı:
   THYAO 100. Ali lig portföyüyle 100 adet alır (3. senaryodaki gibi), fiyat 110 olur: 39.980 + 11.000 = 50.980,00.
   Saat 2026-12-28T18:00, bitiş görevi çalıştırılır (ILeagueService.finish). Zeynep girer: bildirim rozeti 1, lig "Bitti",
   kazanan Ali, 50.980,00. Fiyat 50 yapılır ve sayfa yenilenir: sıralama ve kazanan aynı kalır.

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
   göründükten SONRA fiyat 101 yapılır, yeni fiyat ekrana gelince "Emir ver" bölümünün ve formun olmadığına bakılır
   (order-quantity, order-submit): form fiyattan sonra yüklendiği için hemen bakılsaydı test her zaman geçerdi.
   Adres çubuğuna /portfoy yazınca "Bu sayfaya erişim yetkin yok" yazar ve ana sayfa açılır.
   Aynı bölümün yatırımcıda var olduğunu 1. test gösterir.

3. FR-TRD-01, yetersiz bakiye:
   THYAO 100, 1.000 adet: 100.000 + komisyon 200 = 100.200 > 100.000. Formda "Yetersiz bakiye" mesajı çıkar.
   Emirlerim'de emir "Reddedildi" görünür, portföyde nakit 100.000,00 kalır.

4. FR-TRD-05 / FR-TRD-06, hepsini satma:
   10 adet 100'den alınır (nakit 98.998,00). Fiyat 110. Sat → Tümünü sat → gönder: 1.100 − komisyon 2,20 = 1.097,80
   → nakit 100.095,80. THYAO portföyde görünmez.

5. FR-TRD-10 / FR-TRD-20 / FR-TRD-25 / FR-NTF-06, kapalı piyasada kuyruk:
   Saat 09:00, THYAO 100, 10 adet: "Emrin kuyruğa alındı". Portföyde bloke 1.002,00, kullanılabilir 98.998,00, nakit
   100.000,00. Saat 10:00, fiyat 98, kuyruk işletilir (IOrderQueueService.processPending): 980 + komisyon 1,96
   → nakit 99.018,04, bloke 0,00, THYAO 10 adet. Sayfa yenilenince bildirim rozeti 1 (rozet 30 sn'de bir okunur).

6. FR-TRD-22, bekleyen emrin iptali:
   Saat 09:00'da verilen emir Emirlerim'de iptal edilir → "İptal edildi", bloke 0,00, kullanılabilir 100.000,00.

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

### P-12.5 – Piyasalar, takip listesi ve alarm

```text
src/test/java/com/muhammedsabri/e2e/MarketE2ETest:

1. FR-MKT-03: Piyasalar'da "thy" aranınca THYAO görünür, GARAN görünmez. Sayfa yenilenince arama kutusu ve sonuç aynı
   kalır. Arama dururken NASDAQ seçilince "Aramana uyan varlık yok" yazar, "Süzgeçleri temizle" ile GARAN geri gelir.
2. FR-MKT-04: THYAO'nun sayfası açıkken fiyat 312,50 yapılır, sayfa yenilenmeden yeni fiyat yazar.
3. FR-WCH-01 / FR-WCH-05 / FR-WCH-06: varlık sayfasından yeni bir takip listesi kurulup THYAO eklenir. Takip
   ettiklerim'de listede görünür, sayfa yenilenince de durur. Çıkarılınca "Boş liste" yazar.
4. FR-ALR-01 / FR-ALR-02 / FR-ALR-03 / FR-NTF-03 / FR-NTF-04: THYAO 100 iken hedefi 110 olan "üstüne çıkınca" alarmı
   kurulur. Fiyat 109,99 olunca alarm hâlâ "Aktif". Fiyat 110 olunca Fiyat alarmları sayfası yenilenmeden "Tetiklendi"
   yazar. Bildirimler açılınca rozet 1 ve THYAO'nun bildirimi görünür (rozet kendiliğinden 30 sn'de bir okunur, sayfa
   açılınca hemen). Tümünü okundu yap → rozet kalkar.

Yalnızca bu dosyayı üret.
```

### P-12.6 – Yönetim senaryoları

```text
src/test/java/com/muhammedsabri/e2e/AdminE2ETest:

1. FR-USR-03: Admin, Piyasa Yöneticisi rolünde kullanıcı ekler. O kullanıcı girer, menüde Piyasa yönetimi var,
   Kullanıcılar yok.
2. FR-USR-05 / FR-AUTH-07: Admin kullanıcıyı pasifleştirir. Kullanıcı doğru şifreyle giremez, "Hesabınız pasif" yazar.
   Admin yeniden aktifleştirir, kullanıcı girer.
3. FR-ROLE-03 / FR-ROLE-04: Admin, İzleyici rolünden LEAGUE_READ yetkisini kaldırır. İzleyici'nin menüsünde Ligler
   görünmez. İzleyici girişliyken yetki geri verilir (IRoleService), sayfa yenilenince Ligler yeniden giriş yapmadan
   gelir. Rol bütün testlerde ortak olduğu için yetki test sonunda (kırılsa da) geri verilir.
4. FR-ANN-01 / FR-ANN-02: Piyasa Yöneticisi duyuru yayınlar, yatırımcı onu ana sayfada görür.
5. FR-MKT-10: Piyasa Yöneticisi varlık ekler, yatırımcı Piyasalar'da arayıp bulur ve fiyatını görür.
6. FR-USR-08 / FR-ROLE-06 / FR-MKT-13 / FR-RPT-04: yatırımcının menüsünde yönetim öğeleri yoktur. Dört yönetim adresi
   de (/yonetim/kullanicilar, roller, piyasa, raporlar) "Bu sayfaya erişim yetkin yok" deyip ana sayfaya döner.

Yalnızca bu dosyayı üret.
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
- **AC-12.10** (NFR-CI-02, 03, 04) Pipeline'ın 4. aşaması 32 testle yeşil, rapor okunur, aşamada React derlenmez.

- **AC-12.11** (FR-AUTH-03, 04, 10, 13, 14) Kayıt hataları kendi kutusunun altında görünür, süresi dolan oturum nedenini söyleyerek kapanır, ad ve şifre değişikliği tarayıcıda uçtan uca çalışır.
- **AC-12.12** (FR-LGE-04…07, 09, 21, 22) Geçersiz, tekrarlanan ve geç katılma reddedilir; düzenleme, silme, üye çıkarma ve ayrılma sonrası sayfa yeni durumu gösterir.
- **AC-12.13** (FR-LGE-15, 16) Biten ligde kazanan Ali, 50.980,00 ₺. Fiyat sonradan 50'ye düşse de sıralama değişmez.
- **AC-12.14** (FR-TRD-01, 05, 06, 10, 20, 22) Red, satış, kuyruk ve iptal sonrası nakit elle hesapla aynıdır: 100.000,00 · 100.095,80 · 99.018,04 · 100.000,00.
- **AC-12.15** (FR-MKT-03, 04, FR-WCH-05, FR-ALR-02, FR-NTF-03) Arama yenilemede korunur. Fiyat ve alarmın durumu sayfa yenilenmeden değişir, alarmın bildirimi rozette görünür ve okununca kalkar.
- **AC-12.16** (FR-USR-03, 05, 08, FR-ROLE-04, FR-ANN-02, FR-MKT-10) Yöneticinin yaptığı değişikliği diğer kullanıcı kendi ekranında görür.

## Kapsam dışı

- Sayfaların bütün ayrıntıları (sayfalama, sıralama, rapor sayıları, piyasa olayı, ortalama maliyet): kuralları unit ve integration testlerinde deneniyor. E2E yavaş olduğu için her modülün asıl akışı denenir.
- Yetki kontrolünün kendisi: butonu gizlemek güvenlik değildir, 403 integration testlerinde denenir (NFR-SEC-05).
- Firefox, Safari ve telefon genişliği. Flutter uygulaması.
- Ekran görüntüsü karşılaştırması ve testleri paralel çalıştırma.

## Çıktılar

`support/E2ETest`, `e2e/AuthE2ETest` (7 test), `e2e/LeagueE2ETest` (9), `e2e/TradingE2ETest` (6), `e2e/MarketE2ETest` (4), `e2e/AdminE2ETest` (6), `.github/workflows/pipeline.yml`, `AGENTS.md`.

**Mobil etkisi 🔗:** Yok. API değişmez.

## Doğrulama

Yerelde Docker Desktop ve Chrome açık olmalı. `package`, `target/borsalig.jar`'ı yeniden yazar: uygulama o jar'dan çalışıyorsa önce kapatılır.

| Komut | Sonuç |
|---|---|
| `./mvnw package "-DskipTests"` | 26 Ara: başarılı, `target/classes/static` altında 49 dosya |
| `./mvnw test "-Dgroups=e2e"` | 26 Ara: arka arkaya üç koşuda 32/32, koşu 3 dk 41 sn – 3 dk 49 sn (AC-12.7). Temiz kopyada, UTC saat ve İngilizce dille de 32/32 |
| `./mvnw test "-Dgroups=e2e" "-De2e.show=true"` (izleme modu) | 26 Ara: ilk iki testle denendi, Chrome görünür açıldı ve testler geçti |
| Pipeline, 4. aşama (AC-12.10, push sonrası) | ✅ 26 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51946456772) yeşil (AI Agent aşaması yer tutucu). 32/32 test, testler 185 sn, aşama 3 dk 17 sn. Sayfalar jar'dan alındı, React derlenmedi |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 26 Ara | P-12.1 | Claude Opus 5.6 (Claude Code, VS Code) | `E2ETest` (Chrome, beklemeler, test verisi, izleme modu, kırılan testin ekran görüntüsü) ve `AuthE2ETest` (2 test). Denendi: iki koşuda da yeşil; izleme modunda yeşil; arayüz yokken "React arayüzü yok, önce ./mvnw package…" mesajıyla kırılıyor; bilerek kırılan testte `target/e2e` altında `.png` ve konsol kaydını içeren `.txt` oluştu | Yok | `2e4d1a6` |
| 26 Ara | P-12.1, P-12.2 | Claude Opus 5.6 (Claude Code, VS Code) | Senaryolar 7'den 32'ye çıkarıldı. `AuthE2ETest` 7 teste büyüdü (kayıt hataları, kayıtlı e-posta, süresi dolan oturum, ad ve şifre değiştirme), `LeagueE2ETest` 9 testle eklendi. Denendi: arka arkaya iki koşuda 16/16, koşu yaklaşık 2 dakika. İlk koşuda 1 test kırıldı, neden testteydi: lig portföyünün seçeneği "(Başlamadı)" ile yazılıyor ve seçenekler kutudan sonra yükleniyor; `select` yardımcısı eklendi | Yok | `891ccfa` |
| 26 Ara | P-12.3 | Claude Opus 5.6 (Claude Code, VS Code) | `TradingE2ETest` (6 test): alım, satış, yetersiz bakiye, kapalı piyasada kuyruk, iptal, İzleyici. Denendi: bütün E2E testleri 22/22, koşu 2 dk 43 sn. AC-12.9: emir bölümü bilerek İzleyici'ye açılınca test kırıldı ve ekran görüntüsü oluştu, geri alınınca geçti. İlk koşuda 2 test kırıldı, ikisinin nedeni de testteydi: liste sayfasındaki fiyat okunuyordu (`openInstrument` artık varlığın sayfasını bekliyor), bildirim rozeti 30 sn'de bir okunuyor (test sayfayı yeniliyor) | Yok | `1949fb6` |
| 26 Ara | P-12.5 | Claude Opus 5.6 (Claude Code, VS Code) | `MarketE2ETest` (4 test): arama ve süzgeç, canlı fiyat, takip listesi, alarm ve bildirimi. Denendi: 4 test ilk koşuda geçti; sayfaların kendini yenilemesi bilerek kapatılınca canlı fiyat ve alarm testleri kırıldı, geri alınınca bütün E2E testleri 26/26 | Yok. Prompt'taki iki cümle sayfaların gerçek davranışına göre düzeltildi ("Süzgeçleri temizle" sadece sonuç boşken çıkar, rozet 30 sn'de bir okunur) | `2b671ad` |
| 26 Ara | P-12.6 | Claude Opus 5.6 (Claude Code, VS Code) | `AdminE2ETest` (6 test): kullanıcı ekleme, pasifleştirme, rol yetkisi, duyuru, yeni varlık, yetkisiz erişim. Denendi: 6 test ilk koşuda geçti; "Kullanıcılar" menüsü bilerek herkese açılınca kullanıcı ekleme ve yetkisiz erişim testleri kırıldı, geri alınınca 32 testin hepsi arka arkaya üç koşuda geçti | Yok | `0783dc0` |
| 26 Ara | P-12.4 | Claude Opus 5.6 (Claude Code, VS Code) | Pipeline'ın 4. aşaması dört adımda, birlikte yazıldı: Java kurulumu, sayfaların Build'in jar'ından alınması, 32 test, rapor ve kırılan testin ekran görüntüsü. Temiz kopyalarda denendi: sayfalar çıkarılmadan test "React arayüzü yok" diye kırıldı; çıkarılınca UTC saat ve İngilizce dille 32/32; var olmayan etiketle koşu kırıldı; bilerek bozulan testin raporu ve ekran görüntüsü beklenen klasörlerde oluştu. GitHub'daki ilk koşu push'tan sonra (AC-12.10) | Yok | `70ad4ee` |
