// P-5.10 – Kimlik doğrulama integration testlerinin ortak hazırlığı
package com.muhammedsabri.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.starter.BorsaligWebApplication;

// Alt sınıflar aynı context'i ve aynı PostgreSQL container'ını paylaşır.
// @Transactional YOK: testin açtığı transaction, filtredeki LazyInitializationException'ı gizlerdi.
// Bu yüzden veriler kalıcıdır; her test kendi e-postasını üretir.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, AuthIntegrationTest.ClockConfig.class, PermissionProbeController.class })
@AutoConfigureMockMvc
@SpringBootTest(classes = BorsaligWebApplication.class)
public abstract class AuthIntegrationTest {

	// FR-AUTH-05'in örneği: giriş 21 Ara 10:00 → token 22 Ara 10:00'da biter.
	protected static final LocalDateTime LOGIN = LocalDateTime.of(2026, 12, 21, 10, 0);
	protected static final LocalDateTime EXPIRY = LocalDateTime.of(2026, 12, 22, 10, 0);

	protected static final String PASSWORD = "dogru-sifre";

	private static final AtomicInteger SEQ = new AtomicInteger();

	@Autowired
	protected MockMvc mockMvc;
	@Autowired
	protected JdbcTemplate jdbcTemplate;
	@Autowired
	protected MutableClock clock;

	@BeforeEach
	void resetClock() {
		clock.set(LOGIN);
	}

	protected static String newEmail() {
		return "auth" + SEQ.incrementAndGet() + "@test.local";
	}

	// Yeni bir yatırımcı kaydeder ve token'ını döner.
	protected String register(String email) throws Exception {
		String body = mockMvc.perform(withBody(post("/api/v1/auth/register"), """
				{"email": "%s", "password": "%s", "displayName": "Ali"}""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(body, "$.data.token");
	}

	protected static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String json) {
		return request.contentType(MediaType.APPLICATION_JSON).content(json);
	}

	protected static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	protected static MockHttpServletRequestBuilder login(String email, String password) {
		return withBody(post("/api/v1/auth/login"), """
				{"email": "%s", "password": "%s"}""".formatted(email, password));
	}

	@TestConfiguration
	static class ClockConfig {

		// AppConfig'teki gerçek saatin yerine geçer.
		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock();
		}
	}
}
