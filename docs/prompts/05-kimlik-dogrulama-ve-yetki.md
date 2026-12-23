---
tags: [borsalig, ydg, pdd, prompts, auth, yetki]
---

# 05 – Kimlik doğrulama ve yetki

**Amaç:** Kayıt, giriş, çıkış ve kullanıcının kendi hesabını yönetmesini JWT ile kurmak; yetkileri her istekte veritabanından okuyup `@PreAuthorize` ile denetlemek; 401 ve 403 dahil bütün hataları mobilin okuyacağı sabit formatta döndürmek.

**Bağlam:** Faz 0–3 bitti. `SecurityConfig` (P-2.2) şu an sadece `/actuator/health` ve `/actuator/info`'yu açıyor, kalan her adres gövdesiz 401 dönüyor. `User`, `Role`, `Permission`, `Portfolio` entity'leri ve repository'leri var (P-4.2, P-4.3). Roller, 22 yetki kodu ve eşlemeleri seed'de (P-4.4). `GlobalExceptionHandler`, `MessageType` ve `RootEntity` Faz 0'dan geliyor (P-1.x). JJWT 0.13.0 ve springdoc 3.3.0 `pom.xml`'de ekli ama kullanılmıyor. `application.yml`'de `jwt.secret: ${JWT_SECRET}` yazıyor ama henüz hiçbir sınıf okumuyor. `/api/v1` altında yayınlanmış endpoint yok, yani mobilin bozulacağı bir sözleşme henüz yok.

**Gereksinimler:** FR-AUTH-01 … FR-AUTH-15 · FR-PRT-01 (kayıtta kişisel portföy) · FR-ROLE-04, FR-USR-04 (sadece mekanizma) · NFR-SEC-01, 02, 03, 06, 07, 08 · NFR-API-01, 02, 05, 06, 08 · INV-08 (sadece mekanizma)

**Referans dokümanlar:** `AGENTS.md` · `borsalig-mobile: docs/prompts/06-authentication-authorization.md` (**kesin kaynak:** §10 backend tarafı, §12 beklenen testler; aşağıda "mobil 06 §n" diye geçer) · `docs/requirements.md` "Ortak kabul kuralları", AUTH, NFR-SEC, NFR-API · `BorsaLig.md` §15 "React seçilirse: tek zincir" · `docs/PLAN.md` K1, K6

> [!note] Mobil 06 ile ilişki (mobil B16, M17)
> Bu dosya kuralları yeniden tanımlamaz, mobil 06 §10'u uygular. **Tek fark faz sırasıdır (22 Ara kararı):** `/admin/users`, `/admin/roles` ve `/admin/permissions` Faz 8'de yazılır. Bu fazda onların dayandığı mekanizma kurulur ve sadece testte var olan bir controller ile doğrulanır.

## Bu dosyadaki kararlar

| Konu | Karar | Neden |
|---|---|---|
| DTO adları (K6) | Cevap `DtoX`, istek `DtoXIU`, Java `record` | `AGENTS.md`'deki örnekle aynı. Record değiştirilemez ve kısa |
| Token'ın içi | Sadece kullanıcı id'si (`sub`), veriliş ve bitiş zamanı | Yetki token'da olsaydı, değişiklik 24 saat boyunca etkisiz kalırdı (B3) |
| Yeni hata kodları | `1007` hesap pasif, `1008` e-posta veya şifre hatalı (ikisi de HTTP 401) | Testler ve AI ajanı hatayı Türkçe mesajla değil kodla ayırt eder (NFR-API-02) |
| 401'i kim yazar | Filtre değil, zincirin sonundaki `AuthenticationEntryPoint` | Süresi dolmuş token'la `/auth/login`'e gelen istek yine giriş yapabilir |
| Şifre üst sınırı | UTF-8 olarak 72 bayt, aşarsa 400 (FR-AUTH-04) | BCrypt daha uzun şifrede hata fırlatır. Sınır olmazsa kayıt 500 döner |
| Kullanıcı oluşturma | Tek metot: `IUserService.createUser` | Kayıt, `ci` test kullanıcıları ve Faz 8'deki "Admin kullanıcı ekler" aynı sonucu verir |

## Promptlar

Her prompt'un başına `README.md`'deki "Genel sistem bağlamı" eklenir. Her prompt'a mobil 06 §10 ve `requirements.md` AUTH bölümü referans olarak verilir.

