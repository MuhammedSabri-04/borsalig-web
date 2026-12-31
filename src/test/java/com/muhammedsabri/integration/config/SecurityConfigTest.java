// P-2.2 – Actuator adresleri, P-5.10 – JWT zincirinin adres kuralları, P-6.8 – API belgesindeki piyasa adresleri, P-7.7 – portföy adresleri belgesi, P-8.7 – lig adresleri belgesi, P-9.6 – izleme listesi, alarm ve bildirim adresleri belgesi, P-10.6 – duyuru, yönetim ve rapor adresleri belgesi, P-11.4 – React'in sayfa adresleri, P-11.7 – emir listesinin status parametresi, P-13.9 – adlarda gereksinim numarası, P-9.7 – bildirim silme adresleri
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import com.muhammedsabri.config.SpaConfig;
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

	// Tarayıcı adres çubuğundan açılan sayfada Accept text/html olur.
	@ParameterizedTest(name = "Accept: {0}")
	@ValueSource(strings = { "text/html", "text/plain" })
	@DisplayName("NFR-API-02 JSON istemeyen istemci de tokensız 401 ve ApiError alır (500 değil)")
	void jsonIstemeyenIstemci(String accept) throws Exception {
		mockMvc.perform(get("/api/v1/orders").header(HttpHeaders.ACCEPT, accept))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1005"));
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

	// Noktalı adres dosya sayılır. Noktasız olan (/olmayan-adres) React'in sayfa adresidir, ona SpaConfig bakar.
	@Test
	@DisplayName("NFR-SEC-03 / NFR-API-08 /api dışındaki olmayan dosya girişsiz 401 değil 404 döner, mesajı Türkçedir")
	void apiDisindakiAdresAcik() throws Exception {
		mockMvc.perform(get("/olmayan.js"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.code").value("1001"))
				.andExpect(jsonPath("$.exception.message").value("Adres bulunamadı"));
	}

	// Test sırasında React derlenmiş olmayabilir (index.html yoktur, cevap 404 olur). Bu yüzden cevaba değil,
	// adrese hangi sınıfın baktığına bakılır.
	@Test
	@DisplayName("AC-11.4 / NFR-SEC-03 sayfa adresine tokensız da SpaConfig'in çözücüsü bakar")
	void sayfaAdresineSpaConfigBakar() throws Exception {
		Object handler = mockMvc.perform(get("/ligler/1")).andReturn().getHandler();

		assertThat(handler).isInstanceOf(ResourceHttpRequestHandler.class);
		assertThat(((ResourceHttpRequestHandler) handler).getResourceResolvers())
				.hasAtLeastOneElementOfType(SpaConfig.PageResolver.class);
	}

	// Hazır giriş ya da çıkış açık olsaydı POST yönlendirme (302) dönerdi, hazır form üretilseydi GET /login'de görünürdü.
	// Kapalıyken cevap React'in derlenmiş olup olmamasına göre değişir: GET 200 ya da 404, POST 405 ya da 404.
	@Test
	@DisplayName("NFR-SEC-03 Spring'in varsayılan giriş ve çıkış adresleri kapalıdır")
	void varsayilanGirisVeCikisYok() throws Exception {
		mockMvc.perform(get("/login")).andExpect(content().string(not(containsString("<form"))));
		mockMvc.perform(post("/login")).andExpect(status().is4xxClientError());
		mockMvc.perform(post("/logout")).andExpect(status().is4xxClientError());
	}

	@Test
	@DisplayName("NFR-SEC-06 başka siteden gelen istek için CORS izni verilmez")
	void corsKapali() throws Exception {
		mockMvc.perform(options("/api/v1/auth/login")
				.header(HttpHeaders.ORIGIN, "https://baska-site.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

	@Test
	@DisplayName("NFR-API-06 API belgesi girişsiz okunur ve kimlik adreslerinin hepsini içerir")
	void apiBelgesi() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("BorsaLig API"))
				.andExpect(jsonPath("$.servers[0].url").value("/"))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/auth/register")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/auth/login")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/auth/logout")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/users/me")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/users/me/password")))
				// @AuthenticationPrincipal istemcinin göndereceği bir parametre gibi görünmemeli.
				.andExpect(jsonPath("$.paths['/api/v1/users/me'].get.parameters").doesNotExist())
				.andExpect(content().string(not(containsString("passwordHash"))));
	}

	@Test
	@DisplayName("NFR-API-06 API belgesi piyasa, sektör, varlık ve simülatör adreslerini içerir, sorgu parametreleri tek tek görünür")
	void apiBelgesiPiyasa() throws Exception {
		ResultActions belge = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
		for (String path : List.of("/api/v1/markets", "/api/v1/sectors", "/api/v1/admin/markets",
				"/api/v1/admin/markets/{id}", "/api/v1/admin/sectors", "/api/v1/admin/sectors/{id}",
				"/api/v1/instruments", "/api/v1/instruments/{id}", "/api/v1/instruments/{id}/prices",
				"/api/v1/admin/instruments", "/api/v1/admin/instruments/{id}", "/api/v1/admin/simulator",
				"/api/v1/admin/simulator/pause", "/api/v1/admin/simulator/resume", "/api/v1/admin/market-events")) {
			belge.andExpect(jsonPath("$.paths", hasKey(path)));
		}
		// Giriş yapan kullanıcı token'dan gelir, belgede istemcinin göndereceği bir parametre gibi görünmemeli.
		belge.andExpect(jsonPath("$.paths['/api/v1/markets'].get.parameters").doesNotExist())
				.andExpect(jsonPath("$.paths['/api/v1/instruments'].get.parameters[*].name",
						containsInAnyOrder("market", "sector", "q", "includeInactive", "page", "size")))
				.andExpect(jsonPath("$.paths['/api/v1/instruments/{id}/prices'].get.parameters[*].name",
						containsInAnyOrder("id", "limit")));
	}

	@Test
	@DisplayName("NFR-API-06 API belgesi emir ve portföy adreslerini içerir")
	void apiBelgesiPortfoy() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/portfolios")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/portfolios/{id}")))
				.andExpect(jsonPath("$.paths", hasKey("/api/v1/portfolios/{id}/trades")))
				.andExpect(jsonPath("$.paths['/api/v1/portfolios/{id}/trades'].get.parameters[*].name",
						containsInAnyOrder("id", "page", "size")))
				.andExpect(jsonPath("$.paths['/api/v1/orders']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/orders/{id}/cancel']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/orders'].get.parameters[*].name",
						containsInAnyOrder("portfolioId", "status", "page", "size")));
	}

	@Test
	@DisplayName("NFR-API-06 API belgesi lig adreslerini içerir")
	void apiBelgesiLig() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/v1/leagues']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/join']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}/leave']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}/ranking']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues/{id}/members/{userId}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/leagues'].get.parameters[*].name",
						containsInAnyOrder("scope", "page", "size")));
	}

	@Test
	@DisplayName("NFR-API-06 API belgesi izleme listesi, alarm ve bildirim adreslerini içerir")
	void apiBelgesiIzlemeAlarmBildirim() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/v1/watchlists']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists/{id}']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists/{id}/items']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists/{id}/items/{instrumentId}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/watchlists'].get.parameters").doesNotExist())
				.andExpect(jsonPath("$.paths['/api/v1/alerts']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/alerts']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/alerts/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications/{id}/read']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications/read']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications/read-all']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/notifications/unread-count']", hasKey("get")));
	}

	@Test
	@DisplayName("NFR-API-06 / NFR-SEC-01 API belgesi duyuru, yönetim ve rapor adreslerini içerir, şifre hash'i geçmez")
	void apiBelgesiYonetim() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/v1/announcements']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/announcements']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/announcements/{id}']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/announcements/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users']", hasKey("post")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users/{id}']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users/{id}']", hasKey("delete")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users/{id}/role']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users/{id}/active']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/roles']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/permissions']", hasKey("get")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/roles/{id}/permissions']", hasKey("put")))
				.andExpect(jsonPath("$.paths['/api/v1/admin/reports']", hasKey("get")))
				.andExpect(content().string(not(containsString("passwordHash"))));
	}

	@Test
	@DisplayName("NFR-API-06 Swagger'da JWT ile Authorize edilir, kayıt ve giriş token istemez")
	void swaggerAuthorize() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
				.andExpect(jsonPath("$.security[0]", hasKey("bearerAuth")))
				.andExpect(jsonPath("$.paths['/api/v1/auth/register'].post.security").isEmpty())
				.andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.security").isEmpty())
				.andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.security").doesNotExist());
	}

	@Test
	@DisplayName("NFR-API-06 /swagger-ui girişsiz açılır")
	void swaggerArayuzu() throws Exception {
		mockMvc.perform(get("/swagger-ui")).andExpect(redirectedUrl("/swagger-ui/index.html"));
		mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
	}

}
