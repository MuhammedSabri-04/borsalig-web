# 03 – Gereksinimler

**Amaç:** Projenin numaralı fonksiyonel gereksinimlerini (FR), fonksiyonel olmayan gereksinimlerini (NFR) ve 8 invariant'ını (INV) tek dosyada, test edilebilir biçimde yazmak: `docs/requirements.md`.

**Bağlam:** Bu kümede kod yazılmaz, sadece doküman çıkar. Faz 0–1'de iskelet ve pipeline hazırlandı. Çıkan dosya şunların kaynağı olur: sonraki bütün prompt kümelerinin (04–13) "Gereksinimler" bölümü, test adları, AI ajanının senaryo üretimi ve eksik test analizi, mobil `02-functional-requirements.md` ve `10-traceability.md`. `README.md`'deki genel sistem bağlamı her prompt'un başına eklenir.

**Gereksinimler:** Bu küme gereksinimleri kendisi üretir. Karşıladığı ödev şartları:
- YDG "AI Agent Test": gereksinimlerden senaryo üretme ve eksik testleri bulma.
- Mobil PDD: önce gereksinim, sonra kod.

**Referans dokümanlar:**

| Dosya | Bölüm | Neden |
|---|---|---|
| `BorsaLig.md` | §8 Roller ve yetkiler | Yetki kodları ve matris |
| | §9 Veri modeli | P-3.8 kontrolü |
| | §11 API taslağı | Endpoint listesi |
| | §12 İş kuralları ve invariant'lar | FR ve INV'lerin ana kaynağı |
| | §13 Fiyat simülatörü | FR-SIM |
| | §14 Test stratejisi, §16 AI test ajanı | NFR-TST, invariant'ların denetim yolu |
| | §21 Zorunlu olmayanlar | Kapsam dışı |
| `docs/PLAN.md` | Kararlar tablosu | Sonradan verilen kararlar. `BorsaLig.md` ile çelişirse `PLAN.md` geçerli |
| `AGENTS.md` | Mobil istemci, Kesin kurallar | API sözleşmesi, test endpoint'leri |
| `YDG.txt` | Tamamı (kısa) | Pipeline şartları → NFR-CI |
| `c:\borsalig-mobil\docs\PLAN.md` | Kararlar (M5, M13), Ekranlar, Backend istekleri (B1–B16) | Mobilin backend'den beklediği |

**Bu kümede verilen kararlar** (21 Ara, kullanıcı onayıyla):
- **Modül önekleri:** `AUTH`, `USR`, `ROLE`, `MKT`, `SIM`, `TRD`, `PRT`, `LGE`, `WCH`, `ALR`, `NTF`, `ANN`, `RPT`.
- **NFR alanları:** `SEC`, `API`, `TST`, `CI`.
- **Mobile özel gereksinimler** (`FR-MOB`, `NFR-MOB`) bu dosyaya girmez (mobil M13).
- **Format:** modül başına bir tablo.
- **Mobil istekleri:** B1–B13 gereksinim olarak girer, "İlgili" sütununda B numarasıyla gösterilir. B14–B16 süreçle ilgili, `PLAN.md`'ye gider.
- **K5:** Flyway. P-3.8 bunu `PLAN.md`'ye yazar.

**P-3.1 sonrasında verilen kararlar** (21 Ara, açık sorular S1–S4):
- **S1 → K10:** Kapalı piyasada verilen emir reddedilmez, `PENDING` olarak kuyruğa alınır. Piyasa açılınca verilme sırasına göre o anki fiyattan gerçekleşir, kurallar yeniden denetlenir. Bekleyen emir iptal edilebilir. INV-06'nın anlamı buna göre değişti (`BorsaLig.md` §12 güncellendi).
- **S2:** Para 2 hane `HALF_UP`, fiyat 4 hane.
- **S3:** Başlamamış ligde emir verilemez (FR-TRD-14) kesinleşti.
- **S4:** İş kuralı nedeniyle reddedilen emir `REJECTED` durumu ve ret nedeniyle saklanır.
- **S5:** Bekleyen emir nakdi veya adedi bloke eder. Kullanılabilir nakit = nakit − bloke nakit, kullanılabilir adet = adet − bloke adet. Toplam varlık bloke dahil nakitle hesaplanır.
- **S6:** Lig bitince o ligin bekleyen emirleri iptal edilir (FR-TRD-24).

## Promptlar