### P-5.1 – Hata formatı: 401, 403 ve validasyon listesi
```text
Hata cevaplarını Faz 4'e hazırla. ApiError'ın dış yapısı (status, exception{hostName, path, createTime, code, message}) DEĞİŞMEZ.
- exception/MessageType'a iki değer ekle: ACCOUNT_DISABLED("1007", "Hesabınız pasif", 401), INVALID_CREDENTIALS("1008", "E-posta veya şifre hatalı", 401). Mevcut kodlar değişmez.
- handler/ApiFieldError: record ApiFieldError(String field, String message).
- handler/GlobalExceptionHandler:
  - @Valid hatasında exception.message artık {alan: mesaj} nesnesi değil [{field, message}] listesidir (NFR-API-05, mobil B10). Hatalı her alan için tek satır; aynı alanda iki hata varsa mesajlar ", " ile birleşir.
  - DisabledException için ACCOUNT_DISABLED döndüren ayrı bir @ExceptionHandler ekle. Diğer AuthenticationException'lar bugünkü gibi 1005 kalır.
- handler/SecurityErrorHandler: @Component, AuthenticationEntryPoint ve AccessDeniedHandler arayüzlerini uygular. Güvenlik zincirindeki hatalar controller'a ulaşmadığı için @ControllerAdvice onları kendiliğinden görmez. Bu sınıf hatayı "handlerExceptionResolver" bean'ine (HandlerExceptionResolver, @Qualifier ile) verir, cevabı yine GlobalExceptionHandler üretir. JSON'u burada elle yazma: format tek yerde kalır.
  - commence(): istekte filtrenin bıraktığı bir AuthenticationException varsa (P-5.3) onu, yoksa gelen hatayı kullanır. Attribute adı bu sınıfta sabittir (AUTH_ERROR_ATTRIBUTE).
  - Resolver hatayı işleyemezse (null döner) response.sendError ile 401 / 403 verilir. Güvenlik hatası hiçbir durumda 200 dönmez.
- exception/ErrorMessage: cevaptaki mesaj, açıklama verilmişse sadece açıklamadır ("Bu e-posta kayıtlı"), verilmemişse MessageType'ın genel mesajı. İkisi " : " ile birleştirilmez: mobil mesajı olduğu gibi gösterir (mobil 06 §2). Açıklama bu yüzden her zaman tam cümle yazılır ("Kullanıcı bulunamadı").
- handler/Exception.createTime: Date değil LocalDateTime, saniyeye yuvarlı. GlobalExceptionHandler zamanı Clock'tan alır: "2026-12-21T10:00:00", İstanbul saati (NFR-API-08). Alan adları değişmez.
- Hata cevabının Content-Type'ı her zaman application/json yazılır (build metodunda), istemcinin Accept başlığına bakılmaz. Yazılmazsa tarayıcıdan veya Accept: text/plain ile gelen tokensız istekte Spring ApiError'ı yazamaz ve 401 yerine 500 döner (NFR-API-02).
- Spring'in kendi hatalarında (ErrorResponse) HTTP kodu ve MessageType kodu korunur ama Spring'in İngilizce metni cevaba girmez (NFR-API-08): 400 "Geçersiz istek", 404 "Adres bulunamadı", 405 "Bu adres için HTTP metodu desteklenmiyor", 406 "İstenen cevap biçimi desteklenmiyor", 415 "İstek gövdesi JSON olmalı (Content-Type: application/json)", diğerleri GENERAL_EXCEPTION'ın mesajı.
- Yanlış tipte gelen adres veya sorgu parametresi (MethodArgumentTypeMismatchException; ör. id yerine "abc") 400 döner, mesaj [{field: parametre adı, message: "Geçersiz değer"}]. Bu hata ErrorResponse değildir, ayrı ele alınmazsa 500 olur.
Yalnızca bu altı dosya değişir veya oluşur.
```

### P-5.2 – JwtService
```text
jwt/JwtService yaz (@Service, somut sınıf, arayüz yok). JJWT 0.13 API'si: Jwts.builder(), Jwts.parser().verifyWith(key).
- Constructor: @Value("${jwt.secret}") String secret, Clock clock. Anahtar Keys.hmacShaKeyFor(secret UTF-8 baytları). Secret 32 bayttan kısaysa JJWT WeakKeyException fırlatır ve uygulama açılmaz; bu istenen davranıştır, yakalama.
- Geçerlilik süresi 24 saat, sabit (Duration.ofHours(24)).
- IssuedToken issue(User user): sub = kullanıcı id'si, iat, exp. Zaman clock.instant()'tan, saniyeye yuvarlanmış (truncatedTo(SECONDS)); JWT saniye hassasiyetindedir, cevaptaki expiresAt ile token'daki exp aynı an olmalı. IssuedToken iç record'dur: String token, LocalDateTime expiresAt (clock'un saat diliminde, Europe/Istanbul).
- Optional<Long> parseUserId(String token): imza ve süre doğruysa id, değilse boş. JwtException ve IllegalArgumentException yakalanır; nedeni dışarı verilmez, token loglanmaz.
- Parser'a da aynı saat verilir: .clock(() -> Date.from(clock.instant())). Yoksa JJWT gerçek saati kullanır ve testte sabitlenen zaman işe yaramaz. Saat kayması toleransı 0 (varsayılan).
- Rol ve yetki token'a YAZILMAZ (B3).
```

### P-5.3 – User, repository ve JwtAuthenticationFilter
```text
1) model/User, UserDetails arayüzünü uygular (kolonlar ve şema değişmez):
   - getAuthorities(): "ROLE_" + rol adı ve rolün bütün yetki kodları (SimpleGrantedAuthority).
   - getPassword() = passwordHash, getUsername() = email, isEnabled() = active.
   - static String normalizeEmail(String email): email.toLowerCase(Locale.ROOT). Locale.ROOT şart: Türkçe Windows'ta varsayılan locale "I" harfini "ı" yapar, veritabanındaki lower(email) CHECK'i kırılır ve kullanıcı giriş yapamaz.
2) repository/UserRepository'ye iki metot, ikisi de @EntityGraph(attributePaths = {"role", "role.permissions"}):
   Optional<User> findWithRoleById(Long id); Optional<User> findWithRoleByEmail(String email);
   Neden: rol ve yetkiler LAZY, open-in-view=false ve filtre transaction dışında çalışır. Normal findById ile getAuthorities() LazyInitializationException verir.
3) jwt/JwtAuthenticationFilter (OncePerRequestFilter):
   - Authorization başlığı yoksa veya "Bearer " ile başlamıyorsa isteği olduğu gibi geçir.
   - Token geçersizse isteğe BadCredentialsException'ı attribute olarak bırak ve devam et.
   - Kullanıcı veritabanında yoksa (silinmiş) aynı şekilde BadCredentialsException. Pasifse DisabledException (FR-AUTH-11: mesaj hesabın pasif olduğunu söyler).
   - Her şey doğruysa User principal, yetkileri getAuthorities() olan bir Authentication'ı yeni bir SecurityContext'e koy.
   - Filtre cevap YAZMAZ ve isteği kesmez. Korunan adres 401'i zincirin sonunda SecurityErrorHandler'dan alır, açık adres (login) çalışmaya devam eder.
   - @Component YAZMA, SecurityConfig oluşturur: bean olursa Spring Boot onu ikinci kez servlet filtresi olarak da kaydeder.
```

