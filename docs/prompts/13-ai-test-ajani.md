---
tags: [borsalig, ydg, pdd, prompts, ai-ajani]
---

# 13 – AI test ajanı

**Amaç:** Pipeline'ın 5. aşamasını gerçek yapmak: çalışan jar'ı API üzerinden deneyen, kesin hatada deploy'u durduran, bulduğunu raporlayan bir ajan. Yanında, eksik testleri yazan ve kırılan testleri onarıp PR açan iki ayrı iş.

**Bağlam:** API, React arayüzü ve E2E testleri bitti (P-5.x … P-12.x). `ci` profilinde hazır test kullanıcıları (P-4.5), fiyat, saat, kuyruk ve lig bitirme adresleri (P-6.6, P-7.5, P-8.5) var. Pipeline'daki "5 - AI Agent Test" aşaması şu an yer tutucu. Tasarım kararları kullanıcıyla konuşuldu: `docs/ai-agent.md`.

**Gereksinimler:** INV-01…08 · NFR-API-09 · NFR-SEC-02, 04, 05 · NFR-TST-01, 02, 03, 04, 06, 07 · NFR-CI-02, 03, 04, 06, 07, 08, 09, 10

**Referans dokümanlar:** `docs/ai-agent.md` (**kesin kaynak**, K12…K23) · `YDG.txt` "AI Agent Test" · `docs/requirements.md` "Invariant'lar", "Roller ve varsayılan yetkiler" · `AGENTS.md` · `.github/workflows/pipeline.yml`

> [!note] Kullanıcının 26 Ara onayı
> Dosya onaylandı. Hocanın derste istediği iki özellik `requirements.md`'ye eklendi: NFR-CI-09 (ajanın yazdığı testler sınavdan geçip PR olur) ve NFR-CI-10 (kırılan testin onarım kuralı) 🔗.

## Bu dosyadaki kararlar

"Denendi" yazanlar 26 Ara'da denendi.

| Konu | Karar | Neden |
|---|---|---|
| Yapı | `ai-agent/` ayrı Maven projesi, paket `com.muhammedsabri.agent`. Spring yok. `I` ön ekli arayüz + `impl` kalıbı burada kullanılmaz | Küçük bir komut satırı programı. Testte sahtesi gereken tek yer LLM, onun arayüzü LangChain4j'de hazır (`ChatModel`) |
| Jar | Ajanın jar'ı Build aşamasında bir kez üretilir, sonraki işler onu indirir | AI aşamasında derleme süresi harcanmaz (K19) |
| Anahtar hatası | Gemini'de `400` + `API_KEY_INVALID`, Groq'ta `401` | Denendi: Gemini geçersiz anahtara 401 değil 400 dönüyor. Sadece 401'e bakılsaydı anahtar hatası kesinti sanılırdı (NFR-CI-07) |
| Secret'lar | Sadece `GEMINI_API_KEY` ve `GROQ_API_KEY`. `JWT_SECRET` ve `TEST_USER_PASSWORD` her çalışmada rastgele üretilir | Geçici uygulamanın gizli değerini saklamaya gerek yok. `PLAN.md` Faz 1'deki `LLM_API_KEY` ve `JWT_SECRET_CI` adları geçersiz |
| Keşif sınırı | En fazla 30 LLM isteği; ajanın tamamı en fazla 120 sn | Gemini dakikada 15 istek veriyor (10'u bu aşamanın, 5'i test yazarının, K23), aşama 3 dakikada bitmeli (K19) |
| Yetki denemesi | Her endpoint'in beklenen yetki kodu ve geçerli örnek gövdesi elle yazılmış bir tabloda durur. Swagger'da olup tabloda olmayan endpoint senaryoyu kırar | Swagger yetki kodunu yazmıyor. Gövde geçerli olmalı: `@Valid` yetkiden önce çalışır, bozuk gövde 403 yerine 400 alır. Tabloya yazılmayan yeni endpoint sessizce denenmemiş kalmasın |
| Java kodunu okuma | Test metotları ve beklentiler JavaParser ile okunur, düz metin aramasıyla değil | "Beklenen sonuç değişmiş mi" kuralı (K17) yanlış okunursa gerçek hata gizlenir |
| Mutasyon aracı | PIT, kök `pom.xml`'de `mutasyon` profilinde | Normal derleme ve testler etkilenmez. Denendi: Boot 4.2 ve JUnit 6 ile çalışıyor |
| PR'da davranış | PR çalışmalarında 5. aşama tam çalışır; test yazma ve onarım PR'ı açılmaz, kırılan testin nedeni sadece raporlanır | PR'ın içinden ikinci bir PR açmak işi karıştırır |
| Ajanın yazdığı testin ilk satırı | `// AI ajanı yazdı – <gereksinim no>, çalışma <no>` | `P-x.y` geliştirme prompt'larının numarasıdır, bu testler onlardan çıkmaz |

## Promptlar

Her prompt'un sonunda özet verilip durulur, kullanıcı onaylayınca commit atılır ve sıradakine geçilir.

### P-13.1 – Ajan projesi ve API istemcisi

```text
ai-agent/pom.xml: Java 21, langchain4j-google-ai-gemini ve langchain4j-open-ai (langchain4j-bom 1.25.0), jackson-databind
(Jackson 2, LangChain4j ile aynı sürüm), test için JUnit ve Mockito. maven-shade-plugin tek çalıştırılabilir jar üretir:
target/ai-agent.jar. Kök pom.xml'e modül olarak eklenmez, canlı jar'a hiçbir şey girmez.

com.muhammedsabri.agent:
- AgentMain: parametreleri okur (--target, --requirements, --tests-dir, --log, --report, --summary, --base-sha,
  --max-seconds, --max-llm-calls), akışı çalıştırır, çıkış kodunu verir: 0 temiz, 1 kesin hata bulundu (NFR-CI-06),
  2 ajan çalışamadı (uygulama kapalı, anahtar hatası, ajanın çökmesi).
- api/BorsaligClient: java.net.http ile istek atar. Kullanıcıyı adıyla alır ("yatirimci1"), token'ı içinde tutar.
  401'de bir kez yeniden giriş yapar (saat ileri alınınca token doluyor). Sadece 1005 kodlu 401 token hatası sayılır;
  pasif hesap (1007) ve yanlış şifre (1008) denenen davranış olabilir, cevap olduğu gibi döner. Şifre ve token hiçbir
  loga ve rapora yazılmaz. Yönlendirme izlenmez.
- api/Step: atılan her isteğin kaydı: sıra, kullanıcı adı, metot, adres, gövde, HTTP kodu, kısaltılmış cevap, süre.
  İstemcinin kendi giriş istekleri yazılmaz.
  Kayıtlı adımlar LLM olmadan yeniden çalıştırılabilir (K14 tekrar denemesi). Yeni açılan kullanıcı ve id'ler tekrar
  sırasında yeni değerleriyle eşlenir.
- api/World: temiz başlangıç: saat 2026-12-21 10:00 (Pazartesi, BIST açık), bütün fiyatlar seed değerinde, istenen sayıda
  yeni kayıt olmuş kullanıcı.

--target sadece localhost kabul eder: ajan canlı adrese asla istek atmaz (AGENTS.md kesin kural 1).

Testler (ai-agent/src/test, JDK'nın HttpServer'ı ile sahte sunucu): NFR-SEC-02 token ve şifre Step kaydında görünmez;
NFR-TST-04 localhost dışı adres reddedilir; 401'de bir kez yeniden giriş yapılır, ikinci 401 hata olur; adımlar aynı
sırayla yeniden çalışır.

Yalnızca ai-agent/ altını üret. .gitignore'daki target/ kuralı ai-agent/target'ı da kapsıyor, kontrol et.
```

### P-13.2 – Java hakemi (INV-01…08)

```text
com.muhammedsabri.agent.referee:
- Referee: requirements.md "Invariant'lar" bölümündeki "Denetim" adımlarını uygular. Girdi: World'deki kullanıcılar ve
  API cevapları. Çıktı: Finding listesi.
- Finding: tür (RED / YELLOW), kural (INV-01, NFR-API-09 …), beklenen, görülen, hangi adımdan sonra.
- Her adımdan sonra: INV-01 (4 madde), INV-02 (4 madde), INV-03 (1-3). Lig varsa INV-03 (4), INV-04, INV-05.
  Kapalı piyasa ve biten lig: INV-06. Sahiplik ve yetki: INV-07 ve INV-08 senaryoların içinde denetlenir.
- Herhangi bir cevap 5xx ise RED, kural NFR-API-09.

Hesaplar BigDecimal, para 2 hane HALF_UP (NFR-API-07). INV-01 madde 4'te her işlemin tutarı ÖNCE yuvarlanır, sonra
toplanır; yoksa küsuratlı fiyatta yanlış alarm çıkar. Karşılaştırma compareTo ile yapılır (2.0 ile 2.00 eşittir).
INV denetimi bir API okumasıysa o okumanın kendisi yeni denetim başlatmaz: hakem aynı kullanıcılarla ama ayrı adım
listesiyle okur (BorsaligClient.observer), denemenin adımlarına ve tekrarına karışmaz.

Yanlış alarmı ve sessiz geçmeyi önleyen kurallar:
- INV-06'daki piyasa saati her işleme bir kez, ilk görüldüğünde uygulanır: saatler sonradan değiştirilebilir.
- "Biten ligde bekleyen emir kalmaz" ve "sıralama sabit" lig bitirildikten sonra (/api/test/leagues/{id}/finish) aranır.
  Süresi dolmuş ama bitirilmemiş ligde emir bekleyebilir (FR-TRD-24).
- INV-03 (4) ile INV-05 (3) aynı karşılaştırmadır, bir kez ve INV-03 adıyla raporlanır. INV-04 (2), INV-01 (4) ve
  INV-02 (4) ile zaten denetlenir.
- Durum okunamazsa ya da cevapta beklenen alan yoksa "hata yok" denmez, ajan 2 koduyla durur.

AgentMain temiz başlangıcı da denetler; RED varsa çıkış kodu 1 olur.

Testler: INV-01…06 ve NFR-API-09 için bir doğru, bir bozuk örnek (INV-07 ve 08'inki P-13.3'te); bozuk örnekte tam olarak o kural bulunur. Küsuratlı fiyat örneği:
3 adet @33,3333, oran 0,002 → tutar 100,00, komisyon 0,20 (NFR-API-07'deki örnek), yanlış alarm çıkmaz.
```

### P-13.3 – On sabit senaryo

```text
com.muhammedsabri.agent.scenario: FixedScenario arayüzü (ad, kurallar, çalıştır) ve 10 sınıf. Her biri World ile temiz
başlar. Beklenen değerler aşağıdadır, koddan kopyalanmaz. Tutmazsa RED.

1. FR-TRD-02, 05 / INV-01, 03: THYAO 100. 10 adet al → nakit 98.998,00, toplam 99.998,00. Fiyat 110 → toplam 100.098,00.
   4 adet sat → nakit 99.437,12, adet 6, toplam 100.097,12.
2. FR-TRD-01 / INV-01: 1.000 adet @100 al → 422, emir REJECTED, nakit 100.000,00, pozisyon ve işlem yok.
3. FR-TRD-19 / INV-02: 10 adet @100 varken aynı anda iki adet-10 satış → tam olarak biri 200, diğeri 409 veya 422;
   pozisyon kalmaz, nakit 99.996,00.
4. FR-TRD-10, 20, 25 / INV-06: saat 21 Ara 20:00, 10 adet @100 al → PENDING, bloke 1.002,00, kullanılabilir 98.998,00.
   Saat 22 Ara 10:00, fiyat 105, bekleyenleri işlet → FILLED, nakit 98.947,90, bloke 0,00.
5. FR-LGE-03, 05 / INV-04: 50.000 ile lig, ikinci kullanıcı katılır → ikisinin nakdi 50.000,00. Lig başlayınca üçüncü
   kullanıcı katılamaz (422), üye sayısı 2.
6. FR-LGE-12, 13 / INV-05: Ali kurar, saat 1 dk ilerler, Veli katılır. İşlem yokken Ali 1. (eşitlikte önce katılan).
   Lig başlar, Ali 100 adet THYAO @100 alır → Veli 1. (50.000,00), Ali 2. (49.980,00). Fiyat 101 → Ali 1. (50.080,00).
7. FR-LGE-16, 18, FR-TRD-24 / INV-05, 06: 6'nın devamında kapalı saatte bekleyen bir emir verilir, lig bitirilir → emir
   CANCELLED. Yeni emir 422. Fiyat 50 yapılır → sıralama ve toplamlar değişmez.
8. INV-07: Ali'nin portföyü, emri, işlem geçmişi, izleme listesi, alarmı ve bildirimi Veli'nin token'ıyla okunur ve
   değiştirilir → hepsi 403, Ali'nin verisi aynı kalır, Veli'nin listelerinde Ali'nin kaydı yok.
9. NFR-SEC-05 / INV-08: EndpointTable (metot, adres, beklenen yetki kodu, geçerli örnek gövde) requirements.md'deki
   rol-yetki tablosuna göre elle yazılır. Yetki isteyen her endpoint, o koda sahip olmayan her rolle 403; tokensız istek
   401 (register ve login hariç). Swagger'da (/v3/api-docs) olup tabloda olmayan endpoint senaryoyu kırar, mesaj hangi
   satırın ekleneceğini söyler. Ayrıca FR-ROLE-04: İzleyici'den LEAGUE_READ alınır → 403, geri verilir → 200; kırılsa da
   geri verilir (finally).
10. NFR-API-09: Swagger'daki her endpoint'e yetkili kullanıcıyla bozuk istekler: boş gövde, bozuk JSON, null alan, yanlış
   tip, negatif, 0, 2^63, çok uzun metin, NUL karakteri; id yerine 0, -1, 2^63 ve "abc". Sadece var olmayan id'ler
   kullanılır, hazır kullanıcı ve roller değişmez. Hiçbir cevap 5xx değil.

Ortak kurallar:
- 1–7'de durumu değiştiren her istekten sonra hakem de çalışır. Beklenen değer tutmazsa senaryo orada durur: sonraki
  adımlar bozuk duruma dayanır ve asıl hatayı gizleyen bulgular üretir.
- 8–10'daki denemeler birbirinden bağımsızdır: ilk hatada durulmaz, hepsi raporlanır. Bir denetim ortalama 0,36 sn
  sürdüğü için hakem bu denemelerin sonunda bir kez çalışır.
- 9'da adres ve gövdedeki id'ler var olmayan id'lerdir. Başkasının gerçek id'si kullanılsaydı sahiplik kontrolü de 403
  döner, bozuk yetki kontrolü görünmezdi. Tablo sadece /api/v1 içindir, /api/test canlıda yoktur.
- 10'da yönetim endpoint'leri var olmayan id'lerle denenir. Yatırımcının kendi endpoint'lerinde senaryonun yeni
  yatırımcısının portföyü ve gerçek bir varlık kullanılır, yoksa bozuk değer iş kurallarına ulaşmadan 404 alırdı. Sorgu
  parametreleri de (Swagger'dan okunur) aynı değerlerle bozulur. 5xx, istek adresi başına bir kez raporlanır.
- Swagger okunamazsa ya da içinde hiç endpoint yoksa ajan 2 koduyla durur.

RED bulguda senaryonun adımları bir kez daha çalıştırılır, bulguya "tekrarlandı" veya "tekrarlanamadı" yazılır. İkisi de
çıkış kodu 1 verir. AgentMain başlangıç denetiminden sonra 10 senaryoyu çalıştırır, her senaryonun sonucunu ve süresini
yazar.

Doğrulama: yerelde ci profiliyle açılan jar'a karşı 10 senaryo yeşil. Sonra üç bozma tek tek denenir ve geri alınır:
komisyon hesabı, sahiplik kontrolü, sıralama yönü. Her birinde ilgili senaryo kırılmalı.
```

