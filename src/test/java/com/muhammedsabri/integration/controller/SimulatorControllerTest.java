// P-6.8 – Simülatör ve piyasa olayı adresleri (API üzerinden, gerçek PostgreSQL ile), P-7.7 – sayı olarak yazılan enum
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.scheduled.PriceSimulatorJob;
import com.muhammedsabri.service.ISimulatorService;
import com.muhammedsabri.support.AuthIntegrationTest;

class SimulatorControllerTest extends AuthIntegrationTest {

	private static final String SIMULATOR = "/api/v1/admin/simulator";
	private static final String EVENTS = "/api/v1/admin/market-events";

	@Autowired
	private ISimulatorService simulatorService;
	@Autowired
	private ObjectProvider<PriceSimulatorJob> job;

	private String manager;
	private Long sectorId;

	@BeforeEach
	void setUp() throws Exception {
		manager = registerAs(RoleName.MARKET_MANAGER);
		sectorId = addSector();
	}

	// Durum bellekte ve ortaktır: test profilindeki başlangıç değerine (durmuş) geri alınır.
	@AfterEach
	void restoreState() {
		simulatorService.pause();
	}

	@Test
	@DisplayName("FR-SIM-07 test profilinde simülatör görevi oluşmaz, simülatör durmuş görünür")
	void testProfilindeGorevYok() throws Exception {
		assertThat(job.getIfAvailable()).isNull();

		mockMvc.perform(withToken(get(SIMULATOR), manager)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.running").value(false));
	}

	@Test
	@DisplayName("FR-SIM-09 / FR-SIM-10 başlatma ve durdurma art arda iki kez çağrılınca da 200, durum buna göre değişir")
	void durdurmaVeBaslatma() throws Exception {
		for (String istek : List.of("/resume", "/resume", "/pause", "/pause")) {
			boolean calisiyor = istek.equals("/resume");
			mockMvc.perform(withToken(post(SIMULATOR + istek), manager)).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.running").value(calisiyor));
			mockMvc.perform(withToken(get(SIMULATOR), manager)).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.running").value(calisiyor))
					.andExpect(jsonPath("$.data.intervalSeconds").value(5));
		}
	}

	// Saat pazartesi 10:00: ikinci piyasa 11:00'de açılır, yani kapalıdır.
	@Test
	@DisplayName("FR-SIM-08 sektöre −%5 olayı aktif varlıkları 95'e indirir ve geçmişe yazar, piyasası kapalı olanı da")
	void sektorOlayi() throws Exception {
		Long acikta = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		Long kapalida = addInstrument(addMarket("11:00", "18:00", true), sectorId);
		Long pasif = addInstrument(addMarket("00:00", "00:00", true), sectorId);
		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", pasif);
		Long baskaSektorde = addInstrument(addMarket("00:00", "00:00", true), addSector());

		event("SECTOR", sectorId, "-5").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.affectedInstruments").value(2));

		for (Long id : List.of(acikta, kapalida)) {
			assertThat(price(id)).isEqualByComparingTo("95.0000");
			mockMvc.perform(withToken(get("/api/v1/instruments/" + id + "/prices"), manager))
					.andExpect(jsonPath("$.data[*].price", contains(95.0)))
					.andExpect(jsonPath("$.data[0].recordedAt").value("2026-12-21T10:00:00"));
		}
		assertThat(price(pasif)).isEqualByComparingTo("100.0000");
		assertThat(price(baskaSektorde)).isEqualByComparingTo("100.0000");
	}

	@Test
	@DisplayName("FR-SIM-08 piyasaya +%10 olayı sadece o piyasanın varlıklarını değiştirir")
	void piyasaOlayi() throws Exception {
		Long marketId = addMarket("00:00", "00:00", true);
		Long hedefte = addInstrument(marketId, sectorId);
		Long baskaPiyasada = addInstrument(addMarket("00:00", "00:00", true), sectorId);

		event("MARKET", marketId, "10").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.affectedInstruments").value(1));

		assertThat(price(hedefte)).isEqualByComparingTo("110.0000");
		assertThat(price(baskaPiyasada)).isEqualByComparingTo("100.0000");
	}

	@ParameterizedTest(name = "%{0}")
	@ValueSource(strings = { "0", "50.01", "-50.01" })
	@DisplayName("FR-SIM-08 / NFR-API-05 yüzde 0 veya ±50 dışındaysa 400, fiyat değişmez")
	void gecersizYuzde(String yuzde) throws Exception {
		Long id = addInstrument(addMarket("00:00", "00:00", true), sectorId);

		event("SECTOR", sectorId, yuzde).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message[*].field", contains("percent")));

		assertThat(price(id)).isEqualByComparingTo("100.0000");
	}

	@Test
	@DisplayName("FR-SIM-08 eksik alanlar 400, olmayan piyasa ve sektör 404 alır")
	void eksikAlanVeOlmayanHedef() throws Exception {
		mockMvc.perform(withToken(withBody(post(EVENTS), "{}"), manager)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field",
						containsInAnyOrder("targetType", "targetId", "percent")));
		event("MARKET", 999999L, "-5").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Piyasa bulunamadı"));
		event("SECTOR", 999999L, "-5").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Sektör bulunamadı"));
	}

	// Ayar olmasa Jackson 1'i enum'un sırası sayar ve SECTOR olarak kabul ederdi (application.yml, P-7.1).
	@Test
	@DisplayName("FR-SIM-08 / NFR-API-08 sayı olarak yazılan hedef türü 400 alır, fiyat değişmez")
	void sayiOlarakHedefTuru() throws Exception {
		Long id = addInstrument(addMarket("00:00", "00:00", true), sectorId);

		mockMvc.perform(withToken(withBody(post(EVENTS), """
				{"targetType": 1, "targetId": %d, "percent": -5}""".formatted(sectorId)), manager))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"));

		assertThat(price(id)).isEqualByComparingTo("100.0000");
	}

	private ResultActions event(String type, Long id, String percent) throws Exception {
		return mockMvc.perform(withToken(withBody(post(EVENTS), """
				{"targetType": "%s", "targetId": %d, "percent": %s}""".formatted(type, id, percent)), manager));
	}

	private BigDecimal price(Long instrumentId) {
		return jdbcTemplate.queryForObject("SELECT current_price FROM instruments WHERE id = ?", BigDecimal.class,
				instrumentId);
	}
}
