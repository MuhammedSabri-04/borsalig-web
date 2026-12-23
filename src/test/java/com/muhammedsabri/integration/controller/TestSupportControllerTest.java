// P-6.8 – Test adresleri: fiyat ve saat, P-7.7 – bekleyen emirler, P-8.7 – ligi bitirme
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.scheduled.LeagueFinishJob;
import com.muhammedsabri.scheduled.OrderQueueJob;
import com.muhammedsabri.support.AuthIntegrationTest;

// En az yetkili rol olan İzleyici'yle çağrılır: bu adresler giriş ister ama yetki kodu istemez.
class TestSupportControllerTest extends AuthIntegrationTest {

	@Autowired
	private ObjectProvider<OrderQueueJob> orderQueueJob;
	@Autowired
	private ObjectProvider<LeagueFinishJob> leagueFinishJob;

	private String viewer;

	@BeforeEach
	void registerViewer() throws Exception {
		viewer = registerAs(RoleName.VIEWER);
	}

	@Test
	@DisplayName("NFR-TST-01 test fiyatı hemen değişir ve fiyat geçmişine yazılır")
	void fiyatAyarlama() throws Exception {
		Long id = addInstrument(addMarket("10:00", "18:00", true), addSector());
		String symbol = jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class, id);

		setPrice(symbol, "123.45").andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		mockMvc.perform(withToken(get("/api/v1/instruments/" + id), viewer))
				.andExpect(jsonPath("$.data.currentPrice").value(123.45));
		mockMvc.perform(withToken(get("/api/v1/instruments/" + id + "/prices"), viewer))
				.andExpect(jsonPath("$.data[*].price", contains(123.45)));
	}

	@Test
	@DisplayName("NFR-TST-01 olmayan sembol 404 alır")
	void olmayanSembol() throws Exception {
		setPrice("YOKBOYLE", "10").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Varlık bulunamadı"));
	}

	@ParameterizedTest(name = "price={0}")
	@CsvSource({ "0, 'Fiyat en az 0,0001 olabilir'", "abc, Geçersiz değer" })
	@DisplayName("NFR-TST-01 / NFR-API-05 geçersiz fiyat 400 ve price hatası alır")
	void gecersizFiyat(String fiyat, String mesaj) throws Exception {
		setPrice("THYAO", fiyat).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message", hasSize(1)))
				.andExpect(jsonPath("$.exception.message[0].field").value("price"))
				.andExpect(jsonPath("$.exception.message[0].message").value(mesaj));
	}

	@Test
	@DisplayName("NFR-TST-02 saat 09:00'a alınınca BIST kapalı, 10:00'a alınınca açıktır")
	void saatAyarlama() throws Exception {
		setClock("2026-12-21T09:00:00").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.now").value("2026-12-21T09:00:00"));
		assertBistOpen(false);

		setClock("2026-12-21T10:00:00").andExpect(status().isOk());
		assertBistOpen(true);
	}

	@Test
	@DisplayName("NFR-TST-02 now verilmezse gerçek saate dönülür, tarih olmayan now 400 alır")
	void gercekSaateDonus() throws Exception {
		setClock("dun").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("now"))
				.andExpect(jsonPath("$.exception.message[0].message").value("Geçersiz değer"));

		mockMvc.perform(withToken(post("/api/test/clock"), viewer)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.now").isString());

		assertThat(clock.instant()).isCloseTo(Instant.now(), within(1, ChronoUnit.MINUTES));
	}

	// Emirlerin gerçekten işlendiğini OrderQueueTest gösterir.
	@Test
	@DisplayName("NFR-TST-03 kuyruk test adresiyle işletilir, test profilinde kendiliğinden çalışan görev yoktur")
	void kuyrukAdresi() throws Exception {
		mockMvc.perform(withToken(post("/api/test/orders/process-pending"), viewer)).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true));
		assertThat(orderQueueJob.getIfAvailable()).isNull();
	}

	// Ligin gerçekten bittiğini LeagueFinishTest gösterir.
	@Test
	@DisplayName("FR-LGE-19 lig bitirme adresi vardır (olmayan ligde 404), test profilinde kendiliğinden çalışan görev yoktur")
	void ligBitirmeAdresi() throws Exception {
		mockMvc.perform(withToken(post("/api/test/leagues/999999/finish"), viewer)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Lig bulunamadı"));
		assertThat(leagueFinishJob.getIfAvailable()).isNull();
	}

	@Test
	@DisplayName("NFR-SEC-04 test adresleri giriş ister, tokensız 401 alır")
	void tokensiz() throws Exception {
		mockMvc.perform(post("/api/test/prices/THYAO").param("price", "1")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/test/clock")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/test/orders/process-pending")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/test/leagues/1/finish")).andExpect(status().isUnauthorized());
	}

	private void assertBistOpen(boolean open) throws Exception {
		mockMvc.perform(withToken(get("/api/v1/markets"), viewer)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[?(@.code=='BIST')].open", contains(open)));
	}

	private ResultActions setPrice(String symbol, String price) throws Exception {
		return mockMvc.perform(withToken(post("/api/test/prices/" + symbol).param("price", price), viewer));
	}

	private ResultActions setClock(String now) throws Exception {
		return mockMvc.perform(withToken(post("/api/test/clock").param("now", now), viewer));
	}
}