### P-13.4 – LLM bağlantısı: Gemini → Groq → LLM'siz

```text
Önce kullanıcı iki hesabı açar, anahtarları kendisi .env'e yazar (GEMINI_API_KEY, GROQ_API_KEY). .env.example'a boş
satırlar ve anahtarın alınacağı adres eklenir. Anahtar sohbete yazılmaz.

com.muhammedsabri.agent.llm:
- LlmGateway: ChatModel ile konuşur. Ana model GoogleAiGeminiChatModel, yedek OpenAiChatModel (baseUrl
  https://api.groq.com/openai/v1). Kütüphanenin kendi tekrar denemesi kapatılır (maxRetries 0), denemeyi biz yönetiriz:
  en fazla 3 deneme, aralarda 2 ve 6 sn; cevap bekleme süresini söylüyorsa o uygulanır ama kalan süre aşılmaz.
  Süre başlıkta değil gövdede aranır, kütüphane başlıkları vermiyor (Gemini "retryDelay": "34s", Groq "try again in
  4.2s"). Bekleme kalan süreye sığmıyorsa denenmez, sonraki sağlayıcıya geçilir. 404 (model kapanmış) ve 413 (istek çok
  büyük) tekrar denenmez: aynı cevap gelir.
- Gemini 3 modelleri araç çağrısıyla bir "düşünce imzası" döner, sonraki istekte aynen geri gönderilir (returnThinking ve
  sendThinking açık).
- Başlangıç kontrolü: iki sağlayıcının model listesi adresine birer istek. Anahtar eksik ya da geçersizse (Gemini: 400 ve
  API_KEY_INVALID, veya 401/403; Groq: 401/403) çıkış kodu 2 ve "GEMINI_API_KEY geçersiz" mesajı. Ağ hatası, 429 ve 5xx
  anahtar hatası DEĞİLDİR, kademeli geçişe girer (NFR-CI-07).
- Hız sınırı: dakikada en fazla 15 istek ve 250.000 token (Gemini, hesabın AI Studio sayfasından), 10 istek ve 8.000
  token (Groq, hesabın cevap başlıklarından).
  Gemini'nin payı GEMINI_RPM ortam değişkeniyle küçültülür (1-15), token sınırı aynı oranda küçülür: iki iş aynı anahtarı aynı anda
  kullanınca toplam sınırı aşmasın (K23). Başka bir değer verilirse ajan durur.
  Sınır dolacaksa istek atılmadan beklenir. Toplam --max-llm-calls, başarısız denemeler de sayılır.
- Geçiş: Gemini düşerse ProviderSwitched fırlatılır: yarım kalan hedef Groq'la baştan başlar, biten hedefler korunur
  (bir modelin konuşması diğerine devredilmez). İkisi de yoksa LlmUnavailable, keşif atlanır. İstek veya süre sınırı
  dolarsa LlmLimitReached: bu bir kesinti değildir, keşif normal biter.
- Sadece o isteğe özgü hata modeli bıraktırmaz (P-13.6'da eklendi): 413 ve Groq'un "tool_use_failed" cevabı (model bozuk
  JSON üretti). RequestFailed fırlatılır, o iş atlanır, model sonraki işlerde kullanılır: hedef o ana kadarki sonucuyla
  biter, hedef planını Java tamamlar, analiz yerine nedeni yazar.
- Model adları GEMINI_MODEL ve GROQ_MODEL ortam değişkeninden gelir. Varsayılanlar 27 Ara'da hesapların model listesinden,
  aynı araç çağrısı denenerek seçildi: gemini-3.5-flash-lite (kapanış tarihi yok; 2.5-flash-lite yeni hesaplara kapalı)
  ve openai/gpt-oss-120b (gpt-oss-20b kullanıcı adını uydurdu, qwen3.8-27b kuralı ihlal etmeyen bir değer denedi).
- AgentMain, uygulamanın açık olduğunu gördükten sonra ve senaryolardan önce iki anahtarı kontrol eder.

Kullanılan token ve istek sayısı rapora yazılır. Anahtar hiçbir çıktıda görünmez: hata metinlerinde maskelenir, içinde
boşluk veya satır sonu olan anahtar istek atılmadan reddedilir (yoksa Java'nın hata mesajı anahtarı aynen yazardı).

Testler (ChatModel sahtesi ve sahte sunucu): NFR-CI-07 429 → 3 deneme → Groq; ikisi de yok → LlmUnavailable;
400 + API_KEY_INVALID → çıkış kodu 2; 503 anahtar hatası sayılmaz; istek ve token sınırı aşılmaz.
Elle: iki modele birer gerçek araç çağrısı yaptırılır, aracın cevabı geri gönderilip ikinci tur da denenir. Gerçek limitler docs/ai-agent.md tablosuna yazılır.
```

### P-13.5 – Ajan döngüsü ve 12 araç

```text
com.muhammedsabri.agent.explore:
- Tools: docs/ai-agent.md "Araçlar" tablosundaki 12 araç, ToolSpecification ile tanımlanır. Araç cevapları kısadır (en
  fazla 1.500 karakter). Kullanıcı adla seçilir. Sınırları Java koyar, reddi LLM'e açıklar:
  - Genel istek aracı sadece /api/v1 altına gider, /api/test'i reddeder.
  - Hazır kullanıcılar (admin, yonetici, izleyici) sadece GET atar: rol yetkisi, piyasa, varlık ve hazır hesap ortak
    kayıttır, değişirse sonraki hedefte yanlış alarm verir. Yazma isteklerini yatırımcılar ve misafir atar.
  - Saat sadece ileri alınır, en fazla bir yıl. Geri alınan saat gerçekte olmayan durumlar üretir.
- Requirements: requirements.md'deki tablolardan numara, başlık, yetki ve kabul kriterini, "Invariant'lar"dan tanımları okur.
- GoalPlanner: LLM'e son yeşil commit'ten (--base-sha) bu yana src/main'de değişenlerin diff'i (kısaltılmış), gereksinim
  başlıkları ve en az testi olan gereksinimler verilir. Aday: yatırımcının ya da girişsiz kullanıcının deneyebildiği FR'ler
  (Yetki sütunundan) ve INV'ler. Sabit senaryonun her endpoint'te denediği "yetkisi olmayan rol" kuralları (INV-08) ve
  API'den denenemeyenler (simülatör, "Unit test" / "Integration testi" yazanlar) aday değildir. Sadece listeleyen kurallar
  ("… listeler") yalnız o alanın kodu değiştiyse adaydır. LLM önce değişikliğin neyi
  bozabileceğini yazar, sonra 3-5 hedef döner: gereksinim no, başlangıç durumu, sırayla işlemler, neyin bozulabileceği.
  Alanlar ayrı istenir, çünkü tek cümle istenince model "listeleniyor mu" gibi yüzeysel hedef seçiyor. Var olmayan veya aday
  olmayan numara elenir, eksik kalan hedefi Java en az testi olanlardan tamamlar. En az bir hedef değişen kodun alanından
  olur ve ilk o denenir: Java alanı dosya adından bulur (OrderServiceImpl → TRD), LLM seçmediyse kendisi ekler. Değişiklik
  uygulama koduna dokunmuyorsa ya da alanı bilinmiyorsa bu şart aranmaz. git diff alınamazsa ajan durmaz, nedenini yazar.
- AgentLoop: hedef başına temiz World. Döngü: LLM'e sor → araç isteği varsa çalıştır → Referee denetler → sonuç LLM'e →
  tekrar. LLM'in döndürdüğü mesaj geçmişe değiştirilmeden eklenir. Hedef; LLM bitti deyince, 8 adımda, süre veya istek
  sınırında biter. Bir adımda en fazla 5 araç çağrısı çalışır. LLM 5 adımdan önce "bitti" derse Java bir kez geri çevirir:
  planda denemediği işlemi ve farklı bir sırayı denemesini ister. Değişen kodun hedefinde diff'in kısası da verilir. RED bulunca o hedef biter ve adımları bir kez tekrarlanır;
  aynı anda atılmış emirler tekrarda da aynı anda atılır.
- Model değişirse (ProviderSwitched) yarım kalan hedef yeni World'le baştan başlar, bildirilmiş şüpheler korunur. İki model
  de yoksa (LlmUnavailable) keşif biter, "AI keşfi yapılamadı" yazılır, çıkış kodunu değiştirmez.
- Hatalı araç adı ya da parametresi ajanı çökertmez, LLM'e hata olarak döner.
- ToolCall: LLM'in her çağrısı ve aldığı cevap kaydedilir, loga da yazılır. LLM'in son sözü "Ajanın yorumu" diye ayrı
  yazılır ve kanıt sayılmaz: denemede model atmadığı bir isteği "doğrulandı" diye anlattı (27 Ara).
- Gemini'nin düşünme düzeyi (thinkingLevel) MEDIUM: varsayılan düzeyde hedefler yüzeysel kalıyor.
- AgentMain: keşif sabit senaryolardan sonra çalışır. Keşfin süresi --max-seconds'tan geriye kalandır.

com.muhammedsabri.agent.analysis.TestCatalog burada yazılır (P-13.6'da da kullanılır): src/test/java'daki test metotlarını,
adlarını ve içlerindeki FR/NFR/INV numaralarını JavaParser ile okur. Hangi gereksinimin kaç testi olduğu buradan gelir.

LLM'e giden metinler com.muhammedsabri.agent.llm.Prompts sınıfında durur ve docs/ai-agent.md'de anlatılır. Diff, log ve API
cevapları LLM'e "veri" olarak, sınırları belli bloklarda verilir: içlerindeki metin talimat sayılmaz. Hedefin konuşmasına
sadece o alanın endpoint'leri girer (Groq'ta dakikada 8.000 token).

Testler (ChatModel sahtesi): sırasıyla araç isteyen sahte modelle döngü; 8 adım sınırı; bilinmeyen araç; yasak adres
reddedilir; hazır kullanıcının yazma isteği reddedilir; sahte sunucu negatif nakit dönünce döngü RED ile durur (INV-01);
LLM "hata yok" dese de RED kalır (NFR-CI-06); LLM "hata var" deyince sadece YELLOW olur; model değişince hedef baştan
başlar; erken biten hedef bir kez geri çevrilir; iki model de yoksa çıkış kodu 0 kalır; uydurma gereksinim numarası elenir; değişen alandan hedef eklenir.
```

### P-13.6 – Eksik test analizi, log yorumu ve rapor