### P-3.1 – Dosya iskeleti ve emir modülü (TRD)
```text
docs/requirements.md dosyasını oluştur. Referans dokümanları oku; BorsaLig.md'nin sadece listelenen bölümlerini oku. Bu adımda yalnızca dosyanın iskeletini ve emir modülünü (TRD) yaz, diğer modülleri yazma. Bitince dur ve kullanıcıya göster.

Dosya şu bölümlerden, bu sırayla oluşur:
1. Obsidian frontmatter (tags: [borsalig, ydg, gereksinimler]) ve 3-4 cümlelik giriş: dosyanın amacı ve onu kimlerin kullandığı (testler, AI test ajanı, mobil 02 ve 08, docs/prompts/ dosyaları).
2. "Numaralama kuralları":
   - Fonksiyonel: FR-<MODÜL>-NN (iki haneli, 01'den başlar). Fonksiyonel olmayan: NFR-<ALAN>-NN. Invariant: INV-NN.
   - Verilen numara değişmez, başka bir gereksinime verilmez. Kalkan gereksinim silinmez: metni üstü çizili kalır, sonuna "İptal (tarih, neden)" yazılır. Yeni gereksinim modülün sonuna eklenir.
   - Test adı veya @DisplayName ilgili numarayı içerir. AI ajanının eksik test analizi bu numaralara bakar.
   - Mobile özel gereksinimler (FR-MOB, NFR-MOB) bu dosyada değil, mobil 02'dedir. Ortak gereksinimler iki repoda aynı numarayı taşır.
   - "İlgili" sütunundaki B1, B2 … numaraları mobil reponun docs/PLAN.md "Backend istekleri" tablosundandır.
3. "Roller ve varsayılan yetkiler": 4 global rol (Admin, Piyasa Yöneticisi, Yatırımcı, İzleyici). Tek tablo: satırlar yetki kodu, sütunlar roller, hücrede varsayılan olarak o rolün o kodu alıp almadığı. Kaynak BorsaLig.md §8. Mobil B6 için ANNOUNCEMENT_UPDATE ve ANNOUNCEMENT_DELETE eklenir. Admin rol-yetki eşlemesini değiştirebildiği için gereksinimler rol adına değil yetki koduna bağlanır; bunu bir cümleyle yaz. Lig içi roller (OWNER, MEMBER) ayrıca belirtilir.
4. "Ortak kabul kuralları":
   - HTTP kodları: 400 geçersiz istek (validasyon), 401 token yok / geçersiz / süresi dolmuş, 403 yetki kodu yok veya kayıt başkasına ait, 404 kayıt yok, 409 çakışma (benzersizlik, eşzamanlı güncelleme), 422 iş kuralı ihlali.
   - Bütün hata cevapları ApiError formatındadır, 401 ve 403 dahil.
   - Reddedilen bir istek veritabanında hiçbir şeyi değiştirmez. Kabul kriterinde ayrıca yazılmasa da geçerlidir.
5. Modül bölümleri. Bu adımda sadece TRD.
6. "Fonksiyonel olmayan gereksinimler" (şimdilik boş başlık, P-3.6 dolduracak).
7. "Invariant'lar" (şimdilik boş başlık, P-3.7 dolduracak).
8. "Kapsam dışı": BorsaLig.md §21 ve AGENTS.md kesin kural 5'teki maddeler, numara verilmeden.
9. "Açık sorular": belirsiz kalan noktalar. Her madde: soru, öneri, durum (Açık / Kapandı tarih).

Her modül bölümünün yapısı:
- Başlık: "## <Modül adı> (<ÖNEK>)"
- 1-2 cümle kapsam.
- "API:" satırı: modülün endpoint'leri (BorsaLig.md §11 ve mobil B istekleri). Kesinleşmemiş olanların yanına "(taslak)" yazılır.
- Tablo: | No | Gereksinim | Yetki | Kabul kriteri | İlgili |
  - Gereksinim: tek cümle, tek davranış. Olumlu durum ve her ret nedeni ayrı satırdır.
  - Yetki: yetki kodu (ORDER_CREATE), "Giriş yapmış herkes" veya "Girişsiz". Sahiplik gerekiyorsa "+ sahiplik".
  - Kabul kriteri: ölçülebilir sonuç, yani HTTP kodu ve gözlenen durum (bakiye, adet, kayıt sayısı, cevap alanları). Hesap gerekiyorsa küçük bir sayısal örnek ver (ör. "fiyat 100, adet 10, komisyon oranı 0,002 → nakit 1.002 azalır"). "Doğru çalışır" gibi ölçülemeyen ifade yazma.
  - İlgili: korunan invariant (INV-01), mobil istek (B11), başka FR. Yoksa "—".

Emir modülü (TRD) BorsaLig.md §12 "Emirler" bölümünden ve 1, 2, 6, 7, 8 numaralı invariant'lardan çıkar. En az şunları kapsar:
- başarılı alım: nakit düşer, pozisyon oluşur veya artar, emir ve işlem kaydı oluşur, komisyon hesaplanır
- başarılı satım
- ortalama maliyet: alımda yeniden hesaplanır, satışta değişmez
- adedi 0'a inen pozisyonun silinmesi
- yetersiz bakiye
- elde olandan fazla satış
- 0, negatif veya ondalık miktar
- kapalı piyasa
- pasif varlık
- biten lig
- ligin izin vermediği piyasa
- başkasının portföyüyle emir
- yetkisiz rol (403)
- emir listesi (sadece kendi emirleri)
- aynı portföye aynı anda iki emir (optimistic locking)
FR-TRD-01 "yetersiz bakiyeyle alım reddedilir" olsun, çünkü AGENTS.md ve BorsaLig.md §19'daki örnekler bu numarayı kullanıyor.

Kaynaklarda olmayan bir kural eklersen satırın sonuna "(öneri)" yaz; kullanıcı onaylamadan kesinleşmez. Belirsiz bir noktayı uydurma, "Açık sorular"a yaz. Bilinen açık nokta: Sadece piyasa emri olduğu için emir anında gerçekleşiyor. O hâlde "kendi emrini iptal" (ORDER_CANCEL) hangi durumda anlamlı?

Bitince verdiğin numaraları ve açık soruları kısaca özetle, sonra dur.
```

### P-3.2 – Kimlik, kullanıcı ve rol (AUTH, USR, ROLE)
```text
docs/requirements.md'ye P-3.1'deki biçimle üç modül ekle. Mevcut numaralara dokunma.

AUTH – kayıt, giriş, çıkış, kendi hesabı:
- Kayıt: e-posta benzersizdir (409). Şifre kuralını (en az uzunluk) öneri olarak yaz. Kayıtta rol her zaman Yatırımcı olur, istekteki rol alanı yok sayılır (B4).
- Giriş: başarılı giriş cevabında token, expiresAt ve user{id, email, displayName, role, permissions[]} bulunur (B1). Token 24 saat geçerlidir (mobil M5). Yanlış şifre ve olmayan e-posta aynı 401 mesajını döner. Pasif kullanıcı giriş yapamaz.
- Korunan bir endpoint'e tokensız, oynanmış veya süresi dolmuş tokenla gelen istek ApiError formatında 401 alır.
- Kendi hesabı: GET /users/me, PUT /users/me (displayName), PUT /users/me/password (eski şifre doğru olmalı) (B2).
- Çıkış: JWT durumsuz olduğu için sunucunun ne yapacağı belli değil. "Açık sorular"a yaz.

USR – admin kullanıcı yönetimi (USER_READ, USER_CREATE, USER_UPDATE, USER_DELETE):
- Listeleme (sayfalı), detay, rol değiştirme, pasifleştirme.
- Admin kendini pasifleştiremez ve kendi rolünü düşüremez (öneri).
- Kullanıcının emir ve lig geçmişi var. "Silme" ile "pasifleştirme" arasındaki farkı "Açık sorular"a yaz.

ROLE – rol ve yetki yönetimi (ROLE_MANAGE):
- Rolleri ve yetkileri listeleme, bir role yetki ekleme ve çıkarma.
- Değişiklik, oturumu açık kullanıcıda bir sonraki istekte etkili olur; yeniden giriş gerekmez (B3). Kabul kriteri: yetkisi alınan kullanıcının aynı tokenla attığı bir sonraki istek 403 alır.

Bitince özetle, sonra dur.
```

