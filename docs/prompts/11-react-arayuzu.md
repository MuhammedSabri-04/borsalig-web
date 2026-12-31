---
tags: [borsalig, ydg, pdd, prompts, react, arayuz]
---

# 11 – React arayüzü

**Amaç:** Mobil uygulamayla aynı tasarım dilini kullanan, bilgisayar ekranına göre yerleştirilmiş web arayüzü. Aynı `/api/v1` API'sini kullanır, Spring Boot'un jar'ı içinde tek uygulama olarak yayınlanır.

**Bağlam:** Faz 0–8 bitti, `requirements.md`'deki bütün `/api/v1` adresleri yayında (AC-10.13). `SecurityConfig` API dışındaki adresleri açık bırakıyor (P-5.4), CORS kapalı (NFR-SEC-06). Selenium senaryoları `12-selenium-e2e.md`'de yazılacak ve bu dosyadaki `data-testid` adlarını kullanacak.

**Gereksinimler:** FR-AUTH-01, 02, 04…08, 11…15 · FR-MKT-01…13 · FR-SIM-01, 08, 09, 10 · FR-TRD-01, 02, 05, 07, 08, 10, 11, 17, 18, 22, 23, 25, 26, 29 · FR-PRT-02…05, 07 · FR-LGE-01…14, 16, 18, 21…25 · FR-ANN-01…04 · FR-USR-01…07 · FR-ROLE-01…05 · FR-RPT-01, 02 · FR-WCH-01…06 · FR-ALR-01, 03, 04, 06, 07 · FR-NTF-01…04, 07, 08 · NFR-API-04, 05, 07, 08 · NFR-SEC-03, 05, 06

