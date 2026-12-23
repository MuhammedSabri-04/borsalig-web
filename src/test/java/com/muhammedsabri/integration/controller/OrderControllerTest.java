// P-7.7 – Emir verme (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.support.TradingIntegrationTest;

class OrderControllerTest extends TradingIntegrationTest {

	private static final String NO_CASH = "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor";
	private static final String NO_QUANTITY = "Yetersiz adet: elinizde satılabilir bu kadar adet yok";

	private Investor ali;
	private Long marketId;
	private Long instrumentId;

	// Piyasa gün boyu açık, fiyat 100, komisyon oranı 0,002.
	@BeforeEach
	void setUp() throws Exception {
		ali = investor("10000.00");
		marketId = addMarket("00:00", "00:00", true);
		instrumentId = addInstrument(marketId, addSector());
	}

	@Test
	@DisplayName("FR-TRD-02 / FR-TRD-18 açık piyasada alım hemen gerçekleşir: 200 FILLED, nakit 10.000 → 8.998")
	void alim() throws Exception {
		buy(10).andExpect(status().isOk())
				.andExpect(jsonPath("$.result").value(true))
				.andExpect(jsonPath("$.data.id").isNumber())
				.andExpect(jsonPath("$.data.portfolioId").value(ali.portfolioId()))
				.andExpect(jsonPath("$.data.instrumentId").value(instrumentId))
				.andExpect(jsonPath("$.data.symbol").isNotEmpty())
				.andExpect(jsonPath("$.data.side").value("BUY"))
				.andExpect(jsonPath("$.data.type").value("MARKET"))
				.andExpect(jsonPath("$.data.quantity").value(10))
				.andExpect(jsonPath("$.data.status").value("FILLED"))
				.andExpect(jsonPath("$.data.createdAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.price").value(100.0))
				.andExpect(jsonPath("$.data.commission").value(2.0))
				.andExpect(jsonPath("$.data.executedAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.rejectReason").isEmpty())
				.andExpect(jsonPath("$.data.reservedAmount").isEmpty())
				.andExpect(jsonPath("$.data.reservedQuantity").isEmpty());

		portfolio().andExpect(jsonPath("$.data.cashBalance").value(8998.0))
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(10))
				.andExpect(jsonPath("$.data.holdings[0].avgCost").value(100.0));
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-01 yetersiz bakiyeyle alım 422 alır, emir REJECTED ve nedeniyle saklanır, nakit değişmez")
	void yetersizBakiye() throws Exception {
		assertRejected(buy(100), NO_CASH);

		assertThat(cash(ali.portfolioId())).isEqualTo("10000.00");
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-04 / FR-TRD-05 / FR-TRD-06 iki alım, kısmi satış ve tamamını satış: ortalama 110, sonunda pozisyon yok")
	void alimSatimZinciri() throws Exception {
		buy(10);
		setPrice(instrumentId, "120");
		buy(10);
		// 10.000 − 1.002,00 − 1.202,40
		portfolio().andExpect(jsonPath("$.data.cashBalance").value(7795.6))
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(20))
				.andExpect(jsonPath("$.data.holdings[0].avgCost").value(110.0));

		setPrice(instrumentId, "130");
		sell(5).andExpect(status().isOk()).andExpect(jsonPath("$.data.commission").value(1.3));
		// + 650,00 − 1,30
		portfolio().andExpect(jsonPath("$.data.cashBalance").value(8444.3))
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(15))
				.andExpect(jsonPath("$.data.holdings[0].avgCost").value(110.0));

