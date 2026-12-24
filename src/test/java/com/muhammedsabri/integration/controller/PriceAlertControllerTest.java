// P-9.6 – Fiyat alarmı adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.support.TradingIntegrationTest;

class PriceAlertControllerTest extends TradingIntegrationTest {

	private static final String ALERTS = "/api/v1/alerts";

	private Investor ali;
	private Investor veli;
	private Long marketId;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
		marketId = addMarket("00:00", "00:00", true);
		instrumentId = addInstrument(marketId, addSector());
	}

	// ---- Kurma ----

	@Test
	@DisplayName("FR-ALR-01 alarm aktif kurulur, cevapta varlık, koşul, hedef ve kurulma zamanı döner")
	void kurma() throws Exception {
		create(ali, alertJson(instrumentId, "BELOW", "90.1234")).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.id").isNumber())
				.andExpect(jsonPath("$.data.instrumentId").value(instrumentId))
				.andExpect(jsonPath("$.data.symbol").value(jdbcTemplate.queryForObject(
						"SELECT symbol FROM instruments WHERE id = ?", String.class, instrumentId)))
				.andExpect(jsonPath("$.data.name").value("Deneme Varlığı"))
				.andExpect(jsonPath("$.data.condition").value("BELOW"))
				.andExpect(jsonPath("$.data.targetPrice").value(90.1234))
				.andExpect(jsonPath("$.data.active").value(true))
				.andExpect(jsonPath("$.data.createdAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.triggeredAt").isEmpty());

		assertThat(count("price_alerts", "user_id = ? AND active AND triggered_at IS NULL", ali.userId())).isEqualTo(1);
	}

	@ParameterizedTest(name = "hedef {0}")
	@ValueSource(strings = { "0", "-1", "110.12345", "null", "10000000000" })
	@DisplayName("FR-ALR-01 / NFR-API-05 0, negatif, 5 ondalıklı, boş ve çok büyük hedef fiyat 400 alır")
	void gecersizHedef(String target) throws Exception {
		create(ali, alertJson(instrumentId, "ABOVE", target)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message[0].field").value("targetPrice"));
		assertNoAlert();
	}

	@Test
	@DisplayName("FR-ALR-01 / NFR-API-05 bilinmeyen koşul ve boş alanlar 400 alır")
	void gecersizKosul() throws Exception {
		create(ali, alertJson(instrumentId, "EQUAL", "110")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"));
		create(ali, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.exception.message", hasSize(3)));
		assertNoAlert();
	}

	@Test
	@DisplayName("FR-ALR-01 olmayan varlığa alarm 404")
	void olmayanVarlik() throws Exception {
		create(ali, alertJson(-1L, "ABOVE", "110")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Varlık bulunamadı"));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "instruments", "markets" })
	@DisplayName("FR-ALR-01 / S15 pasif varlığa ve pasif piyasadaki varlığa alarm 422")
	void pasifVarlik(String table) throws Exception {
		jdbcTemplate.update("UPDATE " + table + " SET active = false WHERE id = ?",
				table.equals("markets") ? marketId : instrumentId);

		create(ali, alertJson(instrumentId, "ABOVE", "110")).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.code").value("1004"))
				.andExpect(jsonPath("$.exception.message").value("Bu varlık pasif, alarm kurulamaz"));
		assertNoAlert();
	}

	// ---- Listeleme ve silme ----

	@Test
	@DisplayName("FR-ALR-06 / FR-ALR-08 / NFR-API-04 alarmlar sayfalı, yeniden eskiye ve sadece sahibine görünür")
	void listeleme() throws Exception {
		Long first = add(ali, "110");
		Long second = add(ali, "120");
		clock.set(LOGIN.minusMinutes(5));
		Long older = add(ali, "130");
		clock.set(LOGIN);
		add(veli, "140");
		jdbcTemplate.update("UPDATE price_alerts SET active = false, triggered_at = ? WHERE id = ?", LOGIN, first);

		list(ali, "").andExpect(jsonPath("$.data.totalElements").value(3))
				.andExpect(jsonPath("$.data.content[*].id",
						contains(second.intValue(), first.intValue(), older.intValue())))
				.andExpect(jsonPath("$.data.content[*].active", contains(true, false, true)))
				.andExpect(jsonPath("$.data.content[1].triggeredAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.content[1].instrumentId").value(instrumentId));
		list(ali, "?page=1&size=2").andExpect(jsonPath("$.data.totalPages").value(2))
				.andExpect(jsonPath("$.data.content[*].id", contains(older.intValue())));
	}

	@Test
	@DisplayName("FR-ALR-07 sahibi alarmı siler, ikinci silme 404 alır")
	void silme() throws Exception {
		Long alertId = add(ali, "110");

		remove(ali, alertId).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));
		assertNoAlert();
		remove(ali, alertId).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Alarm bulunamadı"));
	}

	@Test
	@DisplayName("FR-ALR-08 / INV-07 başkasının alarmını silme isteği 403 alır, alarm durur")
	void baskasininAlarmi() throws Exception {
		Long alertId = add(ali, "110");

		remove(veli, alertId).andExpect(status().isForbidden()).andExpect(jsonPath("$.exception.code").value("1006"));

		assertThat(count("price_alerts", "id = ? AND active", alertId)).isEqualTo(1);
	}

	// ---- Yardımcılar ----

	private Long add(Investor user, String target) throws Exception {
		return orderId(create(user, alertJson(instrumentId, "ABOVE", target)).andExpect(status().isOk()));
	}

	private ResultActions create(Investor user, String json) throws Exception {
		return mockMvc.perform(withToken(withBody(post(ALERTS), json), user.token()));
	}

	private ResultActions list(Investor user, String query) throws Exception {
		return mockMvc.perform(withToken(get(ALERTS + query), user.token())).andExpect(status().isOk());
	}

	private ResultActions remove(Investor user, Long alertId) throws Exception {
		return mockMvc.perform(withToken(delete(ALERTS + "/" + alertId), user.token()));
	}

	private void assertNoAlert() {
		assertThat(count("price_alerts", "user_id = ?", ali.userId())).isZero();
	}

	private static String alertJson(Long instrumentId, String condition, String target) {
		return """
				{"instrumentId": %d, "condition": "%s", "targetPrice": %s}""".formatted(instrumentId, condition, target);
	}
}
