---
tags: [borsalig, ydg, sunum]
---

# Hoca sorarsa – YDG sunum çalışması

Her soruda önce söylenecek kısa cevap, gerekirse altında "Detay" var. Detay, hoca üstelerse diye.

**Kapsam:** Faz 1 (Docker, pipeline, deploy), Faz 2 (gereksinimler, PDD), Faz 3 (veri modeli), Faz 4 (giriş ve yetki), Faz 5 (piyasalar ve fiyat simülatörü), Faz 6 (emir ve portföy), Faz 7 (ligler), Faz 8 (izleme listesi, alarm, bildirim, yönetim), Faz 9 (React arayüzü, Selenium) ve Faz 10 (AI test ajanı). Son güncelleme: 31 Aralık 2026.

> [!note] Faz 2'de kod yazılmadı
> Faz 2'nin cevapları **kararları ve dokümanı** anlatır. Test saati Faz 5'te, kuyruk ve blokaj Faz 6'da, ligler Faz 7'de, alarmlar ve yönetim Faz 8'de kodlandı. Web arayüzü Faz 9'da, AI ajanı Faz 10'da kodlandı. Hoca "çalışıyor mu?" derse hepsi için cevap "evet".

## Önce bunları bil

```
push → 1 Build → 2 Unit Test → 3 Integration Test → 4 E2E → 5 AI Agent → 6 Deploy → canlı doğrulama
```

- 4'te 32 Selenium testi çalışıyor (Faz 9).
- 5 iki parça: 5a uygulamayı deneyip hata arıyor ve deploy'u durdurabiliyor. 5b eksik testleri yazıyor, deploy'u durdurmuyor.
- Test kırılırsa "AI - Kırılan Test" işi başlıyor, nedenini yazıyor ve gerekiyorsa testi onarıyor.
- Toplam süre 12-13 dakika.
- Canlı adres: https://borsalig.onrender.com/actuator/health
- **Demodan en az 10 dakika önce canlı adresi aç.** Uygulama 15 dakika kullanılmazsa uyuyor, uyanması yaklaşık 2 dakika sürüyor.

### Gösterilecek ekranlar

