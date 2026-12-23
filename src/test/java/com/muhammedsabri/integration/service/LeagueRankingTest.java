// P-8.7 – Lig sıralaması (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Başlangıç bakiyesi 50.000 olan ligi Veli kurar (10:00), Ali beş dakika sonra katılır. Lig 11:00'de başlar.
// Varlığın fiyatı 100, piyasa hep açık.
class LeagueRankingTest extends TradingIntegrationTest {

	private static final LocalDateTime START = LOGIN.plusHours(1);

	@Autowired
	private IOrderService orderService;

	private Investor ali;
	private Investor veli;
	private Long leagueId;
	private Long aliPortfolio;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
		Long marketId = addMarket("00:00", "00:00", true);
		instrumentId = addInstrument(marketId, addSector());
		leagueId = createLeague(veli, START, START.plusHours(5),
				jdbcTemplate.queryForObject("SELECT code FROM markets WHERE id = ?", String.class, marketId));
		clock.set(LOGIN.plusMinutes(5));
		join(ali, inviteCode(leagueId)).andExpect(status().isOk());
		aliPortfolio = leaguePortfolio(ali, leagueId);
	}

	@Test
	@DisplayName("FR-LGE-14 / INV-04 / INV-07 başlamamış ligde herkes 50.000'dedir, sıra katılma zamanına göredir")
	void baslamamisLig() throws Exception {
		ranking(ali).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].rank", contains(1, 2)))
				.andExpect(jsonPath("$.data[*].userId", contains(veli.userId().intValue(), ali.userId().intValue())))
				.andExpect(jsonPath("$.data[*].totalValue", contains(50000.0, 50000.0)))
				.andExpect(jsonPath("$.data[*].profitLoss", contains(0.0, 0.0)))
				.andExpect(jsonPath("$.data[*].joinedAt", contains("2026-12-21T10:00:00", "2026-12-21T10:05:00")))
				.andExpect(jsonPath("$.data[0].displayName").value("Ali"))
				// Altı alan, başka bir şey yok: portföy id'si ve e-posta sızmaz.
				.andExpect(jsonPath("$.data[0]", aMapWithSize(6)));
	}

	// Ali 100 adet @100 alır: tutar 10.000, komisyon 20, nakit 39.980.
	// Fiyat 100 → 49.980 (2.), 100,20 → 50.000 (eşit, önce katılan Veli önde), 101,20 → 50.100 (1.).
	@Test
	@DisplayName("FR-LGE-13 / FR-LGE-12 / INV-05 fiyat değişince sıralama değişir, eşitlikte önce katılan öndedir")
	void fiyatDegisince() throws Exception {
		clock.set(START);
		order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 100).andExpect(status().isOk());

		assertRanking(veli, "50000.00", ali, "49980.00");
		setPrice(instrumentId, "100.20");
		assertRanking(veli, "50000.00", ali, "50000.00");
		setPrice(instrumentId, "101.20");
		assertRanking(ali, "50100.00", veli, "50000.00");
		ranking(ali).andExpect(jsonPath("$.data[0].profitLoss").value(100.0));
	}

	// Kesirli fiyat: 33,3333 × 7 = 233,3331 → 233,33. İki ekran farklı yuvarlasaydı kuruş farkı çıkardı.
	@Test
	@DisplayName("INV-03 / INV-05 sıralamadaki toplam değer, bekleyen emri de olan üyenin portföyündekiyle aynıdır")
	void portfoyleAyni() throws Exception {
		clock.set(START);
		order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 7).andExpect(status().isOk());
		setPrice(instrumentId, "33.3333");
		jdbcTemplate.update("UPDATE markets SET open_time = '13:00', close_time = '18:00' WHERE id = "
				+ "(SELECT market_id FROM instruments WHERE id = ?)", instrumentId);
		order(ali, aliPortfolio, OrderSide.BUY, instrumentId, 3).andExpect(status().isOk());
		assertThat(reservedCash(aliPortfolio)).isPositive();

		Object portfolioValue = JsonPath.read(body(mockMvc.perform(
				withToken(get("/api/v1/portfolios/" + aliPortfolio), ali.token()))), "$.data.totalValue");
		// 50.000 − 700 − komisyon 1,40 + 233,33 = 49.531,93
		assertThat(portfolioValue).isEqualTo(49531.93);
		ranking(veli).andExpect(jsonPath("$.data[1].totalValue").value(portfolioValue));
	}

	@Test
	@DisplayName("FR-LGE-23 / INV-05 süren ligden ayrılan üye sıralamada yer almaz, sıra numaralarında boşluk kalmaz")
	void ayrilanUye() throws Exception {
		Investor can = investor("100.00");
		join(can, inviteCode(leagueId)).andExpect(status().isOk());
		clock.set(START);
		leave(ali, leagueId).andExpect(status().isOk());

		assertRanking(veli, "50000.00", can, "50000.00");
	}

	@Test
	@DisplayName("FR-LGE-12 olmayan ligin sıralaması 404 alır")
	void olmayanLig() throws Exception {
		leagueId = 999_999L;
		ranking(ali).andExpect(status().isNotFound());
	}

	// İstek nakitleri okur, kilitli holdings tablosunda bekler. O sırada Ali'nin alımı commit edilir (100 adet @100).
	// Eski nakit (50.000) yeni pozisyonla (10.000) toplansaydı Ali 60.000 ile 1. görünürdü.
	@Test
	@DisplayName("INV-03 / INV-05 sıralama okunurken gerçekleşen alım toplam değeri bozmaz")
	void okunurkenAlim() throws Exception {
		clock.set(START);

		late(() -> {
			jdbcTemplate.execute("LOCK TABLE holdings IN ACCESS EXCLUSIVE MODE");
			orderService.createOrder(ali.userId(), new DtoOrderIU(aliPortfolio, instrumentId, OrderSide.BUY,
					OrderType.MARKET, BigDecimal.valueOf(100)));
		}, () -> ranking(veli)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].totalValue", contains(50000.0, 50000.0)));

		assertRanking(veli, "50000.00", ali, "49980.00");
	}

	// ---- Yardımcılar ----

	private ResultActions ranking(Investor user) throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/leagues/" + leagueId + "/ranking"), user.token()));
	}

	private void assertRanking(Investor first, String firstValue, Investor second, String secondValue) throws Exception {
		ranking(ali).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].rank", contains(1, 2)))
				.andExpect(jsonPath("$.data[*].userId", contains(first.userId().intValue(), second.userId().intValue())))
				.andExpect(jsonPath("$.data[*].totalValue",
						contains(Double.valueOf(firstValue), Double.valueOf(secondValue))));
	}

	private static String body(ResultActions response) throws Exception {
		return response.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}
}