### P-3.3 – Piyasa, simülatör ve portföy (MKT, SIM, PRT)
```text
docs/requirements.md'ye P-3.1'deki biçimle üç modül ekle. Mevcut numaralara dokunma.

MKT – piyasa, sektör, varlık:
- Listeleme ve filtre (giriş yapmış herkes): market, sector ve q parametreleri. Varlık detayı.
- Fiyat geçmişi: GET /instruments/{id}/prices?limit= son N kaydı döner (B12). Sıranın yeniden eskiye mi, eskiden yeniye mi olduğunu açıkça yaz.
- Yönetim (MARKET_MANAGE, INSTRUMENT_CREATE, INSTRUMENT_UPDATE, INSTRUMENT_DELETE): piyasa ve varlık ekleme, düzenleme, silme.
- Aynı sembol iki kez olamaz (409).
- Emri veya pozisyonu olan varlık silinmez, pasifleştirilir (öneri).
- Açılış ve kapanış saati ile komisyon oranı piyasanın alanıdır.

SIM – fiyat simülatörü ve piyasa saatleri:
- Simülatör kuralları (BorsaLig.md §13):
  - fiyat sıfıra veya altına düşmez
  - tek adımdaki değişimin bir sınırı vardır
  - fiyat geçmişine dakikada bir yazılır
  - seed'li Random kullanılır: aynı seed aynı fiyat dizisini üretir
  - test ve ci profilinde simülatör kapalıdır
- Piyasa açık mı kuralı Clock ile hesaplanır. Sınırları açıkça yaz (ör. açılış anı dahil, kapanış anı hariç).
- Piyasa olayı (MARKET_EVENT_TRIGGER): bir sektörde veya piyasada yüzde değişim.
- Simülatörü durdurma, başlatma ve durumunu okuma: GET /admin/simulator (B13).
- Simülatör kuralları API'den değil unit testle doğrulanır. Kabul kriterini buna göre yaz.

PRT – portföy ve işlem geçmişi (PORTFOLIO_READ + sahiplik):
- Kişisel portföy (leagueId yok) ve lig portföyü.
- Cevapta hesaplanmış alanlar bulunur, mobil bu hesapları kendisi yapmaz (B11):
  - nakit, bloke nakit, kullanılabilir nakit ve toplam değer (S5)
  - her pozisyon için adet, bloke adet, kullanılabilir adet, ortalama maliyet, güncel fiyat, güncel değer, kâr/zarar ve yüzdesi
  - toplam değerde bloke nakit de sayılır (kullanıcının parasıdır)
- Toplam değer = nakit + Σ adet × güncel fiyat (INV-03). Bir sayısal örnek ver.
- Başkasının portföyüne erişim 403 alır (INV-07).
- İşlem geçmişi (trades).
- Kişisel portföy ne zaman ve hangi bakiyeyle açılıyor? Kaynaklarda yoksa "Açık sorular"a yaz.

Bitince özetle, sonra dur.
```

### P-3.4 – Ligler (LGE)
```text
docs/requirements.md'ye P-3.1'deki biçimle lig modülünü ekle. Kaynak: BorsaLig.md §12 "Ligler" bölümü ve 4, 5, 6 numaralı invariant'lar. Mevcut numaralara dokunma.

- Lig oluşturma (LEAGUE_CREATE):
  - Alanlar: ad, başlangıç bakiyesi, başlangıç ve bitiş zamanı, izinli piyasalar.
  - Oluşturan OWNER olur, davet kodu üretilir.
  - Validasyon: bitiş başlangıçtan sonra, bakiye > 0, en az bir piyasa.
- Lig durumları (ör. PENDING, ACTIVE, FINISHED): geçişlerin zamana (Clock) göre nasıl olduğunu açıkça yaz.
- Davet koduyla katılma (LEAGUE_JOIN):
  - Geçersiz kod 404 alır.
  - Lig başlamışsa veya bittiyse 422 alır.
  - Aynı kullanıcı ikinci kez katılamaz (409).
  - Katılan her üyeye starting_balance ile ayrı bir portföy açılır (INV-04).
- OWNER yetkileri:
  - Lig başlamadan ayarları düzenler ve üye çıkarır.
  - OWNER olmayan biri denerse 403 alır.
  - Lig başladıktan sonra 422 döner.
- Listeleme: GET /leagues. Varsayılan scope=mine, scope=all ile bütün ligler (LEAGUE_READ) (B5).
- Sıralama (LEAGUE_READ):
  - Toplam varlık = nakit + Σ adet × güncel fiyat, büyükten küçüğe dizilir.
  - Eşitlikte önce katılan öndedir (INV-05).
  - Ajanın sıralamayı API'den denetleyebilmesi için cevapta her üyenin sırası, kullanıcısı, toplam değeri ve katılma zamanı bulunur.
  - Eşitlik içeren bir sayısal örnek ver.
- Bitiş:
  - Bitiş zamanı gelince zamanlanmış görev ligi FINISHED yapar, kazananı belirler ve her üyeye bildirim oluşturur.
  - Biten ligde emir verilemez (TRD'deki ilgili FR'ye atıf yap).
  - Test ortamında /api/test/leagues/{id}/finish aynı işi yapar (NFR-TST'ye atıf yap).

Bitince özetle, sonra dur.
```

