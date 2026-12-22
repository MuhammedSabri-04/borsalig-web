// P-5.9 – JWT üretme ve doğrulama
package com.muhammedsabri.unit.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.jwt.JwtService.IssuedToken;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.WeakKeyException;

// Beklenen zamanlar FR-AUTH-05'in örneğinden: giriş 21 Ara 10:00 → bitiş 22 Ara 10:00.
class JwtServiceTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime LOGIN = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final LocalDateTime EXPIRY = LocalDateTime.of(2026, 12, 22, 10, 0);

	// Sadece bu testte geçerli, gerçek bir secret değil.
	private static final String SECRET = "unit-test-icin-sahte-secret-0123456789";

	private final JwtService jwtService = serviceAt(LOGIN);

	@Test
	@DisplayName("FR-AUTH-05 21 Ara 10:00'da verilen token 22 Ara 10:00'da biter ve kullanıcının id'sini taşır")
	void token24SaatGecerliVeIdTasir() {
		IssuedToken issued = jwtService.issue(investor(42L));

		assertThat(issued.expiresAt()).isEqualTo(EXPIRY);
		assertThat(jwtService.parseUserId(issued.token())).contains(42L);
	}

	@Test
	@DisplayName("FR-AUTH-05 cevaptaki expiresAt ile token'daki süre aynı andır, saniyenin altı atılır")
	void expiresAtTokenIleAyni() {
		IssuedToken issued = serviceAt(LOGIN.plusNanos(987_000_000)).issue(investor(42L));

		assertThat(issued.expiresAt()).isEqualTo(EXPIRY);
		long expiryEpochSecond = EXPIRY.atZone(ISTANBUL).toEpochSecond();
		assertThat(payload(issued.token())).contains("\"exp\":" + expiryEpochSecond);
	}

	@Test
	@DisplayName("FR-AUTH-10 token bitişten 1 saniye önce geçerli, 1 saniye sonra geçersizdir")
	void suresiDolanTokenGecersiz() {
		String token = jwtService.issue(investor(42L)).token();

		assertThat(serviceAt(EXPIRY.minusSeconds(1)).parseUserId(token)).contains(42L);
		assertThat(serviceAt(EXPIRY.plusSeconds(1)).parseUserId(token)).isEmpty();
	}

	@Test
	@DisplayName("FR-AUTH-09 gövdesinin veya imzasının tek karakteri değişen token geçersizdir")
	void oynanmisTokenGecersiz() {
		String token = jwtService.issue(investor(42L)).token();
		int firstDot = token.indexOf('.');
		int lastDot = token.lastIndexOf('.');

		// Ortadaki karakter değişir: son karakterin artık bitleri imzayı bozmayabilir, test bazen kırılırdı.
		String badPayload = changeCharAt(token, (firstDot + lastDot) / 2);
		String badSignature = changeCharAt(token, (lastDot + token.length()) / 2);

		assertThat(jwtService.parseUserId(badPayload)).isEmpty();
		assertThat(jwtService.parseUserId(badSignature)).isEmpty();
	}

	@Test
	@DisplayName("FR-AUTH-09 başka secret'la imzalanan token geçersizdir")
	void baskaSecretGecersiz() {
		JwtService other = new JwtService("baska-bir-sahte-secret-9876543210-abcdef", clockAt(LOGIN));

		assertThat(jwtService.parseUserId(other.issue(investor(42L)).token())).isEmpty();
	}

	@Test
	@DisplayName("FR-AUTH-09 imzasız (alg: none) token geçersizdir")
	void imzasizTokenGecersiz() {
		String unsigned = Jwts.builder()
				.subject("42")
				.expiration(Date.from(EXPIRY.atZone(ISTANBUL).toInstant()))
				.compact();

		assertThat(jwtService.parseUserId(unsigned)).isEmpty();
	}

	@Test
	@DisplayName("FR-AUTH-09 token biçiminde olmayan metin hata fırlatmaz, geçersiz sayılır")
	void bozukMetinGecersiz() {
		assertThat(jwtService.parseUserId("")).isEmpty();
		assertThat(jwtService.parseUserId("abc")).isEmpty();
		assertThat(jwtService.parseUserId("a.b.c")).isEmpty();
	}

	@Test
	@DisplayName("NFR-SEC-02 32 bayttan kısa secret ile servis oluşmaz")
	void kisaSecretReddedilir() {
		assertThatThrownBy(() -> new JwtService("x".repeat(31), clockAt(LOGIN)))
				.isInstanceOf(WeakKeyException.class);

		assertThat(new JwtService("x".repeat(32), clockAt(LOGIN))).isNotNull();
	}

	@Test
	@DisplayName("FR-ROLE-04 token rol ve yetki taşımaz")
	void tokenRolVeYetkiTasimaz() {
		String payload = payload(jwtService.issue(investor(42L)).token());

		assertThat(payload).contains("\"sub\":\"42\"")
				.doesNotContain("INVESTOR")
				.doesNotContain("ORDER_CREATE")
				.doesNotContain("@");
	}

	private static JwtService serviceAt(LocalDateTime time) {
		return new JwtService(SECRET, clockAt(time));
	}

	private static Clock clockAt(LocalDateTime time) {
		return Clock.fixed(time.atZone(ISTANBUL).toInstant(), ISTANBUL);
	}

	private static User investor(Long id) {
		Permission permission = new Permission();
		permission.setCode("ORDER_CREATE");
		Role role = new Role();
		role.setName(RoleName.INVESTOR);
		role.getPermissions().add(permission);
		User user = new User();
		user.setId(id);
		user.setEmail("ali@x.com");
		user.setRole(role);
		return user;
	}

	private static String payload(String token) {
		return new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
	}

	private static String changeCharAt(String token, int index) {
		char replacement = token.charAt(index) == 'A' ? 'B' : 'A';
		return token.substring(0, index) + replacement + token.substring(index + 1);
	}
}
