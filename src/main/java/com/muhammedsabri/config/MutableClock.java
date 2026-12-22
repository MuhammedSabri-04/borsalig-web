// P-5.10 – Testin ileri alabildiği saat, P-6.6 – src/main'e taşındı, /api/test/clock ile ayarlanır
package com.muhammedsabri.config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// Başta gerçek saati verir, set çağrılınca o anda durur (NFR-TST-02). Clock.fixed bir kez kurulur ve değişmez;
// "piyasa kapalıyken ver, açılınca işlensin" gibi senaryolar ise aynı uygulamada zamanı değiştirmek zorunda.
// Canlıda bu bean oluşmaz, AppConfig'teki gerçek saat kullanılır. src/main'de olmasının nedeni: AI ajanı jar'ı
// ci profiliyle çalıştırır, src/test jar'a girmez.
@Component
@Primary
@Profile({ "test", "ci" })
public class MutableClock extends Clock {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	// null: gerçek saat. volatile: yapılan değişikliği başka iş parçacıkları da hemen görür.
	private volatile Instant fixed;

	public void set(LocalDateTime istanbulTime) {
		fixed = istanbulTime.atZone(ISTANBUL).toInstant();
	}

	public void reset() {
		fixed = null;
	}

	@Override
	public Instant instant() {
		// Bir kez okunur: iki okuma arasında reset gelirse null dönmesin.
		Instant current = fixed;
		return current == null ? Instant.now() : current;
	}

	@Override
	public ZoneId getZone() {
		return ISTANBUL;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		Instant current = fixed;
		return current == null ? Clock.system(zone) : Clock.fixed(current, zone);
	}
}