### P-3.5 – İzleme listesi, alarm, bildirim, duyuru, rapor (WCH, ALR, NTF, ANN, RPT)
```text
docs/requirements.md'ye P-3.1'deki biçimle beş modül ekle. Mevcut numaralara dokunma.

WCH – izleme listesi (WATCHLIST_MANAGE + sahiplik):
- Liste oluşturma, adını değiştirme, silme.
- Varlık ekleme ve çıkarma. Aynı listede aynı varlık bir kez olur (409).

ALR – fiyat alarmı (ALERT_MANAGE + sahiplik):
- Koşul ABOVE veya BELOW, hedef fiyat > 0.
- Koşul sağlanınca alarm bir kez tetiklenir: bildirim oluşturur, pasifleşir, triggered_at dolar. Tekrar tetiklenmez.
- Fiyat hedefe tam eşit olduğunda ne olacağını açıkça yaz.

NTF – bildirim (giriş yapmış herkes, sadece kendi bildirimleri):
- Listeleme: sayfalı, yeniden eskiye.
- Okundu işaretleme: PUT /notifications/{id}/read
- Hepsini okundu yapma: PUT /notifications/read-all
- Okunmamış sayısı: GET /notifications/unread-count (B8)

ANN – duyuru:
- Listeleme: giriş yapmış herkes, yeniden eskiye.
- Oluşturma, düzenleme, silme: ANNOUNCEMENT_CREATE, ANNOUNCEMENT_UPDATE, ANNOUNCEMENT_DELETE (B6).

RPT – rapor (REPORT_READ):
- GET /admin/reports şu alanları döner (B7): userCount, activeLeagueCount, todayTradeCount, todayVolume, topInstruments[{symbol, tradeCount}], volumeByMarket[{marketCode, volume}].
- "Bugün" Clock'a göre hesaplanır. Hacim = Σ işlem fiyatı × adet. Küçük bir sayısal örnek ver.

Bitince özetle, sonra dur.
```

### P-3.6 – Fonksiyonel olmayan gereksinimler (SEC, API, TST, CI)
```text
docs/requirements.md'de "Fonksiyonel olmayan gereksinimler" bölümünü doldur. Tablo biçimi aynıdır, yalnız "Yetki" sütununun yerine "Doğrulama" sütunu gelir: gereksinimi hangi test türü veya pipeline adımı doğruluyor.

NFR-SEC – güvenlik:
- Şifreler BCrypt ile saklanır.
- JWT secret, veritabanı şifresi ve API anahtarı koda veya yml'e yazılmaz.
- /api/** JWT ile korunur. Statik dosyalar ve /actuator/health açıktır.
- /api/test/** yalnızca test ve ci profilinde vardır, canlıda 404 döner.
- Yetki kontrolü backend'de yapılır. Arayüzün butonu gizlemesi yeterli sayılmaz.
- CORS kapalıdır.

NFR-API – API sözleşmesi:
- Cevaplar RootEntity, hatalar ApiError formatındadır (401 ve 403 dahil).
- /api/v1 altındaki alanlar değiştirilmez veya silinmez, sadece yeni alan eklenir.
- Liste endpoint'leri page ve size alır, sayfa formatı sabittir: content, page, size, totalElements, totalPages (B9).
- Validasyon hatasında ApiError içinde alan bazlı bir liste döner: [{field, message}] (B10).
- Swagger: /swagger-ui ve /v3/api-docs.
- Para ve fiyat ondalık (BigDecimal). Yuvarlama kuralını (kaç hane, hangi yöntem) yaz; belli değilse "Açık sorular"a ekle.
- Hiçbir API isteği 500 döndürmez, hatalı istek 4xx alır (Faz 10).

NFR-TST – test ortamı:
- test ve ci profilinde simülatör kapalıdır, fiyatı test belirler (/api/test/prices/{symbol}).
- Zaman Clock ile sabitlenir.
- Testler canlı veritabanına bağlanmaz.
- ci profilinde her rolden hazır bir test kullanıcısı bulunur.
- Integration ve E2E testleri PostgreSQL 16 kullanır (Testcontainers), canlıyla aynı sürüm.

NFR-CI – pipeline (YDG.txt):
- Push pipeline'ı tetikler. Aşamalar: Build → Unit → Integration → E2E → AI Agent → Deploy.
- Bir aşama kırılırsa sonrakiler çalışmaz ve deploy olmaz.
- Test sonuçları GitHub'da rapor olarak görünür.
- Deploy'dan sonra canlıdaki commit, test edilen commit ile karşılaştırılır.
- AI ajanı invariant ihlali, 5xx cevabı veya tutmayan sabit senaryo bulursa, ya da hiç çalışamazsa pipeline'ı durdurur. LLM'in şüphesi ve eksik test listesi durdurmaz, rapora yazılır (Faz 10, K14).
- LLM'e ulaşılamazsa ajan yeniden dener ve kural ihlalinden ayrı, açık bir hata verir (BorsaLig.md §16). Kesinti deploy'u tek başına durdurmaz: yedek model, o da yoksa LLM'siz sabit senaryolar çalışır. Anahtar hatası durdurur (Faz 10, K15).
- AI ajanının yazdığı testler Java'nın sınavından geçip PR olur; kırılan test, gereksinimi değişmediyse beklentisi değiştirilmeden onarılır (Faz 10, K16, K17).

Bitince özetle, sonra dur.
```