**Referans dokümanlar:** `AGENTS.md` "React arayüzü" · `docs/PLAN.md` K1, K8, K11 · `docs/requirements.md` (ilgili modül) · `borsalig-mobile: docs/02-functional-requirements.md` "Ortak ekran davranışı" ve "Ekranlar ve gereksinimler" (ekranların davranışı) · `borsalig-mobile: docs/06-authentication-authorization.md` §6, §7 (menü ve buton yetkileri) · Tasarım: [BorsaLig mobil ekranları](https://claude.ai/artifact/ReQpQggME1qpWu5WB4ydyu), "A Puan Durumu" sayfası, 24 Ara hâli

> [!note] Kullanıcının 24 Ara kararları
> **K11:** Web ve mobil tek tasarım dilini paylaşır (renk, yazı tipi, etiket, para biçimi, durum rozeti), yerleşimleri ayrıdır. Tasarımın kaynağı kullanıcının mobil ekran tasarımıdır.
> **Kapsam:** Takip listesi, fiyat alarmı ve bildirim sayfaları web'de de olur. Yönetim sayfalarından sonra yapılır (P-11.12).

> [!note] Kullanıcının 25 Ara kararı
> **Kayıt:** Web'de kayıttan sonra ana sayfa değil giriş sayfası açılır, kullanıcı oradan girer. API değişmez: kayıt cevabı token taşımaya devam eder (mobil kullanıyor), web onu saklamaz.

> [!note] Bu dosyanın onayıyla `requirements.md`'de değişen (24 Ara, işlendi)
> FR-TRD-18: `GET /orders` isteğe bağlı `status` parametresi alır (`PENDING`, `FILLED`, `REJECTED`, `CANCELLED`). Bilinmeyen değer 400, verilmezse bütün emirler döner. Tasarımdaki "Tümü / Bekleyen / Gerçekleşen / Red" süzgeci bunu istiyor. Liste sayfalı geldiği için süzme tarayıcıda yapılamaz, sadece açık sayfayı süzerdi.

## Bu dosyadaki kararlar

"Denendi" yazanlar 24 Ara'da projenin dışında, geçici bir klasörde denendi.

| Konu | Karar | Neden |
|---|---|---|
| Sürümler | React 19.3.1, react-router 8.5.5, Recharts 3.11.3, Vite 8.4.6, `@vitejs/plugin-react` 6.4.0, Node 24.11.1 | Denendi: birlikte kuruluyor ve derleniyor. Node, kullanıcının bilgisayarındaki sürümle aynı; pipeline da bunu kullanır |
| Stil | Düz CSS ve CSS değişkenleri, bileşen kütüphanesi yok | Renkler tek dosyada durur, mobil tema da aynı değerleri alır |
| Yazı tipi | Sofia Sans ve Sofia Sans Extra Condensed, `@fontsource` paketlerinden | Uygulamayla birlikte sunulur; sayfa ve Selenium testleri dış siteye bağlı kalmaz |
| ₺ işareti | Kalın başlık sayılarında ayrı bir parça olarak, daha küçük ve gövde yazı tipiyle | Denendi: iki yazı tipinde de ₺ yok, tarayıcı başka yazı tipinden getiriyor ve işaret sayıdan iri duruyor |
| React çıktısı | Vite doğrudan `target/classes/static`'e yazar | Denendi. Üretilen dosyalar kaynak koda ve Git'e karışmaz, jar'a kendiliğinden girer |
| React ne zaman derlenir | Sadece jar paketlenirken (Maven `prepare-package` aşaması). `spring-boot:run` ve `test` React'e dokunmaz, atlama bayrağı gerekmez | Denendi. Daha erken bir aşamada (`generate-resources`) olsaydı backend'in her başlatılışında da çalışırdı. Unit ve integration testlerinin arayüze ihtiyacı yok. Paketleme her zaman derler: arayüzsüz jar çıkmaz |
| Paket kurulumu | Yerelde `npm install`, pipeline'da `npm ci` (`-Dfrontend.install=ci`) | Denendi: `npm ci` `node_modules`'u silip baştan kurar. `npm run dev` açıkken Windows silmeye izin vermez, klasör yarım kalır. Pipeline'da temiz kurulum istenir: kilit dosyası `package.json`'a uymazsa hata verir. İkisi de `--no-save` ile çalışır: Maven'in indirdiği npm ile bilgisayardaki npm farklı sürümdeyse `package-lock.json`'ı baştan yazıyordu |
| Sayfa yenileme | Controller yerine statik dosya çözücü (`SpaConfig`) | Her yeni sayfa için backend'e adres eklemek gerekmez. `/api/**` hiç etkilenmez, olmayan API adresi 404 JSON dönmeye devam eder |
| Token | `localStorage` | Sayfa yenilenince oturum sürer. XSS riski raporda belirtilir: sayfaya kötü niyetli kod girerse token'ı okuyabilir. Önlem: React metni kaçışlı yazar, `dangerouslySetInnerHTML` kullanılmaz |
| Veri okuma | Küçük bir `useApi` hook'u | Ek kütüphane gerekmez. Periyodik yenileme ve eski cevabı yok sayma tek yerde |
| Hitap | Arayüz metinleri tasarımdaki gibi "sen" diliyle, backend mesajları olduğu gibi | Tasarım böyle yazılmış. Mobil 02'deki "siz"li metinler yerine tasarımdakiler kullanılır |
| Tasarım yönergeleri | Sayfa Taste Skill 2.6 yönergesiyle tasarlanır, parça bitince Impeccable ile denetlenir. İkisi aynı anda kullanılmaz. Bu dosyadaki tasarım diliyle çelişirlerse bu dosya geçerlidir | Kullanıcının 24 Ara kararı: arayüz yapay zekâ kalıbı gibi görünmesin. İki yönerge aynı anda birbirini bozabilir |
| Adresler | Türkçe, Türkçe karaktersiz (`/piyasalar`, `/ligler/12`) | Kullanıcının gördüğü metin Türkçedir. Dosya ve değişken adları İngilizce kalır |

## Tasarım dili (mobil ile ortak)

| Değişken | Değer | Nerede |
|---|---|---|
| `--color-primary` | `#0B4A58` | Menü, başlık bandı, ana buton, bağlantı |
| `--color-primary-dark` | `#07343F` | Üstüne gelince |
| `--color-primary-light` | `#2E6C7A` | Petrol zemin üstünde çizgi ve üstüne gelince |
| `--color-on-primary-soft` | `#C9DEE2` | Petrol zemin üstünde ikincil metin |
| `--color-accent` | `#FFC36B` | Tek anlamı "sen buradasın": sıralamada kendi satırın, menüde açık olan sayfa, petrol zeminde seçili sekme. Bir de bildirim rozeti. Beyaz zeminde ince çizgi olarak `#D9820F` (`--color-accent-on-light`) |
| `--color-text` / `--color-text-soft` | `#0C2127` / `#4E656C` | Ana metin / ikincil metin |
| `--color-line` / `--color-input` | `#CFDBDE` / `#7F969C` | Satır çizgisi / form alanı kenarı |
| `--color-surface-soft` / `--color-skeleton` | `#E9F0F1` / `#D5E1E3` | Soluk zemin / yükleniyor kutuları |
| `--color-profit` / `--color-loss` | `#0A6B3D` / `#A8231C` | Kâr / zarar. Kehribar zeminde kâr `#075431` |
| `--color-rank-1`, `-2`, `-4`, `-5` | `#2E6C7A` · `#3A7A88` · `#245E6B` · `#33717F` | Giriş ekranındaki örnek sıralamanın çubukları (3. çubuk kehribar) |
| Rozetler (zemin / yazı) | yeşil `#DDF1E5` / `#0A6B3D` · sarı `#FFEBCB` / `#7A4A00` · kırmızı `#FBE3E1` / `#A8231C` · gri `#E9F0F1` / `#4E656C` | Gerçekleşti, Devam ediyor · Bekliyor, Başlamadı · Reddedildi · İptal edildi, Bitti |

- **Yazı:** gövde Sofia Sans 16 px (400, 600, 700). Başlık, sembol ve büyük sayı Sofia Sans Extra Condensed (700, 800). Sayılar `tabular-nums`. Boylar `tokens.css`'te `rem` olarak durur (14, 15, 16, 18, 20 gövde; 26, 34, 50 başlık), başka dosyada `px` yazı boyu yazılmaz. Tıklanan her şey en az 44 px.
- **Biçim:** köşe 4 px, gölge yok, bölümler çizgi veya soluk zeminle ayrılır. Yeşil ve kırmızı sadece kâr/zarar ve durum için kullanılır.
- **İmza öğesi:** lig sıralamasında kullanıcının kendi satırı kehribar zeminli ve "Sen" yazılı.
- **Web yerleşimi:** solda 232 px petrol menü, sağda içerik (en fazla 1200 px). Mobildeki satır listeleri web'de tablo olur. 900 px altında menü üst çubuğa iner ve düğmeyle açılır; eşik `em` ile yazılır (56.25em), tarayıcısında yazıyı büyüten kullanıcıda düzen sıkışmaz.

## Sayfalar

| Adres | Sayfa | Gereken yetki | Mobil ekran | Prompt |
|---|---|---|---|---|
| `/giris`, `/kayit` | Giriş, kayıt | Girişsiz | 1, 2 | P-11.3 |
| `/` | Ana sayfa | Giriş yapmış herkes | 3 | P-11.9 |
| `/piyasalar` | Varlık listesi | Giriş yapmış herkes | 4 | P-11.5 |
| `/varliklar/:id` | Varlık detayı ve emir formu | Giriş yapmış herkes, form `ORDER_CREATE` | 5, 6 | P-11.5, P-11.6 |
| `/portfoy` | Portföy | `PORTFOLIO_READ` | 8 | P-11.7 |
| `/emirler` | Emirler ve işlemler | `PORTFOLIO_READ` | 7 | P-11.7 |
| `/ligler` | Liglerim, tüm ligler | `LEAGUE_READ` | 9 | P-11.8 |
| `/ligler/yeni`, `/ligler/:id/duzenle` | Lig formu | `LEAGUE_CREATE` | 10 | P-11.8 |
| `/ligler/:id` | Sıralama ve bilgi | `LEAGUE_READ` | 11 | P-11.8 |
| `/duyurular` | Duyurular | Giriş yapmış herkes | 3 | P-11.9 |
| `/profil` | Ad ve şifre | Giriş yapmış herkes | 13 | P-11.9 |
| `/yonetim/kullanicilar`, `/yonetim/kullanicilar/:id` | Kullanıcı listesi ve detayı | `USER_READ` | 14 | P-11.10 |
| `/yonetim/kullanicilar/yeni` | Kullanıcı ekleme | `USER_CREATE` | 14 | P-11.10 |
| `/yonetim/roller` | Roller ve yetkiler | `ROLE_MANAGE` | 15 | P-11.10 |
| `/yonetim/piyasa` | Varlıklar, piyasalar ve sektörler, piyasa olayı, duyurular | `MARKET_MANAGE`, `INSTRUMENT_*`, `MARKET_EVENT_TRIGGER`, `ANNOUNCEMENT_*` kodlarından biri | 16 | P-11.11 |
| `/yonetim/piyasa/varliklar/yeni`, `/yonetim/piyasa/varliklar/:id` | Varlık ekleme, düzenleme ve silme | `INSTRUMENT_CREATE`; `INSTRUMENT_UPDATE` veya `INSTRUMENT_DELETE` | 16 | P-11.11 |
| `/yonetim/piyasa/piyasalar/yeni`, `/yonetim/piyasa/piyasalar/:id` | Piyasa ekleme, düzenleme ve silme | `MARKET_MANAGE` | yok (M26) | P-11.11 |
| `/yonetim/piyasa/duyurular/yeni`, `/yonetim/piyasa/duyurular/:id` | Duyuru yazma ve düzenleme | `ANNOUNCEMENT_CREATE`; `ANNOUNCEMENT_UPDATE` | 16 | P-11.11 |
| `/yonetim/raporlar` | Raporlar | `REPORT_READ` | 20 | P-11.11 |
| `/takip` | Takip ettiklerim | `WATCHLIST_MANAGE` | 17 | P-11.12 |
| `/alarmlar` | Fiyat alarmları | `ALERT_MANAGE` | 18 | P-11.12 |
| `/bildirimler` | Bildirimler | Giriş yapmış herkes | 12 | P-11.12, P-11.13 |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" ile şu ek bağlam konur:

```text
Bu iş frontend/ klasöründeki React uygulamasıdır. JavaScript (TypeScript yok), fonksiyon bileşenleri, düz CSS. İzin verilen paketler: react, react-dom, react-router, recharts, iki @fontsource paketi. Başka paket eklemeden önce sor.
- Sayfalar src/pages/, ortak bileşenler src/components/, API çağrıları src/api/, oturum src/auth/, hook ve biçimlendirme src/lib/. Bileşen fetch çağırmaz, src/api'deki fonksiyonu çağırır.
- Hesap yapma: bakiye, kâr/zarar, sıra, piyasa açık mı hep cevaptan okunur. Tek istisna emir formundaki "yaklaşık tutar".
- Her veri sayfası dört durumu gösterir: yükleniyor (gri kutular), hata ("Tekrar dene"), boş (sayfaya özel metin), veri. Yazma sürerken buton kapalıdır, istek iki kez gitmez.
- Buton ve menü yetki koduna göre gizlenir, rol adına bakılmaz. Bu sadece görünüştür, asıl kontrol backend'dedir.
- Etkileşimli her elemanda ve testin okuyacağı her değerde data-testid: İngilizce, küçük harf, tireli (login-submit, instrument-row-THYAO, portfolio-available-cash).
- Yapay zekâ kalıbı görünümden kaçın: kart ızgarası, degrade, gölge, parlama, öğenin solunda renkli şerit, büyük harfli küçük üst başlık, süs rozeti ve süs simgesi yok. Metin kısa ve somut, uydurma sayı veya vaat yok.
- Form alanlarının etiketi vardır, tıklanan şey gerçek button veya a elemanıdır, klavyeyle kullanılabilir.
- Her dosyanın ilk satırı: // P-11.x – kısa açıklama
```

### P-11.1 – İskelet ve tema
```text
frontend/ klasöründe Vite + React uygulaması kur: package.json (sürümler "Bu dosyadaki kararlar" tablosunda, ^ olmadan), package-lock.json, vite.config.js, index.html (lang="tr", başlık BorsaLig), src/main.jsx, src/router.jsx, src/styles/tokens.css, src/styles/base.css.
- src/components/Logo.jsx ve sekme simgesi public/favicon.svg: tasarımın açılış ekranındaki üç çubuk işareti (giderek kısalan, ortadaki kehribar) ve "BorsaLig" yazısı.
- vite.config.js: port 5173 ve strictPort; /api istekleri http://localhost:8080'e yönlenir; build çıktısı ../target/classes/static, emptyOutDir açık.
- tokens.css: "Tasarım dili" tablosundaki renkler ve yazı tipleri CSS değişkeni olarak. Başka hiçbir CSS dosyasında renk kodu yazılmaz.
- Şimdilik tek sayfa: logo, renk örnekleri ve GET /api/v1/users/me cevabının durum kodu. Token olmadığı için 401 beklenir; bu, yönlendirmenin backend'e ulaştığını gösterir. P-11.3'te kalkar.
- .gitignore: frontend/node_modules/ ve frontend/node/.
```

### P-11.2 – API katmanı ve oturum
```text
src/api/client.js: request(method, path, {query, body, anonymous}) fonksiyonu; token'ı localStorage'da saklayan fonksiyonlar da burada.
- /api/v1 önekini ve varsa Authorization: Bearer başlığını ekler, RootEntity'den data'yı çıkarır.
- Hatada ApiException(status, code, message, fieldErrors) fırlatır. exception.message liste ise fieldErrors'a [{field, message}], metin ise message'a gider.
- Cevap JSON değilse (backend kapalıyken Vite 500 ve düz metin döner) veya hiç gelmezse: "Sunucuya ulaşılamadı".
- 401: login ve register (anonymous) dışında oturum biter: token silinir, /giris açılır. 1007'de backend'in mesajı, diğerlerinde "Oturumun sona erdi, yeniden giriş yap" gösterilir. Eski token'la gidip geç dönen 401, bu arada açılan yeni oturumu kapatmaz.
- 403: mesaj gösterilir ve /users/me yeniden okunur, menü yeni yetkilere göre çizilir (FR-ROLE-04).
src/api/ altında modül başına bir dosya: auth, users, markets, instruments, orders, portfolios, leagues, announcements. Diğerleri kendi prompt'unda eklenir.

src/auth/AuthContext.jsx: user, permissions, can(kod), login, logout, refreshUser. Kayıt oturum açmaz, sayfa src/api/auth.js'teki register'ı doğrudan çağırır. Açılışta token varsa GET /users/me okunur; ağ hatasında token silinmez, "Tekrar dene" gösterilir. expiresAt tarayıcı saatiyle karşılaştırılmaz. Çıkışta POST /auth/logout çağrılır, sonuç ne olursa olsun token silinir. localStorage sekmeler arasında ortaktır: başka sekmede çıkış ya da başka hesapla giriş yapılırsa bu sekme de kullanıcıyı yeniden okur, ekranda eski ad kalmaz.
src/auth/RequireAuth.jsx: girişsizi /giris'e, yetkisi olmayanı / adresine "Bu sayfaya erişim yetkin yok" mesajıyla gönderir. Girişli kullanıcı /giris ve /kayit'a gelirse / adresine gider.
Açılışta kullanıcı okunana kadar hiçbir sayfa çizilmez, giriş formu bir an görünüp kaybolmaz.
src/components/: Icon (tasarımdaki simgeler), Button (gönderirken kapalı, üç çubuk hareketli), Loading (gri kutular), ErrorView (mesaj ve "Tekrar dene"), Toast (sayfanın altında tek satır kısa mesaj; birkaç saniye sonra kapanır, yeni mesaj eskisinin yerine geçer).

src/lib/useApi.js: useApi(fonksiyon, bağımlılıklar, {interval}) → {data, error, loading, reload}. Bağımlılık değişince önceki isteğin cevabı yok sayılır. interval verilirse periyodik okur; sekme gizliyken durur, görünür olunca bir kez okur. Yenileme hatası eldeki veriyi silmez. keepPrevious verilirse bağımlılık değişince yeni cevap gelene kadar eski veri kalır ve stale true olur (P-11.5).
src/lib/format.js: para 1.234,56 ₺ · fiyat en az 2, en fazla 4 hane · kâr/zarar işaretli (+1.234,56 ₺, −689,80 ₺) · yüzde +%2,35 · zaman 24.12.2026 14:05. Zaman metinden ayrıştırılır, tarayıcının saat dilimiyle çevrilmez (NFR-API-08).
src/lib/labels.js: sabit değerlerin (rol, emir ve lig durumu, yön, alarm koşulu, bildirim türü) Türkçe etiketleri mobil 02'deki tablodan; bilinmeyen değer olduğu gibi yazılır.
```

### P-11.3 – Kabuk, ortak bileşenler, giriş ve kayıt
```text
src/components/: AppLayout (sol menü + içerik), PageHeader, Field (etiket, hata, ipucu; şifrede göster/gizle), FormError, Can (yetki yoksa hiçbir şey çizmez). Diğer ortak bileşenler (Select, Tabs, Badge, DataTable, Pagination, EmptyState, ConfirmDialog, Money) ilk kullanıldıkları sayfayla birlikte yazılır.

src/lib/useForm.js: form değerleri, alan hataları ve gönderim tek yerde. Kontrol hatalıysa istek gitmez. Backend'in alan hatası alanın altına, kalanı formun altına düşer. Gönderim sürerken ikinci kez gönderilmez.

Sol menü (gereken kod "Sayfalar" tablosunda; öğesi kalmayan grubun başlığı da görünmez):
- Ana sayfa, Piyasalar, Portföy, Emirlerim, Ligler
- Yönetim: Kullanıcılar, Roller ve yetkiler, Piyasa yönetimi, Raporlar
- Altta: kullanıcının adı ve rolü, Profil, Çıkış yap
Menüye sadece sayfası yazılmış öğeler eklenir, boş sayfaya giden bağlantı olmaz.
Açık olan sayfanın öğesi, sıralamadaki "Sen" satırı gibi sol kenara yapışık kehribar çubuktur. Dar ekranda menü çubuğu kaydırınca üstte kalır. İlk Tab ile "İçeriğe geç" bağlantısı görünür.

Giriş: solda petrol zemin üstünde "BorsaLig – Sanal parayla al sat, arkadaşlarını geç." ve 3. satırı kehribar "Sen" olan örnek sıralama, sağda form. Geniş ekranda sıralama baskındır ve form "Sen" satırının hizasından başlar; dar ekran mobil tasarımla aynıdır. 401 mesajı formun altında; şifre temizlenir ve odak şifre alanına gider, e-posta kalır.
Kayıt: görünen ad, e-posta, şifre. "Hesabın 100.000 ₺ sanal parayla açılır. Gerçek para yatırılmaz." 400 alanın altında, 409 e-posta alanının altında. Başarıda giriş sayfası açılır: "Hesabın açıldı. Şifrenle giriş yap." yazar, e-posta dolu gelir, odak şifre alanındadır. Geri tuşu dolu kayıt formuna dönmez.
Form kontrolü: e-posta biçimi, şifre en az 8 karakter, ad 1–50. Hatalıysa istek gitmez ve odak ilk hatalı alana gider. Gönderim sürerken buton odağını kaybetmez, yeni tıklama yok sayılır.
Ana sayfa şimdilik sadece karşılama metni ve rol; bölümleri P-11.9'da gelir. Bilinmeyen adreste "Sayfa bulunamadı", beklenmeyen arayüz hatasında "Bir şeyler ters gitti" ve "Sayfayı yenile".
testid: login-email, login-password, login-submit, login-error, login-registered, go-register, register-name, register-email, register-password, register-submit, register-error, go-login, nav-<öğe>, nav-toggle, skip-link, logout, current-user, go-home, retry, reload. Alan hatası <alan>-error, şifre gözü <alan>-toggle.
```

### P-11.4 – Spring Boot'a gömme #birlikte
```text
pom.xml: frontend-maven-plugin 2.0.2. prepare-package aşamasında üç adım: install-node-and-npm (v24.11.1), npm install, npm run build. Böylece sadece jar paketlenirken çalışır, spring-boot:run ve test React'e dokunmaz. Kurulum komutu frontend.install özelliğinden gelir: varsayılan install, pipeline'da ci. Paketleme package-lock.json'ı değiştirmez (--no-save). React derlenmezse paketleme durur, jar çıkmaz.

config/SpaConfig (WebMvcConfigurer): "/**" için classpath:/static/ ve özel PathResourceResolver.
- Dosya varsa dosya döner.
- Yolun ilk parçası api, actuator, swagger-ui veya v3 ise ya da son parçasında nokta varsa (eksik .js gibi) bulunamadı sayılır.
- Diğer her yol index.html döner. React derlenmemişse index.html de yoktur, cevap 404 kalır.
Unit test (geçici klasördeki örnek dosyalarla): dosya, sayfa adresi, iç içe sayfa adresi, api/ yolu, eksik .js, React derlenmemişken sayfa adresi. Integration: token'la olmayan /api/v1 adresi hâlâ 404 ApiError, tokensız 401; API dışı adrese SpaConfig'in çözücüsü bakar.
SecurityConfigTest'te API dışındaki olmayan adres artık /olmayan.js ile denenir: /olmayan-adres bir sayfa adresidir. Spring'in hazır giriş formu testi durum koduna değil forma ve yönlendirmeye bakar. İki test de React derlenmiş olsa da olmasa da aynı sonucu vermeli.

pipeline.yml: Build komutuna -Dfrontend.install=ci. Unit ve Integration komutları değişmez. Dockerfile, docker-compose.yml ve application.yml değişmez (K8: jar hazır kopyalanır).
AGENTS.md: komutlara package -DskipTests (React'i de derler), e2e komutuna "önce package" notu (React test sırasında derlenmez), frontend/ klasör ağacına auth/, lib/, styles/ eklenir.
```

### P-11.5 – Piyasalar ve varlık detayı
```text
/piyasalar: arama kutusu (yazma 300 ms durunca), piyasa sekmeleri (Tümü, sonra GET /markets'tan gelenler, altında Açık / Kapalı), sektör seçimi, tablo (sembol, ad, piyasa, sektör, fiyat), sayfalama.
- Süzgeçler ve sayfa adres çubuğunda durur (?market=BIST&q=thy&page=2), yenileyince kaybolmaz. Sayfa 1'den başlar, 1 ise yazılmaz. Süzgeç değişince ilk sayfaya dönülür. Sekme, sektör ve sayfa değişimi tarayıcı geçmişine yazılır (geri tuşu önceki süzgece döner), arama yazılmaz. Adresteki geçersiz sayfa veya sektör yok sayılır.
- Sekmelerin altında bulunan varlık sayısı; piyasa seçiliyse adı ve saatleri. Saat yazımı: "Hafta içi 10:00–18:00", "Hafta içi gün boyu", hafta sonu da açıksa "Gün boyu". Böylece cumartesi öğlen BIST'in neden kapalı olduğu anlaşılır.
- Tablonun her satırı tek bağlantıdır, tamamına tıklanır. 900 px altında satır mobil tasarımdaki gibidir: sembol, ad ve altında piyasa kodu, fiyat.
- Fiyat 5 sn'de bir yenilenir. Son değişimin yönü tasarımdaki gibi ok ve renkle görünür (mobil FR-MOB-15). Yenileme hata verirse eldeki fiyatlar kalır ve bu yazılır.
- Süzgeç değişince yeni liste gelene kadar eskisi soluk kalır, sayfa boşalıp dolmaz.
- Boş: "Aramana uyan varlık yok" ve "Süzgeçleri temizle". Adresteki sayfa son sayfadan büyükse "Bu sayfada varlık yok" ve "İlk sayfaya dön".
/varliklar/:id: petrol başlık bandında "Piyasalar" (geldiği süzgeçlere geri döner), sembol, ad, büyük fiyat, piyasa açık/kapalı ve saatleri. Altında fiyat grafiği (Recharts çizgi; son 60 / 240 / 1.000 kayıt, üstüne gelince, dokununca veya ok tuşlarıyla kaydın fiyatı ve zamanı), sektör, kişisel portföydeki adet (PORTFOLIO_READ). Emir formu gelince sağa yerleşir (P-11.6).
- Fiyat ve grafik 5 sn'de bir yenilenir. Kayıt yoksa "Henüz fiyat geçmişi yok". Fiyat hiç değişmediyse eksende sadece o fiyat yazar.
- 404 veya adreste sayı olmayan id: "Varlık bulunamadı" ve "Piyasalara dön". Pasif varlıkta "Pasif" rozeti görünür, emir formu görünmez.
Menüde Piyasalar öğesi, varlık detayında da açık görünür. Dar ekranda menüden açık olan sayfaya basılınca da menü kapanır.
Sayfa geçişi (bütün sayfalar): yeni sayfa baştan açılır, geri tuşunda liste kaldığı yerde durur. Sayfa değişince klavye odağı yeni sayfanın içeriğine geçer (src/lib/usePageFocus.js), süzerken yerinde kalır.
Recharts kullanan sayfalar ayrı parça olarak yüklenir (react-router lazy), ilk açılış ağırlaşmaz. Parça inerken açık olan sayfa soluklaşır.
src/components/: SearchField, Tabs, Select, Pagination, EmptyState, Badge, Money (₺ küçük ve gövde yazı tipiyle), LivePrice (yön oku), RefreshError (yenileme hatası), PriceChart.
testid: nav-markets, instrument-search, market-tab-<kod>, market-tab-all, sector-filter, instrument-count, instrument-row-<sembol>, instrument-price, clear-filters, first-page, page-prev, page-next, page-status, empty-state, refresh-error, back-to-markets, instrument-symbol, market-status, instrument-passive, price-range-<60|240|1000>, price-chart, instrument-sector, instrument-holding, instrument-not-found.
```

### P-11.6 – Emir verme
```text
Varlık detayında grafiğin sağındaki form, sadece ORDER_CREATE olana görünür. İzleyici Al / Sat göremez (FR-TRD-17). 1024 px altında yan yana sığmaz, form grafiğin altına iner. O zaman ilk ekranda görünmez, başlıktaki "Emir ver" düğmesi forma indirir.
- Alım / Satım seçimi; portföy seçimi (kişisel, ya da leagueStatus = ACTIVE ve leftAt boş olan lig portföyleri); adet (− ve + düğmeli); alımda kullanılabilir nakit, satımda kullanılabilir adet ve "Tümünü sat".
- Seçilen portföy sekme açık kaldıkça hatırlanır (mobil FR-PRT-02). Detaydaki "Kişisel portföyünde 80 adet" satırı seçili portföye göre değişir ("Ofis Ligi portföyünde 12 adet"). Nakit ve adet 5 sn'de bir ve her emirden sonra yenilenir, okunamıyorsa eski sayı gösterilmez.
- Yaklaşık tutar = adet × son fiyat. "Son fiyat 318,40 ₺, komisyon hariç. BIST komisyonu binde 2." (oran GET /markets'tan).
- Piyasa kapalıysa sarı kutu: "Emrin kuyruğa alınır. Piyasa açılınca açılış fiyatından gerçekleşir, şimdiki fiyattan değil. O zamana kadar tutar bloke edilir." (satımda "satacağın adet"). Buton "Emri kuyruğa gönder" olur.
- Kontrol: adet tam sayı ve en az 1, satımda en fazla kullanılabilir adet. "1.000" bindir, "1,5" hatadır: virgül sessizce silinip 15 adet olmaz. Alımda bakiye kontrol edilmez, kararı backend verir.
- POST /orders {portfolioId, instrumentId, side, type: "MARKET", quantity}. Sonuç formun yerine gelir, aynı emir ikinci kez gönderilemez; "Yeni emir ver" forma döner. FILLED: "Emir gerçekleşti", fiyat ve komisyon. PENDING: "Emrin kuyruğa alındı", bloke tutar ya da adet. 422: ret nedeni. 409: backend'in mesajı, emir kendiliğinden yeniden gönderilmez. 403: kısa mesaj (form kaybolsa da okunur). Cevap hiç gelmezse emrin alınmış olabileceği yazar. Hatada form ve yazılanlar yerinde kalır.
- Pasif varlıkta ve pasif piyasada formun yerinde nedeni yazar.
Hazır olmayan sayfaya bağlantı konmaz: "Emirlerim'de gör" ve "Portföye git" P-11.7'de sayfalarıyla birlikte eklenir.
src/components/: OrderPanel (form mu, sonuç mu), OrderForm, QuantityField; Field seçim kutusu da çizer (options). src/lib/usePortfolioChoice.js: portföyler ve seçili olan.
testid: order-jump, order-side-buy, order-side-sell, order-portfolio, order-quantity, order-quantity-minus, order-quantity-plus, order-available, order-sell-all, order-total, order-queue-note, order-submit, order-error, order-result, order-new, order-unavailable.
```

### P-11.7 – Portföy, emirler ve işlem geçmişi
```text
Backend: DtoOrderQueryIU'ya isteğe bağlı OrderStatus status. Verilirse repository durumla süzer, sıra aynı (yeniden eskiye). Bilinmeyen değer 400 ve field: status. Mevcut cevap ve portfolioId kuralı değişmez. Unit ve integration testleri FR-TRD-18 adıyla.

Portföy seçimi iki sayfanın da başlığındadır: kişisel portföy ve bütün lig portföyleri, lig adının yanında durumu ya da "Ayrıldın". Seçim emir formuyla ortaktır, sekme açık kaldıkça hatırlanır. Emir gönderilince o emrin portföyü hatırlanır, emirden sonra açılan Portföy ve Emirlerim başka portföyü göstermez. Liste 60 sn'de bir okunur: sayfa açıkken başlayan ya da biten lig görünür. Emir formunda okunmaz, yoksa lig biterken seçim kendiliğinden kişisel portföye geçer ve emir yanlış portföyden giderdi.

/portfoy: petrol blokta toplam varlık, kâr ya da zarar ve başlangıç bakiyesi. Yanında (dar ekranda altında) hesap özeti: hisse değeri ve nakit, nakdin altında iki parçası: bloke ve kullanılabilir nakit.
- Emir verilemeyen portföyde nedeni yazar: lig başlamadı, lig bitti ya da ligden ayrıldın. Biten ligde ayrıca: buradaki değer fiyatlarla değişmeye devam eder, lig sonucu sıralamada sabittir.
- Pozisyon tablosu: varlık (sembol, ad), adet (varsa bloke adet), ortalama maliyet, güncel fiyat, değer, kâr/zarar ve yüzdesi. Satırın tamamı varlık detayını açar.
- 5 sn'de bir yenilenir. Yenileme hata verirse eldeki değerler kalır ve bu yazılır. Portföy değişince yenisi gelene kadar eskisi soluk kalır.
- Boş: "Bu portföyde pozisyon yok". Emir verilebilen portföyde yanında "Piyasalara git".
/emirler: "Emirler" ve "İşlemler" sekmeleri. Sekme, durum süzgeci ve sayfa P-11.5'teki gibi adres çubuğunda durur (?status=PENDING&page=2, ?tab=trades), portföy değişince ilk sayfaya dönülür.
- Emirler: durum süzgeci (Tümü, Bekleyen, Gerçekleşen, Red, İptal), emir sayısı, tablo: varlık, yön, adet, durum rozeti, ayrıntı, verilme zamanı. Ayrıntı gerçekleşende fiyat ve komisyon (kuyruktan gerçekleştiyse gerçekleşme zamanı da), bekleyende bloke tutar ya da adet, reddedilende ret nedenidir.
- Bekleyen emirde "İptal et" (ORDER_CANCEL). Onay penceresi sonucu önceden söyler: bloke tutar ya da adet yeniden kullanılabilir olur. Düğmeler "Vazgeç" ve "Emri iptal et": "İptal" tek başına yazılmaz, neyi iptal ettiği anlaşılmaz. Başarıda "Emir iptal edildi". Hata pencerede yazar (emir bu arada gerçekleşmiş olabilir). İkisinde de liste yenilenir.
- İşlemler: işlem sayısı, tablo: varlık, yön, adet, fiyat, komisyon, gerçekleşme zamanı.
- İkisi de 20'şer kayıtlık sayfalı ve 5 sn'de bir yenilenir: bekleyen emir sayfa açıkken gerçekleşebilir. Sembol varlık detayına bağlantıdır.
- Boş: "Bu portföyde henüz emir yok" (emir verilebilen portföyde "Piyasalara git"), süzgeçte "Bekleyen emir yok" gibi ve "Tüm emirleri göster", işlemlerde "Henüz gerçekleşen işlem yok". Son sayfadan büyük sayfada "İlk sayfaya dön".
P-11.6'ya eklenir: emir sonucunda "Portföye git" ve "Emirlerim", ret ve cevapsız kalma mesajında "Emirlerim'de gör".

src/components/: DataTable, PagedList (sayfalı listenin yükleniyor, hata, boş ve sayfalama hâlleri, /piyasalar da bunu kullanır), ConfirmDialog, PortfolioSelect, Profit (kâr yeşil, zarar kırmızı). Badge renk alır (tone), RefreshError metin alır, FormError içine bağlantı alır.
- DataTable gerçek bir tablodur, sütunların başlığı vardır. 1024 px altında satırlar mobil tasarımdaki gibi alt alta dizilir, sayfa yana kaymaz.
- ConfirmDialog tarayıcının kendi dialog elemanıdır: arkadaki sayfaya geçilmez, Esc kapatır, odak "Vazgeç"te başlar ve kapanınca basılan düğmeye döner. İstek sürerken "Vazgeç" ve Esc çalışmaz. Chrome ikinci Esc'te pencereyi yine de kapatır (sayfa kullanıcıyı içeride tutamasın diye), sonuç o zaman kısa mesajla söylenir.
src/lib/useListParams.js: listenin adresteki süzgeçleri ve sayfası, /piyasalar da bunu kullanır. src/lib/usePortfolioChoice.js: sayfalar için bütün portföyler, emir formu için emir verilebilenler ve seçili olanın güncel hâli.
testid: nav-portfolio, nav-orders, portfolio-select, portfolio-total, portfolio-profit, portfolio-starting-balance, portfolio-holdings-value, portfolio-cash, portfolio-reserved-cash, portfolio-available-cash, portfolio-note, holding-row-<sembol>, holding-link-<sembol>, holding-quantity-<sembol>, go-markets, orders-tab-orders, orders-tab-trades, order-filter-all, order-filter-<durum>, order-count, order-row-<id>, order-link-<id>, order-status-<id>, order-cancel-<id>, orders-show-all, confirm-dialog, confirm-yes, confirm-no, confirm-error, trade-count, trade-row-<id>, trade-link-<id>, go-portfolio, go-orders.
```

### P-11.8 – Ligler
```text
/ligler: "Liglerim" (LEAGUE_JOIN) ve "Tüm ligler" sekmeleri. Tablo: ad, durum rozeti, başlangıç–bitiş, başlangıç bakiyesi, üye sayısı, "Ayrıldın". Satırın tamamı ligi açar. "Lig oluştur" (LEAGUE_CREATE), "Koduyla katıl" (LEAGUE_JOIN) penceresi; 404, 409 ve 422 pencerede görünür, başarıda lig açılır.
- Sekme ve sayfa adreste durur (?tab=all&page=2). LEAGUE_JOIN'i olmayan rolde sekme yoktur, bütün ligler listelenir. 20'şer kayıt, 60 sn'de bir yenilenir: üye sayısı ve durum sayfa açıkken değişebilir.
- Boş: "Henüz bir ligde değilsin", bütün liglerde "Henüz lig yok".
/ligler/yeni ve /ligler/:id/duzenle: ad (3–50), başlangıç bakiyesi (1.000–10.000.000, düzenlemede kilitli), başlangıç ve bitiş günü ile saati, piyasalar (en az bir). Zaman ofsetsiz gider: 2026-12-28T10:00:00. 400 alanın altında, 404 ve 422 mesaj olarak.
- Yeni ligde bakiye 100.000, saatler 10:00 ve 18:00, bütün piyasalar seçili gelir. Günler boştur: bugünü tarayıcının saati değil sunucu bilir. Bakiye "100000", "100.000" ve "100.000,50" yazılabilir.
- Ligde olan ama sonradan pasifleşen piyasa düzenlemede "Pasif" yazısıyla durur, kaldırılabilir.
- Başkasının ligi ya da başlamış lig düzenlenemez: form yerine nedeni ve lige dönüş bağlantısı çıkar.
- Kaydedince lig açılır. Geri tuşu doldurulmuş forma dönmez.
/ligler/:id: başlıkta ad, durum, bitiş (başlamamış ligde başlangıç). Sıralama sekmesi: sıra, ad, toplam varlık, kâr/zarar; kendi satırın kehribar ve "Sen". Backend'in sırası aynen gösterilir. FINISHED: başlıkta kazanan ve değeri, sıralamanın üstünde "Sıralama bitiş anındaki değerlerle sabitlendi." Bilgi sekmesi: tarihler, bakiye, piyasalar, kurucu, davet kodu ("Kopyala", sadece doluysa), üyeler.
- Başlamamış lig Bilgi sekmesiyle açılır: herkes aynı bakiyededir, gereken şey davet kodu ve üyelerdir. Diğerleri Sıralama ile açılır. Sayfa açıkken lig başlarsa açık olan sekme değişmez.
- Lig ve sıralama 5 sn'de bir yenilenir: yeni katılan üye, başlayan ve biten lig görünür. Biten ligde de okunur, çünkü lig saatinde "Bitti" olur ama değerleri bitiş görevi birkaç saniye sonra sabitler.
- Lig yoksa ya da sayfa açıkken silindiyse "Lig bulunamadı".
İşlemler (hepsi onaylı, pencere sonucu önceden söyler): OWNER ve PENDING → düzenle, üye çıkar, ligi sil. MEMBER, leftAt boş, PENDING veya ACTIVE → ligden ayrıl. Üye çıkınca detay yeniden okunur, davet kodu değişmiştir. Lig silinince listeye dönülür.
- Ayrılma penceresi duruma göre: başlamamış ligde portföy silinir ve kodla yeniden katılınabilir; süren ligde sıralamadan çıkılır, bekleyen emirler iptal edilir ve geri dönülemez.

src/components/: Dialog (tarayıcının dialog elemanı, ConfirmDialog ve JoinLeagueDialog bunu kullanır), JoinLeagueDialog, DetailHeader (petrol başlık bandı, varlık detayıyla ortak), Facts (ad–değer satırları, varlık detayıyla ortak), LeagueInfo (Bilgi sekmesi), LeagueStatus (durum rozeti ve "Ayrıldın"), LeagueNotFound. ConfirmDialog: pencereyi açan düğme işlemden sonra kalkıyorsa odağın döneceği yer verilebilir. DataTable kullanıcının kendi satırını işaretler. useForm, backend'deki adı formdakinden farklı alanı eşler. format.js: gün ve yazılan tutarı okuma.
testid: nav-leagues, leagues-tab-mine, leagues-tab-all, league-row-<id>, league-link-<id>, league-create, league-join, league-join-dialog, league-join-code, league-join-submit, league-join-cancel, league-join-error, league-name, league-balance, league-start-date, league-start-time, league-end-date, league-end-time, league-market-<kod>, league-markets-error, league-submit, league-cancel, league-error, league-title, league-status, league-date, league-winner, league-tab-ranking, league-tab-info, league-invite-code, league-invite-copy, league-start, league-end, league-starting-balance, league-markets, league-owner, league-left-at, league-member-count, league-edit, league-delete, league-leave, member-row-<kullanıcı id>, member-remove-<kullanıcı id>, ranking-note, ranking-row-<sıra>, ranking-name-<sıra>, ranking-total-<sıra>, ranking-profit-<sıra>, league-not-found, back-to-leagues, back-to-league.
```

### P-11.9 – Ana sayfa, duyurular, profil
```text
/ : sayfa lig tablosu gibi açılır, karşılama metni yoktur. Bölümler yetkiye göre çizilir, sıraları: lig sırası, kişisel portföy, diğer ligler, piyasalar, duyurular. Geniş ekranda üstte solda petrol lig bloğu, sağında portföy (Portföy sayfasının düzeni); altında solda ligler ve piyasalar, sağda duyurular.
- Lig sırası (LEAGUE_READ ve LEAGUE_JOIN): kullanıcının ayrılmadığı, süren en yeni lig (GET /leagues?scope=mine, GET /leagues/{id}/ranking). Ligin adı, bitişi, üye sayısı; kullanıcının kehribar satırı ile hemen üstündeki ve altındaki kişi. "Sen" satırı sıralamayı açar. Süren ligi yoksa "Devam eden bir ligin yok", "Lig oluştur" ve "Koduyla katıl".
- Kişisel portföy (PORTFOLIO_READ): toplam varlık, kâr/zarar, kullanılabilir nakit. "Portföye git", son seçilen lig portföyü olsa da kişisel portföyü açar.
- Diğer liglerin: önce süren ligler ve sıran ("6 kişide 5. sıradasın"), sonra başlamamışlar ve başlangıç zamanları; en fazla 3. Biten ve ayrılınan lig yazılmaz. Süren ligi olmayanda başlık "Başlamamış liglerin". Lige katılamayan rolde bunun yerine "Ligler": son 3 lig ve durumları.
- Piyasalar: kod, saatler, Açık / Kapalı. Duyurular: son 3; başlık, metnin ilk iki satırı, yazan, zaman, değiştiyse "düzenlendi". Başlığa basınca /duyurular o duyurudan açılır.
- Her bölüm kendi yükleniyor ve hata durumunu gösterir, biri düşerse diğerleri çalışır. Fiyatla değişen değerler 5 sn'de, kalanlar 60 sn'de bir yenilenir.
- Yönetim kısayolları P-11.10 ve P-11.11'de, "Takip ettiklerim" P-11.12'de sayfalarıyla birlikte eklenir.
/duyurular: sayfalı liste (10'ar, ?page=), tam metin, yazan ve zaman, değiştiyse "düzenlendi". Satır sonları korunur. Boş: "Henüz duyuru yok". Menüde ayrı öğesi yoktur, açıkken Ana sayfa seçili görünür.
/profil: görünen ad ("Kaydet"), e-posta ve rol (salt okunur), şifre değiştirme (eski, yeni, yeni tekrar). Ad kaydedilince menüdeki ad da değişir. Eski şifre yanlışsa 422 o alanın altında, oturum kapanmaz. Şifre değişince alanlar boşalır, oturum açık kalır. Menünün altında, adın ve rolün altında "Profil".

src/components/: Section (başlık, bağlantı, kendi yükleniyor ve hata hâli), AnnouncementMeta (yazan ve zaman). src/lib/accountRules.js: görünen ad ve şifre kuralları, kayıt sayfasıyla ortak. useForm: conflictField yerine errorFields, hangi HTTP hatasının hangi alana ait olduğunu söyler ({ 409: 'email' }, { 422: 'oldPassword' }).
testid: nav-profile, home-league, home-league-name, home-league-date, home-rank-<sıra>, home-rank-own, home-create-league, home-join-league, home-portfolio, home-portfolio-total, home-portfolio-profit, home-portfolio-cash, home-portfolio-link, home-leagues, home-league-<id>, home-leagues-link, home-markets, home-market-<kod>, home-markets-link, home-announcements, home-announcement-<id>, home-announcements-link; bölüm hatasında <bölüm>-error ve <bölüm>-retry, yenilenemeyen bölümde <bölüm>-stale. announcement-<id>, announcement-title-<id>, announcement-body-<id>, announcement-meta-<id>. profile-name, profile-submit, profile-error, profile-email, profile-role, password-old, password-new, password-repeat, password-submit, password-error.
```

### P-11.10 – Kullanıcılar ve roller
```text
src/api/admin.js. Menüde "Yönetim" grubu: Kullanıcılar (USER_READ), Roller ve yetkiler (ROLE_MANAGE). Menü öğeleri src/lib/menu.js'e taşınır: dar ekranda menü kapalı durduğu için ana sayfada aynı öğelerle bir "Yönetim" bölümü de bulunur, geniş ekranda görünmez.

/yonetim/kullanicilar: arama (ad ve e-posta), rol süzgeci, sayfalı tablo (ad, e-posta, rol, durum, kayıt zamanı), yeniden eskiye. Süzgeçler ve sayfa adrestedir (?q=, ?role=, ?page=), bilinmeyen rol yok sayılır. Pasif kullanıcıda "Pasif" rozeti. Satır kullanıcının sayfasını açar, "Kullanıcılar" bağlantısı aynı süzgeçlere döner. Uyan yoksa "Aramana uyan kullanıcı yok" ve "Süzgeçleri temizle".

/yonetim/kullanicilar/yeni (USER_CREATE): görünen ad, e-posta, şifre (kurallar kayıtla ortak), rol (dört seçenek, açıklamasıyla; seçili gelmez, "Rol seç"). 409 e-postanın altında. Eklenince "Kullanıcı eklendi" ve kullanıcının sayfası.

/yonetim/kullanicilar/:id: petrol başlıkta ad ve e-posta; durum, rol, kayıt zamanı. İşlemler:
- "Rolü değiştir" (USER_UPDATE): pencerede dört rol, şu anki seçili gelir, başka rol seçilmeden kaydedilmez.
- "Pasifleştir" / "Aktifleştir" (USER_UPDATE) ve "Kullanıcıyı sil" (USER_DELETE): onay penceresi. Silinince listeye dönülür.
- Backend'in 422 mesajı pencerede olduğu gibi görünür (son aktif Admin, geçmişi olan kullanıcı). Yetki bu arada geri alındıysa düğmeler kalkar, pencere 403 mesajıyla açık kalır.
- Kendi hesabında işlem düğmesi yoktur, yerine nedeni ve "Profil" bağlantısı.
- Olmayan kullanıcı: "Kullanıcı bulunamadı".

/yonetim/roller: dört rol sekmesi (ad ve yetki sayısı, ?role=). Seçili rolün 22 yetkisi konuya göre gruplu onay kutuları (Kullanıcı, Piyasa, Emir ve portföy, Lig, Diğer; her grupta "3 / 5"), her kutuda backend'in açıklaması ve kod. Gruplarda olmayan yeni kod "Diğer"e düşer. Admin rolünde ROLE_MANAGE işaretli ve kilitli: "Admin bu yetkiyi kaybedemez".
- Altta sabit çubuk: değişiklik sayısı, "Geri al", "Kaydet". Değişiklik yoksa ikisi de kapalı. Kaydet işaretli kodların tamamını gönderir, cevaptaki rol gösterilir.
- Alçak ekranda (yan çevrilmiş telefon, çok büyük yazı) çubuk sabit durmaz, listenin sonundadır.
- Kaydetmeden başka role ya da sayfaya geçilirse sorulur, sekme kapatılırken tarayıcı sorar.
- Kendi rolün değiştiyse /users/me okunur, menü hemen güncellenir.

src/lib/roles.js: rollerin sırası ve açıklaması, yetki grupları. src/components/RoleChoice: rol seçimi, ekleme formu ve rol penceresi kullanır. ConfirmDialog: düğmenin rengi seçilebilir (aktifleştirme kırmızı değildir), kısa mesaj isteğe bağlıdır. Lig ve kullanıcı formunun iskeleti (Form) ve geri dönüşü (useGoBack) ortaktır.
testid: nav-users, nav-roles, home-admin, home-admin-<öğe>; users-search, users-role-filter, users-count, user-create, user-row-<id>, user-link-<id>; user-name, user-email, user-status, user-role, user-created-at, back-to-users, user-not-found, user-own-note, user-change-role, user-deactivate, user-activate, user-delete; role-option-<ROL>, onay pencerelerinde confirm-*; user-form-name, user-form-email, user-form-password, user-form-role-error, user-form-error, user-form-submit, user-form-cancel; role-tab-<ROL>, permission-<KOD>, role-changes, role-reset, role-save, role-error.
```

### P-11.11 – Piyasa yönetimi ve raporlar
```text
Menüde "Yönetim" grubuna Piyasa yönetimi ve Raporlar eklenir, ana sayfadaki "Yönetim" bölümüne de gelir. can() ve RequireAuth birden çok kod alabilir, biri yeter.

/yonetim/piyasa: sekmeler (?tab=), her sekme kendi koduyla görünür. Yetkisi olmayan ya da bilinmeyen sekme yerine ilk açık sekme gelir. Ekleme ve düzenleme kendi sayfasında (Form), kaydedince listeye aynı süzgeçlerle dönülür.

- Varlıklar (INSTRUMENT_*): includeInactive=true listesi (sembol, ad, piyasa, sektör, fiyat, durum), arama, piyasa ve sektör süzgeci, sayfa; hepsi adreste. Pasif varlıkta "Pasif" rozeti. Satır düzenleme sayfasını açar.
  - Ekle: piyasa, sektör, sembol (büyük harfe çevrilir), ad, başlangıç fiyatı. 409 sembolün altında.
  - Düzenle: ad, sektör, aktif. Sembol, piyasa ve fiyat değişmez, bilgi olarak görünür.
  - Sil (INSTRUMENT_DELETE): aynı sayfada, onaylı. 422 mesajı pencerede görünür, pasifleştirme aynı formdadır.
- Piyasalar (MARKET_MANAGE): piyasa tablosu (kod, ad, para birimi, saatler, komisyon, durum) ve altında sektörler. Mobil bunu web'e bıraktı (M26), tasarımı yoktur; diğer sekmelerin düzeni kullanılır.
  - Piyasa formu: kod, ad, para birimi, açılış, kapanış (eşitse gün boyu açık), komisyon (binde, 0–50; sitede her yerde "binde 2" yazar), hafta sonu açık, aktif. 409 kodun altında. Silme varlıktaki gibi.
  - Sektör: tek alan olduğu için pencerede eklenir ve adlandırılır, satırında silinir. 409 adın altında.
- Piyasa olayı (MARKET_EVENT_TRIGGER): simülatörün durumu, Durdur / Başlat. Olay formu: hedef türü (Piyasa / Sektör), hedef, yüzde (−50…+50, 0 olamaz, en fazla 2 ondalık). Altında ne olacağı yazar ("Bankacılık sektöründeki bütün aktif varlıkların fiyatı %5,00 düşecek: AKBNK, GARAN."), uygulamadan önce onay. Sonuçta kaç varlığın değiştiği söylenir, hiç yoksa o da.
- Duyurular (ANNOUNCEMENT_*): liste, Yeni duyuru, Düzenle, Sil (onaylı). Başlık 3–100, metin en fazla 2.000 (sayaçlı, çok satırlı). Backend'de tek duyuru okuma adresi yoktur, düzenleme sayfası kaydı listeden bulur.
Olmayan kayıt: "Varlık bulunamadı" gibi başlık ve listeye dönüş.

/yonetim/raporlar (REPORT_READ, grafik kütüphanesi için lazy): dört sayı (aktif kullanıcı, devam eden lig, bugünkü işlem, bugünkü hacim), bugün en çok işlem gören varlıklar (yatay çubuk, sayısı sağında), bugünkü hacmin piyasalara dağılımı (pasta, yanında ad, yüzde ve tutar). Grafikler Recharts ile, 60 sn'de bir yenilenir.
- Piyasanın rengi sabittir, sıraya göre değişmez: BIST #0B4A58, CRYPTO #E08A1E, FX #8FB6BE, NASDAQ #8A5A1F (tasarımda yoktu; kırmızı ve yeşil kâr/zarar demek olduğu için kahverengi, renk körlüğü denetiminden geçti). Sonradan eklenen piyasa gridir, adı yanında yazar.
- Bugün işlem yoksa grafiklerin yerinde "Bugün henüz işlem yok".

Ortak parçalar: Field çok satırlı olabilir (multiline), CheckField (açıklamalı onay kutusu), DeleteRecord (düzenleme sayfasının altındaki silme), RecordNotFound, TextButton (satırdaki küçük işlem).
Backend pasif piyasayı MARKET_MANAGE yetkisi olana da gönderir: yönetim sayfaları getAllMarkets, kullanıcı sayfaları sadece aktifleri veren getMarkets kullanır. Yönetici ana sayfada, piyasalarda ve lig formunda herkesin gördüğünü görür.
testid: nav-market-admin, nav-reports; admin-tab-<instruments|markets|event|announcements>; admin-instrument-search, admin-instrument-market, admin-instrument-sector, admin-instrument-count, instrument-create, admin-instrument-<SEMBOL>, instrument-form-*; market-create, admin-market-<KOD>, market-form-*; sector-create, sector-<id>, sector-edit-<id>, sector-delete-<id>, sector-form-*; simulator-status, simulator-toggle, event-type-<MARKET|SECTOR>, event-target, event-percent, event-summary, event-submit; announcement-create, admin-announcement-<id>, announcement-edit-<id>, announcement-delete-<id>, announcement-form-*; record-delete, record-not-found; report-users, report-leagues, report-trades, report-volume, report-top, report-volume-<KOD>, report-empty.
```

### P-11.12 – Takip, alarm ve bildirim
```text
Backend hazır (P-9.1, P-9.2, P-9.4), yeni endpoint yazılmaz. src/api/: watchlists, alerts, notifications.

Menü: Takip ettiklerim (WATCHLIST_MANAGE), Fiyat alarmları (ALERT_MANAGE), Bildirimler (herkes). Bildirimler'de okunmamış sayısı rozeti: 0 ise yok, 99'dan çoksa "99+". Dar ekranda menü kapalı durduğu için üst çubukta aynı rozetli bir zil de vardır. Sayı tek yerden okunur (src/lib/UnreadContext.jsx): 30 sn'de bir, sekmeye dönünce ve okundu işleminden sonra.

/takip (?list=<id>): liste sekmeleri. Bilinmeyen ya da verilmeyen liste yerine ilki açılır. Altında varlık sayısı, "Yeniden adlandır", "Listeyi sil" (onaylı). Tablo: sembol, ad, "Pasif" rozeti, canlı fiyat (5 sn), "Listeden çıkar". Satır varlığın sayfasını açar. Listeden çıkarma onay istemez, kısa mesajla söylenir.
- Yeni liste ve yeniden adlandırma pencerede, ad 1–50 karakter, 409 adın altında. Yeni liste seçili gelir.
- Hiç liste yoksa: "Henüz listen yok. Takip etmek istediğin varlıkları bir listede topla, fiyatlarını tek yerden gör.", "Liste oluştur", "Piyasalara git". Boş listede nasıl ekleneceği ve "Piyasalara git".

/alarmlar (?page=): yeniden eskiye sayfalı tablo (sembol, koşul, hedef fiyat, Aktif / Tetiklendi, kurulma ve tetiklenme zamanı), "Sil" (onaylı). Tetiklenen satır soluktur. Sayfa açıkken çalan alarm kendiliğinden "Tetiklendi" olur (5 sn). Düzenleme yok (FR-ALR-04): "Her alarm bir kez çalar. Yenisini varlığın sayfasından kurarsın." ve "Piyasalara git".

/bildirimler (?page=): güne göre gruplu liste; tür simgesi, başlık, metin, saat. Okunmamış kalın ve noktalı. Üstte okunmamış sayısı ve "Tümünü okundu yap" (okunmamış varken). Basılınca okundu olur ve türüne göre /alarmlar, /ligler veya /emirler açılır. O sayfaya yetkisi kalmamış kullanıcıda ve bilinmeyen türde sadece okundu olur. Liste her okunduğunda rozet de okunur, ikisi çelişmez. Boş: "Henüz bildirimin yok".

Varlık detayında, bilgilerin altında:
- "Takip listesine ekle" (WATCHLIST_MANAGE): pencerede listeler ve "Yeni liste". Varlığın zaten olduğu liste seçilemez, "Bu listede var" yazar. Hiç liste yoksa doğrudan ad sorulur. Yeni liste açılıp ekleme başarısız olursa tekrar basınca ikinci liste açılmaz.
- "Alarm kur" (ALERT_MANAGE; pasif varlıkta ve pasif piyasada yok): pencerede güncel fiyat, koşul (seçili gelen "Fiyat üstüne çıkınca"), hedef fiyat (0,0001 ve üstü, en fazla 10 tam ve 4 ondalık hane). "Fiyat bir sonraki değiştiğinde denetlenir. Alarm bir kez çalar ve bildirimlerine düşer." Piyasa kapalıysa fiyatın genelde açılışta değişeceği de yazar.
Yetki bu arada geri alındıysa düğme kalkar, pencere 403 mesajıyla açık kalır.

Ana sayfada, liglerin üstünde "Takip ettiklerim" (WATCHLIST_MANAGE): varlığı olan ilk listenin ilk 5 varlığı ve "Listeyi aç". Takip edilen varlık yoksa bir cümle.

Ortak parçalar: RadioGroup (RoleChoice'tan ayrıldı; rol, alarm koşulu ve liste seçimi), useAction (onaysız tek düğmelik işlem, hatası kısa mesaj). useForm: istek sürerken penceresi kapanan formun hatası da kısa mesaj olur.
Bu sayfalardan bir varlığa ya da bildirimin sayfasına gidip geri dönünce liste kaldığı yerden açılır. Sığmayan liste sekmeleri yana kayar, seçili olan görünür kalır.
testid: nav-watchlist, nav-alerts, nav-notifications, notification-badge, nav-bell, bell-badge; watchlist-create, watchlist-tab-<id>, watchlist-count, watchlist-rename, watchlist-delete, watchlist-row-<SEMBOL>, watchlist-link-<SEMBOL>, watchlist-remove-<SEMBOL>, watchlist-form-name, watchlist-form-error, watchlist-form-cancel, watchlist-form-submit; watchlist-add, watchlist-pick-<id>, watchlist-pick-new, watchlist-pick-name, watchlist-pick-error, watchlist-pick-cancel, watchlist-pick-submit; alert-create, alert-condition-<ABOVE|BELOW>, alert-price, alert-error, alert-cancel, alert-submit; alert-count, alert-row-<id>, alert-link-<id>, alert-status-<id>, alert-delete-<id>; notification-unread, notification-read-all, notification-row-<id>, notification-dot-<id>; home-watchlist, home-watch-<SEMBOL>, home-watchlist-link.
```

### P-11.13 – Bildirim silme (mobil B21)
```text
Backend: P-9.7. src/api/notifications.js: deleteNotification(id), deleteReadNotifications().

/bildirimler:
- Her satırda "Sil" (TextButton, kırmızı). Satırın kendisi bağlantı ya da düğmedir, "Sil" onun içine değil yanına konur: iç içe iki tıklanan öğe olmaz, "Sil"e basmak bildirimi okundu yapmaz ve sayfa açmaz. Ekran okuyucu adı bildirimin başlığını da söyler. Onay istemez, kısa mesaj: "Bildirim silindi". Hata kısa mesajla söylenir, liste yine de yenilenir (bildirim başka cihazda silinmiş olabilir).
- Üstte, "Tümünü okundu yap"ın yanında "Okunmuşları sil": sadece okunmuş bildirim varken (toplam, okunmamış sayısından büyükken) görünür. Onay penceresi: "Okunmuş bildirimler silinsin mi?", "Bütün sayfalardaki okunmuş bildirimlerin silinir, geri getirilemez. Okunmamış olanlar kalır.", düğmeler "Vazgeç" ve "Okunmuşları sil". Başarıda "Okunmuş bildirimler silindi".
- İkisinden sonra liste ve rozet birlikte yeniden okunur. Klavye odağı listeye geçer, basılan düğme kalktığı için boşta kalmaz.
- Açık sayfada kayıt kalmadıysa ama önceki sayfalarda varsa son dolu sayfa açılır, adres de değişir (geri tuşu boş sayfaya dönmez). Yenisi gelene kadar "Bu sayfada bildirim yok" yerine gri kutular görünür. Hiç bildirim kalmadıysa "Henüz bildirimin yok".
- Dar ekranda (320 px) metin ve "Sil" yan yana sığar, sayfa yana kaymaz.
Mevcut data-testid'ler ve satırın davranışı değişmez (MarketE2ETest kullanıyor). Yeni paket ve yeni ortak bileşen yok.
testid: notification-delete-<id>, notification-delete-read; onay penceresinde confirm-*.
```

## Kabul kriterleri

- **AC-11.1** `npm run dev` ile 5173 açılır, `/api` istekleri 8080'e ulaşır, tarayıcıda CORS hatası yoktur (NFR-SEC-06).
- **AC-11.2** (FR-AUTH-01, 05, 06) Kayıt olan giriş sayfasına gelir, şifresiyle girince ana sayfayı görür. Yanlış şifrede formda "E-posta veya şifre hatalı", sayfa değişmez.
- **AC-11.3** (FR-AUTH-08, 11, 12) Yenilenen sayfada oturum sürer. Geçersiz token'la giriş sayfası, pasif hesapta backend'in mesajı görünür.
- **AC-11.4** (NFR-WEB-01) `./mvnw package -DskipTests` sonrası `java -jar` ile tek başına 8080'de arayüz açılır; `/ligler/1` adresi yenilenince 404 vermez.
- **AC-11.5** (NFR-API-02, NFR-SEC-03) Olmayan `/api/v1` adresi token'la 404 `ApiError`, tokensız 401 döner; `index.html` dönmez.
- **AC-11.6** (FR-MKT-02, 03, 05) Arama ve süzgeçler sayfa yenilenince korunur. Fiyat sayfa yenilenmeden değişir.
- **AC-11.7** (FR-TRD-02, 05, FR-PRT-05) Alımdan sonra pozisyon portföyde görünür, kullanılabilir nakit düşer. Sayılar API'nin döndürdüğüyle aynıdır.
- **AC-11.8** (FR-TRD-10, 22) Kapalı piyasada emir "Bekliyor" görünür ve iptal edilebilir.
- **AC-11.9** (FR-TRD-18) `status` süzgeci sadece o durumu ve doğru `totalElements`'i döner, bilinmeyen değer 400, parametresiz istek eskisi gibi.
- **AC-11.10** (FR-TRD-17, INV-08) İzleyici emir formunu, Portföy ve Emirlerim menülerini görmez.
- **AC-11.11** (FR-LGE-01, 03, 11, 12) Lig kurulur, davet kodu görünür, ikinci kullanıcı koduyla katılır. Kendi satırı kehribardır.
- **AC-11.12** (FR-ROLE-04) Yatırımcıdan `ORDER_CREATE` alınınca açık sekmede ilk emir 403 mesajı gösterir ve form kaybolur.
- **AC-11.13** (FR-MKT-06…12, FR-SIM-08, 09, FR-ANN-02…04, FR-RPT-01) Yönetim işlemleri arayüzden yapılır, her sekme sadece kendi yetkisiyle görünür.
- **AC-11.14** (FR-WCH-05, FR-ALR-01, 03, FR-NTF-04) Varlık listeye eklenir, alarm tetiklenince bildirim rozeti artar.
- **AC-11.15** 1366 px ve 390 px genişlikte sayfa yana kaymaz; geniş tablolar kendi içinde kayar.
- **AC-11.16** Unit ve integration komutları yeşil, pipeline yeşil, canlıda aynı commit'in arayüzü açılır.
- **AC-11.17** (FR-NTF-07, FR-NTF-04) "Sil"e basılan bildirim listeden kalkar, okunmamışsa rozet 1 azalır. Basmak ilgili sayfayı açmaz ve bildirimi okundu yapmaz.
- **AC-11.18** (FR-NTF-08) "Okunmuşları sil" okunmuş bildirim yokken görünmez. Vazgeçilince istek gitmez, onaylanınca sadece okunmamışlar kalır.
- **AC-11.19** (FR-NTF-07, 08) 2. sayfanın son bildirimi silinince 1. sayfa açılır, boş sayfa görünmez.

## Kapsam dışı

- Koyu tema: tasarımda koyu renkler yok. Ayarlar sayfası: yenileme süresi 5 sn'de sabit, geliştirici modu mobile özel.
- Giriş ekranındaki tırmanma animasyonu; web'de aynı sıralama sabit durur.
- "Sunucu uyanıyor" ekranı: arayüzü de aynı sunucu verdiği için sunucu uyurken sayfa zaten açılmaz.
- React birim testleri (Vitest). Arayüz Selenium ile doğrulanır (`12-selenium-e2e.md`).
- Çoklu dil, WebSocket, çevrimdışı çalışma.

## Çıktılar

`frontend/**`, `pom.xml`, `config/SpaConfig`, `dto/DtoOrderQueryIU`, `repository/OrderRepository`, `service/IOrderService`, `service/impl/OrderServiceImpl`, `controller/impl/OrderControllerImpl`, `.github/workflows/pipeline.yml`, `.gitignore`, `AGENTS.md`. Testler: `SpaConfigTest` (unit), `SecurityConfigTest`, `OrderServiceImplTest`, `OrderControllerTest`.

**Mobil etkisi 🔗:** `GET /orders` isteğe bağlı `status` parametresi kazanır, mevcut cevap değişmez. Mobil 05 (UI/UX) renkleri aynı tasarımdan alır; iki yazı tipinde de ₺ olmadığı orada da geçerlidir.

## Doğrulama

> [!note] Yerelde Admin
> Yönetim sayfalarını denemek için yerel veritabanında bir hesap Admin yapılır (S17'deki sorgu, `docker exec -it borsalig-db psql -U borsalig borsalig`).

| Komut | Sonuç |
|---|---|
| `cd frontend && npm run dev` (5173) | 24 Ara (P-11.1): 5173'ten açılan sayfanın isteği 8080'deki backend'e ulaştı (401, kod 1005) |
| `./mvnw package -DskipTests`, sonra `java -jar target/borsalig.jar` | 25 Ara (P-11.4): jar açıldı. Kullanıcı kendi bilgisayarında denedi: `/kayit` ve F5, formdan yeni hesap, olmayan API adresinde JSON hata, Swagger |
| `./mvnw test "-DexcludedGroups=integration,e2e"` | 25 Ara (P-11.7): 338 test geçti. 26 Ara (faz sonu): 338 |
| `./mvnw test "-Dgroups=integration"` | 25 Ara (P-11.7): 421 test geçti. 26 Ara (faz sonu): 421 |
| Pipeline ve canlı (AC-11.16) | ✅ 26 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51946456772) yeşil: 338 unit, 421 integration, 32 E2E. Canlıdaki commit `1deab9f`. Canlıda `/giris`, `/kayit` ve `/ligler/1` açılıyor; giriş ve kayıt 390 ve 1366 px'te taşmıyor, konsolda hata yok; tokensız olmayan API adresi 401 döndü. Kullanıcı canlı arayüzü kendisi de denedi |
| P-11.13: unit, integration, E2E ve ajanın testleri | ✅ 341 unit, 427 integration, 32 E2E, 468 ajan testi, 0 hata (31 Ara) |
| AC-11.17…11.19: jar, geçici PostgreSQL ve `ci` profiliyle tarayıcıda | ✅ 31 Ara. Okunmamış bildirim silinince rozet 3'ten 2'ye indi, sayfa açılmadı, diğerleri okunmamış kaldı. "Vazgeç"te istek gitmedi, onayda tek `DELETE /notifications/read` gitti. 2. sayfanın son satırı silinince ve 3. sayfadayken okunmuşlar silinince son dolu sayfa açıldı, "Bu sayfada bildirim yok" yazısı hiç görünmedi. 320 ve 1366 px'te yana kayma yok. Silme için yeni E2E testi yazılmadı. Canlıda henüz denenmedi (push yapılmadı) |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 24 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Renkler ve metinler kullanıcının tasarım dosyasından çıkarıldı. Paket sürümleri, Vite çıktı klasörü ve yazı tiplerindeki ₺ eksikliği geçici klasörde denendi | Tasarım kaynağı ve kapsam (takip, alarm, bildirim) kullanıcının kararı | `7152db3` |
| 24 Ara | P-11.1 | Claude Opus 5.6 (Claude Code, VS Code) | `frontend/` iskeleti: Vite, React, react-router, tasarım renkleri ve yazı tipleri, logo, geçici deneme sayfası. 5173'ten açılan sayfa yönlendirmeyle 8080'deki backend'den 401 (kod 1005) aldı; kopya klasörde `npm ci` ve `npm run build` geçti, çıktı `target/classes/static`'e düştü. Kilit dosyasında Linux paketleri de var (CI Ubuntu) | Deneme sayfası cevabın gövdesini okumuyordu, tarayıcı isteği bitmemiş sayıyordu; gövde okunuyor | `21fd729` |
| 24 Ara | P-11.2 | Claude Opus 5.6 (Claude Code, VS Code) | API istemcisi ve 8 modül dosyası, oturum (`AuthContext`), sayfa kapıları (`RequireAuth`), `useApi`, sayı ve zaman biçimi, etiketler, ilk ortak bileşenler. Denendi: sahte cevaplarla 35 istemci ve biçim, 16 `useApi` kontrolü; backend'in geçici bir kopyasına karşı Chrome'da 19 oturum kontrolü (yanlış şifre, yenileme, çıkış ve geri tuşu, geçersiz token, pasif hesap, sunucu yokken "Tekrar dene", iki sekme, 403 sonrası rolün ekranda değişmesi, yetkisiz sayfa) | 401 kuralı genişletildi: token elle silinmişken gelen 401 de oturumu bitiriyor | `4cdbd18` |
| 24 Ara | P-11.3 | Claude Opus 5.6 (Claude Code, VS Code) | Kabuk ve sol menü, `Field`, `FormError`, `PageHeader`, `Can`, `useForm`, giriş, kayıt, karşılama, 404 ve çökme sayfası. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (ikisi de kurulmadan, geçici klasörden). Denendi: backend'in geçici bir kopyasına karşı Chrome'da sayfa ve oturum kontrolleri; 9 sayfa durumunda axe-core erişilebilirlik taraması (ihlal yok); 19 renk çiftinin kontrastı; 320–1920 px genişlik ve iki kat yazı boyu; Impeccable tarayıcısı (bulgu yok); kopya klasörde `npm run build` | Denetimde bulunup düzeltildi: yazı boyları `px`'ten `rem`'e, 900 px eşiği `em`'e çevrildi (yazı büyütülünce düzen sıkışıyordu); 44 px'ten kısa bağlantılar büyütüldü; boşluksuz uzun ad dar ekranı taşırıyordu; `disabled` buton klavye odağını düşürüyordu; eksik `data-testid`'ler eklendi | `17925af` |
| 25 Ara | P-11.4 | Claude Opus 5.6 (Claude Code, VS Code) | React jar'ın içinde: `frontend-maven-plugin` paketleme sırasında derliyor, `SpaConfig` sayfa adreslerini `index.html`'e yönlendiriyor, pipeline'ın Build komutu `npm ci` kullanıyor. Denendi: 337 unit ve 417 integration test; React bilerek bozulunca paketleme durdu ve jar çıkmadı; Build komutu temiz bir Linux container'ında çalıştı, `package-lock.json` uyuşmayınca hata verdi; jar Chrome'da ve kullanıcının bilgisayarında açıldı | Yerelde `npm ci` yerine `npm install`: `npm run dev` açıkken `npm ci` paket klasörünü yarım siliyordu. Kullanıcının paketlemesi `package-lock.json`'ı değiştirdi, `--no-save` eklendi | `ca31ae4`, `2a40573` |
| 25 Ara | P-11.2, P-11.3 | Claude Opus 5.6 (Claude Code, VS Code) | Kayıt akışı değişti: kayıttan sonra giriş sayfası açılıyor, e-posta dolu geliyor, "Hesabın açıldı. Şifrenle giriş yap." yazıyor. API değişmedi. Chrome'da 1366 ve 390 px'te 20 kontrol: yenileme, yanlış şifre, geri tuşu, kayıtlı e-posta, girişli kullanıcı | Kullanıcının kararı: kayıt oturum açmasın. Eski davranış FR-AUTH-01'e göre planlıydı, gereksinim de güncellendi | `7db7a1d` |
| 25 Ara | P-11.5 | Claude Opus 5.6 (Claude Code, VS Code) | `/piyasalar` ve `/varliklar/:id`, 10 ortak bileşen, `usePageFocus`. Grafik kodu ayrı dosyada, liste açılırken inmiyor. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da denendi, son tur arayüz jar'ın içindeyken yapıldı: 4 rolle her sayfadaki bütün düğme, bağlantı ve alanlar (160'tan fazla tıklama), 27 satırın her birinin kendi varlığını açması, süzgeç, geri tuşu, sayfalama, fiyatın kendiliğinden yenilenmesi, yenileme hatası, yeni sürüm çıkmışken eski sekme. 320–1920 px arası 12 genişlik, iki kat yazı boyu, dokunmatik grafik, 11 sayfa durumunda axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok) | Denetimde bulunup düzeltildi: geri tuşunda uzun liste kaldığı yere dönmüyordu; sayfa değişince klavye odağı boşta kalıyordu; fiyatı hiç değişmeyen ucuz varlıkta eksen eksiye iniyordu; 320 px'te son sekme ve milyonluk fiyat taşıyordu; "Varlık bulunamadı" sayfasında ana başlık yoktu | `7db7a1d` |
| 25 Ara | P-11.6 | Claude Opus 5.6 (Claude Code, VS Code) | Varlık detayında emir formu ve sonucu: `OrderPanel`, `OrderForm`, `QuantityField`, `usePortfolioChoice`; `Field` artık seçim kutusu da çiziyor. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da denendi, son tur arayüz jar'ın içindeyken yapıldı: 124 emir kontrolü (alım ve satım tutarları elle hesapla karşılaştırıldı; kapalı piyasada kuyruk, ret mesajları, geçersiz adet, çift tıklama, yavaş cevap, kopan bağlantı, lig portföyü ve biten lig, 4 rol, açık sayfada yetkinin alınması, pasif varlık ve piyasa, klavye), her sayfadaki bütün düğme, bağlantı ve alanlar (194 tıklama), 320–1920 px arası 15 genişlik, iki kat yazı boyu, dokunmatik, axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok) | Denetimde bulunup düzeltildi: on haneli adedin son rakamı kutuda kesiliyordu; telefonda form ilk ekranda görünmüyordu, "Emir ver" düğmesi eklendi; emir yoldayken başka portföy seçilince bakiye 5 sn boş kalıyordu (`useApi`). P-11.5'ten kalan iki kusur da düzeldi: telefonda piyasa seçiliyken geri dönülen liste bir satır kayıyordu, "İçeriğe geç" kullanılınca listeye süzgeçsiz dönülüyordu | `8418994` |
| 25 Ara | P-11.7 | Claude Opus 5.6 (Claude Code, VS Code) | `/portfoy` ve `/emirler` (emirler, işlemler, bekleyen emrin iptali), emir listesine isteğe bağlı `status` süzgeci. Yeni ortak parçalar: `DataTable`, `PagedList`, `ConfirmDialog`, `PortfolioSelect`, `Profit`, `useListParams`. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Denendi: 338 unit ve 421 integration test. Backend'in geçici bir kopyasına karşı Chrome'da, son tur arayüz jar'ın içindeyken: 177 portföy ve emir kontrolü (tutarlar elle hesapla karşılaştırıldı; süzgeç, sayfalama, iptal, lig portföyleri, yetkiler, okunamayan veri, klavye), sayfa açıkken gerçekleşen emir ve biten lig (22), her sayfadaki bütün düğme, bağlantı ve alanlar (yeni sayfalarda 246, öncekilerde 214 kontrol), P-11.6'nın emir kontrolleri yeniden. 320–1920 px arası 15 genişlik, büyütülmüş yazı (32 px'e kadar), axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok). Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: iptal isteği sürerken iki kez Esc'e basılınca Chrome pencereyi kapatıyor, hata da kayboluyordu, artık kısa mesajla söyleniyor; iptalden sonra klavye odağı bazen boşta kalıyordu; portföyler okunamayınca boş bir seçim kutusu görünüyordu; telefonda satırların sağ sütunu ve uzun adetler dağılıyordu | `5a34cda` |
| 25 Ara | P-11.8 | Claude Opus 5.6 (Claude Code, VS Code) | `/ligler`, `/ligler/yeni`, `/ligler/:id` ve `/ligler/:id/duzenle`. Yeni ortak parçalar: `Dialog`, `DetailHeader`, `Facts` (son ikisi varlık detayından ayrıldı). Backend değişmedi, Java testleri yeniden koşulmadı. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da, son tur arayüz jar'ın içindeyken denendi: 157 lig kontrolü (kodla katılma ve hataları, kurma, düzenleme, silme, ayrılma, üye çıkarma, sıralama tutarları elle hesapla, roller, okunamayan veri, sayfa açıkken başlayan ve biten lig), bütün düğme, bağlantı ve alanlar (287), klavye ve geri tuşu (29). 320–1920 px arası 15 genişlik, 32 px'e kadar yazı, axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok). Ortak parçalar değiştiği için P-11.5, 11.6 ve 11.7 sayfalarının kontrolleri de yinelendi. Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: telefonda iki rozetli ligin bakiyesine yer kalmıyordu; düzenlemede kilitli bakiye kutusu yazılabilir görünüyordu; büyütülmüş yazıda tarihler ile gün ve saat kutuları ekrandan taşıyordu | `0efb477` |
| 25 Ara | P-11.9 | Claude Opus 5.6 (Claude Code, VS Code) | `/`, `/duyurular`, `/profil` ve menüde "Profil". Yeni ortak parçalar: `Section`, `AnnouncementMeta`, `accountRules.js`. Backend değişmedi, Java testleri yeniden koşulmadı. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da, son tur arayüz jar'ın içindeyken denendi: 158 davranış kontrolü (değerler API ile aynı, her rol ve eksik yetkili roller, bölümlerin tek tek hatası, 5 sn'lik yenilenme, duyuruya kaydırma, ad ve şifre formları), bütün düğme, bağlantı ve alanlar (244), klavye ve geri tuşu (21). 320–1920 px arası 15 genişlik, 32 px'e kadar yazı, axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok). Menü, `useForm` ve ortak biçimler değiştiği için P-11.5…11.8 sayfalarının ve kaydın kontrolleri de yinelendi. Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: ligler sonradan gelince piyasalar aşağı itiliyordu, geri dönünce ekran kayıyordu; 900 px'te lig bloğu sıkışıyordu; üç haneli sıra alt alta bölünüyordu; büyütülmüş yazıda ad ile tutar yan yana sığmıyordu | `bc1773c` |
| 25 Ara | P-11.10 | Claude Opus 5.6 (Claude Code, VS Code) | `/yonetim/kullanicilar` (liste, ekleme, kullanıcının sayfası), `/yonetim/roller`, menüde ve dar ekranda ana sayfada "Yönetim". Yeni ortak parçalar: `RoleChoice`, `Form`, `useGoBack`, `menu.js`, `roles.js`. Backend değişmedi, Java testleri yeniden koşulmadı. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da, arayüz jar'ın içindeyken denendi: 191 davranış kontrolü (arama ve süzgeçler, ekleme ve hataları, rol, pasifleştirme ve silme, son aktif Admin, yetki kaydetme, kaydedilmemiş değişiklikte soru, yetkisiz roller), AC-11.12 iki tarayıcıyla, geri tuşu (16), klavye (28). Geliştirme sunucusunda bütün düğme, bağlantı ve alanlar (348), 320–1920 px arası 15 genişlik, 32 px yazı. axe-core'da tek not: ad okunana kadar detay sayfasında h1 yok (varlık ve lig detayı da böyle). Impeccable tarayıcısında bulgu yok. Menü, onay penceresi, lig ve kayıt formu değiştiği için P-11.3 ve P-11.5…11.9 kontrolleri de yinelendi. Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: rol penceresinde odak seçili rol yerine ilkinde başlıyordu; işlem sırasında yetki geri alınırsa pencere sessizce kapanıyordu; alçak ekranda alttaki çubuk listeyi kapatıyordu | `f137957` |
| 26 Ara | P-11.11 | Claude Opus 5.6 (Claude Code, VS Code) | `/yonetim/piyasa` (varlıklar, piyasalar ve sektörler, piyasa olayı, duyurular; ekleme ve düzenleme kendi sayfalarında), `/yonetim/raporlar`. Yeni ortak parçalar: `CheckField`, `DeleteRecord`, `RecordNotFound`, `TextButton`, `Field`'da çok satırlı kutu; `can` ve `RequireAuth` birden çok kod alıyor. Backend değişmedi, Java testleri yeniden koşulmadı. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da, arayüz jar'ın içindeyken denendi: 204 davranış kontrolü (dört sekmede ekleme, düzenleme, silme ve 400/404/409/422 hataları, simülatör, olayın sadece hedefi değiştirdiği, çift tıklama, rapor sayıları API ile aynı, işlemsiz gün, her sekme ve düğme kendi yetkisiyle), klavye ve geri dönüş (37), axe-core (ihlal yok). Geliştirme sunucusunda bütün düğme, bağlantı ve alanlar (428). 320–1920 px arası 15 genişlik, 32 px yazı. Impeccable'ın iki boşluk bulgusu düzeltildi, sonra bulgu yok. Menü, ana sayfa ve ortak parçalar değiştiği için P-11.3 ve P-11.5…11.10 kontrolleri de yinelendi. Bilinen sınır: 32 px yazıda telefonda 20 harfli sembolün adı raporda sayısının üstüne biner. Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: yönetici ana sayfada pasif piyasayı da "Kapalı" diye görüyordu; ana sayfada uzun piyasa kodu saatlere değiyordu; fiyat grafiğinin (P-11.5) eksen yazıları sitenin değil kütüphanenin grisindeydi; dar ekranda büyük hacim kutusundan taşıyordu; pastada gizli bir klavye durağı vardı | `cc78f22` |
| 26 Ara | P-11.12 | Claude Opus 5.6 (Claude Code, VS Code) | `/takip`, `/alarmlar`, `/bildirimler`; varlık detayında "Takip listesine ekle" ve "Alarm kur"; ana sayfada "Takip ettiklerim"; menüde ve dar ekranda üst çubukta okunmamış rozeti. Yeni ortak parçalar: `RadioGroup`, `useAction`, `UnreadContext`, `UnreadBadge`. Backend değişmedi, Java testleri yeniden koşulmadı. Tasarım Taste Skill yönergeleriyle yapıldı, Impeccable ile denetlendi (kurulmadan, geçici klasörden). Backend'in geçici bir kopyasına karşı Chrome'da, arayüz jar'ın içindeyken denendi: 244 davranış kontrolü (listeler, alarmlar, dört tür bildirim, açık sayfada çalan alarm ve artan rozet, 400/403/404/409 hataları, okunamayan veri, rol ve eksik yetkiler), klavye, geri dönüş ve istek sürerken kapanan pencere (61). Geliştirme sunucusunda bütün düğme, bağlantı ve alanlar (304), 320–1920 px arası 15 genişlik, 32 px yazı, axe-core (ihlal yok), Impeccable tarayıcısı (bulgu yok). Menü, sekmeler, `useForm` ve ana sayfa değiştiği için P-11.3 ve P-11.5…11.11 kontrolleri de yinelendi. Bilinen sınır: 1024 px'te 20 harfli sembol ile 10 basamaklı fiyat bir aradaysa alarm tablosu kendi içinde kayar. Gerçek telefonda ve Safari'de denenmedi | Denetimde bulunup düzeltildi: liste başka sekmede silinmişse silme penceresi hata mesajıyla birlikte kayboluyordu; uzun liste adlarının sekmeleri üst üste biniyordu; ana sayfada uzun ad dar sütunda harf harf bölünüyordu; geri dönünce alarm, bildirim ve ana sayfa birkaç satır kayıyordu; büyütülmüş yazıda rozet zili ve logoyu kapatıyordu | `758d850` |
| 31 Ara | P-11.13 (doküman) | Claude Opus 5.6 (Claude Code) | P-11.13 ve AC-11.17…11.19 yazıldı | İstek mobilden (B21), dosyayı kullanıcı onayladı | `aa29db5` |
| 31 Ara | P-11.13 | Claude Opus 5.6 (Claude Code) | `/bildirimler`: satırın yanında "Sil", üstte onaylı "Okunmuşları sil", boş kalan sayfadan son dolu sayfaya geçiş. Mevcut `data-testid`'ler aynı, `MarketE2ETest` değişmeden geçti. Başka cihazda silinmiş bildirimde "Bildirim bulunamadı" yazıyor ve liste yenileniyor; iki satır beklemeden art arda silinebiliyor | Denemede görülüp düzeltildi: geniş ekranda "Tümünü okundu yap" ortada boşta kalıyordu, iki düğme sağda yan yana alındı | `6676a78` |
