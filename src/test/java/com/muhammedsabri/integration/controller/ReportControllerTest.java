// P-10.6 – Özet rapor adresi (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

// Rapor bütün veritabanını sayar. Her test, işlemlerini başka hiçbir testin kullanmadığı bir günde yapar.
class ReportControllerTest extends TradingIntegrationTest {

	private static final LocalDateTime EXAMPLE_DAY = LocalDateTime.of(2027, 3, 1, 11, 0);
	private static final LocalDateTime LAST_SECOND = LocalDateTime.of(2027, 3, 8, 23, 59, 59);
	private static final LocalDateTime COUNT_DAY = LocalDateTime.of(2027, 3, 15, 11, 0);

	@Test
	@DisplayName("FR-RPT-01 / FR-RPT-02 / FR-RPT-03 gereksinimdeki örnek; reddedilen, bekleyen ve iptal edilen emir sayılmaz")
	void ornek() throws Exception {
		clock.set(EXAMPLE_DAY);
		Investor ali = investor("100000.00");
		String manager = registerAs(RoleName.MARKET_MANAGER);
		Long bist = instrument("A", "00:00", "00:00");
		Long crypto = instrument("B", "00:00", "00:00");
		Long closed = instrument("C", "12:00", "18:00");
		setPrice(crypto, "2000");

		order(ali, OrderSide.BUY, bist, 10).andExpect(status().isOk());
		setPrice(bist, "110");
		order(ali, OrderSide.BUY, bist, 5).andExpect(status().isOk());
		order(ali, OrderSide.BUY, crypto, 1).andExpect(status().isOk());
		order(ali, OrderSide.SELL, crypto, 9).andExpect(status().isUnprocessableContent());
		order(ali, OrderSide.BUY, closed, 1).andExpect(jsonPath("$.data.status").value("PENDING"));
		cancel(ali, orderId(order(ali, OrderSide.BUY, closed, 1))).andExpect(status().isOk());

		report(manager).andExpect(jsonPath("$.data.todayTradeCount").value(3))
				.andExpect(jsonPath("$.data.todayVolume").value(3550.0))
				.andExpect(jsonPath("$.data.topInstruments[*].symbol", contains(symbol(bist), symbol(crypto))))
				.andExpect(jsonPath("$.data.topInstruments[*].tradeCount", contains(2, 1)))
				.andExpect(jsonPath("$.data.volumeByMarket[*].marketCode", contains(marketCode(bist), marketCode(crypto))))
				.andExpect(jsonPath("$.data.volumeByMarket[*].volume", contains(1550.0, 2000.0)));
	}

	@Test
	@DisplayName("FR-RPT-02 23:59:59'daki işlem o güne, 00:00:00'daki ertesi güne yazılır")
	void gunSiniri() throws Exception {
		clock.set(LAST_SECOND);
		Investor ali = investor("100000.00");
		String admin = registerAs(RoleName.ADMIN);
		Long instrumentId = instrument("A", "00:00", "00:00");
		order(ali, OrderSide.BUY, instrumentId, 10).andExpect(status().isOk());
		clock.set(LAST_SECOND.plusSeconds(1));
		order(ali, OrderSide.BUY, instrumentId, 5).andExpect(status().isOk());

		report(admin).andExpect(jsonPath("$.data.todayTradeCount").value(1))
				.andExpect(jsonPath("$.data.todayVolume").value(500.0));
		clock.set(LAST_SECOND);
		report(admin).andExpect(jsonPath("$.data.todayTradeCount").value(1))
				.andExpect(jsonPath("$.data.todayVolume").value(1000.0));
	}

	@Test
	@DisplayName("FR-RPT-02 sadece aktif kullanıcılar ve süren ligler sayılır, işlem olmayan günde hacim 0")
	void sayilar() throws Exception {
		clock.set(COUNT_DAY);
		String admin = registerAs(RoleName.ADMIN);
		int users = read(admin, "userCount");
		int leagues = read(admin, "activeLeagueCount");

		Investor owner = investor("100.00");
		Investor passive = investor("100.00");
		assertThat(read(admin, "userCount")).isEqualTo(users + 2);
		jdbcTemplate.update("UPDATE users SET active = false WHERE id = ?", passive.userId());
		assertThat(read(admin, "userCount")).isEqualTo(users + 1);

		addLeague(owner, COUNT_DAY.plusSeconds(1), COUNT_DAY.plusDays(1));
		addLeague(owner, COUNT_DAY.minusDays(1), COUNT_DAY);
		Long finishedEarly = addLeague(owner, COUNT_DAY.minusDays(1), COUNT_DAY.plusDays(1));
		jdbcTemplate.update("UPDATE leagues SET status = 'FINISHED' WHERE id = ?", finishedEarly);
		assertThat(read(admin, "activeLeagueCount")).isEqualTo(leagues);
		addLeague(owner, COUNT_DAY, COUNT_DAY.plusSeconds(1));
		assertThat(read(admin, "activeLeagueCount")).isEqualTo(leagues + 1);

		report(admin).andExpect(jsonPath("$.data.todayTradeCount").value(0))
				.andExpect(jsonPath("$.data.todayVolume").value(0.0))
				.andExpect(jsonPath("$.data.topInstruments").isEmpty())
				.andExpect(jsonPath("$.data.volumeByMarket").isEmpty());
	}

	// ---- Yardımcılar ----

	// Ön ek, piyasa kodlarının ve sembollerin alfabetik sırasını belirler.
	private Long instrument(String prefix, String open, String close) {
		Long marketId = addMarket(open, close, true);
		Long instrumentId = addInstrument(marketId, addSector());
		jdbcTemplate.update("UPDATE markets SET code = ? || code WHERE id = ?", prefix, marketId);
		jdbcTemplate.update("UPDATE instruments SET symbol = ? || symbol WHERE id = ?", prefix, instrumentId);
		return instrumentId;
	}

	private String symbol(Long instrumentId) {
		return jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class, instrumentId);
	}

	private String marketCode(Long instrumentId) {
		return jdbcTemplate.queryForObject(
				"SELECT m.code FROM markets m JOIN instruments i ON i.market_id = m.id WHERE i.id = ?", String.class,
				instrumentId);
	}

	private ResultActions report(String token) throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/admin/reports"), token)).andExpect(status().isOk());
	}

	private int read(String token, String field) throws Exception {
		return JsonPath.<Integer>read(report(token).andReturn().getResponse().getContentAsString(), "$.data." + field);
	}
}
