package com.muhammedsabri.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AppConfig {

	// Zaman her yerde LocalDateTime.now(clock) ile alınır, now() tek başına yazılmaz.
	// Testte bu bean Clock.fixed(...) ile değiştirilir, böylece piyasa saatleri ve lig bitişi sabit zamanla test edilir.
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
}
