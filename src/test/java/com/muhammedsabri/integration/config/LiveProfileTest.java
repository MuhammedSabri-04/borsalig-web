// P-6.8 – Uygulamanın canlıdaki (profilsiz) ayarla davranışı
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.config.MutableClock;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.scheduled.PriceSimulatorJob;
import com.muhammedsabri.service.ISimulatorService;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Profil bilerek YOK. Canlı veritabanına bağlanmaz: adresi @ServiceConnection verir, DB_URL okunmaz.
// @DirtiesContext: context testten sonra kapanır, yoksa simülatör diğer testler boyunca çalışmaya devam ederdi.
@Tag("integration")
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest(classes = BorsaligWebApplication.class, properties = {
		"jwt.secret=${random.uuid}${random.uuid}", "simulator.interval-seconds=1" })
@DirtiesContext
class LiveProfileTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectProvider<PriceSimulatorJob> job;
	@Autowired
	private ObjectProvider<MutableClock> testClock;
	@Autowired
	private ISimulatorService simulatorService;
	@Autowired
	private InstrumentRepository instrumentRepository;

	// Token'ın geçerli olduğu /users/me ile gösterilir: 404'ün nedeni giriş değil, adresin hiç olmamasıdır.
	@Test
	@DisplayName("NFR-SEC-04 canlı ayarda test adresleri geçerli token'la bile 404 döner, test saati yoktur")
	void testAdresleriYok() throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "canli@test.local", "password": "dogru-sifre", "displayName": "Ali"}"""))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		String token = JsonPath.read(body, "$.data.token");

		mockMvc.perform(withToken(get("/api/v1/users/me"), token)).andExpect(status().isOk());
		mockMvc.perform(withToken(post("/api/test/prices/THYAO?price=1"), token)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Adres bulunamadı"));
		mockMvc.perform(withToken(post("/api/test/clock"), token)).andExpect(status().isNotFound());
		assertThat(testClock.getIfAvailable()).isNull();
	}

	@Test
	@DisplayName("FR-SIM-07 / FR-SIM-10 canlı ayarda simülatör görevi vardır ve çalışır durumdadır")
	void simulatorAcik() {
		assertThat(job.getIfAvailable()).isNotNull();
		assertThat(simulatorService.status().running()).isTrue();
	}

	// Kripto piyasası her an açıktır, sonuç testin çalıştığı saate bağlı değildir.
	// @EnableScheduling unutulsa görev bean'i yine oluşur ama hiç çalışmaz: onu bu test yakalar.
	@Test
	@DisplayName("FR-SIM-02 canlı ayarda BTC'nin fiyatı kendiliğinden değişir")
	void fiyatKendiligindenDegisir() {
		BigDecimal ilk = btcPrice();

		await().atMost(Duration.ofSeconds(10)).until(() -> btcPrice().compareTo(ilk) != 0);
	}

	private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	private BigDecimal btcPrice() {
		return instrumentRepository.findBySymbol("BTC").orElseThrow().getCurrentPrice();
	}
}