### P-5.4 – SecurityConfig: tek zincir
```text
config/SecurityConfig'i yeniden yaz: @Configuration @EnableMethodSecurity, tek SecurityFilterChain (K1).
Adres kuralları, bu sırayla:
  /actuator/health, /actuator/info            → permitAll (pipeline okuyor)
  /actuator/**                                → authenticated
  POST /api/v1/auth/register, POST /api/v1/auth/login → permitAll (metotla birlikte)
  /api/**                                     → authenticated
  anyRequest                                  → permitAll (React'in statik dosyaları ve Swagger)
- /api/v1/auth/** toptan açılmaz: logout tokenlıdır (FR-AUTH-15, NFR-SEC-03).
- Adreste hasRole / hasAuthority kuralı YOK (NFR-SEC-08, B18). Yetkiyi her endpoint @PreAuthorize("hasAuthority('KOD')") ile kendisi ister.
- csrf kapalı: kimlik çerezle değil Authorization başlığıyla gelir, tarayıcı onu başka siteden kendiliğinden göndermez.
- Oturum STATELESS. formLogin ve httpBasic açılmaz, Spring'in varsayılan /logout filtresi kapatılır.
- cors() ÇAĞRILMAZ (NFR-SEC-06).
- exceptionHandling: authenticationEntryPoint ve accessDeniedHandler = SecurityErrorHandler (P-5.1).
- JwtAuthenticationFilter UsernamePasswordAuthenticationFilter'dan önce; new ile burada oluşturulur.
starter/BorsaligWebApplication: UserDetailsServiceAutoConfiguration'ı exclude et (org.springframework.boot.security.autoconfigure). Yoksa Boot açılışta "user" adlı, şifresi loga yazılan bir kullanıcı üretir.
AuthenticationManager / DaoAuthenticationProvider tanımlama: giriş kuralı P-5.6'da serviste. DaoAuthenticationProvider pasif hesabı şifreden önce denetler ve yanlış şifreyle bile hesabın var olduğunu belli eder.
```

### P-5.5 – DTO'lar ve şifre kuralı
```text
dto paketine Java record'ları yaz. Validasyon mesajları Türkçe.
İstek:
- DtoRegisterIU(email, password, displayName): email @NotBlank @Email @Size(max = 254); password @ValidPassword; displayName @NotBlank @Size(max = 50) ve kontrol karakteri içeremez (aşağıda). role alanı YOK; istekte gelirse Jackson yok sayar (FR-AUTH-02).
- DtoLoginIU(email, password): ikisi de @NotBlank, email kontrol karakteri içeremez. Uzunluk ve biçim kuralı yazma: yanlış şifre 400 değil 401 almalı.
- DtoProfileIU(displayName): kayıttaki kural.
- DtoPasswordIU(oldPassword, newPassword): oldPassword @NotBlank, newPassword @ValidPassword.
- Kontrol karakteri kuralı: @Pattern(regexp = "\\P{Cntrl}*"), mesaj "Görünen ad geçersiz karakter içeriyor" / "E-posta geçersiz karakter içeriyor". Neden: PostgreSQL metin alanına NUL (0 kodlu) karakter yazamaz ve onunla arama yapamaz; kural olmazsa giriş ve ad değiştirme 500, kayıt yanlışlıkla "Bu e-posta kayıtlı" (409) döner. Türkçe harf ve emoji serbesttir. Kayıtta e-postayı @Email zaten reddeder, şifre ise veritabanına hash olarak yazıldığı için kural istemez.
Cevap:
- DtoUser(id, email, displayName, role, permissions): role RoleName, permissions alfabetik sıralı kod listesi. static DtoUser from(User user).
- DtoAuth(token, expiresAt, user): FR-AUTH-05'teki cevap. expiresAt LocalDateTime.
dto/validation/ValidPassword anotasyonu ve PasswordValidator:
- Boş veya 8 karakterden kısa → "Şifre en az 8 karakter olmalı".
- UTF-8 olarak 72 bayttan uzun → "Şifre çok uzun (en fazla 72 bayt)". Karakter değil bayt sayılır: Türkçe harfler 2 bayttır. Neden: BCryptPasswordEncoder.encode 72 baytı aşan şifrede IllegalArgumentException fırlatır, bu da 500 olur.
Hiçbir cevap DTO'sunda şifre veya hash alanı olmaz (NFR-SEC-01).
```

### P-5.6 – Servisler
```text
IUserService + impl/UserServiceImpl:
- User createUser(String email, String rawPassword, String displayName, RoleName role), @Transactional:
  e-postayı User.normalizeEmail ile küçült; kayıtlıysa CONFLICT (409, "Bu e-posta kayıtlı"). Şifre PasswordEncoder ile hash'lenir, displayName strip edilir, createdAt LocalDateTime.now(clock), active true.
  Aynı transaction'da league'i boş, cashBalance = startingBalance = 100000.00 olan kişisel portföyü açar (FR-PRT-01, S12).
  Aynı e-postayla aynı anda iki kayıt gelirse existsByEmail ikisini de geçirir, ikincisini unique kısıtı yakalar: saveAndFlush'taki DataIntegrityViolationException da CONFLICT'e çevrilir (500 olmasın).
- DtoUser getMe(Long userId): veritabanındaki güncel hâl (FR-AUTH-12).
- DtoUser updateProfile(Long userId, DtoProfileIU request): sadece displayName (FR-AUTH-13).
- void changePassword(Long userId, DtoPasswordIU request): eski şifre yanlışsa BUSINESS_RULE (422, "Eski şifre yanlış"), 401 değil: 401 mobilde oturumu kapatır (FR-AUTH-14).
IAuthService + impl/AuthServiceImpl:
- DtoAuth register(DtoRegisterIU request), @Transactional: createUser(..., RoleName.INVESTOR), sonra token. Rol her zaman INVESTOR.
- DtoAuth login(DtoLoginIU request), @Transactional(readOnly = true), sırası önemli:
  1. findWithRoleByEmail(normalizeEmail(email)). Yoksa INVALID_CREDENTIALS.
  2. Şifre yanlışsa INVALID_CREDENTIALS (1. adımla aynı hata, FR-AUTH-06).
  3. Şifre doğru ama hesap pasifse ACCOUNT_DISABLED (FR-AUTH-07). Pasif olduğu sadece şifreyi bilene söylenir.
config/CiTestUserInitializer (P-4.5): kullanıcı ve portföy oluşturan satırlar yerine userService.createUser çağırır; idempotent kontrol, kullanıcı listesi ve şifrenin kaynağı aynı kalır. CiTestUserInitializerTest DEĞİŞMEDEN yeşil kalmalı. 04-veri-modeli.md'de P-4.5'in altına "P-5.6 ile createUser'a bağlandı" notu ekle.
Bağımlılıklar arayüz tipinden, constructor ile. Şifre ve token hiçbir log satırında geçmez.
```

