package com.muhammedsabri.config;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Random;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.muhammedsabri.service.PriceGenerator;

// @EnableScheduling olmasa @Scheduled metotları (scheduled paketi) sessizce hiç çalışmazdı.
@Configuration
@EnableScheduling
public class AppConfig {

	// Zaman her yerde LocalDateTime.now(clock) ile alınır, now() tek başına yazılmaz.
	// test ve ci profilinde bunun yerine MutableClock kullanılır (@Primary), unit testler Clock.fixed(...) verir.
	// Böylece piyasa saatleri ve lig bitişi sabit zamanla test edilir.
	// Saat dilimi sabit: canlı sunucu genelde UTC çalışır ama piyasa saatleri Türkiye saatine göredir.
	@Bean
	public Clock clock() {

		return Clock.system(ZoneId.of("Europe/Istanbul"));
	}

	// Arayüz tipiyle verilir; şifreler BCrypt ile hash'lenir, düz metin hiçbir yerde saklanmaz.
	@Bean
	public PasswordEncoder passwordEncoder() {

		return new BCryptPasswordEncoder();
	}

	// Simülatörün rastgeleliği (P-6.3). Testler new Random(42) gibi sabit seed verir.
	@Bean
	public PriceGenerator priceGenerator() {

		return new PriceGenerator(new Random());
	}
}