		sell(15).andExpect(status().isOk());
		// + 1.950,00 − 3,90
		portfolio().andExpect(jsonPath("$.data.cashBalance").value(10390.4))
				.andExpect(jsonPath("$.data.holdings").isEmpty());
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-07 elde olmayan ya da eldekinden fazla satış 422 alır ve REJECTED olarak saklanır")
	void fazlaSatis() throws Exception {
		assertRejected(sell(1), NO_QUANTITY);

		buy(15);
		assertRejected(sell(16), NO_QUANTITY);
		portfolio().andExpect(jsonPath("$.data.holdings[0].quantity").value(15));
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-10 / FR-TRD-25 kapalı piyasada alım PENDING olur ve 501,00 bloke edilir, ikinci alıma nakit yetmez")
	void bekleyenAlim() throws Exception {
		ali = investor("1000.00");
		instrumentId = addInstrument(addMarket("11:00", "18:00", true), addSector());

		buy(5).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("PENDING"))
				.andExpect(jsonPath("$.data.reservedAmount").value(501.0))
				.andExpect(jsonPath("$.data.reservedQuantity").isEmpty())
				.andExpect(jsonPath("$.data.price").isEmpty())
				.andExpect(jsonPath("$.data.commission").isEmpty())
				.andExpect(jsonPath("$.data.executedAt").isEmpty());
		assertRejected(buy(5), NO_CASH);

		portfolio().andExpect(jsonPath("$.data.cashBalance").value(1000.0))
				.andExpect(jsonPath("$.data.reservedCash").value(501.0))
				.andExpect(jsonPath("$.data.availableCash").value(499.0))
				.andExpect(jsonPath("$.data.holdings").isEmpty());
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-26 kapalı piyasada satış adedi bloke eder: 10'dan 6 bekler, 5 daha 422 alır")
	void bekleyenSatis() throws Exception {
		instrumentId = addInstrument(addMarket("10:00", "18:00", true), addSector());
		buy(10).andExpect(jsonPath("$.data.status").value("FILLED"));
		clock.set(LOGIN.plusHours(8));

		sell(6).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("PENDING"))
				.andExpect(jsonPath("$.data.reservedQuantity").value(6))
				.andExpect(jsonPath("$.data.reservedAmount").isEmpty());
		assertRejected(sell(5), NO_QUANTITY);

		portfolio().andExpect(jsonPath("$.data.holdings[0].quantity").value(10))
				.andExpect(jsonPath("$.data.holdings[0].reservedQuantity").value(6))
				.andExpect(jsonPath("$.data.holdings[0].availableQuantity").value(4))
				.andExpect(jsonPath("$.data.reservedCash").value(0.0));
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-11 / FR-MKT-07 / FR-TRD-29 pasif varlık, pasif piyasa ve 0,00 tutarlı alım 422 alır")
	void digerRetler() throws Exception {
		setPrice(instrumentId, "0.0040");
		assertRejected(buy(1), "İşlem tutarı en az 0,01 TL olmalı");

		jdbcTemplate.update("UPDATE instruments SET active = false WHERE id = ?", instrumentId);
		assertRejected(buy(10), "Bu varlık pasif, emir verilemez");

		jdbcTemplate.update("UPDATE instruments SET active = true WHERE id = ?", instrumentId);
		jdbcTemplate.update("UPDATE markets SET active = false WHERE id = ?", marketId);
		assertRejected(buy(10), "Bu varlığın piyasası pasif, emir verilemez");
		assertInvariants(ali.portfolioId());
	}

	// Alan adı, isteğe yazılan değer (boşsa alan hiç gönderilmez).
	@ParameterizedTest(name = "{0} = {1}")
	@CsvSource(textBlock = """
			quantity, 0
			quantity, -1
			quantity, 1.5
			quantity, 2147483648
			quantity, '"abc"'
			quantity,
			type, '"LIMIT"'
			type, 0
			type,
			side, 0
			side, '"SHORT"'
			side,
			portfolioId,
			instrumentId,
			""")
	@DisplayName("FR-TRD-08 / FR-TRD-09 geçersiz ya da eksik alan 400 alır, emir kaydı oluşmaz")
	void gecersizIstek(String field, String value) throws Exception {
		StringBuilder json = new StringBuilder("{");
		for (String name : new String[] { "portfolioId", "instrumentId", "side", "type", "quantity" }) {
			String text = name.equals(field) ? value : switch (name) {
			case "portfolioId" -> ali.portfolioId().toString();
			case "instrumentId" -> instrumentId.toString();
			case "side" -> "\"BUY\"";
			case "type" -> "\"MARKET\"";
			default -> "1";
			};
			if (text != null) {
				json.append(json.length() > 1 ? "," : "").append('"').append(name).append("\":").append(text);
			}
		}

		mockMvc.perform(withToken(withBody(post("/api/v1/orders"), json.append("}").toString()), ali.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"));
		assertThat(count("orders", "portfolio_id = ?", ali.portfolioId())).isZero();
	}

	@Test
	@DisplayName("FR-TRD-12 olmayan varlığa ve olmayan portföye emir 404 alır, emir kaydı oluşmaz")
	void olmayanKayit() throws Exception {
		order(ali, OrderSide.BUY, 999_999L, 1).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.code").value("1001"))
				.andExpect(jsonPath("$.exception.message").value("Varlık bulunamadı"));
		order(ali, 999_999L, OrderSide.BUY, instrumentId, 1).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.code").value("1001"));
		assertThat(count("orders", "portfolio_id = ?", ali.portfolioId())).isZero();
	}

	// Lig 11:00'de başlar, 12:00'de biter.
	@Test
	@DisplayName("FR-TRD-13 / FR-TRD-14 / FR-LGE-18 lig portföyünde emir sadece lig sürerken kabul edilir")
	void ligSuresi() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN.plusHours(1), LOGIN.plusHours(2));
		allowMarket(leagueId, marketId);
		Long portfolioId = joinLeague(leagueId, ali);

		assertRejected(buyWith(portfolioId), "Lig henüz başlamadı, emir verilemez");
		clock.set(LOGIN.plusHours(1));
		buyWith(portfolioId).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("FILLED"));
		clock.set(LOGIN.plusHours(2));
		assertRejected(buyWith(portfolioId), "Lig bitti, emir verilemez");

		assertThat(cash(portfolioId)).isEqualTo("49899.80");
		assertThat(cash(ali.portfolioId())).isEqualTo("10000.00");
		assertInvariants(portfolioId);
	}

