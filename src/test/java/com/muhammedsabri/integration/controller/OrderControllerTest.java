// P-7.7 – Emir verme, liste ve iptal (API üzerinden, gerçek PostgreSQL ile), P-11.7 – listede durum süzgeci
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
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
	@DisplayName("FR-TRD-04 / FR-TRD-05 / FR-TRD-06 / INV-01 / INV-02 iki alım, kısmi satış ve tamamını satış: ortalama 110, sonunda pozisyon yok")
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
	@DisplayName("FR-TRD-10 / FR-TRD-25 / INV-06 kapalı piyasada alım PENDING olur ve 501,00 bloke edilir, ikinci alıma nakit yetmez")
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
	@DisplayName("FR-TRD-13 / FR-TRD-14 / FR-LGE-18 / INV-06 lig portföyünde emir sadece lig sürerken kabul edilir")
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

	@Test
	@DisplayName("FR-TRD-18 / NFR-API-04 25 emir 20'şerlik iki sayfada, yeniden eskiye listelenir")
	void listeSayfalari() throws Exception {
		// İlk 5 emir bir dakika sonra: sıralamayı id değil önce zaman belirlemeli.
		clock.set(LOGIN.plusMinutes(1));
		for (int i = 1; i <= 25; i++) {
			if (i == 6) {
				clock.set(LOGIN);
			}
			buy(i % 2 + 1);
		}
		Long[] ids = jdbcTemplate.queryForList("SELECT id FROM orders WHERE portfolio_id = ? ORDER BY id", Long.class,
				ali.portfolioId()).toArray(Long[]::new);

		orders("").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content", hasSize(20)))
				.andExpect(jsonPath("$.data.page").value(0))
				.andExpect(jsonPath("$.data.size").value(20))
				.andExpect(jsonPath("$.data.totalElements").value(25))
				.andExpect(jsonPath("$.data.totalPages").value(2))
				.andExpect(jsonPath("$.data.content[0].id").value(ids[4]))
				.andExpect(jsonPath("$.data.content[4].id").value(ids[0]))
				.andExpect(jsonPath("$.data.content[5].id").value(ids[24]));
		orders("&page=1&size=20").andExpect(jsonPath("$.data.content", hasSize(5)))
				.andExpect(jsonPath("$.data.content[4].id").value(ids[5]));
		assertInvariants(ali.portfolioId());
	}

	// Sırayla: gerçekleşen alım, reddedilen alım, bekleyen satış, bekleyen alım, iptal edilen alım.
	@Test
	@DisplayName("FR-TRD-18 / FR-TRD-01 dört durum da listededir, her emirde sadece durumuna ait alanlar doludur")
	void listedeDortDurum() throws Exception {
		instrumentId = addInstrument(addMarket("10:00", "18:00", true), addSector());
		buy(10);
		buy(1000);
		clock.set(LOGIN.plusHours(8));
		sell(6);
		buy(5);
		cancel(ali, orderId(buy(4))).andExpect(status().isOk());
		// Emirler aynı işlemi göstermemeli: fiyat, varlığın bugünkü fiyatı değil gerçekleşme fiyatıdır.
		setPrice(instrumentId, "250");

		orders("").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].status",
						contains("CANCELLED", "PENDING", "PENDING", "REJECTED", "FILLED")))
				.andExpect(jsonPath("$.data.content[*].side", contains("BUY", "BUY", "SELL", "BUY", "BUY")))
				.andExpect(jsonPath("$.data.content[*].quantity", contains(4, 5, 6, 1000, 10)))
				.andExpect(jsonPath("$.data.content[*].price", contains(null, null, null, null, 100.0)))
				.andExpect(jsonPath("$.data.content[*].commission", contains(null, null, null, null, 2.0)))
				.andExpect(jsonPath("$.data.content[*].executedAt",
						contains(null, null, null, null, "2026-12-21T10:00:00")))
				.andExpect(jsonPath("$.data.content[*].rejectReason", contains(null, null, null, NO_CASH, null)))
				.andExpect(jsonPath("$.data.content[*].reservedAmount", contains(null, 501.0, null, null, null)))
				.andExpect(jsonPath("$.data.content[*].reservedQuantity", contains(null, null, 6, null, null)))
				.andExpect(jsonPath("$.data.content[0].symbol").isNotEmpty())
				.andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-21T18:00:00"));
		assertInvariants(ali.portfolioId());
	}

	// Verilme sırası: gerçekleşen alım, bekleyen satış, reddedilen alım, bekleyen alım, iptal edilen alım, bekleyen alım.
	@Test
	@DisplayName("FR-TRD-18 / NFR-API-04 status süzgeci sadece o durumdaki emirleri yeniden eskiye ve doğru toplam sayıyla döner")
	void durumaGoreListe() throws Exception {
		instrumentId = addInstrument(addMarket("10:00", "18:00", true), addSector());
		buy(10);
		clock.set(LOGIN.plusHours(8));
		sell(6);
		buy(1000);
		buy(5);
		cancel(ali, orderId(buy(4))).andExpect(status().isOk());
		buy(3);

		assertOrders("PENDING", 3, 5, 6);
		assertOrders("FILLED", 10);
		assertOrders("REJECTED", 1000);
		assertOrders("CANCELLED", 4);
		// Boş gönderilen parametre gönderilmemiş sayılır.
		orders("&status=").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(6));
		orders("").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(6));

		// Sayfalar süzülmüş listenindir, ikinci sayfada sıradaki bekleyen emir vardır.
		orders("&status=PENDING&size=2&page=1").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].quantity", contains(6)))
				.andExpect(jsonPath("$.data.totalElements").value(3))
				.andExpect(jsonPath("$.data.totalPages").value(2));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "ACIK", "pending", "0" })
	@DisplayName("FR-TRD-18 / NFR-API-05 bilinmeyen status 400 alır, cevapta alan adı yazar")
	void bilinmeyenDurum(String value) throws Exception {
		orders("&status=" + value).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message", hasSize(1)))
				.andExpect(jsonPath("$.exception.message[0].field").value("status"));
	}

	@Test
	@DisplayName("FR-TRD-18 / NFR-API-04 portfolioId'siz ve hatalı sayfalı liste 400, olmayan portföy 404 alır")
	void gecersizListeIstegi() throws Exception {
		for (String query : new String[] { "", "?portfolioId=abc", "?portfolioId=" + ali.portfolioId() + "&size=101" }) {
			mockMvc.perform(withToken(get("/api/v1/orders" + query), ali.token())).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.exception.code").value("1002"));
		}
		mockMvc.perform(withToken(get("/api/v1/orders?portfolioId=999999"), ali.token()))
				.andExpect(status().isNotFound());
	}

	@Test
	@DisplayName("FR-TRD-22 / FR-TRD-27 bekleyen alım ve satış iptal edilince 200 CANCELLED döner, blokajlar çözülür")
	void iptal() throws Exception {
		instrumentId = addInstrument(addMarket("10:00", "18:00", true), addSector());
		buy(10);
		clock.set(LOGIN.plusHours(8));

		for (ResultActions pending : new ResultActions[] { buy(5), sell(6) }) {
			cancel(ali, orderId(pending)).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.status").value("CANCELLED"))
					.andExpect(jsonPath("$.data.reservedAmount").isEmpty())
					.andExpect(jsonPath("$.data.reservedQuantity").isEmpty());
		}

		portfolio().andExpect(jsonPath("$.data.cashBalance").value(8998.0))
				.andExpect(jsonPath("$.data.reservedCash").value(0.0))
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(10))
				.andExpect(jsonPath("$.data.holdings[0].reservedQuantity").value(0));
		// Ne kadar bloke edildiği kayıtta kalır.
		assertThat(count("orders", "portfolio_id = ? AND status = 'CANCELLED' AND reserved_amount = 501",
				ali.portfolioId())).isEqualTo(1);
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-23 ikinci iptal ve gerçekleşmiş emrin iptali 422, olmayan emrinki 404 alır")
	void iptalEdilemez() throws Exception {
		Long filled = orderId(buy(1));
		instrumentId = addInstrument(addMarket("11:00", "18:00", true), addSector());
		Long pending = orderId(buy(1));
		cancel(ali, pending).andExpect(status().isOk());

		for (Long id : new Long[] { filled, pending }) {
			cancel(ali, id).andExpect(status().isUnprocessableContent())
					.andExpect(jsonPath("$.exception.code").value("1004"))
					.andExpect(jsonPath("$.exception.message").value("Sadece bekleyen emir iptal edilebilir"));
		}
		cancel(ali, 999_999L).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Emir bulunamadı"));
		orders("").andExpect(jsonPath("$.data.content[*].status", contains("CANCELLED", "FILLED")));
		assertInvariants(ali.portfolioId());
	}

	// Adetler her emirde farklıdır, hangi emirlerin hangi sırayla geldiği onlardan anlaşılır.
	private void assertOrders(String orderStatus, Integer... quantities) throws Exception {
		orders("&status=" + orderStatus).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content[*].quantity", contains(quantities)))
				.andExpect(jsonPath("$.data.content[*].status", everyItem(is(orderStatus))))
				.andExpect(jsonPath("$.data.totalElements").value(quantities.length));
	}

	private ResultActions orders(String params) throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/orders?portfolioId=" + ali.portfolioId() + params), ali.token()));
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