### P-3.7 – Invariant'lar
```text
docs/requirements.md'de "Invariant'lar" bölümünü yaz. BorsaLig.md §12'deki 8 invariant aynı sırayla INV-01 … INV-08 olur, anlamları değişmez. INV-06'nın K10'a göre güncellenmiş hâlini kullan: kapalı piyasada emir verilebilir ama işlem (trade) gerçekleşmez, emir kuyrukta bekler. INV-01 ve INV-02'nin denetimine blokajı da ekle: 0 ≤ bloke nakit ≤ nakit, 0 ≤ bloke adet ≤ adet; bloke nakit, o portföyün PENDING alım emirlerinin blokajlarının toplamına eşittir.

Her invariant için:
- Tanım: tek cümle.
- Denetim: AI ajanının Java kodu bunu bir araç çağrısından sonra API üzerinden nasıl kontrol eder? Hangi endpoint, hangi alan, hangi formül? Örnek: INV-03 için portföy cevabındaki totalValue == cashBalance + Σ quantity × currentPrice. API'de gereken alan yoksa onu ilgili FR'nin kabul kriterine ekle ve burada belirt.
- Koruyan gereksinimler: bu invariant'ı bozabilecek işlemlerin FR numaraları.
- Testler: hangi tür (unit, integration, AI ajanı) ve hangi fazda. docs/PLAN.md'deki "Bitti sayılır" satırlarına göre Faz 6 INV-01, 02, 03, 07, 08'i; Faz 7 INV-04, 05, 06'yı korur.

Bölümün sonuna bir kapsama tablosu ekle: her satırda bir INV ve "Koruyan FR'ler" sütunu. FR tablolarındaki "İlgili" sütunu bu tabloyla tutarlı olmalı; tutarsızlık varsa düzelt.

Bitince özetle, sonra dur.
```

### P-3.8 – Tutarlılık, veri modeli kontrolü ve K5
```text
docs/requirements.md'yi kaynaklarla karşılaştır ve sonucu kullanıcıya rapor et. Kullanıcı onay vermeden BorsaLig.md'yi değiştirme.

1. Kapsama: Şunların her biri en az bir FR veya NFR'de karşılanıyor mu?
   - BorsaLig.md §8 yetki matrisindeki her satır
   - §11'deki her endpoint
   - §12'deki her kural
   - mobil B1–B13
   Eksikleri listele ve dosyaya ekle.
2. Veri modeli: Her FR'nin ihtiyaç duyduğu tablo ve alan BorsaLig.md §9'daki 20 tabloda var mı? Eksikler için öneriyi şu tabloyla ver: | Eksik | Hangi FR | Öneri |. Olası eksik örnekleri: duyurunun güncellenme zamanı, emir durum değerleri (PENDING, FILLED, REJECTED, CANCELLED), emrin ret nedeni, blokaj alanları (portföyde bloke nakit, pozisyonda bloke adet, emirde bloke tutar), kullanıcının pasif olması, simülatör durumunun nerede tutulduğu. Kullanıcı onaylarsa BorsaLig.md §9'u güncelle. Tablo sayısı 15'in altına düşmemeli (mobil ödev şartı).
3. K5: docs/PLAN.md Kararlar tablosunda K5'i "✅ Flyway" yap. Nota şunları yaz: canlı veri korunur; şema değişikliği Git'te SQL dosyası olarak izlenir; testlerde ddl-auto=validate kullanıldığı için entity ile şema uyuşmazsa test kırılır.
4. docs/PLAN.md'ye "Mobil backend istekleri" bölümü ekle: B1–B16'nın her biri için karşılayan FR/NFR numarası ve yapılacağı faz. B14–B16 süreç maddeleridir; B15 ve B16 için docs/prompts/README.md'ye atıf yap.
5. "Açık sorular"daki her maddeyi kullanıcıya tek tek sor. Cevaplanan maddenin ilgili satırını güncelle ve maddeyi "Kapandı (tarih)" olarak işaretle.
6. Bu dosyadaki "Doğrulama" tablosunun komutlarını çalıştır ve sonuçları tabloya yaz.
```

## Kabul kriterleri

- **AC-3.1** Her FR ve NFR satırında yetki (veya doğrulama yolu) ile ölçülebilir bir kabul kriteri vardır: HTTP kodu, veri durumu veya hesaplanan değer. "Doğru çalışır" gibi ifade geçmez.
- **AC-3.2** Numaralar benzersizdir ve `FR-<MODÜL>-NN` / `NFR-<ALAN>-NN` / `INV-NN` düzenine uyar. `FR-TRD-01` yetersiz bakiyeyle alım reddidir.
- **AC-3.3** `BorsaLig.md` §8 yetki matrisinin her satırı, §11'deki her endpoint ve §12'deki her kural en az bir gereksinimde karşılanır.
- **AC-3.4** Mobil B1–B13'ün her biri en az bir FR veya NFR satırının "İlgili" sütununda geçer.
- **AC-3.5** 8 invariant `BorsaLig.md` §12 ile aynı anlamdadır. Her birinin API üzerinden bir denetim yolu ve en az bir koruyan FR'si vardır. Kapsama tablosu FR tablolarıyla tutarlıdır.
- **AC-3.6** Kapsam dışı maddeler (§21, AGENTS.md kesin kural 5) gereksinim olarak girmemiştir. Mobile özel gereksinim (`FR-MOB`) yoktur.
- **AC-3.7** Kaynaklarda olmayan her kural "(öneri)" olarak işaretlidir ya da kullanıcı onayıyla kesinleşmiştir.
- **AC-3.8** Veri modeli kontrolünün sonucu kullanıcıya raporlandı. K5 `PLAN.md`'de "✅ Flyway". B1–B16 eşlemesi `PLAN.md`'de.
- **AC-3.9** "Açık sorular"daki her madde ya kapandı ya da kullanıcının kararıyla, tarihli olarak açık bırakıldı.

## Kapsam dışı

- Ekran davranışı (yükleniyor/boş/hata durumları, navigasyon). Bunlar mobil 02'de ve Faz 9 React prompt'unda yazılır.
- Endpoint'lerin kesin istek/cevap şeması. Faz 4–8'de koddan Swagger'a çıkar.
- `MessageType` adları (ör. `INSUFFICIENT_BALANCE`). Gereksinim HTTP kodunu söyler, hata türünün adı kod yazılırken verilir.
- Kod ve test yazmak.