### P-5.7 – Controller'lar
```text
IAuthController + impl/AuthControllerImpl (/api/v1/auth):
- POST /register (@Valid DtoRegisterIU) → RootEntity<DtoAuth>
- POST /login (@Valid DtoLoginIU) → RootEntity<DtoAuth>
- POST /logout → RootEntity<Void>, data null. Sunucuda oturum olmadığı için iş yapmaz; token'ı istemci siler (S7). Tokensız 401'i zincir verir.
IUserController + impl/UserControllerImpl (/api/v1/users/me):
- GET → RootEntity<DtoUser>
- PUT (@Valid DtoProfileIU) → RootEntity<DtoUser>
- PUT /password (@Valid DtoPasswordIU) → RootEntity<Void>
- Kullanıcı @AuthenticationPrincipal User ile alınır, servise sadece id'si verilir (principal'daki nesne transaction dışında yüklendi, değiştirilip kaydedilmez).
RestBaseController extend edilir, bütün cevaplar 200 ve RootEntity. Yetki kodu gerekmez (giriş yapmış herkes), @PreAuthorize yazılmaz. Entity hiçbir cevaba girmez.
```

### P-5.8 – Swagger
```text
config/OpenApiConfig yaz (springdoc 3.3.0, io.swagger.v3.oas.annotations):
- @OpenAPIDefinition: başlık "BorsaLig API", sürüm v1, servers = @Server(url = "/"). Göreli adres şart: Render HTTPS'i kendisi sonlandırdığı için springdoc sunucuyu http:// sanar, tarayıcı da HTTPS sayfadan giden HTTP isteğini engeller.
- @SecurityScheme(name = "bearerAuth", type = HTTP, scheme = "bearer", bearerFormat = "JWT") ve genel @SecurityRequirement: "Authorize" butonuna token yapıştırılınca bütün isteklere eklenir.
- register ve login'de genel gereksinimi boş @SecurityRequirements ile kaldır.
- @AuthenticationPrincipal parametresi API belgesinde görünmemeli; görünürse @Parameter(hidden = true).
- application.yml: springdoc.swagger-ui.path: /swagger-ui. Varsayılan adres /swagger-ui.html'dir, NFR-API-06 ise /swagger-ui der.
Swagger canlıda da açıktır (NFR-API-06).
```

### P-5.9 – Unit testler
```text
Spring context yok, Docker gerekmez, Mockito ile. Zaman Clock.fixed. Test adında FR/NFR numarası. Beklenen değerler gereksinimden gelir.
unit/jwt/JwtServiceTest (saat 2026-12-21T10:00, Europe/Istanbul):
- FR-AUTH-05 giriş 21 Ara 10:00 ise expiresAt 22 Ara 10:00; parseUserId aynı id'yi verir
- FR-AUTH-10 expiresAt'tan 1 saniye sonra geçersiz, 1 saniye önce geçerli
- FR-AUTH-09 imzanın ve gövdenin ORTASINDAN bir karakter değişince geçersiz. Son karakteri değiştirme: base64'te son karakterin artık bitleri imzayı bozmayabilir, test bazen kırılır
- FR-AUTH-09 başka secret'la imzalanan token, imzasız token (alg: none), boş metin ve "abc" geçersiz
- NFR-SEC-02 31 karakterlik secret ile servis oluşmaz
- FR-ROLE-04 token'ın gövdesinde rol ve yetki kodu geçmez (base64 çözülüp bakılır)
unit/model/UserTest:
- FR-ROLE-04 getAuthorities ROLE_INVESTOR ve ORDER_CREATE'i birlikte içerir
- FR-AUTH-03 normalizeEmail, varsayılan locale tr-TR iken "ALI@X.COM"u "ali@x.com" yapar (locale @AfterEach'te geri alınır)
unit/jwt/JwtAuthenticationFilterTest (JwtService ve UserRepository mock): her durumda zincir devam eder. FR-AUTH-08 başlık yoksa kimlik oluşmaz, veritabanına gidilmez; FR-AUTH-09 geçersiz token BadCredentialsException bırakır; FR-AUTH-11 silinen kullanıcı BadCredentialsException, pasif kullanıcı DisabledException bırakır; FR-ROLE-04 geçerli token'da principal User'dır ve yetkiler o anki rolden gelir, rol değişince aynı token'la yeni yetkiler görülür.
unit/service/AuthServiceImplTest: FR-AUTH-06 kayıtsız e-posta ve yanlış şifre aynı MessageType; FR-AUTH-07 pasif + doğru şifre 1007, pasif + yanlış şifre 1008; FR-AUTH-02 kayıt createUser'ı INVESTOR ile çağırır; FR-AUTH-05 doğru giriş 21 Ara 10:00'da 22 Ara 10:00'da biten, kullanıcının id'sini taşıyan token verir; FR-AUTH-03 girişte e-posta küçük harfe çevrilerek aranır.
unit/service/UserServiceImplTest: FR-AUTH-03 kayıtlı e-posta CONFLICT; FR-AUTH-03 saveAndFlush unique ihlali verirse CONFLICT; FR-PRT-01 portföy 100000.00 ve league boş; FR-AUTH-14 eski şifre yanlışsa BUSINESS_RULE ve hash değişmez, doğruysa yeni şifre geçerli olur eskisi olmaz; NFR-SEC-01 hash düz şifreye eşit değil ve "$2" ile başlar; FR-AUTH-13 sadece ad değişir, baştaki ve sondaki boşluk atılır; silinmiş kullanıcı NO_RECORD_EXIST. PasswordEncoder ve JwtService gerçek, sadece repository'ler mock.
unit/dto/PasswordValidatorTest: FR-AUTH-04 7 karakter geçersiz, 8 geçerli, 72 ASCII karakter geçerli, 73 geçersiz; 36 tane "ş" (72 bayt) geçerli, 37 tane "ş" (74 bayt) geçersiz (mobil 06 §12 ile aynı sınır); boş (null) geçersiz. Gerçek Validator ile, DtoRegisterIU üzerinden denenir: anotasyonun DTO'ya bağlı olduğu da görülür. DtoPasswordIU.oldPassword ve DtoLoginIU.password'da uzunluk kuralı olmadığı da burada denenir.
unit/dto/ControlCharacterTest (gerçek Validator): FR-AUTH-04 / FR-AUTH-13 adında NUL veya satır sonu olan kayıt ve ad değiştirme geçersiz, Türkçe harfli ve emojili ad geçerli; FR-AUTH-06 e-postasında NUL olan giriş geçersiz.
unit/handler/GlobalExceptionHandlerTest güncellenir: @Valid hatası artık liste ($.exception.message[0].field); DisabledException 401 ve 1007; açıklama verilen hatada mesaj sadece açıklamadır, verilmeyende MessageType'ın mesajı; NFR-API-08 createTime 21 Ara 10:00 (Clock) için "2026-12-21T10:00:00"; NFR-API-08 405, 406 ve 415'te ve eksik parametrede (400) mesaj Türkçe; NFR-API-02 406 gövdesi de ApiError; NFR-API-05 yanlış tipte id 400 ve tek satırlık liste. Diğer testler aynı kalır.
unit/handler/SecurityErrorHandlerTest (gerçek ExceptionHandlerExceptionResolver + GlobalExceptionHandler): NFR-API-02 401 ve 403 ApiError gövdesiyle döner; FR-AUTH-11 istekte DisabledException varsa 1007; NFR-API-02 istemci JSON kabul etmese de (Accept: text/plain) 401 / 403 ApiError gövdesiyle döner; resolver cevap üretemezse (null) kod yine 401 / 403, 200 olmaz.
```

