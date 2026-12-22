// P-5.10 – Kullanıcının kendi hesabı (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.support.AuthIntegrationTest;

class UserControllerTest extends AuthIntegrationTest {

	private String email;
	private String token;

	@BeforeEach
	void registerUser() throws Exception {
		email = newEmail();
		token = register(email);
	}

	@Test
	@DisplayName("FR-AUTH-08 / NFR-API-02 tokensız istek ApiError gövdeli 401 alır")
	void tokensiz() throws Exception {
		mockMvc.perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("FR-AUTH-11 pasifleştirilen kullanıcının token'ı bir sonraki istekte 401 (1007) alır")
	void pasiflestirilenKullanici() throws Exception {
		jdbcTemplate.update("UPDATE users SET active = false WHERE email = ?", email);

		getMe().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.exception.code").value("1007"));
	}

	@Test
	@DisplayName("FR-AUTH-11 silinen kullanıcının token'ı bir sonraki istekte 401 (1005) alır")
	void silinenKullanici() throws Exception {
		jdbcTemplate.update("DELETE FROM users WHERE email = ?", email);

		getMe().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("FR-AUTH-12 / NFR-API-01 kullanıcı bilgisi ve yetkileri veritabanındaki güncel hâliyle döner")
	void kendiBilgisi() throws Exception {
		getMe().andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.email").value(email))
				.andExpect(jsonPath("$.data.displayName").value("Ali"))
				.andExpect(jsonPath("$.data.role").value("INVESTOR"))
				.andExpect(jsonPath("$.data.permissions", hasItem("ORDER_CREATE")));

		// Rol değişir, token aynı kalır: liste token'dan gelseydi yatırımcının kodları dönmeye devam ederdi.
		jdbcTemplate.update("UPDATE users SET role_id = (SELECT id FROM roles WHERE name = 'VIEWER') WHERE email = ?",
				email);

		getMe().andExpect(status().isOk())
				.andExpect(jsonPath("$.data.role").value("VIEWER"))
				.andExpect(jsonPath("$.data.permissions", not(hasItem("ORDER_CREATE"))));
	}

	@Test
	@DisplayName("FR-AUTH-13 görünen ad değişir, istekteki email ve role yok sayılır")
	void adDegistirme() throws Exception {
		mockMvc.perform(withToken(withBody(put("/api/v1/users/me"), """
				{"displayName": "Yeni Ad", "email": "baska@test.local", "role": "ADMIN"}"""), token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.displayName").value("Yeni Ad"));

		getMe().andExpect(jsonPath("$.data.displayName").value("Yeni Ad"))
				.andExpect(jsonPath("$.data.email").value(email))
				.andExpect(jsonPath("$.data.role").value("INVESTOR"));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "boş, ' '", "NUL karakterli, 'Ali\\u0000Can'" })
	@DisplayName("FR-AUTH-13 geçersiz ad 400 alır")
	void gecersizAd(String aciklama, String ad) throws Exception {
		mockMvc.perform(withToken(withBody(put("/api/v1/users/me"), """
				{"displayName": "%s"}""".formatted(ad)), token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("displayName")));
	}

	@Test
	@DisplayName("FR-AUTH-14 şifre değişince yeni şifre çalışır, eskisi 401 alır")
	void sifreDegistirme() throws Exception {
		changePassword(PASSWORD, "yeni-sifre-1")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true));

		mockMvc.perform(login(email, "yeni-sifre-1")).andExpect(status().isOk());
		mockMvc.perform(login(email, PASSWORD)).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("FR-AUTH-14 yanlış eski şifre 422 (1004), kısa yeni şifre 400 alır ve şifre değişmez")
	void sifreDegismez() throws Exception {
		changePassword("yanlis-sifre", "yeni-sifre-1")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.exception.code").value("1004"));
		changePassword(PASSWORD, "kisa")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("newPassword")));

		mockMvc.perform(login(email, PASSWORD)).andExpect(status().isOk());
	}

	private ResultActions getMe() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/users/me"), token));
	}

	private ResultActions changePassword(String oldPassword, String newPassword) throws Exception {
		return mockMvc.perform(withToken(withBody(put("/api/v1/users/me/password"), """
				{"oldPassword": "%s", "newPassword": "%s"}""".formatted(oldPassword, newPassword)), token));
	}
}