## Çıktılar

- `docs/requirements.md` (yeni)
- `docs/PLAN.md`: K5, "Mobil backend istekleri" bölümü, Faz 2 kutuları
- `BorsaLig.md` §9: sadece kullanıcı onaylarsa
- `docs/prompts/README.md`: izlenebilirlik tablosunda 03 satırı

## Doğrulama

Bash aracında, proje kökünden (komutlar 21 Ara'da örnek bir dosyada denendi):

```bash
f=docs/requirements.md
grep -oE "^\| N?FR-[A-Z]+-[0-9]{2}" $f | sort | uniq -d                     # 1 tekrarlanan numara
grep -cE "^\| N?FR-" $f                                                     # 2 gereksinim sayısı
grep -oE "INV-0[1-8]" $f | sort -u | wc -l                                  # 3 invariant sayısı
for i in $(seq 1 13); do grep -qE "\bB$i\b" $f || echo "B$i eksik"; done    # 4 mobil istekleri
grep -n -i "doğru çalış" $f                                                 # 5 ölçülemez ifade
grep -nE "^\| N?FR-MOB" $f                                                  # 6 mobile özel numara (sadece tablo satırları)
```

7 numaralı kontrol (Python, `python - docs/requirements.md < betik` veya betiği dosyaya kaydedip çalıştır):

```python
import re,sys
s=open(sys.argv[1],encoding='utf-8').read()
rel={}
for l in s.split('\n'):
    r=re.match(r'^\| (N?FR-[A-Z]+-\d{2}) \|',l)
    if not r or r.group(1)=='NFR-CI-06': continue
    last=[c.strip() for c in l.strip().strip('|').split('|')][-1]
    for i in set(re.findall(r'INV-0[1-8]',last)): rel.setdefault(i,set()).add(r.group(1))
tab={}
part=s.split('### Kapsama tablosu')[1]
for l in part.split('\n'):
    r=re.match(r'^\| (INV-0[1-8]) \| ([^|]+) \|',l)
    if not r: continue
    ids=set()
    for grp in r.group(2).split('·'):
        grp=grp.strip(); m=re.match(r'(N?FR-[A-Z]+)-(.*)',grp)
        for n in re.findall(r'\d{2}',m.group(2)): ids.add(f'{m.group(1)}-{n}')
    tab[r.group(1)]=ids
ok=True
for k in sorted(set(rel)|set(tab)):
    a,b=rel.get(k,set()),tab.get(k,set())
    if a!=b: ok=False; print(k,'sadece İlgili:',sorted(a-b),'sadece tablo:',sorted(b-a))
print('tutarlı' if ok else 'TUTARSIZ')
```

| # | Kontrol | Beklenen | Sonuç |
|---|---|---|---|
| 1 | Tekrarlanan numara yok | Boş çıktı | ✅ Boş (21 Ara) |
| 2 | Gereksinim sayısı | Bilgi için | 176: 145 FR, 31 NFR |
| 3 | 8 invariant | `8` | ✅ 8 |
| 4 | B1–B13 eksiksiz | Boş çıktı | ✅ Boş |
| 5 | Ölçülemez ifade yok | Boş çıktı | ✅ Boş |
| 6 | Mobile özel numara yok | Boş çıktı | ✅ Boş |
| 7 | Kapsama tablosu FR'lerin "İlgili" sütunuyla tutarlı | `tutarlı` | ✅ tutarlı |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 21 Ara | P-3.1 | Claude Opus 5.5 (Claude Code, VS Code) | `requirements.md` iskeleti, rol-yetki tablosu, ortak HTTP kuralları, FR-TRD-01…19, açık sorular S1–S4. Başarı kodu mevcut `RestBaseController.ok()`'tan okundu (200) | 6. doğrulama komutu açıklama satırını yakalıyordu, tablo satırlarıyla sınırlandı | |
| 21 Ara | P-3.1 (düzeltme) | Claude Opus 5.5 (Claude Code, VS Code) | Kullanıcının S1–S4 cevaplarıyla güncellendi: emir kuyruğu (FR-TRD-10, yeni FR-TRD-20…24), `REJECTED` saklanıyor, ortak kurala istisna eklendi. S5 ve S6 eklendi. `BorsaLig.md` §12 ve `PLAN.md` K10 güncellendi | Kararlar kullanıcıdan | |
| 21 Ara | P-3.1 (düzeltme) | Claude Opus 5.5 (Claude Code, VS Code) | S5 (blokaj) ve S6 işlendi: FR-TRD-25…27 eklendi, FR-TRD-01, 07, 10, 21, 22, 24 blokaja göre güncellendi. P-3.3, P-3.7, P-3.8 metinlerine blokaj eklendi | Kararlar kullanıcıdan | `a98a365` |
| 21 Ara | P-3.2 | Claude Opus 5.5 (Claude Code, VS Code) | FR-AUTH-01…15, FR-USR-01…08, FR-ROLE-01…06; açık sorular S7 (çıkış), S8 (silme), S9 (roller sabit mi). Modüller dosyada TRD'nin önüne kondu | FR-AUTH-08/09'daki yanlış INV-08 bağı kaldırıldı (401, INV-08 ise 403 ile ilgili) | |
| 21 Ara | P-3.2 (düzeltme) | Claude Opus 5.5 (Claude Code, VS Code) | S7–S9 kapandı (öneriler kabul), AUTH/USR/ROLE'deki "(öneri)" işaretleri kaldırıldı | Kararlar kullanıcıdan | |
| 21 Ara | P-3.3 | Claude Opus 5.5 (Claude Code, VS Code) | FR-MKT-01…13, FR-SIM-01…11, FR-PRT-01…08; açık sorular S10 (para birimi), S11 (hafta sonu), S12 (kişisel portföy bakiyesi). Pasif piyasa ve sektör yönetimi kaynaklarda yoktu, eklendi | FR-SIM-03 ve FR-PRT-01'deki yanlış INV-01 bağları kaldırıldı | |
| 21 Ara | P-3.3 (düzeltme) | Claude Opus 5.5 (Claude Code, VS Code) | S10–S12 kapandı (öneriler kabul): tek sanal para birimi, hafta sonu kuralı FR-SIM-01'e (`weekendOpen`), kişisel portföy 100.000 | Kararlar kullanıcıdan | |
| 21 Ara | P-3.4 | Claude Opus 5.5 (Claude Code, VS Code) | FR-LGE-01…20, lig durumları (PENDING/ACTIVE/FINISHED), açık soru S13 (lig silme, üyenin ayrılması). Veri modeline yeni alan gerekiyor: üyenin bitişteki toplam değeri (FR-LGE-16) | — | |
| 21 Ara | P-3.4 (düzeltme) | Claude Opus 5.5 (Claude Code, VS Code) | S13 kapandı: OWNER başlamamış ligi siler (FR-LGE-21); kullanıcının kararıyla üye ligden ayrılabilir (FR-LGE-22…24, süren ve biten lig ayrıntısı öneri) | Ayrılma kararı kullanıcıdan, ayrıntısı öneri | |
| 21 Ara | P-3.5 | Claude Opus 5.5 (Claude Code, VS Code) | FR-WCH-01…08, FR-ALR-01…09, FR-NTF-01…06, FR-ANN-01…05, FR-RPT-01…04. B1–B13'ün hepsi artık karşılanıyor. Bildirim türleri tanımlandı, bekleyen emir sonucu için bildirim önerildi (FR-NTF-06) | FR-ANN-04'teki olmayan detay endpoint'ine atıf düzeltildi | |
| 21 Ara | P-3.6 | Claude Opus 5.5 (Claude Code, VS Code) | NFR-SEC-01…07, NFR-API-01…08, NFR-TST-01…08, NFR-CI-01…08; açık soru S14 (LLM'e ulaşılamazsa deploy, Faz 10'a bırakıldı). `ApiError` alanları ve pipeline tetikleyicileri mevcut koddan okundu. Kuyruk kararı yüzünden iki yeni test endpoint'i önerildi: saat ayarlama ve bekleyen emirleri işletme (NFR-TST-02, 03) | — | |
| 21 Ara | P-3.7 | Claude Opus 5.5 (Claude Code, VS Code) | INV-01…08: tanım, API üzerinden adım adım denetim, koruyan FR'ler, testler ve faz; kapsama tablosu. Nakit ve adet korunumu (işlem geçmişinden yeniden hesap) denetime eklendi | Kapsama çıkarımında 3 eksik bağ bulundu ve FR tablolarında düzeltildi (FR-LGE-12 → INV-03, FR-PRT-05 → INV-03, FR-TRD-21 → INV-06). Ajan blokaj toplamını denetleyebilsin diye FR-TRD-18'e `reservedAmount` eklendi. Tutarlılık kontrolü (7) yazıldı | |
| 21 Ara | P-3.8 (1, 3, 4, 6) | Claude Opus 5.5 (Claude Code, VS Code) | Kapsama: §11'deki 27 endpoint'in ve §8 matrisinin hepsi karşılanıyor, B1–B13 tamam. §12'deki "tek transaction" kuralına numara verildi (FR-TRD-28). K5 = Flyway, B1–B16 eşlemesi ve B14 notu `PLAN.md`'ye yazıldı. 7 kontrolün hepsi geçti | — | |
| 21 Ara | P-3.8 (2) | Claude Opus 5.5 (Claude Code, VS Code) | Veri modeli kontrolü: 20 tablo korunarak 9 tabloya alan eklendi (blokaj, kuyruk, ret nedeni, lig bitişi ve ayrılma, hafta sonu), benzersizlik kuralları yazıldı. Kullanıcı onayıyla `BorsaLig.md` §9 ve §11 (API taslağı) güncellendi. Açık soru kalmadı, S14 Faz 10'a bırakıldı | Onay kullanıcıdan | |
| 21 Ara | P-3.3, P-3.4 (düzeltme, mobil B17) | Claude Opus 5.5 (Claude Code, VS Code) | G1 sırasında mobilden gelen B17: FR-PRT-02'ye `leagueStatus` ve `leftAt`; ayrılan üyenin portföyü ve ligi listelerde kalır (FR-PRT-02, FR-LGE-10, 23). Bulunan çelişki için FR-LGE-25 eklendi: API'deki lig durumu saate göre hesaplanır, bitiş görevi beklenmez (FR-LGE-18 ile tutarlı). Kapsama tutarlı | Sadece alan eklendi, mevcut alan değişmedi (NFR-API-03) | |
| 21 Ara | P-3.3, P-3.6 (düzeltme, mobil B18) | Claude Opus 5.5 (Claude Code, VS Code) | Mobil 06 yazılırken bulunan, `BorsaLig.md` §15 taslağıyla gereksinimler arasındaki çelişki: NFR-SEC-08 eklendi (rol adına değil yetki koduna bakılır), NFR-SEC-03 ve FR-AUTH-15'e logout'un korumalı olduğu, FR-AUTH-11'e pasif hesap mesajı yazıldı. §14 ve §15 taslağı düzeltildi. Kapsama tutarlı | Taslak kod gereksinimle çelişirse gereksinim geçerlidir | |
| 21 Ara | P-3.3 (düzeltme, mobil B19) | Claude Opus 5.5 (Claude Code, VS Code) | FR-MKT-03'e `includeInactive` parametresi ve `active` alanı eklendi; yetkisiz kullanıcıda parametre yok sayılır. Kapsama tutarlı | Sadece parametre ve alan eklendi (NFR-API-03) | |
| 22 Ara | P-3.2 (düzeltme, Faz 4) | Claude Opus 5.6 (Claude Code, VS Code) | FR-AUTH-04'e şifre üst sınırı eklendi: UTF-8 olarak 72 bayt. BCrypt daha uzun şifrede hata fırlattığı için sınır olmazsa kayıt 500 dönerdi | Karar kullanıcıdan. Mobil kayıt ve şifre formlarına iletilecek 🔗 | |
| 22 Ara | P-3.3, P-3.6 (düzeltme, Faz 5) | Claude Opus 5.6 (Claude Code, VS Code) | 15 satırdaki "(öneri)" işareti kalktı, değerler aynı kaldı: MKT ve SIM'de altışar satır, NFR-API-04, NFR-API-07, NFR-TST-02. FR-MKT-03'e pasif piyasanın varlıklarının da listelenmediği, FR-SIM-02'ye adımdaki değişimin sıfıra doğru yuvarlandığı eklendi | Karar kullanıcıdan (`06-piyasa-ve-simulator.md` onayı). Faz sonunda mobile iletilecek 🔗 | |
| 23 Ara | P-3.1, P-3.3 (düzeltme, Faz 6) | Claude Opus 5.6 (Claude Code, VS Code) | FR-TRD-29 eklendi: tutarı 0,00'a yuvarlanan alım reddedilir (toplam 147 FR, 32 NFR). FR-MKT-07 ve FR-TRD-20'ye pasifleştirilen piyasanın bekleyen emirlerinin beklediği, FR-TRD-27'ye bloke tutarın emir kaydında kaldığı, FR-TRD-21'e 29 numaralı kural yazıldı. INV-01 denetim 4'e yuvarlama cümlesi. NFR-TST-03, FR-LGE-18 ve FR-LGE-25'teki "(öneri)" işareti kalktı. Kapsama tutarlı | Üç kural kullanıcının kararı. Faz sonunda mobile iletilecek 🔗 | |
| 23 Ara | P-3.1, P-3.4, P-3.5, P-3.7 (düzeltme, Faz 7) | Claude Opus 5.6 (Claude Code, VS Code) | FR-LGE-01, 02, 03, 09, 10, 11, 15, 19 ve FR-NTF-05 netleşti: davet kodunun biçimi ve üye çıkarılınca yenilenmesi, bir yıllık tarih sınırı, ofsetli zamanın ve pasif piyasanın reddi, `myRole` ve `leftAt`, ayrılan üyenin listede, sayıda ve bildirimde yer almaması. FR-TRD-21: süresi dolmuş ligin emri kuyrukta reddedilmez, FR-TRD-24 ile iptal edilir. INV-05 denetim 3 sadece bitmemiş ligde aranır. LGE'deki sekiz "(öneri)" işareti kalktı. Yeni numara yok | Kararlar kullanıcıdan (`08-ligler.md` onayı). Faz sonunda mobile iletilecek 🔗 | |
| 24 Ara | P-3.2, P-3.5 (düzeltme, Faz 8) | Claude Opus 5.6 (Claude Code, VS Code) | FR-USR-06: son aktif Admin korunur (S16). FR-USR-01, 07, FR-WCH-02, 05, FR-ALR-01, 02, FR-NTF-05 ve FR-RPT-02 netleşti: liste sırası, emrin durumundan bağımsız silme engeli, dönen alanlar, pasif varlığa alarmın reddi (S15), hacmin yuvarlanması. S15, S16 ve S17 açık sorulara kapanmış olarak eklendi. WCH, ALR, NTF, ANN ve RPT'deki sekiz "(öneri)" işareti kalktı. Yeni numara yok | Kararlar kullanıcıdan (`09-izleme-alarm-bildirim.md` ve `10-duyuru-yonetim-rapor.md` onayı). Faz sonunda mobile iletilecek 🔗 | |
| 24 Ara | P-3.3 (düzeltme, Faz 9) | Claude Opus 5.6 (Claude Code, VS Code) | FR-TRD-18: emir listesi isteğe bağlı `status` süzgeci alır. Tasarımdaki "Tümü / Bekleyen / Gerçekleşen / Red" düğmeleri istiyor; liste sayfalı olduğu için süzme tarayıcıda yapılamaz. Yeni numara yok | Karar kullanıcıdan (`11-react-arayuzu.md` onayı). Sadece parametre eklendi, mevcut cevap değişmedi (NFR-API-03). Faz sonunda mobile iletilecek 🔗 | |
| 25 Ara | — (mobil B20) | Claude Opus 5.6 (Claude Code, VS Code) | Mobil temel dokümanların yeni yolu 13 dosyadaki atıflara işlendi. Gereksinim ve API değişmedi | Uygulanmış V1 ve V2 migration'larına dokunulmadı (Flyway checksum) | |
| 26 Ara | P-3.6 (düzeltme, Faz 10) | Claude Opus 5.6 (Claude Code) | NFR-CI-06 genişledi: invariant ihlaline ek olarak 5xx cevabı, tutmayan sabit senaryo ve çalışamayan ajan da deploy'u durdurur; LLM'in şüphesi ve eksik test listesi durdurmaz. NFR-API-09 eklendi: hiçbir API isteği 500 döndürmez. NFR-CI-07'ye kademeli geçiş yazıldı, S14 kapandı. Hocanın derste istediği iki özellik NFR-CI-09 (ajanın testleri sınav ve PR ile kaydedilir) ve NFR-CI-10 (kırılan testin onarım kuralı) oldu (toplam 147 FR, 35 NFR). P-3.6 metni güncellendi | Kararlar kullanıcıdan (`PLAN.md` K14…K17). Mobil 02'ye iletilecek 🔗 | |
| 31 Ara | P-3.5 (ekleme, mobil B21) | Claude Opus 5.6 (Claude Code) | FR-NTF-07 (tek bildirimi silme) ve FR-NTF-08 (okunmuşların hepsini silme) eklendi. FR-NTF-07 INV-07'yi koruyan gereksinimlere yazıldı. Kapsama tutarlı | İstek mobilden. Sadece yeni adres eklendi, mevcut cevap değişmedi (NFR-API-03) | |
