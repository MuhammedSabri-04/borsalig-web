// P-5.10 – Kayıt, giriş ve çıkış (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.support.AuthIntegrationTest;

class AuthControllerTest extends AuthIntegrationTest {

	@Test
	@DisplayName("FR-AUTH-01 / FR-PRT-01 kayıt olan kullanıcı girişe gerek kalmadan devam eder, 100.000,00'lik portföyü vardır")
	void kayit() throws Exception {
		String email = newEmail();

		String token = register(email);

		mockMvc.perform(withToken(get("/api/v1/users/me"), token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.email").value(email));
		assertThat(jdbcTemplate.queryForList("""
				SELECT p.cash_balance::text FROM portfolios p JOIN users u ON u.id = p.user_id
				WHERE u.email = ? AND u.active AND p.league_id IS NULL""", String.class, email))
				.containsExactly("100000.00");
	}

	@Test
	@DisplayName("FR-AUTH-02 istekte role=ADMIN olsa da kullanıcı Yatırımcı olur")
	void kayittaRolSecilemez() throws Exception {
		String email = newEmail();

		mockMvc.perform(withBody(post("/api/v1/auth/register"), """
				{"email": "%s", "password": "%s", "displayName": "Ali", "role": "ADMIN"}""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.user.role").value("INVESTOR"));

		assertThat(jdbcTemplate.queryForObject(
				"SELECT r.name FROM users u JOIN roles r ON r.id = u.role_id WHERE u.email = ?", String.class, email))
				.isEqualTo("INVESTOR");
	}

	@Test
	@DisplayName("FR-AUTH-03 Ali@x.com kayıtlıyken ali@x.com 409 alır")
	void ayniEposta() throws Exception {
		registerWith("Ali@x.com", PASSWORD, "Ali").andExpect(status().isOk());

		registerWith("ali@x.com", PASSWORD, "Başka Ali")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message").value("Bu e-posta kayıtlı"))
				.andExpect(jsonPath("$.exception.createTime").value("2026-12-21T10:00:00"));
	}

	@Test
	@DisplayName("FR-AUTH-04 / NFR-API-05 e-postası ve şifresi geçersiz kayıt 400 alır, her alan için bir satır döner")
	void ikiAlanHatali() throws Exception {
		registerWith("eposta-degil", "kisa", "Ali")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message.length()").value(2))
				.andExpect(jsonPath("$.exception.message[*].field", containsInAnyOrder("email", "password")));
	}

	@Test
	@DisplayName("FR-AUTH-04 uzunluk sınırını aşan ad ve şifre 400 alır (500 değil)")
	void cokUzunAlanlar() throws Exception {
		registerWith(newEmail(), PASSWORD, "a".repeat(51))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("displayName")));
		registerWith(newEmail(), "a".repeat(73), "Ali")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("password")));
	}

	// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez. JSON'da kaçış dizisi olarak gelir.
	@Test
	@DisplayName("FR-AUTH-04 / FR-AUTH-06 NUL karakteri içeren ad ve giriş e-postası 400 alır (409 veya 500 değil)")
	void nulKarakteri() throws Exception {
		String email = newEmail();

		registerWith(email, PASSWORD, "Ali\\u0000Can")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("displayName")));
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email))
				.isZero();

		mockMvc.perform(login("a\\u0000b@test.local", PASSWORD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("email")));
	}

	@Test
	@DisplayName("FR-AUTH-05 / NFR-API-01 / NFR-API-08 21 Ara 10:00'daki giriş 22 Ara 10:00'da biten token ve 8 yetki kodu döner")
	void giris() throws Exception {
		String email = newEmail();
		register(email);

		mockMvc.perform(login(email, PASSWORD))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.token").isNotEmpty())
				.andExpect(jsonPath("$.data.expiresAt").value("2026-12-22T10:00:00"))
				.andExpect(jsonPath("$.data.user.id").isNumber())
				.andExpect(jsonPath("$.data.user.email").value(email))
				.andExpect(jsonPath("$.data.user.displayName").value("Ali"))
				.andExpect(jsonPath("$.data.user.role").value("INVESTOR"))
				.andExpect(jsonPath("$.data.user.permissions", contains("ALERT_MANAGE", "LEAGUE_CREATE", "LEAGUE_JOIN",
						"LEAGUE_READ", "ORDER_CANCEL", "ORDER_CREATE", "PORTFOLIO_READ", "WATCHLIST_MANAGE")));
	}

	@Test
	@DisplayName("FR-AUTH-06 yanlış şifre ile kayıtsız e-posta aynı 401 cevabını alır")
	void yanlisSifreVeKayitsizEposta() throws Exception {
		String email = newEmail();
		register(email);

		String wrongPassword = unauthorizedBody(login(email, "yanlis-sifre"));
		String unknownEmail = unauthorizedBody(login(newEmail(), PASSWORD));

		assertThat(JsonPath.<String>read(wrongPassword, "$.exception.code")).isEqualTo("1008");
		assertThat(JsonPath.<String>read(unknownEmail, "$.exception.code")).isEqualTo("1008");
		assertThat(JsonPath.<String>read(unknownEmail, "$.exception.message"))
				.isEqualTo(JsonPath.read(wrongPassword, "$.exception.message"));
	}

	@Test
	@DisplayName("FR-AUTH-07 pasif hesap doğru şifreyle 401 (1007), yanlış şifreyle 401 (1008) alır")
	void pasifHesap() throws Exception {
		String email = newEmail();
		register(email);
		jdbcTemplate.update("UPDATE users SET active = false WHERE email = ?", email);

		mockMvc.perform(login(email, PASSWORD))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1007"));
		mockMvc.perform(login(email, "yanlis-sifre"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1008"));
	}

	@Test
	@DisplayName("FR-AUTH-09 imzasının bir karakteri değiştirilen token 401 alır")
	void oynanmisToken() throws Exception {
		String token = register(newEmail());
		// Ortadaki karakter: son karakterin bazı bitleri base64'te kullanılmaz, onu değiştirmek imzayı bozmayabilir.
		int middle = (token.lastIndexOf('.') + token.length()) / 2;
		char other = token.charAt(middle) == 'A' ? 'B' : 'A';
		String tampered = token.substring(0, middle) + other + token.substring(middle + 1);

		mockMvc.perform(withToken(get("/api/v1/users/me"), tampered))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("FR-AUTH-10 token bitişinden 1 saniye önce çalışır, 1 saniye sonra 401 alır")
	void suresiDolanToken() throws Exception {
		String token = register(newEmail());

		clock.set(EXPIRY.minusSeconds(1));
		mockMvc.perform(withToken(get("/api/v1/users/me"), token)).andExpect(status().isOk());

		clock.set(EXPIRY.plusSeconds(1));
		mockMvc.perform(withToken(get("/api/v1/users/me"), token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("FR-AUTH-05 süresi dolmuş token'ı başlıkta gönderen kullanıcı yine giriş yapabilir")
	void eskiTokenGirisiEngellemez() throws Exception {
		String email = newEmail();
		String oldToken = register(email);
		clock.set(EXPIRY.plusSeconds(1));

		mockMvc.perform(withToken(login(email, PASSWORD), oldToken)).andExpect(status().isOk());
	}

	@Test
	@DisplayName("FR-AUTH-15 çıkış token'la 200, tokensız 401 döner")
	void cikis() throws Exception {
		String token = register(newEmail());

		mockMvc.perform(withToken(post("/api/v1/auth/logout"), token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data").isEmpty());
		mockMvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("NFR-SEC-01 şifre BCrypt hash'i olarak saklanır, kayıt ve giriş cevabında şifre veya hash yoktur")
	void sifreDisariCikmaz() throws Exception {
		String email = newEmail();
		String registerBody = body(registerWith(email, PASSWORD, "Ali"));
		String loginBody = body(mockMvc.perform(login(email, PASSWORD)));

		assertThat(jdbcTemplate.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, email))
				.startsWith("$2").isNotEqualTo(PASSWORD);
		assertThat(registerBody).doesNotContain(PASSWORD).doesNotContain("$2").doesNotContainIgnoringCase("hash");
		assertThat(loginBody).doesNotContain(PASSWORD).doesNotContain("$2").doesNotContainIgnoringCase("hash");
	}

	private ResultActions registerWith(String email, String password, String displayName) throws Exception {
		return mockMvc.perform(withBody(post("/api/v1/auth/register"), """
				{"email": "%s", "password": "%s", "displayName": "%s"}""".formatted(email, password, displayName)));
	}

	private String unauthorizedBody(RequestBuilder request) throws Exception {
		return body(mockMvc.perform(request).andExpect(status().isUnauthorized()));
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
	}
}
