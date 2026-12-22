// P-2.2 – Actuator adresleri, P-5.10 – JWT zincirinin adres kuralları
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Pipeline'ın Deploy aşaması health ve info'yu giriş yapmadan okur. Bu test o iki adresin açık kaldığını ve
// /api altında sadece kayıt ile girişin tokensız çalıştığını korur.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@AutoConfigureMockMvc
@SpringBootTest(classes = BorsaligWebApplication.class, properties = "APP_COMMIT=abc123")
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private TestData testData;

	@Test
	@DisplayName("NFR-SEC-03 Actuator: health girişsiz açıktır, UP döner ve ayrıntı göstermez")
	void healthGirissizAcik() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.components").doesNotExist());
	}

	@Test
	@DisplayName("NFR-SEC-03 Actuator: info girişsiz açıktır ve APP_COMMIT değerini gösterir")
	void infoGirissizAcikVeCommitiGosterir() throws Exception {
		mockMvc.perform(get("/actuator/info"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.commit").value("abc123"));
	}

	@Test
	@DisplayName("NFR-SEC-03 diğer actuator adresleri girişsiz 401 döner")
	void digerActuatorAdresleriKapali() throws Exception {
		mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("NFR-SEC-03 / NFR-API-02 /api altındaki adres girişsiz 401 ve ApiError döner")
	void apiGirissizKapali() throws Exception {
		mockMvc.perform(get("/api/v1/orders"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.exception.code").value("1005"))
				.andExpect(jsonPath("$.exception.path").value("/api/v1/orders"))
				.andExpect(jsonPath("$.exception.message").isNotEmpty());
	}

	@ParameterizedTest(name = "POST {0}")
	@ValueSource(strings = { "/api/v1/auth/register", "/api/v1/auth/login" })
	@DisplayName("NFR-SEC-03 kayıt ve giriş tokensız çalışır")
	void kayitVeGirisAcik(String adres) throws Exception {
		// Boş istek kabul edilmez, ama reddeden güvenlik zinciri olmamalı.
		int durum = mockMvc.perform(post(adres)).andReturn().getResponse().getStatus();

		assertThat(durum).isNotIn(401, 403);
	}

	@Test
	@DisplayName("NFR-SEC-03 /auth altında başka hiçbir şey tokensız açık değildir")
	void authAltindaKalanKapali() throws Exception {
		mockMvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/auth/login")).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("FR-AUTH-08 geçerli token zincirden geçer, geçersiz token 401 döner")
	void tokenZincirdeOkunur() throws Exception {
		String token = jwtService.issue(testData.user()).token();

		// 404: istek güvenliği geçti, sadece böyle bir adres yok.
		mockMvc.perform(get("/api/v1/olmayan-adres").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/v1/olmayan-adres").header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1005"));
	}

	@Test
	@DisplayName("NFR-SEC-03 /api dışındaki adres girişsiz 401 dönmez")
	void apiDisindakiAdresAcik() throws Exception {
		mockMvc.perform(get("/olmayan-adres")).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("NFR-SEC-03 Spring'in varsayılan giriş ve çıkış adresleri kapalıdır")
	void varsayilanGirisVeCikisYok() throws Exception {
		mockMvc.perform(get("/login")).andExpect(status().isNotFound());
		mockMvc.perform(post("/logout")).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("NFR-SEC-06 başka siteden gelen istek için CORS izni verilmez")
	void corsKapali() throws Exception {
		mockMvc.perform(options("/api/v1/auth/login")
				.header(HttpHeaders.ORIGIN, "https://baska-site.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

}
