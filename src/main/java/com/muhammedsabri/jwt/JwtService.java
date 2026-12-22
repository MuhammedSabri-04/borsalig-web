// P-5.2 – JWT üretme ve doğrulama
package com.muhammedsabri.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.muhammedsabri.model.User;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

// Token'ın içinde sadece kullanıcı id'si ve süre vardır. Rol ve yetki YAZILMAZ: her istekte veritabanından
// okunur, böylece admin'in yaptığı değişiklik token'ın bitmesini beklemez (FR-ROLE-04, B3).
@Service
public class JwtService {

	private static final Duration VALIDITY = Duration.ofHours(24);

	private final SecretKey key;
	private final Clock clock;
	private final JwtParser parser;

	// Secret 32 bayttan kısaysa hmacShaKeyFor WeakKeyException fırlatır ve uygulama açılmaz.
	// Bilerek yakalanmıyor: zayıf anahtarla sessizce çalışmaktansa açılmaması daha güvenli.
	public JwtService(@Value("${jwt.secret}") String secret, Clock clock) {
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		this.clock = clock;
		// Saat parser'a da verilir. Verilmezse JJWT gerçek saate bakar, testte sabitlenen zaman işe yaramaz.
		this.parser = Jwts.parser()
				.verifyWith(key)
				.clock(() -> Date.from(clock.instant()))
				.build();
	}

	public IssuedToken issue(User user) {
		// JWT zamanı saniye hassasiyetinde tutar; yuvarlanmazsa cevaptaki expiresAt ile token'daki süre farklı olur.
		Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant expiresAt = issuedAt.plus(VALIDITY);

		String token = Jwts.builder()
				.subject(String.valueOf(user.getId()))
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(expiresAt))
				.signWith(key)
				.compact();

		return new IssuedToken(token, LocalDateTime.ofInstant(expiresAt, clock.getZone()));
	}

	// İmza ve süre doğruysa kullanıcı id'si, değilse boş. Neden geçersiz olduğu dışarı verilmez ve loglanmaz.
	public Optional<Long> parseUserId(String token) {
		try {
			// parseSignedClaims imzasız token'ı (alg: none) da reddeder.
			String subject = parser.parseSignedClaims(token).getPayload().getSubject();
			return Optional.of(Long.valueOf(subject));
		} catch (JwtException | IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	// expiresAt İstanbul saatiyle döner (NFR-API-08).
	public record IssuedToken(String token, LocalDateTime expiresAt) {
	}
}