### P-5.10 – Integration testler
```text
Testler API üzerinden (MockMvc), gerçek PostgreSQL ile.
Hazırlık:
- application-test.yml: jwt.secret: ${random.uuid}${random.uuid}. Her context'te rastgele üretilir; repoya secret yazılmaz, CI'a değişken eklemek gerekmez.
- support/MutableClock (java.time.Clock alt sınıfı): test zamanı ilerletir. (P-6.6 ile config paketine taşındı.)
- support/PermissionProbeController: @RestController @TestComponent, /api/v1/probe altında: GET /order (@PreAuthorize hasAuthority('ORDER_CREATE')), GET /report (hasAuthority('REPORT_READ')), GET /boom (IllegalStateException("gizli-ic-detay")). Sadece src/test'te durur. @TestComponent şart: uygulama bütün com.muhammedsabri'yi tarar, yoksa bu controller diğer testlere de girer.
- support/AuthIntegrationTest (soyut üst sınıf): anotasyonlar, @Primary MutableClock, probe controller, token alan yardımcı metotlar. Üç test sınıfı bunu extend eder ve aynı context'i (tek PostgreSQL container'ı) paylaşır. Saat her testten önce 2026-12-21T10:00'a alınır.
- Bu testlerde @Transactional YOK: açık transaction, filtredeki LazyInitializationException'ı gizler ve test yanlışlıkla geçer. Her test kendi e-postasını üretir. Rol-yetki eşlemesini değiştiren test onu @AfterEach'te geri alır. Rol, yetki ve aktiflik JdbcTemplate ile değiştirilir (yönetim endpoint'leri Faz 8'de).

integration/repository/UserRepositoryTest (@Transactional YOK, OptimisticLockTest ile aynı context): FR-ROLE-04 findWithRoleById ve findWithRoleByEmail ile okunan kullanıcının yetkileri transaction dışında da okunur (ROLE_INVESTOR + 8 kod); düz findById ile aynı çağrı LazyInitializationException verir.
integration/service/UserServiceTest (@Transactional YOK, UserRepositoryTest ile aynı context): FR-AUTH-03 e-posta kontrolü ile kayıt arasında aynı e-posta başka bir transaction'da kaydedilirse gerçek PostgreSQL'de de CONFLICT döner, tek kullanıcı ve tek portföy kalır. Araya giriş, createUser'ın çağırdığı PasswordEncoder'ın içinde yapılır: iş parçacığı ve bekleme gerekmez, test hep aynı sonucu verir.
integration/controller/AuthControllerTest:
- FR-AUTH-01 / FR-PRT-01 kayıt 200, token'la /users/me çalışır, tek kişisel portföy 100000.00
- FR-AUTH-02 istekte role=ADMIN olsa da rol INVESTOR
- FR-AUTH-03 Ali@x.com kayıtlıyken ali@x.com 409 (1003)
- FR-AUTH-04 / NFR-API-05 geçersiz e-posta ve kısa şifre 400, exception.message tam 2 satır (email, password); 51 karakterlik ad 400; 73 karakterlik şifre 400 (500 değil)
- FR-AUTH-04 adında NUL karakteri olan kayıt 400 (409 değil) ve kullanıcı oluşmaz; FR-AUTH-06 e-postasında NUL olan giriş 400 (500 değil)
- FR-AUTH-05 / NFR-API-08 cevap alanları, expiresAt "2026-12-22T10:00:00", permissions yatırımcının 8 kodu
- FR-AUTH-06 yanlış şifre ile kayıtsız e-postanın 401 cevabında code ve message aynı
- FR-AUTH-07 pasif hesap 401 (1007)
- FR-AUTH-09 oynanmış token 401; FR-AUTH-10 saat 22 Ara 10:00:01'e alınınca 401 (1005)
- FR-AUTH-15 token'la logout 200, tokensız 401; süresi dolmuş token başlığıyla login yine 200
- NFR-SEC-01 password_hash "$2" ile başlar; kayıt ve giriş cevabında şifre veya hash geçmez
integration/controller/UserControllerTest:
- FR-AUTH-08 tokensız GET /users/me 401, ApiError (1005)
- FR-AUTH-11 pasifleştirilince aynı token 401 (1007); silinince 401 (1005)
- FR-AUTH-12 permissions veritabanındaki güncel liste
- FR-AUTH-13 ad değişir; istekteki email ve role yok sayılır; boş ad ve NUL karakterli ad 400
- FR-AUTH-14 doğru eski şifreyle 200, yeni şifreyle giriş 200, eskisiyle 401; yanlış eski şifre 422; kısa yeni şifre 400
integration/security/AuthorizationTest (probe controller ile):
- INV-08 /probe/order: Yatırımcı 200; İzleyici, Admin, Piyasa Yöneticisi 403 (1006, ApiError)
- FR-ROLE-04 ORDER_CREATE rolden çıkarılınca aynı token 403 ve /users/me'deki permissions'ta kod yok, geri eklenince 200, yeniden giriş yok
- FR-USR-04 kullanıcının rolü İzleyici yapılınca aynı token 403
- NFR-SEC-08 Yatırımcı rolüne REPORT_READ verilince /probe/report 200, geri alınınca 403
- NFR-SEC-07 /probe/boom 500 (9999); gövdede "gizli-ic-detay" ve "Exception" sınıf adı yok
integration/config/SecurityConfigTest genişler (mevcut dört test kalır, adlarına NFR-SEC-03 eklenir):
- NFR-API-02 tokensız /api/v1/orders 401 ve gövde ApiError
- NFR-API-02 tokensız istek Accept: text/html ve text/plain ile de 401 ve ApiError (500 değil)
- NFR-API-08 olmayan adresin 404 mesajı Türkçe
- NFR-SEC-03 /api dışındaki olmayan adres tokensız 401 değil 404
- NFR-SEC-03 sadece iki POST açık: POST register ve login tokensız 401 dönmez; GET /api/v1/auth/login ve POST /api/v1/auth/logout tokensız 401
- FR-AUTH-08 filtre zincire bağlı: /api altındaki olmayan adres geçerli token'la 404, geçersiz token'la 401
- NFR-SEC-03 Spring'in varsayılan sayfaları yok: GET /login ve POST /logout 404 (yönlendirme yok)
- NFR-SEC-06 başka origin'den OPTIONS isteğinde Access-Control-Allow-Origin yok
- NFR-API-06 /v3/api-docs 200, beş adresi (/auth/register, /auth/login, /auth/logout, /users/me, /users/me/password) ve bearerAuth'u içerir; sunucu adresi "/"; register ve login token istemez (security boş), GET /users/me'de parametre yoktur; belgede passwordHash geçmez; /swagger-ui /swagger-ui/index.html'e yönlenir, o da 200
Her yeni test sınıfının ilk satırı: // P-5.9 veya P-5.10 – <kısa açıklama>
```

