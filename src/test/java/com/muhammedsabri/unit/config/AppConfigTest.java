// P-13.9 – adlarda gereksinim numarası
package com.muhammedsabri.unit.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.muhammedsabri.config.AppConfig;

// Unit test: Spring context yok. Beklenen değerler elle hesaplandı.
// Gereksinim numaraları (FR-...) Faz 2'de yazılınca test adlarına eklenecek.
class AppConfigTest {

	private final AppConfig appConfig = new AppConfig();

	@Test
	@DisplayName("NFR-API-08 Clock Türkiye saat dilimini kullanır")
	void clockTurkiyeSaatDilimiKullanir() {
		assertEquals(ZoneId.of("Europe/Istanbul"), appConfig.clock().getZone());
	}

	@Test
	@DisplayName("NFR-API-08 UTC 06:30 Türkiye saatiyle 09:30 olur (UTC+3)")
	void utcAltiOtuzTurkiyedeDokuzOtuzOlur() {
		Instant utcAltiOtuz = Instant.parse("2027-01-04T06:30:00Z");
		Clock sabit = Clock.fixed(utcAltiOtuz, appConfig.clock().getZone());

		assertEquals(LocalDateTime.of(2027, 1, 4, 9, 30), LocalDateTime.now(sabit));
	}

	@Test
	@DisplayName("NFR-SEC-01 şifre düz metin saklanmaz, doğru şifre eşleşir, yanlış eşleşmez")
	void sifreHashlenirVeDogrulanir() {
		PasswordEncoder encoder = appConfig.passwordEncoder();

		String hash = encoder.encode("Gizli123!");

		assertNotEquals("Gizli123!", hash);
		assertTrue(hash.startsWith("$2"), "BCrypt hash'i $2 ile başlar");
		assertTrue(encoder.matches("Gizli123!", hash));
		assertFalse(encoder.matches("Yanlis123!", hash));
	}

	@Test
	@DisplayName("NFR-SEC-01 aynı şifre her seferinde farklı hash üretir (salt)")
	void ayniSifreFarkliHashUretir() {
		PasswordEncoder encoder = appConfig.passwordEncoder();

		assertNotEquals(encoder.encode("Gizli123!"), encoder.encode("Gizli123!"));
	}
}