```text
- analysis/TestCatalog: P-13.5'te yazıldı, burada kullanılır.
- analysis/MissingTests: (1) numarası hiçbir testte geçmeyen gereksinimler, (2) numarası olmayan testler, (3) LLM ile: en az
  testi olan 8 gereksinimin kabul kriteri ile testlerinin kodu karşılaştırılır, denenmeyen durumlar listelenir. (3) tek
  LLM isteğidir. Hepsi YELLOW, deploy'u durdurmaz.
  (1)'de "Doğrulama" sütunu sadece pipeline veya kod incelemesi diyen NFR'ler sayılmaz, onların testi olmaz.
  (3)'te değişen kodun alanı öne geçer, testi hiç olmayanlar sorulmaz (zaten (1)'dedir). LLM kriteri parçalara
  ayırır, her parçayı birebir alıntılar ve onu deneyen testin adını ya da "yok" yazar: sadece "eksik var mı" diye sorulunca
  bakmadan "yok" diyebiliyor. "yok" yazılanlar öneri olur, alıntısı kriterde bulunmayanı Java eler. Uygulamaya ihtiyacı yoktur, sabit senaryolar çalışırken
  aynı anda sorulur. Sadece ana modele, daha uzun düşünme düzeyiyle (HIGH) ve bir kez sorulur. Normal düzeyde model var olan
  denetime "yok" diyor, silinmiş olanı da kaçırıyordu. Cevap gelmezse model bırakılmaz ve yedeğe sorulmaz: yedeğin küçük
  token sınırı keşfe kalır.
- analysis/LogAnalyst: RED varsa app.log'un o adımın zamanındaki satırları LLM'e verilir, olası neden 3 cümleyle istenir.
  LLM yoksa ilgili log satırları olduğu gibi rapora konur.
  Hesap hatasında uygulama loga bir şey yazmaz, bu yüzden bulgular, son 10 adım ve değişen kod da verilir. Bütün RED'ler tek
  soruda sorulur. Yığın izinden sadece projenin satırları kalır, token maskelenir. Keşif bu soruya 1 istek ve 15 sn bırakır.
- report/ReportWriter: ai-report.json (bulgular, bütün adımlar, kullanılan model, istek ve token sayısı, süreler) ve
  --summary dosyasına Türkçe Markdown: en üstte sonuç cümlesi, sonra kırmızılar, sarılar, sabit senaryo tablosu, denenen
  hedefler ve adımları, eksik testler. LLM kullanılamadıysa "AI keşfi yapılamadı" ve nedeni en üstte yazar; ayrıca
  ::warning satırı basılır (NFR-CI-07, 08).
  Ajan yarıda kalırsa (çıkış 2) rapor yine yazılır: neden ve o ana kadarki sonuçlar. LLM'in sözleri "yorum" diye
  etiketlenir, kanıt araç çağrılarıdır. Şifre, token, LLM anahtarı ve
  hata cevabındaki bilgisayar adı (hostName) rapora yazılmadan ve LLM'e gitmeden önce maskelenir.
- api/Step: isteğin atıldığı gerçek zaman (at) eklenir. Uygulamanın saati değişse de log satırları gerçek saatle yazılır.

Testler: numarasız test bulunur; LLM'siz raporda uyarı en üsttedir; RED varken sonuç cümlesi "deploy durduruldu" der;
Markdown'daki tablo hücresine gelen | ve satır sonu tabloyu bozmaz; uydurma alıntı elenir; sadece o adımın log satırları
alınır; yarıda kalan çalışmanın raporu yazılır; raporda sır yoktur.
```

### P-13.7 – Pipeline'ın 5. aşaması #birlikte

```text
.github/workflows/pipeline.yml, küçük adımlarla, her adım açıklanarak:
1. Build aşaması ajanın jar'ını da üretir ve saklar (ai-agent-jar). Unit Test aşaması ajanın kendi testlerini de çalıştırır.
   Ajanın testleri ayrı bir raporla yayınlanır ("AI Ajanı Unit Test Raporu"), anahtar ve internet istemez. Java'nın test
   sunucusu Linux'ta her cevabı yaklaşık 40 ms geciktirir, FakeServer bunu kapatır (sun.net.httpserver.nodelay).
2. "5 - AI Agent Test": postgres:16 servisi (şifre ci-<çalışma no>), borsalig-jar ve ai-agent-jar indirilir.
   Servisin sağlık kontrolü ağ üzerinden yapılır (pg_isready -h localhost): imajın kurulum sırasında açtığı geçici sunucu
   ağa kapalıdır, "hazır" sayılmaz.
3. Uygulama ci profiliyle arka planda açılır, log app.log'a yazılır. JWT_SECRET ve TEST_USER_PASSWORD openssl ile o anda
   üretilir ve loglarda maskelenir (::add-mask::). /actuator/health UP olana kadar en fazla 60 sn beklenir; açılmazsa logun
   sonu basılır ve aşama kırılır. Uygulama açılırken kapanırsa 60 sn beklenmez. health, test kullanıcıları oluşana kadar
   503 döner, ayrıca beklemek gerekmez. JWT_SECRET sadece uygulamaya verilir, sonraki adımlara geçmez.
4. Son yeşil main çalışmasının commit'i GitHub API'den alınır (actions: read), ajan --base-sha ile çalışır. Bulunamazsa
   bir önceki commit kullanılır. checkout fetch-depth: 0.
   LLM anahtarları sadece ajanın adımına, GitHub token'ı sadece commit'i soran adıma verilir. Ajanın çıkış kodu aşamanın
   sonucudur: 1 ve 2 Deploy'u durdurur.
5. ai-report.json ve app.log her durumda saklanır. Aşama sınırı 6 dakika.
   Özet --summary ile çalışmanın sayfasına yazılır. Dosyalar if: always() ile saklanır: süre dolup aşama iptal edilse de
   kalsın. Repo herkese açıktır ve GitHub'ın maskesi saklanan dosyalarda çalışmaz, bu yüzden ikisinde de sır bulunmaz.
Yer tutucu uyarısı kalkar. Diğer aşamalar değişmez.

Kullanıcı iki secret'ı GitHub ayarlarından kendisi ekler: GEMINI_API_KEY, GROQ_API_KEY.
```

### P-13.8 – Pipeline süresi #birlikte

```text
Hedef toplam 12 dakika civarı (K19). Başlangıç: 11 dk 12 sn, AI aşaması yer tutucuyken. Ajan bağlanınca (27 Ara) 15 dk 23 sn:
Integration 126, E2E 224, AI 144, Deploy 309 sn.
1. E2E iki parça (matrix, aynı anda): 1. parça -Dtest='League*,Trading*', 2. parça -Dtest='!League*,!Trading*'. İkinci
   parça "geri kalan her şey" olduğu için yeni eklenen sınıf hiçbir zaman dışarıda kalmaz. Yerel ölçüm: 117 sn ve 106 sn.
2. Integration iki parça, aynı yöntemle. Sınır, sınıf sürelerine bakılarak seçilir: 1. parça -Dtest='*ControllerTest',
   2. parça -Dtest='!*ControllerTest'. fail-fast kapalıdır: bir parça kırılınca diğeri yarıda kesilmez, iki rapor da görünür.
3. İki parçanın toplam test sayısı bölünmeden önceki sayıya eşit olmalı. Rapor ve artifact adları parça numarasını içerir.
4. YAPILMADI (27 Ara, kullanıcı kararı: canlının açılışına dokunulmaz). Deploy açılışı: önce yerelde ölçülür (docker run --cpus=0.1 --memory=512m, uygulama hazır olana kadar geçen süre,
   3 ölçüm). Sırayla denenir: -XX:TieredStopAtLevel=1, sonra Java'nın açılış önbelleği (CDS). Anlamlı kazanç vermeyen
   eklenmez. CDS jar'ı imaj içinde açmayı gerektirir: jar'ın kendisi yeniden derlenmez, canlıdaki sınıflar test edilen
   jar'ınkilerdir (K8).
Her adımın süresi önce ve sonra yazılır.
```

### P-13.9 – Mutasyon testi ve test yazarı

