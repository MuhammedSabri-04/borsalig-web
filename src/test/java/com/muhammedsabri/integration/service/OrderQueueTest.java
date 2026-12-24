// P-7.7 – Bekleyen emirlerin açılışta işlenmesi (saat ve kuyruk test adresleriyle), P-9.6 – bildirimleri
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

// Piyasa 11:00'de açılır, testler 10:00'da (LOGIN) başlar: verilen emir önce bekler.
class OrderQueueTest extends TradingIntegrationTest {

	private static final LocalDateTime OPENING = LOGIN.plusHours(1);

	private Investor ali;
	private Long marketId;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		ali = investor("10000.00");
		marketId = addMarket("11:00", "18:00", true);
		instrumentId = addInstrument(marketId, addSector());
	}

	@Test
	@DisplayName("FR-TRD-10 / FR-TRD-20 / INV-06 / NFR-TST-03 09:00'da verilen emir 09:59:59'da hâlâ bekler, 10:00'da gerçekleşir")
	void acilisAni() throws Exception {
		instrumentId = addInstrument(addMarket("10:00", "18:00", true), addSector());
		setClock("2026-12-21T09:00:00");
		Long orderId = orderId(buy(10).andExpect(jsonPath("$.data.status").value("PENDING")));

		setClock("2026-12-21T09:59:59");
		processPending();
		assertStatus(orderId, "PENDING");

		setClock("2026-12-21T10:00:00");
		processPending();
		orders().andExpect(jsonPath("$.data.content[0].status").value("FILLED"))
				.andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-21T09:00:00"))
				.andExpect(jsonPath("$.data.content[0].executedAt").value("2026-12-21T10:00:00"));
		// Kuyruk yeniden çalışınca aynı emir ikinci kez işlenmez.
		processPending();
		assertThat(cash(ali.portfolioId())).isEqualTo("8998.00");
		assertInvariants(ali.portfolioId());
	}

	// Emir 100'den verilir ve 1.002,00 bloke olur. Fiyat gece artar, düşer ya da aynı kalır.
	// 102: 1.020,00 + 2,04 · 98: 980,00 + 1,96 · 100: 1.000,00 + 2,00 · 105: 1.050,00 + 2,10
	@ParameterizedTest(name = "gece %{0} → açılış {1}, nakit {2}")
	@CsvSource({ "2, 102, 8977.96", "-2, 98, 9018.04", "0, 100, 8998.00",
			"5, 105, 8947.90" })
	@DisplayName("FR-TRD-20 / FR-TRD-27 / FR-SIM-08 bekleyen alım verildiği fiyattan değil açılış fiyatından gerçekleşir")
	void acilisFiyatiylaAlim(String percent, double openingPrice, BigDecimal cash) throws Exception {
		buy(10).andExpect(jsonPath("$.data.reservedAmount").value(1002.0));
		marketEvent(percent);

		open();

		assertThat(cash(ali.portfolioId())).isEqualTo(cash);
		portfolio().andExpect(jsonPath("$.data.reservedCash").value(0.0))
				.andExpect(jsonPath("$.data.holdings[0].quantity").value(10))
				.andExpect(jsonPath("$.data.holdings[0].avgCost").value(openingPrice));
		orders().andExpect(jsonPath("$.data.content[0].price").value(openingPrice));
		mockMvc.perform(withToken(get("/api/v1/portfolios/" + ali.portfolioId() + "/trades"), ali.token()))
				.andExpect(jsonPath("$.data.content[*].price", contains(openingPrice)));
		assertInvariants(ali.portfolioId());
	}

	// 10 adet 1.002,00'ye alınır (nakit 8.998,00), kapanıştan sonra 6 adet satış verilir.
	// 102: 612,00 − 1,22 · 98: 588,00 − 1,18 · 100: 600,00 − 1,20
	@ParameterizedTest(name = "gece %{0} → nakit {1}")
	@CsvSource({ "2, 9608.78", "-2, 9584.82", "0, 9596.80" })
	@DisplayName("FR-TRD-20 / FR-TRD-26 / FR-TRD-27 bekleyen satış da açılış fiyatından gerçekleşir, bloke adet çözülür")
	void acilisFiyatiylaSatis(String percent, BigDecimal cash) throws Exception {
		clock.set(OPENING);
		buy(10).andExpect(jsonPath("$.data.status").value("FILLED"));
		clock.set(LOGIN.plusHours(8));
		sell(6).andExpect(jsonPath("$.data.status").value("PENDING"));
		marketEvent(percent);

		clock.set(OPENING.plusDays(1));
		processPending();

		assertThat(cash(ali.portfolioId())).isEqualTo(cash);
		assertThat(count("holdings", "portfolio_id = ? AND quantity = 4 AND reserved_quantity = 0", ali.portfolioId()))
				.isEqualTo(1);
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-21 açılışta fiyat 99'dan 101'e çıkınca nakit yetmez: emir REJECTED, nakit 1.000, bloke 0")
	void acilistaBakiyeYetmez() throws Exception {
		ali = investor("1000.00");
		setPrice(instrumentId, "99");
		buy(10).andExpect(jsonPath("$.data.reservedAmount").value(991.98));
		setPrice(instrumentId, "101");

		open();

		orders().andExpect(jsonPath("$.data.content[0].status").value("REJECTED"))
				.andExpect(jsonPath("$.data.content[0].rejectReason")
						.value("Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor"))
				.andExpect(jsonPath("$.data.content[0].reservedAmount").isEmpty());
		portfolio().andExpect(jsonPath("$.data.cashBalance").value(1000.0))
				.andExpect(jsonPath("$.data.reservedCash").value(0.0))
				.andExpect(jsonPath("$.data.holdings").isEmpty());
		assertInvariants(ali.portfolioId());
	}

	// İlk emir 601,20 ister ama 1.000'in 400,80'i ikinci emre ayrılmıştır: kalan 599,20 yetmez.
	@Test
	@DisplayName("FR-TRD-21 işlenen emir, diğer bekleyen emrin bloke parasını harcayamaz")
	void digerEmrinBlokajiKorunur() throws Exception {
		ali = investor("1000.00");
		Long first = orderId(buy(5));
		Long second = orderId(buy(4));
		setPrice(instrumentId, "120");

		open();

		assertStatus(first, "REJECTED");
		assertStatus(second, "FILLED");
		assertThat(cash(ali.portfolioId())).isEqualTo("519.04");
		assertInvariants(ali.portfolioId());
	}

	// Açılış 110: her emir 551,10 ister. İlk işlenene 1.100 − 501 = 599 yeter, sonrakine kalan 548,90 yetmez.
	@Test
	@DisplayName("FR-TRD-20 emirler verilme zamanına göre işlenir, zaman eşitse küçük id önce")
	void verilmeSirasi() throws Exception {
		ali = investor("1100.00");
		Long sameTimeFirst = orderId(buy(5));
		Long sameTimeSecond = orderId(buy(5));
		Investor veli = investor("1100.00");
		clock.set(LOGIN.plusMinutes(5));
		Long later = orderId(order(veli, OrderSide.BUY, instrumentId, 5));
		clock.set(LOGIN);
		Long earlier = orderId(order(veli, OrderSide.BUY, instrumentId, 5));
		setPrice(instrumentId, "110");

		open();

		assertStatus(sameTimeFirst, "FILLED");
		assertStatus(sameTimeSecond, "REJECTED");
		assertStatus(earlier, "FILLED");
		assertStatus(later, "REJECTED");
		for (Long portfolioId : new Long[] { ali.portfolioId(), veli.portfolioId() }) {
			assertThat(cash(portfolioId)).isEqualTo("548.90");
			assertInvariants(portfolioId);
		}
	}

	@Test
	@DisplayName("FR-TRD-20 / FR-MKT-07 pasifleştirilen piyasanın emri blokajıyla bekler, piyasa yeniden aktif olunca gerçekleşir")
	void pasifPiyasa() throws Exception {
		Long orderId = orderId(buy(5));
		jdbcTemplate.update("UPDATE markets SET active = false WHERE id = ?", marketId);

		open();
		assertStatus(orderId, "PENDING");
		assertThat(reservedCash(ali.portfolioId())).isEqualTo("501.00");

		jdbcTemplate.update("UPDATE markets SET active = true WHERE id = ?", marketId);
		processPending();
		assertStatus(orderId, "FILLED");
		assertThat(reservedCash(ali.portfolioId())).isEqualTo("0.00");
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-20 / FR-TRD-22 pasifleştirilen piyasada bekleyen emir iptal edilebilir, blokajı çözülür")
	void pasifPiyasadaIptal() throws Exception {
		Long orderId = orderId(buy(5));
		jdbcTemplate.update("UPDATE markets SET active = false WHERE id = ?", marketId);

		cancel(ali, orderId).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));

		assertThat(reservedCash(ali.portfolioId())).isEqualTo("0.00");
		assertInvariants(ali.portfolioId());
	}

	// 501,00 bloke edilir, açılışta 98'den 490,00 + 0,98 ödenir.
	@Test
	@DisplayName("FR-TRD-25 / FR-TRD-27 fiyat düşünce fazla bloke edilen para geri açılır: nakit 1.000 → 509,02, bloke 0")
	void fazlaBlokajGeriAcilir() throws Exception {
		ali = investor("1000.00");
		buy(5).andExpect(jsonPath("$.data.reservedAmount").value(501.0));
		setPrice(instrumentId, "98");

		open();

		portfolio().andExpect(jsonPath("$.data.cashBalance").value(509.02))
				.andExpect(jsonPath("$.data.reservedCash").value(0.0))
				.andExpect(jsonPath("$.data.availableCash").value(509.02));
		orders().andExpect(jsonPath("$.data.content[0].status").value("FILLED"))
				.andExpect(jsonPath("$.data.content[0].reservedAmount").isEmpty());
		assertInvariants(ali.portfolioId());
	}

	@Test
	@DisplayName("FR-TRD-21 / FR-TRD-24 / INV-06 lig açılıştan önce biterse kuyruk emre dokunmaz, lig bitirilince emir CANCELLED olur")
	void ligAcilistanOnceBiter() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN, OPENING);
		allowMarket(leagueId, marketId);
		Long portfolioId = joinLeague(leagueId, ali);
		Long orderId = orderId(order(ali, portfolioId, OrderSide.BUY, instrumentId, 5));

		open();

		assertStatus(orderId, "PENDING");

		finishLeague(leagueId).andExpect(status().isOk());

		assertStatus(orderId, "CANCELLED");
		assertThat(cash(portfolioId)).isEqualTo("50000.00");
		assertThat(reservedCash(portfolioId)).isEqualTo("0.00");
		assertInvariants(portfolioId);
	}

	// ---- Bildirim ----

	@Test
	@DisplayName("FR-NTF-06 açılışta gerçekleşen alım ve satış ORDER_FILLED, reddedilen ORDER_REJECTED bildirimi üretir")
	void acilisBildirimleri() throws Exception {
		clock.set(OPENING);
		buy(10);
		clock.set(LOGIN.plusHours(8));
		sell(4);
		Investor veli = investor("1000.00");
		order(veli, OrderSide.BUY, instrumentId, 5);
		// Can'ın 602,00'si kapalıyken 6 × 100 + 1,20 = 601,20'ye yeter, açılışta 607,23 + 1,21 = 608,44'e yetmez.
		Investor can = investor("602.00");
		order(can, OrderSide.BUY, instrumentId, 6);
		setPrice(instrumentId, "101.2050");
		assertThat(notifications(ali)).isEmpty();

		clock.set(OPENING.plusDays(1));
		processPending();

		String symbol = jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class,
				instrumentId);
		assertThat(notifications(ali)).containsExactly(
				"ORDER_FILLED | Emriniz gerçekleşti | " + symbol + ": 4 adet satış, 101,205 TL fiyattan");
		assertThat(notifications(veli)).containsExactly(
				"ORDER_FILLED | Emriniz gerçekleşti | " + symbol + ": 5 adet alış, 101,205 TL fiyattan");
		assertThat(notifications(can)).containsExactly("ORDER_REJECTED | Emriniz reddedildi | " + symbol
				+ ": 6 adet alış. Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
	}

	@Test
	@DisplayName("FR-NTF-06 piyasa açıkken verilen emir, anında ret ve kullanıcının iptali bildirim üretmez")
	void bildirimUretmeyenler() throws Exception {
		Long pending = orderId(buy(1));
		cancel(ali, pending).andExpect(status().isOk());
		clock.set(OPENING);
		buy(1).andExpect(jsonPath("$.data.status").value("FILLED"));
		buy(1000).andExpect(status().isUnprocessableContent());
		processPending();

		assertThat(notifications(ali)).isEmpty();
	}

	@Test
	@DisplayName("FR-NTF-06 / FR-TRD-24 lig bitince iptal edilen emir ayrıca bildirim üretmez, sadece LEAGUE_FINISHED gelir")
	void ligIptaliBildirimUretmez() throws Exception {
		Long leagueId = addLeague(investor("100.00"), LOGIN, OPENING);
		allowMarket(leagueId, marketId);
		Long orderId = orderId(order(ali, joinLeague(leagueId, ali), OrderSide.BUY, instrumentId, 5));
		clock.set(OPENING);

		finishLeague(leagueId).andExpect(status().isOk());

		assertStatus(orderId, "CANCELLED");
		assertThat(notifications(ali)).singleElement().asString().startsWith("LEAGUE_FINISHED");
	}

	private List<String> notifications(Investor user) {
		return jdbcTemplate.queryForList(
				"SELECT type || ' | ' || title || ' | ' || body FROM notifications WHERE user_id = ? ORDER BY id", String.class,
				user.userId());
	}

	private void open() throws Exception {
		clock.set(OPENING);
		processPending();
	}

	// Piyasa kapalıyken fiyatı değiştiren tek yol: yöneticinin piyasa olayı (FR-SIM-05, 08).
	private void marketEvent(String percent) throws Exception {
		if (!percent.equals("0")) {
			mockMvc.perform(withToken(withBody(post("/api/v1/admin/market-events"), """
					{"targetType": "MARKET", "targetId": %d, "percent": %s}""".formatted(marketId, percent)),
					registerAs(RoleName.MARKET_MANAGER))).andExpect(status().isOk());
		}
	}

	private void setClock(String now) throws Exception {
		mockMvc.perform(withToken(post("/api/test/clock").param("now", now), ali.token())).andExpect(status().isOk());
	}

	private ResultActions buy(int quantity) throws Exception {
		return order(ali, OrderSide.BUY, instrumentId, quantity);
	}

	private ResultActions sell(int quantity) throws Exception {
		return order(ali, OrderSide.SELL, instrumentId, quantity);
	}

	private ResultActions orders() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/orders?portfolioId=" + ali.portfolioId()), ali.token()));
	}

	private ResultActions portfolio() throws Exception {
		return mockMvc.perform(withToken(get("/api/v1/portfolios/" + ali.portfolioId()), ali.token()));
	}

	private void assertStatus(Long orderId, String status) {
		assertThat(jdbcTemplate.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId))
				.isEqualTo(status);
	}
}