| Ne | Nerede |
|---|---|
| Baştan sona yeşil pipeline | [28 Aralık çalışması](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/52179004841), 13 dk 13 sn |
| Testlerin kaçırdığı, ajanın yakaladığı hata | [PR #6](https://github.com/MuhammedSabri-04/borsalig-web/pull/6) ve [çalışması](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/52180889874) |
| Bozulan test ve ajanın açıklaması | [PR #7](https://github.com/MuhammedSabri-04/borsalig-web/pull/7) ve [çalışması](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/52180950725) |
| Ajanın onardığı test | [PR #4](https://github.com/MuhammedSabri-04/borsalig-web/pull/4) |
| Ajanın yazdığı testler | [PR #3](https://github.com/MuhammedSabri-04/borsalig-web/pull/3) |
| Web arayüzü | https://borsalig.onrender.com |
| Test kırılınca duran pipeline | [Kırılma provası](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/50650074952) |
| Canlıda hangi sürüm var | https://borsalig.onrender.com/actuator/info |
| Swagger: Authorize'dan önce 401, sonra 200 | https://borsalig.onrender.com/swagger-ui |
| Selenium'un sayfalarda gezmesi | Yerelde izleme modu, komutu "Testi bize gösterir misiniz?" cevabında |

---

## Pipeline

### Bir aşama kırılınca pipeline nasıl duruyor?
"Maven hata koduyla bitiyor, o job kırmızı oluyor. Sonraki job `needs` ile ona bağlı olduğu için hiç başlamıyor."

### Test kırılırsa canlıya ne olur?
"Bunu denedik: bir unit testi bilerek bozduk. Sonraki dört aşama atlandı, canlıdaki sürüm değişmedi."

Detay: 17 testten 16'sı geçti, 1'i kırıldı. Bozuk commit'in Docker imajı hiç üretilmedi. Kırmızı çalışmayı göster.

### Neden önce unit, sonra integration, sonra E2E?
"Hızlıdan yavaşa gidiyoruz. Basit bir hata, yavaş testler hiç başlamadan unit testte yakalanıyor."

### Testlerin gerçekten çalıştığını nereden biliyorsunuz?
"Hiç test bulunmazsa aşama kırılıyor. Ayrıca rapor kaç testin çalıştığını gösteriyor."

Detay: Maven normalde 0 test çalışsa da başarılı sayıyor. Etiketi yanlış yazsak pipeline boşuna yeşil yanardı. Bunu `-DfailIfNoTests=true` engelliyor.

### Unit, integration ve E2E testleri nasıl ayrılıyor?
"JUnit etiketleriyle. Integration testlerinde `@Tag("integration")`, E2E testlerinde `@Tag("e2e")` var, unit testler etiketsiz. Her aşama Maven'a hangi etiketi çalıştıracağını söylüyor."

Detay: Klasörler (`unit/`, `integration/`, `e2e/`) sadece düzen için, pipeline klasöre değil etikete bakıyor.

### Pipeline'da hata olunca ne yapıyorsunuz?
"Kırmızı job'ı, içinde kırmızı adımı açıp logun sonunu okuyoruz. Hangi aşamada kırıldığı, sorunun yerini baştan daraltıyor."

### Hiç gerçek bir sorun yaşadınız mı?
"Evet, ilk deploy'da imajı GitHub'ın imaj deposuna yüklerken `denied` hatası aldık. Testler geçmişti, sadece yükleme adımı kırılmıştı. Paketin izinlerini kontrol ettik, doğruydu. Aşamayı tekrar çalıştırınca geçti ve bir daha olmadı."

Detay: En olası neden, paket ilk kez oluşurken yazma yetkisinin henüz yerine oturmamış olması. Kesin kanıtımız yok, öyle söyle.

---

## Docker

### İmaj ile container arasındaki fark ne?
"İmaj değişmeyen paket: Java ve bizim jar. Container o imajın çalışan hâli."

### Dockerfile neden çok aşamalı değil?
"Çok aşamalı yapı, Maven gibi derleme araçları son imaja girmesin diye kullanılır. Bizde derlemeyi pipeline'ın Build aşaması yapıyor, Dockerfile hazır jar'ı kopyalıyor. Maven imaja zaten girmiyor."

### Test edilen jar, canlıya çıkan jar'ın aynısı mı?
"Canlıya çıkan jar, Build aşamasında bir kez üretilen jar. Deploy yeniden derlemiyor, saklanan dosyayı kullanıyor."

Detay: Testler jar dosyasını değil, aynı commit'in Java kodunu çalıştırır. E2E testleri sadece React sayfalarını bu jar'dan alır. Jar'ın kendisini AI ajanı aşaması (5a) çalıştırıp dener. Bu farktan doğan bir hata örneği PR #6'da.

### Aynı imaj hem yerelde hem canlıda nasıl çalışıyor?
"İmaj değişmiyor, sadece dışarıdan verilen ortam değişkenleri değişiyor. Yerelde `DB_URL` Docker'daki veritabanını, canlıda Neon'u gösteriyor."

### Container'lar birbirini nasıl buluyor?
"Aynı Docker ağındalar. Docker servis adını (`db`) doğru container'ın adresine çeviriyor."

Detay: Container içinde `localhost` bilgisayar değil, container'ın kendisidir. `localhost:5432` yazınca bağlantı reddedildi, `db:5432` çalıştı.

### Uygulama container'da hangi kullanıcıyla çalışıyor?
"Root değil, yetkisi kısıtlı bir kullanıcıyla. Biri uygulamayı ele geçirse bile container içinde tam yetkili olmuyor."

### `.dockerignore` ne işe yarıyor?
"Docker'a sadece jar gidiyor, kalan her şey dışarıda. Böylece `.env`'deki şifreler yanlışlıkla imaja giremiyor."

### Neden `latest` etiketi kullanmadınız?
"`latest` sürekli değişir, hangi sürüm olduğu belli olmaz. İmajları commit numarasıyla etiketliyoruz. Canlıda neyin çalıştığını biliyoruz, sorun çıkarsa önceki imaja dönebiliyoruz."

Detay: PostgreSQL'de de aynı mantıkla her yerde sürüm 16 sabit.

---

## Deploy

### Deploy nasıl oluyor?
"Testler geçince pipeline imajı üretip GitHub'ın imaj deposuna (GHCR) yüklüyor, sonra Render'a 'bu commit'in imajını yayınla' isteği atıyor."

### Deploy'un başarılı olduğunu nereden biliyorsunuz?
"Pipeline canlı adrese çalışan commit'i soruyor. Test edilen commit değilse veya uygulama `UP` değilse aşama kırmızı oluyor."

Detay: 15 saniyede bir, en fazla 15 dakika soruyor. İkisine birden bakıyor, çünkü yeni sürüm hazır olana kadar eski sürüm de `UP` cevabı verir.

### Deploy'u neden Render kendisi yapmıyor?
"Deploy kararını pipeline veriyor. Render'ı repoya bağlasaydık testler kırılsa bile kodu yayınlayabilirdi."

### Yeni sürüm açılmazsa ne olur?
"Render eski sürümü yayında tutuyor. Pipeline da beklediği commit'i göremediği için kırmızı oluyor."

### Test kırılsa da biri elle deploy edemez mi?
"Render hesabına erişimi olan teknik olarak edebilir. Ama normal yolumuz pipeline ve orada testler geçmeden Deploy aşaması çalışmıyor."

### Pull request açılınca da deploy oluyor mu?
"Hayır. PR'da testler çalışıyor, Deploy sadece `main`'e push'ta çalışıyor."

### Pipeline imaj deposuna hangi yetkiyle yazıyor?
"GitHub'ın her çalışmada ürettiği geçici token ile. Yazma izni sadece Deploy aşamasında var, bunun için kalıcı bir şifre saklamıyoruz."

---

## Veritabanı ve mimari

### Veritabanı neden uygulamadan ayrı?
"Uygulama container'ı her deploy'da silinip yenileniyor, veri ise kalıcı olmalı. Yerelde bunu Docker volume ile, canlıda yönetilen PostgreSQL (Neon) ile sağlıyoruz."

### Canlıda veritabanını neden kendi container'ınızda çalıştırmadınız?
"Olurdu, ama kalıcı diski olan bir sunucu gerekirdi. Render'ın ücretsiz planında kalıcı disk yok, veri silinirdi. Neon'da disk ve bakım onların işi."

### Testler canlı veritabanını bozmaz mı?
"Canlıya hiç bağlanmıyorlar. Integration ve E2E testleri her çalışmada geçici bir PostgreSQL container'ı açıyor (Testcontainers), bitince siliyor."

### Testlerde neden H2 gibi bellek içi bir veritabanı değil de gerçek PostgreSQL var?
"Canlıdakiyle aynı sürümü, PostgreSQL 16'yı kullanıyoruz. Farklı veritabanıyla test etsek 'testte geçti, canlıda patladı' durumu olabilirdi."

### Mobil uygulama neden doğrudan veritabanına bağlanmıyor?
"Bağlansaydı veritabanı şifresi telefondaki uygulamanın içinde olurdu ve oradan çıkarılabilirdi. Ayrıca bakiye ve yetki kontrolleri atlanabilirdi. Bütün kurallar backend'de."

---

## Güvenlik

### Canlı veritabanı şifresi nerede duruyor?
"Render'ın ortam değişkenlerinde. Kodda, Docker imajında ve pipeline'da yok."

### Actuator'ı açmak güvenlik açığı değil mi?
"Sadece iki adres açık: `health` ve `info`. Biri ayakta mı diye bakıyor, öbürü commit numarasını gösteriyor. Ortam değişkenlerini gösteren `/env` gibi adresler yayında değil, güvenlik kuralı da onları engelliyor."

### Pipeline'ın okuması için neden bu iki adres herkese açık?
"Pipeline giriş yapmadan sürümü doğruluyor. Gösterdikleri bilgi gizli değil, repo da zaten herkese açık."

### 401 ile 403 arasındaki fark ne?
"401: kim olduğunu bilmiyorum, giriş yap. 403: kim olduğunu biliyorum ama yetkin yok."

Detay: İkisi de aynı JSON formatında döner ve içinde bir kod var: 401'de `1005` (token yok veya geçersiz), `1007` (hesap pasif), `1008` (e-posta veya şifre hatalı), 403'te `1006`. Mobil ve testler hatayı Türkçe metinden değil bu koddan ayırt ediyor.

### Yeni bir endpoint yazıp güvenliğini unutursanız?
"`/api` altındaki her adres varsayılan olarak token istiyor, açık olan sadece kayıt ve giriş. Yani unutsak bile giriş yapmamış biri ulaşamaz. Bunu koruyan bir integration testimiz var."

Detay: Endpoint'in **yetki kodunu** unutursak giriş yapmış herkes ulaşabilir, onu varsayılan kural yakalamaz. Bu yüzden gereksinimlerde her modülün "yetkisiz rol 403 alır" maddesi var ve testi o modülle birlikte yazılıyor. `/api` dışındaki adresler açık, çünkü orada sadece web arayüzünün dosyaları, Swagger ve sürüm ile sağlık bilgisi var.

---

## Gereksinimler ve PDD (Faz 2)

### PDD nedir, sizde nasıl uygulanıyor?
"Yapay zekâya rastgele komut vermek yerine önce gereksinimleri ve prompt'ları dokümana yazıyoruz, kodu o prompt'larla ürettiriyoruz. Her prompt'un ne zaman, hangi modelle kullanıldığı kayıtlı."

Detay: Sıra `requirements.md` → `docs/prompts/NN-modul.md` → kod → test. Prompt dosyalarının formatı hocanın örneğinden (`P-x.y`, `AC-x.y`); backend için gereksinim numarası, doğrulama komutları ve kullanım kaydı eklendi. Java sınıflarının ilk satırında `// P-x.y` yorumu olacak. Git geçmişinde prompt commit'i koddan önce geliyor.

### Faz 0 ve 1'in prompt dosyaları neden "sonradan yazıldı" diyor?
"O işleri PDD kurallarını koymadan önce yaptık. Dosyaları uydurma bir tarihle değil, geriye dönük yazıldığını açıkça belirterek ekledik. Git geçmişi gerçek sırayı gösteriyor."

### Gereksinim numaraları neden önemli?
"Her testin adında gereksinim numarası var. AI ajanı numarası hiçbir testte geçmeyen gereksinimi 'testi eksik' diye raporluyor. Mobil projedeki izlenebilirlik tablosu da aynı numaraları kullanıyor."

Detay: 147 fonksiyonel (FR), 36 fonksiyonel olmayan (NFR) gereksinim, 8 invariant. Numara bir kez verilince değişmez, kalkan gereksinim silinmez, "iptal" yazılır.

### Gereksinim ile invariant arasındaki fark ne?
"Gereksinim tek bir isteğin ne yapacağını söyler: 'yetersiz bakiyeyle alım 422 döner'. Invariant ise hangi istek gelirse gelsin hep doğru kalması gereken durumdur: 'nakit hiçbir zaman eksiye düşmez'."

Detay: Tek tek bütün testler geçse bile, aynı anda gelen iki emir bakiyeyi eksiye düşürebilir. Bunu ancak invariant denetimi yakalar.

### AI ajanı bir hatayı nasıl anlıyor? LLM yanılmaz mı?
"Hata kararını LLM değil Java kodu veriyor. LLM ne deneyeceğini seçiyor, her adımdan sonra Java invariant'ları kontrol ediyor. Pipeline'ı durdurma kararı deterministik."

Detay: Örnek denetim: ajan işlem geçmişinden nakdi yeniden hesaplıyor (başlangıç − alımlar ve komisyonlar + satımlar). Portföydeki nakitle tutmuyorsa kodda hata var demektir.

### Kapalı piyasada emir neden reddedilmiyor?
"Gerçek borsadaki gibi: emir bekleyen olarak kuyruğa giriyor, piyasa açılınca verilme sırasına göre o anki fiyattan gerçekleşiyor. Bekleyen emir iptal edilebiliyor."

Detay: Fiyat bu arada değişebildiği için kurallar gerçekleşme anında yeniden denetleniyor; para yetmezse emir "reddedildi" olur. Reddedilen emirler de saklanıyor, kullanıcı geçmişinde görüyor (Midas'taki gibi). Faz 6'da kodlandı, örnek aşağıda: "Akşam verilen emir sabah farklı fiyattan açılırsa?"

### Blokaj ne demek?
"Bekleyen alım emri, tutarı kadar parayı bloke ediyor, bankalardaki gibi. Yeni emirler 'kullanılabilir nakit' ile denetleniyor. Böylece aynı parayla iki bekleyen alım verilemiyor."

Detay: Bloke para yine kullanıcının, toplam varlıkta sayılıyor (lig sıralamasında da sayılıyor). Satışta para değil adet bloke ediliyor.

### Test hangi saatte çalışırsa çalışsın sonuç nasıl aynı kalıyor?
"Testlerde zaman ve fiyat sabit. Simülatör kapalı, fiyatı test belirliyor. Saat de `Clock` üzerinden okunuyor, testte istediğimiz ana ayarlanıyor."

Detay: Pipeline gece çalışırsa BIST kapalı olurdu ve emir testleri farklı sonuç verirdi. Bu yüzden sadece test ve ci profilinde saati ayarlayan bir adres var (`/api/test/clock`, Faz 5). Canlı ayarda bu adresin 404 döndüğünü `LiveProfileTest` denetliyor.

### Başkasının portföyünü isteyince neden 404 değil 403?
"Tek bir kural seçtik: kayıt başkasınınsa 403. Testler ve AI ajanı tek bir kod bekliyor."

Detay: 404 dönmek kaydın var olup olmadığını da gizlerdi. Bunu bilerek seçtik, gereksinimlerin "Ortak kabul kuralları"nda yazılı.

### Şema yönetiminde neden Flyway?
"Canlı veritabanında gerçek veri olacak. Flyway'de her şema değişikliği Git'te bir SQL dosyası, `ddl-auto=update` ise ne yapacağı tam belli olmayan değişiklikler yapabilir ve sütun silemez."

Detay: Bütün profillerde `ddl-auto=validate` var. Hibernate tablo oluşturmuyor, sadece entity'lerin şemayla uyuşup uyuşmadığına bakıyor. Uyuşmazsa uygulama da test de açılmıyor. Şema `db/migration/V1__schema.sql`'de, başlangıç verisi `V2__seed.sql`'de. Commit'lenmiş bir migration bir daha değiştirilmez, yeni değişiklik `V3__...` olarak eklenir.

---

## Veri modeli (Faz 3)

> [!note] Canlıda
> Faz 3 canlıda (commit `8e5e760`, 22 Ara'da kontrol edildi, health UP). Hibernate `validate` ile açıldığı için tablolar eksik olsaydı uygulama ayağa kalkmazdı; yani V1 ve V2 Neon'a uygulandı.

### Kaç tablo var?
"20 tablo var. Mobil ödev en az 15 istiyor. Bir test, Flyway'den sonra şemada 20 tablo olduğunu kontrol ediyor."

Detay: 17 entity var. Kalan üçü (`role_permissions`, `league_markets`, `watchlist_items`) sadece iki id tutan bağlantı tabloları, bunlar `@ManyToMany` ile eşleniyor. Kesin şema mobil repodaki `04-database-design.md`'de. Web tarafı onu birebir uyguluyor.

### Kontroller serviste yapılmıyor mu, veritabanı kısıtları neden var?
"Asıl kontrol serviste olacak. Veritabanı ikinci kilit: servis bir şeyi kaçırırsa veri bozulmuyor, hata alınıyor. Örneğin nakit negatif olamıyor, bloke tutar nakdi aşamıyor, aynı kullanıcı bir lige iki kez üye olamıyor."

Detay: `ConstraintTest` her kuralı bozan bir kayıt yazmayı deniyor ve hatayı bekliyor. Hata mesajında kısıtın adı da aranıyor (`ck_portfolios_reserved_cash` gibi). Böylece kayıt başka bir nedenle değil, tam o kural yüzünden reddedilmiş oluyor.

### Bir kullanıcının tek kişisel portföyü olduğunu nasıl garanti ediyorsunuz?
"Kısmi unique index ile: `portfolios (user_id) WHERE league_id IS NULL`. Lig portföyleri bu index'e girmiyor, kişisel portföy ise kullanıcı başına bir tane olabiliyor."

Detay: Düz `UNIQUE (user_id, league_id)` yetmez, çünkü PostgreSQL iki NULL'u eşit saymaz. Kısmi index JPA anotasyonuyla yazılamadığı için Flyway SQL'inde duruyor (K5'in nedenlerinden biri). İki yönü de test ediliyor: ikinci kişisel portföy reddediliyor, kişisel portföyle birlikte bir lig portföyü ise kabul ediliyor.

### Optimistic locking nedir, neden var?
"`portfolios`, `holdings` ve `orders` tablolarında bir `version` kolonu var. Aynı kaydı iki istek aynı anda okuyup değiştirirse ilk yazan kazanıyor. İkincisi eski sürümle yazmaya çalıştığı için hata alıyor ve bakiye iki kez düşmüyor."

Detay: `OptimisticLockTest` aynı portföyü iki kez okuyor, ilk kayıt geçiyor, ikincisi `ObjectOptimisticLockingFailureException` alıyor. Sonunda version 1 ve nakit ilk yazılan değer. API bu durumda 409 dönüyor (Faz 6, FR-TRD-19).

### İşlem geçmişi silinebilir mi?
"Hayır. `trades` emre `RESTRICT` ile bağlı. İşlemi olan bir emri silmeye çalışan kod veritabanından hata alıyor. İşlemi olmayan emirler (reddedilmiş, iptal edilmiş) ise portföyle birlikte siliniyor."

Detay: Lig silinince üyelikler, lig portföyleri ve izinli piyasalar `CASCADE` ile tek `DELETE`'te gidiyor, kullanıcılar kalıyor. Bu iki kural da testte doğrudan SQL ile deneniyor.

### Para neden `double` değil?
"`double` 0,1'i bile tam tutamaz, para hesabında kuruş kayar. Veritabanında para `numeric(19,2)`, fiyat `numeric(19,4)`, Java'da `BigDecimal`."

### Zamanı neden veritabanı yazmıyor (`DEFAULT now()`)?
"Zaman her zaman uygulamanın `Clock`'undan geliyor. Testler saati sabitleyebiliyor, böylece piyasa açık mı kapalı mı gerçek saate bağlı olmuyor. Ayrıca Neon'un saati UTC, piyasa saatleri ise İstanbul saati."

### AI ajanının kullandığı test kullanıcıları nerede?
"Seed dosyasında değiller, çünkü şifre koda yazılmıyor. Uygulama `ci` profiliyle açılınca beş kullanıcı oluşuyor: admin, piyasa yöneticisi, iki yatırımcı ve izleyici. Şifre `TEST_USER_PASSWORD` ortam değişkeninden geliyor. Canlıda bu sınıf hiç yüklenmiyor."

Detay: İki yatırımcı olmasının nedeni, birinin diğerinin portföyüne erişmeye çalışıp 403 almasının denenebilmesi (INV-07). Kod aynı veritabanıyla ikinci açılışta kullanıcıları tekrar oluşturmuyor, bu da test edildi. Pipeline şifreyi her çalışmada yeniden üretiyor. Ajan ayrıca her deneme için yeni yatırımcı hesapları açıyor.

---

## Giriş ve yetki (Faz 4)

> [!note] Canlıda
> Faz 4 canlıda (commit `b39ed68`, 22 Ara'da kayıt, giriş ve `/users/me` denendi).

### Giriş nasıl çalışıyor?
"Kullanıcı e-posta ve şifresini gönderiyor, doğruysa 24 saat geçerli bir JWT alıyor. Sonraki her istekte bu token'ı başlıkta gönderiyor. Sunucuda oturum tutmuyoruz."

Detay: Token'ın içinde sadece kullanıcı id'si ve süresi var. `JwtAuthenticationFilter` her istekte imzayı kontrol ediyor ve kullanıcıyı veritabanından buluyor.

### Biri token'ı değiştirip başkası gibi davranamaz mı?
"Hayır. Token sunucudaki gizli anahtarla imzalı, tek karakteri değişse imza tutmuyor ve 401 dönüyor. Bunun testi var."

Detay: Anahtar `JWT_SECRET` ortam değişkeninden geliyor, kodda yok. 32 bayttan kısaysa uygulama açılmıyor. Token'ın **çalınması** ayrı konu: çalan kişi en fazla 24 saat kullanabilir, bu yüzden mobil onu telefonun şifreli deposunda saklayacak (mobil tarafın kararı, henüz kodlanmadı).

### Yetkileri neden token'a yazmadınız? Her istekte veritabanına gitmek yavaş değil mi?
"İstek başına fazladan bir okuma var. Karşılığında admin bir yetkiyi kaldırdığında ya da hesabı pasifleştirdiğinde değişiklik bir sonraki istekte geçerli oluyor. Token'a yazsaydık 24 saat beklerdik."

Detay: `AuthorizationTest` bunu aynı token'la deniyor: yetki kaldırılınca 403, geri verilince 200, yeniden giriş yok.

### Rol ile yetki arasındaki fark ne?
"Rol bir yetki listesi. Endpoint'ler rol adına değil yetki koduna bakıyor, örneğin `ORDER_CREATE`. Böylece admin bir rolün listesini değiştirince kod değişmeden sonuç değişiyor."

Detay: 4 rol, 22 yetki kodu var. Kontrol `@PreAuthorize("hasAuthority('KOD')")` ile yapılıyor. Admin bir rolün listesini `PUT /admin/roles/{id}/permissions` ile değiştiriyor. Yönetim adreslerinin hepsi yetkisiz rollerle denenip 403 aldığı görülüyor (`MarketAuthorizationTest`, `AdminAuthorizationTest`).

### Testin yetkiyi gerçekten koruduğunu nereden biliyorsunuz?
"Bozup denedik. Yetki denetimini açan satırı (`@EnableMethodSecurity`) geçici olarak kaldırdık, 8 testten 6'sı kırıldı. O satır olmadan uygulama hata vermeden çalışıyor ama herkes her şeyi yapabiliyor."

### Şifreler nasıl saklanıyor?
"BCrypt hash'i olarak. Geri çevrilemiyor, giriş yaparken yazılan şifre hash ile karşılaştırılıyor. Cevaplarda şifre veya hash yok, kayıt ve giriş cevabında bunu test de ediyoruz."

Detay: Şifre en az 8 karakter, en fazla 72 bayt. 72, BCrypt'in sınırı. Türkçe harfler 2 bayt olduğu için karakter değil bayt sayılıyor. Kontrol olmasaydı uzun şifreyle kayıt 500 hatası verirdi.

### Yanlış şifre ile kayıtsız e-posta neden aynı mesajı alıyor?
"Farklı olsaydı biri e-postaları deneyerek kimin üye olduğunu öğrenebilirdi. Hesabın pasif olduğunu da sadece doğru şifreyi yazana söylüyoruz."

Detay: Kayıt ekranı "Bu e-posta kayıtlı" dediği için bu bilgi oradan yine öğrenilebilir. Hoca üstelerse bunu açıkça söyle: kullanıcının neden kaydolamadığını bilmesi için böyle seçildi.

### Çıkış yapınca token iptal oluyor mu?
"Hayır. Sunucu oturum tutmadığı için token'ı istemci siliyor. Token en geç 24 saatte geçersiz oluyor, hesap pasifleştirilirse hemen."

### CSRF korumasını neden kapattınız?
"CSRF, tarayıcının çerezi kendiliğinden göndermesinden yararlanır. Biz çerez kullanmıyoruz, token'ı istemci başlığa kendisi yazıyor. Başka bir site bunu yapamaz."

### İki kişi aynı anda aynı e-postayla kaydolursa?
"Biri kaydoluyor, öbürü 409 alıyor. Önce kontrol ediyoruz, ama kontrol ile kayıt arasında başkası girebilir. Bunu kesin olarak veritabanındaki unique kısıtı engelliyor, biz de o hatayı 409'a çeviriyoruz."

Detay: `UserServiceTest` bunu gerçek PostgreSQL'de deniyor. Kullanıcı ve 100.000'lik portföyü tek transaction'da oluşuyor, yani portföysüz kullanıcı kalmıyor.

### 24 saat sonra token'ın geçersiz olduğunu nasıl test ettiniz?
"Uygulama saati `Clock` nesnesinden okuyor. Testte bu saati kendimiz ayarlıyoruz: bitişten 1 saniye öncesine alınca istek geçiyor, 1 saniye sonrasına alınca 401 dönüyor. Beklemek gerekmiyor."

### Neden DTO kullandınız, entity'yi neden doğrudan dönmediniz?
"Entity'de şifre hash'i var. Ayrıca tablo değişince mobilin okuduğu JSON da değişirdi. DTO ile neyin dışarı çıktığını biz seçiyoruz."

### Testler yeşilken bulduğunuz bir hata oldu mu?
"Evet. Faz 4 bitince gereksinimleri çalışan uygulamada tek tek denedik. Tarayıcıda giriş yapmadan bir API adresi açınca 401 yerine 500 dönüyordu. Önce bunu yakalayan testi yazdık, kırıldığını gördük, sonra düzelttik."

Detay: Tarayıcı `Accept: text/html` gönderiyor, Spring de JSON hata cevabını yazmayı reddediyordu. Bu başlığı deneyen tek test sahte bir cevap nesnesiyle çalışıyordu ve sadece durum koduna bakıyordu, gerçek sunucudaki 500'ü göremedi. Artık hata cevabı her zaman JSON. Aynı denetimde İngilizce hata mesajları ve veritabanının kabul etmediği bir karakterle 500 dönmesi de bulundu.

### API dokümanını nasıl güncel tutuyorsunuz?
"Elle yazmıyoruz, Swagger onu koddan üretiyor. Testler, giriş, hesap, piyasa, varlık ve simülatör adreslerinin belgede olduğunu kontrol ediyor."

---

## Piyasalar ve fiyat simülatörü (Faz 5)

> [!note] Canlıda
> Faz 5 canlıda (commit `0052d01`, 22 Ara'da piyasa listesi, arama ve kendiliğinden değişen fiyat denendi). Simülatör sadece uygulama uyanıkken çalışır: demodan önce uygulama uyandırılınca fiyatlar kaldığı yerden devam eder.

### Fiyatlar nereden geliyor?
"Gerçek borsa verisi değil, uygulamanın kendi simülatörü. Açık piyasalardaki varlıkların fiyatı 5 saniyede bir küçük bir oranda rastgele değişiyor."

Detay: Adımların çoğu ±%0,1 civarında, hiçbiri ±%2'yi geçmiyor, fiyat 0,0001'in altına inmiyor. Gerçek piyasa verisi kapsam dışı: kendi simülatörümüz bu proje için yeterli ve daha güvenli, dış bir servise bağlı kalmıyoruz.

### Neden −%2 ile +%2 arasında eşit olasılıkla değiştirmediniz?
"Ölçtük, fiyat çöküyor. 310 liralık hisse bir günde 95 liraya iniyordu. Küçük adımların daha sık geldiği normal dağılımı seçtik, bir gün sonra 308 lira civarında kalıyor."

Detay: Bir günde binlerce adım var. Bir %2 düşüş ile bir %2 artış birbirini tam götürmez (100 → 98 → 99,96), büyük adımlarda bu kayıp birikiyor. Rakamlar binlerce denemenin ortancası.

### Rastgele çalışan bir şeyi nasıl test ediyorsunuz?
"Rastgelelik sınıfa dışarıdan veriliyor. Testte sabit bir seed veriyoruz, aynı seed hep aynı fiyat dizisini üretiyor. Böylece 10.000 adımın hiçbirinin %2'yi aşmadığını her çalıştırmada aynı sonuçla denetliyoruz."

Detay: Uygulama `new Random()`, test `new Random(42)` kullanıyor (`PriceGeneratorTest`).

### Simülatör testleri bozmuyor mu?
"Hayır. Test ve ci profillerinde bu görev hiç oluşmuyor, fiyatı test belirliyor. Canlı ayarda çalıştığını ayrı bir test denetliyor."

Detay: `@ConditionalOnProperty` ile `simulator.enabled` ayarına bağlı. `LiveProfileTest` uygulamayı profilsiz ama test veritabanıyla açıyor ve BTC fiyatının kendiliğinden değiştiğini görüyor. `@EnableScheduling` satırını kaldırıp denedik, bu test kırıldı.

### Biri canlıda test adresleriyle fiyatı değiştiremez mi?
"Hayır, canlıda o adresler yok. Controller sadece test ve ci profilinde oluşuyor. Geçerli token'la bile 404 döndüğünü bir test denetliyor."

### Piyasanın açık olduğunu nasıl biliyorsunuz?
"Veritabanında 'açık' diye bir alan yok, her istekte saate göre hesaplıyoruz. BIST 10:00:00'da açık, 18:00:00'da kapalı."

Detay: Saat `Clock`'tan ve İstanbul saatiyle okunuyor, canlı sunucu UTC'de çalışsa da sonuç değişmiyor. Resmî tatiller kapsam dışı.

### Simülatör fiyatı değiştirirken yönetici de fiyat olayı gönderirse?
"İkisi de uygulanıyor. İşlemler satırı kilitleyerek okuyor, ikincisi birincinin bitmesini bekliyor. Örneğin fiyat 100'den 101'e çıkarken −%5 gelirse sonuç 95,95 oluyor. Kilit olmasa 101'e çıkaran değişiklik kaybolurdu."

Detay: Kilit `PESSIMISTIC_WRITE`, yani PostgreSQL'de satır kilidi. `PriceServiceTest` bunu gerçek veritabanında deniyor. Kilidi kaldırınca bu test kırıldı.

### Kayıtlı kodu önce sorguluyorsunuz, veritabanı hatasını neden ayrıca yakalıyorsunuz?
"Aynı kodla aynı anda gelen iki istek sorguyu birlikte geçebilir. İkincisini veritabanındaki unique kısıtı durduruyor. O hatayı yakalamasak kullanıcı 409 yerine 500 görürdü."

### Varlığı olan bir piyasa silinirse ne olur?
"Silinmiyor, 422 dönüyor ve pasifleştirme öneriliyor. Buna veritabanındaki yabancı anahtar karar veriyor, biz hatayı anlaşılır bir mesaja çeviriyoruz."

Detay: Emri, pozisyonu, alarmı veya izleme kaydı olan varlık için de aynı. Her tablo için ayrı sorgu yazmadığımız için sonradan eklenen bir tablo unutulmuyor.

### Neden bütün varlıkları tek seferde döndürmüyorsunuz?
"Liste sayfalı: bir istekte varsayılan 20, en fazla 100 kayıt geliyor. Cevapta toplam kayıt ve sayfa sayısı da var."

---

## Emir ve portföy (Faz 6)

> [!note] Canlıda
> Faz 6 canlıda (commit `48a6593`, 23 Ara'da alım, satış, bekleyen emir ve iptal denendi). Kuyruk sadece uygulama uyanıkken çalışır: uygulama uyuyorsa bekleyen emir, uyandığında ve piyasa o an açıksa gerçekleşir.

### Alım emri verince sırayla ne oluyor?
"Önce portföy bu kullanıcının mı diye bakıyoruz. Sonra kuralları denetliyoruz: varlık ve piyasa aktif mi, lig sürüyor mu, para yetiyor mu. Piyasa açıksa emir hemen gerçekleşiyor: nakit düşüyor, pozisyon artıyor, işlem kaydı yazılıyor. Kapalıysa emir bekliyor ve tutarı bloke ediliyor."

Detay: Örnek: nakit 10.000, 10 adet @100, komisyon binde 2 → 1.002,00 ödenir, 8.998,00 kalır. Ortalama maliyet adet ağırlıklı (10 @100 + 10 @120 → 110), komisyon ortalamaya katılmıyor. Kod `OrderServiceImpl` içinde.

### Akşam verilen emir sabah farklı fiyattan açılırsa?
"Emir verildiği fiyattan değil, açılış fiyatından gerçekleşiyor. Akşam 100'den 10 adet alım verildi, 1.002 lira bloke edildi. Sabah 102'den açılırsa 1.022,04, 98'den açılırsa 981,96 ödeniyor. Yeni fiyata para yetmezse emir reddediliyor ve blokaj çözülüyor."

Detay: Kapalı piyasada simülatör durduğu için büyük bir gece farkını sadece yöneticinin piyasa olayı oluşturuyor. Açılışta simülatörün ilk adımı fiyatı biraz oynatabilir: canlıda 250,6959'dan verilen AAPL emri açılışta 250,5456'dan gerçekleşti. Demoda böyle gösterilebilir: piyasa kapalıyken emir ver, yöneticiyle +%2 olay tetikle, açılışta 102'den gerçekleştiğini göster. `OrderQueueTest` artan, düşen ve aynı kalan fiyatı alım ve satışta deniyor.

### Aynı anda iki satış emri gelirse?
"Biri geçiyor, diğeri 409 alıyor. İkisi de portföyün aynı sürümünü okuyor, ilk yazan kazanıyor. Geç kalan tekrar denerse adet kalmadığı için 422 alıyor."

Detay: `OrderConcurrencyTest` çakışmayı şansa bırakmıyor: ilk emri veriyor ama commit etmiyor, ikinci isteğin veritabanında kilit beklediğini görünce ilkini commit ediyor. Nakit değişince `flush` çağırıyoruz. Bu satırı kaldırınca aynı varlığın aynı anda iki ilk alımında 409 yerine 500 döndü.

### Emrin ortasında hata olursa?
"Hiçbir şey değişmiyor. Nakit, pozisyon, emir ve işlem kaydı tek transaction'da. Test, son adımda bilerek hata oluşturuyor ve portföyün önceki hâlinde kaldığını gösteriyor."

### Hata olunca her şey geri alınıyorsa reddedilen emir nasıl saklanıyor?
"Reddedilen emir için ayrı bir hata sınıfı var. Transaction sadece bu hatada geri alınmıyor. Kullanıcı 422 görüyor, emir de nedeniyle birlikte geçmişinde kalıyor."

Detay: `noRollbackFor = OrderRejectedException.class`. Ret kararı verildiğinde portföyde henüz hiçbir şey değişmemiş oluyor, yani kaydedilen tek şey reddedilen emir.

### Bakiyenin doğru olduğunu nereden biliyorsunuz?
"Emir testleri sonunda nakdi ve adetleri işlem kayıtlarından baştan hesaplıyor ve kayıtlı değerle karşılaştırıyor. Tutmazsa test kırılıyor."

Detay: Test yardımcısının adı `assertInvariants` (INV-01 ve INV-02). AI ajanı aynı denetimi API üzerinden yapıyor.

### Kuyruk emri işlerken kullanıcı iptal ederse?
"Hangisi önce biterse o geçerli. Emir ya gerçekleşiyor ya iptal oluyor, ikisi birden olmuyor. İki sırayı da ayrı ayrı test ettik."

### Kuyruktaki bir emir hata verirse diğerleri bekler mi?
"Hayır. Her emir kendi transaction'ında işleniyor. Hata veren emir blokajıyla beklemede kalıyor ve sonraki turda yeniden deneniyor, sıradaki emir işleniyor."

Detay: Görev 5 saniyede bir çalışıyor (`OrderQueueJob`). Test ve ci profilinde kapalı, kuyruğu test kendisi işletiyor.

### Bir emir başka bekleyen emrin parasını harcayabilir mi?
"Hayır. İşlenen emrin sadece kendi blokajı çözülüyor, diğerlerininki duruyor."

Detay: Nakit 1.000, iki bekleyen alım: 501,00 ve 400,80 bloke. Fiyat 120'ye çıkınca ilk emir 601,20 istiyor ama 599,20 kullanılabilir, reddediliyor. İkincisi 480,96 ile gerçekleşiyor.

### Testleriniz gerçekten bir şey yakalıyor mu?
"Evet, denedik. Projenin geçici bir kopyasında emir kodunu 31 yerinden bilerek bozduk: blokajı saymadık, komisyonu yanlış hesapladık, yetki satırını sildik. Her birinde ilgili test kırıldı."

### Neden sadece piyasa emri var, limit emir yok?
"Kapsamı bilerek dar tuttuk. Limit emirde 'en fazla 100'den al' denir, 102'den açılırsa emir gerçekleşmez. Bizde emir o anki fiyattan gerçekleşiyor."

---

## Ligler (Faz 7)

> [!note] Canlıda
> Faz 7 canlıda (commit `471654b`, 23 Ara'da 40 saniyelik bir lig baştan sona denendi). Görev sadece uygulama uyanıkken çalışır: uygulama uyuyorsa lig, uyanınca biter. Demoda lig başlangıcından sonra birkaç saniye bekle: sunucunun saati bilgisayarınkinden biraz geri olabilir, hemen verilen emir 422 alır.

### Bir lig baştan sona nasıl işliyor?
"Biri ligi kuruyor, davet kodunu paylaşıyor. Katılan herkese aynı bakiyeyle ayrı bir portföy açılıyor. Süre dolunca toplam değeri en yüksek olan kazanıyor ve üyelere bildirim oluşuyor."

Detay: Lig başladıktan sonra kimse katılamaz, ayarlar da değişmez. Böylece herkes eşit başlar (INV-04). Üye bildirimi `GET /notifications` ile okuyor.

### Lig nasıl bitiyor?
"5 saniyede bir çalışan bir görev süresi dolan ligleri buluyor. Kazananı ve herkesin son değerini kaydediyor, bekleyen emirleri iptal ediyor, bildirimleri oluşturuyor. Hepsi tek transaction'da."

Detay: Bir adım hata verirse hiçbiri kaydedilmez, sonraki turda yeniden denenir. Diğer ligler etkilenmez. Aynı lig ikinci kez işlenmez.

### Görev gecikirse o arada emir verilebilir mi?
"Hayır. Emir, görevin çalışmasını beklemiyor, saate bakıyor. Bitiş zamanı geldiği anda 422 dönüyor."

Detay: Denemede görev 2,9 saniye sonra çalıştı, o arada verilen emir reddedildi.

### Lig tam biterken emir gelirse?
"İkisi de lig satırını kilitliyor, biri diğerini bekliyor. Emir önce geldiyse bitiş değerine dahil oluyor, bitiş önce geldiyse emir reddediliyor."

Detay: Emirler `FOR SHARE`, bitiş `FOR UPDATE` alıyor. Bu yüzden emirler birbirini bekletmiyor. Kilidi kaldırınca bitiş değeri 49.999 yerine 50.000 kaydedildi.

### Sıralamada eşitlik olursa?
"Önce katılan önde. O da aynıysa önce kaydolan. İki kişi aynı sırayı almıyor."

### Lig bittikten sonra fiyat değişince kazanan değişir mi?
"Hayır. Bitiş değerleri kaydediliyor, sıralama artık onları gösteriyor. Portföy ekranı ise canlı fiyatla devam ediyor, iki sayı bu yüzden farklı olabilir."

### Sıralama hesaplanırken biri alım yaparsa?
"Bütün sorgular aynı anın kayıtlarını görüyor. Bunun için `REPEATABLE_READ` kullanıyoruz."

Detay: Bu ayar olmadan eski nakit yeni pozisyonla toplandı ve 50.000'lik üye 60.000 ile birinci göründü. Aynı hatayı Faz 6'nın portföy ekranında da bulup düzelttik.

### Kullanıcı "Katıl"a iki kez basarsa?
"İlk istek ligi kilitliyor, ikincisi bekliyor. Sıra ona gelince üyeliği görüyor ve 409 alıyor."

Detay: Kilidi kaldırınca ikinci istek 500 aldı.

### Rol kontrolü varken neden bir de OWNER kontrolü var?
"Rol 'lig yönetebilir mi' sorusuna bakıyor, servis 'bu lig senin mi' sorusuna. İkincisi olmasa her yatırımcı başkasının ligini silebilirdi."

### Davet kodunu biri tahmin edemez mi?
"Kod `SecureRandom` ile üretiliyor, önceki kodlardan sonraki hesaplanamıyor. Sadece üyeler görüyor ve biri çıkarılınca yenileniyor."

Detay: 8 karakter, 31 harf ve rakamdan. Karışan 0, O, 1, I ve L yok.

---

## İzleme listesi, alarm, bildirim ve yönetim (Faz 8)

> [!note] Canlıda
> Faz 8 canlıda (commit `a684dcc`, 24 Ara). Canlıda denenenler: izleme listesi, alarmın çalması ve bildirimi, duyuru, rapor, yetkinin alınıp geri verilmesi (aynı token'la emir 403, sonra 200). Kullanıcı ekleme, rol değiştirme, pasifleştirme ve silme canlıda denenmedi, testlerle doğrulandı. Demodan önce bir kez Swagger'dan dene.
> Bildirim silme (31 Ara) yerelde çalışıyor, push edilene kadar canlıda yok.

### Fiyat alarmı nasıl çalışıyor?
"Kullanıcı hedef fiyat koyuyor. Fiyat değişince aynı işlemin içinde alarmlara bakılıyor, hedefe ulaşan alarm bildirim oluşturup kapanıyor."

Detay: Fiyatı üç yer değiştiriyor (simülatör, piyasa olayı, test adresi), üçü de aynı denetimi çağırıyor. Fiyat, alarm ve bildirim tek transaction'da yazılıyor. Hedef 110 ise 109,99'da çalmıyor, 110,00'da çalıyor, 111'de ikinci kez çalmıyor.

### Fiyat değişirken kullanıcı alarmını silerse?
"Alarmı kilitleyerek okuyoruz. Silinen alarm atlanıyor, fiyat ve diğer kullanıcıların bildirimleri normal yazılıyor."

Detay: Kilidi kaldırıp denedik. Bir kişinin silmesi yüzünden fiyat değişikliği de geri alındı ve istek 409 aldı.

### Deadlock yaşadınız mı?
"Evet, test yazarken bulduk. Admin bir kullanıcıyı silerken o kullanıcının alarmı çalarsa iki işlem birbirini bekliyordu. Silmede sırayı değiştirdik: önce alarmlar, sonra kullanıcı."

Detay: Fiyat adımı önce alarmı, sonra bildirim için kullanıcıyı kilitliyor. Silme tersini yapıyordu. İkisi aynı sırayı izleyince bekleme oluşuyor ama kilitlenme oluşmuyor. Bu durum `UserAdminControllerTest`'te sürekli deneniyor.

### Kullanıcı başkasının bildirimini silebilir mi?
"Hayır, 403 alıyor ve bildirim sahibinde kalıyor. Olmayan bildirimde 404 dönüyor. Bunu hem integration testi hem AI ajanının sahiplik senaryosu deniyor."

Detay: Bildirim silme 31 Ara'da eklendi, isteyen mobil uygulamaydı (FR-NTF-07, 08). Tablo ve eski adresler değişmedi, iki yeni adres eklendi: tek bildirimi silme ve okunmuşların hepsini silme.

### `/notifications/read` ile `/notifications/{id}` karışmıyor mu?
"Hayır, Spring sabit adresi değişkenli olandan önce seçiyor. Karışsaydı 'read' sayıya çevrilemez ve 400 dönerdi. Testimiz 200 bekliyor."

Detay: Okunmuşların hepsi tek DELETE sorgusuyla siliniyor, bildirimler tek tek okunmuyor. Sorguda kullanıcı koşulu var, başkasının okunmuş bildirimi kalıyor.

### Sonradan yeni bir adres ekleyince ne yapıyorsunuz?
"Önce gereksinimi ve prompt'u yazıyoruz, sonra kodu ve testi. Adresi AI ajanının yetki tablosuna da ekliyoruz. Eklemezsek AI aşaması kırılıyor ve deploy olmuyor."

### Admin bir yetkiyi kaldırınca kullanıcının yeniden giriş yapması gerekiyor mu?
"Hayır, bir sonraki istekte geçerli. Yatırımcı rolünden `ORDER_CREATE`'i alınca aynı token'la verilen emir 403 alıyor, geri verince 200."

Detay: `AuthorizationTest` bunu gerçek yönetim adresleriyle, tek token'la deniyor.

### Admin kendini ya da son Admin'i kilitleyebilir mi?
"Hayır. Kendi rolünü ve aktifliğini değiştiremiyor. Son aktif Admin'i de kimse pasifleştiremiyor, silemiyor, 422 dönüyor."

Detay: Admin rolünden `ROLE_MANAGE` yetkisi de çıkarılamıyor. İki Admin aynı anda birbirini pasifleştirirse işlemler sıraya giriyor, ikincisi 422 alıyor.

### Kullanıcı silinince emirleri ne oluyor?
"Emri, lig üyeliği veya duyurusu olan kullanıcı silinmiyor, 422 alıyor. Onun yerine pasifleştiriliyor: giriş yapamıyor ama geçmişi duruyor."

Detay: Reddedilmiş veya iptal edilmiş emir de geçmiş sayılıyor. Hiç işlemi olmayan kullanıcı izleme listesi ve alarmlarıyla birlikte siliniyor.

### Kullanıcı adını değiştirirken Admin onu pasifleştirirse?
"İkisi de geçerli oluyor. Hibernate normalde bütün kolonları yazdığı için hesap yeniden aktif oluyordu. `@DynamicUpdate` ile sadece değişen kolon yazılıyor."

### Canlıda ilk Admin nasıl oluşuyor?
"Hesap normal kayıtla açılıyor, sonra rolü veritabanında tek bir SQL sorgusuyla Admin yapılıyor. Bunun için API'de adres yok, olsaydı saldırı noktası olurdu. Diğer yöneticileri o Admin API'den ekliyor."

### Rapordaki sayılar birbirini tutuyor mu?
"Evet. Günün işlemlerini tek sorguyla okuyup bütün alanları ondan hesaplıyoruz. Ayrı sorgular olsaydı aralarına yeni bir işlem girebilirdi."

Detay: Toplam hacim, piyasaların yuvarlanmış hacimlerinin toplamı. Gün İstanbul saatiyle değişiyor: 23:59:59'daki işlem o güne, 00:00:00'daki ertesi güne yazılıyor. Bekleyen, reddedilen ve iptal edilen emirler sayılmıyor.

---

## React arayüzü (Faz 9)

> [!note] Canlıda
> Faz 9 canlıda (commit `1deab9f`, 26 Ara). E2E aşaması GitHub'da 32/32 yeşil. Canlıda giriş ve kayıt sayfalarının açıldığı, telefon genişliğinde taşmadığı ve sayfa yenilemenin çalıştığı denendi. Canlı arayüzü 26 Ara'da kendin de denedin, çalıştı.

### Web arayüzü ile backend nasıl konuşuyor?
"React sayfaları tarayıcıda çalışıyor ve `/api/v1` adreslerine istek atıyor. Flutter uygulaması da aynı adresleri kullanıyor, web için ayrı API yazmadık."

### React ile Spring Boot neden tek uygulama?
"Maven jar'ı paketlerken React'i de derleyip içine koyuyor. Tek jar ve tek deploy var. Sayfa ile API aynı adresten geldiği için CORS ayarı da gerekmedi."

Detay: Bunu `frontend-maven-plugin` yapıyor. React'i bilerek bozduk, paketleme durdu ve jar çıkmadı. Geliştirirken sayfalar 5173'te açılıyor, Vite `/api` isteklerini 8080'deki backend'e iletiyor.

### Tarayıcıda `/kayit` yazıyor, API'de neden `/api/v1/auth/register`?
"İkisi ayrı adres. `/kayit` kullanıcının gördüğü sayfa, onu React çiziyor. Form gönderilince sayfa arkada `/api/v1/auth/register` adresine istek atıyor. Swagger'da sadece API adresleri görünüyor."

### `/kayit` diye bir dosya yok, sayfa yenilenince neden 404 olmuyor?
"Spring, dosyası olmayan sayfa adreslerinde `index.html`'i dönüyor. Hangi sayfanın açılacağına tarayıcıda React karar veriyor."

Detay: Bunu `SpaConfig` yapıyor. Olmayan API adresinde sayfa dönmüyor: token'la 404, tokensız 401. Eksik bir `.js` dosyası da 404 alıyor.

### İzleyici'den emir formunu gizlemek güvenlik sağlar mı?
"Hayır, o sadece görünüş. Yetkiyi her istekte backend kontrol ediyor. İzleyici isteği Swagger'dan atsa da 403 alıyor."

### Token tarayıcıda nerede duruyor, riski ne?
"`localStorage`'da, böylece sayfa yenilenince oturum sürüyor. Riski XSS: sayfaya kötü niyetli kod girerse token'ı okuyabilir. React kullanıcının yazdığını kod değil düz yazı olarak basıyor, bu korumayı hiçbir yerde kapatmadık."

Detay: Korumayı kapatan özellik `dangerouslySetInnerHTML`, kodda hiç yok. Çalınan token da en geç 24 saatte geçersiz oluyor.

### Formda kontrol var, backend neden tekrar kontrol ediyor?
"Sayfadaki kontrol, kullanıcı hatasını hemen görsün diye. İsteği Swagger'dan veya mobilden atan biri o kontrole uğramaz, bu yüzden asıl kontrol backend'de."

### Fiyat sayfa yenilenmeden nasıl değişiyor?
"Sayfa fiyatı 5 saniyede bir yeniden okuyor. WebSocket'i bilerek kapsam dışı bıraktık, birkaç saniyelik gecikme bu uygulama için sorun değil."

Detay: Sekme gizliyken okumuyor. Cevap gelmeden yeni istek atmadığı için yavaş sunucuda istekler birikmiyor. Bildirim rozeti 30 saniyede bir okunuyor, Bildirimler sayfası açılınca hemen.

### Arama ve süzgeçler neden adres çubuğunda?
"Sayfa yenilenince ve geri tuşuna basınca kaybolmasın diye. Adresi kopyalayan aynı listeyi açar."

### Emir listesini durumuna göre neden tarayıcı değil backend süzüyor?
"Emirler sayfa sayfa geliyor. Tarayıcı süzseydi sadece o anki sayfanın içinde arardı, toplam sayı da yanlış olurdu."

Detay: `GET /orders` isteğe bağlı `status` parametresi kazandı. Verilmezse cevap eskisiyle aynı, mobil uygulama etkilenmiyor.

### Pipeline'da neden `npm install` değil `npm ci`?
"`npm ci` paketleri sıfırdan ve `package-lock.json`'da yazan sürümlerle kuruyor. Dosyalar uyuşmazsa hata verip duruyor, sessizce başka sürüm kurmuyor."

---

## Selenium E2E testleri (Faz 9)

### Unit ve integration testleri varken E2E neden gerekli?
"Onlar sayfaları denemiyor. E2E gerçek bir Chrome'da kullanıcı gibi tıklıyor, sayfa ile API ve veritabanının birlikte çalıştığını gösteriyor."

Detay: 32 test var: giriş ve hesap 7, ligler 9, alım-satım 6, piyasalar ile takip ve alarm 4, yönetim 6. En yavaş testler bunlar, pipeline'da yaklaşık 3 dakika sürüyor. Bu yüzden ayrıntılı kurallar unit ve integration testlerinde, burada ana akışlar var.

### Testler hangi veriyle çalışıyor?
"Testcontainers boş bir PostgreSQL 16 açıyor. Her test kendi kullanıcısını oluşturuyor, saati ve fiyatı kendisi belirliyor. Simülatör kapalı."

Detay: Saat her testte 21 Aralık 2026 Pazartesi 10:00'dan başlıyor. Piyasa hafta içi açık olduğu için test hafta sonu koşsa da sonuç değişmiyor. 24 saat sonra oturumun kapandığını da saati ileri alarak deniyoruz.

### Beklenen sayıları nereden aldınız?
"Elle hesapladık, uygulamanın çıktısından kopyalamadık. 100.000 ₺'si olan kullanıcı 100 ₺'den 10 adet alınca 1.000 ₺ hisseye, 2 ₺ komisyona gidiyor. Test ekranda 98.998 ₺ arıyor."

### Neden `Thread.sleep` kullanmadınız?
"Sabit süre ya gereksiz uzun ya da yetersiz oluyor. `WebDriverWait` eleman görünene kadar, en fazla 10 saniye bekliyor ve göründüğü an devam ediyor."

### Sayfadaki elemanları nasıl buluyorsunuz?
"Her butonda ve kutuda test için konmuş bir `data-testid` var. Butonun yazısı veya rengi değişince test kırılmıyor."

### Alarmı neden 109,99 ve 110 ile deniyorsunuz?
"Bu sınır değer testi. Hatalar en çok sınırda çıkıyor, örneğin `>=` yerine `>` yazmak. Hedef 110 iken 109,99'da çalmamalı, tam 110'da çalmalı."

### Bu testler gerçekten hata yakalıyor mu?
"Evet, uygulamayı bilerek bozup denedik. İzleyici'ye emir formunu açtık, sayfaların kendini yenilemesini kapattık, Kullanıcılar menüsünü herkese gösterdik. Üçünde de ilgili testler kırıldı."

### Testler bazen geçip bazen kalıyor mu?
"32 testi arka arkaya üç kez koştuk, hepsi geçti. Saat dilimini ve dili GitHub'ın makinesi gibi yapınca da sonuç değişmedi."

### Test ettiğiniz sayfalar canlıya çıkanların aynısı mı?
"Evet. E2E aşaması React'i yeniden derlemiyor, Build'in ürettiği jar'ı indirip sayfaları içinden alıyor. Deploy da aynı jar'ı kullanıyor."

Detay: Her aşama ayrı ve temiz bir makinede çalışıyor. Build jar'ı GitHub'a yüklüyor (`upload-artifact`), sonraki aşamalar oradan indiriyor (`download-artifact`).

### E2E testi kırılınca nedenini nasıl buluyorsunuz?
"Raporda beklenen ve gelen değer yan yana yazıyor. O anki ekran görüntüsü ile tarayıcının hata kayıtları da pipeline sayfasından indiriliyor."

### Testi bize gösterir misiniz?
"Evet, izleme modunda Chrome görünür açılıyor ve her adımda bir saniye bekliyor."

```powershell
.\mvnw.cmd test "-Dgroups=e2e" "-De2e.show=true" "-Dtest=TradingE2ETest"
```

Detay: Docker Desktop açık olmalı ve öncesinde bir kez `.\mvnw.cmd package "-DskipTests"` çalışmış olmalı. Demodan önce bir kez dene.

---

## AI test ajanı (Faz 10)

Ayrıntılar `docs/ai-agent.md`'de. Önce şu üç PR'ı aç, cevapların çoğu orada görünüyor: PR #6 (hata), PR #7 (bozuk test), PR #4 (onarım).

### AI ajanınız ne yapıyor?
"Üç iş yapıyor. Birincisi, canlıya çıkacak uygulamayı çalıştırıp hata arıyor. İkincisi, eksik testleri bulup yazıyor. Üçüncüsü, bir test kırılınca nedenini ayırıyor ve gerekiyorsa testi onarıyor."

Detay: Pipeline'daki yerleri: 5a AI Agent Test, 5b Test Yazarı, bir de sadece test kırılınca çalışan "AI - Kırılan Test".

### Bu neden "ajan", LLM'e soru sormaktan farkı ne?
"LLM sadece cevap yazmıyor, uygulamayı kullanıyor. Bir hedef seçiyor, emir ver veya portföy oku gibi bir araç çağırıyor, sonucu görüp sonraki adıma kendisi karar veriyor."

Detay: 12 araç var. Bir hedefte en fazla 8 adım, bir çalışmada en fazla 30 LLM isteği ve 120 saniye. Araçları Java çalıştırıyor, LLM'in uygulamaya doğrudan erişimi yok.

### Hangi LLM'i kullanıyorsunuz, ücretli mi?
"Ana model Gemini Flash-Lite, yedek Groq. İkisi de ücretsiz. Yerel modeli de düşündük ama bilgisayarda ve GitHub'ın makinesinde ekran kartı yok, küçük modeller araç kullanmada zayıf kalıyor."

Detay: Gemini'de günde 500, dakikada 15 istek hakkımız var. LLM ile konuşan kütüphane LangChain4j, ajan döngüsünü kendimiz yazdık. Böylece her adımdan sonra kendi denetimimizi çalıştırabiliyoruz.

### LLM uydurursa ne olur?
"Deploy'u durduran karar LLM'in değil, Java'nın. LLM 'hata var' derse sadece şüphe olarak rapora yazılıyor. 'Hata yok' demesi de Java'nın bulduğu hatayı silmiyor."

Detay: Bunu yaşadık. İlk sürümde LLM bozuk kopyadaki iptal hatasını kaçırdı ve "doğruladım" yazdı. Bu yüzden LLM'in sözü raporda "yorum, kanıt değildir" diye geçiyor.

### Pipeline'ı tam olarak ne durduruyor?
"Dört şey: bir invariant bozulursa, API 500 dönerse, sabit bir senaryonun beklenen sonucu tutmazsa ya da ajan çalışamazsa."

### LLM her seferinde farklı şey deniyorsa sonuca nasıl güveniyorsunuz?
"Her çalışmada önce LLM kullanmayan 10 sabit senaryo çalışıyor. Beklenen değerleri elle hesapladık. LLM'in keşfi bunun üstüne ekleniyor."

Detay: Örnekler: aynı anda iki satış, başkasının portföyüne erişim, her rolün yetkisiz olduğu bütün adresler. LLM'in adımları da kaydediliyor, kesin hata bulununca Java aynı adımları LLM olmadan bir kez daha çalıştırıyor.

### Yüzlerce test varken ajan neden gerekli?
"Testler derlenmiş klasörü çalıştırıyor, ajan ise canlıya çıkacak jar'ın kendisini. Aradaki farktan doğan hatayı testler göremiyor. Bunu gösteren bir örnek hazırladık."

Detay: PR #6. Lig kurarken bir dosya `getFile()` ile okunuyor. Testlerde dosya diskte duruyor, hepsi yeşil. Jar'da ise dosya arşivin içinde, lig kurmak 500 veriyor. Unit, Integration ve E2E geçti, ajan yakaladı ve deploy olmadı. Doğrusu `getContentAsString()`.

### Bu hatayı siz mi koydunuz?
"Evet, bilerek koyduk. Ama gerçek hayatta sık görülen bir hata. Özelliğin kendi unit testi bile var ve geçiyor."

### LLM'e ulaşılamazsa deploy duruyor mu?
"Hayır. Önce üç kez deniyor, sonra Groq'a geçiyor. O da yoksa sabit senaryolar karar veriyor ve rapora 'AI keşfi yapılamadı' yazılıyor. Sadece anahtar yanlışsa duruyor, çünkü o kesinti değil ayar hatası."

### Ajan eksik testleri nasıl buluyor?
"İki yoldan. Mutasyon testi kodu bilerek bozuyor, testlerin fark etmediği yerler eksiktir. Ayrıca LLM gereksinimin kabul kriterini okuyup hangi durumun denenmediğine bakıyor."

Detay: Mutasyon aracı PIT. İlk ölçümde 480 bozmanın 405'i yakalandı, 75'i kaçtı. Kaçanların hepsi gerçek eksik değil, bir kısmını integration testleri yakalıyor.

### Ajanın yazdığı testler nereye kaydediliyor?
"Doğrudan `main`'e yazmıyor, PR açıyor. Biz okuyup birleştiriyoruz. Birleşince `src/test/.../ai/` klasörüne giriyor ve her pipeline'da LLM olmadan çalışıyor."

Detay: Örnek PR #3, iki test. Sadece test değiştiği için birleştirince deploy atlanıyor.

### Ajanın yazdığı testin işe yaradığını nereden biliyorsunuz?
"Java onu sınava sokuyor: derleniyor mu, sağlam kodda üç kez geçiyor mu, kod bilerek bozulunca kırılıyor mu. Kırılmayan test hiçbir şeyi denetlemiyor demektir, atılıyor."

### Ajanın yazdığı her testi kabul ediyor musunuz?
"Hayır. Sınav testin çalıştığını kanıtlar, gerekli olduğunu kanıtlamaz. Ona insan bakıyor."

Detay: PR #5 iyi bir örnek. Test sınavı geçti ama aynı davranışı bizim bir integration testimiz zaten deniyor.

### Bir test kırılınca ajan ne yapıyor?
"Önce Java durumu ayırıyor. Test kararsızsa, kod bozulduysa ya da testin kendisi değiştirildiyse teste dokunmuyor, nedenini yazıyor. Kod değişmiş ama test eski kalmışsa testi onarıyor. Gereksinim değiştiyse testi yeni gereksinime göre yazıyor."

Detay: Örnek PR #4. Bir düğmenin kimliğini değiştirdik, E2E kırıldı, deploy atlandı. Ajan 110 saniyede testi onarıp PR açtı, değişen tek satır var.

### Ajan testi geçirmek için beklenen sonucu değiştirirse?
"Değiştiremez. Kuralımız şu: gereksinim değişmediyse testin beklediği sonuç da değişemez. Java eski ve yeni dosyayı karşılaştırıyor, beklentiye dokunan öneriyi reddediyor."

Detay: Dolaylı yollar da kapalı: girdiyi değiştirmek, `assert` silmek, `@Disabled` eklemek, `if (false)` içine almak.

### Testin kendisini ben bozarsam ajan ne diyor?
"'Test değişmiş' diyor ve eski satırla yeni satırı gösteriyor. PR #7'de beklenen 8998'i 8999 yaptık, ajan doğru değerin 8998 olduğunu gereksinimden buldu."

### Bozuk testi neden kendisi eski hâline getirmiyor?
"Testi bilerek değiştirmiş olabilirsiniz. Ajan geri alsaydı sizin değişikliğinizi silerdi. Farkı gösteriyor, kararı insan veriyor."

### LLM'in yazdığı kodu çalıştırmak tehlikeli değil mi?
"Önce kodu okuyoruz: dosya, süreç, ağ ve ortam değişkenine erişen test reddediliyor. Çalışırken de LLM anahtarını ve repoya yazma iznini görmüyor. PR'ı açan iş ayrı ve o kodu hiç çalıştırmıyor."

### LLM'e hangi verileri gönderiyorsunuz?
"Sadece herkese açık repodaki metinleri ve pipeline'daki test verisini. Şifre, token ve canlı veri gitmiyor."

Detay: Anahtarlar GitHub Secrets'ta, sadece ajanı çalıştıran adım görüyor. Rapora yazılan her metin gizli değerler için maskeleniyor.

### Ajan logları inceliyor mu?
"Evet. Kesin hata bulununca o adımların log satırlarını ve son değişen kodu LLM'e veriyoruz, olası nedeni yazıyor."

Detay: Sadece loga bakmak yetmiyor. Komisyon yanlış hesaplanınca uygulama loga hiçbir şey yazmıyor, nedeni değişen koddan bulunuyor.

### Ajan pipeline'ı ne kadar uzatıyor?
"5a yaklaşık iki dakika. Test yazarı onunla aynı anda çalışıyor ve sadece uygulama kodu ya da gereksinim değişince başlıyor. Toplam 12-13 dakika."

### Ajanın kendisini test ettiniz mi?
"Evet, ajanın 468 testi var. Ayrıca uygulamayı bilerek bozup ajanın yakaladığını gördük: komisyon, sahiplik kontrolü, sıralama yönü."

### Ajan ödev metnindeki maddeleri karşılıyor mu?

| Ödevdeki madde | Bizde |
|---|---|
| Gereksinimden senaryo oluşturmak | LLM `requirements.md`'den ve son değişen koddan hedef seçiyor |
| Eksik testleri belirlemek | Mutasyon testi ve kabul kriteri karşılaştırması |
| Senaryoları çalıştırmak | 10 sabit senaryo ve araçlarla keşif, çalışan jar üzerinde |
| Hataları tespit etmek | Java'nın invariant, 500 ve beklenen sonuç denetimi |
| Anlamlı rapor | Çalışmanın GitHub özet sayfası |
| Logdan nedeni değerlendirmek | Olası neden bölümü |

---

## Cevaplamadan önce kendini dene

Cevapları kapatıp şunları sesli anlat:

1. Push'tan canlıya kadar olan altı aşamayı sırayla say.
2. Test kırılınca neyin çalışmadığını ve bunu nasıl kanıtladığımızı anlat.
3. Canlıdaki sürümün doğru olduğunu pipeline nasıl anlıyor?
4. Veritabanı neden uygulamanın container'ında değil?
5. Şifreler nerede duruyor, nerede durmuyor?
6. PDD'de bir modülün sırası ne (gereksinim → … → test)?
7. Gereksinim ile invariant farkını bir örnekle anlat.
8. Kapalı piyasaya verilen emre ne olur, blokaj neden var?
9. AI ajanında hatayı kim buluyor, LLM mi Java mı?
10. Kişisel portföy tekliği neden düz UNIQUE ile değil kısmi index ile sağlanıyor?
11. Optimistic locking'i bir örnekle anlat.
12. Bir istek token'la geldiğinde sırayla neler oluyor?
13. Yetkiler neden token'da değil, bunun bedeli ne?
14. 401, 403, 409 ve 422'ye birer örnek ver.
15. Rastgele çalışan simülatörü test nasıl denetliyor, test profilinde neden kapalı?
16. Fiyat değişirken gelen piyasa olayında kilit ne işe yarıyor? 100 → 101 → 95,95 örneğiyle anlat.
17. Akşam 100'den verilen emir sabah 102'den açılırsa ne ödenir, para yetmezse ne olur?
18. Aynı anda gelen iki satıştan neden sadece biri geçer, diğeri hangi kodu alır?
19. Hata olunca her şey geri alınırken reddedilen emir nasıl saklanıyor?
20. Lig bitince sırayla neler oluyor, yarıda hata çıkarsa ne olur?
21. Lig tam biterken gelen emir neden kazananı yanlış hesaplatamıyor?
22. Fiyat değiştiğinde alarmın bildirime dönüşmesine kadar sırayla neler oluyor?
23. Kullanıcı silme ile alarm arasındaki deadlock nasıl oluşuyordu, nasıl çözüldü?
24. Sistemin yöneticisiz kalmasını hangi üç kural engelliyor?
25. Kayıt formu gönderilince tarayıcıdan veritabanına kadar sırayla neler oluyor?
26. `/ligler/1` sayfası yenilenince ne dönüyor, olmayan bir API adresinde ne dönüyor?
27. Buton gizlemek neden güvenlik değil, asıl kontrol nerede?
28. Unit, integration ve E2E testlerinin farkını "yetersiz bakiye" örneğiyle anlat.
29. E2E aşaması React sayfalarını nereden alıyor, neden yeniden derlemiyor?
30. Selenium testinin hafta sonu da aynı sonucu vermesini ne sağlıyor?
31. PR #6'daki hatayı testler neden göremiyor, ajan neden görüyor?
32. 5a, 5b ve "AI - Kırılan Test" ne yapıyor, hangisi deploy'u durdurabiliyor?
33. Test kırılınca beş durum neler, hangilerinde ajan teste dokunuyor?
34. Ajan beklenen sonucu değiştirmek isterse onu ne engelliyor?
35. Gemini'ye ulaşılamazsa sırayla neler oluyor?
36. Ajanın yazdığı test hangi sınavlardan geçiyor, son kararı kim veriyor?
