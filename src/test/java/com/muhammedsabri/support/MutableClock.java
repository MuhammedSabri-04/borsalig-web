// P-5.10 – Testin ileri alabildiği saat
package com.muhammedsabri.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

// Clock.fixed bir kez kurulur ve değişmez. "Token 24 saat sonra geçersiz" testi ise aynı uygulamada zamanı
// ilerletmek zorunda. Thread.sleep yerine saat elle ayarlanır.
public class MutableClock extends Clock {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

	// volatile: testin yaptığı değişikliği başka iş parçacıkları da hemen görür.
	private volatile Instant now = Instant.EPOCH;

	public void set(LocalDateTime istanbulTime) {
		now = istanbulTime.atZone(ISTANBUL).toInstant();
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ISTANBUL;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return Clock.fixed(now, zone);
	}
}
