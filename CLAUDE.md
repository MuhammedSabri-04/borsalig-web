# CLAUDE.md

@AGENTS.md

## Claude Code için ek notlar

### Oturum akışı
1. `docs/PLAN.md`'de "Şu an" satırına ve sıradaki işaretsiz göreve bak. Kullanıcı başka bir şey istemedikçe oradan devam et.
2. Görev `#birlikte` ise kod yazmadan önce 3-5 maddelik bir plan sun ve onay al.
   - **Faz 10'a (AI ajanı) gelindiğinde:** Kod yazmadan önce `PLAN.md` Faz 10'daki "Konuşulacaklar" listesini kullanıcıya hatırlat ve tek tek konuş. Kararları `docs/ai-agent.md`'ye yaz.
3. Görev bitince ilgili testleri çalıştır ve sonucu olduğu gibi söyle. `PLAN.md`'de kutuyu işaretle, faz bittiyse "Şu an" satırını güncelle.
4. Commit ve push sadece kullanıcı isteyince yapılır. Commit mesajları Türkçe ve kısa olur (mevcut geçmiş gibi).

### Docker ve pipeline adımları birlikte, açıklayarak yapılır
Kullanıcı demoda hocanın sorularına cevap verebilmek için Docker ve CI/CD'yi öğrenerek ilerlemek istiyor. Docker ile ilgili her iş (Dockerfile, `docker-compose.yml`, imaj çekme, container oluşturma, Testcontainers, GitHub Actions workflow'u, deploy) `#birlikte` gibi yürür:
- Kod yazmadan önce kısa plan: ne yapılacak, neden.
- Küçük adımlarla ilerle. Her adımda ne olduğunu 1-2 cümleyle açıkla (imaj nedir, container nedir, hangi satır neyi tetikler, pipeline aşaması neyi doğrular).
- Kullanıcıya çalıştırıp çıktıyı görebileceği komutlar ver. "Hoca sorarsa ne denir" noktalarını kısaca belirt.
- Tek seferde bütün Dockerfile veya workflow dosyasını yazıp geçme.

### Ortam
- Windows 11. PowerShell aracında `.\mvnw.cmd`, Bash aracında `./mvnw` kullan.
- Java 21 ve Docker kurulu. Testcontainers testlerinden önce Docker Desktop açık olmalı.
- **Bash aracında web sunucusu açılmıyor (JDK 21, Windows):** Git Bash'ten çalışan JVM'de `Selector.open()` `Unable to establish loopback connection` (`Invalid argument: connect`) ile düşer. Aynı Java PowerShell'den sorunsuz çalışır, yani sorun makinenin genelinde değil, Bash aracının ortamındadır (kök neden bulunamadı). `spring-boot:run` ve web sunucusu açan testler (`RANDOM_PORT`, E2E) Bash'ten bu yüzden düşer. `contextLoads` ve MockMvc testleri etkilenmez. Çözüm: `-Djdk.net.unixdomain.tmpdir=C:/jtmp` (ASCII bir yol). Kullanıcı ortam değişkeni `JAVA_TOOL_OPTIONS` olarak 17 Ara'da kalıcı eklendi (Claude uygulaması yeniden açılınca Bash'e de yansır). Yansımadıysa komutun başına `export JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:/jtmp"` yaz. CI'da (Linux) gerekmez.
- Bir import'tan veya API'den emin değilsen `~/.m2/repository` altındaki jar'a bak, tahmin etme.

### Bağlam ve kota
- Her faz için yeni oturum açılır. Bağlam: bu dosya + `PLAN.md` + `BorsaLig.md`'nin ilgili bölümü. `BorsaLig.md`'nin tamamını okuma.
- Zor işler (güvenlik, emir transaction'ı, pipeline, AI ajanı, inatçı hatalar) yüksek effort ister. Rutin işler (entity, CRUD, sayfa) düşük effort ile yapılabilir.
- Hata ayıklarken önce gerçek hata mesajını ve logu oku.
