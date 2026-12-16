# CLAUDE.md

@AGENTS.md

## Claude Code için ek notlar

### Oturum akışı
1. `docs/PLAN.md`'de "Şu an" satırına ve sıradaki işaretsiz göreve bak. Kullanıcı başka bir şey istemedikçe oradan devam et.
2. Görev `#birlikte` ise kod yazmadan önce 3-5 maddelik bir plan sun ve onay al.
   - **Faz 10'a (AI ajanı) gelindiğinde:** Kod yazmadan önce `PLAN.md` Faz 10'daki "Konuşulacaklar" listesini kullanıcıya hatırlat ve tek tek konuş. Kararları `docs/ai-agent.md`'ye yaz.
3. Görev bitince ilgili testleri çalıştır ve sonucu olduğu gibi söyle. `PLAN.md`'de kutuyu işaretle, faz bittiyse "Şu an" satırını güncelle.
4. Commit ve push sadece kullanıcı isteyince yapılır. Commit mesajları Türkçe ve kısa olur (mevcut geçmiş gibi).

### Ortam
- Windows 11. PowerShell aracında `.\mvnw.cmd`, Bash aracında `./mvnw` kullan.
- Java 21 ve Docker kurulu. Testcontainers testlerinden önce Docker Desktop açık olmalı.
- Bir import'tan veya API'den emin değilsen `~/.m2/repository` altındaki jar'a bak, tahmin etme.

### Bağlam ve kota
- Her faz için yeni oturum açılır. Bağlam: bu dosya + `PLAN.md` + `BorsaLig.md`'nin ilgili bölümü. `BorsaLig.md`'nin tamamını okuma.
- Zor işler (güvenlik, emir transaction'ı, pipeline, AI ajanı, inatçı hatalar) yüksek effort ister. Rutin işler (entity, CRUD, sayfa) düşük effort ile yapılabilir.
- Hata ayıklarken önce gerçek hata mesajını ve logu oku.