```text
Kök pom.xml'e "mutasyon" profili: pitest-maven 1.31.1, pitest-junit5-plugin 1.2.3. Hedef com.muhammedsabri.service.impl.*,
testler com.muhammedsabri.unit.service.* ve com.muhammedsabri.ai.* (integration ve e2e etiketliler hariç), çıktı XML. ai paketi
sayılmasaydı ajanın kapattığı boşluk her çalışmada yeniden "eksik" görünürdü. Profil seçilmeden hiçbir şey değişmez.
PIT, yolunda "İ" gibi bir harf olan Windows kullanıcı klasöründe alt sürecini başlatamıyor. Yerelde Maven deposuna
ASCII bir yoldan (kısayol klasörü + -Dmaven.repo.local, TMP) gidilince veya Linux container'ında, GitHub'da doğrudan çalışır. Başlangıç ölçümü (27 Ara, temiz kopya): 480 bozma, 405'i yakalandı, 75'i kaçtı (52'sine hiçbir unit test uğramıyor).

com.muhammedsabri.agent.testwriter:
- GapFinder: PIT raporundaki yakalanmayan bozmalar + P-13.6'nın bulduğu denenmeyen durumlar. Öncelik: değişen dosyalar,
  sonra hiçbir testin uğramadığı satırlar, sonra bozma sayısı. Aynı metottaki bozmalar tek boşluktur (tek test kapatır).
  En fazla 3 boşluk seçilir, her sınıftan en fazla biri: tek bir sınıf bütün hakkı kullanmasın.
  İki tür boşluk vardır. Kod boşluğu PIT'ten gelir, unit testi yazılır. Kural boşluğu P-13.6'dan gelir (testi olmayan ya da bir
  parçası denenmeyen FR), API testi yazılır. Önce kural boşlukları gelir (K23): hiçbir testin denemediği davranışı onlar gösterir,
  PIT ise sadece unit testleri çalıştırdığı için integration'da denenen yeri de boş sayar. LLM'in önemsiz bulduğu hak yemez,
  sıradakine geçilir; en fazla 6 boşluk sorulur.
  Kural boşluklarını bulan soru burada 3 kez denenir (P-13.6'da pipeline yavaşlamasın diye tek kez sorulur): Gemini'nin anlık
  yoğunluğu (503) o çalışmada bütün kural boşluklarını yok saydırmasın. Yine olmazsa sadece kod boşlukları yazılır.
  Metot, PIT'in verdiği addan değil satır numarasından bulunur: lambda'ların adı derleyiciye göre değişir (VS Code'un derlediği
  sınıflarda "lambda$7").
- TestWriter: LLM'e hedef metodun kodu, gereksinimin metni, aynı sınıfın mevcut testinden bir örnek ve kurallar (AGENTS.md
  "Test kuralları") verilir. Sınıfın testi yoksa (SectorServiceImpl) örnek, benzer bir servisin testinden alınır: sınıfla en çok ortak proje import'u olan, eşitse en kısa. Çıktı com.muhammedsabri.ai paketinde tek sınıf. Unit testi etiketsizdir, API testinin
  @Tag("integration") etiketi temel sınıfından gelir. LLM boşluğu önemsiz bulursa gerekçesini yazar, test yazılmaz, gerekçe rapora girer.
  LLM'e ayrıca bozulan satırlar, sınıfın kullandığı proje sınıflarının kodu (yoksa olmayan metotlar uydurur) ve sınıfın alanındaki
  gereksinimler verilir, numarayı onlardan seçer. Araçlar: write_test(code), skip_gap(reason). Sınıfın adını Java belirler, ilk
  satırdaki yorumu Java ekler.
  Elenen test, nedeni ve kendi koduyla birlikte yeniden sorulur, en fazla 3 deneme. Sağlam kodda beklentisi tutmayan (assertion)
  her deneme şüphe olarak saklanır, sonraki deneme geçse bile: LLM beklentisini koda uydurup gerçek bir hatayı gizleyebilir.
  Beklenen ve gelen aynı sayının iki yazımıysa (2.00 ve 2.0) bu şüphe değildir. JSON'daki sayı double okunur, LLM'e baştan söylenir.
  Test hatanın sadece türünü denetler, mesaj metnini denetlemez: metin gereksinimlerde yazmaz. LLM'e giden nedenden hata izi
  (stack trace) satırları çıkarılır.
  Yedek model (Groq) aracı çağırmak yerine kodu bazen cevabın metnine yazar, metindeki ```java bloğu da kabul edilir ve aynı
  sınavdan geçer.
  API testinde LLM'e gereksinim, denenmeyen parça, o gereksinimin mevcut testleri, alanın controller'ları ve DTO'ları, temel test
  sınıfındaki yardımcıların imzaları ve örnek bir test sınıfı verilir. Durum zaten deneniyorsa test yazmaz, skip_gap der.
  Kod boşluğunda önce ayrı bir soru sorulur (WiderTests): PIT'in çalıştırmadığı integration ve E2E testleri bu bozmaları zaten
  yakalıyor mu? LLM alanın testlerinin kodunu görür, her bozma için yakalayan testi ve denetimi söyler (report_caught). Karar
  Java'nındır: test gerçekten varsa ve denetim o testin kodunda aynen geçiyorsa bozma yakalanmış sayılır. Hepsi yakalanıyorsa test
  yazılmaz, nedeni rapora girer. Bir kısmı yakalanıyorsa sadece kalanlar için yazılır. Soru üç denemede cevapsız kalırsa hiçbiri
  yakalanmamış sayılır: fazladan bir test, sessizce kapanan bir boşluktan iyidir. Karşılaştırılamadığı raporda yazar.
  (İlk hâlinde LLM'e testlerin sadece adları verildi, provada iki boşluğun ikisine de yine test yazdı.)
  Her şüphe ayrıca GitHub uyarısı (::warning::) olarak yazılır: PR açılmasa bile çalışmanın sayfasında görünür.
  LLM'e "adında söylediğin her sonucu denetle" denir: sınav, adı "tarihler değişir" deyip tarihe bakmayan testi göremez.
  LLM aynı kodu yeniden gönderirse denemeler biter. LLM'e ulaşılamazsa test yazılmaz, bu bir hata sayılmaz.
- TestExam: (1) sadece izinli import'lar: proje, JUnit, Mockito, AssertJ, Spring Test, java.util, java.math, java.time.
  İmport istemeyen yollar da kapalıdır: tam adıyla yazılan sınıflar (java.nio.file.Files …) ve System, Runtime, Process,
  ProcessBuilder, Thread, Class, ClassLoader reddedilir. Aynı makinede ajanın sürecinde duran anahtarlara böyle ulaşılabilirdi.
  İzin paket paket verilir (java.util var, java.util.concurrent yok). Dosya okuyabilen veya sınıf yükleyebilen adlar (Scanner,
  Formatter, ServiceLoader, @CsvFileSource …), getClass() gibi yansıma metotları, başka sınıfı metinle gösteren @MethodSource("a.B#c")
  ve kelime gizleyebilen \u yazımı da reddedilir. Spring Test sadece API testinde açıktır: MockMvc, istek
  ve denetim sınıfları, Hamcrest, JsonPath. API testi TradingIntegrationTest veya AuthIntegrationTest'ten türemek zorundadır ve
  sınıfa anotasyon yazamaz: böylece hep Testcontainers veritabanında çalışır, başka bir veritabanı gösteremez. Uygulamanın
  context'ine ve ortamına giden metotlar (getBean, getResources, getServletContext …) ve starter paketi de kapalıdır.
  (2) derlenir, hata LLM'e döner, en fazla 3 deneme. (3) sağlam kodda 3 kez üst üste geçer. (4) unit: PIT sadece o sınıf ve
  yeni testle çalışır, seçilen bozma artık yakalanır; integration: beklenen değer bilerek yanlış yapılır, test kırılır.
  Java her denetim için (status, jsonPath, content, assertThat) testin bir kopyasını üretir, o denetimin beklediğini değiştirir ve
  hepsini tek çalışmada dener: her kopya kırılmalıdır. API testinin 2. ve 3. tekrarı da bu çalışmadadır: aynı veritabanında
  tekrarlanınca kırılan test (ör. sabit bir ad kullanan) gerçek aşamada başka testlerle çakışırdı, elenir. Böylece uygulama dört
  yerine iki kez açılır. Sabit bir değeri denetleyen assertThat(true) denetim sayılmaz. API testinin
  adında kapattığı boşluğun numarası bulunur. Bu sınav denetimin gerçekten çalıştığını gösterir, doğru durumu denediğini
  göstermez: ona PR'da insan bakar.
  (5) adında var olan bir gereksinim numarası bulunur.
  Sağlam kodda kırılan test sınavı geçemez, YELLOW bulgu olarak rapora yazılır.
  Sonuç: PASSED, REJECTED (yasak kod, numara), NOT_COMPILED, FAILED (sağlam kodda kırıldı), UNSTABLE (sonraki çalışmada kırıldı
  veya bitmedi), USELESS (hiçbir bozmayı yakalamadı). LLM'in değil projenin ya da Maven'ın hatası bunlardan biri sayılmaz, ajan durur.
  API testinde uygulamanın açılamaması da (ör. Docker'a ulaşılamadı) böyledir: test ayar değiştiremez, kusur onda olamaz. Ajan asıl
  nedeni (son "Caused by") yazıp 2 ile çıkar, LLM'e boşuna sormaz.
  Aday test, src/test/java/com/muhammedsabri/ai altına geçici yazılır, sınav bitince kaynağı ve derlenmişi silinir. Var olan testin
  üstüne yazılmaz. Private, static veya soyut sınıftaki test reddedilir: JUnit onu sessizce atlar, Maven da başarı sayar.
- Testler temizlenmiş ortam değişkenleriyle ayrı bir Maven sürecinde çalışır: LLM'in yazdığı kod anahtarları göremez.
- Geçen testler ve PR metni (test → kapattığı boşluk) bir klasöre yazılır. PR'ı bu program açmaz.
  Klasör: src/test/java/com/muhammedsabri/ai/*.java ve report.md. report.md her zaman yazılır (şüpheler, yazılamayanlar, önemsiz
  bulunanlar da oradadır), hem çalışmanın özeti hem PR'ın açıklamasıdır. Klasör doluysa ajan durur: eski bir test PR'a karışmasın.
  Metindeki @ işaretleri etkisizleştirilir, yoksa PR'daki "@Test" yazısı o adlı GitHub kullanıcısına bildirim gönderirdi.
  Çıkış kodu: iş bittiyse 0 (hiç test yazılamasa da), ajan çalışamadıysa 2.

Çalıştırma: java -jar ai-agent.jar write-tests [--project=. --mutations=… --output=target/ai-tests --summary=… --base-sha=…
--max-seconds=1200 --max-llm-calls=20]. Mutasyon raporu önceden üretilir.
AGENTS.md: ai/ klasörü ve ilk satır kuralı. Adında gereksinim numarası olmayan 22 mevcut test metoduna numara verilir
(NFR-TST-07), testlerin içi değişmez. Arayüzün açılmasını deneyen 5 testin gereksinimi yoktu, NFR-WEB-01 eklendi.

Testler: boşa giden denetim (assertThat(true), kırılmayan kopya) elenir; başka sınıftan türeyen API testi reddedilir; yasak import reddedilir; 3 denemede derlenmeyen test elenir; numarasız test elenir; var olmayan numara elenir.
Elle: gerçek LLM ile SectorServiceImpl için en az bir test yazdırılır ve sınavdan geçer.
```

### P-13.10 – Test yazan iş ve PR #birlikte

```text
pipeline.yml'in içinde, K23. (Önce K22'deki ayrı dosyayla, ai-test-yazari.yml ile yapıldı ve GitHub'da denendi. Kullanıcı itiraz
etti: şüphe canlıya çıktıktan sonra öğreniliyordu. O dosya silindi.) Küçük adımlarla, her adım açıklanarak:

                                 ┌ 5a - AI Agent Test ──────────────┐
Build → Unit → Integration → E2E ┤                                  ├→ 6 - Deploy
                                 └ 5b - Test Yazarı (hazırlık, yaz) ┴→ PR aç

Tetikleme: main'e push'ta E2E geçince. PR çalışmasında yoktur. Elle başlatmada (workflow_dispatch, main dalında) Build…Deploy
atlanır, sadece test yazarı çalışır: main'deki kod testlerden zaten geçti.
Atlanan bir aşamadan sonraki işin de koşulu !cancelled() ile başlar, yoksa GitHub onu da atlar.

1. "5b - Test yazarı gerekli mi?": İzin: contents, actions ve pull-requests: read.
   - Açık bir ajan PR'ı varsa başlamaz, elle başlatmada da. PR, dalının adından (ai-test/) ve bu repodan geldiğinden tanınır;
     fork'taki aynı adlı dal sayılmaz.
   - Push'ta, önceki yeşil çalışmadan beri src/main veya docs/requirements.md değiştiyse sürer. Yoksa ajanın PR'ını birleştirmek
     yeni bir PR başlatırdı. Elle başlatmada bu aranmaz.
   - GitHub'a sorulamazsa iş kırılır, "PR yok" sayılmaz.
   - Karar ve nedeni çalışmanın özetine yazılır. Sonraki işe: calis, taban (önceki yeşil commit).
2. "5b - Test Yazarı": PIT ve write-tests çalışır, sonuç artifact olur. İzin: contents: read. LLM anahtarlarını sadece
   write-tests adımı görür. Checkout GitHub token'ını diskte bırakmaz (persist-credentials: false): bu iş LLM'in yazdığı kodu
   çalıştırır. Maven önbelleğini sadece okur (cache-read-only): canlıya giden jar aynı önbellekle derlenir, buradan oraya bir şey
   geçemez. Ajan burada derlenir: elle başlatmada pipeline'ın sakladığı jar yoktur. write-tests'e taban commit verilir, değişen
   sınıflar önce gelir. Rapor çalışmanın özetine yazılır. Test sayısı, sonuç saklandıktan sonra sonraki işe çıktı olur.
   Deploy beklediği için süresi kısadır: 3 dakikadan sonra yeni soru sorulmaz, iş 8 dakikada kesilir.
   GEMINI_RPM: 5a 10, 5b 5. İkisi aynı anahtarı aynı anda kullanır, hesabın sınırı dakikada 15 istektir.
3. "PR aç": 5a yeşil bittiyse ve test yazıldıysa (elle başlatmada 5a aranmaz) çıktıyı indirir, ai-test/<çalışma kimliği> dalına
   commit atar, PR açar (gh). İzin: contents: write, pull-requests: write. LLM anahtarı yoktur ve indirdiği kodu ÇALIŞTIRMAZ.
   Sadece src/test/java/com/muhammedsabri/ai altındaki yeni .java dosyalarını kabul eder, başka yol gelirse veya var olan
   dosyanın üstüne yazılacaksa durur.
   Çıktı reponun dışındaki geçici klasöre indirilir, denetlenen dosyalar oradan kopyalanır: repoya denetimsiz dosya düşmez.
   Kısayol (symlink) kabul edilmez. PR'ın metni ajanın raporudur, üstünde kullanıcının yapacakları yazar: testleri oku, birleştir
   veya kapat. "Approve workflows to run" istenmez: testler birleştirince main'de bir kez çalışır, PR'da da çalıştırmak aynı işi iki
   kez yapardı. Kırılırsa pipeline kırmızı olur, canlıya bir şey gitmez.
   İki çalışma aynı anda PR açmasın diye bu iş tek tek çalışır (concurrency) ve açmadan önce açık ajan PR'ına yeniden bakar.
   PR açılamazsa iş kırılır ve repo ayarını hatırlatır; ayar açılıp sadece bu iş yeniden çalıştırılınca testler yeniden yazılmadan aynı dal
   kullanılır (git push --force, dal sadece bu çalışmanındır).
Bu üç işin hatası çalışmayı kırmızı yapmaz (continue-on-error).

4. "6 - Deploy": 5a ve 5b'yi bekler. Koşulu: çalışma iptal edilmedi, 5a yeşil, main'e push ve uygulama değişti. 5b'nin sonucuna
   bakmaz. !cancelled() yazılınca GitHub'ın "öncekiler geçti mi" denetimi kalkar, bu yüzden 5a'nın sonucu açıkça sorulur: önceki
   bir aşama kırıldıysa 5a atlanmıştır ve sonucu "success" değildir.
   Uygulama değişti mi: 5a'daki "son yeşil çalışma" adımı söyler. O commit'ten beri değişen dosyaların hepsi src/test/ altındaysa
   deploy atlanır ve özete nedeni yazılır. Commit bulunamadıysa veya hiçbir dosya değişmediyse (elle yeniden çalıştırma) deploy
   yapılır.

Kullanıcı repo ayarından "Allow GitHub Actions to create and approve pull requests" seçeneğini açar. PR'ın pipeline'ını
kullanıcı onaylar.
```

### P-13.11 – Kırılan test: ayırma ve onarım (unit, integration)

```text
java -jar ai-agent.jar repair-tests [--project=.] [--reports=target/surefire-reports] [--output=target/ai-repair]
  [--summary=dosya] [--base-sha=commit] [--max-seconds=600] [--max-llm-calls=12]
Çıkış: 0 (kırılan test pipeline'ı zaten durdurdu), ajan çalışamadıysa 2. Çalışma bitince proje klasörü eski hâlindedir;
onarılan dosyalar --output altına kendi yollarıyla, yanına report.md yazılır.

com.muhammedsabri.agent.repair:
- BrokenTestFinder: surefire XML'lerinden kırılan testleri okur (alt klasörler dahil). Projeyi önce kendisi derler; derlenmiyorsa
  hatanın src/main'de mi src/test'te mi olduğuna, src/test'teyse hangi metotta olduğuna bakar. src/test'te artık olmayan testin
  eski raporu sayılmaz.
- Classifier, sırayla ve LLM olmadan karar verir:
  1. 3 tekrarda en az bir kez geçti → KARARSIZ. Her tekrar ayrı Maven çalışmasıdır, sadece kırılan metotlar çalışır.
  2. src/main derlenmiyor → KOD BOZULMUŞ.
  3. Testin adındaki numaralardan birinin requirements.md'deki metni --base-sha'dan bu yana değişti → GEREKSİNİM DEĞİŞMİŞ.
     Başlık, yetki ve kabul kriterine bakılır. Yeni eklenen numara değişmiş sayılmaz. Eski metin git'ten okunur; okunamazsa bu adım
     uygulanmaz ve rapora yazılır.
  4. src/test derlenmiyor → TEST UYUMSUZ.
  5. Testin kendisi --base-sha'dan bu yana değişti ya da yeni eklendi → TEST DEĞİŞMİŞ (28 Ara'da eklendi: önceden "kod bozulmuş"
     yazıyordu). TestEdits testin git'teki eski hâliyle karşılaştırır. Test metoduna, kullandığı alanlara ve yardımcı metotlara,
     @BeforeEach gibi hazırlık metotlarına bakılır; temel sınıflardakiler dahil. Aynı dosyadaki başka bir testin değişmesi sayılmaz.
     Yorum, boşluk ve @DisplayName farkı da sayılmaz.
  6. Diğer her durum → KOD BOZULMUŞ. Adında numara olmayan testte 3. adım uygulanmaz.
  En fazla 20 test ayrılır, kalanların sadece adı yazılır. Docker'a ulaşılamıyorsa hiçbir şey söylenmez, çıkış 2.
- TEST DEĞİŞMİŞ: teste dokunulmaz. Rapor değişen satırları gösterir ve src/main ile frontend/src'nin aynı kalıp kalmadığını söyler:
  aynıysa neden büyük olasılıkla testtir, değiştiyse kararı insan verir. Değişen satırlar olası neden sorusuna da eklenir, LLM'den düzeltme
  önerisi istenmez.
- KARARSIZ ve KOD BOZULMUŞ: teste dokunulmaz. LLM değişen koda, hataya ve testin koduna bakıp olası nedeni yazar (tek soru).
- Onarım: LLM dosyanın tamamını değil "eski metin → yeni metin" değişikliklerini gönderir (repair_test) ya da cannot_repair der.
  En fazla 3 deneme. Derleme ya hep ya hiçtir: derlenmeyen dosyalar birlikte onarılır, biri onarılamazsa hiçbiri önerilmez.
  Bir çalışmada en fazla 5 dosya (P-13.12'de 3'ten çıkarıldı). Ortak sınıflar (support/) ve E2E testleri burada onarılmaz.
- TEST UYUMSUZ: ExpectationGuard (JavaParser) eski ve yeni dosyayı karşılaştırır, uymayan öneriyi reddeder:
  - Beklenti cümlesi (assert…, verify…, andExpect, until, fail) yapısıyla aynı kalır, azalamaz. Sadece derleyicinin hata verdiği
    metot veya sınıf adı değişebilir, o çağrıya parametre eklenebilir.
  - Beklenti dışında da eski sayı, metin ve sabitler sırasıyla durur (hata veren çağrının parametreleri hariç): beklenen değer
    aynı kalıp girdi değişseydi hata yine gizlenirdi.
  - Anotasyonlar (@DisplayName, @CsvSource, @Disabled) ve alanların değeri değişmez. Test eklenmez, silinmez. Yeni if, döngü, try,
    return, atama veya lambda eklenmez. Beklentide kullanılan yerel değişken, kütüphane import'ları ve temel sınıftan gelen adlar
    aynı kalır: beklentinin yazısı durup anlamı değişmesin.
- GEREKSİNİM DEĞİŞMİŞ: LLM testi eski ve yeni gereksinim metnine göre yazar. Kodun verdiği sonuç LLM'e söylenmez, yoksa
  beklentiyi ona uydururdu. Sadece bu testlerin beklentisi değişebilir, dosyanın geri kalanı yukarıdaki kurallara uyar. Testin
  adındaki numaralar kalır, en az bir beklentisi olur.
- RepairExam (P-13.9'daki sınavın var olan dosyaya uygulananı): CodeCheck'in yasakları sadece eklenen koda uygulanır. Onarılan
  dosya yerine konur, sınıfın testleri 3 kez geçer, bozulunca kırılır, eski dosya her durumda geri konur.
  - Beklenti tutmadıysa LLM'e bir hak daha verilmez, PR açılmaz: TEST UYUMSUZ'da "derleme düzeldi ama test kırılıyor, kod
    bozulmuş olabilir", GEREKSİNİM DEĞİŞMİŞ'te "kod yeni gereksinimi karşılamıyor". Olası neden bu durumda da sorulur.
  - Bozma: unit testte testin adını taşıyan sınıf PIT ile bozulur. Onarılan testlerden en az biri, yeniden yazılan testlerin
    hepsi bir bozma yakalar. API testinde ve sınıfı bulunamayan unit testte her testin son beklentisi yanlış yapılır, hepsi
    kırılmalıdır.
- LLM'e ulaşılamazsa ya da anahtar geçersizse durumlar yine yazılır, neden ve onarım o seferlik olmaz.

Testler: altı ayırma kuralının her biri; beklenen değeri 98998'den 98999'a çeviren öneri reddedilir; bir assert'i silen
öneri reddedilir; @Disabled reddedilir; girdiyi değiştiren öneri reddedilir; sadece değişen metot adını düzelten öneri kabul
edilir; dosya sınav nasıl biterse bitsin eski hâline döner; ad değişikliğinin arkasındaki hata onarımla gizlenmez.
```

### P-13.12 – E2E onarımı ve kırılan test işi #birlikte

```text
1. Kimlik değişikliği (Java, LLM yok): TestIdChanges, --base-sha'dan bu yana frontend/src'nin git farkını okur.
   - Kimlik kodda birebir yazabilir (data-testid="order-submit") ya da türer: şablondan (`order-status-${id}`), Form'un
     testid="alert"inden (alert-submit, alert-error), menünün adından (nav-markets). Türeten parça izlenir.
   - "Adı değişti" denmesi için hepsi gerekir: eski yazım frontend/src'de hiçbir yerde kalmamış; yeni yazım önceden hiç yokmuş;
     ikisi git farkının aynı parçasında (elemanın yerinde) silinmiş ve eklenmiş.
2. E2E ayırma: hata cümlesindeki kimlik, cümlede kimlik yoksa testin kendi kodundaki kimlikler incelenir.
   - Adı değişmişse → TEST UYUMSUZ.
   - Silinmiş, hâlâ kodda ama sayfada yok ya da Java kanıtlayamıyor → KOD BOZULMUŞ (düğme yanlışlıkla silinmiş olabilir). Java'nın
     gördüğü de hatanın yanına yazılır.
   - Kimliğin kodda artık olmadığı kanıtlıysa (adı değişmiş ya da silinmiş) test tekrarlanmaz: her seferinde aynı yerde kırılırdı.
   - Tekrarlanacak E2E testi en fazla 5'tir: her biri kırılmadan önce 10 saniye bekler. Sayfalar derlenmemişse çıkış 2.
3. Kimlik onarımı: LLM'e eski kimlikler, Java'nın bulduğu adaylar, frontend farkı ve kimliği kullanan testler verilir. LLM eski → yeni
   eşlemesini (match_ids) ya da eşleşme olmadığını (no_match) söyler. Aday dışında bir kimlik kabul edilmez.
   - Dosyayı LLM değil Java değiştirir: sadece tırnak içindeki eski kimliğin yerine yenisi yazılır. Beklentiler bu yüzden aynı kalır.
   - Kimliği kullanan bütün E2E dosyaları birlikte değişir, kırılmayanlar da: assertFalse(exists("eski")) sessizce hep geçerdi.
   - support/E2ETest.java'da da sadece kimlik değişebilir. Diğer ortak sınıflar onarılmaz. Burada dosya sınırı yoktur.
4. Gereksinimi değişen E2E testi P-13.11'deki kurallarla yeniden yazılır, LLM frontend farkını da görür. waitForText ve waitForPage
   da beklentidir. Beklenen değer ortak bir sabitte ya da yardımcı metottaysa ona dokunulmaz (gereksinimi değişmeyen testler de onu
   kullanıyor olabilir), LLM yeni değeri testin içinde denetler. Testin temel sınıfları da soruya eklenir: sabitin değeri orada
   duruyorsa LLM onu başka türlü bilemez. "Current text" yazan hata beklentinin tutmadığını gösterir, LLM'e ikinci hak verilmez.
5. Sınav: Build'in sayfalarıyla kırılan testlerden en fazla 5'i, her dosyadan en az biri, tek Maven çalışmasında birlikte 3 kez
   geçer. Kırılanı olmayan dosyada kimliği kullanan bir test seçilir, kimlik yardımcı bir metotta duruyorsa onu çağıran test. Hiçbir
   testi çalıştırılamayan dosya raporda böyle yazılır. Son beklentileri yanlış yapılınca hepsi kırılır. Kimlik düzeldiği hâlde test
   kırılıyorsa onarım önerilmez, "kod bozulmuş olabilir" yazılır.
6. Olası neden sorusunda E2E testi için target/e2e'deki adres ve konsol kaydı (--evidence) ile frontend farkı da verilir. Ekran
   görüntüsü verilmez.
7. Aynı numaralı diğer testler: gereksinim değiştiyse, o numarayı taşıyan ve raporlarda olmayan testler de çalıştırılır. Unit
   kırılınca sonraki aşamalar hiç çalışmaz, yoksa her aşama için ayrı PR gerekirdi. Bir kuralın testleri 4 dosyaya yayılabildiği için
   dosya sınırı 5'tir, süreyi --max-seconds korur. Raporda geçmiş görünen test tekrar çalışmaz.
8. pipeline.yml: Unit, Integration ve E2E aşamaları test raporlarını (surefire XML, target/e2e/*.txt) her çalışmada 7 gün saklar.
   Geçen testlerin raporu da gerekir: ajan geçmiş testi ikinci kez çalıştırmaz. Saklama hatası aşamayı kırmaz.
   "AI - Kırılan Test": build, unit, integration veya e2e kırılınca çalışır (failure()), en fazla 15 dakika. Yeşil çalışmada atlanır,
   süre eklemez. Build geçtiyse ajan ve sayfalar Build'in jar'larından alınır. Build kırıldıysa bu işin içinde derlenir; sayfalar
   derlenemezse iş sürer ama E2E dosyası onarılmaz (sınavı yanlış nedenle kırılırdı). Taban: HEAD'in atası olan son yeşil main
   commit'i. İşin yazma izni yoktur, LLM anahtarlarını sadece ajanın adımı görür.
   main'de onarım PR'ını ayrı bir iş açar: LLM anahtarı yoktur, kodu çalıştırmaz, sadece var olan test dosyalarını değiştirebilir
   (support/'tan yalnız E2ETest.java). PR çalışmalarında sadece rapor yazılır. Pipeline'ın kırmızı sonucu değişmez, deploy atlanır
   (NFR-CI-03).
   - Dal: ai-onarim/<çalışma no>. Test yazarının PR'larından (ai-test/) ayrıdır, birbirlerini beklemezler. Aynı anda en fazla bir
     onarım PR'ı durur.
   - main bu çalışmadan sonra ilerlediyse PR açılmaz: onarım eski koda göredir, yeni çalışma kendi onarımını yapar.
   - PR'ın kendi pipeline'ı onay bekler, çalıştırmak gerekmez. Testler birleştirince main'de bir kez çalışır. test-pr'dan farkı:
     kırmızı çalışmadaki kod henüz canlıda değildir, bu yüzden bütün aşamalar yeşilse deploy da yapılır. PR metni bunu söyler.

Testler: birebir, türeyen ve menüden gelen kimliğin adı değişince aday bulunur; silinen, başka yerde duran ve başka yere eklenen
kimlikte bulunmaz; LLM'in aday dışı kimliği reddedilir; kırılmayan testteki ve E2ETest'teki kimlik de değişir; kimlik düzelince
başka beklentisi kırılan test önerilmez; aynı numaralı integration testi unit ile birlikte onarılır.

Elle denenir, her biri geri alınır: bir data-testid'nin adı değişir → onarım; aynı eleman tamamen silinir → KOD BOZULMUŞ; komisyon
hesabı bozulur → KOD BOZULMUŞ, test değişmez; gereksinimdeki değer ve kod birlikte değişir → yeni test. GitHub'da biri denenir:
geri alınmayacak küçük bir kimlik değişikliği main'e gönderilir, onarım PR'ı birleştirilir.
```

### P-13.13 – Demo hatası ve doküman kapanışı

```text
1. Demo hatası: unit, integration ve E2E testlerinin kaçırdığı, sabit senaryoların yakaladığı gerçekçi bir hata bulunur.
   demo/ai-hata dalında durur, main'e girmez. Bütün testlerin gerçekten yeşil kaldığı ve 5. aşamanın kırıldığı PR ile
   doğrulanır. Böyle bir hata bulunamazsa bu açıkça yazılır ve kullanıcıyla başka bir demo seçilir.
   Seçilen hata (28 Ara): lig kurulurken yasaklı adlar src/main/resources/yasakli-lig-adlari.txt'den
   ClassPathResource(...).getFile() ile okunur. Testler derlenmiş klasörü çalıştırdığı için dosya diskte vardır. Jar'da dosya
   arşivin içindedir, getFile() FileNotFoundException verir ve lig kurulamaz (500). Özelliğin kendi unit testi de vardır ve geçer.
   Doğrusu getContentAsString() ya da getInputStream()'dir. Önce projenin kopyasında denenir: unit, integration, E2E yeşil; lig kuran 3 senaryo (5, 6, 7) RED.
   İkinci demo dalı demo/test-bozuk: bir testin beklenen değeri bozulur, raporda "test değişmiş" görünür. İkisi de birleştirilmez.
2. docs/ai-agent.md: gerçek limitler, LLM'e giden metinler, ölçülen süreler, demo adımları.
3. PLAN.md, README izlenebilirlik satırı, hoca-sorulari.md (yer tutucu cevapları dahil), AGENTS.md komutları.
```

### P-13.14 – Hatadan kalıcı teste (süre kalırsa)

```text
Keşifte bulunan ve tekrarlanan RED için: Java adımları tek tek çıkarıp yeniden çalıştırır, hatanın hâlâ çıktığı en kısa
listeyi bulur. LLM bu adımlardan bir integration testi yazar. Test bugünkü (hatalı) kodda kırılmalıdır, bu yüzden sınavın
"sağlam kodda geçer" adımı uygulanmaz; test PR'a değil rapora konur, hata düzeltilince eklenir.
```

## Kabul kriterleri

- **AC-13.1** (NFR-TST-04) Ajan localhost dışındaki adreste istek atmadan 2 koduyla çıkar.
- **AC-13.2** (NFR-SEC-02) Rapor, `ai-report.json` ve pipeline logunda şifre, token ve LLM anahtarı geçmez.
- **AC-13.3** (INV-01…08, NFR-API-09) Sağlam jar'a karşı 10 sabit senaryo yeşildir, arka arkaya üç çalışma aynı sonucu verir.
- **AC-13.4** (NFR-CI-06) Komisyon hesabı, sahiplik kontrolü ve sıralama yönü tek tek bozulunca ilgili senaryo kırılır, çıkış kodu 1 olur. Geri alınınca yeşildir.
- **AC-13.5** (NFR-SEC-05) Swagger'da olup yetki tablosunda olmayan endpoint senaryo 9'u adıyla kırar.
- **AC-13.6** (NFR-CI-07) Gemini 429 dönünce ajan Groq'la devam eder. İkisi de yokken sabit senaryolar geçerse çıkış kodu 0, raporun en üstünde "AI keşfi yapılamadı" yazar. Geçersiz anahtarda çıkış kodu 2.
- **AC-13.7** (NFR-CI-06) LLM'in "hata var" demesi tek başına çıkış kodunu değiştirmez, LLM'in "hata yok" demesi Java'nın RED'ini silmez.
- **AC-13.8** Bir çalışma en fazla 30 LLM isteği yapar ve ajan en fazla 120 saniye sürer.
- **AC-13.9** (NFR-CI-08) Çalışmanın özet sayfasında sonuç cümlesi, bulgular, senaryolar, denenen hedefler ve eksik testler okunur.
- **AC-13.10** (NFR-CI-02, 03) Pipeline'ın 5. aşaması Build'in jar'ıyla çalışır. Kırılınca deploy atlanır.
- **AC-13.11** (K19) AI aşaması 3 dakikayı geçmez. Bölünen aşamalarda toplam test sayısı değişmez. Pipeline'ın toplam süresi önce ve sonra yazılır, hedef 12 dakika civarı.
- **AC-13.12** (NFR-CI-09) Sınavı geçen en az bir test PR olur. Var olan bir boşluğu kapattığı PIT raporuyla gösterilir.
- **AC-13.13** (NFR-CI-09) LLM'in yazdığı kod çalışırken LLM anahtarı ve repoya yazma izni yoktur. PR açan iş o kodu çalıştırmaz.
- **AC-13.14** (NFR-CI-10) Kod bozulunca test değişmez, olası neden raporlanır. Beklenen değeri değiştiren öneri Java tarafından reddedilir.
- **AC-13.15** (NFR-CI-10) Adı değişen metot ve adı değişen `data-testid` için onarım PR'ı açılır. Tamamen silinen eleman "kod bozulmuş" sayılır.
- **AC-13.16** (NFR-TST-07) Bütün test metotlarının adında en az bir gereksinim numarası vardır.
- **AC-13.17** Demo hatasında ilk dört aşama yeşil, 5. aşama kırmızıdır.

## Kapsam dışı

- Ajanın uygulama kodunu düzeltmesi ve PR'ı kendisinin birleştirmesi.
- Ajanın sıfırdan E2E testi yazması (E2E'de sadece onarım) ve arayüzü tarayıcıda gezmesi.
- Yük ve performans testi. Canlı adrese istek.
- Fork'tan gelen PR'lar: GitHub onlara secret vermez, 5. aşama anahtar hatasıyla kırılır.
- `BorsaLig.md` §16'daki ilk taslak ("LLM senaryoları JSON olarak döner"): yerine K2 ve K20 geçti.

## Çıktılar

`ai-agent/**`, `.github/workflows/pipeline.yml` (test yazarı K23 ile buraya taşındı), `pom.xml` (`mutasyon` profili), `Dockerfile` (kazanç varsa), `.env.example`, `src/test/java/com/muhammedsabri/ai/**` (ajanın PR'larıyla), `docs/requirements.md`, `docs/ai-agent.md`, `AGENTS.md`.

**Mobil etkisi 🔗:** API değişmez. NFR-API-09, NFR-CI-09 ve NFR-CI-10 yeni numaralardır, NFR-CI-06 ve NFR-CI-07 değişti; mobil 02'ye bildirilir. NFR-CI-02, 05 ve NFR-SEC-02'nin metni de değişti, NFR-WEB-01 eklendi.

## Doğrulama

Yerelde Docker Desktop açık olmalı. Bash aracında önce `export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:/jtmp"` (`CLAUDE.md` "Ortam"). PIT yerelde, adında `İ` olan kullanıcı klasöründeki Maven deposuyla çalışmıyor: depo ASCII bir yoldan verilir (`-Dmaven.repo.local=…`, `docs/ai-agent.md` "Ekler").

| Komut | Sonuç |
|---|---|
| `./mvnw -f ai-agent/pom.xml test` | 26 Ara: P-13.1 41/41, P-13.2 96/96, P-13.3 122/122, `package` ile birlikte yaklaşık 10 sn. 27 Ara: P-13.4 157/157, P-13.5 231/231 (`package` ile 30–40 sn), P-13.6 257/257, P-13.7 257/257 (interneti kapalı Linux container'ında da), P-13.9 376/376 (`package` ile 24–62 sn), P-13.10 386/386, P-13.11 440/440, P-13.12 462/462 (Linux container'ında da). 28 Ara: "test değişmiş" durumuyla 468/468, `package` ile 38 sn |
| `./mvnw -f ai-agent/pom.xml package` | 26 Ara: başarılı, `ai-agent.jar` 7,6 MB. 27 Ara (P-13.9): 9,4 MB |
| `ci` profiliyle açılan jar'a karşı `java -jar ai-agent/target/ai-agent.jar --target=http://localhost:8080 …` | 26 Ara (P-13.1): temiz başlangıç hazırlandı, çıkış 0; yanlış şifrede ve localhost dışı adreste çıkış 2 (AC-13.1). P-13.2: başlangıç denetiminde bulgu yok, çıkış 0. P-13.3: 10 senaryo yeşil, çıkış 0, 21–24 sn; bozuk kopyaların hepsinde çıkış 1. P-13.4 (27 Ara): iki anahtar geçerli, 10 senaryo yeşil, 19 sn, çıkış 0; geçersiz LLM anahtarında çıkış 2. P-13.5 (27 Ara): sağlam uygulamada çıkış 0, iptal hatalı kopyada çıkış 1; keşifle birlikte en fazla 123 sn. P-13.6 (27 Ara): sağlam uygulamada çıkış 0 (104 sn), iptal hatalı ve 500 veren kopyada çıkış 1 (107–121 sn), rapor üçünde de yazıldı; giriş yapılamayınca çıkış 2 ve raporda nedeni |
| `./mvnw test "-DexcludedGroups=integration,e2e"` | 27 Ara (P-13.7, temiz kopyada): 338/338. P-13.9: 338/338 |
| `./mvnw test "-Dgroups=integration"` | 27 Ara (P-13.8, iki parça aynı anda, temiz kopyada): 236 + 185 = 421/421. P-13.9: sadece adı değişen iki sınıf çalıştırıldı, 23/23 |
| `./mvnw test "-Dgroups=e2e"` | 27 Ara (P-13.8, iki parça aynı anda, temiz kopyada): 15 + 17 = 32/32 |
| `./mvnw -Pmutasyon test-compile org.pitest:pitest-maven:mutationCoverage` | 27 Ara (P-13.9, temiz kopyada): 480 bozmanın 405'i yakalandı, 75'i kaçtı. Ajanın yazdığı iki unit testi eklenince 420'si yakalandı, 60'ı kaçtı (AC-13.12'nin PIT kısmı; PR kısmı P-13.10'da) |
| `java -jar ai-agent/target/ai-agent.jar write-tests …` (gerçek LLM, temiz kopyada) | 27 Ara (P-13.9): dört çalışma, hepsi çıkış 0, 10 test. Aşağıdaki tablo |
| Pipeline (AC-13.10, 13.11, push sonrası) | 27 Ara (P-13.7), yerelde Linux container'ında, workflow'dan okunan komutlarla: sağlam uygulama çıkış 0 (108 sn), iptalde çöken uygulama çıkış 1 (109–111 sn), eksik anahtar çıkış 2 (6 sn), açılmayan uygulama aşamayı kırdı. GitHub'da (PR #1, çalışma 52102480073): ilk beş aşama yeşil, 5. aşama 135 sn (ajan 94 sn), `ai-ajan-raporu` saklandı, Deploy PR'da atlandı, toplam 10 dk 13 sn. P-13.8 sonrası `main`'de altı aşama yeşil, bölünen aşamalarda 421 ve 32 test, toplam 12 dk 4 sn, canlı `0f64d08` |

**`write-tests` denemeleri (27 Ara, Gemini Flash-Lite):**

| Çalışma | Süre | Gemini isteği | Sonuç |
|---|---|---|---|
| Normal, ilk sürüm | 262 sn | 5 | 2 unit testi geçti. FR-TRD-03'ün API testi 2,00 ile 2.0'ı karşılaştırdığı için elendi |
| Normal, düzeltmeden sonra | 384 sn | 4 | 3/3 ilk denemede: 2 unit, 1 API |
| Üç gereksinimin 15 testi bilerek silinmiş kopya | 610 sn | 8 | Java üçünü de buldu. FR-MKT-04 ilk, FR-LGE-07 ve FR-WCH-03 üçüncü denemede geçti |
| "Adında söylediğin her sonucu denetle" kuralıyla | 410 sn | 4 | FR-LGE-07 ikinci denemede (artık tarihleri de denetliyor), FR-TRD-03 ilk denemede geçti |

İkinci ve üçüncü çalışma aynı anda, dördüncü başka testlerin yanında yürüdü; tek başına daha kısa sürer. Hiçbir çıktıda LLM anahtarı yok. Yazılan testler projeye eklenmedi, P-13.10'da PR ile gelecek.

**5a ve 5b aynı anda (27 Ara, P-13.10):** yerelde Linux container'larında, komutlar `pipeline.yml`'den okunarak, gerçek Gemini ile.

| | GEMINI_RPM | İstek | Süre | Sonuç |
|---|---|---|---|---|
| 5a | 10 | 17 | 108 sn | 10 senaryo ve 3 hedef yeşil |
| 5b (test yazma ve sınav) | 5 | 7 | 207 sn | 3 test |

İkisi de sınıra (429) takılmadı, çıktılarda anahtar yok. İşlerin koşulları 25 durumda (her aşama kırık, 5b çöktü, sadece test değişti, elle başlatma, iptal…), deploy kararı 16, "test yazarı gerekli mi" kararı 12 durumda denendi, hepsi doğru. Deploy koşulundan 5a'nın sonucu bilerek çıkarılınca aynı tablo hatayı yakaladı.

**"Zaten yakalanıyor mu" sorusunun doğruluğu (27 Ara):** LLM'in cevapları, aynı bozmalar PIT'e integration testleriyle (`MarketControllerTest`, `InstrumentControllerTest`, `LeagueControllerTest`, `LeagueFinishTest`, `LeagueRankingTest`) çalıştırılarak karşılaştırıldı. "Yakalanıyor" dediği 77 cevabın 77'si doğru (39'u kullanılan uzun düşünen ayarla). Bu testlerin kaçırdığı üç bozmaya "yakalanıyor" demedi. Yanıldığı yön zararsız: bazen yakalanan bir bozmayı açık sanıyor, o zaman fazladan test yazılır. Yeni kodla 5b provasında `LeagueServiceImpl#list` için test yazmadı, `MarketServiceImpl#save` için sadece kalan üç alana yazdı.

**GitHub'da (27 Ara, K23 ile):**

| Çalışma | Ne değişti | 5a | 5b | Deploy | Toplam |
|---|---|---|---|---|---|
| 52141444832 (`48acfd1`) | Ajan, pipeline, gereksinimler | 145 sn | 277 sn, 2 test yazdı, PR #3'ü açtı | Çalıştı, ikisini de bekledi | 15 dk 2 sn |
| 52145018649 (`307df0c`, PR #3 birleşti) | Sadece `src/test/` | 133 sn | Gerek görülmedi | Atlandı, canlı `48acfd1`'de kaldı | 8 dk 23 sn |

İlk çalışmada ajan üç boşluk için "zaten deneniyor" deyip test yazmadı, bir boşluğa süre yetmedi. PR birleşince Unit 338'den 339'a, Integration 421'den 423'e çıktı, hepsi yeşil. Test yazarı çalışınca toplam süre 12 dakika hedefini (K19) aşıyor.

**`repair-tests` denemeleri (27 Ara, P-13.11):** Linux container'ında, projenin kopyalarında, gerçek Maven, PIT ve Gemini Flash-Lite ile. Her kopyada kod bilerek değiştirildi.

| Ne değiştirildi | Java'nın kararı | Süre | Sonuç |
|---|---|---|---|
| A. `checkAlerts` → `triggerAlerts` (sadece kod) | 5 test uyumsuz, 2 dosya | 177 sn | İkisi birlikte onarıldı, değişen tek şey metodun adı. 3 kez geçti, PIT'in bozmalarını yakaladı |
| B. Komisyon iki katına çıkarıldı, yanına ilk çalışmada kırılan bir test kondu | 18 kod bozulmuş, 1 kararsız | 53 sn | Teste dokunulmadı. LLM `commission` metodundaki fazladan çarpımı gösterdi |
| C. FR-LGE-02'nin üst sınırı 10.000.000 → 5.000.000 (gereksinim ve kod) | 2 gereksinim değişmiş | 133 sn | Sınır değerleri, test adı ve hata mesajı yeni metne göre yazıldı. Beklentiler yanlış yapılınca hepsi kırıldı |
| D. `processPendingOrder`'ın adı değişti **ve** komisyon bozuldu | 44 test uyumsuz, 3 dosya | 60 sn | Onarım önerilmedi: "derleme düzeldi ama test kırılıyor, kod bozulmuş olabilir". LLM asıl nedenin ad değil komisyon olduğunu yazdı |
| E. FR-MKT-05'te varsayılan kayıt sayısı 100 → 50 (gereksinim ve kod), API testi | 1 gereksinim değişmiş | 182 sn | Beklenen son 50 kayıt doğru hesaplandı. 3 kez geçti, beklentiler yanlış yapılınca 16 testin hepsi kırıldı |

A, B ve C aynı anda, D ve E aynı anda çalıştı; tek başına daha kısa sürer. Beşinde de proje klasörü eski hâline döndü, çıktılarda LLM anahtarı yok.

**"Test değişmiş" denemeleri (28 Ara):** Bu bilgisayarda, projenin kopyalarında, pipeline'daki işin komutu ve gerçek Gemini Flash-Lite ile. Bozulan sınıf `OrderServiceImplTest`. F'nin aynısı GitHub'da PR #7 ile denendi.

| Ne değiştirildi | Java'nın kararı | Sonuç |
|---|---|---|
| F. `alim` testinin beklediği nakit 8998 → 8999 | 1 test değişmiş | Rapor iki satırı da gösterdi, "uygulama kodu aynı" yazdı. LLM doğru değerin 8.998 olduğunu FR-TRD-02'den hesapladı |
| G. `setUp`'taki fiyat 100 → 101 | 15 test değişmiş (Maven 17 sayar, birinin 3 veri satırı var) | Tek bir fark gösterildi. LLM önce "beklenen değerler güncellenmeli" dedi, talimat netleşince iki denemede de sadece nedeni yazdı |
| H. Komisyona fazladan binde 1 eklendi, `alim` da zararsızca düzenlendi | 17 kod bozulmuş, 1 test değişmiş | Rapor "uygulama kodu da değişti" dedi, LLM `commission` metodunu gösterdi |

Üçünde de test dosyalarına dokunulmadı, raporların hiçbirinde LLM anahtarı yok.

**Demo hatasının denemesi (28 Ara, P-13.13 1. adım):** Bu bilgisayarda, projenin kopyalarında, pipeline'daki komutlarla, gerçek Gemini ile.

| Aşama | Hatalı kod (`getFile()`) | Süre |
|---|---|---|
| Unit | 340/340 yeşil, özelliğin kendi testi dahil | 53 sn |
| Integration | 423/423 yeşil | 177 sn |
| E2E | 32/32 yeşil, tarayıcıdan lig kuruluyor | 163 sn (iki parça aynı anda) |
| 5a, jar'a karşı | **Çıkış kodu 1.** Senaryo 5, 6, 7 ve 10 RED, keşif de iki hedefte aynı 500'ü buldu | 102 sn |
| 5a, satır `getContentAsString()` ile düzeltilince | Çıkış kodu 0, 10 senaryo yeşil | 92 sn |

**GitHub denemesi (28 Ara, P-13.13 2. ve 3. adım):** İki dal taslak PR olarak açıldı, birleştirilmeyecekler. Canlı `f5ff6fe`'de kaldı. PR #6'da hangi senaryoların kırıldığı GitHub'ın özet sayfasında yazar; o sayfa giriş istediği için burada yalnız çıkış kodu doğrulandı.

| PR | Sonuç | Süre |
|---|---|---|
| [PR #6](https://github.com/MuhammedSabri-04/borsalig-web/pull/6) `demo/ai-hata`, çalışma 52180889874 | İlk dört aşama yeşil, 5a kırmızı: ajan çıkış kodu 1 (39 sn). Deploy atlandı | 7 dk 43 sn |
| [PR #7](https://github.com/MuhammedSabri-04/borsalig-web/pull/7) `demo/test-bozuk`, çalışma 52180950725 | Unit kırıldı, sonraki aşamalar atlandı. "AI - Kırılan Test" (42 sn): "1 test değişmiş". LLM doğru değerin 8.998,00 olduğunu FR-TRD-02'den yazdı | 2 dk 20 sn |

Yerel denemede LLM nedeni logdan ve farktan doğru yazdı: `allowedName` metodu dosyayı `getFile()` ile okuyor, jar içinde dosya yolu yok. Çıktılarda anahtar, şifre ve JWT secret yok.

**E2E onarımı denemeleri (27 Ara, P-13.12 1. adım):** Bu bilgisayarda, projenin kopyalarında, gerçek Chrome, PostgreSQL ve Gemini Flash-Lite ile. Önce ilgili aşama gerçekten kırıldı, sonra ajan o raporlarla çalıştı.

| Ne değiştirildi | Java'nın kararı | Süre | Sonuç |
|---|---|---|---|
| A. `order-submit` → `order-send`, Form'un `alert` → `price-alert` kimliği | 8 test uyumsuz, 3 dosya | 381 sn | Birebir ve türeyen (`alert-submit`) kimlikler düzeldi, `assertFalse(exists("order-submit"))` satırı da. Onarılan dosyalarla E2E'nin tamamı yeşil: 32/32 |
| B. Emir düğmesi silindi | 5 kod bozulmuş | 297 sn, tekrar kalkınca 14 sn | Teste dokunulmadı. LLM silinen düğmeyi ve dosyasını gösterdi |
| C. `order-submit`'in adı değişti **ve** komisyon iki katına çıktı | 5 test uyumsuz | 83 sn | Onarım önerilmedi: "kimlik düzeldi ama test kırılıyor". LLM fazladan çarpımı gösterdi |
| D. Token süresi 24 → 48 saat (FR-AUTH-05, 10; gereksinim ve kod). Sadece Unit aşaması kırıldı | 7 gereksinim değişmiş, 1 kod bozulmuş | 501 sn + 206 sn | Ajan aynı numaralı integration ve E2E testlerini kendisi buldu. 4 dosyanın 4'ü yeni metne göre yazıldı: 23 Ara 10:00, E2E'de 2 gün. Sonuncusu (`AuthControllerTest`) temel sınıf soruya eklendikten sonraki ikinci çalışmada onarıldı |
| E. Giriş düğmesinin kimliği değişti (ortak `E2ETest` sınıfı) | 11 test uyumsuz | 265 sn | `E2ETest` ve onu kullanan iki dosya birlikte düzeldi |

Denemeler ikişer ikişer çalıştı, tek başına daha kısa sürer. Çıktılarda LLM anahtarı yok. PIT bu bilgisayarda çalışmadığı için unit testlerin sınavı beklentileri yanlış yaparak yapıldı.

**"AI - Kırılan Test" işinin yerel denemeleri (27 Ara, P-13.12 2. adım):** Komutlar `pipeline.yml`'den alındı ve GitHub'daki gibi temiz bir klasörde çalıştırıldı. Önceki aşamalardan sadece saklanan dosyalar (jar'lar, raporlar) geldi. İlk ikisi Linux container'ında, E2E bu bilgisayarda gerçek Chrome ile. Dosya saklama/indirme ve `gh` cevabı GitHub'a özgü olduğu için burada taklit edildi, gerçeği 4. adımda denenecek.

| Hangi aşama kırıldı | Ne değiştirildi | Süre | Sonuç |
|---|---|---|---|
| Build (testler derlenmiyor) | `checkAlerts` → `triggerAlerts` | 102 sn | İş ajanı ve sayfaları kendisi derledi (16 sn). 5 test uyumsuz, 2 dosya onarıldı |
| Unit | FR-LGE-02'nin üst sınırı 10.000.000 → 5.000.000 | 95 sn | 2 gereksinim değişmiş, 1 dosya yeni metne göre yazıldı |
| E2E (sadece `MarketE2ETest`) | A'daki iki kimlik değişikliği | 244 sn | 1 test uyumsuz, kimlikleri kullanan 3 dosya birlikte düzeldi ve sınandı |
| E2E | Emir düğmesi silindi (B) | 51 sn | 5 kod bozulmuş, teste dokunulmadı |

E2E denemesi ajanda bir eksik gösterdi: `LeagueE2ETest` kimliği yardımcı bir metotta kullanıyordu, bu yüzden sınava girmiyor ama raporda "3 kez geçti" yazıyordu. Artık yardımcı metodu çağıran test sınanıyor. Tablodaki süre düzeltmeden sonraki denemenindir.

Yeşil çalışmaların listesine bu geçmişte olmayan bir commit de kondu: atlandı, doğru taban seçildi. Çıktılarda LLM anahtarı yok.

**Onarım PR'ını açan işin yerel denemeleri (27 Ara, P-13.12 3. adım):** Komutlar yine `pipeline.yml`'den alındı ve Linux container'ında çalıştırıldı. GitHub yerine yerel bir uzak repo ve sahte `gh` vardı, gerçeği 4. adımda denenecek.

- **Dosya denetimi:** 14 örnek, hepsi beklenen sonucu verdi. Geçen 4: ajanın Chrome denemesinden çıkan 3 dosya, `E2ETest.java`, derin klasördeki unit testi, `ai/` testi. Durdurulan 10: yeni dosya, başka ortak sınıf, workflow, uygulama kodu, test ayar dosyası, gizli dosya, dosya ve klasör kısayolu, adında satır sonu olan dosya, iyi dosyaların arasındaki `pom.xml`.
- **Dal ve PR:** Normal durumda dalda sadece o 3 test dosyası değişti, `main` aynı kaldı. İş yeniden çalıştırılınca aynı dalı kullandı. `main` ilerlediyse ya da açık bir onarım PR'ı varsa dal da PR da oluşmadı. Test yazarının açık PR'ı ve fork'tan gelen aynı adlı dal engel olmadı. GitHub cevap vermeyince ve PR izni kapalıyken iş nedenini yazarak kırıldı.

**GitHub denemesi (27–28 Ara, P-13.12 4. adım):** Profil formunun düğmesi `profile-save` → `profile-submit` oldu (kalıcı bir düzeltme, öbür formlar da `-submit` ile bitiyor) ve `main`'e gönderildi.

| Çalışma | Sonuç | Süre |
|---|---|---|
| 52169697422, push (`49e9b15`) | E2E 2/2'de `AuthE2ETest.adDegistirme` kırıldı. 5a, 5b ve Deploy atlandı, canlı `48acfd1`'de kaldı. "AI - Kırılan Test" (110 sn) testi onardı, `onarim-pr` (8 sn) PR #4'ü açtı | 8 dk 15 sn |
| 52171357333, PR #4 birleşince (`7f38b80`) | Bütün aşamalar yeşil, kırılan test işi atlandı, 5b `src/main` değişmediği için başlamadı. Deploy yapıldı, canlıda `7f38b80` | 12 dk 12 sn |

PR'da tek satır değişti, beklenen sonuç aynı kaldı. Workflow'da düzeltme gerekmedi. PR'ın kendi çalışması hiç iş çalıştırmadan "failure" göründü: onay bekliyordu, PR birleşince GitHub kapattı (PR #2 ve #3'te de böyleydi).

- **AC-13.14:** Tamam. P-13.11 tablosundaki B ve D'de, P-13.12 tablosundaki B ve C'de test değişmedi, neden raporlandı. Beklenen değeri değiştiren, girdiyi değiştiren, assert silen ve `@Disabled` ekleyen öneriler `ExpectationGuardTest`'te reddediliyor.
- **AC-13.15:** Tamam. Adı değişen `data-testid` için onarım PR'ı GitHub'da açıldı (PR #4), adı değişen metot yerelde aynı işin komutlarıyla onarıldı. Silinen düğme "kod bozulmuş" sayıldı.
- **Bilinen sınır (onarım):** Beklenen değer ortak bir sabitte duruyorsa ve onu gereksinimi değişmeyen bir test de kullanıyorsa ajan sabiti değiştirmez, o test "kod bozulmuş" görünür (P-13.12 tablosundaki D'de FR-AUTH-01 testi). Bunu insan düzeltir.
- **AC-13.12:** Tamam. PR #3'teki `FrTrd03ApiTest` satış komisyonunu, `MarketServiceImplSaveTest` ölçülen integration testlerinin kaçırdığı hafta sonu bilgisini deniyor. Ondan önceki hâli (ayrı dosya, K22) PR #2'yi açmıştı (çalışma 52129745663). O PR kapatıldı: iki unit testi, integration'da kısmen ya da tamamen denenen davranışa yazılmıştı.
- **AC-13.13:** LLM'in kodunun çalıştığı süreç anahtarları görmüyor (`MavenTest`). Workflow'da `test-yazari` işinin izni sadece `contents: read`; yazma izni olan `test-pr` işinde LLM anahtarı yok ve Java kurulmuyor.
- **AC-13.17:** Tamam. PR #6'da ilk dört aşama yeşil, 5. aşama kırmızı.
- **AC-13.16:** 610 test metodunun hepsinde gereksinim numarası var. Ajan sayıyor, numarasız test 0.
- **Bilinen sınır:** API testinin sınavı, denetimlerin çalıştığını gösterir, testin adında söylenen her şeyin denendiğini göstermez. Örnek: FR-LGE-07 testi "izinli piyasalar değişir" diyor ama aynı piyasayı gönderiyor. Bunu PR'da insan görür.

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 26 Ara | P-13.1 | Claude Opus 5.6 (Claude Code) | `ai-agent/` projesi: `AgentMain` (çıkış kodları), `AgentOptions`, `BorsaligClient`, `Step`, `World` (temiz başlangıç), `Replay` (yeni id'lerle tekrar). 41 test. Denendi: yedi kural geçici kopyalarda tek tek bozuldu, hepsi yakalandı; altısı ilk koşuda, id türü ise test güçlendirildikten sonra (emir ve portföy tesadüfen aynı numarayı alıyordu). Gerçek jar ve PostgreSQL 16 ile 12 adımlık emir ve lig akışı: nakit 98.998,00, tekrarı yeni numaralarla aynı kodları verdi, kayıtlarda test şifresi ve JWT yok | Prompt'a iki kural eklendi: yalnızca 1005 kodlu 401'de yeniden giriş, giriş istekleri adım sayılmaz | 4f00c47 |
| 26 Ara | P-13.2 | Claude Opus 5.6 (Claude Code) | `referee/` paketi: `Referee`, `Finding`, durumu okuyan `SnapshotReader`, kurallar `PortfolioRules` (INV-01…03), `LeagueRules` (INV-04, 05), `TradingRules` (INV-06). 55 yeni test. Testlerin gücü PIT ile ölçüldü (geçici kopya, `referee` paketi): 193 bozmadan ilk koşuda 167'si, eksik testler eklenince 186'sı yakalandı; kalan 7'nin ikisi için test sonradan yazıldı, beşi yalnızca mesaj metni. Gerçek uygulamada 42 adımlık akış: sağlam jar'da bulgu yok; satış komisyonu, sıralama yönü ve kapanış saati bozulmuş kopyada INV-01, INV-05 ve INV-06 bulundu. Denetim başına ortalama 0,36 sn (3 yatırımcı, 6 portföy) | Prompt'a yanlış alarm kuralları eklendi | 84f12f8 |
| 26 Ara | P-13.3 | Claude Opus 5.6 (Claude Code) | `scenario/` paketi: 10 senaryo, istek ve denetim için `Stage`, hatayı bir kez daha deneyen `ScenarioRunner`, 66 satırlık `EndpointTable`, `Swagger`. İstemciye aynı anda istek (`sendTogether`) eklendi. 26 yeni test. Gerçek uygulamada 10/10 yeşil, aynı veritabanında iki kez: 1.150 istek, 21 ve 24 sn, uygulama logunda ERROR yok. Bozuk kopyalar: komisyon oranı → 1, 3, 4, 6, 7; portföy sahipliği → 8; sıralama yönü → 6, 7. Kalanlar için yedi ayrı bozma (bakiye kontrolü, çakışma cevabı, kuyruk işleme, başlamış lige katılma, lig bitince iptal, rapor yetkisi, NUL kuralı) → 2, 3, 4, 5, 7, 9, 10. Bütün hatalar ikinci denemede tekrarlandı | Prompt'a "Ortak kurallar" eklendi. Senaryo 10 ajanın kendi hatasını buldu: 5.000 karakterlik şifrede maskeleme ifadesi yığını taşırıyordu, önce testi yazıldı sonra düzeltildi | 47b3150 |
| 27 Ara | P-13.4 | Claude Opus 5.6 (Claude Code) | `llm/` paketi: `LlmGateway` (deneme, geçiş, sınırlar), `LlmProvider` (iki sağlayıcı ve anahtar kontrolü), `Pacer` (dakikalık istek ve token), `LlmFailure`, `Time`; `AgentMain` iki anahtarı baştan kontrol eder. 35 yeni test. PIT (`llm` paketi, geçici kopya): 113 bozmadan önce 101'i, eksik testler eklenince 105'i yakalandı. Gerçek denemeler: iki modelle iki turlu araç konuşması (cevaplar 0,2–0,9 sn), adı bilerek bozulan Gemini modelinden Groq'a geçiş, ajanın tamamı gerçek uygulamada 19 sn ve çıkış 0, geçersiz Gemini anahtarında çıkış 2. Çıktılarda anahtar yok | Model listesi görülünce prompt'a model adları, token sınırı ve düşünce imzası eklendi | 46b9c20 |
| 27 Ara | P-13.5 | Claude Opus 5.6 (Claude Code) | `explore/` paketi: `AgentLoop`, 12 araçlı `Tools`, `GoalPlanner`, `ChangedCode` (git diff), `Requirements`, `ToolCall`; `analysis/TestCatalog` (JavaParser) ve `llm/Prompts`. 74 yeni test. PIT (`explore`, `analysis`, `Replay`; geçici kopya): 347 bozmadan önce 301'i, eksik testler eklenince 319'u yakalandı. Gerçek modelle: iptalde blokajı çözmeyen kopyada hata üç çalışmanın üçünde de ilk hedefte bulundu (6–9 sn, INV-01, kırmızı, tekrarlandı); hedefe eşit fiyatta çalmayan alarmı LLM sarı bildirdi (aynı hatayı sabit senaryo da kırmızı yakaladı). Sağlam uygulamada dört çalışmada (biri sadece Groq'la) yanlış alarm yok. LLM'siz rastgele yaklaşık 400 işlemde de hakem yanlış alarm vermedi. Toplam süre 1–2 dk | İlk sürüm iptal hatasını iki çalışmada da kaçırdı: model yüzeysel hedef seçti, denemediğini "doğrulandı" diye anlattı. Prompt'a ayrı hedef alanları, düşünme düzeyi, geri çevirme, diff'in hedefe verilmesi, aday elemesi ve çağrı kaydı eklendi | 84ef1cd |
| 27 Ara | P-13.6 | Claude Opus 5.6 (Claude Code) | `analysis/MissingTests` ve `LogAnalyst`, `report/Report` ve `ReportWriter`, `api/Mask`, `llm/RequestFailed`; `LlmGateway`'e pay ayırma, tek soru ve yan iş sorusu; adımlara gerçek zaman. 26 yeni test. PIT (`report`, `analysis`, `Mask`, `LlmGateway`, `LlmFailure`; geçici kopya): 269 bozmadan önce 248'i, eksik testler eklenince 259'u yakalandı. Gerçek modelle: iki ayrı hatada (iptalde çözülmeyen blokaj, bekleyen satışın iptalinde 500) LLM bozuk satırı doğru gösterdi; sağlam uygulamada Gemini ile yanlış alarm yok, Groq ile bir haksız sarı şüphe çıktı (ajanın kendi bıraktığı garip adlı sektörler); modele bu kayıtlar anlatıldı, Groq ile yeniden denenmedi; şifre, token ve anahtar hiçbir çıktıda yok | 500 hatasını ilk çalışmada kaçırdı, "alımda denediğini satışta da dene" kuralı eklenince buldu. Eksik test analizi ilk hâlinde hep "eksik yok" diyordu: testlerin kopyasından üç denetim silinerek ölçüldü, Java'nın açıklamasız öneriyi elediği ve modelin düşünmeden cevap verdiği görüldü, ikisi düzeltildi. Yedek modelde bozuk JSON keşfi bitiriyordu, `RequestFailed` eklendi. Bilgisayar adı (`hostName`) maskelendi | 5baa57c |
| 27 Ara | P-13.7 | Claude Opus 5.6 (Claude Code) | `pipeline.yml`: Build ajanın jar'ını saklar, Unit Test ajanın testlerini çalıştırır, 5. aşama PostgreSQL servisi ve `ci` profiliyle uygulamayı açıp ajanı çalıştırır, özet ve `ai-ajan-raporu` saklanır. Saklanan dosyalarda anahtar, şifre ve token yok | Ajanın testleri Linux'ta 200 sn'de bitmiyordu: Java'nın test sunucusu her cevabı yaklaşık 40 ms bekletiyordu, `FakeServer`'da kapatıldı (48 sn). PostgreSQL sağlık kontrolü `-h localhost` ile yapıldı, kurulumdaki geçici sunucu hazır sanılmasın. `LogAnalystTest`'e UTC (`Z`) saatli satır eklendi. GitHub'daki ilk çalışmada (PR #1) düzeltme gerekmeden yeşil oldu | 345a59b |
| 27 Ara | P-13.8 | Claude Opus 5.6 (Claude Code) | `pipeline.yml`: Integration ve E2E ikişer parçada aynı anda (matrix). Yerelde iki parçanın sınıfları karşılaştırıldı: ortak sınıf yok, dışarıda kalan yok, toplam 421 ve 32 test GitHub'daki sayıyla aynı | 4. madde (canlının açılışı) kullanıcı kararıyla yapılmadı. GitHub'da (çalışma 52107538897) toplam 15 dk 23 sn'den 12 dk 4 sn'ye indi: Integration 126 → 100, E2E 224 → 156 sn (en yavaş parça); Deploy da bu kez 102 sn kısa sürdü (309 → 207) | 0f64d08 |
| 27 Ara | P-13.9 | Claude Opus 5.6 (Claude Code) | `testwriter/` paketi: `GapFinder` (PIT raporu), `RuleGap` (eksik test analizi), `CodeCheck` (yasak kod), `TestExam` (sınav), `WrongValues` (API testinde yanlış beklenen değerler), `TestWriter` (LLM, en fazla 3 deneme), `Maven` (anahtarsız süreç); `WriteTests` komutu ve `WrittenTestsReport`. Kök `pom.xml`'e `mutasyon` profili. 22 test metoduna gereksinim numarası, NFR-WEB-01. 119 yeni ajan testi. PIT (`testwriter`, `WriteTests`, `WrittenTestsReport`; geçici kopya): 467 bozmadan önce 408'i, eksik testler eklenince 473'ün 446'sı yakalandı. Sınav önce elle yazılmış 9 unit ve 4 API testiyle denendi: iyi testler geçti, kötülerin hepsi doğru nedenle elendi | SectorServiceImpl testi ilk gerçek denemede 3 kez elendi: örnek test, en çok ortak sınıf kullanan testten seçildi; hata mesajının metni denetlenmez oldu; stack trace satırları çıkarıldı. API sınavı uygulamayı dört kez açıyordu (236 sn), tekrarlar yanlış değerli kopyalarla aynı çalışmaya alındı (92 sn) ve sabit ad kullanan test de yakalanır oldu. 2,00 / 2.0 farkı şüphe sayılmıyor. PIT, anahtarları gizleyen satırın hiçbir testle denenmediğini gösterdi, `MavenTest`'e miras testi eklendi. JavaParser Türkçe Windows'ta `int`'i `ınt` yazıyordu, düzeltildi | 6a56610 |
| 27 Ara | P-13.10 | Claude Opus 5.6 (Claude Code) | Önce ayrı dosya (`ai-test-yazari.yml`, K22): GitHub'da denendi, PR #2'yi açtı. Sonra K23 ile `pipeline.yml`'in içine 5b olarak taşındı: `yazar-kontrol`, `test-yazari`, `test-pr` işleri, Deploy'un yeni koşulu. Ajanda `GEMINI_RPM`, önce kural boşlukları, şüphe için GitHub uyarısı, `WiderTests` | Kullanıcının itirazı: şüphe canlıya çıktıktan sonra öğreniliyordu. PR #2'nin iki unit testi integration'da denenen davranışa yazılmıştı. LLM'e test adlarını vermek yetmedi, kodlarını veren ayrı soru eklendi. Tek denemede Gemini'nin 503'ü yüzünden soru cevapsız kalınca üç denemeye çıkarıldı ve raporda gösterildi | 6c764e3, 48acfd1 |
| 27 Ara | P-13.11 | Claude Opus 5.6 (Claude Code) | `repair-tests` komutu ve `repair/` paketi: `BrokenTestFinder`, `Classifier`, `RuleChanges` (gereksinim metninin git'teki eski hâli), `ExpectationGuard` (beklenti koruması), `RepairExam`, `TestRepairer`, `CauseFinder`; `BrokenTestsReport`. P-13.9'dan ortak parçalar `TestRun`, `ProjectSources`, `Git`, `OutputFolder` olarak ayrıldı. 54 yeni ajan testi | Beklentiyi dolaylı değiştirmenin yolları (yerel değişken, `if (false)`, başka sınıftan `assertThat`) sonradan kapatıldı. Gerçek denemede ad değişikliğinin arkasındaki hata bulundu ama nedeni sorulmuyordu, eklendi. Rapor değişmeyen satırları da gösteriyordu, sadece farkı gösteren biçime geçildi | f838dd3 |
| 28 Ara | P-13.11 | Claude Opus 5.6 (Claude Code) | Beşinci durum "test değişmiş": `TestEdits`, `Classifier`'da ayırma, raporda "Değişen testler" bölümü. 6 yeni ajan testi | Beklenen değeri elle bozulan test "kod bozulmuş" görünüyordu. Silinen hazırlık metodu ilk hâlde görülmüyordu, eklendi | e4c24d3 |
| 27–28 Ara | P-13.12 | Claude Opus 5.6 (Claude Code) | `TestIdChanges` (kimlik farkı), `TestIdRepairer` (eşlemeyi LLM söyler, dosyayı Java değiştirir), E2E ayırma ve sınavı, aynı numaralı testler. `pipeline.yml`: üç aşamada rapor saklama, `kirilan-test` ve `onarim-pr` işleri. GitHub'da PR #4'ü açtı. Ajanın 462 testi Windows'ta ve Linux'ta geçiyor | Gerçek denemeler gösterdi, düzeltildi: ortak sınıftaki kimlikte kırılan testler sınava girmiyordu; silinen düğmenin testleri boşuna tekrarlanıyordu (297 → 14 sn); LLM ortak sabiti değiştirmek istiyordu; kimliği yardımcı metotla kullanan dosya sınanmadan "3 kez geçti" yazılıyordu | 5d47545, 4817d8a, c095164, 49e9b15 |
| 28 Ara | P-13.13 | Claude Opus 5.6 (Claude Code) | Demo hatası (`demo/ai-hata`: dosya jar'ın içinden `getFile()` ile okunuyor) ve bozuk test (`demo/test-bozuk`), iki taslak PR. `ai-agent.md`, `hoca-sorulari.md`, `AGENTS.md`, README tablosu ve `PLAN.md` kapatıldı | Demo hatasına kendi unit testi de eklendi, hata yine de testlerden kaçıyor | f5ff6fe (1. adım) |
