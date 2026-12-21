---
tags: [borsalig, ydg, gereksinimler]
---

# BorsaLig – Gereksinimler

Bu dosya BorsaLig'in numaralı gereksinimlerini (FR, NFR) ve bozulmaması gereken kurallarını (INV) tek yerde toplar. Testlerin adları, AI test ajanının senaryoları ve eksik test analizi, `docs/prompts/` altındaki prompt dosyalarının "Gereksinimler" bölümü bu numaralara dayanır. Mobil repodaki `02-functional-requirements.md` aynı numaraları kullanıp ekran davranışıyla genişletir, `08-traceability.md` de her numarayı koda ve teste bağlar.

Kaynaklar: `BorsaLig.md` (§8, §11, §12, §13, §21), `docs/PLAN.md` kararları, mobil `docs/PLAN.md` "Backend istekleri". Bu dosya `docs/prompts/03-gereksinimler.md` ile üretildi.

## Numaralama kuralları

- **Fonksiyonel:** `FR-<MODÜL>-NN` (iki haneli, `01`'den başlar). **Fonksiyonel olmayan:** `NFR-<ALAN>-NN`. **Invariant:** `INV-NN`.
- Verilen numara değişmez ve başka bir gereksinime verilmez. Kalkan gereksinim silinmez: metni üstü çizili kalır, sonuna "İptal (tarih, neden)" yazılır. Yeni gereksinim modülün sonuna eklenir.
- Test adı veya `@DisplayName` ilgili numarayı içerir (`FR-TRD-01 yetersiz bakiyeyle alım reddedilir`). AI ajanının eksik test analizi bu numaralara bakar.
- Mobile özel gereksinimler (`FR-MOB`, `NFR-MOB`) bu dosyada değil, mobil 02'dedir. Ortak gereksinimler iki repoda aynı numarayı taşır.
- "İlgili" sütunundaki `B1`, `B2` … numaraları mobil reponun `docs/PLAN.md` dosyasındaki "Backend istekleri" tablosundan gelir.
- Satır sonundaki **(öneri)** işareti: bu kural kaynaklarda yoktu, yazım sırasında önerildi. Kullanıcı onaylayınca işaret kaldırılır.

| Önek | Modül | Önek | Modül |
|---|---|---|---|
| `AUTH` | Kayıt, giriş, kendi hesabı | `PRT` | Portföy ve işlem geçmişi |
| `USR` | Kullanıcı yönetimi (admin) | `LGE` | Ligler |
| `ROLE` | Rol ve yetki yönetimi | `WCH` | İzleme listesi |
| `MKT` | Piyasa, sektör, varlık | `ALR` | Fiyat alarmı |
| `SIM` | Fiyat simülatörü, piyasa saatleri | `NTF` | Bildirim |
| `TRD` | Emir (alım-satım) | `ANN` | Duyuru |
| | | `RPT` | Raporlar |

NFR alanları: `SEC` güvenlik, `API` API sözleşmesi, `TST` test ortamı, `CI` pipeline.

## Roller ve varsayılan yetkiler

Dört global rol vardır: **Admin**, **Piyasa Yöneticisi**, **Yatırımcı**, **İzleyici**. Admin, rol-yetki eşlemesini ekrandan değiştirebilir (FR-ROLE). Bu yüzden gereksinimler rol adına değil **yetki koduna** bağlanır. Aşağıdaki tablo başlangıçtaki eşlemedir.

| Yetki kodu | Admin | Piyasa Yön. | Yatırımcı | İzleyici | Ne için |
|---|:-:|:-:|:-:|:-:|---|
| `USER_READ`, `USER_CREATE`, `USER_UPDATE`, `USER_DELETE` | ✓ | | | | Kullanıcı yönetimi |
| `ROLE_MANAGE` | ✓ | | | | Rol ve yetki yönetimi |
| `MARKET_MANAGE` | ✓ | ✓ | | | Piyasa ekleme, düzenleme, silme |
| `INSTRUMENT_CREATE`, `INSTRUMENT_UPDATE`, `INSTRUMENT_DELETE` | ✓ | ✓ | | | Varlık yönetimi |
| `MARKET_EVENT_TRIGGER` | ✓ | ✓ | | | Piyasa olayı, simülatörü durdurma/başlatma |
| `ANNOUNCEMENT_CREATE`, `ANNOUNCEMENT_UPDATE`, `ANNOUNCEMENT_DELETE` | ✓ | ✓ | | | Duyurular (UPDATE ve DELETE mobil B6 ile eklendi) |
| `REPORT_READ` | ✓ | ✓ | | | Raporlar |
| `ORDER_CREATE`, `ORDER_CANCEL` | | | ✓ | | Emir verme, kendi emrini iptal |
| `PORTFOLIO_READ` | | | ✓ | | Kendi portföyü, emirleri, işlem geçmişi |
| `LEAGUE_CREATE`, `LEAGUE_JOIN` | | | ✓ | | Lig oluşturma, koduyla katılma |
| `LEAGUE_READ` | ✓ | ✓ | ✓ | ✓ | Ligleri ve sıralamayı görme |
| `WATCHLIST_MANAGE` | | | ✓ | | İzleme listesi |
| `ALERT_MANAGE` | | | ✓ | | Fiyat alarmı |

- Piyasaları, varlıkları, duyuruları ve kendi bildirimlerini görmek için yetki kodu gerekmez. Bunlar "Giriş yapmış herkes" olarak yazılır.
- **Lig içi roller:** `OWNER` (ligi kuran; lig başlamadan ayarları düzenler, üye çıkarır) ve `MEMBER`. Global rolden bağımsızdır, `league_members` tablosunda tutulur.

## Ortak kabul kuralları

Aşağıdaki kurallar her gereksinim için geçerlidir. Kabul kriterlerinde tekrar yazılmaz.

| Durum | HTTP | Ne zaman |
|---|---|---|
| Başarılı | 200 | Cevap `RootEntity` (`{ "result": true, "data": … }`) |
| Geçersiz istek | 400 | Eksik alan, yanlış tip, aralık dışı değer (validasyon) |
| Kimlik yok | 401 | Token yok, geçersiz, oynanmış veya süresi dolmuş |
| Yetki yok | 403 | Gerekli yetki kodu yok **ya da kayıt başkasına ait** (sahiplik) |
| Bulunamadı | 404 | İstenen kayıt yok |
| Çakışma | 409 | Benzersizlik ihlali, eşzamanlı güncelleme çakışması |
| İş kuralı | 422 | İstek geçerli ama kural izin vermiyor (yetersiz bakiye, kapalı piyasa …) |

- Bütün hata cevapları `ApiError` formatındadır, 401 ve 403 dahil.
- **Reddedilen istek hiçbir şeyi değiştirmez:** 4xx dönen bir istekten sonra bakiye, pozisyon, emir, işlem ve diğer kayıtlar istekten önceki hâlindedir. **Tek istisna:** iş kuralı nedeniyle 422 ile reddedilen emir, `REJECTED` durumuyla ve ret nedeniyle saklanır (TRD). Bakiye, pozisyon ve işlem kayıtları bu durumda da değişmez.
- Bir istekte birden fazla sorun varsa hangi kodun döneceği tanımlanmaz. Testler tek sorunu olan istekle yazılır.
- "Sahiplik" kaydın, isteği yapan kullanıcıya ait olması demektir. Portföy, emir, izleme listesi, alarm ve bildirim için geçerlidir.

## Emir (TRD)

Yatırımcının kişisel veya lig portföyünden piyasa emriyle (MARKET) alım-satım yapması.

- **Piyasa açıksa** emir hemen, varlığın o anki fiyatından gerçekleşir (`FILLED`).
- **Piyasa kapalıysa** emir bekleyen (`PENDING`) olarak kuyruğa alınır. Piyasa açılınca bekleyen emirler verilme sırasına göre (önce verilen önce), o anki fiyattan gerçekleşir. Kurallar gerçekleşme anında yeniden denetlenir (K10).
- **Emir durumları:** `PENDING` bekliyor · `FILLED` gerçekleşti · `REJECTED` iş kuralı nedeniyle reddedildi, neden saklanır · `CANCELLED` iptal edildi.
- **Blokaj (bankalardaki gibi):** Bekleyen alım emri tutarı kadar nakdi, bekleyen satış emri adedi kadar pozisyonu bloke eder. **Kullanılabilir nakit** = nakit − bloke nakit, **kullanılabilir adet** = adet − bloke adet. Yeni emirler kullanılabilir tutara göre denetlenir. Bloke nakit hâlâ kullanıcınındır: toplam varlık ve sıralama bloke dahil nakitle hesaplanır.
- Bir emrin gerçekleşmesinde nakit, pozisyon, blokaj, emir ve işlem kaydı tek transaction'da değişir.
- İş kuralı nedeniyle reddedilen emir (422, ya da gerçekleşme anında tutmayan kural) `REJECTED` olarak saklanır ve kullanıcının emir geçmişinde görünür. 400, 401, 403 ve 404 ile reddedilen istek emir kaydı oluşturmaz.

**API:** `POST /api/v1/orders` (gövde: `portfolioId`, `instrumentId`, `side` BUY/SELL, `type` MARKET, `quantity`) · `GET /api/v1/orders?portfolioId=` · `POST /api/v1/orders/{id}/cancel` (taslak)

Örneklerde varsayılan: piyasanın komisyon oranı `0,002` (binde 2). Para 2 hane `HALF_UP` ile yuvarlanır (S2).

| No | Gereksinim | Yetki | Kabul kriteri | İlgili |
|---|---|---|---|---|
| FR-TRD-01 | Yetersiz bakiyeyle alım reddedilir | `ORDER_CREATE` + sahiplik | Kullanılabilir nakit < adet × fiyat + komisyon ise 422. Örnek: nakit 1.000, fiyat 100, adet 10 → gereken 1.002 → 422; emir `REJECTED` (neden: yetersiz bakiye) olarak saklanır; nakit 1.000 kalır, pozisyon ve işlem kaydı oluşmaz | INV-01 |
| FR-TRD-02 | Piyasa açıkken yeterli bakiyeyle alım hemen gerçekleşir | `ORDER_CREATE` + sahiplik | 200, emir `FILLED`. Fiyat, emir anındaki güncel fiyattır. Örnek: nakit 10.000, fiyat 100, adet 10 → tutar 1.000, komisyon 2,00, nakit 8.998,00; pozisyon 10 adet; bir işlem kaydı (fiyat 100, adet 10, komisyon 2,00) | INV-01, INV-03 |
| FR-TRD-03 | Komisyon, işlem tutarı × varlığın piyasasındaki komisyon oranıdır | `ORDER_CREATE` + sahiplik | Alım ve satımda uygulanır. Örnek: aynı tutar (1.000) oranı 0,002 olan piyasada 2,00, oranı 0,001 olan piyasada 1,00 komisyon üretir | — |
| FR-TRD-04 | Alımda ortalama maliyet yeniden hesaplanır | `ORDER_CREATE` + sahiplik | Yeni ortalama = (eski adet × eski ortalama + yeni adet × fiyat) / toplam adet. Komisyon ortalamaya katılmaz. Örnek: 10 adet @100 + 10 adet @120 → 20 adet, ortalama 110,00 | INV-03 |
| FR-TRD-05 | Eldeki adet kadar veya daha az satım gerçekleşir | `ORDER_CREATE` + sahiplik | 200. Nakit, adet × fiyat − komisyon kadar artar, adet azalır, ortalama maliyet değişmez. Örnek: 20 adet (ort. 110), 5 adet @130 → tutar 650, komisyon 1,30, nakit +648,70; 15 adet, ortalama 110,00 | INV-02, INV-03 |
| FR-TRD-06 | Adedi 0'a inen pozisyon silinir | `ORDER_CREATE` + sahiplik | Eldeki 15 adedin tamamı satılınca pozisyon kaydı kalmaz, portföy cevabında o varlık görünmez | INV-02 |
| FR-TRD-07 | Elde olandan fazla satış reddedilir | `ORDER_CREATE` + sahiplik | Kullanılabilir adetten fazlası satılamaz: 15 adet varken 16 adet satış 422. Hiç pozisyon yokken satış 422. Emir `REJECTED` olarak saklanır; adet ve nakit değişmez | INV-02 |
| FR-TRD-08 | Miktar en az 1 olan bir tam sayı olmalıdır | `ORDER_CREATE` + sahiplik | Miktar 0, negatif, ondalık (1,5) veya eksik ise 400 | — |
| FR-TRD-09 | Sadece piyasa emri (MARKET) kabul edilir | `ORDER_CREATE` + sahiplik | `type` MARKET dışında bir değerse 400 | — |
| FR-TRD-10 | Kapalı piyasada verilen emir bekleyen emir olarak kuyruğa alınır | `ORDER_CREATE` + sahiplik | Emir anı (Clock) piyasanın açık saatleri dışındaysa 200, emir `PENDING`. İşlem kaydı oluşmaz, nakit ve adet düşmez, ama tutar veya adet bloke edilir (FR-TRD-25, 26). Verilirken FR-TRD-01 ve FR-TRD-07 son fiyatla denetlenir, tutmuyorsa 422 (piyasa saatleri FR-SIM'de) | INV-06 |
| FR-TRD-11 | Pasif varlık için emir reddedilir | `ORDER_CREATE` + sahiplik | Varlık pasifse 422, emir `REJECTED` olarak saklanır | — |
| FR-TRD-12 | Var olmayan varlık veya portföyle emir reddedilir | `ORDER_CREATE` | `instrumentId` veya `portfolioId` yoksa 404 | — |
| FR-TRD-13 | Bitmiş ligin portföyüyle emir reddedilir | `ORDER_CREATE` + sahiplik | Lig durumu FINISHED ise 422, emir `REJECTED` olarak saklanır | INV-06 |
| FR-TRD-14 | Başlamamış ligin portföyüyle emir reddedilir | `ORDER_CREATE` + sahiplik | Ligin başlangıç zamanı gelmemişse 422, emir `REJECTED` olarak saklanır | INV-04 |
| FR-TRD-15 | Ligin izin vermediği piyasadaki varlık için emir reddedilir | `ORDER_CREATE` + sahiplik | Varlığın piyasası ligin izinli piyasaları (`league_markets`) arasında değilse 422, emir `REJECTED` olarak saklanır. Kişisel portföyde bu kısıt yoktur | — |
| FR-TRD-16 | Başkasının portföyüyle emir reddedilir | `ORDER_CREATE` | Portföy isteği yapan kullanıcıya ait değilse 403. O portföyün nakdi ve pozisyonları değişmez | INV-07 |
| FR-TRD-17 | `ORDER_CREATE` yetkisi olmayan kullanıcı emir veremez | — | İzleyici, Admin veya Piyasa Yöneticisi tokenıyla geçerli bir emir 403 alır | INV-08 |
| FR-TRD-18 | Kullanıcı kendi portföyünün emirlerini listeler | `PORTFOLIO_READ` + sahiplik | 200, sayfalı, yeniden eskiye. Her emirde varlık, yön, adet, durum, verilme zamanı; `FILLED` ise fiyat, komisyon ve gerçekleşme zamanı; `REJECTED` ise ret nedeni. `PENDING`, `REJECTED` ve `CANCELLED` emirler de listede görünür. Başkasının `portfolioId`'si 403 | INV-07, B9 |
| FR-TRD-19 | Aynı portföye eşzamanlı emirler bakiyeyi veya adedi negatife düşüremez | `ORDER_CREATE` + sahiplik | 10 adet varken aynı anda iki adet-10 satış: tam olarak biri 200, diğeri 409 ya da 422; son adet 0, nakit tek satış kadar artmış. Nakit 1.000 iken aynı anda iki adet-6 @100 alım: tam olarak biri başarılı, nakit ≥ 0 | INV-01, INV-02 |
| FR-TRD-20 | Piyasa açılınca bekleyen emirler verilme sırasına göre gerçekleşir | — (zamanlanmış görev) | Piyasa açık hâle geldiğinde o piyasanın `PENDING` emirleri verilme zamanına göre (eşitse küçük id önce) işlenir. Fiyat, gerçekleşme anındaki güncel fiyattır. Emir `FILLED` olur, FR-TRD-02…06'daki hesaplar uygulanır. Örnek: kapalıyken 10 adet alım, açılışta fiyat 105 → tutar 1.050, komisyon 2,10, nakit 1.052,10 azalır | INV-01, INV-06 |
| FR-TRD-21 | Gerçekleşme anında kural tutmayan bekleyen emir reddedilir | — (zamanlanmış görev) | Emrin kendi blokajı çözülür, sonra FR-TRD-01, 07, 11, 13 ve 15 gerçekleşme anındaki fiyatla yeniden denetlenir (diğer bekleyen emirlerin blokajı kullanılabilir tutardan düşülmüş olarak). Tutmayan emir `REJECTED` olur ve neden saklanır; nakit ve pozisyon değişmez. Örnek: nakit 1.000; verilirken fiyat 99 (gereken 991,98, kabul edildi), açılışta 101 (gereken 1.012,02) → `REJECTED` | INV-01, INV-02 |
| FR-TRD-22 | Kullanıcı kendi bekleyen emrini iptal eder | `ORDER_CANCEL` + sahiplik | `PENDING` emir için 200, emir `CANCELLED`, blokajı çözülür; nakit ve adet değişmez. Başkasının emri 403 | INV-07 |
| FR-TRD-23 | Bekleyen olmayan emir iptal edilemez | `ORDER_CANCEL` + sahiplik | `FILLED`, `REJECTED` veya `CANCELLED` emri iptal etme isteği 422; emir değişmez | — |
| FR-TRD-24 | Lig bitince o ligin bekleyen emirleri iptal edilir | — (lig bitişi) | Lig `FINISHED` olduğunda o ligin portföylerindeki `PENDING` emirler `CANCELLED` olur, blokajları çözülür | INV-06 |
| FR-TRD-25 | Bekleyen alım emri tutarı nakitte bloke edilir | `ORDER_CREATE` + sahiplik | Bloke = adet × son fiyat + komisyon. Örnek: nakit 1.000, 5 adet @100 bekleyen alım → bloke 501,00, kullanılabilir nakit 499,00, nakit 1.000 kalır. Ardından ikinci bir 5 adet @100 alım (gereken 501,00 > 499,00) → 422, `REJECTED` | INV-01 |
| FR-TRD-26 | Bekleyen satış emri adedi bloke edilir | `ORDER_CREATE` + sahiplik | Örnek: 10 adet varken 6 adetlik bekleyen satış → bloke 6, kullanılabilir 4, adet 10 kalır. Ardından 5 adetlik satış → 422, `REJECTED` | INV-02 |
| FR-TRD-27 | Blokaj, emir gerçekleşince, reddedilince veya iptal edilince çözülür | — | Gerçekleşmede blokaj çözülür ve gerçek tutar düşülür. Örnek: FR-TRD-25'teki emir açılışta 98'den gerçekleşir → tutar 490, komisyon 0,98; nakit 509,02, bloke 0. Ret veya iptalde bloke 0 olur, nakit 1.000 kalır. Hiçbir durumda bloke nakdi ve bloke adedi eksiye düşmez, nakdi ve adedi aşmaz | INV-01, INV-02 |

## Fonksiyonel olmayan gereksinimler

_P-3.6 ile doldurulacak._

## Invariant'lar

_P-3.7 ile doldurulacak._

## Kapsam dışı

Aşağıdakiler bilerek yapılmaz ve gereksinim numarası almaz (`BorsaLig.md` §21, `AGENTS.md` kesin kural 5):

- Limit emir ve diğer emir tipleri (sadece MARKET)
- Gerçek piyasa verisi (fiyatlar kendi simülatörümüzden gelir)
- WebSocket (istemciler periyodik istek atar)
- Push bildirim (uygulama içi bildirim yeterli)
- Flutter web, iOS
- Refresh token, kullanıcıya özel lig daveti, günlük sıralama geçmişi (isteğe bağlı tablolar)
- Ayrı bir test/staging ortamı (kod dondurma kuralı yeterli)

## Açık sorular

| # | Soru | Öneri | Durum |
|---|---|---|---|
| S1 | Sadece piyasa emri var ve emir anında gerçekleşiyor. Kapalı piyasaya emir reddedilirse iptal edilecek bekleyen emir hiç oluşmaz. `ORDER_CANCEL` ne işe yarar? | (a) İptali kaldırmak. (b) Kapalı piyasada emri kuyruğa almak | **Kapandı (21 Ara): (b).** Gerçek borsadaki gibi emir `PENDING` bekler, piyasa açılınca sırayla gerçekleşir (FR-TRD-10, 20–24). `PLAN.md` K10, `BorsaLig.md` §12 ve INV-06 güncellendi |
| S2 | Tutarlar ve komisyon kaç haneye, hangi yöntemle yuvarlanır? | Para 2 hane `HALF_UP`, fiyat 4 hane | **Kapandı (21 Ara): öneri kabul.** P-3.6'da NFR-API'ye yazılacak |
| S3 | FR-TRD-14 (başlamamış ligde emir yok) kaynaklarda yoktu | Kural olarak kalsın | **Kapandı (21 Ara): öneri kabul,** "(öneri)" işareti kaldırıldı |
| S4 | İş kuralı nedeniyle reddedilen emir saklansın mı? | Saklanmasın | **Kapandı (21 Ara): saklansın.** Midas'taki gibi `REJECTED` durumu ve ret nedeniyle emir geçmişinde görünür. Ortak kurala istisna olarak yazıldı. 400/401/403/404 kayıt oluşturmaz |
| S5 | Bekleyen emir nakdi ve adedi bloke etsin mi? | Etmesin | **Kapandı (21 Ara): bloke etsin,** bankalardaki gibi. Kullanılabilir nakit ve kullanılabilir adet kavramları eklendi (FR-TRD-25…27). Portföy cevabında bu alanlar P-3.3'te (PRT) yazılacak |
| S6 | FR-TRD-24 (lig bitince bekleyen emirler iptal) kaynaklarda yoktu | Kalsın | **Kapandı (21 Ara): öneri kabul,** "(öneri)" işareti kaldırıldı |