## Kabul kriterleri

- **AC-5.1** (FR-AUTH-01, FR-PRT-01) Kayıt 200 döner, cevap giriş cevabıyla aynı yapıdadır. Kullanıcı aktif ve `INVESTOR`, 100.000,00 nakitli tek kişisel portföyü vardır.
- **AC-5.2** (FR-AUTH-02) İstekte `"role": "ADMIN"` gönderilse de oluşan kullanıcının rolü `INVESTOR`.
- **AC-5.3** (FR-AUTH-03) `Ali@x.com` kayıtlıyken `ali@x.com` 409 (`1003`). Aynı anda gelen ikinci kayıt da 500 değil 409.
- **AC-5.4** (FR-AUTH-04, NFR-API-05) E-postası ve şifresi geçersiz kayıt 400 (`1002`), `exception.message` 2 satırlık `[{field, message}]`. 72 baytı aşan şifre 400.
- **AC-5.5** (FR-AUTH-05, NFR-API-08) 21 Ara 10:00'daki girişte `expiresAt` = `2026-12-22T10:00:00`, `permissions` yatırımcının 8 kodu.
- **AC-5.6** (FR-AUTH-06) Yanlış şifre ve kayıtsız e-posta 401, `code` (`1008`) ve `message` aynı.
- **AC-5.7** (FR-AUTH-07) Pasif hesap doğru şifreyle 401 (`1007`), yanlış şifreyle 401 (`1008`).
- **AC-5.8** (FR-AUTH-08, NFR-SEC-03, NFR-API-02) `register` ve `login` dışındaki her `/api/**` adresi tokensız 401 (`1005`) ve `ApiError` gövdesi döner. `/api` dışındaki adresler 401 dönmez.
- **AC-5.9** (FR-AUTH-09) Bir karakteri değiştirilen token 401.
- **AC-5.10** (FR-AUTH-10) Token `expiresAt`'tan 1 saniye sonra 401.
- **AC-5.11** (FR-AUTH-11) Pasifleştirilen kullanıcının token'ı bir sonraki istekte 401 (`1007`), silinen kullanıcınınki 401 (`1005`).
- **AC-5.12** (FR-AUTH-12, NFR-API-01) `GET /users/me` 200, `{ "result": true, "data": … }`, yetkiler veritabanındaki güncel liste.
- **AC-5.13** (FR-AUTH-13) Görünen ad değişir; istekteki `email` ve `role` etkisizdir.
- **AC-5.14** (FR-AUTH-14) Şifre değişince yeni şifre 200, eski şifre 401. Yanlış eski şifre 422 (`1004`) ve hash değişmez.
- **AC-5.15** (FR-AUTH-15) `POST /auth/logout` token'la 200, tokensız 401.
- **AC-5.16** (FR-ROLE-04, FR-USR-04, NFR-SEC-08, INV-08) Yetki kodu olmayan rol 403 (`1006`). Yetki veya rol değişikliği aynı token'la bir sonraki istekte geçerlidir. `SecurityConfig`'te rol adıyla adres kuralı yoktur.
- **AC-5.17** (NFR-SEC-01) `password_hash` `$2` ile başlar, hiçbir cevapta şifre veya hash yoktur.
- **AC-5.18** (NFR-SEC-02) Kodda ve yml'de secret yoktur. 32 bayttan kısa `JWT_SECRET` ile uygulama açılmaz.
- **AC-5.19** (NFR-SEC-06) Preflight cevabında `Access-Control-Allow-Origin` yoktur.
- **AC-5.20** (NFR-SEC-07) 500 cevabı genel mesajdır, iç ayrıntı içermez.
- **AC-5.21** (NFR-API-06) `/v3/api-docs` bu fazın beş adresini ve `bearerAuth`'u içerir, `/swagger-ui` açılır.
- **AC-5.22** Unit ve integration komutları yeşil. Push sonrası canlıda kayıt, giriş ve `GET /users/me` çalışır.
- **AC-5.23** (NFR-API-08) 400, 404, 405, 406 ve 415 cevaplarında `exception.message` Türkçedir, Spring'in İngilizce metni dönmez.
- **AC-5.24** (NFR-API-02) Tokensız istek, `Accept` başlığı ne olursa olsun 401 (`1005`) ve `ApiError` gövdesi alır.
- **AC-5.25** (FR-AUTH-04, 06, 13) Görünen adda veya girişteki e-postada NUL karakteri 400 (`1002`); 500 veya 409 değil.
- **AC-5.26** (NFR-API-05) Tipi yanlış adres veya sorgu parametresi 400 (`1002`), mesaj parametre adını taşıyan tek satırlık listedir.

