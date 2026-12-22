// P-6.8 – Piyasa ve sektör adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.AuthIntegrationTest;

class MarketControllerTest extends AuthIntegrationTest {

	private static final String MARKETS = "/api/v1/admin/markets";
	private static final String SECTORS = "/api/v1/admin/sectors";

	private String manager;

	@BeforeEach
	void registerManager() throws Exception {
		manager = registerAs(RoleName.MARKET_MANAGER);
	}

	@ParameterizedTest(name = "{0} → BIST {1}, CRYPTO {2}")
	@CsvSource({ "2026-12-21T09:59:59, false, true", "2026-12-21T10:00:00, true, true",
			"2026-12-21T18:00:00, false, true", "2026-12-26T12:00:00, false, true" })
	@DisplayName("FR-MKT-01 / FR-SIM-01 piyasa listesi her piyasanın o an açık olup olmadığını söyler")
	void acikKapali(LocalDateTime an, boolean bist, boolean crypto) throws Exception {
		clock.set(an);

		list(register(newEmail())).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[?(@.code=='BIST')].open", contains(bist)))
				.andExpect(jsonPath("$.data[?(@.code=='CRYPTO')].open", contains(crypto)));
	}

	@Test
	@DisplayName("FR-MKT-01 / NFR-API-08 piyasanın alanları seed'dekiyle aynıdır, saat ISO biçiminde, komisyon sayıdır")
	void piyasaAlanlari() throws Exception {
		list(register(newEmail())).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].id").isNumber())
				.andExpect(jsonPath("$.data[0].code").value("BIST"))
				.andExpect(jsonPath("$.data[0].name").value("Borsa İstanbul"))
				.andExpect(jsonPath("$.data[0].currency").value("TRY"))
				.andExpect(jsonPath("$.data[0].openTime").value("10:00:00"))
				.andExpect(jsonPath("$.data[0].closeTime").value("18:00:00"))
				.andExpect(jsonPath("$.data[0].commissionRate").value(0.002))
				.andExpect(jsonPath("$.data[0].weekendOpen").value(false))
				.andExpect(jsonPath("$.data[0].active").value(true))
				.andExpect(jsonPath("$.data[*].code", hasItems("BIST", "NASDAQ", "CRYPTO", "FX")));
	}

	@Test
	@DisplayName("FR-MKT-01 pasif piyasayı sadece MARKET_MANAGE yetkisi olan görür, orada da kapalı görünür")
	void pasifPiyasa() throws Exception {
		String code = newCode();
		// Saatleri gün boyu açık: kapalı görünmesinin tek nedeni pasif olması.
		send(post(MARKETS), marketJson(code, "00:00", "00:00", "0.0010", false)).andExpect(status().isOk());

		list(register(newEmail())).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].code", not(hasItem(code))));
		list(manager).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[?(@.code=='%s')].active", code).value(contains(false)))
				.andExpect(jsonPath("$.data[?(@.code=='%s')].open", code).value(contains(false)));
	}

	@Test
	@DisplayName("FR-MKT-06 piyasa eklenir ve düzenlenir, kendi kodunu koruyarak kaydedilebilir")
	void piyasaEklemeVeDuzenleme() throws Exception {
		String code = newCode();

		Long id = createMarket(code);
		send(put(MARKETS + "/" + id), marketJson(code, "09:30", "17:00", "0.0500", true))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(id))
				.andExpect(jsonPath("$.data.openTime").value("09:30:00"));

		list(manager).andExpect(jsonPath("$.data[?(@.code=='%s')].closeTime", code).value(contains("17:00:00")))
				.andExpect(jsonPath("$.data[?(@.code=='%s')].commissionRate", code).value(contains(0.05)));
	}

	@Test
	@DisplayName("FR-MKT-06 kayıtlı kod 409 alır, hem eklemede hem başka piyasayı düzenlerken")
	void kayitliKod() throws Exception {
		send(post(MARKETS), marketJson("BIST", "10:00", "18:00", "0.0020", true)).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.code").value("1003"))
				.andExpect(jsonPath("$.exception.message").value("Bu piyasa kodu kayıtlı"));

		Long id = createMarket(newCode());
		send(put(MARKETS + "/" + id), marketJson("BIST", "10:00", "18:00", "0.0020", true))
				.andExpect(status().isConflict());
	}

	@Test
	@DisplayName("FR-MKT-06 / NFR-API-05 geçersiz komisyon, ters saatler ve eksik alanlar 400 ve alan listesi alır")
	void gecersizPiyasa() throws Exception {
		String code = newCode();

		send(post(MARKETS), marketJson(code, "10:00", "18:00", "0.0501", true)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message[*].field", contains("commissionRate")));
		send(post(MARKETS), marketJson(code, "18:00", "10:00", "0.0020", true)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", contains("closeTime")))
				.andExpect(jsonPath("$.exception.message[0].message")
						.value("Kapanış saati açılış saatinden önce olamaz"));
		send(post(MARKETS), "{}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[*].field", containsInAnyOrder("code", "name", "currency",
						"openTime", "closeTime", "commissionRate", "weekendOpen", "active")));

		list(manager).andExpect(jsonPath("$.data[*].code", not(hasItem(code))));
	}

	@Test
	@DisplayName("FR-MKT-06 / FR-MKT-08 olmayan piyasa 404 alır")
	void olmayanPiyasa() throws Exception {
		send(put(MARKETS + "/999999"), marketJson(newCode(), "10:00", "18:00", "0.0020", true))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.code").value("1001"));
		mockMvc.perform(withToken(delete(MARKETS + "/999999"), manager)).andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("FR-MKT-08 varlığı olmayan piyasa silinir, ikinci silme 404 alır")
	void bosPiyasaSilinir() throws Exception {
		String code = newCode();
		Long id = createMarket(code);

		mockMvc.perform(withToken(delete(MARKETS + "/" + id), manager)).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true));

		mockMvc.perform(withToken(delete(MARKETS + "/" + id), manager)).andExpect(status().isNotFound());
		list(manager).andExpect(jsonPath("$.data[*].code", not(hasItem(code))));
	}

	@Test
	@DisplayName("FR-MKT-08 varlığı olan piyasa da, varlığı olmayıp bir ligde kullanılan piyasa da 422 alır ve kalır")
	void kullanilanPiyasaSilinemez() throws Exception {
		String varlikli = newCode();
		Long varlikliId = createMarket(varlikli);
		addInstrument(varlikliId, createSector("Sektör " + varlikli));

		String ligde = newCode();
		Long ligdeId = createMarket(ligde);
		Long leagueId = testData.league(testData.user()).getId();
		jdbcTemplate.update("INSERT INTO league_markets (league_id, market_id) VALUES (?, ?)", leagueId, ligdeId);

		for (Long id : new Long[] { varlikliId, ligdeId }) {
			mockMvc.perform(withToken(delete(MARKETS + "/" + id), manager))
					.andExpect(status().isUnprocessableEntity())
					.andExpect(jsonPath("$.exception.code").value("1004"));
		}
		list(manager).andExpect(jsonPath("$.data[*].code", hasItems(varlikli, ligde)));
	}

	@Test
	@DisplayName("FR-MKT-02 / FR-MKT-09 sektör eklenir, listelenir, düzenlenir ve silinir")
	void sektorYonetimi() throws Exception {
		String ad = "Sektör " + newCode();
		String yeniAd = "Yeni " + newCode();

		// Baştaki ve sondaki boşluk atılır, yoksa aynı görünen iki ad oluşabilirdi.
		Long id = createSector("  " + ad + " ");
		sectors().andExpect(jsonPath("$.data[?(@.id==%d)].name", id).value(contains(ad)))
				.andExpect(jsonPath("$.data[*].name", hasItems("Bankacılık", "Havacılık")));

		send(put(SECTORS + "/" + id), sectorJson(yeniAd)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.name").value(yeniAd));

		mockMvc.perform(withToken(delete(SECTORS + "/" + id), manager)).andExpect(status().isOk());
		sectors().andExpect(jsonPath("$.data[?(@.id==%d)]", id).value(empty()));
		mockMvc.perform(withToken(delete(SECTORS + "/" + id), manager)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Sektör bulunamadı"));
	}

	@Test
	@DisplayName("FR-MKT-09 kayıtlı sektör adı 409, varlığı olan sektörü silmek 422 alır")
	void sektorKurallari() throws Exception {
		send(post(SECTORS), sectorJson(" Bankacılık ")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.exception.message").value("Bu sektör kayıtlı"));

		String ad = "Sektör " + newCode();
		Long sectorId = createSector(ad);
		send(put(SECTORS + "/" + sectorId), sectorJson("Bankacılık")).andExpect(status().isConflict());

		addInstrument(createMarket(newCode()), sectorId);
		mockMvc.perform(withToken(delete(SECTORS + "/" + sectorId), manager))
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.exception.message").value("Varlığı olan sektör silinemez"));
		sectors().andExpect(jsonPath("$.data[*].name", hasItem(ad)));
	}

	private ResultActions list(String token) throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/markets"), token));
	}

	private ResultActions sectors() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/sectors"), manager)).andExpect(status().isOk());
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
		return mockMvc.perform(withToken(withBody(request, json), manager));
	}

	private Long createMarket(String code) throws Exception {
		return createdId(send(post(MARKETS), marketJson(code, "10:00", "18:00", "0.0020", true)));
	}

	private Long createSector(String name) throws Exception {
		return createdId(send(post(SECTORS), sectorJson(name)));
	}

	private static Long createdId(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
		return ((Number) JsonPath.read(body, "$.data.id")).longValue();
	}

	private static String marketJson(String code, String open, String close, String commission, boolean active) {
		return """
				{"code": "%s", "name": "Deneme Piyasası", "currency": "TRY", "openTime": "%s", "closeTime": "%s",
				 "commissionRate": %s, "weekendOpen": true, "active": %s}"""
				.formatted(code, open, close, commission, active);
	}

	private static String sectorJson(String name) {
		return """
				{"name": "%s"}""".formatted(name);
	}
}
