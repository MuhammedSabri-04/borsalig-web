// P-6.7 – Test saatinin durması ve gerçek saate dönmesi
package com.muhammedsabri.unit.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.config.MutableClock;

class MutableClockTest {

	private final MutableClock clock = new MutableClock();

	@Test
	@DisplayName("NFR-TST-02 saat başta gerçektir, set ile İstanbul saatine göre o anda durur, reset ile gerçeğe döner")
	void setVeReset() {
		assertRealTime();

		clock.set(LocalDateTime.of(2026, 12, 21, 9, 0));
		assertThat(LocalDateTime.now(clock)).isEqualTo(LocalDateTime.of(2026, 12, 21, 9, 0));
		// İstanbul UTC+3'tür.
		assertThat(clock.instant()).isEqualTo(Instant.parse("2026-12-21T06:00:00Z"));

		clock.reset();
		assertRealTime();
	}

	private void assertRealTime() {
		Instant once = Instant.now();
		assertThat(clock.instant()).isBetween(once, Instant.now());
	}
}