## Kapsam dışı

- `/admin/users`, `/admin/roles`, `/admin/permissions` ve onların testleri: FR-USR-01…08, FR-ROLE-01…03, 05, 06 (Faz 8).
- `/api/test/**` ve NFR-SEC-04 (Faz 5).
- Refresh token, çıkışta token'ı sunucuda geçersiz kılma (S7), şifremi unuttum, giriş deneme sınırı.
- React sayfaları ve `index.html` yönlendirmesi (Faz 9). Pipeline'a `JWT_SECRET_CI` (Faz 10).

## Çıktılar

`exception/MessageType`, `handler/ApiFieldError`, `handler/GlobalExceptionHandler`, `handler/SecurityErrorHandler`, `jwt/JwtService`, `jwt/JwtAuthenticationFilter`, `model/User`, `repository/UserRepository`, `config/SecurityConfig`, `config/OpenApiConfig`, `config/CiTestUserInitializer`, `starter/BorsaligWebApplication`, `dto/*` (6 record), `dto/validation/*`, `service/IUserService`, `service/IAuthService` + impl, `controller/IAuthController`, `controller/IUserController` + impl, `application-test.yml` · Testler: `unit/jwt/JwtServiceTest`, `unit/jwt/JwtAuthenticationFilterTest`, `unit/model/UserTest`, `unit/dto/PasswordValidatorTest`, `unit/dto/ControlCharacterTest`, `unit/service/AuthServiceImplTest`, `unit/service/UserServiceImplTest`, `unit/handler/GlobalExceptionHandlerTest`, `unit/handler/SecurityErrorHandlerTest`, `integration/repository/UserRepositoryTest`, `integration/service/UserServiceTest`, `integration/controller/AuthControllerTest`, `integration/controller/UserControllerTest`, `integration/security/AuthorizationTest`, `integration/config/SecurityConfigTest`, yardımcılar `support/AuthIntegrationTest`, `support/MutableClock`, `support/PermissionProbeController`

**Mobil etkisi 🔗:** Beş yeni adres. Validasyon hatasında `exception.message` nesneden listeye döner (B10); bunu kullanan yayınlanmış endpoint yoktu, sözleşme bozulmuyor.

## Doğrulama

> [!warning] Push'tan önce
> Render'da `JWT_SECRET` tanımlı ve en az 32 karakter olmalı (yereldekinden farklı bir değer). Bu faza kadar hiçbir kod onu okumadığı için canlının UP olması tanımlı olduğunu göstermez. Eksik veya kısaysa yeni sürüm açılmaz, Deploy aşaması kırmızı olur.