	@Test
	@DisplayName("FR-TRD-15 / FR-LGE-23 ligde izin verilmeyen piyasada ve ligden ayrıldıktan sonra emir 422 alır")
	void ligKurallari() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN, LOGIN.plusHours(2));
		Long portfolioId = joinLeague(leagueId, ali);

		assertRejected(buyWith(portfolioId), "Bu ligde bu piyasada işlem yapılamaz");
		allowMarket(leagueId, marketId);
		buyWith(portfolioId).andExpect(status().isOk());
		jdbcTemplate.update("UPDATE league_members SET left_at = ? WHERE league_id = ? AND user_id = ?", LOGIN, leagueId,
				ali.userId());
		assertRejected(buyWith(portfolioId), "Bu ligden ayrıldınız, emir verilemez");
		assertInvariants(portfolioId);
	}

	private ResultActions buy(int quantity) throws Exception {
		return order(ali, OrderSide.BUY, instrumentId, quantity);
	}

	private ResultActions sell(int quantity) throws Exception {
		return order(ali, OrderSide.SELL, instrumentId, quantity);
	}

	private ResultActions buyWith(Long portfolioId) throws Exception {
		return order(ali, portfolioId, OrderSide.BUY, instrumentId, 1);
	}

	private ResultActions portfolio() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/portfolios/" + ali.portfolioId()), ali.token()));
	}

	// 422 ve en son emir aynı nedenle REJECTED olarak saklanmış (transaction geri alınmamış).
	private void assertRejected(ResultActions response, String reason) throws Exception {
		response.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.code").value("1004"))
				.andExpect(jsonPath("$.exception.message").value(reason));
		assertThat(jdbcTemplate.queryForMap("SELECT status, reject_reason FROM orders ORDER BY id DESC LIMIT 1"))
				.containsEntry("status", "REJECTED").containsEntry("reject_reason", reason);
	}
}