| Komut | Sonuç |
|---|---|
| `./mvnw test "-DexcludedGroups=integration,e2e"` | ✅ 22 Ara: 73 test, 0 hata (Docker'sız). İlk bitişte 63'tü, denetim düzeltmeleriyle 10 test eklendi |
| `./mvnw test "-Dgroups=integration"` | ✅ 22 Ara: 78 test, 0 hata. AuthControllerTest 14, UserControllerTest 9, AuthorizationTest 8, SecurityConfigTest 16, UserRepositoryTest 2, UserServiceTest 1, önceki fazlardan 28 |
| `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"`, Swagger'dan kayıt → Authorize → `/users/me` | ✅ 22 Ara: kullanıcı tarayıcıda denedi, Authorize sonrası `GET /users/me` 200, Swagger'dan token silinince 401 ("Kimlik doğrulaması gerekli"). Kayıt → giriş → `/users/me` → çıkış `curl` ile de çalıştı |
| AC-5.1…5.22 | ✅ AC-5.1…5.21 yukarıdaki testlerle karşılandı (AC-5.18'in "yml'de secret yok" kısmı aranarak). AC-5.22'nin canlı kısmı alt satırda. `@EnableMethodSecurity` geçici olarak kaldırılınca `AuthorizationTest`'in 8 testinden 6'sı kırıldı, yani test yetki denetimini gerçekten koruyor |
| AC-5.23…5.26 (denetim düzeltmeleri) | ✅ 22 Ara: yeni testler önce eski kodda kırıldı (unit'te 7 test), düzeltmeden sonra yeşil. Geçici bir PostgreSQL ile açılan uygulamada HTTP üzerinden 17 durum denendi, hepsi geçti. Faz 5 ile birlikte canlıya çıktı (`0052d01`): tarayıcı başlığıyla (`Accept: text/html`) tokensız istek 401 |
| Pipeline ve canlıda kayıt + giriş (push sonrası) | ✅ 22 Ara: [pipeline](https://github.com/MuhammedSabri-04/borsalig-web/actions/runs/51095438049) baştan sona yeşil, canlıdaki commit `b39ed68`. Canlıda kayıt 200, giriş 200, `/users/me` 200, tokensız 401 (1005), yanlış şifre 401 (1008), ikinci kayıt 409, çıkış 200, `/swagger-ui` açık |

## Kullanım kaydı

| Tarih | Prompt | Model / araç | Çıktı özeti | Elle yapılan düzeltmeler | Commit |
|---|---|---|---|---|---|
| 22 Ara | — | Claude Opus 5.6 (Claude Code, VS Code) | Bu dosya yazıldı. Kararlar kullanıcıdan: yönetim endpoint'leri Faz 8'de, DTO adları `DtoX` / `DtoXIU`, şifre üst sınırı 72 bayt | Kullanıcı onayladı. Mobil 06'da olmayan kararlar (hata kodları, şifre sınırı, alan adları) mobil oturum için ayrı bir prompt olarak verildi 🔗 | `08e0024` |
| 22 Ara | P-5.1 (testleri P-5.9'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `MessageType` 1007 ve 1008, `ApiFieldError`, `GlobalExceptionHandler` (validasyon listesi, pasif hesap), `SecurityErrorHandler`. Unit 22/22, integration 32/32 yeşil | Koddan önce prompt'a eklendi: resolver cevap üretemezse `sendError` (güvenlik hatası 200 kalmasın) ve `SecurityErrorHandlerTest` | `e3f97f4` |
| 22 Ara | P-5.2 (testleri P-5.9'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `JwtService`: 24 saatlik token, `sub` = kullanıcı id'si, saat `Clock`'tan. `JwtServiceTest` 9 test. Unit 31/31, integration 32/32 yeşil | Test listesine imzasız token (alg: none) eklendi. `application-test.yml`'deki rastgele secret P-5.10'dan buraya alındı: `JwtService` bean olunca bütün context'ler secret ister | `ad2be33` |
| 22 Ara | P-5.3 (testleri P-5.9 ve P-5.10'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `User` artık `UserDetails`; `findWithRoleById` ve `findWithRoleByEmail`; `JwtAuthenticationFilter`. Unit 40/40, integration 34/34 yeşil | Test listesine `JwtAuthenticationFilterTest` (6) ve `UserRepositoryTest` (2) eklendi. Filtre henüz zincire bağlı değil (P-5.4) | `a6ca1e7` |
| 22 Ara | P-5.4 (testleri P-5.10'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `SecurityConfig` tek JWT zinciri, `@EnableMethodSecurity`, varsayılan kullanıcı kapalı. `SecurityConfigTest` 4 → 11 test. Unit 40/40, integration 41/41 yeşil. Uygulama geçici bir PostgreSQL ile açılıp adresler `curl` ile denendi | Koddan önce test listesine üç madde eklendi: sadece iki POST açık, geçerli token zincirden geçer, `/login` ve `/logout` yok. `@PreAuthorize` geçici bir testle denendi (Yatırımcı 200, İzleyici 403), kalıcısı `AuthorizationTest`. Swagger adresleri ve `bearerAuth` testi P-5.8 ile yazılacak | `c9acaf8` |
| 22 Ara | P-5.5 (testleri P-5.9'dan) | Claude Opus 5.6 (Claude Code, VS Code) | 6 DTO record'u, `@ValidPassword` ve `PasswordValidator`. `PasswordValidatorTest` 10 test. Unit 50/50, integration 41/41 yeşil | Test listesine 36 Türkçe harf (tam 72 bayt) sınırı eklendi, mobil 06 §12 ile aynı. Cevap JSON'unun biçimi (`expiresAt`, sıralı yetkiler, yok sayılan `role`) geçici bir testle denendi, kalıcısı `AuthControllerTest` | `bddef20` |
| 22 Ara | P-5.6 (testleri P-5.9 ve P-5.10'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `IUserService`, `IAuthService` ve impl'leri; `CiTestUserInitializer` `createUser`'ı çağırıyor (testi değişmeden yeşil). `UserServiceImplTest` 8, `AuthServiceImplTest` 4, `UserServiceTest` 1 test. Unit 62/62, integration 42/42 yeşil | Test listesine eklendi: eşzamanlı kaydın gerçek PostgreSQL'deki sonucu (`UserServiceTest`), doğru giriş ve doğru şifre değişikliği. Kayıt → giriş → ad ve şifre değiştirme → pasif hesap akışı gerçek veritabanıyla geçici bir testte denendi, kalıcısı P-5.10 | `a083b58` |
| 22 Ara | P-5.7 (testleri P-5.10'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `IAuthController`, `IUserController` ve impl'leri: 6 endpoint. `MutableClock`, `AuthIntegrationTest`, `AuthControllerTest` 13, `UserControllerTest` 8 test. Unit 62/62, integration 63/63 yeşil. Akış geçici bir PostgreSQL ile açılan uygulamada `curl` ile de denendi | `PermissionProbeController` `AuthIntegrationTest`'e P-5.10'da `AuthorizationTest` ile eklenecek | `951451e` |
| 22 Ara | P-5.1 (düzeltme) | Claude Opus 5.6 (Claude Code, VS Code) | Hata mesajının ön eki kalktı ("Kayıt çakışması : Bu e-posta kayıtlı" → "Bu e-posta kayıtlı"), `createTime` İstanbul saatiyle döner. Unit 63/63 yeşil | Uygulama `curl` ile denenirken görüldü, kullanıcı onayladı. Yarım kalan iki açıklama tam cümle yapıldı ("Kullanıcı bulunamadı", "Rol bulunamadı: …") | `48720de` |
| 22 Ara | P-5.8 (testleri P-5.10'dan) | Claude Opus 5.6 (Claude Code, VS Code) | `OpenApiConfig`: `bearerAuth`, sunucu adresi `/`. `SecurityConfigTest` 11 → 14 test. Unit 63/63, integration 66/66 yeşil | Koddan önce prompt'a `springdoc.swagger-ui.path: /swagger-ui` eklendi: varsayılan adres `/swagger-ui.html`, gereksinim `/swagger-ui` diyor | `63d3be8` |
| 22 Ara | P-5.10 (son parça) | Claude Opus 5.6 (Claude Code, VS Code) | `PermissionProbeController`, `AuthorizationTest` 8 test. Unit 63/63, integration 74/74 yeşil. P-5.9 ve P-5.10'un diğer testleri önceki adımlarda kodla birlikte yazıldı | FR-ROLE-04'ün `/users/me` kısmı test listesinde eksikti, eklendi | `b39ed68` |
| 22 Ara | P-5.1 ve P-5.5 (düzeltme) | Claude Opus 5.6 (Claude Code, VS Code) | Spring'in kendi hataları Türkçe mesajla, hata cevabı her zaman JSON, yanlış tipte parametre 400, ad ve giriş e-postasında kontrol karakteri 400. `ControlCharacterTest` eklendi. Unit 73/73, integration 78/78 yeşil | Faz 4 bittikten sonra gereksinimler çalışan uygulamada tek tek denenirken bulundu, kullanıcı onayladı. Kod öncesinde prompt güncellendi | |
